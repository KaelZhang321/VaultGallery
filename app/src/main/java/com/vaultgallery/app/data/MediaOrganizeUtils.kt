package com.vaultgallery.app.data

import java.net.URI

enum class BatchTagMode(val label: String) {
    ADD("追加标签"),
    REMOVE("移除标签"),
    REPLACE("覆盖全部"),
}

/**
 * Pure, unit-tested helpers for batch organizing video titles, tags, and source platform classification.
 */
object MediaOrganizeUtils {
    private val YTDLP_BRACKET_ID_REGEX = Regex("""\s*\[[A-Za-z0-9_-]{6,32}\]\s*$""")
    private val FORMAT_SUFFIX_REGEX = Regex("""(?i)(?:\.f\d{2,4}|\.fhls[-_]\d+|_h26[45]|_avc1|_vp9|_hevc|_dash)\s*$""")
    private val RESOLUTION_PAREN_REGEX = Regex("""(?i)\s*[\(\[]\s*(?:2160p|1440p|1080p|720p|480p|4k|8k|60fps|hdr)\s*[\)\]]\s*$""")
    private val MULTI_SPACE_REGEX = Regex("""[\s\u3000]+""")
    private val MULTI_UNDERSCORE_REGEX = Regex("""_{2,}""")

    /**
     * Cleans noisy yt-dlp / web-downloaded titles while preserving meaningful CJK/Latin words.
     * Strips trailing `[video_id]`, `.f137` / `_h264` suffixes, and collapses ugly whitespace/underscores.
     */
    fun cleanVideoTitle(rawTitle: String): String {
        val original = rawTitle.trim()
        if (original.isEmpty()) return original

        // Separate file extension if present so we don't accidentally strip `.mp4`
        val dotIdx = original.lastIndexOf('.')
        val hasKnownExt = dotIdx > 0 && original.substring(dotIdx + 1).lowercase() in KNOWN_EXTS
        var base = if (hasKnownExt) original.substring(0, dotIdx) else original
        val ext = if (hasKnownExt) original.substring(dotIdx) else ""

        // Iteratively strip known trailing yt-dlp/encoder junk tokens
        repeat(4) {
            val next = base
                .replace(YTDLP_BRACKET_ID_REGEX, "")
                .replace(FORMAT_SUFFIX_REGEX, "")
                .replace(RESOLUTION_PAREN_REGEX, "")
                .trim(' ', '_', '-', '.')
            if (next == base) return@repeat
            base = next
        }

        // Convert runs of underscores to single spaces when the title uses underscores as separators
        if (base.count { it == '_' } >= 2 && !base.contains(' ')) {
            base = base.replace('_', ' ')
        } else {
            base = base.replace(MULTI_UNDERSCORE_REGEX, "_")
        }

        base = base
            .replace(MULTI_SPACE_REGEX, " ")
            .trim(' ', '-', '_', '.', '·', '|')

        if (base.isEmpty()) return original
        return base + ext
    }

    fun parseTagList(raw: String): List<String> {
        return raw.split(",", "，", ";", "；", "\n", " ")
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun applyTagOperation(existingRaw: String, inputRaw: String, mode: BatchTagMode): String {
        val existing = parseTagList(existingRaw).toMutableList()
        val incoming = parseTagList(inputRaw)
        val result = when (mode) {
            BatchTagMode.ADD -> {
                val seen = existing.map { it.lowercase() }.toMutableSet()
                incoming.forEach { tag ->
                    if (seen.add(tag.lowercase())) existing.add(tag)
                }
                existing
            }
            BatchTagMode.REMOVE -> {
                val toRemove = incoming.map { it.lowercase() }.toSet()
                existing.filterNot { it.lowercase() in toRemove }
            }
            BatchTagMode.REPLACE -> incoming
        }
        return result.joinToString(", ")
    }

    /**
     * Maps a media URL to a concise Chinese/universal platform source tag (e.g. `X`, `抖音`, `YouTube`, `B站`).
     */
    fun detectSourcePlatformTag(url: String): String? {
        val host = runCatching { URI(url.trim()).host?.lowercase().orEmpty() }
            .getOrDefault("")
            .removePrefix("www.")
            .removePrefix("m.")
        if (host.isEmpty()) return null
        return when {
            host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com") || host == "t.co" -> "X"
            host.contains("douyin.com") || host.contains("iesdouyin.com") -> "抖音"
            host.contains("tiktok.com") -> "TikTok"
            host.contains("youtube.com") || host == "youtu.be" -> "YouTube"
            host.contains("bilibili.com") || host == "b23.tv" -> "B站"
            host.contains("instagram.com") || host == "instagr.am" -> "Instagram"
            host.contains("xiaohongshu.com") || host == "xhslink.com" -> "小红书"
            host.contains("weibo.com") || host.contains("weibo.cn") -> "微博"
            host.contains("reddit.com") || host == "redd.it" -> "Reddit"
            host.contains("twitch.tv") -> "Twitch"
            else -> null
        }
    }

    private val KNOWN_EXTS = setOf("mp4", "mkv", "mov", "webm", "m4v", "avi", "flv", "ts", "m4a", "mp3", "jpg", "jpeg", "png", "webp")
}
