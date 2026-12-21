package com.cairocoder.mikrotekmanager.util

import java.util.Locale

object Formatters {

    fun formatBytes(bytes: Long): String {
        val safe = if (bytes < 0L) 0L else bytes
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
            safe < 1024L * 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f TB", safe / (1024.0 * 1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatRateBps(bps: Long): String {
        val safe = if (bps < 0L) 0L else bps
        return when {
            safe < 1_000L -> "$safe bps"
            safe < 1_000_000L -> String.format(Locale.US, "%.1f Kbps", safe / 1_000.0)
            safe < 1_000_000_000L -> String.format(Locale.US, "%.2f Mbps", safe / 1_000_000.0)
            else -> String.format(Locale.US, "%.2f Gbps", safe / 1_000_000_000.0)
        }
    }

    fun parseLongPair(raw: String?): Pair<Long, Long> {
        if (raw.isNullOrBlank()) return 0L to 0L
        val parts = raw.trim().split("/")
        if (parts.size != 2) return 0L to 0L
        return parseMetricNumber(parts[0]) to parseMetricNumber(parts[1])
    }

    fun parseMetricNumber(raw: String): Long {
        val s = raw.trim()
        if (s.isEmpty()) return 0L
        s.toLongOrNull()?.let { return it }
        val suffix = s.last().uppercaseChar()
        val numPart = s.dropLast(1).toDoubleOrNull() ?: return 0L
        val multiplier = when (suffix) {
            'K' -> 1_000.0
            'M' -> 1_000_000.0
            'G' -> 1_000_000_000.0
            else -> return 0L
        }
        return (numPart * multiplier).toLong()
    }

    fun normalizeIp(target: String?): String {
        if (target.isNullOrBlank()) return ""
        val firstTarget = target.split(",").firstOrNull()?.trim().orEmpty()
        return firstTarget.substringBefore("/").trim()
    }

    fun formatMaxLimit(maxLimit: String?): String {
        if (maxLimit.isNullOrBlank() || maxLimit == "0/0") return "غير محدود"
        val parts = maxLimit.split("/")
        if (parts.size != 2) return maxLimit
        val up = formatLimitToken(parts[0])
        val down = formatLimitToken(parts[1])
        return if (up == down) down else "↓$down / ↑$up"
    }

    private fun formatLimitToken(token: String): String {
        val trimmed = token.trim()
        if (trimmed == "0" || trimmed.isEmpty()) return "∞"
        val numeric = trimmed.toLongOrNull() ?: return trimmed
        return when {
            numeric >= 1_000_000L && numeric % 1_000_000L == 0L -> (numeric / 1_000_000L).toString() + "M"
            numeric >= 1_000L && numeric % 1_000L == 0L -> (numeric / 1_000L).toString() + "k"
            else -> numeric.toString()
        }
    }

    fun extractNickname(comment: String?): String {
        if (comment.isNullOrBlank()) return ""
        val withoutTs = TimestampFormatter.stripTimestampTag(comment)
            .replace(Regex("\\s*quotaBytes=\\d+"), "")
            .trim()
        if (withoutTs.isEmpty()) return ""
        val parts = withoutTs.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return ""
        val candidate = if (parts.size >= 2) parts[1] else parts[0]
        // Ignore internal tags or raw MACs as nicknames
        if (candidate.startsWith("MIKROTEK_", ignoreCase = true)) return ""
        return candidate
    }
}
