package com.example.domain

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.local.ApkFileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

sealed class InstallCheckResult {
    data object Ready : InstallCheckResult()
    data object NeedsUnknownSourcesPermission : InstallCheckResult()
    data class MissingFile(val message: String) : InstallCheckResult()
}

class ApkStorageManager(private val context: Context) {

    private val apkRootDir: File
        get() = File(context.filesDir, "apks").apply { mkdirs() }

    private val downloadCacheDir: File
        get() = File(context.cacheDir, "downloads").apply { mkdirs() }

    suspend fun saveZipAndExtractApks(
        body: ResponseBody,
        buildRunId: Long,
        repoId: Long,
        repoFullName: String,
        artifactId: Long,
        commitSha: String,
        branch: String,
        buildDateMillis: Long,
        onProgress: (Float) -> Unit = {}
    ): Result<List<ApkFileEntity>> = withContext(Dispatchers.IO) {
        val tempZip = File(downloadCacheDir, "artifact_${artifactId}_${System.currentTimeMillis()}.zip")
        try {
            val totalBytes = body.contentLength()
            body.byteStream().use { input ->
                FileOutputStream(tempZip).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    var downloaded = 0L
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.9f))
                        }
                    }
                    output.flush()
                }
            }

            if (!tempZip.exists() || tempZip.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Downloaded artifact archive is empty."))
            }

            val extractDir = File(apkRootDir, "run_$buildRunId").apply { mkdirs() }
            val extractedEntities = extractApksFromZip(
                zipFile = tempZip,
                destDir = extractDir,
                buildRunId = buildRunId,
                repoId = repoId,
                repoFullName = repoFullName,
                artifactId = artifactId,
                commitSha = commitSha,
                branch = branch,
                buildDateMillis = buildDateMillis
            )

            onProgress(1f)

            if (extractedEntities.isEmpty()) {
                Result.failure(IllegalStateException("Artifact archive did not contain any valid .apk files."))
            } else {
                Result.success(extractedEntities)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { tempZip.delete() }
        }
    }

    fun extractApksFromZip(
        zipFile: File,
        destDir: File,
        buildRunId: Long,
        repoId: Long,
        repoFullName: String,
        artifactId: Long,
        commitSha: String,
        branch: String,
        buildDateMillis: Long
    ): List<ApkFileEntity> = Companion.extractApksFromZip(
        zipFile = zipFile,
        destDir = destDir,
        buildRunId = buildRunId,
        repoId = repoId,
        repoFullName = repoFullName,
        artifactId = artifactId,
        commitSha = commitSha,
        branch = branch,
        buildDateMillis = buildDateMillis
    )

    companion object {
        fun extractApksFromZip(
            zipFile: File,
            destDir: File,
            buildRunId: Long,
            repoId: Long,
            repoFullName: String,
            artifactId: Long,
            commitSha: String,
            branch: String,
            buildDateMillis: Long
        ): List<ApkFileEntity> {
            destDir.mkdirs()
            val canonicalDestPath = destDir.canonicalPath + File.separator
            val extracted = mutableListOf<ApkFileEntity>()

            ZipInputStream(FileInputStream(zipFile).buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                        val sanitizedName = File(entry.name).name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                        val targetFile = File(destDir, sanitizedName)
                        if (!targetFile.canonicalPath.startsWith(canonicalDestPath)) {
                            throw SecurityException("Blocked unsafe ZIP entry path: ${entry.name}")
                        }

                        FileOutputStream(targetFile).use { fos ->
                            val buffer = ByteArray(16 * 1024)
                            var len: Int
                            while (zis.read(buffer).also { len = it } != -1) {
                                fos.write(buffer, 0, len)
                            }
                            fos.flush()
                        }

                        if (isValidApkArchive(targetFile)) {
                            extracted += ApkFileEntity(
                                buildRunId = buildRunId,
                                repoId = repoId,
                                repoFullName = repoFullName,
                                artifactId = artifactId,
                                fileName = sanitizedName,
                                filePath = targetFile.absolutePath,
                                fileSizeBytes = targetFile.length(),
                                commitSha = commitSha,
                                branch = branch,
                                buildDateMillis = buildDateMillis
                            )
                        } else {
                            targetFile.delete()
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            return extracted
        }

        private fun isValidApkArchive(file: File): Boolean {
            if (!file.exists() || file.length() < 4L) return false
            return runCatching {
                FileInputStream(file).use { fis ->
                    val header = ByteArray(4)
                    val read = fis.read(header)
                    read == 4 &&
                        header[0] == 0x50.toByte() &&
                        header[1] == 0x4B.toByte() &&
                        header[2] == 0x03.toByte() &&
                        header[3] == 0x04.toByte()
                }
            }.getOrDefault(false)
        }
    }

    fun checkInstallCapability(apkFileEntity: ApkFileEntity): InstallCheckResult {
        val file = File(apkFileEntity.filePath)
        if (!file.exists() || file.length() == 0L) {
            return InstallCheckResult.MissingFile("APK file is missing on disk. Re-download the artifact.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return InstallCheckResult.NeedsUnknownSourcesPermission
        }
        return InstallCheckResult.Ready
    }

    fun createInstallIntent(apkFileEntity: ApkFileEntity): Intent {
        val file = File(apkFileEntity.filePath)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    suspend fun exportApkToPublicDownloads(apkFileEntity: ApkFileEntity): Result<String> =
        withContext(Dispatchers.IO) {
            val sourceFile = File(apkFileEntity.filePath)
            if (!sourceFile.exists()) {
                return@withContext Result.failure(IllegalStateException("APK file not found locally."))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, apkFileEntity.fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ForgeAPK")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("Unable to create Downloads entry.")
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                    } ?: throw IllegalStateException("Unable to open Downloads output stream.")

                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Downloads/ForgeAPK/${apkFileEntity.fileName}"
                }
            } else {
                // On API 24-28 copy to app external files directory (zero permission needed)
                runCatching {
                    val extDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "ForgeAPK")
                        .apply { mkdirs() }
                    val dest = File(extDir, apkFileEntity.fileName)
                    sourceFile.copyTo(dest, overwrite = true)
                    dest.absolutePath
                }
            }
        }

    fun deleteRunApks(buildRunId: Long) {
        runCatching {
            File(apkRootDir, "run_$buildRunId").deleteRecursively()
        }
    }

    fun apkExistsLocally(apkFileEntity: ApkFileEntity): Boolean {
        val f = File(apkFileEntity.filePath)
        return f.exists() && f.length() > 0L
    }
}
