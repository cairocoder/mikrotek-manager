package com.cairocoder.mikrotekmanager.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern

object TimestampFormatter {

    private const val TS_TAG_PREFIX = "@ts="
    private val TS_REGEX = Pattern.compile("@ts=(\\d{10,16})")
    private val DURATION_REGEX = Pattern.compile("(\\d+)([wdhms])", Pattern.CASE_INSENSITIVE)

    private val AR_MONTHS = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )
    private val EN_MONTHS = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun extractTimestampFromComment(comment: String?): Long? {
        if (comment.isNullOrBlank()) return null
        val matcher = TS_REGEX.matcher(comment)
        return if (matcher.find()) matcher.group(1)?.toLongOrNull() else null
    }

    fun stripTimestampTag(comment: String?): String {
        if (comment.isNullOrBlank()) return ""
        return comment
            .replace(Regex("\\s*\\|\\s*@ts=\\d{10,16}"), "")
            .replace(Regex("\\s*@ts=\\d{10,16}"), "")
            .trim()
    }

    fun appendTimestampTag(comment: String, epochMillis: Long = System.currentTimeMillis()): String {
        val cleaned = stripTimestampTag(comment)
        return if (cleaned.isBlank()) "$TS_TAG_PREFIX$epochMillis" else "$cleaned | $TS_TAG_PREFIX$epochMillis"
    }

    fun parseRouterOsTime(raw: String?, nowMillis: Long = System.currentTimeMillis()): Long? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null

        val v7 = runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { isLenient = false }.parse(s)?.time
        }.getOrNull()
        if (v7 != null) return v7

        val v6 = runCatching {
            SimpleDateFormat("MMM/dd/yyyy HH:mm:ss", Locale.US).apply { isLenient = false }.parse(s)?.time
        }.getOrNull()
        if (v6 != null) return v6

        val v6Short = runCatching {
            val year = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.YEAR)
            val withYear = s.replaceFirst(" ", "/$year ")
            SimpleDateFormat("MMM/dd/yyyy HH:mm:ss", Locale.US).apply { isLenient = false }.parse(withYear)?.time
        }.getOrNull()
        if (v6Short != null) return v6Short

        return null
    }

    fun parseLastSeenDurationMillis(raw: String?, nowMillis: Long = System.currentTimeMillis()): Long? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty() || s.equals("never", ignoreCase = true)) return null
        val matcher = DURATION_REGEX.matcher(s)
        var totalSeconds = 0L
        var found = false
        while (matcher.find()) {
            val value = matcher.group(1)?.toLongOrNull() ?: continue
            val unit = matcher.group(2)?.lowercase(Locale.US) ?: continue
            found = true
            totalSeconds += when (unit) {
                "w" -> value * 7L * 86400L
                "d" -> value * 86400L
                "h" -> value * 3600L
                "m" -> value * 60L
                "s" -> value
                else -> 0L
            }
        }
        if (!found) return null
        return (nowMillis - totalSeconds * 1000L).coerceAtLeast(0L)
    }

    fun resolveEntryTimestamp(comment: String?, creationTime: String?, nowMillis: Long = System.currentTimeMillis()): Long? {
        return extractTimestampFromComment(comment)
            ?: parseRouterOsTime(creationTime, nowMillis)
    }

    fun formatTimestamp(
        epochMillis: Long,
        lang: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val minStr = minute.toString().padStart(2, '0')
        val amPm = if (lang == AppLanguage.AR) {
            if (hour24 < 12) "ص" else "م"
        } else {
            if (hour24 < 12) "AM" else "PM"
        }
        val dateStr = if (lang == AppLanguage.AR) {
            "$day ${AR_MONTHS[monthIdx]} • $hour12:$minStr $amPm"
        } else {
            "${EN_MONTHS[monthIdx]} $day • $hour12:$minStr $amPm"
        }
        val rel = formatRelative(epochMillis, lang, nowMillis)
        return "$dateStr ($rel)"
    }

    fun formatRelative(
        epochMillis: Long,
        lang: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val diffSec = ((nowMillis - epochMillis) / 1000L).coerceAtLeast(0L)
        return if (lang == AppLanguage.AR) {
            when {
                diffSec < 60L -> "الآن"
                diffSec < 3600L -> "منذ ${diffSec / 60L} د"
                diffSec < 86400L -> "منذ ${diffSec / 3600L} س"
                else -> "منذ ${diffSec / 86400L} ي"
            }
        } else {
            when {
                diffSec < 60L -> "just now"
                diffSec < 3600L -> "${diffSec / 60L}m ago"
                diffSec < 86400L -> "${diffSec / 3600L}h ago"
                else -> "${diffSec / 86400L}d ago"
            }
        }
    }
}
