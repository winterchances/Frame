package com.frame.cinema

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues
import android.net.Uri

/**
 * Persistent native counterpart of the original myCinemaDB / myCinemaCats stores.
 * URI grants are persisted by MainActivity; all user-visible library state lives here.
 */
data class ReviewEntry(
    val id: Long,
    val videoId: Long?,
    val content: String,
    val rating: Float = 0f,
    val createdAt: Long,
    val title: String = "",
    val coverPath: String? = null,
    val standaloneGroupId: Long? = null,
    val playbackPositionMs: Long? = null,
    val detailsJson: String? = null,
    val seriesKey: String? = null
)

data class MovieReviewEntry(
    val id: Long,
    val videoId: Long,
    val title: String = "",
    val content: String,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val standaloneReviewId: Long? = null,
    val coverPath: String? = null,
    val rating: Float = 0f,
    val scoreJson: String? = null
)

data class BackupWatchTime(val videoId: Long, val dayKey: String, val durationMs: Long)
data class BackupFolderSource(val videoId: Long, val source: VideoFolderSource)
data class BackupSubtitlePreference(val videoId: Long, val preference: SubtitlePreference)
data class BackupSubtitleTrack(val videoId: Long, val track: SubtitleTrackEntry)
data class BackupAsset(val kind: String, val ownerId: Long, val dataBase64: String, val assetRef: String? = null)
data class BackupAppPreferences(
    val allowBackground: Boolean = true,
    val keepAwake: Boolean = true,
    val subtitleTextSizePercent: Int = 100,
    val appearanceMode: String? = null
)

data class LibraryBackup(
    val videos: List<VideoItem>,
    val reviews: List<ReviewEntry>? = null,
    val categories: List<String>? = null,
    val watchTimes: List<BackupWatchTime>? = null,
    val folderSources: List<BackupFolderSource>? = null,
    val subtitlePreferences: List<BackupSubtitlePreference>? = null,
    val subtitleTracks: List<BackupSubtitleTrack>? = null,
    val assets: List<BackupAsset>? = null,
    val appPreferences: BackupAppPreferences? = null,
    val movieReviews: List<MovieReviewEntry>? = null,
    val hiddenVideoIds: List<Long>? = null,
    val hiddenStandaloneReviewIds: List<Long>? = null,
    val manualSeriesGroups: List<ManualSeriesGroup>? = null,
    val seriesTitleOverrides: Map<String, String>? = null,
    val seriesDetails: Map<String, String?>? = null,
    // Missing values identify backups created before explicit schema versioning.
    val schemaVersion: Int? = CURRENT_LIBRARY_BACKUP_SCHEMA_VERSION
)

data class VideoItem(
    val id: Long,
    val uri: String,
    val name: String,
    val size: String,
    val date: String,
    val addedAt: Long,
    val progress: Float = 0f,
    val status: String = "all",
    val isFav: Boolean = false,
    val category: String = "全部分类",
    val bgIndex: Int = 1,
    val review: String = "",
    val rating: Float = 0f,
    val durationMs: Long = 0L,
    val playbackPositionMs: Long? = null,
    val playbackCompleted: Boolean = false,
    val lastPlayedAt: Long = 0L,
    val thumbPath: String? = null,
    // Null is treated as visible for compatibility with backups created before this field existed.
    val isInLibrary: Boolean? = true,
    val originalFileName: String? = null,
    val filenameMetadataJson: String? = null,
    val nameManuallyEdited: Boolean = false,
    val detailsJson: String? = null,
    val fileDeleted: Boolean = false
) {
    val contentUri: Uri get() = Uri.parse(uri)
}

data class SubtitlePreference(val selectedUri: String? = null, val enabled: Boolean = true)
data class SubtitleTrackEntry(val uri: String, val name: String, val manual: Boolean = true)
data class VideoFolderSource(val treeUri: String, val relativePath: String)

data class ManualSeriesGroup(
    val id: String,
    val title: String,
    val videoIds: List<Long>,
    val recordIdentityKeys: List<String> = emptyList(),
    val createdAt: Long = 0L
)

