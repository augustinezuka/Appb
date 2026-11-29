package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubUserDto(
    val id: Long,
    val login: String,
    val name: String? = null,
    @Json(name = "avatar_url") val avatarUrl: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubOwnerDto(
    val login: String,
    @Json(name = "avatar_url") val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubRepoDto(
    val id: Long,
    val name: String,
    @Json(name = "full_name") val fullName: String,
    val owner: GitHubOwnerDto,
    val description: String? = null,
    @Json(name = "private") val isPrivate: Boolean = false,
    @Json(name = "html_url") val htmlUrl: String,
    @Json(name = "default_branch") val defaultBranch: String = "main",
    @Json(name = "pushed_at") val pushedAt: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubBranchDto(
    val name: String,
    val commit: BranchCommitRefDto,
    @Json(name = "protected") val isProtected: Boolean = false
)

@JsonClass(generateAdapter = true)
data class BranchCommitRefDto(
    val sha: String
)

@JsonClass(generateAdapter = true)
data class GitHubCommitDto(
    val sha: String,
    val commit: CommitDetailDto,
    @Json(name = "html_url") val htmlUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class CommitDetailDto(
    val message: String,
    val author: CommitAuthorDto? = null
)

@JsonClass(generateAdapter = true)
data class CommitAuthorDto(
    val name: String? = null,
    val email: String? = null,
    val date: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubContentDto(
    val name: String,
    val path: String,
    val sha: String,
    val content: String? = null,
    val encoding: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class PutContentRequestDto(
    val message: String,
    val content: String,
    val branch: String,
    val sha: String? = null
)

@JsonClass(generateAdapter = true)
data class PutContentResponseDto(
    val content: GitHubContentDto? = null
)

@JsonClass(generateAdapter = true)
data class WorkflowDispatchRequestDto(
    val ref: String,
    val inputs: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class WorkflowRunsResponseDto(
    @Json(name = "total_count") val totalCount: Int = 0,
    @Json(name = "workflow_runs") val workflowRuns: List<WorkflowRunDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WorkflowRunDto(
    val id: Long,
    val name: String? = null,
    @Json(name = "run_number") val runNumber: Int = 0,
    val event: String = "manual",
    val status: String = "queued",
    val conclusion: String? = null,
    @Json(name = "head_branch") val headBranch: String? = null,
    @Json(name = "head_sha") val headSha: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "created_at") val createdAt: String = "",
    @Json(name = "updated_at") val updatedAt: String = "",
    @Json(name = "head_commit") val headCommit: HeadCommitDto? = null
)

@JsonClass(generateAdapter = true)
data class HeadCommitDto(
    val id: String? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class WorkflowJobsResponseDto(
    @Json(name = "total_count") val totalCount: Int = 0,
    val jobs: List<WorkflowJobDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WorkflowJobDto(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null,
    val steps: List<WorkflowStepDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WorkflowStepDto(
    val name: String,
    val status: String,
    val conclusion: String? = null,
    val number: Int = 0,
    @Json(name = "started_at") val startedAt: String? = null,
    @Json(name = "completed_at") val completedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class ArtifactsResponseDto(
    @Json(name = "total_count") val totalCount: Int = 0,
    val artifacts: List<ArtifactDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ArtifactDto(
    val id: Long,
    val name: String,
    @Json(name = "size_in_bytes") val sizeInBytes: Long = 0,
    @Json(name = "archive_download_url") val archiveDownloadUrl: String = "",
    val expired: Boolean = false,
    @Json(name = "created_at") val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubApiErrorDto(
    val message: String? = null,
    @Json(name = "documentation_url") val documentationUrl: String? = null
)
