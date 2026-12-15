package com.frame.cinema

import java.io.File
import java.io.InputStream
import java.util.UUID
import java.security.MessageDigest

/**
 * Pure data-integrity rules shared by production code and JVM tests.
 */
internal const val CURRENT_LIBRARY_BACKUP_SCHEMA_VERSION = 4

internal fun isSupportedLibraryBackupSchemaVersion(version: Int?): Boolean =
    version == null || version in 1..CURRENT_LIBRARY_BACKUP_SCHEMA_VERSION

internal class BackupAssetDeduplicator {
    private val canonicalOwnerByDigest = mutableMapOf<Pair<String, String>, String>()

    fun referenceFor(storageGroup: String, kind: String, ownerId: Long, bytes: ByteArray): String? {
        require(storageGroup.isNotBlank() && kind.isNotBlank())
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
            (it.toInt() and 0xff).toString(16).padStart(2, '0')
        }
        val digestKey = "$storageGroup:$kind" to digest
        val ownerKey = "$kind/$ownerId"
        val existing = canonicalOwnerByDigest[digestKey]
        if (existing != null) return existing
        canonicalOwnerByDigest[digestKey] = ownerKey
        return null
    }
}
internal fun isReviewCoverReferenced(
    candidatePath: String?,
    reviewCoverPaths: Iterable<String?>,
    movieReviewCoverPaths: Iterable<String?>,
    videoThumbnailPaths: Iterable<String?>
): Boolean {
    if (candidatePath.isNullOrBlank()) return false
    val candidate = runCatching { File(candidatePath).canonicalPath }.getOrNull() ?: return false
    fun matches(path: String?): Boolean =
        !path.isNullOrBlank() &&
            runCatching { File(path).canonicalPath == candidate }.getOrDefault(false)

    return reviewCoverPaths.any(::matches) ||
        movieReviewCoverPaths.any(::matches) ||
        videoThumbnailPaths.any(::matches)
}

internal fun hasValidBackupReviewOwnership(
    videos: List<VideoItem>,
    reviews: List<ReviewEntry>?,
    movieReviews: List<MovieReviewEntry>
): Boolean {
    // Older backups stored notes directly on VideoItem and had no reviews array.
    // Use synthetic positive IDs for validation only; the restore layer lets SQLite
    // assign fresh IDs when it migrates those legacy notes.
    val reviewsToValidate = reviews ?: videos.filter { it.review.isNotBlank() }
        .mapIndexed { index, video ->
            ReviewEntry(
                id = index.toLong() + 1L,
                videoId = video.id,
                content = video.review,
                rating = video.rating,
                createdAt = video.lastPlayedAt.takeIf { it > 0L } ?: video.addedAt
            )
        }

    if (reviewsToValidate.any { it.id <= 0L } ||
        reviewsToValidate.map { it.id }.distinct().size != reviewsToValidate.size ||
        movieReviews.any { it.id <= 0L } ||
        movieReviews.map { it.id }.distinct().size != movieReviews.size
    ) return false

    val videoIds = videos.mapTo(mutableSetOf()) { it.id }
    val standaloneRootIds = reviewsToValidate.asSequence()
        .filter { it.videoId == null && it.standaloneGroupId == null }
        .mapTo(mutableSetOf()) { it.id }

    if (reviewsToValidate.any { review ->
            review.content.isBlank() ||
                (review.seriesKey != null && (
                    review.seriesKey.isBlank() ||
                        review.videoId != null ||
                        review.standaloneGroupId != null
                    )) ||
                when {
                    review.videoId != null && review.standaloneGroupId != null -> true
                    review.videoId != null -> review.videoId !in videoIds
                    review.standaloneGroupId != null ->
                        review.standaloneGroupId !in standaloneRootIds
                    else -> review.id !in standaloneRootIds
                }
        }) return false

    return movieReviews.all { review ->
        review.content.isNotBlank() && if (review.standaloneReviewId == null) {
            review.videoId in videoIds
        } else {
            review.standaloneReviewId > 0L && review.standaloneReviewId in standaloneRootIds
        }
    }
}

/**
 * Writes a new, uniquely named cover and only exposes it after a complete non-empty
 * copy. A failed or interrupted write leaves no temporary file and never overwrites
 * an existing cover.
 */
internal fun writeReviewCoverAtomically(
    directory: File,
    reviewId: Long,
    openInput: () -> InputStream?
): String? = runCatching {
    check(directory.isDirectory || directory.mkdirs()) { "无法创建影评封面目录" }
    val token = UUID.randomUUID().toString()
    val temporary = File(directory, ".review_" + reviewId + "_" + token + ".tmp")
    val target = File(directory, "review_" + reviewId + "_" + token + ".jpg")
    try {
        val input = openInput() ?: return null
        input.use { source ->
            temporary.outputStream().use { output -> source.copyTo(output) }
        }
        check(temporary.isFile && temporary.length() > 0L) { "影评封面为空" }
        check(temporary.renameTo(target)) { "无法保存影评封面" }
        target.absolutePath
    } finally {
        temporary.delete()
    }
}.getOrNull()
