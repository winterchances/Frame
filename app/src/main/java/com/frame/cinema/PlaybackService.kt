package com.frame.cinema

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import java.util.concurrent.Executors

/** Owns playback independently of the Activity so audio can continue in the background. */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private lateinit var playbackRepository: NativeLibraryRepository
    private val progressHandler = Handler(Looper.getMainLooper())
    private val progressExecutor = Executors.newSingleThreadExecutor()
    private var isDestroying = false
    private val progressSaveRunnable = object : Runnable {
        override fun run() {
            if (isDestroying) return
            mediaSession?.player?.let(::savePlaybackProgress)
            progressHandler.postDelayed(this, 5_000L)
        }
    }

    // Snapshot Media3 state on its application thread; persist only immutable values off-thread.
    private fun savePlaybackProgress(player: Player) {
        if (isDestroying) return
        val currentItem = player.currentMediaItem ?: return
        val videoId = currentItem.mediaId.toLongOrNull() ?: return
        val expectedUri = currentItem.localConfiguration?.uri?.toString() ?: return
        if (player.playbackState != Player.STATE_READY &&
            player.playbackState != Player.STATE_ENDED
        ) return

        savePlaybackProgress(
            videoId,
            player.currentPosition,
            player.duration.takeIf {
                it > 0L && it != androidx.media3.common.C.TIME_UNSET
            } ?: 0L,
            player.playbackState == Player.STATE_ENDED,
            System.currentTimeMillis(),
            expectedUri
        )
    }

    private fun savePlaybackProgress(
        videoId: Long,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean,
        capturedAt: Long,
        expectedUri: String
    ) {
        if (isDestroying) return
        progressExecutor.execute {
            runCatching {
                val resolvedDurationMs = durationMs.takeIf { it > 0L }
                    ?: playbackRepository.videoDurationMs(videoId)
                playbackRepository.updatePlayback(
                    videoId,
                    positionMs.coerceAtLeast(0L),
                    resolvedDurationMs.coerceAtLeast(0L),
                    ended,
                    capturedAt,
                    expectedUri
                )
            }.onFailure { error ->
                Log.e("PlaybackService", "Unable to persist playback progress for video $videoId", error)
            }
        }
    }

    private val rewindCommand = SessionCommand("com.frame.cinema.REWIND_15", Bundle.EMPTY)
    private val forwardCommand = SessionCommand("com.frame.cinema.FORWARD_15", Bundle.EMPTY)
    private val closeCommand = SessionCommand("com.frame.cinema.CLOSE_PLAYBACK", Bundle.EMPTY)

    override fun onCreate() {
        super.onCreate()
        playbackRepository = NativeLibraryRepository(this)
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this).build()
        notificationProvider.setSmallIcon(R.drawable.ic_notification)
        setMediaNotificationProvider(notificationProvider)

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) savePlaybackProgress(player)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                    savePlaybackProgress(player)
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                val oldVideoId = oldPosition.mediaItem?.mediaId?.toLongOrNull()
                val newVideoId = newPosition.mediaItem?.mediaId?.toLongOrNull()
                if (oldVideoId != null && oldVideoId != newVideoId) {
                    val oldUri = oldPosition.mediaItem?.localConfiguration?.uri?.toString()
                    if (oldUri != null) {
                        savePlaybackProgress(
                            oldVideoId,
                            oldPosition.positionMs,
                            0L,
                            reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION,
                            System.currentTimeMillis(),
                            oldUri
                        )
                    }
                } else if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    savePlaybackProgress(player)
                }
            }
        })
        progressHandler.postDelayed(progressSaveRunnable, 5_000L)

        val rewindButton = CommandButton.Builder(CommandButton.ICON_SKIP_BACK_15)
            .setDisplayName("快退 15 秒")
            .setSessionCommand(rewindCommand)
            .setSlots(CommandButton.SLOT_BACK_SECONDARY)
            .build()
        val forwardButton = CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_15)
            .setDisplayName("快进 15 秒")
            .setSessionCommand(forwardCommand)
            .setSlots(CommandButton.SLOT_FORWARD)
            .build()
        val closeButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(R.drawable.ic_media_close)
            .setDisplayName("关闭")
            .setSessionCommand(closeCommand)
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY)
            .build()

        val mediaButtons = com.google.common.collect.ImmutableList.of(
            rewindButton,
            forwardButton,
            closeButton
        )

        val availableSessionCommands =
            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(rewindCommand)
                .add(forwardCommand)
                .add(closeCommand)
                .build()

        val openPlayerIntent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_PLAYER
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            1001,
            openPlayerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setMediaButtonPreferences(mediaButtons)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(availableSessionCommands)
                        .setAvailablePlayerCommands(
                            MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                                .remove(Player.COMMAND_SEEK_TO_PREVIOUS)
                                .remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                                .build()
                        )
                        .setMediaButtonPreferences(mediaButtons)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): com.google.common.util.concurrent.ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        rewindCommand.customAction -> {
                            val currentPosition = player.currentPosition
                            player.seekTo((currentPosition - 15_000L).coerceAtLeast(0L))
                        }
                        forwardCommand.customAction -> {
                            val currentPosition = player.currentPosition
                            val targetPosition = currentPosition + 15_000L
                            val duration = player.duration
                            player.seekTo(if (duration != androidx.media3.common.C.TIME_UNSET) targetPosition.coerceAtMost(duration) else targetPosition)
                        }
                        closeCommand.customAction -> {
                            savePlaybackProgress(player)
                            player.stop()
                            player.clearMediaItems()
                            stopSelf()
                        }
                        else -> return super.onCustomCommand(
                            session,
                            controller,
                            customCommand,
                            args
                        )
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        progressHandler.removeCallbacks(progressSaveRunnable)
        mediaSession?.let { session ->
            savePlaybackProgress(session.player)
            isDestroying = true
            session.player.release()
            session.release()
        } ?: run {
            isDestroying = true
        }
        if (::playbackRepository.isInitialized) {
            // Drain queued progress writes before repository shutdown.
            progressExecutor.execute { playbackRepository.close() }
            progressExecutor.shutdown()
        }
        mediaSession = null
        super.onDestroy()
    }
}
