package com.cairocoder.mikrotekmanager.util

import com.cairocoder.mikrotekmanager.model.BedtimeSchedule
import com.cairocoder.mikrotekmanager.model.FirewallRule

object QuotaAndScheduleHelper {

    const val QUOTA_TAG_PREFIX = "quotaBytes="
    const val SCHED_RULE_PREFIX = "MIKROTEK_SCHED_"
    const val QUOTA_SCHEDULER_NAME = "MIKROTEK_QUOTA_ENFORCER"
    const val DEVICE_QUEUE_PREFIX = "MIKROTEK_DEV_"

    private val quotaRegex = Regex("""quotaBytes=(\d+)""", RegexOption.IGNORE_CASE)
    private val hhmmRegex = Regex("""^([01]?\d|2[0-3]):([0-5]\d)$""")

    fun sanitizeMacForName(mac: String): String {
        val clean = mac.uppercase().replace(Regex("[^A-F0-9]"), "")
        return clean.ifBlank { "UNKNOWN" }
    }

    fun queueNameForDevice(mac: String, ip: String): String {
        val cleanMac = sanitizeMacForName(mac)
        return if (cleanMac != "UNKNOWN") "$DEVICE_QUEUE_PREFIX$cleanMac" else "dev-$ip"
    }

    fun scheduleCommentForMac(mac: String, startTime: String, endTime: String, part: Int = 1): String {
        val cleanMac = sanitizeMacForName(mac)
        return "$SCHED_RULE_PREFIX${cleanMac}_P$part|$startTime-$endTime"
    }

    fun schedulePrefixForMac(mac: String): String {
        return SCHED_RULE_PREFIX + sanitizeMacForName(mac)
    }

    fun parseQuotaBytesFromComment(comment: String?): Long {
        if (comment.isNullOrBlank()) return 0L
        val match = quotaRegex.find(comment) ?: return 0L
        return match.groupValues.getOrNull(1)?.toLongOrNull() ?: 0L
    }

    fun withQuotaInComment(existingComment: String?, quotaBytes: Long): String {
        val cleaned = existingComment.orEmpty()
            .replace(Regex("""\s*\|?\s*quotaBytes=\d+""", RegexOption.IGNORE_CASE), "")
            .trim()
            .trimEnd('|')
            .trim()
        return if (quotaBytes > 0L) {
            if (cleaned.isNotBlank()) "$cleaned | $QUOTA_TAG_PREFIX$quotaBytes" else "$QUOTA_TAG_PREFIX$quotaBytes"
        } else {
            cleaned
        }
    }

    /**
     * Converts a daily bedtime window (e.g. "22:00" to "07:00") into 1 or 2 RouterOS firewall time= strings.
     * Overnight windows (start > end) split cleanly into [start:00-23:59:59] and [00:00:00-end:00].
     */
    fun buildBedtimeTimeWindows(startTime: String, endTime: String): List<String> {
        val start = normalizeHhMm(startTime) ?: throw IllegalArgumentException("Invalid start time: $startTime")
        val end = normalizeHhMm(endTime) ?: throw IllegalArgumentException("Invalid end time: $endTime")
        val days = "sun,mon,tue,wed,thu,fri,sat"
        val startMin = toMinutes(start)
        val endMin = toMinutes(end)
        if (startMin == endMin) {
            throw IllegalArgumentException("Start and end time cannot be equal")
        }
        return if (startMin < endMin) {
            listOf("$start:00-$end:00,$days")
        } else {
            listOf(
                "$start:00-23:59:59,$days",
                "00:00:00-$end:00,$days"
            )
        }
    }

    fun parseBedtimeScheduleFromRules(mac: String, rules: List<FirewallRule>): BedtimeSchedule? {
        if (mac.isBlank()) return null
        val prefix = schedulePrefixForMac(mac)
        val matching = rules.filter { !it.disabled && it.comment.startsWith(prefix, ignoreCase = true) }
        if (matching.isEmpty()) return null
        val comment = matching.first().comment
        val rangePart = comment.substringAfter("|", "")
        val parts = rangePart.split("-")
        if (parts.size == 2 && hhmmRegex.matches(parts[0].trim()) && hhmmRegex.matches(parts[1].trim())) {
            return BedtimeSchedule(parts[0].trim(), parts[1].trim(), enabled = true)
        }
        return BedtimeSchedule("22:00", "07:00", enabled = true)
    }

    fun normalizeHhMm(raw: String): String? {
        val trimmed = raw.trim()
        val match = hhmmRegex.matchEntire(trimmed) ?: return null
        val h = match.groupValues[1].padStart(2, '0')
        val m = match.groupValues[2].padStart(2, '0')
        return "$h:$m"
    }

    private fun toMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    /**
     * Lightweight RouterOS script run every 1m by scheduler MIKROTEK_QUOTA_ENFORCER.
     * Checks MIKROTEK_DEV_* simple queues carrying quotaBytes=<N> and adds over-quota IPs to rejected_devices.
     */
    fun buildQuotaEnforcerScript(): String {
        val d = "$"
        return listOf(
            ":foreach q in=[/queue simple find where name~\"^MIKROTEK_DEV_\" && disabled=no] do={",
            "  :local c [/queue simple get ${d}q comment];",
            "  :local pos [:find ${d}c \"quotaBytes=\"];",
            "  :if ([:typeof ${d}pos] = \"num\") do={",
            "    :local tail [:pick ${d}c (${d}pos + 11) [:len ${d}c]];",
            "    :local sp [:find ${d}tail \" \"];",
            "    :if ([:typeof ${d}sp] = \"num\") do={ :set tail [:pick ${d}tail 0 ${d}sp]; };",
            "    :local quota [:tonum ${d}tail];",
            "    :if (${d}quota > 0) do={",
            "      :local b [/queue simple get ${d}q bytes];",
            "      :local sl [:find ${d}b \"/\"];",
            "      :local up [:tonum [:pick ${d}b 0 ${d}sl]];",
            "      :local dn [:tonum [:pick ${d}b (${d}sl + 1) [:len ${d}b]]];",
            "      :if ((${d}up + ${d}dn) >= ${d}quota) do={",
            "        :local t [/queue simple get ${d}q target];",
            "        :local ip [:pick ${d}t 0 [:find ${d}t \"/\"]];",
            "        :if ([:len [/ip firewall address-list find where list=\"rejected_devices\" && address=${d}ip]] = 0) do={",
            "          /ip firewall address-list add list=\"rejected_devices\" address=${d}ip comment=(\"MIKROTEK_QUOTA_EXCEEDED | \" . ${d}c);",
            "        };",
            "      };",
            "    };",
            "  };",
            "};"
        ).joinToString("\n")
    }
}
