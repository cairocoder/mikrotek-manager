package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.data.CloudConfigDefaults
import com.cairocoder.mikrotekmanager.model.TrafficFlowStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class CloudConfigDefaultsTest {

    private val fallback = TrafficFlowStatus.DEFAULT_CLOUD_API_URL

    @Test
    fun url_fallsBackToBuildDefaultThenHardcodedDefault() {
        assertEquals("https://mikroguard.cairocoder.com", CloudConfigDefaults.resolveUrl(null, "https://mikroguard.cairocoder.com", fallback))
        assertEquals("https://mikroguard.cairocoder.com", CloudConfigDefaults.resolveUrl("  ", "", fallback))
        assertEquals(fallback, CloudConfigDefaults.resolveUrl("", null, fallback))
    }

    @Test
    fun url_savedValueWinsAndIsNormalized() {
        assertEquals("https://example.test", CloudConfigDefaults.resolveUrl(" https://example.test/ ", "https://mikroguard.cairocoder.com", fallback))
    }

    @Test
    fun build_hasNoBakedCloudTokenField() {
        val hasField = BuildConfig::class.java.declaredFields.any { it.name == "DEFAULT_CLOUD_TOKEN" }
        assertFalse("Universal APK must not carry a baked-in cloud token", hasField)
    }

    @Test
    fun gradle_doesNotReadCloudTokenFromLocalProperties() {
        val candidates = listOf(File("build.gradle.kts"), File("app/build.gradle.kts"), File("../app/build.gradle.kts"))
        val gradle = candidates.firstOrNull { it.exists() }
        if (gradle != null) {
            val text = gradle.readText()
            assertFalse(text.contains("cloudToken"))
            assertFalse(text.contains("DEFAULT_CLOUD_TOKEN"))
        }
    }
}
