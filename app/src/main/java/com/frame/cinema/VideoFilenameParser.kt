package com.frame.cinema

import com.google.gson.Gson
import java.util.Locale
import java.math.BigDecimal

data class ParsedFilenameMetadata(
    val chineseTitle: String? = null,
    val englishTitle: String? = null,
    val season: Int? = null,
    val episodeStart: Double? = null,
    val episodeEnd: Double? = null,
    val episodeType: String? = null,
    val languageTags: List<String> = emptyList(),
    val subtitleTags: List<String> = emptyList(),
    val technicalInfo: Map<String, List<String>> = emptyMap()
) {
    val displayTitle: String
        get() = listOfNotNull(chineseTitle, englishTitle).joinToString(" ").ifBlank { "" }
}

data class ParsedVideoFilename(val displayTitle: String, val metadata: ParsedFilenameMetadata)

private val filenameMetadataGson = Gson()

private data class EpisodeMetadataCacheKey(
    val filenameMetadataJson: String?,
    val originalFileName: String?,
    val name: String,
    val nameManuallyEdited: Boolean
)

private data class EpisodeMetadataCacheEntry(
    val metadata: ParsedFilenameMetadata?
)

private val episodeMetadataCache = object : LinkedHashMap<EpisodeMetadataCacheKey, EpisodeMetadataCacheEntry>(1024, 0.75f, true) {
    override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<EpisodeMetadataCacheKey, EpisodeMetadataCacheEntry>?
    ): Boolean = size > 1024
}

private val episodeBadgeCache = object : LinkedHashMap<String, String>(512, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
        size > 512
}

private fun cachedEpisodeBadge(key: String): String? = synchronized(episodeBadgeCache) {
    episodeBadgeCache[key]
}

private fun cacheEpisodeBadge(key: String, value: String) = synchronized(episodeBadgeCache) {
    episodeBadgeCache[key] = value
}

/**
 * Resolves episode metadata consistently for poster badges, player titles and
 * library sorting. An explicitly edited title may override the imported
 * episode number when it contains one; otherwise imported metadata remains the
 * fallback so editing only the display title does not lose a known episode.
 *
 * The bounded cache is shared by sorting and poster badges so the same video
 * does not repeatedly deserialize its metadata or run the filename parser.
 */
internal fun episodeMetadataForVideo(video: VideoItem): ParsedFilenameMetadata? {
    val key = EpisodeMetadataCacheKey(
        filenameMetadataJson = video.filenameMetadataJson,
        originalFileName = video.originalFileName,
        name = video.name,
        nameManuallyEdited = video.nameManuallyEdited
    )
    synchronized(episodeMetadataCache) {
        if (episodeMetadataCache.containsKey(key)) {
            return episodeMetadataCache.getValue(key).metadata
        }
    }

    val metadata = parseEpisodeMetadataForVideo(video)
    synchronized(episodeMetadataCache) {
        episodeMetadataCache[key] = EpisodeMetadataCacheEntry(metadata)
    }
    return metadata
}

internal data class ManualVideoTitleUpdate(
    val name: String,
    val filenameMetadataJson: String?
)

/**
 * Synchronizes filename metadata with a manually edited display title.
 * An explicit episode in the edit replaces the stored episode; otherwise the
 * previous season and episode range are preserved while the title is updated.
 */
