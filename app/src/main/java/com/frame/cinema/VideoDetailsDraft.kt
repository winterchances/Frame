package com.frame.cinema

internal data class VideoDetailsDraft(
    val genre: String = "",
    val production: String = "",
    val platform: String = "",
    val tips: String = "",
    val tags: List<String> = emptyList()
) {
    fun isEmpty(): Boolean =
        listOf(genre, production, platform, tips).all { it.isBlank() } && tags.isEmpty()

    companion object {
        fun fromJson(json: String?): VideoDetailsDraft =
            runCatching {
                json?.let { com.google.gson.Gson().fromJson(it, VideoDetailsDraft::class.java) }
            }.getOrNull() ?: VideoDetailsDraft()

        fun toJson(draft: VideoDetailsDraft): String? =
            if (draft.isEmpty()) null else com.google.gson.Gson().toJson(draft)

        fun merge(drafts: List<VideoDetailsDraft>): VideoDetailsDraft {
            val nonEmpty = drafts.filterNot { it.isEmpty() }
            fun firstValue(selector: (VideoDetailsDraft) -> String): String =
                nonEmpty.asSequence().map(selector).firstOrNull { it.isNotBlank() }.orEmpty()

            return VideoDetailsDraft(
                genre = firstValue { it.genre },
                production = firstValue { it.production },
                platform = firstValue { it.platform },
                tips = nonEmpty.asSequence().map { it.tips.trim() }
                    .filter { it.isNotBlank() }.distinct().joinToString("\n\n"),
                tags = nonEmpty.flatMap { it.tags.orEmpty() }.map { it.trim() }
                    .filter { it.isNotBlank() }.distinct()
            )
        }
    }
}
