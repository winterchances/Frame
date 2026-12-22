package com.frame.cinema

import org.json.JSONObject

internal val MovieReviewScoreDimensions = listOf("剧情", "建模", "人设", "制作", "音乐", "偏好")

internal fun parseMovieReviewScores(json: String?): Map<String, Float> {
    if (json.isNullOrBlank()) return emptyMap()
    return runCatching {
        val objectValue = JSONObject(json)
        MovieReviewScoreDimensions.mapNotNull { key ->
            if (!objectValue.has(key) || objectValue.isNull(key)) null
            else {
                val score = objectValue.optDouble(key, Double.NaN).toFloat()
                    .takeIf { it.isFinite() && it in 0f..10f }
                score?.let { key to it }
            }
        }.toMap()
    }.getOrDefault(emptyMap())
}

internal fun encodeMovieReviewScores(scores: Map<String, Float>): String? {
    val valid = scores.filter { (key, value) -> key in MovieReviewScoreDimensions && value.isFinite() && value in 0f..10f }
    if (valid.isEmpty()) return null
    return JSONObject().apply { valid.forEach { (key, value) -> put(key, value.toDouble()) } }.toString()
}

internal fun movieReviewAverageScore(json: String?): Float? {
    val values = parseMovieReviewScores(json).values
    return values.takeIf { it.isNotEmpty() }?.average()?.toFloat()?.let { kotlin.math.floor(it * 10f + 0.5f) / 10f }
}

internal fun formatMovieReviewScore(score: Float): String = String.format(java.util.Locale.US, "%.1f", score)


internal data class MovieReviewBodySections(
    val plot: String = "",
    val modeling: String = "",
    val character: String = "",
    val production: String = "",
    val freeText: String = ""
)

private const val MOVIE_REVIEW_BODY_PREFIX = "FRAME_REVIEW_BODY_V1:"
private const val LEGACY_MOVIE_REVIEW_BODY_PREFIX = "\u001eFRAME_REVIEW_BODY_V1:"

internal fun decodeMovieReviewBody(content: String?): MovieReviewBodySections {
    if (content.isNullOrEmpty()) return MovieReviewBodySections()
    val json = when {
        content.startsWith(MOVIE_REVIEW_BODY_PREFIX) -> content.removePrefix(MOVIE_REVIEW_BODY_PREFIX)
        content.startsWith(LEGACY_MOVIE_REVIEW_BODY_PREFIX) -> content.removePrefix(LEGACY_MOVIE_REVIEW_BODY_PREFIX)
        else -> return MovieReviewBodySections(freeText = content)
    }
    return runCatching {
        val value = JSONObject(json)
        MovieReviewBodySections(
            plot = value.optString("plot", ""),
            modeling = value.optString("modeling", ""),
            character = value.optString("character", ""),
            production = value.optString("production", ""),
            freeText = value.optString("freeText", "")
        )
    }.getOrElse {
        MovieReviewBodySections(freeText = content)
    }
}

internal fun encodeMovieReviewBody(body: MovieReviewBodySections): String {
    val hasSections = listOf(body.plot, body.modeling, body.character, body.production)
        .any { it.isNotBlank() }
    if (!hasSections) return body.freeText
    return MOVIE_REVIEW_BODY_PREFIX + JSONObject().apply {
        put("plot", body.plot)
        put("modeling", body.modeling)
        put("character", body.character)
        put("production", body.production)
        put("freeText", body.freeText)
    }.toString()
}

internal fun formatMovieReviewBody(content: String?): String {
    val body = decodeMovieReviewBody(content)
    val sections = listOf(
        "剧情" to body.plot,
        "建模" to body.modeling,
        "人设" to body.character,
        "制作" to body.production
    ).mapNotNull { (title, text) ->
        text.takeIf { it.isNotBlank() }?.let { "◆$title\n$it" }
    }.toMutableList()
    body.freeText.takeIf { it.isNotBlank() }?.let(sections::add)
    return sections.joinToString("\n\n")
}
