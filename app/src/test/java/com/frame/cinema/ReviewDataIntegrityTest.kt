package com.frame.cinema

import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewDataIntegrityTest {

    private fun video(id: Long) = VideoItem(
        id = id,
        uri = "content://video/$id",
        name = "影片 $id",
        size = "",
        date = "",
        addedAt = id
    )

    private fun standaloneRoot(id: Long) = ReviewEntry(
        id = id,
        videoId = null,
        content = "独立记录",
        createdAt = id
    )

    private fun movieReview(
        videoId: Long,
        standaloneReviewId: Long? = null
    ) = MovieReviewEntry(
        id = 100L + videoId,
        videoId = videoId,
        content = "影评内容",
        createdAt = 1L,
        standaloneReviewId = standaloneReviewId
    )


    @Test
    fun temporaryCacheCleanupNeverTraversesSymbolicLinks() {
        val cacheRoot = java.nio.file.Files.createTempDirectory("frame-cache-root").toFile()
        val externalRoot = java.nio.file.Files.createTempDirectory("frame-cache-external").toFile()
        val externalFile = File(externalRoot, "keep.txt").apply { writeText("outside cache") }
        val ordinaryFile = File(cacheRoot, "temporary.tmp").apply { writeText("temporary") }
        val nestedLink = File(cacheRoot, "external-link")
        val linkedRootParent = java.nio.file.Files.createTempDirectory("frame-cache-link-root").toFile()
        val linkedRoot = File(linkedRootParent, "cache")

        try {
            java.nio.file.Files.createSymbolicLink(nestedLink.toPath(), externalRoot.toPath())

            var deletedCount = 0
            var deletedBytes = 0L
            clearTemporaryCacheFiles(cacheRoot) { size ->
                deletedCount++
                deletedBytes += size
            }

            assertFalse("Ordinary cache files should still be cleaned", ordinaryFile.exists())
            assertFalse("The nested symbolic link itself should be removed", nestedLink.exists() || java.nio.file.Files.isSymbolicLink(nestedLink.toPath()))
            assertTrue("Files outside the cache root must remain untouched", externalFile.exists())
            assertEquals(1, deletedCount)
            assertEquals("temporary".length.toLong(), deletedBytes)

            java.nio.file.Files.createSymbolicLink(linkedRoot.toPath(), externalRoot.toPath())
            clearTemporaryCacheFiles(linkedRoot) { error("A linked cache root must not be traversed") }
            assertTrue("A symbolic-link cache root must not expose external files to cleanup", externalFile.exists())
        } finally {
            runCatching { java.nio.file.Files.deleteIfExists(nestedLink.toPath()) }
            runCatching { java.nio.file.Files.deleteIfExists(linkedRoot.toPath()) }
            cacheRoot.deleteRecursively()
            linkedRootParent.deleteRecursively()
            externalRoot.deleteRecursively()
        }
    }

    @Test
    fun backupImageSamplingKeepsThumbnailsSmallerThanReviewCovers() {
        assertEquals(4, backupImageSampleSize(1920, 1080, 640))
        assertEquals(2, backupImageSampleSize(1920, 1080, 1600))
        assertEquals(1, backupImageSampleSize(1280, 720, 1600))
        assertEquals(4, backupImageSampleSize(1281, 720, 640))
    }

    @Test
    fun backupAssetDeduplicationReferencesOnlyEarlierIdenticalPayloadsInSameStorageGroup() {
        val deduplicator = BackupAssetDeduplicator()
        val payload = "same image bytes".toByteArray()
        assertNull(deduplicator.referenceFor("video-thumbnails", "video_thumbnail", 1L, payload))
        assertEquals("video_thumbnail/1", deduplicator.referenceFor("video-thumbnails", "video_thumbnail", 2L, payload.copyOf()))
        assertNull(deduplicator.referenceFor("review_covers", "review_cover", 3L, payload))
        assertNull(deduplicator.referenceFor("review_covers", "movie_review_cover", 5L, payload))
        assertNull(deduplicator.referenceFor("movie-review-covers", "movie_review_cover", 6L, payload))
        assertEquals(
            "movie_review_cover/6",
            deduplicator.referenceFor("movie-review-covers", "movie_review_cover", 7L, payload.copyOf())
        )
        assertNull(deduplicator.referenceFor("video-thumbnails", "video_thumbnail", 4L, "different".toByteArray()))
    }

    @Test
    fun sharedCoverIsRetainedWhenAnyRecordStillReferencesIt() {
        val directory = createTempDirectory("frame-cover-shared")
        try {
            val cover = File(directory, "shared.jpg").apply { writeText("cover") }
            val alias = File(directory, "nested/../shared.jpg").path

            assertTrue(
                isReviewCoverReferenced(
                    cover.path,
                    reviewCoverPaths = listOf(alias),
                    movieReviewCoverPaths = emptyList(),
                    videoThumbnailPaths = emptyList()
                )
            )
            assertFalse(
                isReviewCoverReferenced(
                    cover.path,
                    reviewCoverPaths = emptyList(),
                    movieReviewCoverPaths = emptyList(),
                    videoThumbnailPaths = emptyList()
                )
            )
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun coverWriteCreatesUniqueFileWithoutOverwritingExistingCover() {
        val directory = createTempDirectory("frame-cover-write")
        try {
            val oldCover = File(directory, "review_7_existing.jpg").apply { writeText("old-cover") }

            val savedPath = writeReviewCoverAtomically(directory, 7L) {
                ByteArrayInputStream("new-cover".toByteArray())
            }

            assertNotNull(savedPath)
            assertEquals("old-cover", oldCover.readText())
            assertEquals("new-cover", File(savedPath!!).readText())
            assertFalse(directory.listFiles().orEmpty().any { it.name.endsWith(".tmp") })
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun failedCoverWriteKeepsExistingCoverAndRemovesTemporaryFile() {
        val directory = createTempDirectory("frame-cover-failure")
        try {
            val oldCover = File(directory, "review_8_existing.jpg").apply { writeText("old-cover") }
            val failingInput = object : InputStream() {
                private var sent = false
                override fun read(): Int {
                    if (!sent) {
                        sent = true
                        return 'x'.code
                    }
                    throw java.io.IOException("simulated read failure")
                }
            }

            val savedPath = writeReviewCoverAtomically(directory, 8L) { failingInput }

            assertNull(savedPath)
            assertEquals("old-cover", oldCover.readText())
            assertEquals(listOf(oldCover.name), directory.listFiles().orEmpty().map { it.name })
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun sharedThumbnailIsRetainedWhenMovieReviewOrAnotherVideoReferencesIt() {
        val directory = createTempDirectory("frame-thumbnail-shared")
        try {
            val cover = File(directory, "shared.jpg").apply { writeText("cover") }
            val alias = File(directory, "nested/../shared.jpg").path

            assertTrue(
                isReviewCoverReferenced(
                    candidatePath = cover.path,
                    reviewCoverPaths = emptyList(),
                    movieReviewCoverPaths = listOf(alias),
                    videoThumbnailPaths = emptyList()
                )
            )
            assertTrue(
                isReviewCoverReferenced(
                    candidatePath = cover.path,
                    reviewCoverPaths = emptyList(),
                    movieReviewCoverPaths = emptyList(),
                    videoThumbnailPaths = listOf(alias)
                )
            )
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun backupSchemaVersionKeepsLegacyCompatibilityAndRejectsFutureVersions() {
        val gson = com.google.gson.Gson()
        val legacy = gson.fromJson(
            """{"videos":[],"reviews":[]}""",
            LibraryBackup::class.java
        )
        assertNull(legacy.schemaVersion)
        assertTrue(isSupportedLibraryBackupSchemaVersion(legacy.schemaVersion))

        val current = LibraryBackup(videos = emptyList(), reviews = emptyList())
        assertEquals(3, CURRENT_LIBRARY_BACKUP_SCHEMA_VERSION)
        assertEquals(CURRENT_LIBRARY_BACKUP_SCHEMA_VERSION, current.schemaVersion)
        assertTrue(isSupportedLibraryBackupSchemaVersion(1))
        assertTrue(isSupportedLibraryBackupSchemaVersion(current.schemaVersion))
        assertTrue(gson.toJson(current).contains("\"schemaVersion\":3"))

        assertFalse(
            isSupportedLibraryBackupSchemaVersion(
                CURRENT_LIBRARY_BACKUP_SCHEMA_VERSION + 1
            )
        )
    }

    @Test
    fun backupReviewOwnershipAcceptsValidVideoAndStandaloneLinks() {
        val videos = listOf(video(1L))
        val reviews = listOf(standaloneRoot(20L))
        val movieReviews = listOf(
            movieReview(videoId = 1L),
            movieReview(videoId = 0L, standaloneReviewId = 20L)
        )

        assertTrue(hasValidBackupReviewOwnership(videos, reviews, movieReviews))
    }

    @Test
    fun backupReviewOwnershipAcceptsSeriesKeyOnlyOnStandaloneRoot() {
        val seriesRoot = standaloneRoot(21L).copy(seriesKey = "folder:tree/work")
        assertTrue(hasValidBackupReviewOwnership(emptyList(), listOf(seriesRoot), emptyList()))

        val linkedVideoNote = ReviewEntry(
            id = 22L,
            videoId = 1L,
            content = "随记",
            createdAt = 1L,
            seriesKey = "folder:tree/work"
        )
        assertFalse(hasValidBackupReviewOwnership(listOf(video(1L)), listOf(linkedVideoNote), emptyList()))

        val childWithSeriesKey = ReviewEntry(
            id = 23L,
            videoId = null,
            content = "子随记",
            createdAt = 1L,
            standaloneGroupId = 21L,
            seriesKey = "folder:tree/work"
        )
        assertFalse(hasValidBackupReviewOwnership(emptyList(), listOf(seriesRoot, childWithSeriesKey), emptyList()))
    }

    @Test
    fun backupReviewOwnershipRejectsMissingVideoAndStandaloneRoot() {
        val videos = listOf(video(1L))
        val reviews = listOf(
            ReviewEntry(id = 30L, videoId = 999L, content = "孤立随记", createdAt = 1L),
            standaloneRoot(20L)
        )
        val movieReviews = listOf(
            movieReview(videoId = 999L),
            movieReview(videoId = 0L, standaloneReviewId = 999L)
        )

        assertFalse(hasValidBackupReviewOwnership(videos, reviews, movieReviews))
    }

    @Test
    fun backupReviewOwnershipRejectsStandaloneChildWithoutRoot() {
        val orphanedChild = ReviewEntry(
            id = 41L,
            videoId = null,
            content = "独立记录子随记",
            createdAt = 1L,
            standaloneGroupId = 999L
        )

        assertFalse(
            hasValidBackupReviewOwnership(
                videos = emptyList(),
                reviews = listOf(orphanedChild),
                movieReviews = emptyList()
            )
        )
    }

    @Test
    fun backupReviewOwnershipRejectsBlankReviewContent() {
        val blankReview = ReviewEntry(
            id = 40L,
            videoId = null,
            content = "   ",
            createdAt = 1L
        )

        assertFalse(
            hasValidBackupReviewOwnership(
                videos = emptyList(),
                reviews = listOf(blankReview),
                movieReviews = emptyList()
            )
        )
    }


    @Test
    fun backupReviewOwnershipRejectsConflictingOwnersInvalidIdsAndDuplicateIds() {
        val validVideo = listOf(video(1L))
        val root = standaloneRoot(20L)
        val doubleOwned = ReviewEntry(
            id = 21L,
            videoId = 1L,
            content = "双重归属",
            createdAt = 1L,
            standaloneGroupId = 20L
        )
        val standaloneChild = ReviewEntry(
            id = 21L,
            videoId = null,
            content = "子记录",
            createdAt = 1L,
            standaloneGroupId = 20L
        )

        assertFalse(hasValidBackupReviewOwnership(validVideo, listOf(root, doubleOwned), emptyList()))
        assertFalse(hasValidBackupReviewOwnership(emptyList(), listOf(standaloneRoot(0L)), emptyList()))
        assertFalse(
            hasValidBackupReviewOwnership(
                emptyList(),
                listOf(root, standaloneChild),
                listOf(movieReview(videoId = 0L, standaloneReviewId = 0L))
            )
        )
        assertFalse(hasValidBackupReviewOwnership(validVideo, listOf(root, root.copy(content = "重复 ID")), emptyList()))
        assertFalse(hasValidBackupReviewOwnership(validVideo, listOf(root), listOf(movieReview(1L).copy(id = 0L))))
    }

    @Test
    fun legacyBackupsWithoutReviewsArrayRemainValid() {
        val legacyVideo = video(7L).copy(
            review = "旧版影片随记",
            rating = 4f,
            lastPlayedAt = 300L
        )

        // The legacy root-array import path supplies no explicit reviews array.
        assertTrue(
            hasValidBackupReviewOwnership(
                videos = listOf(legacyVideo),
                reviews = null,
                movieReviews = emptyList()
            )
        )

        // Older object backups also omit the reviews property entirely.
        val json = com.google.gson.Gson().toJson(
            mapOf("videos" to listOf(legacyVideo))
        )
        val restored = com.google.gson.Gson().fromJson(json, LibraryBackup::class.java)
        assertNull(restored.reviews)
        assertTrue(
            hasValidBackupReviewOwnership(
                videos = restored.videos,
                reviews = restored.reviews,
                movieReviews = restored.movieReviews.orEmpty()
            )
        )
    }

    private fun createTempDirectory(prefix: String): File =
        java.nio.file.Files.createTempDirectory(prefix).toFile()
}
