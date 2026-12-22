package com.goalarchive.app.services

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.goalarchive.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val releaseNotes: String,
    val apkFileName: String?,
    val apkDownloadUrl: String?,
    val expectedSha256: String?
)

sealed class UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Available(val currentVersion: String, val release: ReleaseInfo) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdateManager {

    suspend fun checkGitHubRelease(owner: String, repo: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (owner.isBlank() || repo.isBlank()) {
            return@withContext UpdateCheckResult.NotConfigured
        }
        runCatching {
            val apiUrl = "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/releases/latest"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (conn.responseCode == 404) {
                return@withContext UpdateCheckResult.Error("GitHub पर कोई release नहीं मिली।")
            }
            if (conn.responseCode != 200) {
                return@withContext UpdateCheckResult.Error("अपडेट जाँच विफल (HTTP ${conn.responseCode})")
            }
            val body = conn.inputStream.bufferedReader().readText()
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").removePrefix("v")
            val notes = json.optString("body", "कोई release notes उपलब्ध नहीं")
            val assets = json.optJSONArray("assets")

            var apkName: String? = null
            var apkUrl: String? = null
            var checksumsUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith("-release.apk") || (apkUrl == null && name.endsWith(".apk"))) {
                        apkName = name
                        apkUrl = url
                    } else if (name.equals("checksums.sha256", ignoreCase = true)) {
                        checksumsUrl = url
                    }
                }
            }

            val expectedHash = if (checksumsUrl != null && apkName != null) {
                runCatching { parseChecksumForFile(URL(checksumsUrl).readText(), apkName) }.getOrNull()
            } else null

            val current = BuildConfig.VERSION_NAME
            if (isNewerVersion(tag, current)) {
                UpdateCheckResult.Available(
                    currentVersion = current,
                    release = ReleaseInfo(tag, notes, apkName, apkUrl, expectedHash)
                )
            } else {
                UpdateCheckResult.UpToDate(current)
            }
        }.getOrElse {
            UpdateCheckResult.Error("नेटवर्क त्रुटि: ${it.localizedMessage ?: "कनेक्शन नहीं हो सका"}")
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        downloadUrl: String,
        expectedSha256: String?,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "GoalArchive-update.apk")
            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            val total = conn.contentLength.toLong().coerceAtLeast(1L)
            var downloaded = 0L
            conn.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buf = ByteArray(8192)
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            if (!expectedSha256.isNullOrBlank()) {
                val actualHash = BackupManager.sha256(outFile)
                if (!actualHash.equals(expectedSha256.trim(), ignoreCase = true)) {
                    outFile.delete()
                    error("APK Checksum असफल! डाउनलोड की गई फ़ाइल सुरक्षित नहीं है।")
                }
            }
            outFile
        }
    }

    fun launchPackageInstaller(context: Context, apkFile: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    internal fun parseChecksumForFile(checksumText: String, targetFileName: String): String? {
        return checksumText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .firstNotNullOfOrNull { line ->
                val parts = line.split(Regex("\\s+"))
                if (parts.size >= 2 && parts[1].removePrefix("*") == targetFileName) parts[0] else null
            }
    }

    internal fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.split(".").mapNotNull { it.toIntOrNull() }
        val lParts = local.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