internal fun prepareManualVideoTitleUpdate(
    enteredName: String,
    existingFilenameMetadataJson: String?
): ManualVideoTitleUpdate {
    val existingMetadata = existingFilenameMetadataJson
        ?.takeIf { it.isNotBlank() }
        ?.let { json ->
            runCatching {
                filenameMetadataGson.fromJson(json, ParsedFilenameMetadata::class.java)
            }.getOrNull()
        }
    val parsed = VideoFilenameParser.parse(enteredName)
        ?: return ManualVideoTitleUpdate(enteredName, existingFilenameMetadataJson)

    val hasExplicitEpisode = parsed.metadata.episodeStart?.let { it > 0.0 } == true
    val mergedMetadata = parsed.metadata.copy(
        season = parsed.metadata.season ?: existingMetadata?.season,
        episodeStart = if (hasExplicitEpisode) parsed.metadata.episodeStart else existingMetadata?.episodeStart,
        episodeEnd = if (hasExplicitEpisode) parsed.metadata.episodeEnd else existingMetadata?.episodeEnd,
        episodeType = if (hasExplicitEpisode) parsed.metadata.episodeType else existingMetadata?.episodeType,
        languageTags = (existingMetadata?.languageTags.orEmpty() + parsed.metadata.languageTags).distinct(),
        subtitleTags = (existingMetadata?.subtitleTags.orEmpty() + parsed.metadata.subtitleTags).distinct(),
        technicalInfo = (existingMetadata?.technicalInfo.orEmpty().keys + parsed.metadata.technicalInfo.keys)
            .associateWith { key ->
                (existingMetadata?.technicalInfo?.get(key).orEmpty() +
                    parsed.metadata.technicalInfo[key].orEmpty()).distinct()
            }
    )
    return ManualVideoTitleUpdate(
        name = if (hasExplicitEpisode) parsed.displayTitle else enteredName,
        filenameMetadataJson = filenameMetadataGson.toJson(mergedMetadata)
    )
}

private fun parseEpisodeMetadataForVideo(video: VideoItem): ParsedFilenameMetadata? {
    val storedMetadata = video.filenameMetadataJson
        ?.takeIf { it.isNotBlank() }
        ?.let { json ->
            runCatching {
                filenameMetadataGson.fromJson(json, ParsedFilenameMetadata::class.java)
            }.getOrNull()
        }

    if (video.nameManuallyEdited) {
        val editedTitleMetadata = VideoFilenameParser.parse(video.name)?.metadata
        if (editedTitleMetadata?.episodeStart != null) {
            return editedTitleMetadata.copy(
                season = editedTitleMetadata.season ?: storedMetadata?.season
            )
        }
    }

    if (storedMetadata != null) {
        val sourceName = video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
        if (storedMetadata.episodeStart != null) {
            if (VideoFilenameParser.hasAmbiguousBilingualNumericSuffix(sourceName)) {
                return VideoFilenameParser.parse(sourceName)?.metadata
                    ?: storedMetadata.copy(episodeStart = null, episodeEnd = null, episodeType = null)
            }
            return storedMetadata
        }
        if (!VideoFilenameParser.containsEpisodeMarker(sourceName)) return storedMetadata
        return VideoFilenameParser.parse(sourceName)?.metadata ?: storedMetadata
    }

    val sourceName = video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
    return VideoFilenameParser.parse(sourceName)?.metadata
}

private fun formatEpisodeNumber(value: Double): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

/** A compact label for poster overlays; absent or invalid metadata stays hidden. */
internal fun episodeBadgeText(video: VideoItem): String? {
    val json = video.filenameMetadataJson?.takeIf { it.isNotBlank() }.orEmpty()
    val originalName = video.originalFileName.orEmpty()
    val cacheKey = "$json\u0000$originalName\u0000${video.name}\u0000${video.nameManuallyEdited}"
    cachedEpisodeBadge(cacheKey)?.let { return it.ifEmpty { null } }

    val metadata = episodeMetadataForVideo(video)
    val start = metadata?.episodeStart?.takeIf { it > 0 }
    if (start == null && metadata?.episodeType != "番外") {
        cacheEpisodeBadge(cacheKey, "")
        return null
    }
    val label = formatEpisodeBadge(metadata) ?: return null
    cacheEpisodeBadge(cacheKey, label)
    return label
}

/** Resolves episode-only filenames using the known series title as context. */
internal fun episodeBadgeText(video: VideoItem, fallbackWorkTitle: String?): String? {
    val workTitle = fallbackWorkTitle?.trim()?.takeIf { it.isNotBlank() }
    val sourceName = if (video.nameManuallyEdited) video.name
        else video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name

    // Prefer the source filename for standalone special markers. This also
    // corrects stale metadata where a work-title word such as "番外" was
    // previously mistaken for the episode type.
    if (workTitle != null) {
        val contextual = VideoFilenameParser.parseWithWorkTitle(sourceName, workTitle)?.metadata
        val isContextualSpecial = contextual?.let {
            it.episodeType in setOf("SP", "OVA", "OAD", "番外", "特别篇") &&
                (it.episodeStart != null || it.episodeType == "番外")
        } == true
        if (isContextualSpecial) {
            return formatEpisodeBadge(contextual)
        }
    }

    episodeBadgeText(video)?.let { return it }
    if (workTitle == null) return null
    val metadata = VideoFilenameParser.parseWithWorkTitle(sourceName, workTitle)?.metadata ?: return null
    return formatEpisodeBadge(metadata)
}

