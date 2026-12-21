package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.util.OuiCacheStore
import com.cairocoder.mikrotekmanager.util.OuiOnlineLookup
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OuiOnlineLookupTest {

    @Test
    fun normalizesOui6PrefixesAndParsesApiResponses() {
        assertEquals("CCB11A", OuiOnlineLookup.normalizeOui6("cc:b1:1a:22:33:44"))
        assertEquals("001122", OuiOnlineLookup.normalizeOui6("00-11-22-33-44-55"))
        assertNull(OuiOnlineLookup.normalizeOui6("12:34"))

        val hitJson = """{"success":true,"found":true,"macPrefix":"A4B1C2","company":"Xiaomi Communications Co Ltd"}"""
        assertEquals("Xiaomi Communications Co Ltd", OuiOnlineLookup.parseMacLookupAppJson(hitJson))

        val missJson = """{"success":true,"found":false,"company":""}"""
        assertNull(OuiOnlineLookup.parseMacLookupAppJson(missJson))

        assertEquals("Espressif Inc.", OuiOnlineLookup.parseMacVendorsText("Espressif Inc.\n"))
        assertNull(OuiOnlineLookup.parseMacVendorsText("""{"errors":{"detail":"Not Found"}}"""))
        assertNull(OuiOnlineLookup.parseMacVendorsText("<html>429 Too Many Requests</html>"))
    }

    @Test
    fun persistentCacheStoresHitsPermanentlyAndRetriesMissesAfter7Days() {
        val tempFile = File.createTempFile("oui_cache_test_", ".json").apply { deleteOnExit() }
        tempFile.delete()

        val now = 1_700_000_000_000L
        val store1 = OuiCacheStore(tempFile)
        assertTrue(store1.shouldLookup("AABBCC", now))

        store1.put("AABBCC", "Realme Chongqing Mobile", now)
        store1.put("DDEEFF", null, now)

        // Reload from disk in a fresh OuiCacheStore instance
        val store2 = OuiCacheStore(tempFile)
        assertEquals("Realme Chongqing Mobile", store2.getEntry("AABBCC")?.vendor)
        assertFalse("Hit must be cached permanently", store2.shouldLookup("AABBCC", now + 30L * 86_400_000L))
        assertFalse("Miss must not retry immediately", store2.shouldLookup("DDEEFF", now + 3L * 86_400_000L))
        assertTrue("Miss should retry after 7 days", store2.shouldLookup("DDEEFF", now + OuiCacheStore.MISS_RETRY_MS + 1000L))
        assertEquals(mapOf("AABBCC" to "Realme Chongqing Mobile"), store2.getAllKnownVendors())
    }

    @Test
    fun batchLookupSkipsRandomizedAndOfflineKnownMacsAndRespectsMaxPerCycle() = runTest {
        val tempFile = File.createTempFile("oui_batch_test_", ".json").apply { deleteOnExit() }
        tempFile.delete()
        val store = OuiCacheStore(tempFile)

        val fetched = mutableListOf<String>()
        val macs = listOf(
            "1A:00:11:22:33:44", // randomized -> skip
            "CC:B1:1A:00:00:01", // in offline OUI table (Samsung) -> skip
            "00:AA:11:00:00:01", // unknown 1
            "00:AA:22:00:00:02", // unknown 2
            "00:AA:33:00:00:03", // unknown 3
            "00:AA:44:00:00:04"  // unknown 4 (beyond maxPerCycle=3)
        )

        val result = OuiOnlineLookup.lookupBatch(
            macs = macs,
            cache = store,
            maxPerCycle = 3,
            delayMs = 0L,
            fetcher = { mac ->
                fetched.add(mac)
                "Vendor-$mac"
            }
        )

        assertEquals(3, fetched.size)
        assertEquals(3, result.size)
        assertTrue(result.containsKey("00AA11"))
        assertTrue(result.containsKey("00AA22"))
        assertTrue(result.containsKey("00AA33"))
        assertFalse(result.containsKey("00AA44"))
    }
}
