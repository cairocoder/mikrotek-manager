package com.cairocoder.mikrotekmanager.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class OtaReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val versionCode: Int = 0,
    val notesAr: String = "",
    val notesEn: String = "",
    val md5: String = "",
    val source: String = "mikroguard.cairocoder.com"
)

data class ManifestParseResult(
    val valid: Boolean,
    val update: OtaReleaseInfo? = null
)

object OtaUpdateManager {

    const val SELF_HOSTED_MANIFEST_URL = "https://mikroguard.cairocoder.com/releases/latest.json"
    const val GITHUB_LATEST_RELEASE_URL = "https://api.github.com/repos/cairocoder/mikrotek-manager/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun isNewerVersion(current: String, remote: String): Boolean {
        val r = remote.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        val c = current.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        val len = maxOf(r.size, c.size)
        for (i in 0 until len) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv > cv) return true
            if (rv < cv) return false
        }
        return false
    }

    /**
     * Parses self-hosted `latest.json` from mikroguard.cairocoder.com.
     * Returns `valid = true, update = null` when the payload is valid and already up-to-date.
     * Returns `valid = false` when the payload is malformed so the caller can fall back to GitHub.
     */
    fun parseSelfHostedManifest(
        jsonBody: String,
        currentVersionName: String,
        currentVersionCode: Int = 0
    ): ManifestParseResult {
        return runCatching {
            val json = JSONObject(jsonBody)
            val versionName = json.optString("versionName", "").trim().removePrefix("v").removePrefix("V")
            val versionCode = json.optInt("versionCode", 0)
            val apkUrl = json.optString("apkUrl", "").trim()
            if (versionName.isBlank() || apkUrl.isBlank()) {
                return ManifestParseResult(valid = false)
            }
            val newerByName = isNewerVersion(currentVersionName, versionName)
            val newerByCode = currentVersionCode > 0 && versionCode > currentVersionCode
            if (!newerByName && !newerByCode) {
                return ManifestParseResult(valid = true, update = null)
            }
            val notesAr = json.optString("notesAr", "").trim()
            val notesEn = json.optString("notesEn", "").trim()
            val combinedNotes = when {
                notesAr.isNotBlank() && notesEn.isNotBlank() -> notesAr
                notesAr.isNotBlank() -> notesAr
                else -> notesEn
            }
            ManifestParseResult(
                valid = true,
                update = OtaReleaseInfo(
                    tagName = "v$versionName",
                    versionName = versionName,
                    releaseNotes = combinedNotes,
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = json.optLong("sizeBytes", 0L),
                    versionCode = versionCode,
                    notesAr = notesAr,
                    notesEn = notesEn,
                    md5 = json.optString("md5", "").trim(),
                    source = "mikroguard.cairocoder.com"
                )
            )
        }.getOrElse { ManifestParseResult(valid = false) }
    }

    /**
     * Parses GitHub Releases `/releases/latest` API response as fallback.
     */
    fun parseGithubRelease(
        jsonBody: String,
        currentVersionName: String
    ): OtaReleaseInfo? {
        return runCatching {
            val json = JSONObject(jsonBody)
            val tag = json.optString("tag_name", "").trim()
            val versionName = tag.removePrefix("v").removePrefix("V")
            if (versionName.isBlank() || !isNewerVersion(currentVersionName, versionName)) {
                return null
            }
            val notes = json.optString("body", "").trim()
            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl = ""
            var apkSize = 0L
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isBlank()) return null
            OtaReleaseInfo(
                tagName = tag,
                versionName = versionName,
                releaseNotes = notes,
                apkDownloadUrl = apkUrl,
                apkSizeBytes = apkSize,
                source = "github.com"
            )
        }.getOrNull()
    }

    /**
     * Pure testable orchestrator: checks primary self-hosted manifest first,
     * falling back to GitHub Releases only if primary fails or returns an invalid payload.
     */
    fun checkWithFetchers(
        currentVersionName: String,
        currentVersionCode: Int = 0,
        fetchPrimary: () -> String?,
        fetchGithubFallback: () -> String?
    ): OtaReleaseInfo? {
        val primaryBody = runCatching { fetchPrimary() }.getOrNull()
        if (!primaryBody.isNullOrBlank()) {
            val parsed = parseSelfHostedManifest(primaryBody, currentVersionName, currentVersionCode)
            if (parsed.valid) {
                return parsed.update
            }
        }
        val fallbackBody = runCatching { fetchGithubFallback() }.getOrNull()
        if (!fallbackBody.isNullOrBlank()) {
            return parseGithubRelease(fallbackBody, currentVersionName)
        }
        return null
    }

    private fun fetchUrlBody(url: String, acceptHeader: String = "application/json"): String? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", acceptHeader)
            .header("User-Agent", "MikroGuard-Android")
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }

    suspend fun checkLatestRelease(
        currentVersionName: String,
        currentVersionCode: Int = 0
    ): OtaReleaseInfo? = withContext(Dispatchers.IO) {
        checkWithFetchers(
            currentVersionName = currentVersionName,
            currentVersionCode = currentVersionCode,
            fetchPrimary = { fetchUrlBody(SELF_HOSTED_MANIFEST_URL, "application/json") },
            fetchGithubFallback = { fetchUrlBody(GITHUB_LATEST_RELEASE_URL, "application/vnd.github+json") }
        )
    }

    suspend fun downloadApk(
        context: Context,
        release: OtaReleaseInfo,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "MikroGuard-${release.tagName}.apk")

        val req = Request.Builder()
            .url(release.apkDownloadUrl)
            .header("User-Agent", "MikroGuard-Android")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Download failed: HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("Empty APK response")
            val total = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
            body.byteStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.write(buffer, 0, n)
                        readTotal += n
                        if (total > 0L) {
                            onProgress((readTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }
        }
        onProgress(1f)
        targetFile
    }

    fun installApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