private fun formatEpisodeBadge(metadata: ParsedFilenameMetadata?): String? {
    val resolved = metadata ?: return null
    val start = resolved.episodeStart?.takeIf { it > 0 }
    if (start == null) return if (resolved.episodeType == "番外") "番外" else null
    val end = resolved.episodeEnd?.takeIf { it >= start && it > 0 }
    val startText = formatEpisodeNumber(start)
    val endText = end?.let(::formatEpisodeNumber)
    val episode = if (end != null && end != start) "EP$startText-$endText" else "EP$startText"
    val typedEpisode = resolved.episodeType?.let {
        val number = if (end != null && end != start) "$startText-$endText" else startText
        "$it$number"
    } ?: episode
    return resolved.season?.takeIf { it > 0 }?.let { "S$it $typedEpisode" } ?: typedEpisode
}

/**
 * Full timeline identity for a review entry: season, episode kind/range, or
 * a standalone season label. Folder provenance supplies a season when the
 * filename itself only carries an episode number.
 */
internal fun recordTimelineEntryLabel(
    video: VideoItem,
    fallbackWorkTitle: String?,
    folderSource: VideoFolderSource? = null
): String? {
    val sourceName = if (video.nameManuallyEdited) video.name
        else video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
    val workTitle = fallbackWorkTitle?.trim()?.takeIf { it.isNotBlank() }
    val metadata = episodeMetadataForVideo(video)
        ?: workTitle?.let { VideoFilenameParser.parseWithWorkTitle(sourceName, it)?.metadata }
    val folderSeason = folderSource?.relativePath
        ?.replace('\\', '/')
        ?.split('/')
        ?.asReversed()
        ?.firstNotNullOfOrNull(VideoFilenameParser::seasonNumberFromFolder)
    val season = metadata?.season?.takeIf { it > 0 }
        ?: folderSeason
        ?: VideoFilenameParser.standaloneSeasonNumber(sourceName)
    val start = metadata?.episodeStart?.takeIf { it > 0 }
        ?: return season?.let { "第${it}季" }
    val end = metadata.episodeEnd?.takeIf { it >= start && it > 0 }
    val startText = formatEpisodeNumber(start)
    val endText = end?.let(::formatEpisodeNumber)
    val number = if (end != null && end != start) "$startText-$endText" else startText
    val episode = when (metadata.episodeType) {
        "SP", "OVA", "OAD" -> "${metadata.episodeType}$number"
        "番外" -> "番外篇$number"
        "特别篇" -> "特别篇$number"
        else -> "EP$number"
    }
    return season?.let { "第${it}季 $episode" } ?: episode
}

/** Episode row title: keep descriptive text after the episode marker, but never show the file extension. */
internal fun episodeDrawerTitle(video: VideoItem, fallbackWorkTitle: String? = null): String =
    VideoFilenameParser.episodeDrawerTitle(video, fallbackWorkTitle)

/** Card subtitle prefers a descriptive episode name; otherwise it shows the parsed episode number. */
internal fun episodeCardSubtitleText(video: VideoItem, fallbackWorkTitle: String? = null): String? {
    val badge = episodeBadgeText(video, fallbackWorkTitle)
    if (badge == null) return recordTimelineEntryLabel(video, fallbackWorkTitle)
    val drawerTitle = episodeDrawerTitle(video, fallbackWorkTitle)
    return drawerTitle.removePrefix(badge).trim().takeIf { it.isNotBlank() } ?: badge
}

/** Subtitle for a video whose membership in a series is already established by the library projection. */
internal fun groupedPlaybackSubtitle(video: VideoItem, seriesTitle: String): String? {
    if (seriesTitle.isBlank()) return null
    val sourceName = if (video.nameManuallyEdited) video.name
        else video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
    VideoFilenameParser.standaloneSeasonNumber(sourceName)?.let { return "第${it}季" }
    return episodeBadgeText(video, seriesTitle)
}

