package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.util.AppLanguage
import com.cairocoder.mikrotekmanager.util.Formatters
import com.cairocoder.mikrotekmanager.util.TimestampFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimestampFormatterTest {

    @Test
    fun parsesRouterOsV7AndV6CreationTime() {
        val v7 = TimestampFormatter.parseRouterOsTime("2026-12-21 17:02:14")
        val v6 = TimestampFormatter.parseRouterOsTime("dec/21/2026 17:02:14")
        assertNotNull(v7)
        assertNotNull(v6)
        assertEquals(v7, v6)
    }

    @Test
    fun appendsExtractsAndStripsCommentTimestampWithoutLeakingIntoNickname() {
        val ts = 1766330534000L
        val tagged = TimestampFormatter.appendTimestampTag("AA:BB:CC:DD:EE:FF | Living Room TV", ts)
        assertTrue(tagged.contains("@ts=$ts"))
        assertEquals(ts, TimestampFormatter.extractTimestampFromComment(tagged))
        assertEquals("AA:BB:CC:DD:EE:FF | Living Room TV", TimestampFormatter.stripTimestampTag(tagged))

        // extractNickname must NEVER include @ts=
        val nick = Formatters.extractNickname(tagged)
        assertEquals("Living Room TV", nick)
        assertFalse(nick.contains("@ts="))
    }

    @Test
    fun parsesDhcpLastSeenDurationsAndFormatsBilingual() {
        val now = 1766330714000L
        val threeMinAgo = TimestampFormatter.parseLastSeenDurationMillis("3m0s", now)
        assertEquals(now - 180_000L, threeMinAgo)

        val ar = TimestampFormatter.formatTimestamp(now - 180_000L, AppLanguage.AR, now)
        val en = TimestampFormatter.formatTimestamp(now - 180_000L, AppLanguage.EN, now)
        assertTrue("AR should contain relative mins: $ar", ar.contains("منذ 3 د"))
        assertTrue("EN should contain relative mins: $en", en.contains("3m ago"))
    }
}
