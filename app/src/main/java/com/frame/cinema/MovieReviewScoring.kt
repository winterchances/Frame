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