/** Conservative parser: only returns metadata when the remaining title is unambiguous. */
object VideoFilenameParser {
    private val extensionRegex = Regex("""\.(?=[A-Za-z0-9]{1,8}$)(?=[A-Za-z0-9]*[A-Za-z])[A-Za-z0-9]{1,8}$""")
    private val titleDelimiterRegex = Regex("""\s+""")
    private val separatorRegex = Regex("""[\s._\-–—()\[\]{}]+""")
    private val cleanupRegex = Regex("""^[\s._\-–—()\[\]{}]+|[\s._\-–—()\[\]{}]+$""")

    private data class TagRule(val canonical: String, val pattern: Regex)

    private fun rules(vararg entries: Pair<String, String>): List<TagRule> =
        entries.map { (canonical, expression) ->
            TagRule(canonical, Regex("""(?i)(?:^|[\s._\-–—()\[\]{}])(?:$expression)(?=[\s._\-–—()\[\]{}]*$)"""))
        }.sortedByDescending { it.pattern.pattern.length }

    private val subtitleRules = rules(
        "中英双字" to "中英双字|中英字幕|中英双语字幕",
        "中文字幕" to "中文字幕|内嵌中字|内封中字|简体中文字幕|繁体中文字幕",
        "英文字幕" to "英文字幕|内嵌英字|English[ ._-]*Sub(?:title)?s?|ENG[ ._-]*SUB",
        "简中" to "简中|简体中字",
        "繁中" to "繁中|繁体中字",
        "中字" to "中字",
        "英字" to "英字",
        "内嵌字幕" to "内嵌字幕|内封字幕|SUBBED",
        "外挂字幕" to "外挂字幕|外置字幕",
        "硬字幕" to "硬字幕|HARDSUB",
        "软字幕" to "软字幕|SOFTSUB",
        "简体字幕" to "CHS",
        "繁体字幕" to "CHT",
        "双语字幕" to "双语字幕|DUAL[ ._-]*SUB",
        "ASS" to "ASS|SSA",
        "SRT" to "SRT",
        "VTT" to "VTT"
    )

    private val languageRules = rules(
        "繁体中文" to "繁体中文|繁中",
        "普通话" to "普通话|国语|国配|Mandarin",
        "粤语" to "粤语|粤语音轨|Cantonese",
        "中文" to "中文|汉语|华语|Chinese",
        "英语" to "英语|英文|English|EN",
        "日语" to "日语|日文|Japanese|JPN|JP",
        "韩语" to "韩语|韩文|Korean|KOR|KR",
        "法语" to "法语|法文|French|FRA|FR",
        "德语" to "德语|德文|German|DEU|DE",
        "西班牙语" to "西班牙语|西语|Spanish|SPA|ES",
        "泰语" to "泰语|泰文|Thai|THA|TH",
        "双语" to "双语|多语|多语言|Multi[ ._-]*Audio"
    )

    private val technicalRules = listOf(
        "resolution" to listOf("2160P", "1080P", "720P", "576P", "480P", "4320P", "8K", "4K"),
        "videoCodec" to listOf("H.264", "H264", "AVC", "X264", "H.265", "H265", "HEVC", "X265", "AV1"),
        "audioCodec" to listOf("TRUEHD", "DTS-HD", "DTS", "EAC3", "DDP", "AC3", "AAC", "FLAC", "OPUS", "MP3"),
        "source" to listOf("WEB-DL", "WEBDL", "WEBRIP", "WEB-RIP", "BLURAY", "BDRIP", "BRRIP", "HDTV", "DVDRIP", "REMUX"),
        "hdr" to listOf("DOLBY VISION", "DOVI", "HDR10+", "HDR10", "HDR", "HLG"),
        "other" to listOf("PROPER", "REPACK", "再版", "修复版")
    ).map { (category, values) ->
        category to values.sortedByDescending { it.length }.map { value ->
            value to Regex("""(?i)(?<![\p{L}\p{N}])${Regex.escape(value)}(?![\p{L}\p{N}])""")
        }
    }

