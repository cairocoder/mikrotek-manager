package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.model.DataQuotaPreset
import com.cairocoder.mikrotekmanager.model.DeviceType
import com.cairocoder.mikrotekmanager.model.FirewallRule
import com.cairocoder.mikrotekmanager.util.OtaUpdateManager
import com.cairocoder.mikrotekmanager.util.QuotaAndScheduleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataQuotaAndScheduleTest {

    @Test
    fun verifiesAllSevenDataQuotaPresets() {
        val expectedLabels = listOf("100 MB", "500 MB", "1 GB", "2 GB", "3 GB", "10 GB")
        val limited = DataQuotaPreset.entries.filter { it.bytes > 0L }
        assertEquals(6, limited.size)
        expectedLabels.forEachIndexed { idx, label ->
            assertEquals(label, limited[idx].labelEn)
        }
        assertEquals(100L * 1024 * 1024, DataQuotaPreset.MB_100.bytes)
        assertEquals(500L * 1024 * 1024, DataQuotaPreset.MB_500.bytes)
        assertEquals(1L * 1024 * 1024 * 1024, DataQuotaPreset.GB_1.bytes)
        assertEquals(2L * 1024 * 1024 * 1024, DataQuotaPreset.GB_2.bytes)
        assertEquals(3L * 1024 * 1024 * 1024, DataQuotaPreset.GB_3.bytes)
        assertEquals(10L * 1024 * 1024 * 1024, DataQuotaPreset.GB_10.bytes)
        assertEquals(0L, DataQuotaPreset.UNLIMITED.bytes)
    }

    @Test
    fun parsesAndUpdatesQuotaBytesInQueueComment() {
        val comment = QuotaAndScheduleHelper.withQuotaInComment("Kids iPad", DataQuotaPreset.GB_2.bytes)
        assertEquals(DataQuotaPreset.GB_2.bytes, QuotaAndScheduleHelper.parseQuotaBytesFromComment(comment))

        val cleared = QuotaAndScheduleHelper.withQuotaInComment(comment, 0L)
        assertEquals(0L, QuotaAndScheduleHelper.parseQuotaBytesFromComment(cleared))
        assertTrue(cleared.contains("Kids iPad"))
    }

    @Test
    fun splitsOvernightBedtimeScheduleIntoTwoFirewallWindows() {
        val windows = QuotaAndScheduleHelper.buildBedtimeTimeWindows("22:00", "07:00")
        assertEquals(2, windows.size)
        assertEquals("22:00:00-23:59:59,sun,mon,tue,wed,thu,fri,sat", windows[0])
        assertEquals("00:00:00-07:00:00,sun,mon,tue,wed,thu,fri,sat", windows[1])

        val daytime = QuotaAndScheduleHelper.buildBedtimeTimeWindows("14:00", "16:30")
        assertEquals(1, daytime.size)
        assertEquals("14:00:00-16:30:00,sun,mon,tue,wed,thu,fri,sat", daytime[0])

        val mac = "AA:BB:CC:DD:EE:FF"
        val rules = listOf(
            FirewallRule(id = "*1", chain = "forward", action = "drop", comment = "MIKROTEK_SCHED_AABBCCDDEEFF [22:00-07:00]", srcMacAddress = mac, time = windows[0]),
            FirewallRule(id = "*2", chain = "forward", action = "drop", comment = "MIKROTEK_SCHED_AABBCCDDEEFF [22:00-07:00]", srcMacAddress = mac, time = windows[1])
        )
        val parsed = QuotaAndScheduleHelper.parseBedtimeScheduleFromRules(mac, rules)
        assertNotNull(parsed)
        assertEquals("22:00", parsed!!.startTime)
        assertEquals("07:00", parsed.endTime)
    }

    @Test
    fun guessesDeviceTypeFromHostnameAndComparesSemver() {
        assertEquals(DeviceType.PHONE, DeviceType.guessFromName("iPhone-15"))
        assertEquals(DeviceType.LAPTOP, DeviceType.guessFromName("MacBook-Pro"))
        assertEquals(DeviceType.TV, DeviceType.guessFromName("LG-WebOS-TV"))
        assertEquals(DeviceType.GAMING, DeviceType.guessFromName("PS5-LivingRoom"))

        assertTrue(OtaUpdateManager.isNewerVersion("1.3.0", "1.3.1"))
        assertTrue(OtaUpdateManager.isNewerVersion("1.3.0", "v1.4.0"))
        assertFalse(OtaUpdateManager.isNewerVersion("1.3.0", "1.3.0"))
        assertFalse(OtaUpdateManager.isNewerVersion("1.3.0", "1.2.1"))
    }
}
