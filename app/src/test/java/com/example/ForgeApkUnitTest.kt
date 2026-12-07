package com.example

import com.example.data.local.BuildStatus
import com.example.data.remote.ArtifactDto
import com.example.data.remote.WorkflowJobDto
import com.example.data.remote.WorkflowRunDto
import com.example.data.remote.WorkflowRunsResponseDto
import com.example.data.remote.WorkflowStepDto
import com.example.domain.ApkStorageManager
import com.example.domain.BuildStatusMapper
import com.example.domain.RepoUrlParser
import com.example.domain.WorkflowTemplate
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ForgeApkUnitTest {

    @Test
    fun `repo url parser handles https ssh shorthand and branch hints`() {
        val https = RepoUrlParser.parse("https://github.com/octocat/Hello-World.git")
        assertNotNull(https)
        assertEquals("octocat", https!!.owner)
        assertEquals("Hello-World", https.name)

        val tree = RepoUrlParser.parse("https://github.com/android/nowinandroid/tree/main")
        assertNotNull(tree)
        assertEquals("android", tree!!.owner)
        assertEquals("nowinandroid", tree.name)
        assertEquals("main", tree.branchHint)

        val ssh = RepoUrlParser.parse("git@github.com:square/okhttp.git")
        assertNotNull(ssh)
        assertEquals("square", ssh!!.owner)
        assertEquals("okhttp", ssh.name)

        val shorthand = RepoUrlParser.parse("JetBrains/compose-multiplatform")
        assertNotNull(shorthand)
        assertEquals("JetBrains", shorthand!!.owner)
        assertEquals("compose-multiplatform", shorthand.name)

        assertNull(RepoUrlParser.parse("not a valid url"))
    }

    @Test
    fun `workflow template adheres to strict CI requirements`() {
        val autoYaml = WorkflowTemplate.generateYaml(
            branch = "develop",
            autoBuildOnPush = true,
            javaVersion = "21"
        )
        assertTrue(autoYaml.contains("push:"))
        assertTrue(autoYaml.contains("workflow_dispatch:"))
        assertTrue(autoYaml.contains("actions/setup-java@v5"))
        assertTrue(autoYaml.contains("--licenses"))
        assertFalse(autoYaml.contains("android-actions/setup-android@v3"))
        assertTrue(autoYaml.contains("PROJECT_DIR"))
        assertTrue(autoYaml.contains("gradle-wrapper.jar"))
        assertTrue(autoYaml.contains("keystore.base64"))
        assertTrue(autoYaml.contains("debug.keystore"))
        assertTrue(autoYaml.contains("./gradlew assembleDebug"))
        assertTrue(autoYaml.contains("actions/upload-artifact@v4"))
        assertTrue(autoYaml.contains("if-no-files-found: error"))
        assertFalse(autoYaml.contains("continue-on-error: true"))

        val manualOnlyYaml = WorkflowTemplate.generateYaml(
            branch = "main",
            autoBuildOnPush = false,
            javaVersion = "17"
        )
        assertFalse(manualOnlyYaml.contains("\n  push:\n"))
        assertTrue(manualOnlyYaml.contains("java-version: '17'"))
        assertTrue(manualOnlyYaml.contains("workflow_dispatch:"))
    }

    @Test
    fun `build status mapper reports real states without fabricating success`() {
        val queued = WorkflowRunDto(id = 1, status = "queued", conclusion = null)
        assertEquals(BuildStatus.QUEUED, BuildStatusMapper.mapStatus(queued, emptyList(), emptyList(), false))

        val running = WorkflowRunDto(id = 2, status = "in_progress", conclusion = null)
        val buildJob = WorkflowJobDto(
            id = 10,
            name = "build",
            status = "in_progress",
            steps = listOf(WorkflowStepDto(name = "Build Debug APK", status = "in_progress"))
        )
        assertEquals(BuildStatus.RUNNING, BuildStatusMapper.mapStatus(running, listOf(buildJob), emptyList(), false))

        val uploadingJob = WorkflowJobDto(
            id = 11,
            name = "build",
            status = "in_progress",
            steps = listOf(WorkflowStepDto(name = "Upload Debug APK Artifact", status = "in_progress"))
        )
        assertEquals(
            BuildStatus.UPLOADING_ARTIFACT,
            BuildStatusMapper.mapStatus(running, listOf(uploadingJob), emptyList(), false)
        )

        val failed = WorkflowRunDto(id = 3, status = "completed", conclusion = "failure")
        assertEquals(BuildStatus.BUILD_FAILED, BuildStatusMapper.mapStatus(failed, emptyList(), emptyList(), false))

        // Success with NO artifact must be flagged as failed, never APK_READY
        val successNoArt = WorkflowRunDto(id = 4, status = "completed", conclusion = "success")
        assertEquals(BuildStatus.BUILD_FAILED, BuildStatusMapper.mapStatus(successNoArt, emptyList(), emptyList(), false))

        val artifact = ArtifactDto(id = 99, name = "debug-apk", sizeInBytes = 1024, expired = false)
        assertEquals(
            BuildStatus.BUILD_SUCCESSFUL,
            BuildStatusMapper.mapStatus(successNoArt, emptyList(), listOf(artifact), false)
        )
        assertEquals(
            BuildStatus.APK_READY,
            BuildStatusMapper.mapStatus(successNoArt, emptyList(), listOf(artifact), true)
        )
    }

    @Test
    fun `apk storage manager extracts multiple valid apks and filters invalid entries`() {
        val tempDir = Files.createTempDirectory("forgeapk_zip_test").toFile()
        val zipFile = File(tempDir, "artifacts.zip")
        val destDir = File(tempDir, "extracted")

        val validApkHeader = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00)
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            zos.putNextEntry(ZipEntry("app-debug.apk"))
            zos.write(validApkHeader)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("wear/wear-debug.apk"))
            zos.write(validApkHeader)
            zos.closeEntry()

            // Invalid APK (corrupted/non-zip bytes) should be rejected
            zos.putNextEntry(ZipEntry("corrupt.apk"))
            zos.write("not a zip".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("output-metadata.json"))
            zos.write("{}".toByteArray())
            zos.closeEntry()
        }

        val extracted = ApkStorageManager.extractApksFromZip(
            zipFile = zipFile,
            destDir = destDir,
            buildRunId = 42L,
            repoId = 1L,
            repoFullName = "octocat/android",
            artifactId = 77L,
            commitSha = "abcdef1234567",
            branch = "main",
            buildDateMillis = 1_700_000_000_000L
        )

        assertEquals(2, extracted.size)
        assertTrue(extracted.any { it.fileName == "app-debug.apk" })
        assertTrue(extracted.any { it.fileName == "wear-debug.apk" })
        assertFalse(extracted.any { it.fileName == "corrupt.apk" })
        assertTrue(extracted.all { File(it.filePath).exists() })

        tempDir.deleteRecursively()
    }

    @Test
    fun `moshi parses github workflow runs response`() {
        val sampleJson = """
            {
              "total_count": 1,
              "workflow_runs": [
                {
                  "id": 987654,
                  "name": "Build Debug APK",
                  "run_number": 12,
                  "event": "push",
                  "status": "completed",
                  "conclusion": "success",
                  "head_branch": "main",
                  "head_sha": "a1b2c3d4e5f6",
                  "html_url": "https://github.com/octocat/app/actions/runs/987654",
                  "created_at": "2026-11-28T10:00:00Z",
                  "updated_at": "2026-11-28T10:04:00Z"
                }
              ]
            }
        """.trimIndent()

        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val parsed = moshi.adapter(WorkflowRunsResponseDto::class.java).fromJson(sampleJson)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.workflowRuns.size)
        assertEquals(987654L, parsed.workflowRuns.first().id)
        assertEquals("success", parsed.workflowRuns.first().conclusion)
    }
}