    private val chineseNumberMarkerRegex = Regex("""第([零〇一二两三四五六七八九十百]+)(集|季)""")
    private val seasonPattern = Regex("""(?i)(?:第\s*(\d{1,2})\s*季|Season\s*(\d{1,2})|S(\d{1,2}))(?![A-Za-z0-9])""")
    private val specialEpisodePattern = Regex("""(?i)(?<![A-Za-z0-9])(?:SP|OVA|OAD)\s*0*(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~–—至]\s*0*(\d{1,3}(?:\.\d{1,2})?))?|番外篇?(?:\s*0*(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~–—至]\s*0*(\d{1,3}(?:\.\d{1,2})?))?)?|特别篇\s*0*(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~–—至]\s*0*(\d{1,3}(?:\.\d{1,2})?))?""")
    private val numericSuffixEpisodePattern = Regex("""(?<![\p{L}\p{N}])(?:[\(\[\{]\s*)?(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~–—至]\s*(\d{1,3}(?:\.\d{1,2})?))?(?:\s*[\)\]\}])?$""")
    private val contextTitleNoiseRegex = Regex("""[^\p{L}\p{N}]""")
    private val episodePatterns = listOf(
        Regex("""(?i)(?<![A-Za-z0-9])S(\d{1,2})\s*E(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~至]\s*(?:S\d{1,2}\s*E)?(\d{1,3}(?:\.\d{1,2})?))?(?![\d.])"""),
        Regex("""(?i)(?<![A-Za-z0-9])(\d{1,2})x(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~至]\s*(\d{1,3}(?:\.\d{1,2})?))?(?![\d.])"""),
        Regex("""(?i)(?<![A-Za-z0-9])EP\.?\s*(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~至]\s*(\d{1,3}(?:\.\d{1,2})?))?(?![\d.])"""),
        Regex("""(?i)(?<![A-Za-z0-9])E(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~至]\s*(\d{1,3}(?:\.\d{1,2})?))?(?![\d.])"""),
        Regex("""第\s*(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~至]\s*(\d{1,3}(?:\.\d{1,2})?))?\s*集"""),
        Regex("""(?<![\d.])(\d{1,3}(?:\.\d{1,2})?)(?:\s*[-~至]\s*(\d{1,3}(?:\.\d{1,2})?))?\s*集""")
    )

    private fun normalizeChineseNumberMarkers(value: String): String =
        chineseNumberMarkerRegex.replace(value) { match ->
            val number = chineseNumberValue(match.groupValues[1]) ?: return@replace match.value
            "第$number${match.groupValues[2]}"
        }

