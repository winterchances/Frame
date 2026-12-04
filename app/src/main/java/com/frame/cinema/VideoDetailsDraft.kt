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
    }
}
