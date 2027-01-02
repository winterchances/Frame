package com.frame.cinema

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VideoStoreIntegrationTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.deleteDatabase(DATABASE_NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun upgradesVersionOneDatabaseThroughAllSchemaMigrations() {
        val legacyDb = context.openOrCreateDatabase(DATABASE_NAME, Context.MODE_PRIVATE, null)
        legacyDb.execSQL(
            """
            CREATE TABLE videos (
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
                last_played_at INTEGER NOT NULL DEFAULT 0,
                thumb_path TEXT
            )
            """.trimIndent()
        )
        legacyDb.execSQL("CREATE TABLE categories (name TEXT PRIMARY KEY NOT NULL, position INTEGER NOT NULL)")
        legacyDb.execSQL("INSERT INTO categories(name, position) VALUES('全部分类', 0)")
        legacyDb.execSQL(
            """
            INSERT INTO videos(
                id, uri, name, size, date, added_at, progress, status,
                category, review, rating, duration_ms, last_played_at
            ) VALUES(7, 'content://video/7', '一代影片', '8 MB', '2023-01-01',
                1000, 18, 'playing', '全部分类', '迁移前随记', 4, 60000, 2000)
            """.trimIndent()
        )
        legacyDb.version = 1
        legacyDb.close()

        val upgradedStore = VideoStore(context)
        try {
            val migratedVideo = upgradedStore.allVideos().single()
            val migratedReview = upgradedStore.allReviews().single()

            assertEquals(26, upgradedStore.readableDatabase.version)
            assertEquals("一代影片", migratedVideo.name)
            assertEquals(4f, migratedVideo.rating, 0.001f)
            assertEquals(18f, migratedVideo.progress, 0.001f)
            assertFalse(migratedVideo.fileDeleted)
            assertNull(migratedVideo.playbackPositionMs)
            assertEquals("迁移前随记", migratedReview.content)
            assertEquals(0f, migratedReview.rating, 0.001f)
            assertNull(migratedReview.detailsJson)

            assertEquals(listOf(7L), upgradedStore.libraryVideos().map { it.id })
            upgradedStore.addWatchTime(7L, "2023-01-01", 3000L)
            assertEquals(
                listOf(BackupWatchTime(7L, "2023-01-01", 3000L)),
                upgradedStore.allWatchTimes()
            )
            assertTrue(upgradedStore.subtitlePreference(7L).enabled)
        } finally {
            upgradedStore.close()
        }
    }

    @Test
    fun invalidBackupAssetDoesNotReplaceExistingDatabaseContents() {
        val store = VideoStore(context)
        try {
            store.replaceAll(
                videos = listOf(video(1L)),
                categories = listOf("我的最爱", "原分类", "全部分类")
            )
            val repository = NativeLibraryRepository(context)
            val invalidAsset = BackupAsset(
                kind = "video_thumbnail",
                ownerId = 2L,
                dataBase64 = "%%%not-base64%%%"
            )

            val failure = runCatching {
                repository.replaceAll(
                    items = listOf(video(2L)),
                    reviews = emptyList(),
                    categories = listOf("我的最爱", "新分类", "全部分类"),
                    assets = listOf(invalidAsset)
                )
            }.exceptionOrNull()

            assertTrue("Invalid image data must reject the backup before database replacement", failure is BackupAssetException)
            assertEquals(listOf(1L), store.allVideos().map { it.id })
            assertEquals(listOf("我的最爱", "原分类", "全部分类"), store.categories())
            val thumbnailDirectory = java.io.File(context.filesDir, "video-thumbnails")
            assertTrue(thumbnailDirectory.listFiles().orEmpty().isEmpty())
        } finally {
            store.close()
        }
    }

    @Test
    fun upgradingVersion18PreservesVideoAndAddsFileDeletedDefault() {
        val legacyDb = context.openOrCreateDatabase(DATABASE_NAME, Context.MODE_PRIVATE, null)
        legacyDb.execSQL(
            """
            CREATE TABLE videos (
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
                details_json TEXT
            )
            """.trimIndent()
        )
        legacyDb.execSQL(
            """
            CREATE TABLE reviews (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                video_id INTEGER,
                content TEXT NOT NULL,
                rating INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                cover_path TEXT,
                standalone_group_id INTEGER,
                playback_position_ms INTEGER,
                details_json TEXT
            )
            """.trimIndent()
        )
        legacyDb.execSQL(
            """
            CREATE TABLE movie_reviews (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                video_id INTEGER NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                standalone_review_id INTEGER,
                cover_path TEXT,
                rating REAL NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        legacyDb.insertOrThrow(
            "videos",
            null,
            ContentValues().apply {
                put("id", 73L)
                put("uri", "content://video/73")
                put("name", "旧版本影片")
                put("size", "120 MB")
                put("date", "2026-01-01")
                put("added_at", 100L)
                put("progress", 37.5f)
                put("status", "playing")
                put("category", "旧分类")
                put("duration_ms", 120_000L)
                put("playback_position_ms", 45_000L)
                put("last_played_at", 200L)
                put("name_manually_edited", 1)
                put("details_json", """{"type":"电影"}""")
            }
        )
        legacyDb.version = 18
        legacyDb.close()

        val upgradedStore = VideoStore(context)
        try {
            val restored = upgradedStore.allVideos().single()
            assertEquals(73L, restored.id)
            assertEquals("旧版本影片", restored.name)
            assertEquals(37.5f, restored.progress, 0.001f)
            assertEquals(45_000L, restored.playbackPositionMs)
            assertEquals("旧分类", restored.category)
            assertEquals("""{"type":"电影"}""", restored.detailsJson)
            assertFalse(restored.fileDeleted)
            assertEquals(listOf(73L), upgradedStore.libraryVideos().map { it.id })
            assertEquals(26, upgradedStore.readableDatabase.version)
        } finally {
            upgradedStore.close()
        }
    }

    @Test
    fun seriesJournalIdentitySurvivesDatabaseAndBackupReplacement() {
        val store = VideoStore(context)
        try {
            val seriesKey = "folder:content://tree/series/works"
            store.replaceAll(
                videos = listOf(video(901L)),
                categories = listOf("我的最爱", "全部分类"),
                reviews = listOf(
                    ReviewEntry(
                        id = 902L,
                        videoId = null,
                        content = "整部作品的感想",
                        createdAt = 1_700_000_000_000L,
                        title = "作品标题",
                        seriesKey = seriesKey
                    )
                )
            )

            assertEquals(seriesKey, store.allReviews().single().seriesKey)
            assertEquals(seriesKey, store.reviewById(902L)?.seriesKey)
        } finally {
            store.close()
        }
    }

    @Test
    fun upgradingVersion24AddsSeriesDetailsWithoutChangingExistingData() {
        val initialStore = VideoStore(context)
        initialStore.upsert(video(724L))
        initialStore.close()

        val version24Db = context.openOrCreateDatabase(DATABASE_NAME, Context.MODE_PRIVATE, null)
        version24Db.execSQL("DROP TABLE IF EXISTS series_details")
        version24Db.execSQL("""
            CREATE TABLE movie_reviews_v24 (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                video_id INTEGER NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                standalone_review_id INTEGER,
                cover_path TEXT,
                rating REAL NOT NULL DEFAULT 0
            )
        """.trimIndent())
        version24Db.execSQL("""
            INSERT INTO movie_reviews_v24(
                id, video_id, title, content, created_at, updated_at,
                standalone_review_id, cover_path, rating
            )
            SELECT id, video_id, title, content, created_at, updated_at,
                   standalone_review_id, cover_path, rating
            FROM movie_reviews
        """.trimIndent())
        version24Db.execSQL("DROP TABLE movie_reviews")
        version24Db.execSQL("ALTER TABLE movie_reviews_v24 RENAME TO movie_reviews")
        version24Db.version = 24
        version24Db.close()

        val upgradedStore = VideoStore(context)
        try {
            assertEquals(26, upgradedStore.readableDatabase.version)
            assertEquals(listOf(724L), upgradedStore.allVideos().map { it.id })
            upgradedStore.saveSeriesDetails("folder:test-series", """{"type":"剧集"}""")
            assertEquals("""{"type":"剧集"}""", upgradedStore.seriesDetails("folder:test-series"))
        } finally {
            upgradedStore.close()
        }
    }

    @Test
    fun openingNewerDatabaseFailsSafelyWithoutDeletingItsData() {
        val newerDb = context.openOrCreateDatabase(DATABASE_NAME, Context.MODE_PRIVATE, null)
        newerDb.execSQL("CREATE TABLE preserved_data (value TEXT NOT NULL)")
        newerDb.execSQL("INSERT INTO preserved_data(value) VALUES ('keep-me')")
        newerDb.version = 26
        newerDb.close()

        var downgradeRejected = false
        val store = VideoStore(context)
        try {
            store.allVideos()
        } catch (_: SQLiteException) {
            downgradeRejected = true
        } finally {
            store.close()
        }

        assertTrue("SQLiteOpenHelper must reject an unsupported downgrade", downgradeRejected)
        val verifyDb = context.openOrCreateDatabase(DATABASE_NAME, Context.MODE_PRIVATE, null)
        try {
            assertEquals(26, verifyDb.version)
            verifyDb.rawQuery("SELECT value FROM preserved_data", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("keep-me", cursor.getString(0))
            }
        } finally {
            verifyDb.close()
        }
    }

    @Test
    fun replaceAllRestoresLinkedRecordsAndAuxiliaryLibraryData() {
        val store = VideoStore(context)
        try {
            val video = video(41L).copy(
                progress = 42.5f,
                status = "playing",
                durationMs = 240_000L,
                playbackPositionMs = 102_000L,
                lastPlayedAt = 900L,
                isInLibrary = false,
                fileDeleted = true,
                detailsJson = """{"type":"电影"}"""
            )
            val timestampNote = ReviewEntry(
                id = 51L,
                videoId = 41L,
                content = "时间点随记",
                createdAt = 700L,
                playbackPositionMs = 102_000L
            )
            val standaloneRoot = ReviewEntry(
                id = 52L,
                videoId = null,
                content = "独立记录正文",
                createdAt = 800L,
                title = "独立记录标题",
                detailsJson = """{"tags":["收藏"]}"""
            )
            val movieReviews = listOf(
                MovieReviewEntry(
                    id = 61L,
                    videoId = 41L,
                    title = "影片影评",
                    content = "影片影评正文",
                    createdAt = 600L,
                    updatedAt = 650L,
                    rating = 4.5f
                ),
                MovieReviewEntry(
                    id = 62L,
                    videoId = 0L,
                    title = "独立记录标题",
                    content = "独立影评正文",
                    createdAt = 810L,
                    updatedAt = 820L,
                    standaloneReviewId = 52L
                )
            )
            val watchTimes = listOf(BackupWatchTime(41L, "2026-12-01", 12_000L))
            val folderSources = listOf(
                BackupFolderSource(41L, VideoFolderSource("content://tree/41", "Movies/Drama"))
            )
            val subtitlePreferences = listOf(
                BackupSubtitlePreference(41L, SubtitlePreference("content://subtitle/41", false))
            )
            val subtitleTracks = listOf(
                BackupSubtitleTrack(41L, SubtitleTrackEntry("content://subtitle/track", "中文.srt", true))
            )

            val backup = LibraryBackup(
                videos = listOf(video),
                reviews = listOf(timestampNote, standaloneRoot),
                categories = listOf("我的最爱", "旧分类", "全部分类"),
                watchTimes = watchTimes,
                folderSources = folderSources,
                subtitlePreferences = subtitlePreferences,
                subtitleTracks = subtitleTracks,
                movieReviews = movieReviews
            )
            val gson = com.google.gson.Gson()
            val decodedBackup = gson.fromJson(gson.toJson(backup), LibraryBackup::class.java)
            assertEquals(CURRENT_LIBRARY_BACKUP_SCHEMA_VERSION, decodedBackup.schemaVersion)

            store.replaceAll(
                videos = decodedBackup.videos,
                categories = decodedBackup.categories.orEmpty(),
                reviews = decodedBackup.reviews,
                watchTimes = decodedBackup.watchTimes.orEmpty(),
                folderSources = decodedBackup.folderSources.orEmpty(),
                subtitlePreferences = decodedBackup.subtitlePreferences.orEmpty(),
                subtitleTracks = decodedBackup.subtitleTracks.orEmpty(),
                movieReviews = decodedBackup.movieReviews
            )

            val restoredVideo = store.allVideos().single()
            assertEquals(video.id, restoredVideo.id)
            assertEquals(video.progress, restoredVideo.progress, 0.001f)
            assertEquals(video.playbackPositionMs, restoredVideo.playbackPositionMs)
            assertEquals(video.status, restoredVideo.status)
            assertEquals(false, restoredVideo.isInLibrary)
            assertTrue(restoredVideo.fileDeleted)
            assertEquals(video.detailsJson, restoredVideo.detailsJson)

            val restoredReviews = store.allReviews().associateBy { it.id }
            assertEquals("时间点随记", restoredReviews.getValue(51L).content)
            assertEquals(102_000L, restoredReviews.getValue(51L).playbackPositionMs)
            assertEquals("独立记录正文", restoredReviews.getValue(52L).content)
            assertEquals(video.id, restoredReviews.getValue(51L).videoId)
            assertNull(restoredReviews.getValue(52L).videoId)
            assertEquals(standaloneRoot.detailsJson, restoredReviews.getValue(52L).detailsJson)

            val restoredMovieReviews = store.allMovieReviews().associateBy { it.id }
            assertEquals(4.5f, restoredMovieReviews.getValue(61L).rating, 0.001f)
            assertEquals(52L, restoredMovieReviews.getValue(62L).standaloneReviewId)
            assertEquals("独立影评正文", restoredMovieReviews.getValue(62L).content)
            assertEquals(listOf(BackupWatchTime(41L, "2026-12-01", 12_000L)), store.allWatchTimes())
            assertEquals(folderSources, store.allFolderSources())
            assertEquals(subtitlePreferences, store.allSubtitlePreferences())
            assertEquals(subtitleTracks, store.allSubtitleTracks())
            assertEquals(listOf("我的最爱", "旧分类", "全部分类"), store.categories())
        } finally {
            store.close()
        }
    }

    @Test
    fun replaceAllRejectsOrphanedAndDuplicateAuxiliaryBackupData() {
        val store = VideoStore(context)
        try {
            store.replaceAll(
                videos = listOf(video(1L)),
                categories = listOf("我的最爱", "原分类", "全部分类")
            )

            fun assertRejected(action: () -> Unit) {
                val failure = runCatching(action).exceptionOrNull()
                assertTrue("Invalid auxiliary backup data must be rejected", failure is IllegalArgumentException)
                assertEquals(listOf(1L), store.allVideos().map { it.id })
                assertEquals(listOf("我的最爱", "原分类", "全部分类"), store.categories())
            }

            assertRejected {
                store.replaceAll(
                    videos = listOf(video(2L)),
                    categories = listOf("新分类", "全部分类"),
                    folderSources = listOf(
                        BackupFolderSource(999L, VideoFolderSource("content://tree/999", ""))
                    )
                )
            }
            assertRejected {
                store.replaceAll(
                    videos = listOf(video(2L)),
                    categories = listOf("新分类", "全部分类"),
                    subtitlePreferences = listOf(
                        BackupSubtitlePreference(999L, SubtitlePreference("content://subtitle/999", true))
                    )
                )
            }
            assertRejected {
                store.replaceAll(
                    videos = listOf(video(2L)),
                    categories = listOf("新分类", "全部分类"),
                    subtitleTracks = listOf(
                        BackupSubtitleTrack(999L, SubtitleTrackEntry("content://subtitle/999", "字幕.srt"))
                    )
                )
            }
            assertRejected {
                store.replaceAll(
                    videos = listOf(video(2L)),
                    categories = listOf("新分类", "全部分类"),
                    watchTimes = listOf(BackupWatchTime(999L, "2026-12-01", 1000L))
                )
            }
            assertRejected {
                store.replaceAll(
                    videos = listOf(video(2L)),
                    categories = listOf("新分类", "全部分类"),
                    watchTimes = listOf(
                        BackupWatchTime(2L, "2026-12-01", 1000L),
                        BackupWatchTime(2L, "2026-12-01", 2000L)
                    )
                )
            }
        } finally {
            store.close()
        }
    }

    @Test
    fun failedReplaceAllRollsBackAndKeepsPreviousLibraryData() {
        val store = VideoStore(context)
        try {
            store.replaceAll(
                videos = listOf(video(1L)),
                categories = listOf("我的最爱", "原分类", "全部分类")
            )

            store.writableDatabase.execSQL(
                """
                CREATE TRIGGER fail_restore_category
                BEFORE INSERT ON categories
                BEGIN
                    SELECT RAISE(ABORT, 'simulated restore failure');
                END
                """.trimIndent()
            )

            var failed = false
            try {
                store.replaceAll(
                    videos = listOf(video(2L)),
                    categories = listOf("新分类", "全部分类")
                )
            } catch (_: Exception) {
                failed = true
            }

            assertTrue("A failed database insert should abort the transaction", failed)
            assertEquals(listOf(1L), store.allVideos().map { it.id })
            assertEquals(listOf("我的最爱", "原分类", "全部分类"), store.categories())
        } finally {
            store.close()
        }
    }

    @Test
    fun importedMetadataDoesNotOverwritePlaybackStateOrAnExistingCustomCover() {
        val store = VideoStore(context)
        try {
            val customCover = "/private/custom-cover.jpg"
            store.upsert(
                video(82L).copy(
                    progress = 37.5f,
                    status = "playing",
                    durationMs = 120_000L,
                    playbackPositionMs = 45_000L,
                    playbackCompleted = false,
                    thumbPath = customCover
                )
            )

            store.updateImportedMediaMetadata(82L, "/private/generated-thumbnail.jpg", 180_000L)

            val updated = store.allVideos().single()
            assertEquals(37.5f, updated.progress, 0.001f)
            assertEquals("playing", updated.status)
            assertEquals(45_000L, updated.playbackPositionMs)
            assertEquals(customCover, updated.thumbPath)
            assertEquals(180_000L, updated.durationMs)
        } finally {
            store.close()
        }
    }

    @Test
    fun libraryVideosOnlyMaterializesRowsCurrentlyInTheLibrary() {
        val store = VideoStore(context)
        try {
            store.upsert(video(150L).copy(isInLibrary = true))
            store.upsert(video(151L).copy(isInLibrary = false))

            assertEquals(listOf(150L), store.libraryVideos().map { it.id })
            assertEquals(setOf(150L, 151L), store.allVideos().map { it.id }.toSet())
        } finally {
            store.close()
        }
    }

    @Test
    fun clearingRecentAlsoResetsVideosCurrentlyOutsideTheLibrary() {
        val repository = NativeLibraryRepository(context)
        val store = VideoStore(context)
        try {
            store.upsert(video(83L).copy(lastPlayedAt = 100L, progress = 30f, playbackPositionMs = 36_000L))
            store.upsert(video(84L).copy(lastPlayedAt = 200L, isInLibrary = false, progress = 55f, playbackPositionMs = 66_000L))

            repository.clearRecent()

            val videos = repository.backupVideos().associateBy { it.id }
            assertEquals(0L, videos.getValue(83L).lastPlayedAt)
            assertEquals(0L, videos.getValue(84L).lastPlayedAt)
            assertEquals(true, videos.getValue(83L).isInLibrary)
            assertEquals(false, videos.getValue(84L).isInLibrary)
            assertEquals(30f, videos.getValue(83L).progress, 0.001f)
            assertEquals(55f, videos.getValue(84L).progress, 0.001f)
            assertEquals(36_000L, videos.getValue(83L).playbackPositionMs)
            assertEquals(66_000L, videos.getValue(84L).playbackPositionMs)
        } finally {
            store.close()
            repository.close()
        }
    }

    @Test
    fun clearingLibraryDropsPendingWatchTimeAndRejectsLaterOrphanedUpdates() {
        val repository = NativeLibraryRepository(context)
        val store = VideoStore(context)
        try {
            store.upsert(video(85L))
            repository.recordWatchTime(85L, 5_000L, 1_801_234_567_000L)

            repository.clearAll()
            repository.recordWatchTime(85L, 2_000L, 1_801_234_568_000L)
            repository.flushWatchTime()

            assertTrue(store.allVideos().isEmpty())
            assertTrue(store.allWatchTimes().isEmpty())
        } finally {
            store.close()
            repository.close()
        }
    }

    @Test
    fun failedClearAllKeepsDatabaseRecordsAndTheirCoverFiles() {
        val repository = NativeLibraryRepository(context)
        val store = VideoStore(context)
        val thumbnail = java.io.File(context.filesDir, "video-thumbnails/clear-test.jpg").apply {
            parentFile?.mkdirs()
            writeText("thumbnail")
        }
        val reviewCover = java.io.File(context.filesDir, "review_covers/clear-test.jpg").apply {
            parentFile?.mkdirs()
            writeText("review cover")
        }
        try {
            store.upsert(video(86L).copy(thumbPath = thumbnail.absolutePath))
            store.addReview(
                videoId = 86L,
                content = "保留的随记",
                rating = 0f,
                createdAt = 1_801_234_567_000L,
                coverPath = reviewCover.absolutePath
            )
            repository.recordWatchTime(86L, 6_000L, 1_801_234_567_000L)
            repository.flushWatchTime()

            store.writableDatabase.execSQL(
                """
                CREATE TRIGGER fail_clear_videos
                BEFORE DELETE ON videos
                BEGIN
                    SELECT RAISE(ABORT, 'simulated clear failure');
                END
                """.trimIndent()
            )

            assertTrue(runCatching { repository.clearAll() }.isFailure)
            assertEquals(listOf(86L), store.allVideos().map { it.id })
            assertEquals("保留的随记", store.allReviews().single().content)
            assertEquals(6_000L, store.allWatchTimes().single().durationMs)
            assertTrue(thumbnail.isFile)
            assertTrue(reviewCover.isFile)
        } finally {
            store.close()
            repository.close()
        }
    }

    @Test
    fun documentIdentityRequiresMatchingProviderAuthority() {
        val sameProviderFirst = android.net.Uri.parse("content://provider.documents/document/primary%3AMovies%2Fclip.mp4")
        val sameProviderSecond = android.net.Uri.parse("content://provider.documents/tree/primary%3AMovies/document/primary%3AMovies%2Fclip.mp4")
        val differentProvider = android.net.Uri.parse("content://other.documents/document/primary%3AMovies%2Fclip.mp4")

        assertTrue(sameDocumentIdentity(sameProviderFirst, sameProviderSecond))
        assertFalse(sameDocumentIdentity(sameProviderFirst, differentProvider))
        assertTrue(sameDocumentIdentity(sameProviderFirst, sameProviderFirst))
    }

    @Test
    fun folderImportPrefersExistingLibraryRecordWhenDuplicateRowsShareDocument() {
        val uri = android.net.Uri.parse("content://provider.documents/document/primary%3AMovies%2Fclip.mp4")
        val alternateUri = "content://provider.documents/tree/primary%3AMovies/document/primary%3AMovies%2Fclip.mp4"
        val original = video(86L).copy(uri = uri.toString(), isInLibrary = true, fileDeleted = false)
        val duplicate = video(87L).copy(uri = alternateUri, isInLibrary = false, fileDeleted = false)

        assertEquals(original.id, findExistingVideoForImport(listOf(duplicate, original), uri, context.contentResolver)?.id)
        assertEquals(duplicate.id, findExistingVideoForImport(listOf(duplicate.copy(isInLibrary = false), duplicate.copy(id = 88L)), uri, context.contentResolver)?.id)
    }

    @Test
    fun reimportUpgradesExistingReadPermissionAndRestoresDeletedVideo() {
        val repository = NativeLibraryRepository(context)
        val store = VideoStore(context)
        try {
            val deleted = video(87L).copy(isInLibrary = false, fileDeleted = true)
            store.upsert(deleted)
            // upsert persists the library flag but not the separate deleted-source flag.
            store.updateLibraryState(deleted.id, inLibrary = false, fileDeleted = true)
            val uri = android.net.Uri.parse(deleted.uri)
            // A file-picker result arrives with a transient URI grant. Robolectric does
            // not model that activity-result grant, so seed the equivalent persisted
            // read-only permission and verify that import upgrades/preserves it.
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )

            assertEquals(1, repository.importUris(listOf(uri)).addedCount)
            assertTrue(context.contentResolver.persistedUriPermissions.any {
                it.uri == uri && it.isReadPermission
            })

            val restored = repository.backupVideos().single()
            assertEquals(true, restored.isInLibrary)
            assertFalse(restored.fileDeleted)
        } finally {
            store.close()
            repository.close()
        }
    }

    @Test
    fun replayingCompletedVideoKeepsWatchedHistoryAndStoresTheNewResumePoint() {
        val store = VideoStore(context)
        try {
            store.upsert(
                video(90L).copy(
                    progress = 100f,
                    status = "watched",
                    durationMs = 120_000L,
                    playbackPositionMs = 0L,
                    playbackCompleted = true
                )
            )

            store.updatePlayback(90L, 24_000L, 120_000L, ended = false, lastPlayedAt = 600L)

            val replaying = store.allVideos().single()
            assertEquals("watched", replaying.status)
            assertEquals(100f, replaying.progress, 0.001f)
            assertEquals(24_000L, replaying.playbackPositionMs)
            assertFalse(replaying.playbackCompleted)
        } finally {
            store.close()
        }
    }

    @Test
    fun explicitlySettingWatchedVideoToPlayingAllowsProgressToAdvanceAgain() {
        val store = VideoStore(context)
        try {
            store.upsert(
                video(89L).copy(
                    progress = 100f,
                    status = "watched",
                    durationMs = 120_000L,
                    playbackPositionMs = 0L,
                    playbackCompleted = true
                )
            )

            val watched = store.allVideos().single()
            store.upsert(watched.copy(status = "playing"))
            store.updatePlayback(89L, 15_000L, 120_000L, ended = false, lastPlayedAt = 500L)

            val replaying = store.allVideos().single()
            assertEquals("playing", replaying.status)
            assertEquals(12.5f, replaying.progress, 0.001f)
            assertEquals(15_000L, replaying.playbackPositionMs)
            assertFalse(replaying.playbackCompleted)
        } finally {
            store.close()
        }
    }

    @Test
    fun closingRepositoryFlushesPendingWatchTimeBelowBatchThreshold() {
        val repository = NativeLibraryRepository(context)
        val timestamp = 1_801_234_567_000L
        val dayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            .format(java.util.Date(timestamp))
        val seedStore = VideoStore(context)
        seedStore.upsert(video(88L))
        repository.recordWatchTime(88L, 5_000L, timestamp)
        repository.close()
        seedStore.close()

        val reopenedStore = VideoStore(context)
        try {
            assertEquals(
                listOf(BackupWatchTime(88L, dayKey, 5_000L)),
                reopenedStore.allWatchTimes()
            )
        } finally {
            reopenedStore.close()
        }
    }

    @Test
    fun olderPlaybackSnapshotCannotOverwriteNewerProgress() {
        val store = VideoStore(context)
        try {
            store.upsert(video(91L).copy(durationMs = 120_000L))
            store.updatePlayback(91L, 60_000L, 120_000L, ended = false, lastPlayedAt = 200L)

            // Activity and Service can enqueue snapshots through different repository instances.
            // A delayed older snapshot must not move the resume point backwards.
            store.updatePlayback(91L, 15_000L, 120_000L, ended = false, lastPlayedAt = 100L)
            store.updatePlayback(91L, 10_000L, 120_000L, ended = false, lastPlayedAt = 200L)

            val saved = store.allVideos().single()
            assertEquals(60_000L, saved.playbackPositionMs)
            assertEquals(50f, saved.progress, 0.001f)
            assertEquals(200L, saved.lastPlayedAt)
        } finally {
            store.close()
        }
    }

    @Test
    fun playbackSnapshotForOldUriCannotUpdateRestoredVideoWithSameId() {
        val store = VideoStore(context)
        try {
            store.upsert(
                video(99L).copy(
                    uri = "content://video/old-source",
                    progress = 12f,
                    status = "playing",
                    playbackPositionMs = 14_000L,
                    lastPlayedAt = 100L
                )
            )
            store.upsert(
                video(99L).copy(
                    uri = "content://video/restored-source",
                    progress = 62f,
                    status = "playing",
                    playbackPositionMs = 74_000L,
                    lastPlayedAt = 150L
                )
            )

            store.updatePlayback(
                99L,
                positionMs = 30_000L,
                durationMs = 120_000L,
                ended = false,
                lastPlayedAt = 200L,
                expectedUri = "content://video/old-source"
            )

            val restored = store.allVideos().single()
            assertEquals("content://video/restored-source", restored.uri)
            assertEquals(62f, restored.progress, 0.001f)
            assertEquals(74_000L, restored.playbackPositionMs)
            assertEquals(150L, restored.lastPlayedAt)
        } finally {
            store.close()
        }
    }

    @Test
    fun backupSnapshotLockCoordinatesActivityAndPlaybackServiceRepositories() {
        val snapshotRepository = NativeLibraryRepository(context)
        val playbackRepository = NativeLibraryRepository(context)
        val store = VideoStore(context)
        val snapshotStarted = java.util.concurrent.CountDownLatch(1)
        val releaseSnapshot = java.util.concurrent.CountDownLatch(1)
        val playbackWriteFinished = java.util.concurrent.CountDownLatch(1)
        try {
            store.upsert(video(100L))
            val snapshotThread = Thread {
                snapshotRepository.withConsistentRead {
                    snapshotStarted.countDown()
                    check(releaseSnapshot.await(3, java.util.concurrent.TimeUnit.SECONDS))
                }
            }
            snapshotThread.start()
            assertTrue(snapshotStarted.await(3, java.util.concurrent.TimeUnit.SECONDS))

            val playbackThread = Thread {
                playbackRepository.updatePlayback(
                    100L,
                    positionMs = 25_000L,
                    durationMs = 120_000L,
                    lastPlayedAt = 500L
                )
                playbackWriteFinished.countDown()
            }
            playbackThread.start()

            assertFalse(
                "PlaybackService writes must wait while another repository exports a consistent snapshot",
                playbackWriteFinished.await(200, java.util.concurrent.TimeUnit.MILLISECONDS)
            )
            releaseSnapshot.countDown()
            assertTrue(playbackWriteFinished.await(3, java.util.concurrent.TimeUnit.SECONDS))
            snapshotThread.join(3_000L)
            playbackThread.join(3_000L)
        } finally {
            releaseSnapshot.countDown()
            store.close()
            snapshotRepository.close()
            playbackRepository.close()
        }
    }

    @Test
    fun metadataUpdateCannotOverwriteNewerPlaybackSnapshot() {
        val store = VideoStore(context)
        try {
            val staleSnapshot = video(92L).copy(isFav = true, progress = 0f, playbackPositionMs = 0L)
            store.upsert(staleSnapshot)
            store.updatePlayback(92L, 72_000L, 120_000L, ended = false, lastPlayedAt = 900L)

            store.updateMetadata(staleSnapshot.copy(category = "新分类"))

            val saved = store.allVideos().single()
            assertEquals(72_000L, saved.playbackPositionMs)
            assertEquals(60f, saved.progress, 0.001f)
            assertEquals(900L, saved.lastPlayedAt)
            assertTrue(saved.isFav)
            assertEquals("新分类", saved.category)
        } finally {
            store.close()
        }
    }

    @Test
    fun metadataUpdateCannotOverwriteNewerLibraryAndFileDeletionState() {
        val store = VideoStore(context)
        try {
            val staleSnapshot = video(94L).copy(isInLibrary = true, fileDeleted = false)
            store.upsert(staleSnapshot)
            store.updateLibraryState(94L, inLibrary = false, fileDeleted = true)

            store.updateMetadata(staleSnapshot.copy(name = "更新后的标题", category = "新分类"))

            val saved = store.allVideos().single()
            assertEquals("更新后的标题", saved.name)
            assertEquals("新分类", saved.category)
            assertEquals(false, saved.isInLibrary)
            assertTrue(saved.fileDeleted)
        } finally {
            store.close()
        }
    }

    @Test
    fun explicitStatusUpdateChangesPlaybackFieldsWithoutStaleVideoSnapshot() {
        val store = VideoStore(context)
        try {
            store.upsert(video(93L).copy(durationMs = 120_000L))
            store.updatePlayback(93L, 80_000L, 120_000L, ended = false, lastPlayedAt = 1_000L)
            store.updateStatus(93L, "未看")

            val reset = store.allVideos().single()
            assertEquals(0L, reset.playbackPositionMs)
            assertEquals(0f, reset.progress, 0.001f)
            assertEquals("all", reset.status)
            assertFalse(reset.playbackCompleted)
            assertEquals(1_000L, reset.lastPlayedAt)
        } finally {
            store.close()
        }
    }

    @Test
    fun backupRestoreDropsUntrustedAbsoluteThumbnailPaths() {
        val repository = NativeLibraryRepository(context)
        val store = VideoStore(context)
        val external = java.io.File(context.cacheDir, "not-an-app-thumbnail.jpg").apply {
            parentFile?.mkdirs()
            writeText("not a trusted asset")
        }
        try {
            store.upsert(video(94L).copy(thumbPath = external.absolutePath))
            assertTrue(
                "Backup export must reject paths outside the app-owned asset directory",
                runCatching { repository.backupAssets() }.exceptionOrNull() is BackupAssetException
            )
            repository.replaceAll(
                items = listOf(video(94L).copy(thumbPath = external.absolutePath)),
                reviews = emptyList(),
                categories = listOf("我的最爱", "全部分类")
            )
            assertNull(repository.backupVideos().single().thumbPath)
            ThumbnailStore.delete(context, external.absolutePath)
            assertTrue("Deleting a thumbnail must never delete a file outside the owned directory", external.exists())
        } finally {
            store.close()
            repository.close()
            external.delete()
        }
    }

    @Test
    fun backupReviewExportDropsCoverPathsOutsideTheOwnedDirectory() {
        val repository = NativeLibraryRepository(context)
        val store = VideoStore(context)
        val external = java.io.File(context.cacheDir, "not-an-app-review-cover.jpg").apply {
            parentFile?.mkdirs()
            writeText("external review cover")
        }
        try {
            store.addReview(
                videoId = null,
                content = "独立随记",
                rating = 0f,
                createdAt = 1_801_234_567_000L,
                title = "独立记录",
                coverPath = external.absolutePath
            )

            val backupReview = repository.backupReviews().single()
            assertNull("Backup must not retain an external absolute cover path", backupReview.coverPath)
            assertTrue("Backup export should omit the untrusted asset instead of failing", repository.backupAssets().isEmpty())
            assertTrue(external.exists())
        } finally {
            store.close()
            repository.close()
            external.delete()
        }
    }

    @Test
    fun thumbnailDirectorySymlinkCannotEscapeAppPrivateStorage() {
        val thumbnailDirectory = java.io.File(context.filesDir, "video-thumbnails")
        val externalDirectory = java.io.File(context.cacheDir, "external-thumbnail-directory").apply {
            mkdirs()
        }
        val externalFile = java.io.File(externalDirectory, "keep.jpg").apply {
            writeText("must remain untouched")
        }
        try {
            thumbnailDirectory.deleteRecursively()
            java.nio.file.Files.createSymbolicLink(thumbnailDirectory.toPath(), externalDirectory.toPath())

            assertFalse(ThumbnailStore.isOwnedPath(context, externalFile.absolutePath))
            ThumbnailStore.delete(context, externalFile.absolutePath)
            assertTrue("A symlinked asset root must not authorize deletion outside app storage", externalFile.exists())
        } finally {
            runCatching { java.nio.file.Files.deleteIfExists(thumbnailDirectory.toPath()) }
            externalDirectory.deleteRecursively()
        }
    }

    @Test
    fun restoreRejectsSymlinkedReviewCoverDirectoryWithoutReplacingLibraryData() {
        val coverDirectory = java.io.File(context.filesDir, "review_covers")
        val externalDirectory = java.io.File(context.cacheDir, "external-review-cover-directory").apply {
            mkdirs()
        }
        val externalFile = java.io.File(externalDirectory, "keep.txt").apply {
            writeText("must remain untouched")
        }
        val store = VideoStore(context)
        val repository = NativeLibraryRepository(context)
        val bitmap = android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
        val imageBytes = java.io.ByteArrayOutputStream().also {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }.toByteArray()
        bitmap.recycle()
        try {
            coverDirectory.deleteRecursively()
            java.nio.file.Files.createSymbolicLink(coverDirectory.toPath(), externalDirectory.toPath())
            store.upsert(video(95L))

            val failure = runCatching {
                repository.replaceAll(
                    items = listOf(video(96L)),
                    reviews = listOf(ReviewEntry(97L, 96L, "封面测试", createdAt = 1_801_234_567_000L)),
                    categories = listOf("我的最爱", "全部分类"),
                    assets = listOf(
                        BackupAsset(
                            "review_cover",
                            97L,
                            android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP)
                        )
                    )
                )
            }.exceptionOrNull()

            assertTrue("Restore must reject a redirected review-cover directory", failure is BackupAssetException)
            assertEquals(listOf(95L), store.allVideos().map { it.id })
            assertTrue(externalFile.exists())
        } finally {
            store.close()
            repository.close()
            runCatching { java.nio.file.Files.deleteIfExists(coverDirectory.toPath()) }
            externalDirectory.deleteRecursively()
        }
    }

    @Test
    fun savingZeroPlaybackPositionClearsThePreviousResumePoint() {
        val store = VideoStore(context)
        try {
            store.upsert(video(10L).copy(durationMs = 120_000L))
            store.updatePlayback(10L, 45_000L, 120_000L, ended = false, lastPlayedAt = 100L)
            assertEquals(45_000L, store.allVideos().single().playbackPositionMs)

            store.updatePlayback(10L, 0L, 120_000L, ended = false, lastPlayedAt = 200L)

            val reset = store.allVideos().single()
            assertEquals(0L, reset.playbackPositionMs)
            assertEquals(0f, reset.progress, 0.001f)
            assertEquals("playing", reset.status)
            assertFalse(reset.playbackCompleted)
            assertEquals(200L, reset.lastPlayedAt)
        } finally {
            store.close()
        }
    }

    @Test
    fun playbackProgressSurvivesReopenAndCompletionIsPersisted() {
        val firstStore = VideoStore(context)
        firstStore.upsert(video(9L).copy(durationMs = 120_000L))
        firstStore.updatePlayback(9L, 30_000L, 120_000L, ended = false, lastPlayedAt = 1234L)
        firstStore.close()

        val reopenedStore = VideoStore(context)
        try {
            val inProgress = reopenedStore.allVideos().single()
            assertEquals(30_000L, inProgress.playbackPositionMs)
            assertEquals(25f, inProgress.progress, 0.001f)
            assertEquals("playing", inProgress.status)
            assertEquals(1234L, inProgress.lastPlayedAt)

            reopenedStore.updatePlayback(9L, 120_000L, 120_000L, ended = true, lastPlayedAt = 5678L)
            val completed = reopenedStore.allVideos().single()
            assertEquals(0L, completed.playbackPositionMs)
            assertTrue(completed.playbackCompleted)
            assertEquals(100f, completed.progress, 0.001f)
            assertEquals("watched", completed.status)
            assertEquals(5678L, completed.lastPlayedAt)
        } finally {
            reopenedStore.close()
        }
    }


    @Test
    fun replaceAllRejectsInvalidReviewOwnershipAndPreservesExistingData() {
        val store = VideoStore(context)
        try {
            store.replaceAll(
                videos = listOf(video(1L)),
                categories = listOf("我的最爱", "原分类", "全部分类"),
                reviews = listOf(ReviewEntry(10L, 1L, "原随记", 0f, 100L))
            )

            fun assertRejected(reviews: List<ReviewEntry>, movieReviews: List<MovieReviewEntry>? = null) {
                val failure = runCatching {
                    store.replaceAll(
                        videos = listOf(video(2L)),
                        categories = listOf("新分类", "全部分类"),
                        reviews = reviews,
                        movieReviews = movieReviews
                    )
                }.exceptionOrNull()
                assertTrue("Invalid review ownership must be rejected", failure is IllegalArgumentException)
                assertEquals(listOf(1L), store.allVideos().map { it.id })
                assertEquals("原随记", store.allReviews().single().content)
            }

            val root = ReviewEntry(20L, null, "独立根记录", 0f, 200L)
            assertRejected(
                listOf(
                    root,
                    ReviewEntry(21L, 2L, "双重归属", 0f, 201L, standaloneGroupId = 20L)
                )
            )
            assertRejected(
                listOf(
                    ReviewEntry(0L, null, "零 ID 根记录", 0f, 200L),
                    ReviewEntry(21L, null, "子记录", 0f, 201L, standaloneGroupId = 0L)
                )
            )
            assertRejected(
                listOf(root),
                listOf(MovieReviewEntry(0L, 0L, content = "零引用影评", createdAt = 210L, standaloneReviewId = 0L))
            )
            assertRejected(listOf(root.copy(id = 0L)))
        } finally {
            store.close()
        }
    }

    @Test
    fun replaceAllKeepsLegacyVideoNotesWhenReviewsArrayIsMissing() {
        val store = VideoStore(context)
        try {
            val legacyVideo = video(3L).copy(
                review = "旧版备份中的影片随记",
                rating = 4f,
                lastPlayedAt = 300L
            )
            store.replaceAll(
                videos = listOf(legacyVideo),
                categories = listOf("全部分类"),
                reviews = null
            )
            val restored = store.allReviews().single()
            assertEquals(3L, restored.videoId)
            assertEquals("旧版备份中的影片随记", restored.content)
            assertEquals(300L, restored.createdAt)
            assertTrue(restored.id > 0L)
        } finally {
            store.close()
        }
    }

    @Test
    fun replacingVideoSourceKeepsAllRecordOwnershipAndUpdatesPlaybackForNewDuration() {
        val store = VideoStore(context)
        try {
            store.upsert(
                video(124L).copy(
                    name = "手动修改的影片名",
                    size = "100 MB",
                    nameManuallyEdited = true,
                    isFav = true,
                    category = "收藏分类",
                    rating = 4.5f,
                    detailsJson = """{"type":"电影","tags":["科幻"]}""",
                    thumbPath = "/private/cover.jpg",
                    durationMs = 100_000L,
                    playbackPositionMs = 60_000L,
                    progress = 60f,
                    status = "playing",
                    lastPlayedAt = 900L
                )
            )
            store.addReview(
                videoId = 124L,
                content = "原有随记",
                rating = 0f,
                createdAt = 1_000L,
                playbackPositionMs = 12_000L
            )
            store.addMovieReview(
                videoId = 124L,
                title = "影片影评",
                content = "原有影评",
                now = 1_100L,
                coverPath = "/private/review-cover.jpg",
                rating = 4.5f
            )
            store.addWatchTime(124L, "2026-12-10", 5_000L)
            store.saveVideoFolderSource(124L, VideoFolderSource("content://tree/old", "old-folder"))

            assertTrue(
                store.replaceVideoSource(
                    id = 124L,
                    uri = "content://video/new-source",
                    size = "2 GB",
                    originalFileName = "New Source 4K.mkv",
                    parsedName = "新片名",
                    filenameMetadataJson = """{"resolution":"4K"}""",
                    durationMs = 200_000L,
                    thumbnailPath = "/private/new-thumbnail.jpg"
                )
            )

            val replaced = store.allVideos().single()
            assertEquals(124L, replaced.id)
            assertEquals("content://video/new-source", replaced.uri)
            assertEquals("2 GB", replaced.size)
            assertEquals("手动修改的影片名", replaced.name)
            assertEquals("New Source 4K.mkv", replaced.originalFileName)
            assertEquals(200_000L, replaced.durationMs)
            assertEquals(60_000L, replaced.playbackPositionMs)
            assertEquals(30f, replaced.progress, 0.001f)
            assertEquals("playing", replaced.status)
            assertEquals(900L, replaced.lastPlayedAt)
            assertEquals(4.5f, replaced.rating, 0.001f)
            assertEquals("收藏分类", replaced.category)
            assertEquals("""{"type":"电影","tags":["科幻"]}""", replaced.detailsJson)
            assertEquals("/private/cover.jpg", replaced.thumbPath)

            assertEquals("原有随记", store.allReviews().single().content)
            assertEquals(124L, store.allReviews().single().videoId)
            assertEquals("原有影评", store.allMovieReviews().single().content)
            assertEquals(124L, store.allMovieReviews().single().videoId)
            assertEquals(BackupWatchTime(124L, "2026-12-10", 5_000L), store.allWatchTimes().single())
            assertNull(store.videoFolderSource(124L))
        } finally {
            store.close()
        }
    }

    @Test
    fun videoByIdReturnsOnlyTheRequestedVideoWithAllPersistedFields() {
        val store = VideoStore(context)
        try {
            val expected = video(131L).copy(
                progress = 63.5f,
                status = "playing",
                isFav = true,
                category = "待看",
                rating = 4.5f,
                durationMs = 240_000L,
                playbackPositionMs = 152_000L,
                playbackCompleted = false,
                lastPlayedAt = 9_876L,
                isInLibrary = false,
                originalFileName = "Original EP02.mkv",
                filenameMetadataJson = """{"episode":2}""",
                nameManuallyEdited = true,
                detailsJson = """{"tags":["测试"]}""",
                fileDeleted = true
            )
            store.upsert(expected.copy(isInLibrary = true, fileDeleted = false))
            store.updateLibraryState(131L, inLibrary = false, fileDeleted = true)
            store.upsert(video(132L))

            val actual = store.videoById(131L)

            assertEquals(expected, actual)
            assertNull(store.videoById(999L))
        } finally {
            store.close()
        }
    }

    @Test
    fun ordinaryMovieReviewReadsDoNotMigrateCoversButBackgroundMigrationDoes() {
        val store = VideoStore(context)
        val repository = NativeLibraryRepository(context)
        val thumbnailDirectory = File(context.filesDir, "video-thumbnails")
        val reviewCoverDirectory = File(context.filesDir, "review_covers")
        val source = File(thumbnailDirectory, "legacy-cover.jpg")
        try {
            assertTrue(thumbnailDirectory.mkdirs() || thumbnailDirectory.isDirectory)
            source.writeBytes(byteArrayOf(1, 2, 3, 4))
            store.upsert(video(142L))
            store.upsert(video(143L).copy(isInLibrary = false))
            val reviewId = store.addMovieReview(
                videoId = 142L,
                title = "影片",
                content = "影评",
                now = 500L,
                coverPath = source.absolutePath,
                rating = 4f
            )

            val snapshot = repository.loadUiSnapshot()
            assertEquals(listOf(142L), snapshot.videos.map { it.id })
            assertEquals(setOf(142L, 143L), snapshot.recordVideos.map { it.id }.toSet())
            assertEquals(source.absolutePath, snapshot.movieReviews.single().coverPath)
            val recordsSnapshot = repository.loadRecordsPageSnapshot()
            assertEquals(setOf(142L, 143L), recordsSnapshot.videos.map { it.id }.toSet())
            assertEquals(source.absolutePath, recordsSnapshot.movieReviews.single().coverPath)
            assertEquals(source.absolutePath, repository.movieReviews().single().coverPath)
            assertEquals(source.absolutePath, store.movieReviewById(reviewId)?.coverPath)
            assertFalse(reviewCoverDirectory.exists())

            val migratedReviews = repository.migrateLegacyMovieReviewCoverSnapshots()
            assertEquals(listOf(reviewId), migratedReviews.map { it.id })
            val migratedPath = migratedReviews.single().coverPath
            assertTrue(migratedPath != null && migratedPath != source.absolutePath)
            assertTrue(migratedPath!!.startsWith(reviewCoverDirectory.absolutePath + File.separator))
            assertTrue(File(migratedPath).isFile)
            assertTrue(source.isFile)
            assertTrue(repository.migrateLegacyMovieReviewCoverSnapshots().isEmpty())
        } finally {
            repository.close()
            store.close()
            source.delete()
            reviewCoverDirectory.listFiles()?.forEach(File::delete)
            reviewCoverDirectory.delete()
            thumbnailDirectory.delete()
        }
    }

    @Test
    fun targetedReviewQueriesReturnOnlyMatchingRecordsAndDetectAssetReferences() {
        val store = VideoStore(context)
        try {
            store.upsert(video(141L))
            val rootId = store.addReview(
                videoId = null,
                content = "独立记录",
                rating = 0f,
                createdAt = 100L,
                title = "记录标题",
                coverPath = "/covers/root.jpg"
            )
            val childId = store.addReview(
                videoId = null,
                content = "子记录",
                rating = 0f,
                createdAt = 200L,
                standaloneGroupId = rootId
            )
            val videoReviewId = store.addReview(
                videoId = 141L,
                content = "视频随记",
                rating = 0f,
                createdAt = 300L,
                coverPath = "/covers/video-note.jpg"
            )
            val movieReviewId = store.addStandaloneMovieReview(rootId, "记录标题", "独立影评", 400L)
            store.addMovieReview(141L, "影片", "视频影评", 500L, "/covers/movie.jpg", 4f)

            assertEquals(rootId, store.reviewById(rootId)?.id)
            assertEquals(listOf(childId), store.reviewsByStandaloneGroupId(rootId).map { it.id })
            assertEquals(listOf("/covers/video-note.jpg"), store.reviewCoverPathsForVideo(141L))
            assertEquals(movieReviewId, store.movieReviewByStandaloneReviewId(rootId)?.id)
            assertEquals(movieReviewId, store.movieReviewById(movieReviewId)?.id)
            assertEquals(listOf("/covers/movie.jpg"), store.movieReviewCoverPathsForVideo(141L))
            assertTrue(store.isAssetPathReferenced("/covers/root.jpg"))
            assertTrue(store.isAssetPathReferenced("/covers/movie.jpg"))
            assertTrue(store.isAssetPathReferenced("/covers/video-note.jpg"))
            assertFalse(store.isAssetPathReferenced("/covers/unused.jpg"))
            assertEquals("视频随记", store.reviewById(videoReviewId)?.content)
        } finally {
            store.close()
        }
    }

    @Test
    fun upgradingVersion20RemovesPersistentLibraryCacheWithoutChangingVideos() {
        val initialStore = VideoStore(context)
        initialStore.upsert(video(203L))
        initialStore.close()

        val version20Db = context.openOrCreateDatabase(DATABASE_NAME, Context.MODE_PRIVATE, null)
        version20Db.execSQL(
            "CREATE TABLE library_cache_state (id INTEGER PRIMARY KEY, revision INTEGER NOT NULL, snapshot_revision INTEGER NOT NULL, snapshot_json TEXT)"
        )
        version20Db.execSQL("CREATE TABLE library_cache_dirty (video_id INTEGER PRIMARY KEY NOT NULL)")
        version20Db.execSQL(
            "CREATE TRIGGER videos_library_cache_update AFTER UPDATE ON videos BEGIN INSERT OR REPLACE INTO library_cache_dirty(video_id) VALUES(NEW.id); END"
        )
        version20Db.execSQL("""
            CREATE TABLE movie_reviews_v20 (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                video_id INTEGER NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                standalone_review_id INTEGER,
                cover_path TEXT,
                rating REAL NOT NULL DEFAULT 0
            )
        """.trimIndent())
        version20Db.execSQL("""
            INSERT INTO movie_reviews_v20(
                id, video_id, title, content, created_at, updated_at,
                standalone_review_id, cover_path, rating
            )
            SELECT id, video_id, title, content, created_at, updated_at,
                   standalone_review_id, cover_path, rating
            FROM movie_reviews
        """.trimIndent())
        version20Db.execSQL("DROP TABLE movie_reviews")
        version20Db.execSQL("ALTER TABLE movie_reviews_v20 RENAME TO movie_reviews")
        version20Db.version = 20
        version20Db.close()

        val upgradedStore = VideoStore(context)
        try {
            assertEquals(26, upgradedStore.readableDatabase.version)
            assertEquals(listOf(203L), upgradedStore.libraryVideos().map { it.id })
            upgradedStore.readableDatabase.rawQuery(
                "SELECT name FROM sqlite_master WHERE type IN ('table', 'trigger') AND name LIKE 'library_cache_%' OR name LIKE 'videos_library_cache_%'",
                null
            ).use { cursor ->
                assertFalse("The obsolete snapshot tables and triggers must be removed", cursor.moveToFirst())
            }
        } finally {
            upgradedStore.close()
        }
    }

    @Test
    fun clearingSeriesMemberDetailsDoesNotChangeOtherVideoDataOrUnrelatedDetails() {
        val store = VideoStore(context)
        try {
            store.upsert(
                video(1L).copy(
                    progress = 42f,
                    rating = 4.5f,
                    playbackPositionMs = 25_000L,
                    lastPlayedAt = 900L,
                    thumbPath = "/covers/one.jpg",
                    detailsJson = """{"genre":"旧单集详情"}"""
                )
            )
            store.upsert(video(2L).copy(detailsJson = """{"platform":"旧单集详情"}"""))
            store.upsert(video(3L).copy(detailsJson = """{"production":"独立视频详情"}"""))

            assertEquals(2, store.clearVideoDetails(listOf(1L, 2L, 2L)))

            val first = store.videoById(1L)!!
            assertNull(first.detailsJson)
            assertEquals(42f, first.progress, 0.001f)
            assertEquals(4.5f, first.rating, 0.001f)
            assertEquals(25_000L, first.playbackPositionMs)
            assertEquals(900L, first.lastPlayedAt)
            assertEquals("/covers/one.jpg", first.thumbPath)
            assertNull(store.videoById(2L)!!.detailsJson)
            assertEquals("""{"production":"独立视频详情"}""", store.videoById(3L)!!.detailsJson)
        } finally {
            store.close()
        }
    }

    @Test
    fun replacingSourceAlreadyOwnedByAnotherVideoPreservesOriginalRecordIdentity() {
        val store = VideoStore(context)
        try {
            store.replaceAll(
                videos = listOf(
                    video(1L).copy(
                        progress = 42.5f,
                        status = "playing",
                        playbackPositionMs = 42_000L,
                        isInLibrary = true
                    ),
                    video(2L).copy(isInLibrary = true)
                ),
                categories = listOf("我的最爱", "全部分类"),
                reviews = listOf(
                    ReviewEntry(
                        id = 101L,
                        videoId = 1L,
                        content = "原视频的随记",
                        createdAt = 100L
                    ),
                    ReviewEntry(
                        id = 102L,
                        videoId = 2L,
                        content = "新卡片的随记",
                        createdAt = 200L
                    )
                )
            )

            val replaced = store.replaceVideoSource(
                id = 1L,
                uri = "content://video/2",
                size = "200 MB",
                originalFileName = "改名后的视频.mp4",
                parsedName = null,
                filenameMetadataJson = null,
                durationMs = 120_000L,
                thumbnailPath = null,
                conflictingVideoId = 2L
            )

            assertTrue(replaced)
            val original = store.videoById(1L)!!
            val retiredDuplicate = store.videoById(2L)!!
            assertEquals("content://video/2", original.uri)
            assertEquals(35f, original.progress, 0.001f)
            assertEquals(42_000L, original.playbackPositionMs)
            assertEquals("content://video/1", retiredDuplicate.uri)
            assertEquals(false, retiredDuplicate.isInLibrary)
            assertEquals(listOf(1L), store.libraryVideos().map { it.id })
            val preservedReviews = store.allReviews().associateBy { it.id }
            assertEquals("原视频的随记", preservedReviews.getValue(101L).content)
            assertEquals(1L, preservedReviews.getValue(101L).videoId)
            assertEquals("新卡片的随记", preservedReviews.getValue(102L).content)
            assertEquals(2L, preservedReviews.getValue(102L).videoId)
        } finally {
            store.close()
        }
    }

    private fun video(id: Long) = VideoItem(
        id = id,
        uri = "content://video/$id",
        name = "影片 $id",
        size = "100 MB",
        date = "2026-12-01",
        addedAt = id * 10L
    )

    companion object {
        private const val DATABASE_NAME = "frame_library.db"
    }

    @Test
    fun manualSeriesMergeTransfersAliasesOnlyWhenTheWholeOldGroupMoves() {
        val store = VideoStore(context)
        try {
            store.replaceAll(
                videos = (1L..4L).map(::video),
                categories = listOf("我的最爱", "全部分类")
            )
            val oldGroup = store.mergeManualSeries(
                title = "旧合集",
                videoIds = listOf(1L, 2L),
                automaticRecordIdentityKeys = listOf("title:old-work")
            )
            val merged = store.mergeManualSeries(
                title = "新合集",
                videoIds = listOf(1L, 2L, 3L, 4L),
                automaticRecordIdentityKeys = listOf("title:new-work")
            )

            assertEquals(listOf(1L, 2L, 3L, 4L), merged.videoIds)
            assertEquals(
                setOf("manual:${oldGroup.id}", "title:old-work", "title:new-work"),
                merged.recordIdentityKeys.toSet()
            )
            val restoredGroups = store.manualSeriesGroups()
            assertEquals(1, restoredGroups.size)
            assertEquals(merged.id, restoredGroups.single().id)
            assertEquals(merged.videoIds, restoredGroups.single().videoIds)
            assertEquals(merged.recordIdentityKeys.toSet(), restoredGroups.single().recordIdentityKeys.toSet())
            assertTrue(store.renameManualSeries(merged.id, "改名后的合集"))
            assertEquals("改名后的合集", store.manualSeriesGroups().single().title)
            assertTrue(store.dissolveManualSeries(merged.id))
            assertTrue(store.manualSeriesGroups().isEmpty())
        } finally {
            store.close()
        }
    }

    @Test
    fun partialManualMergeLeavesUnselectedOldMembersAndAliasesInTheirOriginalGroup() {
        val store = VideoStore(context)
        try {
            store.replaceAll(
                videos = (1L..4L).map(::video),
                categories = listOf("我的最爱", "全部分类")
            )
            val oldGroup = store.mergeManualSeries(
                title = "原合集",
                videoIds = listOf(1L, 2L, 3L),
                automaticRecordIdentityKeys = listOf("title:original-work")
            )
            val newGroup = store.mergeManualSeries(
                title = "新合集",
                videoIds = listOf(1L, 4L),
                automaticRecordIdentityKeys = listOf("title:new-work")
            )

            val groupsById = store.manualSeriesGroups().associateBy { it.id }
            assertEquals(listOf(2L, 3L), groupsById.getValue(oldGroup.id).videoIds)
            assertEquals(listOf("title:original-work"), groupsById.getValue(oldGroup.id).recordIdentityKeys)
            assertEquals(listOf(1L, 4L), groupsById.getValue(newGroup.id).videoIds)
            assertEquals(listOf("title:new-work"), groupsById.getValue(newGroup.id).recordIdentityKeys)
        } finally {
            store.close()
        }
    }

    @Test
    fun manualSeriesGroupsSurviveBackupReplacement() {
        val store = VideoStore(context)
        try {
            val videos = listOf(video(81L), video(82L))
            val manual = ManualSeriesGroup(
                id = "backup-group",
                title = "备份合集",
                videoIds = listOf(81L, 82L),
                recordIdentityKeys = listOf("title:backup-work"),
                createdAt = 1234L
            )
            store.replaceAll(
                videos = videos,
                categories = listOf("我的最爱", "全部分类"),
                manualSeriesGroups = listOf(manual)
            )

            assertEquals(listOf(manual), store.manualSeriesGroups())
        } finally {
            store.close()
        }
    }

}