    private fun chineseNumberValue(value: String): Int? {
        val digits = mapOf('零' to 0, '〇' to 0, '一' to 1, '二' to 2, '两' to 2, '三' to 3,
            '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9)
        if (value.all { it in digits }) {
            return value.fold(0) { total, char -> total * 10 + (digits[char] ?: return null) }
        }
        var section = 0
        var number = 0
        for (char in value) {
            when {
                char in digits -> number = digits[char] ?: return null
                char == '十' -> { section += (if (number == 0) 1 else number) * 10; number = 0 }
                char == '百' -> { section += (if (number == 0) 1 else number) * 100; number = 0 }
                else -> return null
            }
        }
        return (section + number).takeIf { it in 1..999 }
    }

    internal fun seasonNumberFromFolder(folderName: String): Int? {
        val normalized = normalizeChineseNumberMarkers(folderName)
        val match = seasonPattern.find(normalized) ?: return null
        return match.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.toIntOrNull()
    }

    /** Recognizes filenames that consist only of a season label, such as 第一季 or Season 2. */
    internal fun standaloneSeasonNumber(fileName: String): Int? {
        val baseName = extensionRegex.replace(fileName.trim(), "")
        val normalized = normalizeChineseNumberMarkers(baseName).trim()
        val match = seasonPattern.matchEntire(normalized) ?: return null
        return match.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.toIntOrNull()
    }

    private fun hasBilingualTitleParts(value: String): Boolean {
        val parts = splitTitle(value) ?: return false
        return !parts.first.isNullOrBlank() && !parts.second.isNullOrBlank()
    }

    private fun normalizeEpisodeContextTitle(value: String): String =
        contextTitleNoiseRegex.replace(value.lowercase(Locale.ROOT), "")

    internal fun hasAmbiguousBilingualNumericSuffix(fileName: String): Boolean {
        val normalized = normalizeChineseNumberMarkers(extensionRegex.replace(fileName.trim(), ""))
        val bare = numericSuffixEpisodePattern.find(normalized) ?: return false
        val prefix = normalized.substring(0, bare.range.first)
            .trim()
            .trim { it.isWhitespace() || it in "._-–—()[]{}" }
        return prefix.isNotBlank() && hasBilingualTitleParts(prefix)
    }

    internal fun containsEpisodeMarker(fileName: String): Boolean {
        val normalized = normalizeChineseNumberMarkers(extensionRegex.replace(fileName.trim(), ""))
        if (episodePatterns.any { it.containsMatchIn(normalized) }) return true
        if (hasAmbiguousBilingualNumericSuffix(fileName)) return false
        val bare = numericSuffixEpisodePattern.find(normalized) ?: return false
        return normalized.substring(0, bare.range.first).isNotBlank()
    }

    /**
     * Resolves an episode-only filename for display inside an already established
     * series. The work title is applied only as the display title; it is never
     * prepended to the source filename before parsing episode markers.
     */
    internal fun parseWithWorkTitle(fileName: String, workTitle: String): ParsedVideoFilename? {
        val title = workTitle.trim().takeIf { it.isNotBlank() } ?: return parse(fileName)
        val parsed = parse(fileName)
        if (parsed?.metadata?.episodeStart != null) return parsed

        val baseName = extensionRegex.replace(fileName.trim(), "")
            .trim()
            .trim { it.isWhitespace() || it in "._-–—()[]{}" }

        // A filename consisting solely of a special marker (SP1, OVA2,
        // 番外篇3, or unnumbered 番外) must be parsed independently of the work title.
        val special = specialEpisodePattern.matchEntire(baseName)
        if (special != null) {
            val token = special.value.uppercase(Locale.ROOT)
            val type = when {
                token.startsWith("OVA") -> "OVA"
                token.startsWith("OAD") -> "OAD"
                token.startsWith("SP") -> "SP"
                token.startsWith("番外") -> "番外"
                else -> "特别篇"
            }
            val numbers = special.groupValues.drop(1)
                .filter { it.isNotBlank() }
                .mapNotNull(String::toDoubleOrNull)
            val titleParts = splitTitle(title) ?: (title to null)
            val metadata = ParsedFilenameMetadata(
                chineseTitle = titleParts.first,
                englishTitle = titleParts.second,
                episodeStart = numbers.firstOrNull(),
                episodeEnd = numbers.getOrNull(1) ?: numbers.firstOrNull(),
                episodeType = type
            )
            return ParsedVideoFilename(metadata.displayTitle, metadata)
        }

        // Also support episode-only EP01 / S01E02 filenames without allowing
        // unrelated title text to participate in marker detection.
        var explicitEpisode: Triple<Int?, Double?, Double?>? = null
        for ((index, pattern) in episodePatterns.withIndex()) {
            val match = pattern.matchEntire(baseName) ?: continue
            val groups = match.groupValues
            explicitEpisode = if (index == 0 || index == 1) {
                val start = groups.getOrNull(2)?.toDoubleOrNull()
                Triple(
                    groups.getOrNull(1)?.toIntOrNull(),
                    start,
                    groups.getOrNull(3)?.toDoubleOrNull() ?: start
                )
            } else {
                val start = groups.getOrNull(1)?.toDoubleOrNull()
                Triple(
                    null,
                    start,
                    groups.getOrNull(2)?.toDoubleOrNull() ?: start
                )
            }
            break
        }
        if (explicitEpisode != null) {
            val titleParts = splitTitle(title) ?: (title to null)
            val metadata = ParsedFilenameMetadata(
                chineseTitle = titleParts.first,
                englishTitle = titleParts.second,
                season = explicitEpisode.first,
                episodeStart = explicitEpisode.second,
                episodeEnd = explicitEpisode.third
            )
            return ParsedVideoFilename(metadata.displayTitle, metadata)
        }

        val bare = numericSuffixEpisodePattern.find(baseName)
        if (bare != null) {
            val prefix = baseName.substring(0, bare.range.first)
                .trim()
                .trim { it.isWhitespace() || it in "._-–—()[]{}" }
            if (prefix.isBlank() || normalizeEpisodeContextTitle(prefix) == normalizeEpisodeContextTitle(title)) {
                val start = bare.groupValues[1].toDoubleOrNull()
                val end = bare.groupValues.getOrNull(2)?.toDoubleOrNull() ?: start
                val titleParts = splitTitle(title) ?: (title to null)
                val metadata = ParsedFilenameMetadata(
                    chineseTitle = titleParts.first,
                    englishTitle = titleParts.second,
                    episodeStart = start,
                    episodeEnd = end
                )
                return ParsedVideoFilename(metadata.displayTitle, metadata)
            }
        }
        return null
    }

    internal fun episodeDrawerTitle(video: VideoItem, fallbackWorkTitle: String? = null): String {
        val sourceName = if (video.nameManuallyEdited) {
            video.name
        } else {
            video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
        }
        val baseName = extensionRegex.replace(sourceName.trim(), "")
        val badge = episodeBadgeText(video, fallbackWorkTitle) ?: return baseName
        val episodeMatch = episodePatterns.firstNotNullOfOrNull { it.find(baseName) }
            ?: numericSuffixEpisodePattern.find(baseName)
            ?: return badge
        val suffix = baseName.substring(episodeMatch.range.last + 1)
            .trim()
            .trim { it.isWhitespace() || it in "._-–—()[]{}" }
        return if (suffix.isBlank()) badge else "$badge $suffix"
    }

    fun parse(fileName: String): ParsedVideoFilename? {
        val baseName = extensionRegex.replace(fileName.trim(), "")
        if (baseName.isBlank()) return null
        var remaining = baseName

        var season: Int? = null
        var episodeStart: Double? = null
        var episodeEnd: Double? = null
        var episodeType: String? = null
        remaining = normalizeChineseNumberMarkers(remaining)

        val specialMatches = specialEpisodePattern.findAll(remaining).toList()
        val specialMatch = specialMatches.firstOrNull { match ->
            match.groupValues.drop(1).any { it.isNotBlank() }
        } ?: specialMatches.firstOrNull()
        if (specialMatch != null) {
            val token = specialMatch.value.uppercase(Locale.ROOT)
            episodeType = when {
                token.startsWith("OVA") -> "OVA"
                token.startsWith("OAD") -> "OAD"
                token.startsWith("SP") -> "SP"
                token.startsWith("番外") -> "番外"
                else -> "特别篇"
            }
            val numbers = specialMatch.groupValues.drop(1)
                .filter { it.isNotBlank() }
                .mapNotNull(String::toDoubleOrNull)
            episodeStart = numbers.firstOrNull()
            episodeEnd = numbers.getOrNull(1) ?: episodeStart
            // Remove only the selected marker. An unnumbered word such as
            // "番外" may be part of the work title before an explicit SP1 token.
            remaining = remaining.replaceRange(specialMatch.range, " ")
        } else {
            for ((index, pattern) in episodePatterns.withIndex()) {
                val match = pattern.find(remaining) ?: continue
                val groups = match.groupValues
                when (index) {
                    0, 1 -> {
                        season = groups[1].toIntOrNull()
                        episodeStart = groups[2].toDoubleOrNull()
                        episodeEnd = groups.getOrNull(3)?.toDoubleOrNull() ?: episodeStart
                    }
                    else -> {
                        episodeStart = groups[1].toDoubleOrNull()
                        episodeEnd = groups.getOrNull(2)?.toDoubleOrNull() ?: episodeStart
                    }
                }
                remaining = pattern.replace(remaining, " ")
                break
            }
        }

        val seasonMatch = seasonPattern.find(remaining)
        if (seasonMatch != null) {
            season = seasonMatch.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.toIntOrNull() ?: season
            remaining = seasonPattern.replace(remaining, " ")
        }

        if (episodeStart == null) {
            val bareMatch = numericSuffixEpisodePattern.find(remaining)
            val titlePrefix = bareMatch?.let { remaining.substring(0, it.range.first).trim() }.orEmpty()
            if (bareMatch != null &&
                titlePrefix.isNotBlank() &&
                !hasBilingualTitleParts(titlePrefix)
            ) {
                episodeStart = bareMatch.groupValues[1].toDoubleOrNull()
                episodeEnd = bareMatch.groupValues.getOrNull(2)?.toDoubleOrNull() ?: episodeStart
                remaining = numericSuffixEpisodePattern.replace(remaining, " ")
            }
        }

        val technicalInfo = linkedMapOf<String, MutableList<String>>()
        for ((category, patterns) in technicalRules) {
            for ((value, pattern) in patterns) {
                if (pattern.containsMatchIn(remaining)) {
                    technicalInfo.getOrPut(category) { mutableListOf() }.add(value.uppercase(Locale.ROOT))
                    remaining = pattern.replace(remaining, " ")
                }
            }
        }

        val subtitleTags = mutableListOf<String>()
        val languageTags = mutableListOf<String>()
        var removedTag: Boolean
        do {
            removedTag = false
            for (rule in subtitleRules) {
                if (rule.pattern.containsMatchIn(remaining)) {
                    subtitleTags += rule.canonical
                    remaining = rule.pattern.replace(remaining, " ")
                    removedTag = true
                }
            }
            for (rule in languageRules) {
                if (rule.pattern.containsMatchIn(remaining)) {
                    languageTags += rule.canonical
                    remaining = rule.pattern.replace(remaining, " ")
                    removedTag = true
                }
            }
        } while (removedTag)

        remaining = cleanupRegex.replace(remaining, "").replace(separatorRegex, " ").trim()
        if (remaining.isBlank()) return null
        val titleParts = splitTitle(remaining) ?: return null
        val metadata = ParsedFilenameMetadata(
            chineseTitle = titleParts.first,
            englishTitle = titleParts.second,
            season = season,
            episodeStart = episodeStart,
            episodeEnd = episodeEnd,
            episodeType = episodeType,
            languageTags = languageTags.distinct(),
            subtitleTags = subtitleTags.distinct(),
            technicalInfo = technicalInfo.mapValues { it.value.distinct() }
        )
        return ParsedVideoFilename(metadata.displayTitle, metadata)
    }

    private fun splitTitle(value: String): Pair<String?, String?>? {
        val title = value.trim()
        val hasHan = title.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }
        val hasLatin = title.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }
        if (hasHan && !hasLatin) return title to null
        if (hasLatin && !hasHan) return null to title
        if (!hasHan || !hasLatin) return null

