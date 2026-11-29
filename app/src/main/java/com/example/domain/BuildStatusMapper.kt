package com.example.domain

import com.example.data.local.BuildStatus
import com.example.data.remote.ArtifactDto
import com.example.data.remote.WorkflowJobDto
import com.example.data.remote.WorkflowRunDto
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object BuildStatusMapper {

    fun mapStatus(
        run: WorkflowRunDto,
        jobs: List<WorkflowJobDto>,
        artifacts: List<ArtifactDto>,
        hasExtractedApksLocally: Boolean
    ): BuildStatus {
        val normalizedStatus = run.status.lowercase(Locale.US)
        val normalizedConclusion = run.conclusion?.lowercase(Locale.US)

        return when (normalizedStatus) {
            "queued", "waiting", "requested", "pending" -> BuildStatus.QUEUED
            "in_progress" -> {
                val activeStep = jobs.flatMap { it.steps }
                    .firstOrNull { it.status.equals("in_progress", ignoreCase = true) }
                val stepName = activeStep?.name?.lowercase(Locale.US).orEmpty()
                if (stepName.contains("upload") || stepName.contains("artifact")) {
                    BuildStatus.UPLOADING_ARTIFACT
                } else {
                    BuildStatus.RUNNING
                }
            }
            "completed" -> {
                if (normalizedConclusion == "success") {
                    when {
                        hasExtractedApksLocally -> BuildStatus.APK_READY
                        artifacts.any { !it.expired } -> BuildStatus.BUILD_SUCCESSFUL
                        // Never report APK ready if no valid artifact exists
                        else -> BuildStatus.BUILD_FAILED
                    }
                } else {
                    BuildStatus.BUILD_FAILED
                }
            }
            else -> BuildStatus.QUEUED
        }
    }

    fun extractCurrentStepName(jobs: List<WorkflowJobDto>): String? {
        val steps = jobs.flatMap { it.steps }
        return steps.firstOrNull { it.status.equals("in_progress", ignoreCase = true) }?.name
            ?: steps.lastOrNull { it.status.equals("completed", ignoreCase = true) }?.name
    }

    fun extractErrorMessage(
        run: WorkflowRunDto,
        jobs: List<WorkflowJobDto>,
        artifacts: List<ArtifactDto>,
        logText: String? = null
    ): String? {
        val status = run.status.lowercase(Locale.US)
        val conclusion = run.conclusion?.lowercase(Locale.US)
        if (status != "completed") return null

        if (conclusion == "success") {
            val validArtifacts = artifacts.filter { !it.expired }
            return if (validArtifacts.isEmpty() && artifacts.isEmpty()) {
                "Workflow completed without uploading any APK artifact."
            } else null
        }

        val failedStep = jobs.flatMap { it.steps }
            .firstOrNull {
                val c = it.conclusion?.lowercase(Locale.US)
                c == "failure" || c == "timed_out" || c == "cancelled"
            }

        val logErrorLine = logText
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { line ->
                line.contains("##[error]", ignoreCase = true) ||
                    line.contains("Execution failed for task", ignoreCase = true) ||
                    line.contains("FAILURE: Build failed", ignoreCase = true) ||
                    line.startsWith("e: ")
            }
            ?.replace("##[error]", "")
            ?.trim()

        return buildString {
            append("Conclusion: ${conclusion ?: "failed"}")
            if (failedStep != null) {
                append(" at step '${failedStep.name}'")
            }
            if (!logErrorLine.isNullOrBlank()) {
                append("\n$logErrorLine")
            }
        }
    }

    fun parseIsoTimestampMillis(isoString: String?): Long {
        if (isoString.isNullOrBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (pattern in formats) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(isoString)
                if (parsed != null) return parsed.time
            }
        }
        return System.currentTimeMillis()
    }
}