class VideoStore(context: Context) : SQLiteOpenHelper(context, "frame_library.db", null, 26) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE videos (
                id INTEGER PRIMARY KEY,
                uri TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL,
                size TEXT NOT NULL DEFAULT '',
                date TEXT NOT NULL,
                added_at INTEGER NOT NULL,
                progress REAL NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'all',
                is_fav INTEGER NOT NULL DEFAULT 0,
                category TEXT NOT NULL DEFAULT '全部分类',
                bg_index INTEGER NOT NULL DEFAULT 1,
                review TEXT NOT NULL DEFAULT '',
                rating INTEGER NOT NULL DEFAULT 0,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                playback_position_ms INTEGER,
                playback_completed INTEGER NOT NULL DEFAULT 0,
                last_played_at INTEGER NOT NULL DEFAULT 0,
                thumb_path TEXT,
                is_in_library INTEGER NOT NULL DEFAULT 1,
                original_file_name TEXT,
                filename_metadata_json TEXT,
                name_manually_edited INTEGER NOT NULL DEFAULT 0,
                details_json TEXT,
                file_deleted INTEGER NOT NULL DEFAULT 0
            )""".trimIndent()
        )
        db.execSQL("CREATE TABLE categories (name TEXT PRIMARY KEY NOT NULL, position INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE video_folder_sources (video_id INTEGER PRIMARY KEY NOT NULL, tree_uri TEXT NOT NULL, relative_path TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE subtitle_preferences (video_id INTEGER PRIMARY KEY NOT NULL, selected_uri TEXT, enabled INTEGER NOT NULL DEFAULT 1)")
        db.execSQL("CREATE TABLE subtitle_tracks (video_id INTEGER NOT NULL, uri TEXT NOT NULL, display_name TEXT NOT NULL, manual INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(video_id, uri))")
        db.execSQL("CREATE TABLE watch_time_daily (video_id INTEGER NOT NULL, day_key TEXT NOT NULL, duration_ms INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(video_id, day_key))")
        db.execSQL("""CREATE TABLE reviews (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            video_id INTEGER,
            content TEXT NOT NULL,
            rating INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL,
            title TEXT NOT NULL DEFAULT '',
            cover_path TEXT,
            standalone_group_id INTEGER,
            playback_position_ms INTEGER,
            details_json TEXT,
            series_key TEXT
        )""".trimIndent())
        db.execSQL("""CREATE TABLE movie_reviews (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            video_id INTEGER NOT NULL,
            title TEXT NOT NULL DEFAULT '',
            content TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            standalone_review_id INTEGER,
            cover_path TEXT,
            rating REAL NOT NULL DEFAULT 0,
            score_json TEXT
        )""".trimIndent())
        createManualSeriesTables(db)
        createSeriesTitleOverrideTable(db)
        createSeriesDetailsTable(db)
        listOf("全部分类", "我的最爱").forEachIndexed { index, name ->
            val values = ContentValues().apply { put("name", name); put("position", index) }
            db.insert("categories", null, values)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS watch_time_daily (day_key TEXT PRIMARY KEY NOT NULL, duration_ms INTEGER NOT NULL DEFAULT 0)")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE watch_time_daily RENAME TO watch_time_daily_v2")
            db.execSQL("CREATE TABLE watch_time_daily (video_id INTEGER NOT NULL, day_key TEXT NOT NULL, duration_ms INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(video_id, day_key))")
            db.execSQL("INSERT INTO watch_time_daily(video_id, day_key, duration_ms) SELECT -1, day_key, duration_ms FROM watch_time_daily_v2")
            db.execSQL("DROP TABLE watch_time_daily_v2")
        }
        if (oldVersion < 4) {
            db.execSQL("""CREATE TABLE reviews (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                video_id INTEGER,
                content TEXT NOT NULL,
                rating INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )""".trimIndent())
            db.execSQL("""
                INSERT INTO reviews(video_id, content, rating, created_at)
                SELECT id, review, rating,
                    CASE WHEN last_played_at > 0 THEN last_played_at ELSE added_at END
                FROM videos WHERE TRIM(review) <> ''
            """.trimIndent())
            db.execSQL("UPDATE videos SET review = '' WHERE TRIM(review) <> ''")
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE reviews ADD COLUMN title TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE reviews ADD COLUMN cover_path TEXT")
        }
        if (oldVersion < 7) {
            db.execSQL("ALTER TABLE reviews ADD COLUMN standalone_group_id INTEGER")
        }
        if (oldVersion < 8) {
            db.execSQL("ALTER TABLE videos ADD COLUMN is_in_library INTEGER NOT NULL DEFAULT 1")
        }
        if (oldVersion < 9) {
            db.execSQL("ALTER TABLE reviews ADD COLUMN playback_position_ms INTEGER")
        }
        if (oldVersion < 10) {
            db.execSQL("CREATE TABLE IF NOT EXISTS video_folder_sources (video_id INTEGER PRIMARY KEY NOT NULL, tree_uri TEXT NOT NULL, relative_path TEXT NOT NULL DEFAULT '')")
            db.execSQL("CREATE TABLE IF NOT EXISTS subtitle_preferences (video_id INTEGER PRIMARY KEY NOT NULL, selected_uri TEXT, enabled INTEGER NOT NULL DEFAULT 1)")
        }
        if (oldVersion < 11) {
            db.execSQL("CREATE TABLE IF NOT EXISTS subtitle_tracks (video_id INTEGER NOT NULL, uri TEXT NOT NULL, display_name TEXT NOT NULL, manual INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(video_id, uri))")
        }
        if (oldVersion < 12) {
            db.execSQL("ALTER TABLE videos ADD COLUMN original_file_name TEXT")
            db.execSQL("ALTER TABLE videos ADD COLUMN filename_metadata_json TEXT")
            // Existing names may have been manually edited before this feature existed.
            // Protect them rather than guessing whether they are still source filenames.
            db.execSQL("ALTER TABLE videos ADD COLUMN name_manually_edited INTEGER NOT NULL DEFAULT 1")
        }
        if (oldVersion < 13) {
            db.execSQL("ALTER TABLE videos ADD COLUMN playback_position_ms INTEGER")
            db.execSQL("ALTER TABLE videos ADD COLUMN playback_completed INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 14) {
            db.execSQL("""CREATE TABLE movie_reviews (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                video_id INTEGER NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )""".trimIndent())
        }
        if (oldVersion < 15) {
            db.execSQL("ALTER TABLE movie_reviews ADD COLUMN standalone_review_id INTEGER")
        }
        if (oldVersion < 16) {
            db.execSQL("ALTER TABLE videos ADD COLUMN details_json TEXT")
        }
        if (oldVersion < 17) {
            db.execSQL("ALTER TABLE movie_reviews ADD COLUMN cover_path TEXT")
            db.execSQL("ALTER TABLE movie_reviews ADD COLUMN rating REAL NOT NULL DEFAULT 0")
            db.execSQL("""
                UPDATE movie_reviews
                SET title = CASE WHEN TRIM(title) = '' THEN COALESCE(
                        (SELECT name FROM videos WHERE videos.id = movie_reviews.video_id), title
                    ) ELSE title END,
                    cover_path = (SELECT thumb_path FROM videos WHERE videos.id = movie_reviews.video_id),
                    rating = COALESCE((SELECT rating FROM videos WHERE videos.id = movie_reviews.video_id), 0)
                WHERE standalone_review_id IS NULL
            """.trimIndent())
        }
        if (oldVersion < 5) {
            db.execSQL("""
                UPDATE videos
                SET rating = COALESCE(
                    (
                        SELECT rating FROM reviews
                        WHERE reviews.video_id = videos.id AND reviews.rating > 0
                        ORDER BY created_at ASC, id ASC
                        LIMIT 1
                    ),
                    rating
                )
                WHERE rating = 0
            """.trimIndent())
            db.execSQL("UPDATE reviews SET rating = 0 WHERE rating <> 0")
        }
        if (oldVersion < 18) {
            db.execSQL("ALTER TABLE reviews ADD COLUMN details_json TEXT")
        }
        if (oldVersion < 19) {
            db.execSQL("ALTER TABLE videos ADD COLUMN file_deleted INTEGER NOT NULL DEFAULT 0")
        }
        // Version 20 introduced a persisted JSON library snapshot and write triggers.
        // Remove them: the snapshot added write amplification and database contention.
        if (oldVersion < 21) {
            db.execSQL("DROP TRIGGER IF EXISTS videos_library_cache_insert")
            db.execSQL("DROP TRIGGER IF EXISTS videos_library_cache_update")
            db.execSQL("DROP TRIGGER IF EXISTS videos_library_cache_delete")
            db.execSQL("DROP TABLE IF EXISTS library_cache_dirty")
            db.execSQL("DROP TABLE IF EXISTS library_cache_state")
        }
        if (oldVersion < 22) {
            val hasSeriesKey = db.rawQuery("PRAGMA table_info(reviews)", null).use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                var found = false
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == "series_key") found = true
                }
                found
            }
            if (!hasSeriesKey) db.execSQL("ALTER TABLE reviews ADD COLUMN series_key TEXT")
        }
        if (oldVersion < 23) createManualSeriesTables(db)
        if (oldVersion < 24) createSeriesTitleOverrideTable(db)
        if (oldVersion < 25) createSeriesDetailsTable(db)
        if (oldVersion < 26) db.execSQL("ALTER TABLE movie_reviews ADD COLUMN score_json TEXT")
    }

    private fun createSeriesTitleOverrideTable(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS series_title_overrides (identity_key TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL)")
    }

    private fun createSeriesDetailsTable(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS series_details (identity_key TEXT PRIMARY KEY NOT NULL, details_json TEXT)")
    }

    private fun createManualSeriesTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS manual_series_groups (group_id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS manual_series_members (group_id TEXT NOT NULL, video_id INTEGER NOT NULL UNIQUE, position INTEGER NOT NULL, PRIMARY KEY(group_id, video_id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_manual_series_members_group_position ON manual_series_members(group_id, position)")
        db.execSQL("CREATE TABLE IF NOT EXISTS manual_series_aliases (group_id TEXT NOT NULL, series_key TEXT NOT NULL, PRIMARY KEY(group_id, series_key))")
    }

    @Synchronized fun containsVideo(id: Long): Boolean =
        readableDatabase.rawQuery("SELECT 1 FROM videos WHERE id = ? LIMIT 1", arrayOf(id.toString()))
            .use { it.moveToFirst() }

    @Synchronized fun videoById(id: Long): VideoItem? =
        readableDatabase.rawQuery(
            "SELECT * FROM videos WHERE id = ? LIMIT 1",
            arrayOf(id.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toVideoItem() else null }

    @Synchronized fun videosByIds(ids: Collection<Long>): List<VideoItem> {
        if (ids.isEmpty()) return emptyList()
        return ids.distinct().chunked(900).flatMap { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            readableDatabase.rawQuery(
                "SELECT * FROM videos WHERE id IN ($placeholders) ORDER BY added_at DESC",
                chunk.map(Long::toString).toTypedArray()
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.toVideoItem())
                }
            }
        }
    }

    @Synchronized fun allVideos(): List<VideoItem> = readableDatabase.rawQuery(
        "SELECT * FROM videos ORDER BY added_at DESC", null
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(cursor.toVideoItem())
        }
    }

    private fun Cursor.toVideoItem(): VideoItem = VideoItem(
        id = getLong(getColumnIndexOrThrow("id")),
        uri = getString(getColumnIndexOrThrow("uri")),
        name = getString(getColumnIndexOrThrow("name")),
        size = getString(getColumnIndexOrThrow("size")),
        date = getString(getColumnIndexOrThrow("date")),
        addedAt = getLong(getColumnIndexOrThrow("added_at")),
        progress = getFloat(getColumnIndexOrThrow("progress")),
        status = getString(getColumnIndexOrThrow("status")),
        isFav = getInt(getColumnIndexOrThrow("is_fav")) != 0,
        category = getString(getColumnIndexOrThrow("category")),
        bgIndex = getInt(getColumnIndexOrThrow("bg_index")),
        review = getString(getColumnIndexOrThrow("review")),
        rating = getFloat(getColumnIndexOrThrow("rating")),
        durationMs = getLong(getColumnIndexOrThrow("duration_ms")),
        playbackPositionMs = getColumnIndexOrThrow("playback_position_ms").let { if (isNull(it)) null else getLong(it) },
        playbackCompleted = getInt(getColumnIndexOrThrow("playback_completed")) != 0,
        lastPlayedAt = getLong(getColumnIndexOrThrow("last_played_at")),
        thumbPath = getString(getColumnIndexOrThrow("thumb_path")),
        isInLibrary = getInt(getColumnIndexOrThrow("is_in_library")) != 0,
        originalFileName = getString(getColumnIndexOrThrow("original_file_name")),
        filenameMetadataJson = getString(getColumnIndexOrThrow("filename_metadata_json")),
        nameManuallyEdited = getInt(getColumnIndexOrThrow("name_manually_edited")) != 0,
        detailsJson = getString(getColumnIndexOrThrow("details_json")),
        fileDeleted = getInt(getColumnIndexOrThrow("file_deleted")) != 0
    )

    @Synchronized fun libraryVideos(): List<VideoItem> = readableDatabase.rawQuery(
        "SELECT * FROM videos WHERE is_in_library != 0 ORDER BY added_at DESC", null
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(cursor.toVideoItem())
        }
    }

    @Synchronized fun clearRecentTimestamp(id: Long) {
        writableDatabase.update(
            "videos",
            ContentValues().apply { put("last_played_at", 0L) },
            "id=?",
            arrayOf(id.toString())
        )
    }

    @Synchronized fun clearRecentTimestamps() {
        writableDatabase.execSQL("UPDATE videos SET last_played_at = 0")
    }

    @Synchronized fun replaceVideoSource(
        id: Long,
        uri: String,
        size: String,
        originalFileName: String,
        parsedName: String?,
        filenameMetadataJson: String?,
        durationMs: Long,
        thumbnailPath: String?,
        conflictingVideoId: Long? = null
    ): Boolean {
        val db = writableDatabase
        val current = videoById(id) ?: return false
        val conflictingVideo = conflictingVideoId
            ?.takeIf { it != id }
            ?.let(::videoById)
        if (conflictingVideoId != null && conflictingVideo == null) return false
        val safeDuration = durationMs.coerceAtLeast(0L)
        val position = current.playbackPositionMs?.let { value ->
            if (safeDuration > 0L) value.coerceAtMost((safeDuration - 1L).coerceAtLeast(0L))
            else value
        }
        val progress = when {
            current.status == "watched" || current.playbackCompleted -> 100f
            position != null && safeDuration > 0L ->
                (position.toDouble() * 100.0 / safeDuration).toFloat().coerceIn(0f, 99.9f)
            else -> current.progress
        }
        val values = ContentValues().apply {
            put("uri", uri)
            put("size", size)
            put("original_file_name", originalFileName)
            if (!current.nameManuallyEdited) put("name", parsedName ?: originalFileName)
            put("filename_metadata_json", filenameMetadataJson)
            if (safeDuration > 0L) put("duration_ms", safeDuration)
            if (position != null) put("playback_position_ms", position)
            put("progress", progress)
            if (thumbnailPath != null && current.thumbPath == null) put("thumb_path", thumbnailPath)
            put("is_in_library", 1)
            put("file_deleted", 0)
        }
        db.beginTransaction()
        return try {
            // The current row still owns current.uri, so the conflicting row
            // cannot be moved there first (the UNIQUE constraint would fail).
            // Move it to a temporary unique URI, rebind the current row, then
            // give the retired row the now-vacant old URI. All steps are atomic.
            if (conflictingVideo != null) {
                val temporaryUri = "urn:frame:replace-pending:${conflictingVideo.id}:${java.util.UUID.randomUUID()}"
                val staged = ContentValues().apply { put("uri", temporaryUri) }
                val stagedChanged = db.update(
                    "videos", staged, "id=?", arrayOf(conflictingVideo.id.toString())
                )
                if (stagedChanged != 1) return false
            }
            val changed = db.update("videos", values, "id=?", arrayOf(id.toString()))
            if (changed != 1) return false
            if (conflictingVideo != null) {
                val retired = ContentValues().apply {
                    put("uri", current.uri)
                    put("is_in_library", 0)
                }
                val retiredChanged = db.update(
                    "videos", retired, "id=?", arrayOf(conflictingVideo.id.toString())
                )
                if (retiredChanged != 1) return false
                db.delete(
                    "video_folder_sources", "video_id=?", arrayOf(conflictingVideo.id.toString())
                )
            }
            // A folder scan source describes the old file's location and is no longer valid.
            db.delete("video_folder_sources", "video_id=?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
            true
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized fun updateImportedMediaMetadata(id: Long, thumbnailPath: String?, durationMs: Long) {
        writableDatabase.execSQL(
            """
            UPDATE videos SET
                thumb_path = CASE WHEN thumb_path IS NULL THEN ? ELSE thumb_path END,
                duration_ms = CASE WHEN ? > 0 THEN ? ELSE duration_ms END
            WHERE id = ?
            """.trimIndent(),
            arrayOf(thumbnailPath, durationMs, durationMs, id)
        )
    }

    @Synchronized fun setInLibrary(id: Long, inLibrary: Boolean) {
        writableDatabase.update(
            "videos",
            ContentValues().apply { put("is_in_library", if (inLibrary) 1 else 0) },
            "id=?",
            arrayOf(id.toString())
        )
    }

    @Synchronized fun videoDurationMs(id: Long): Long =
        readableDatabase.rawQuery(
            "SELECT duration_ms FROM videos WHERE id=?",
            arrayOf(id.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }

    @Synchronized fun updatePlayback(
        id: Long,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean,
        lastPlayedAt: Long,
        expectedUri: String? = null
    ) {
        val position = positionMs.coerceAtLeast(0L)
        val completed = if (ended) 1 else 0
        writableDatabase.execSQL(
            """
            UPDATE videos SET
                duration_ms = CASE WHEN ? > 0 THEN ? ELSE duration_ms END,
                progress = CASE
                    WHEN ? = 1 THEN 100.0
                    WHEN status = 'watched' OR (status <> 'playing' AND progress >= 100.0) THEN 100.0
                    WHEN (CASE WHEN ? > 0 THEN ? ELSE duration_ms END) > 0
                        THEN MIN(MAX(?, 0) * 100.0 / (CASE WHEN ? > 0 THEN ? ELSE duration_ms END), 99.9)
                    ELSE progress
                END,
                status = CASE
                    WHEN ? = 1 THEN 'watched'
                    WHEN status = 'watched' OR (status <> 'playing' AND progress >= 100.0) THEN 'watched'
                    WHEN MAX(?, 0) > 0 OR ((CASE WHEN ? > 0 THEN ? ELSE duration_ms END) <= 0 AND progress > 0)
                        THEN 'playing'
                    ELSE status
                END,
                playback_position_ms = CASE WHEN ? = 1 THEN 0 ELSE MAX(?, 0) END,
                playback_completed = ?,
                last_played_at = ?
            WHERE id = ? AND last_played_at < ?
                AND (? IS NULL OR uri = ?)
            """.trimIndent(),
            arrayOf(
                durationMs, durationMs,
                completed,
                durationMs, durationMs, position, durationMs, durationMs,
                completed, position, durationMs, durationMs,
                completed, position, completed, lastPlayedAt, id, lastPlayedAt, expectedUri, expectedUri
            )
        )
    }

    @Synchronized fun upsert(video: VideoItem) {
        val v = ContentValues().apply {
            put("id", video.id); put("uri", video.uri); put("name", video.name)
            put("size", video.size); put("date", video.date); put("added_at", video.addedAt)
            put("progress", video.progress); put("status", video.status); put("is_fav", if (video.isFav) 1 else 0)
            put("category", video.category); put("bg_index", video.bgIndex); put("review", video.review)
            put("rating", video.rating); put("duration_ms", video.durationMs)
            if (video.playbackPositionMs == null) putNull("playback_position_ms") else put("playback_position_ms", video.playbackPositionMs)
            put("playback_completed", if (video.playbackCompleted) 1 else 0)
            put("last_played_at", video.lastPlayedAt); put("thumb_path", video.thumbPath)
            put("is_in_library", if (video.isInLibrary == false) 0 else 1)
            put("original_file_name", video.originalFileName)
            put("filename_metadata_json", video.filenameMetadataJson)
            put("name_manually_edited", if (video.nameManuallyEdited) 1 else 0)
            if (video.detailsJson == null) putNull("details_json") else put("details_json", video.detailsJson)
        }
        writableDatabase.insertWithOnConflict("videos", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Updates editable metadata without writing a potentially stale playback snapshot. */
    @Synchronized fun updateMetadata(video: VideoItem) {
        val values = ContentValues().apply {
            put("name", video.name)
            put("size", video.size)
            put("date", video.date)
            put("added_at", video.addedAt)
            put("is_fav", if (video.isFav) 1 else 0)
            put("category", video.category)
            put("bg_index", video.bgIndex)
            put("review", video.review)
            put("rating", video.rating)
            put("thumb_path", video.thumbPath)
            put("original_file_name", video.originalFileName)
            put("filename_metadata_json", video.filenameMetadataJson)
            put("name_manually_edited", if (video.nameManuallyEdited) 1 else 0)
            if (video.detailsJson == null) putNull("details_json") else put("details_json", video.detailsJson)
        }
        writableDatabase.update("videos", values, "id = ?", arrayOf(video.id.toString()))
    }

    @Synchronized fun updateStatus(id: Long, target: String) {
        when (target) {
            "未看" -> writableDatabase.execSQL(
                "UPDATE videos SET progress = 0, status = 'all', playback_position_ms = 0, playback_completed = 0 WHERE id = ?",
                arrayOf(id)
            )
            "在看" -> writableDatabase.execSQL(
                "UPDATE videos SET status = 'playing' WHERE id = ?",
                arrayOf(id)
            )
            else -> writableDatabase.execSQL(
                """UPDATE videos SET progress = 100, status = 'watched', playback_completed = 1,
                    playback_position_ms = COALESCE(playback_position_ms,
                        CASE WHEN duration_ms > 0 THEN CAST(duration_ms * progress / 100.0 AS INTEGER) ELSE NULL END)
                    WHERE id = ?""",
                arrayOf(id)
            )
        }
    }

    @Synchronized fun updateLibraryState(id: Long, inLibrary: Boolean, fileDeleted: Boolean) {
        writableDatabase.execSQL(
            "UPDATE videos SET is_in_library = ?, file_deleted = ? WHERE id = ?",
            arrayOf(if (inLibrary) 1 else 0, if (fileDeleted) 1 else 0, id)
        )
    }

    @Synchronized fun updateAll(videos: List<VideoItem>) {
        writableDatabase.beginTransaction()
        try {
            videos.forEach(::upsert)
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }

    @Synchronized fun replaceAll(
        videos: List<VideoItem>,
        categories: List<String>,
        reviews: List<ReviewEntry>? = null,
        watchTimes: List<BackupWatchTime> = emptyList(),
        folderSources: List<BackupFolderSource> = emptyList(),
        subtitlePreferences: List<BackupSubtitlePreference> = emptyList(),
        subtitleTracks: List<BackupSubtitleTrack> = emptyList(),
        movieReviews: List<MovieReviewEntry>? = null,
        manualSeriesGroups: List<ManualSeriesGroup> = emptyList(),
        seriesTitleOverrides: Map<String, String> = emptyMap(),
        seriesDetails: Map<String, String?> = emptyMap()
    ) {
        val restoredReviews = reviews ?: videos.filter { it.review.isNotBlank() }.map {
            ReviewEntry(0L, it.id, it.review, it.rating, it.lastPlayedAt.takeIf { time -> time > 0L } ?: it.addedAt)
        }
        require(videos.map { it.id }.distinct().size == videos.size) { "备份影片 ID 重复" }
        require(videos.map { it.uri }.distinct().size == videos.size) { "备份影片 URI 重复" }
        // Explicit backup IDs are required for stable standalone ownership links.
        // Legacy backups without a reviews array synthesize video notes with auto IDs.
        if (reviews != null) {
            require(restoredReviews.all { it.id > 0L } &&
                restoredReviews.map { it.id }.distinct().size == restoredReviews.size) {
                "备份随记 ID 无效或重复"
            }
        }
        require(movieReviews.orEmpty().all { it.id > 0L } &&
            movieReviews.orEmpty().map { it.id }.distinct().size == movieReviews.orEmpty().size) {
            "备份影评 ID 无效或重复"
        }
        val videoIds = videos.mapTo(mutableSetOf()) { it.id }
        val validStandaloneIds = restoredReviews.asSequence()
            .filter { it.videoId == null && it.standaloneGroupId == null && it.id > 0L }
            .map { it.id }
            .toSet()
        require(restoredReviews.all { review ->
            review.content.isNotBlank() &&
                (review.seriesKey == null || (review.seriesKey.isNotBlank() && review.videoId == null && review.standaloneGroupId == null)) &&
                when {
                    review.videoId != null && review.standaloneGroupId != null -> false
                    review.videoId != null -> review.videoId in videoIds
                    review.standaloneGroupId != null ->
                        review.id > 0L && review.standaloneGroupId in validStandaloneIds
                    else -> review.id > 0L
                }
        }) { "备份随记关联无效" }
        require(movieReviews.orEmpty().all { review ->
            review.content.isNotBlank() && if (review.standaloneReviewId == null) {
                review.videoId in videoIds
            } else {
                review.standaloneReviewId > 0L && review.standaloneReviewId in validStandaloneIds
            }
        }) { "备份影评关联无效" }
        require(folderSources.map { it.videoId }.distinct().size == folderSources.size) {
            "备份文件夹来源重复"
        }
        require(folderSources.all {
            it.videoId in videoIds && it.source.treeUri.isNotBlank()
        }) { "备份文件夹来源关联无效" }
        require(subtitlePreferences.map { it.videoId }.distinct().size == subtitlePreferences.size) {
            "备份字幕设置重复"
        }
        require(subtitlePreferences.all {
            it.videoId in videoIds && (it.preference.selectedUri == null || it.preference.selectedUri.isNotBlank())
        }) { "备份字幕设置关联无效" }
        require(subtitleTracks.map { it.videoId to it.track.uri }.distinct().size == subtitleTracks.size) {
            "备份字幕轨道重复"
        }
        require(subtitleTracks.all {
            it.videoId in videoIds && it.track.uri.isNotBlank() && it.track.name.isNotBlank()
        }) { "备份字幕轨道关联无效" }
        require(watchTimes.map { it.videoId to it.dayKey }.distinct().size == watchTimes.size) {
            "备份观看时长记录重复"
        }
        require(watchTimes.all {
            it.dayKey.isNotBlank() && it.durationMs >= 0L && (it.videoId == -1L || it.videoId in videoIds)
        }) { "备份观看时长记录关联无效" }
        require(seriesTitleOverrides.all { (key, title) -> key.isNotBlank() && title.isNotBlank() }) {
            "备份合集标题无效"
        }
        require(manualSeriesGroups.map { it.id }.distinct().size == manualSeriesGroups.size &&
            manualSeriesGroups.all { it.id.isNotBlank() && it.title.isNotBlank() }) {
            "备份手动合集信息无效"
        }
        val manualMemberIds = manualSeriesGroups.flatMap { it.videoIds.orEmpty() }
        val manualAliasKeys = manualSeriesGroups.flatMap { it.recordIdentityKeys.orEmpty() }
        require(manualAliasKeys.distinct().size == manualAliasKeys.size) {
            "备份手动合集记录归属重复"
        }
        require(manualSeriesGroups.all { group ->
            group.videoIds.orEmpty().size >= 2 &&
                group.videoIds.orEmpty().distinct().size == group.videoIds.orEmpty().size &&
                group.recordIdentityKeys.orEmpty().all { it.isNotBlank() } &&
                group.recordIdentityKeys.orEmpty().distinct().size == group.recordIdentityKeys.orEmpty().size
        } && manualMemberIds.distinct().size == manualMemberIds.size && manualMemberIds.all { it in videoIds }) {
            "备份手动合集成员关联无效"
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            fun insertChecked(
                table: String,
                values: ContentValues,
                conflictAlgorithm: Int = SQLiteDatabase.CONFLICT_ABORT
            ) {
                val rowId = db.insertWithOnConflict(table, null, values, conflictAlgorithm)
                check(rowId != -1L) { "写入数据表失败：$table" }
            }
            db.delete("videos", null, null)
            db.delete("video_folder_sources", null, null)
            db.delete("subtitle_preferences", null, null)
            db.delete("subtitle_tracks", null, null)
            db.delete("watch_time_daily", null, null)
            db.delete("reviews", null, null)
            db.delete("movie_reviews", null, null)
            db.delete("manual_series_aliases", null, null)
            db.delete("manual_series_members", null, null)
            db.delete("manual_series_groups", null, null)
            db.delete("series_title_overrides", null, null)
            db.delete("categories", null, null)

            val legacyRatings = restoredReviews
                .filter { it.videoId != null && it.rating > 0 }
                .groupBy { it.videoId!! }
                .mapValues { (_, entries) ->
                    entries.minWithOrNull(compareBy<ReviewEntry> { it.createdAt }.thenBy { it.id })?.rating ?: 0f
                }
            val normalizedVideos = videos.map { video ->
                if (video.rating > 0f) video else video.copy(rating = (legacyRatings[video.id] ?: 0).toFloat())
            }

            normalizedVideos.forEach { video ->
                val values = ContentValues().apply {
                    put("id", video.id); put("uri", video.uri); put("name", video.name)
                    put("size", video.size); put("date", video.date); put("added_at", video.addedAt)
                    put("progress", video.progress); put("status", video.status)
                    put("is_fav", if (video.isFav) 1 else 0); put("category", video.category)
                    put("bg_index", video.bgIndex); put("review", "")
                    put("rating", video.rating.coerceIn(0f, 5f))
                    put("duration_ms", video.durationMs)
                    if (video.playbackPositionMs == null) putNull("playback_position_ms") else put("playback_position_ms", video.playbackPositionMs)
                    put("playback_completed", if (video.playbackCompleted) 1 else 0)
                    put("last_played_at", video.lastPlayedAt)
                    put("thumb_path", video.thumbPath)
                     put("is_in_library", if (video.isInLibrary == false) 0 else 1)
                    put("original_file_name", video.originalFileName)
                    put("filename_metadata_json", video.filenameMetadataJson)
                    put("name_manually_edited", if (video.nameManuallyEdited) 1 else 0)
                    if (video.detailsJson == null) putNull("details_json") else put("details_json", video.detailsJson)
                    put("file_deleted", if (video.fileDeleted) 1 else 0)
                }
                insertChecked("videos", values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            categories.forEachIndexed { index, name ->
                insertChecked("categories", ContentValues().apply {
                    put("name", name); put("position", index)
                })
            }
            folderSources.forEach { entry ->
                insertChecked("video_folder_sources", ContentValues().apply {
                    put("video_id", entry.videoId)
                    put("tree_uri", entry.source.treeUri)
                    put("relative_path", entry.source.relativePath)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            subtitlePreferences.forEach { entry ->
                insertChecked("subtitle_preferences", ContentValues().apply {
                    put("video_id", entry.videoId)
                    if (entry.preference.selectedUri == null) putNull("selected_uri") else put("selected_uri", entry.preference.selectedUri)
                    put("enabled", if (entry.preference.enabled) 1 else 0)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            subtitleTracks.forEach { entry ->
                insertChecked("subtitle_tracks", ContentValues().apply {
                    put("video_id", entry.videoId)
                    put("uri", entry.track.uri)
                    put("display_name", entry.track.name)
                    put("manual", if (entry.track.manual) 1 else 0)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            watchTimes.forEach { entry ->
                if (entry.durationMs > 0L) insertChecked("watch_time_daily", ContentValues().apply {
                    put("video_id", entry.videoId)
                    put("day_key", entry.dayKey)
                    put("duration_ms", entry.durationMs)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            restoredReviews.forEach { review ->
                val values = ContentValues().apply {
                    if (review.id > 0L) put("id", review.id)
                    if (review.videoId == null) putNull("video_id") else put("video_id", review.videoId)
                    put("content", review.content)
                    put("rating", if (review.videoId == null) review.rating.coerceIn(0f, 5f) else 0f)
                    put("created_at", review.createdAt)
                    put("title", review.title)
                    put("cover_path", review.coverPath)
                    if (review.standaloneGroupId == null) putNull("standalone_group_id") else put("standalone_group_id", review.standaloneGroupId)
                    if (review.playbackPositionMs == null) putNull("playback_position_ms") else put("playback_position_ms", review.playbackPositionMs.coerceAtLeast(0L))
                    if (review.detailsJson == null) putNull("details_json") else put("details_json", review.detailsJson)
                    if (review.seriesKey == null) putNull("series_key") else put("series_key", review.seriesKey)
                }
                insertChecked("reviews", values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            movieReviews.orEmpty().forEach { review ->
                val standaloneId = review.standaloneReviewId
                val values = ContentValues().apply {
                        if (review.id > 0L) put("id", review.id)
                        put("video_id", if (standaloneId != null) 0L else review.videoId)
                        put("standalone_review_id", standaloneId)
                        put("title", review.title)
                        put("content", review.content)
                        put("created_at", review.createdAt)
                        put("updated_at", review.updatedAt.coerceAtLeast(review.createdAt))
                        put("cover_path", review.coverPath)
                        put("rating", review.rating.coerceIn(0f, 5f))
                        if (review.scoreJson == null) putNull("score_json") else put("score_json", review.scoreJson)
                    }
                insertChecked("movie_reviews", values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            manualSeriesGroups.forEach { group ->
                insertChecked("manual_series_groups", ContentValues().apply {
                    put("group_id", group.id)
                    put("title", group.title.trim())
                    put("created_at", group.createdAt)
                })
                group.videoIds.forEachIndexed { index, videoId ->
                    insertChecked("manual_series_members", ContentValues().apply {
                        put("group_id", group.id)
                        put("video_id", videoId)
                        put("position", index)
                    })
                }
                group.recordIdentityKeys.orEmpty().distinct().forEach { seriesKey ->
                    insertChecked("manual_series_aliases", ContentValues().apply {
                        put("group_id", group.id)
                        put("series_key", seriesKey)
                    })
                }
            }
            seriesTitleOverrides.forEach { (identityKey, title) ->
                insertChecked("series_title_overrides", ContentValues().apply {
                    put("identity_key", identityKey); put("title", title.trim())
                })
            }
            seriesDetails.forEach { (identityKey, detailsJson) ->
                insertChecked("series_details", ContentValues().apply {
                    put("identity_key", identityKey)
                    if (detailsJson == null) putNull("details_json") else put("details_json", detailsJson)
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized fun reviewById(id: Long): ReviewEntry? =
        readableDatabase.rawQuery(
            "SELECT id, video_id, content, rating, created_at, title, cover_path, standalone_group_id, playback_position_ms, details_json, series_key FROM reviews WHERE id=? LIMIT 1",
            arrayOf(id.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toReviewEntry() else null }

    @Synchronized fun reviewsByStandaloneGroupId(groupId: Long): List<ReviewEntry> =
        readableDatabase.rawQuery(
            "SELECT id, video_id, content, rating, created_at, title, cover_path, standalone_group_id, playback_position_ms, details_json, series_key FROM reviews WHERE standalone_group_id=? ORDER BY created_at DESC, id DESC",
            arrayOf(groupId.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toReviewEntry()) } }

    @Synchronized fun reviewCoverPathsForVideo(videoId: Long): List<String> =
        readableDatabase.rawQuery(
            "SELECT cover_path FROM reviews WHERE video_id=? AND cover_path IS NOT NULL",
            arrayOf(videoId.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    @Synchronized fun allReviews(): List<ReviewEntry> = readableDatabase.rawQuery(
        "SELECT id, video_id, content, rating, created_at, title, cover_path, standalone_group_id, playback_position_ms, details_json, series_key FROM reviews ORDER BY created_at DESC, id DESC", null
    ).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.toReviewEntry()) }
    }

    private fun Cursor.toReviewEntry(): ReviewEntry {
        val videoIdIndex = getColumnIndexOrThrow("video_id")
        return ReviewEntry(
            id = getLong(getColumnIndexOrThrow("id")),
            videoId = if (isNull(videoIdIndex)) null else getLong(videoIdIndex),
            content = getString(getColumnIndexOrThrow("content")),
            rating = getFloat(getColumnIndexOrThrow("rating")),
            createdAt = getLong(getColumnIndexOrThrow("created_at")),
            title = getString(getColumnIndexOrThrow("title")),
            coverPath = getString(getColumnIndexOrThrow("cover_path")),
            standaloneGroupId = getColumnIndexOrThrow("standalone_group_id").let { if (isNull(it)) null else getLong(it) },
            playbackPositionMs = getColumnIndexOrThrow("playback_position_ms").let { if (isNull(it)) null else getLong(it) },
            detailsJson = getString(getColumnIndexOrThrow("details_json")),
            seriesKey = getString(getColumnIndexOrThrow("series_key"))
        )
    }

    @Synchronized fun movieReviewById(id: Long): MovieReviewEntry? =
        readableDatabase.rawQuery(
            "SELECT id, video_id, title, content, created_at, updated_at, standalone_review_id, cover_path, rating, score_json FROM movie_reviews WHERE id=? LIMIT 1",
            arrayOf(id.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toMovieReviewEntry() else null }

    @Synchronized fun movieReviewByStandaloneReviewId(reviewId: Long): MovieReviewEntry? =
        readableDatabase.rawQuery(
            "SELECT id, video_id, title, content, created_at, updated_at, standalone_review_id, cover_path, rating, score_json FROM movie_reviews WHERE standalone_review_id=? LIMIT 1",
            arrayOf(reviewId.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toMovieReviewEntry() else null }

    @Synchronized fun movieReviewCoverPathsForVideo(videoId: Long): List<String> =
        readableDatabase.rawQuery(
            "SELECT cover_path FROM movie_reviews WHERE video_id=? AND standalone_review_id IS NULL AND cover_path IS NOT NULL",
            arrayOf(videoId.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    @Synchronized fun movieReviewCoverPathsForStandaloneReview(reviewId: Long): List<String> =
        readableDatabase.rawQuery(
            "SELECT cover_path FROM movie_reviews WHERE standalone_review_id=? AND cover_path IS NOT NULL",
            arrayOf(reviewId.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    @Synchronized fun allMovieReviews(): List<MovieReviewEntry> = readableDatabase.rawQuery(
        "SELECT id, video_id, title, content, created_at, updated_at, standalone_review_id, cover_path, rating, score_json FROM movie_reviews ORDER BY created_at DESC, id DESC", null
    ).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.toMovieReviewEntry()) }
    }

    @Synchronized fun movieReviewsWithCoverPathPrefix(prefix: String): List<MovieReviewEntry> =
        readableDatabase.rawQuery(
            "SELECT id, video_id, title, content, created_at, updated_at, standalone_review_id, cover_path, rating, score_json FROM movie_reviews WHERE cover_path IS NOT NULL AND instr(cover_path, ?) = 1 ORDER BY created_at DESC, id DESC",
            arrayOf(prefix)
        ).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.toMovieReviewEntry()) }
        }

    private fun Cursor.toMovieReviewEntry(): MovieReviewEntry = MovieReviewEntry(
        id = getLong(getColumnIndexOrThrow("id")),
        videoId = getLong(getColumnIndexOrThrow("video_id")),
        title = getString(getColumnIndexOrThrow("title")),
        content = getString(getColumnIndexOrThrow("content")),
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
        standaloneReviewId = getColumnIndexOrThrow("standalone_review_id").let { if (isNull(it)) null else getLong(it) },
        coverPath = getColumnIndexOrThrow("cover_path").let { if (isNull(it)) null else getString(it) },
        rating = getFloat(getColumnIndexOrThrow("rating")),
        scoreJson = getColumnIndexOrThrow("score_json").let { if (isNull(it)) null else getString(it) }
    )

    @Synchronized fun isAssetPathReferenced(path: String): Boolean =
        readableDatabase.rawQuery(
            """
            SELECT EXISTS(
                SELECT 1 FROM videos WHERE thumb_path=?
                UNION ALL SELECT 1 FROM reviews WHERE cover_path=?
                UNION ALL SELECT 1 FROM movie_reviews WHERE cover_path=?
            )
            """.trimIndent(),
            arrayOf(path, path, path)
        ).use { cursor -> cursor.moveToFirst() && cursor.getInt(0) != 0 }

    @Synchronized fun addMovieReview(videoId: Long, title: String, content: String, now: Long, coverPath: String?, rating: Float, scoreJson: String? = null): Long {
        val values = ContentValues().apply {
            put("video_id", videoId)
            put("title", title)
            put("content", content)
            put("created_at", now)
            put("updated_at", now)
            put("cover_path", coverPath)
            put("rating", rating.coerceIn(0f, 5f))
            if (scoreJson == null) putNull("score_json") else put("score_json", scoreJson)
        }
        return writableDatabase.insert("movie_reviews", null, values)
    }

    @Synchronized fun addStandaloneMovieReview(standaloneReviewId: Long, title: String, content: String, now: Long, scoreJson: String? = null): Long {
        val values = ContentValues().apply {
            put("video_id", 0L)
            put("standalone_review_id", standaloneReviewId)
            put("title", title)
            put("content", content)
            put("created_at", now)
            put("updated_at", now)
            putNull("cover_path")
            put("rating", 0f)
            if (scoreJson == null) putNull("score_json") else put("score_json", scoreJson)
        }
        return writableDatabase.insert("movie_reviews", null, values)
    }

    @Synchronized fun updateMovieReviewCover(id: Long, coverPath: String?) {
        writableDatabase.update(
            "movie_reviews",
            ContentValues().apply { if (coverPath == null) putNull("cover_path") else put("cover_path", coverPath) },
            "id=?",
            arrayOf(id.toString())
        )
    }

    @Synchronized fun updateMovieReviewRating(videoId: Long, rating: Float) {
        writableDatabase.update(
            "movie_reviews",
            ContentValues().apply { put("rating", rating.coerceIn(0f, 5f)) },
            "video_id=? AND standalone_review_id IS NULL",
            arrayOf(videoId.toString())
        )
    }

    @Synchronized fun updateStandaloneReviewRating(id: Long, rating: Float) {
        writableDatabase.update(
            "reviews",
            ContentValues().apply { put("rating", rating.coerceIn(0f, 5f)) },
            "id=? AND video_id IS NULL AND standalone_group_id IS NULL",
            arrayOf(id.toString())
        )
    }

    @Synchronized fun updateMovieReview(id: Long, title: String, content: String, updatedAt: Long) {
        val values = ContentValues().apply {
            put("title", title)
            put("content", content)
            put("updated_at", updatedAt)
        }
        writableDatabase.update("movie_reviews", values, "id=?", arrayOf(id.toString()))
    }

    @Synchronized fun updateMovieReviewWithScores(id: Long, title: String, content: String, updatedAt: Long, scoreJson: String?) {
        val values = ContentValues().apply {
            put("title", title)
            put("content", content)
            put("updated_at", updatedAt)
            if (scoreJson == null) putNull("score_json") else put("score_json", scoreJson)
        }
        writableDatabase.update("movie_reviews", values, "id=?", arrayOf(id.toString()))
    }

    @Synchronized fun updateMovieReviewScores(id: Long, scoreJson: String?, updatedAt: Long) {
        val values = ContentValues().apply {
            if (scoreJson == null) putNull("score_json") else put("score_json", scoreJson)
            put("updated_at", updatedAt)
        }
        writableDatabase.update("movie_reviews", values, "id=?", arrayOf(id.toString()))
    }

    @Synchronized fun deleteMovieReview(id: Long) {
        writableDatabase.delete("movie_reviews", "id=?", arrayOf(id.toString()))
    }

    @Synchronized fun updateStandaloneMovieReviewTitle(standaloneReviewId: Long, title: String) {
        writableDatabase.update(
            "movie_reviews",
            ContentValues().apply { put("title", title) },
            "standalone_review_id=?",
            arrayOf(standaloneReviewId.toString())
        )
    }

    @Synchronized fun deleteStandaloneMovieReviews(standaloneReviewId: Long) {
        writableDatabase.delete("movie_reviews", "standalone_review_id=?", arrayOf(standaloneReviewId.toString()))
    }

    @Synchronized fun addReview(videoId: Long?, content: String, rating: Float, createdAt: Long, title: String = "", coverPath: String? = null, standaloneGroupId: Long? = null, playbackPositionMs: Long? = null, seriesKey: String? = null): Long {
        val values = ContentValues().apply {
            if (videoId == null) putNull("video_id") else put("video_id", videoId)
            put("content", content)
            put("rating", rating.coerceIn(0f, 5f))
            put("created_at", createdAt)
            put("title", title)
            put("cover_path", coverPath)
            if (standaloneGroupId == null) putNull("standalone_group_id") else put("standalone_group_id", standaloneGroupId)
            if (playbackPositionMs == null) putNull("playback_position_ms") else put("playback_position_ms", playbackPositionMs.coerceAtLeast(0L))
            if (seriesKey == null) putNull("series_key") else put("series_key", seriesKey)
        }
        return writableDatabase.insert("reviews", null, values)
    }

    @Synchronized fun updateReview(id: Long, videoId: Long?, content: String, rating: Float, title: String = "", coverPath: String? = null, standaloneGroupId: Long? = null, seriesKey: String? = null) {
        val values = ContentValues().apply {
            if (videoId == null) putNull("video_id") else put("video_id", videoId)
            put("content", content)
            put("rating", rating.coerceIn(0f, 5f))
            put("title", title)
            put("cover_path", coverPath)
            if (standaloneGroupId == null) putNull("standalone_group_id") else put("standalone_group_id", standaloneGroupId)
            if (seriesKey == null) putNull("series_key") else put("series_key", seriesKey)
        }
        writableDatabase.update("reviews", values, "id=?", arrayOf(id.toString()))
    }

    @Synchronized fun updateStandaloneReviewDetails(id: Long, detailsJson: String?) {
        val values = ContentValues().apply {
            if (detailsJson == null) putNull("details_json") else put("details_json", detailsJson)
        }
        writableDatabase.update(
            "reviews",
            values,
            "id=? AND video_id IS NULL AND standalone_group_id IS NULL",
            arrayOf(id.toString())
        )
    }

    @Synchronized fun deleteReview(id: Long) {
        writableDatabase.delete("reviews", "id=?", arrayOf(id.toString()))
    }

    @Synchronized fun saveVideoFolderSource(videoId: Long, source: VideoFolderSource) {
        writableDatabase.insertWithOnConflict(
            "video_folder_sources", null,
            ContentValues().apply {
                put("video_id", videoId)
                put("tree_uri", source.treeUri)
                put("relative_path", source.relativePath)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized fun videoFolderSource(videoId: Long): VideoFolderSource? =
        readableDatabase.rawQuery(
            "SELECT tree_uri, relative_path FROM video_folder_sources WHERE video_id=?",
            arrayOf(videoId.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) VideoFolderSource(cursor.getString(0), cursor.getString(1)) else null
        }

    @Synchronized fun saveSubtitlePreference(videoId: Long, preference: SubtitlePreference) {
        writableDatabase.insertWithOnConflict(
            "subtitle_preferences", null,
            ContentValues().apply {
                put("video_id", videoId)
                if (preference.selectedUri == null) putNull("selected_uri") else put("selected_uri", preference.selectedUri)
                put("enabled", if (preference.enabled) 1 else 0)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized fun subtitlePreference(videoId: Long): SubtitlePreference =
        readableDatabase.rawQuery(
            "SELECT selected_uri, enabled FROM subtitle_preferences WHERE video_id=?",
            arrayOf(videoId.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) SubtitlePreference(
                selectedUri = if (cursor.isNull(0)) null else cursor.getString(0),
                enabled = cursor.getInt(1) != 0
            ) else SubtitlePreference()
        }

    @Synchronized fun saveSubtitleTrack(videoId: Long, track: SubtitleTrackEntry) {
        writableDatabase.insertWithOnConflict(
            "subtitle_tracks", null,
            ContentValues().apply {
                put("video_id", videoId)
                put("uri", track.uri)
                put("display_name", track.name)
                put("manual", if (track.manual) 1 else 0)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized fun subtitleTracks(videoId: Long): List<SubtitleTrackEntry> =
        readableDatabase.rawQuery(
            "SELECT uri, display_name, manual FROM subtitle_tracks WHERE video_id=? ORDER BY display_name COLLATE NOCASE",
            arrayOf(videoId.toString())
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(
                    SubtitleTrackEntry(cursor.getString(0), cursor.getString(1), cursor.getInt(2) != 0)
                )
            }
        }

    @Synchronized fun allWatchTimes(): List<BackupWatchTime> =
        readableDatabase.rawQuery("SELECT video_id, day_key, duration_ms FROM watch_time_daily ORDER BY day_key, video_id", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(BackupWatchTime(cursor.getLong(0), cursor.getString(1), cursor.getLong(2))) }
        }

    @Synchronized fun folderSources(videoIds: Collection<Long>): List<BackupFolderSource> {
        if (videoIds.isEmpty()) return emptyList()
        return videoIds.distinct().chunked(900).flatMap { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            readableDatabase.rawQuery(
                "SELECT video_id, tree_uri, relative_path FROM video_folder_sources WHERE video_id IN ($placeholders)",
                chunk.map(Long::toString).toTypedArray()
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(
                        BackupFolderSource(
                            cursor.getLong(0),
                            VideoFolderSource(cursor.getString(1), cursor.getString(2))
                        )
                    )
                }
            }
        }
    }

    @Synchronized fun videosWithRecords(): List<VideoItem> =
        readableDatabase.rawQuery(
            "SELECT * FROM videos WHERE id IN (SELECT DISTINCT video_id FROM reviews WHERE video_id IS NOT NULL) ORDER BY added_at DESC",
            null
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.toVideoItem()) } }

    @Synchronized fun allFolderSources(): List<BackupFolderSource> =
        readableDatabase.rawQuery("SELECT video_id, tree_uri, relative_path FROM video_folder_sources", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(BackupFolderSource(cursor.getLong(0), VideoFolderSource(cursor.getString(1), cursor.getString(2)))) }
        }

    @Synchronized fun allSubtitlePreferences(): List<BackupSubtitlePreference> =
        readableDatabase.rawQuery("SELECT video_id, selected_uri, enabled FROM subtitle_preferences", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(BackupSubtitlePreference(cursor.getLong(0), SubtitlePreference(if (cursor.isNull(1)) null else cursor.getString(1), cursor.getInt(2) != 0))) }
        }

    @Synchronized fun allSubtitleTracks(): List<BackupSubtitleTrack> =
        readableDatabase.rawQuery("SELECT video_id, uri, display_name, manual FROM subtitle_tracks", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(BackupSubtitleTrack(cursor.getLong(0), SubtitleTrackEntry(cursor.getString(1), cursor.getString(2), cursor.getInt(3) != 0))) }
        }

    @Synchronized fun addWatchTime(videoId: Long, dayKey: String, durationMs: Long) {
        if (durationMs <= 0L) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (videoId != -1L) {
                val videoExists = db.rawQuery(
                    "SELECT 1 FROM videos WHERE id = ?",
                    arrayOf(videoId.toString())
                ).use { cursor -> cursor.moveToFirst() }
                if (!videoExists) {
                    db.setTransactionSuccessful()
                    return
                }
            }
            val existing = db.rawQuery(
                "SELECT duration_ms FROM watch_time_daily WHERE video_id = ? AND day_key = ?",
                arrayOf(videoId.toString(), dayKey)
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
            db.insertWithOnConflict(
                "watch_time_daily",
                null,
                ContentValues().apply {
                    put("video_id", videoId)
                    put("day_key", dayKey)
                    put("duration_ms", existing + durationMs)
                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized fun watchTimeSince(firstDayKey: String): Long = readableDatabase.rawQuery(
        "SELECT COALESCE(SUM(duration_ms), 0) FROM watch_time_daily WHERE day_key >= ?",
        arrayOf(firstDayKey)
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }

    @Synchronized fun clearWatchTimeForVideo(videoId: Long) {
        writableDatabase.delete("watch_time_daily", "video_id=?", arrayOf(videoId.toString()))
    }

    @Synchronized fun clearWatchTime() {
        writableDatabase.delete("watch_time_daily", null, null)
    }

    @Synchronized fun deleteRecordData(videoId: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("reviews", "video_id=?", arrayOf(videoId.toString()))
            db.delete("movie_reviews", "video_id=? AND standalone_review_id IS NULL", arrayOf(videoId.toString()))
            db.update(
                "videos",
                ContentValues().apply { put("rating", 0f) },
                "id=?",
                arrayOf(videoId.toString())
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized fun delete(id: Long) {
        // Keep the video row and all record data so non-record actions cannot hide its record card.
        writableDatabase.update(
            "videos",
            ContentValues().apply { put("is_in_library", 0) },
            "id=?",
            arrayOf(id.toString())
        )
    }
    @Synchronized fun clear() {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("reviews", null, null)
            writableDatabase.delete("movie_reviews", null, null)
            writableDatabase.delete("manual_series_aliases", null, null)
            writableDatabase.delete("manual_series_members", null, null)
            writableDatabase.delete("manual_series_groups", null, null)
            writableDatabase.delete("series_title_overrides", null, null)
            writableDatabase.delete("series_details", null, null)
            writableDatabase.delete("videos", null, null)
            writableDatabase.delete("video_folder_sources", null, null)
            writableDatabase.delete("subtitle_preferences", null, null)
            writableDatabase.delete("subtitle_tracks", null, null)
            writableDatabase.delete("watch_time_daily", null, null)
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }


    @Synchronized fun manualSeriesGroups(): List<ManualSeriesGroup> {
        val db = readableDatabase
        val headers = db.rawQuery(
            "SELECT group_id, title, created_at FROM manual_series_groups ORDER BY created_at, group_id",
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(
                    Triple(cursor.getString(0), cursor.getString(1), cursor.getLong(2))
                )
            }
        }
        if (headers.isEmpty()) return emptyList()
        val membersByGroup = mutableMapOf<String, MutableList<Pair<Int, Long>>>()
        db.rawQuery(
            "SELECT group_id, position, video_id FROM manual_series_members ORDER BY group_id, position",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                membersByGroup.getOrPut(cursor.getString(0)) { mutableListOf() } +=
                    cursor.getInt(1) to cursor.getLong(2)
            }
        }
        val aliasesByGroup = mutableMapOf<String, MutableList<String>>()
        db.rawQuery(
            "SELECT group_id, series_key FROM manual_series_aliases ORDER BY group_id, series_key",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                aliasesByGroup.getOrPut(cursor.getString(0)) { mutableListOf() } += cursor.getString(1)
            }
        }
        return headers.mapNotNull { (id, title, createdAt) ->
            val memberIds = membersByGroup[id].orEmpty().sortedBy { it.first }.map { it.second }
            if (memberIds.size < 2) null
            else ManualSeriesGroup(id, title, memberIds, aliasesByGroup[id].orEmpty(), createdAt)
        }
    }

    @Synchronized fun mergeManualSeries(
        title: String,
        videoIds: List<Long>,
        automaticRecordIdentityKeys: List<String> = emptyList()
    ): ManualSeriesGroup {
        val cleanTitle = title.trim()
        val orderedIds = videoIds.distinct()
        require(cleanTitle.isNotBlank()) { "合集名称不能为空" }
        require(orderedIds.size >= 2) { "至少选择两个视频才能合并" }
        val db = writableDatabase
        db.beginTransaction()
        try {
            val placeholders = orderedIds.joinToString(",") { "?" }
            val existingCount = db.rawQuery(
                "SELECT COUNT(*) FROM videos WHERE id IN ($placeholders)",
                orderedIds.map { it.toString() }.toTypedArray()
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
            require(existingCount == orderedIds.size) { "部分视频已不存在，无法合并" }

            val oldGroupIds = db.rawQuery(
                "SELECT DISTINCT group_id FROM manual_series_members WHERE video_id IN ($placeholders)",
                orderedIds.map { it.toString() }.toTypedArray()
            ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

            // Preserve member details before changing the manual-series membership.
            // Details from fully absorbed automatic/manual groups are included as well.
            val selectedIds = orderedIds.toSet()
            val inheritedDetailDrafts = mutableListOf<VideoDetailsDraft>()
            orderedIds.forEach { videoId ->
                db.rawQuery(
                    "SELECT details_json FROM videos WHERE id=?",
                    arrayOf(videoId.toString())
                ).use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getString(0)?.let { inheritedDetailDrafts += VideoDetailsDraft.fromJson(it) }
                    }
                }
            }
            automaticRecordIdentityKeys.filter { it.isNotBlank() }.distinct().forEach { identityKey ->
                db.rawQuery(
                    "SELECT details_json FROM series_details WHERE identity_key=?",
                    arrayOf(identityKey)
                ).use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getString(0)?.let { inheritedDetailDrafts += VideoDetailsDraft.fromJson(it) }
                    }
                }
            }
            oldGroupIds.forEach { oldGroupId ->
                val oldMemberIds = db.rawQuery(
                    "SELECT video_id FROM manual_series_members WHERE group_id=? ORDER BY position",
                    arrayOf(oldGroupId)
                ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getLong(0)) } }
                if (oldMemberIds.isNotEmpty() && oldMemberIds.all { it in selectedIds }) {
                    db.rawQuery(
                        "SELECT details_json FROM series_details WHERE identity_key=?",
                        arrayOf("manual:$oldGroupId")
                    ).use { cursor ->
                        if (cursor.moveToFirst()) {
                            cursor.getString(0)?.let { inheritedDetailDrafts += VideoDetailsDraft.fromJson(it) }
                        }
                    }
                }
            }
            val inheritedDetailsJson = VideoDetailsDraft.toJson(VideoDetailsDraft.merge(inheritedDetailDrafts))
            val aliases = automaticRecordIdentityKeys.filter { it.isNotBlank() }.toMutableSet()
            oldGroupIds.forEach { oldGroupId ->
                val oldMemberIds = db.rawQuery(
                    "SELECT video_id FROM manual_series_members WHERE group_id=? ORDER BY position",
                    arrayOf(oldGroupId)
                ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getLong(0)) } }
                if (oldMemberIds.isNotEmpty() && oldMemberIds.all { it in orderedIds }) {
                    aliases += "manual:$oldGroupId"
                    db.rawQuery(
                        "SELECT series_key FROM manual_series_aliases WHERE group_id=?",
                        arrayOf(oldGroupId)
                    ).use { cursor -> while (cursor.moveToNext()) aliases += cursor.getString(0) }
                }
                db.delete(
                    "manual_series_members",
                    "group_id=? AND video_id IN ($placeholders)",
                    (listOf(oldGroupId) + orderedIds.map { it.toString() }).toTypedArray()
                )
                val remaining = db.rawQuery(
                    "SELECT COUNT(*) FROM manual_series_members WHERE group_id=?",
                    arrayOf(oldGroupId)
                ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
                if (remaining < 2) {
                    db.delete("manual_series_aliases", "group_id=?", arrayOf(oldGroupId))
                    db.delete("manual_series_members", "group_id=?", arrayOf(oldGroupId))
                    db.delete("manual_series_groups", "group_id=?", arrayOf(oldGroupId))
                }
            }

            val groupId = java.util.UUID.randomUUID().toString()
            val createdAt = System.currentTimeMillis()
            db.insertOrThrow("manual_series_groups", null, ContentValues().apply {
                put("group_id", groupId)
                put("title", cleanTitle)
                put("created_at", createdAt)
            })
            orderedIds.forEachIndexed { index, videoId ->
                db.insertOrThrow("manual_series_members", null, ContentValues().apply {
                    put("group_id", groupId)
                    put("video_id", videoId)
                    put("position", index)
                })
            }
            aliases.forEach { seriesKey ->
                db.insertOrThrow("manual_series_aliases", null, ContentValues().apply {
                    put("group_id", groupId)
                    put("series_key", seriesKey)
                })
            }
            if (inheritedDetailsJson != null) {
                db.insertOrThrow("series_details", null, ContentValues().apply {
                    put("identity_key", "manual:$groupId")
                    put("details_json", inheritedDetailsJson)
                })
                db.update(
                    "videos",
                    ContentValues().apply { putNull("details_json") },
                    "id IN ($placeholders)",
                    orderedIds.map { it.toString() }.toTypedArray()
                )
            }
            db.setTransactionSuccessful()
            return ManualSeriesGroup(groupId, cleanTitle, orderedIds, aliases.toList(), createdAt)
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized fun renameManualSeries(groupId: String, title: String): Boolean {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return false
        return writableDatabase.update(
            "manual_series_groups",
            ContentValues().apply { put("title", cleanTitle) },
            "group_id=?",
            arrayOf(groupId)
        ) == 1
    }

    @Synchronized fun seriesTitleOverrides(): Map<String, String> =
        readableDatabase.rawQuery("SELECT identity_key, title FROM series_title_overrides", null).use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getString(1)) }
        }

    @Synchronized fun saveSeriesTitleOverride(identityKey: String, title: String): Boolean {
        val key = identityKey.trim(); val cleanTitle = title.trim()
        if (key.isBlank() || cleanTitle.isBlank()) return false
        return writableDatabase.insertWithOnConflict("series_title_overrides", null,
            ContentValues().apply { put("identity_key", key); put("title", cleanTitle) },
            SQLiteDatabase.CONFLICT_REPLACE) != -1L
    }


    @Synchronized fun seriesDetails(): Map<String, String?> =
        readableDatabase.rawQuery("SELECT identity_key, details_json FROM series_details", null).use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getString(1)) }
        }

    @Synchronized fun seriesDetails(identityKey: String): String? =
        readableDatabase.rawQuery("SELECT details_json FROM series_details WHERE identity_key=?", arrayOf(identityKey)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    @Synchronized fun saveSeriesDetails(identityKey: String, detailsJson: String?): Boolean {
        val key = identityKey.trim()
        if (key.isBlank()) return false
        return writableDatabase.insertWithOnConflict("series_details", null,
            ContentValues().apply { put("identity_key", key); if (detailsJson == null) putNull("details_json") else put("details_json", detailsJson) },
            SQLiteDatabase.CONFLICT_REPLACE) != -1L
    }

    /** Clears legacy per-video detail fields for the supplied series members only. */
    @Synchronized fun clearVideoDetails(videoIds: Collection<Long>): Int {
        val ids = videoIds.distinct()
        if (ids.isEmpty()) return 0
        val placeholders = ids.joinToString(",") { "?" }
        return writableDatabase.update(
            "videos",
            ContentValues().apply { putNull("details_json") },
            "id IN ($placeholders)",
            ids.map { it.toString() }.toTypedArray()
        )
    }

    @Synchronized fun dissolveManualSeries(groupId: String): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        return try {
            db.delete("series_title_overrides", "identity_key=?", arrayOf("manual:$groupId"))
            db.delete("series_details", "identity_key=?", arrayOf("manual:$groupId"))
            db.delete("manual_series_aliases", "group_id=?", arrayOf(groupId))
            db.delete("manual_series_members", "group_id=?", arrayOf(groupId))
            val changed = db.delete("manual_series_groups", "group_id=?", arrayOf(groupId)) == 1
            db.setTransactionSuccessful()
            changed
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized fun categories(): List<String> = readableDatabase.rawQuery(
        "SELECT name FROM categories ORDER BY position", null
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    @Synchronized fun saveCategories(names: List<String>) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("categories", null, null)
            names.filterNot { it == "全部" }.distinct().forEachIndexed { index, name ->
                writableDatabase.insert("categories", null, ContentValues().apply {
                    put("name", name); put("position", index)
                })
            }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }
}