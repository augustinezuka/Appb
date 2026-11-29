package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class BuildStatus(val label: String) {
    QUEUED("Build queued"),
    RUNNING("Build running"),
    UPLOADING_ARTIFACT("Artifact uploading"),
    BUILD_SUCCESSFUL("Build successful"),
    BUILD_FAILED("Build failed"),
    APK_READY("APK ready");

    val isActive: Boolean
        get() = this == QUEUED || this == RUNNING || this == UPLOADING_ARTIFACT

    val isTerminalSuccess: Boolean
        get() = this == BUILD_SUCCESSFUL || this == APK_READY
}

@Entity(
    tableName = "repositories",
    indices = [Index(value = ["owner", "name"], unique = true)]
)
data class RepositoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val owner: String,
    val name: String,
    val htmlUrl: String,
    val isPrivate: Boolean = false,
    val defaultBranch: String = "main",
    val selectedBranch: String = "main",
    val autoBuildEnabled: Boolean = true,
    val workflowConfigured: Boolean = false,
    val workflowSha: String? = null,
    val javaVersion: String = "21",
    val latestCommitSha: String? = null,
    val latestCommitMessage: String? = null,
    val latestCommitAuthor: String? = null,
    val latestCommitDate: Long? = null,
    val lastTriggeredCommitSha: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val fullName: String get() = "$owner/$name"
}

@Entity(
    tableName = "build_runs",
    foreignKeys = [
        ForeignKey(
            entity = RepositoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["repoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["repoId"]),
        Index(value = ["githubRunId"], unique = true)
    ]
)
data class BuildRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val repoId: Long,
    val repoFullName: String,
    val githubRunId: Long,
    val runNumber: Int,
    val branch: String,
    val commitSha: String,
    val commitMessage: String? = null,
    val triggerEvent: String,
    val status: BuildStatus,
    val rawGithubStatus: String,
    val rawGithubConclusion: String? = null,
    val htmlUrl: String,
    val jobId: Long? = null,
    val currentStepName: String? = null,
    val stepsSummaryJson: String? = null,
    val artifactId: Long? = null,
    val artifactName: String? = null,
    val artifactSizeBytes: Long? = null,
    val errorMessage: String? = null,
    val logExcerpt: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val notifiedTerminalState: Boolean = false
)

@Entity(
    tableName = "apk_files",
    foreignKeys = [
        ForeignKey(
            entity = BuildRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["buildRunId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["buildRunId"]),
        Index(value = ["repoId"]),
        Index(value = ["filePath"], unique = true)
    ]
)
data class ApkFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val buildRunId: Long,
    val repoId: Long,
    val repoFullName: String,
    val artifactId: Long,
    val fileName: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val commitSha: String,
    val branch: String,
    val buildDateMillis: Long,
    val downloadedAtMillis: Long = System.currentTimeMillis()
)
