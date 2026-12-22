package com.goalarchive.app.services

import android.content.Context
import android.net.Uri
import com.goalarchive.app.BuildConfig
import com.goalarchive.app.data.db.AppDatabase
import org.json.JSONObject
import java.io.*
import java.security.MessageDigest
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupManifest(
    val appVersion: String,
    val schemaVersion: Int,
    val backupDateIso: String,
    val fileHashes: Map<String, String>
)

object BackupManager {

    const val CURRENT_SCHEMA_VERSION = 3

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { fis ->
            val buf = ByteArray(8192)
            var read: Int
            while (fis.read(buf).also { read = it } != -1) {
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun isSafeZipPath(baseDir: File, entryName: String): Boolean {
        val canonicalBase = baseDir.canonicalPath + File.separator
        val canonicalTarget = File(baseDir, entryName).canonicalPath
        return canonicalTarget.startsWith(canonicalBase)
    }

    fun exportBackup(context: Context, destinationUri: Uri): Result<BackupManifest> = runCatching {
        AppDatabase.checkpointOnly()
        val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
        val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val hashes = mutableMapOf<String, String>()

        val outStream = context.contentResolver.openOutputStream(destinationUri)
            ?: error("बैकअप फ़ाइल खोलने में त्रुटि")

        var createdManifest: BackupManifest? = null
        outStream.use { out ->
            ZipOutputStream(BufferedOutputStream(out)).use { zos ->
                if (dbFile.exists()) {
                    hashes["database/${AppDatabase.DB_NAME}"] = sha256(dbFile)
                    zos.putNextEntry(ZipEntry("database/${AppDatabase.DB_NAME}"))
                    dbFile.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
                attachmentsDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = "attachments/${file.relativeTo(attachmentsDir).path}"
                    hashes[rel] = sha256(file)
                    zos.putNextEntry(ZipEntry(rel))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }

                val manifest = BackupManifest(
                    appVersion = BuildConfig.VERSION_NAME,
                    schemaVersion = CURRENT_SCHEMA_VERSION,
                    backupDateIso = Instant.now().toString(),
                    fileHashes = hashes
                )
                val json = JSONObject().apply {
                    put("appVersion", manifest.appVersion)
                    put("schemaVersion", manifest.schemaVersion)
                    put("backupDateIso", manifest.backupDateIso)
                    put("fileHashes", JSONObject(manifest.fileHashes))
                }
                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(json.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                createdManifest = manifest
            }
        }
        createdManifest ?: error("बैकअप लिखने में त्रुटि")
    }

    fun restoreBackup(context: Context, sourceUri: Uri): Result<BackupManifest> = runCatching {
        val tempDir = File(context.cacheDir, "restore_staging_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            var manifestJson: JSONObject? = null
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val currentEntry = entry
                        val name = currentEntry.name
                        if (!isSafeZipPath(tempDir, name)) error("असुरक्षित बैकअप पथ अवरुद्ध: $name")
                        val outFile = File(tempDir, name)
                        outFile.parentFile?.mkdirs()
                        if (!currentEntry.isDirectory) {
                            outFile.outputStream().use { zis.copyTo(it) }
                            if (name == "manifest.json") {
                                manifestJson = JSONObject(outFile.readText(Charsets.UTF_8))
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("बैकअप फ़ाइल पढ़ी नहीं जा सकी")

            val json = manifestJson ?: error("अमान्य बैकअप: manifest.json अनुपस्थित है")
            val schemaVer = json.getInt("schemaVersion")
            if (schemaVer > CURRENT_SCHEMA_VERSION) {
                error("यह बैकअप नए ऐप संस्करण (schema $schemaVer) का है। कृपया पहले ऐप अपडेट करें।")
            }

            val hashesObj = json.getJSONObject("fileHashes")
            val expectedHashes = mutableMapOf<String, String>()
            hashesObj.keys().forEach { key -> expectedHashes[key] = hashesObj.getString(key) }

            for ((relPath, expectedHash) in expectedHashes) {
                val stagedFile = File(tempDir, relPath)
                if (!stagedFile.exists()) error("बैकअप अधूरा है: $relPath गायब है")
                if (sha256(stagedFile) != expectedHash) error("बैकअप फ़ाइल क्षतिग्रस्त (corrupt) है: $relPath")
            }

            val safetyFile = File(context.filesDir, "safety_pre_restore.zip")
            exportBackup(context, Uri.fromFile(safetyFile)).getOrThrow()

            AppDatabase.checkpointAndClose()
            val targetDb = context.getDatabasePath(AppDatabase.DB_NAME)
            File("${targetDb.absolutePath}-wal").delete()
            File("${targetDb.absolutePath}-shm").delete()

            val stagedDb = File(tempDir, "database/${AppDatabase.DB_NAME}")
            if (stagedDb.exists()) {
                targetDb.parentFile?.mkdirs()
                stagedDb.copyTo(targetDb, overwrite = true)
            }
            val stagedAttachments = File(tempDir, "attachments")
            if (stagedAttachments.exists()) {
                val targetAttachments = File(context.filesDir, "attachments").apply { mkdirs() }
                stagedAttachments.copyRecursively(targetAttachments, overwrite = true)
            }

            // Re-open fresh Room DB immediately so any schema migrations (v1/v2 -> v3) run right now
            AppDatabase.getInstance(context.applicationContext).openHelper.writableDatabase

            BackupManifest(
                appVersion = json.optString("appVersion", "1.0.0"),
                schemaVersion = schemaVer,
                backupDateIso = json.optString("backupDateIso", ""),
                fileHashes = expectedHashes
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
