package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.util.OtaUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaUpdateManagerTest {

    private val sampleSelfHostedJson = """
        {
          "versionName": "1.8.0",
          "versionCode": 11,
          "apkUrl": "https://mikroguard.cairocoder.com/releases/MikroGuard-v1.8.0.apk",
          "sizeBytes": 24600000,
          "md5": "abc123def456",
          "notesAr": "واجهة جديدة سهلة وأيقونات مخصصة وإصلاح الـ VPN",
          "notesEn": "Friendly UI redesign, custom duotone icons, and VPN disconnect fix"
        }
    """.trimIndent()

    private val sampleGithubJson = """
        {
          "tag_name": "v1.8.0",
          "body": "GitHub fallback release notes",
          "assets": [
            {
              "name": "MikroGuard-v1.8.0.apk",
              "browser_download_url": "https://github.com/cairocoder/mikrotek-manager/releases/download/v1.8.0/MikroGuard-v1.8.0.apk",
              "size": 24600000
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesSelfHostedManifestWhenNewer() {
        val result = OtaUpdateManager.parseSelfHostedManifest(sampleSelfHostedJson, "1.7.0", 10)
        assertTrue(result.valid)
        val update = result.update
        assertNotNull(update)
        assertEquals("v1.8.0", update!!.tagName)
        assertEquals("1.8.0", update.versionName)
        assertEquals(11, update.versionCode)
        assertEquals("https://mikroguard.cairocoder.com/releases/MikroGuard-v1.8.0.apk", update.apkDownloadUrl)
        assertEquals("mikroguard.cairocoder.com", update.source)
        assertEquals("abc123def456", update.md5)
    }

    @Test
    fun selfHostedManifestUpToDateDoesNotTriggerFallback() {
        var fallbackCalled = false
        val update = OtaUpdateManager.checkWithFetchers(
            currentVersionName = "1.8.0",
            currentVersionCode = 11,
            fetchPrimary = { sampleSelfHostedJson },
            fetchGithubFallback = {
                fallbackCalled = true
                sampleGithubJson
            }
        )
        assertNull(update)
        assertFalse(fallbackCalled)
    }

    @Test
    fun fallsBackToGithubWhenPrimaryUnreachableOrInvalid() {
        val fromUnreachable = OtaUpdateManager.checkWithFetchers(
            currentVersionName = "1.7.0",
            currentVersionCode = 10,
            fetchPrimary = { throw RuntimeException("Network unreachable") },
            fetchGithubFallback = { sampleGithubJson }
        )
        assertNotNull(fromUnreachable)
        assertEquals("github.com", fromUnreachable!!.source)
        assertEquals("v1.8.0", fromUnreachable.tagName)

        val fromInvalid = OtaUpdateManager.checkWithFetchers(
            currentVersionName = "1.7.0",
            currentVersionCode = 10,
            fetchPrimary = { "{ invalid json" },
            fetchGithubFallback = { sampleGithubJson }
        )
        assertNotNull(fromInvalid)
        assertEquals("github.com", fromInvalid!!.source)
    }
}