        for (delimiter in titleDelimiterRegex.findAll(title)) {
            val left = title.substring(0, delimiter.range.first).trim()
            val right = title.substring(delimiter.range.last + 1).trim()
            if (left.isBlank() || right.isBlank()) continue
            val leftHan = left.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }
            val leftLatin = left.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }
            val rightHan = right.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }
            val rightLatin = right.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }
            if (leftHan && rightLatin && !rightHan) return left to right
            if (leftLatin && !leftHan && rightHan) return right to left
        }
        return null
    }
}


fun matchesVideoFilenameSearch(video: VideoItem, query: String): Boolean {
    val normalized = query.trim()
    if (normalized.isEmpty()) return true
    return video.name.contains(normalized, ignoreCase = true) ||
        video.originalFileName.orEmpty().contains(normalized, ignoreCase = true) ||
        video.filenameMetadataJson.orEmpty().contains(normalized, ignoreCase = true)
}

private fun videoDetailSearchableValues(video: VideoItem): List<String> {
    val details = runCatching {
        com.google.gson.Gson().fromJson<Map<*, *>>(video.detailsJson, Map::class.java)
    }.getOrNull() ?: return emptyList()

    val values = mutableListOf<String>()
    (details["genre"] as? String)?.let(values::add)
    (details["tags"] as? List<*>)?.filterIsInstance<String>()?.forEach(values::add)
    (details["production"] as? String)?.let(values::add)
    (details["platform"] as? String)?.let(values::add)

    return values.map(String::trim).filter { it.isNotEmpty() }.distinct()
}

internal fun matchingVideoDetailSearchValues(video: VideoItem, query: String): List<String> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return emptyList()
    return videoDetailSearchableValues(video)
        .filter { it.contains(normalized, ignoreCase = true) }
}

internal fun videoLibraryDetailDisplayValues(video: VideoItem): List<String> =
    videoDetailSearchableValues(video)

fun matchesVideoLibrarySearch(video: VideoItem, query: String): Boolean {
    val normalized = query.trim()
    if (normalized.isEmpty()) return true
    return matchesVideoFilenameSearch(video, normalized) ||
        matchingVideoDetailSearchValues(video, normalized).isNotEmpty()
}
