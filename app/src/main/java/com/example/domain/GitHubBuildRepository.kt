package com.example.domain

import com.example.data.local.ApkFileDao
import com.example.data.local.ApkFileEntity
import com.example.data.local.AppPreferences
import com.example.data.local.BuildRunDao
import com.example.data.local.BuildRunEntity
import com.example.data.local.BuildStatus
import com.example.data.local.KeystoreCredentialManager
import com.example.data.local.RepositoryDao
import com.example.data.local.RepositoryEntity
import com.example.data.local.StoredGitHubUser
import com.example.data.remote.ArtifactDto
import com.example.data.remote.GitHubApiClient
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubBranchDto
import com.example.data.remote.GitHubRepoDto
import com.example.data.remote.PutContentRequestDto
import com.example.data.remote.WorkflowDispatchRequestDto
import com.example.data.remote.WorkflowJobDto
import com.example.worker.BuildNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

@Serializable
data class StepSummary(
    val name: String,
    val status: String,
    val conclusion: String? = null,
    val number: Int = 0
)

class GitHubBuildRepository(
    private val apiClient: GitHubApiClient,
    private val credentialManager: KeystoreCredentialManager,
    private val repositoryDao: RepositoryDao,
    private val buildRunDao: BuildRunDao,
    private val apkFileDao: ApkFileDao,
    private val apkStorageManager: ApkStorageManager,
    private val appPreferences: AppPreferences,
    private val notificationHelper: BuildNotificationHelper
) {
    private val api: GitHubApiService get() = apiClient.api
    private val json = Json { ignoreUnknownKeys = true }

    val repositoriesFlow: Flow<List<RepositoryEntity>> = repositoryDao.observeAll()
    val allBuildRunsFlow: Flow<List<BuildRunEntity>> = buildRunDao.observeAll()
    val allApkFilesFlow: Flow<List<ApkFileEntity>> = apkFileDao.observeAll()

    fun observeBuildRunsForRepo(repoId: Long): Flow<List<BuildRunEntity>> =
        buildRunDao.observeForRepo(repoId)

    fun observeBuildRun(buildRunId: Long): Flow<BuildRunEntity?> =
        buildRunDao.observeById(buildRunId)

    fun observeApksForBuildRun(buildRunId: Long): Flow<List<ApkFileEntity>> =
        apkFileDao.observeForBuildRun(buildRunId)

    fun getStoredUser(): StoredGitHubUser? = credentialManager.getUserProfile()
    fun hasToken(): Boolean = credentialManager.hasToken()

    suspend fun authenticateWithToken(token: String): Result<StoredGitHubUser> = withContext(Dispatchers.IO) {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid GitHub Personal Access Token."))
        }
        credentialManager.saveToken(cleaned)
        try {
            val response = api.getAuthenticatedUser()
            if (!response.isSuccessful || response.body() == null) {
                credentialManager.clearCredentials()
                return@withContext Result.failure(IllegalStateException(apiClient.parseErrorMessage(response)))
            }
            val user = response.body()!!
            val scopes = response.headers()["X-OAuth-Scopes"]
            credentialManager.saveUserProfile(
                login = user.login,
                name = user.name,
                avatarUrl = user.avatarUrl,
                scopes = scopes
            )
            Result.success(
                StoredGitHubUser(
                    login = user.login,
                    name = user.name,
                    avatarUrl = user.avatarUrl,
                    scopes = scopes
                )
            )
        } catch (t: Throwable) {
            credentialManager.clearCredentials()
            Result.failure(mapNetworkError(t))
        }
    }

    fun signOut() {
        credentialManager.clearCredentials()
    }

    suspend fun fetchUserRepositories(): Result<List<GitHubRepoDto>> = withContext(Dispatchers.IO) {
        if (!hasToken()) {
            return@withContext Result.failure(IllegalStateException("Connect a GitHub token in Settings to list your private and public repositories."))
        }
        try {
            val response = api.getUserRepositories()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(IllegalStateException(apiClient.parseErrorMessage(response)))
            }
        } catch (t: Throwable) {
            Result.failure(mapNetworkError(t))
        }
    }

    suspend fun fetchBranches(owner: String, repo: String): Result<List<GitHubBranchDto>> =
        withContext(Dispatchers.IO) {
            try {
                val response = api.getBranches(owner, repo)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(IllegalStateException(apiClient.parseErrorMessage(response)))
                }
            } catch (t: Throwable) {
                Result.failure(mapNetworkError(t))
            }
        }

    suspend fun addRepositoryByInput(
        urlOrSlug: String,
        preferredBranch: String? = null,
        autoBuildEnabled: Boolean = true
    ): Result<RepositoryEntity> = withContext(Dispatchers.IO) {
        val parsed = RepoUrlParser.parse(urlOrSlug)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Invalid GitHub repository URL. Use https://github.com/owner/repo or owner/repo.")
            )
        try {
            val repoResp = api.getRepository(parsed.owner, parsed.name)
            if (!repoResp.isSuccessful || repoResp.body() == null) {
                return@withContext Result.failure(IllegalStateException(apiClient.parseErrorMessage(repoResp)))
            }
            val dto = repoResp.body()!!
            val branch = preferredBranch?.takeIf { it.isNotBlank() }
                ?: parsed.branchHint?.takeIf { it.isNotBlank() }
                ?: dto.defaultBranch

            val existing = repositoryDao.getByFullName(dto.owner.login, dto.name)
            val entity = RepositoryEntity(
                id = existing?.id ?: 0L,
                owner = dto.owner.login,
                name = dto.name,
                htmlUrl = dto.htmlUrl,
                isPrivate = dto.isPrivate,
                defaultBranch = dto.defaultBranch,
                selectedBranch = branch,
                autoBuildEnabled = autoBuildEnabled,
                workflowConfigured = existing?.workflowConfigured ?: false,
                workflowSha = existing?.workflowSha,
                javaVersion = existing?.javaVersion ?: "21",
                latestCommitSha = existing?.latestCommitSha,
                latestCommitMessage = existing?.latestCommitMessage,
                latestCommitAuthor = existing?.latestCommitAuthor,
                latestCommitDate = existing?.latestCommitDate,
                lastTriggeredCommitSha = existing?.lastTriggeredCommitSha,
                updatedAt = System.currentTimeMillis()
            )
            val id = if (existing == null) {
                repositoryDao.insert(entity)
            } else {
                repositoryDao.update(entity)
                existing.id
            }
            appPreferences.setSelectedRepoId(id)
            syncRepository(id, allowAutoTrigger = false, notifyOnTerminal = false)
            val saved = repositoryDao.getById(id) ?: entity.copy(id = id)
            Result.success(saved)
        } catch (t: Throwable) {
            Result.failure(mapNetworkError(t))
        }
    }

    suspend fun updateRepositoryConfig(
        repoId: Long,
        selectedBranch: String,
        autoBuildEnabled: Boolean,
        javaVersion: String,
        syncWorkflowPushTrigger: Boolean = false
    ): Result<RepositoryEntity> = withContext(Dispatchers.IO) {
        val repo = repositoryDao.getById(repoId)
            ?: return@withContext Result.failure(IllegalStateException("Repository not found."))

        val updated = repo.copy(
            selectedBranch = selectedBranch,
            autoBuildEnabled = autoBuildEnabled,
            javaVersion = javaVersion,
            updatedAt = System.currentTimeMillis()
        )
        repositoryDao.update(updated)

        if (syncWorkflowPushTrigger && hasToken()) {
            installOrUpdateWorkflow(repoId).onFailure { err ->
                return@withContext Result.failure(err)
            }
        }

        syncRepository(repoId, allowAutoTrigger = false, notifyOnTerminal = false)
        Result.success(repositoryDao.getById(repoId) ?: updated)
    }

    suspend fun removeRepository(repoId: Long) = withContext(Dispatchers.IO) {
        val runs = buildRunDao.observeForRepo(repoId).first()
        runs.forEach { apkStorageManager.deleteRunApks(it.id) }
        repositoryDao.deleteById(repoId)
    }

    suspend fun installOrUpdateWorkflow(repoId: Long): Result<RepositoryEntity> =
        withContext(Dispatchers.IO) {
            if (!hasToken()) {
                return@withContext Result.failure(
                    IllegalStateException("A GitHub token with 'repo' and 'workflow' scopes is required to commit .github/workflows/build-debug-apk.yml.")
                )
            }
            val repo = repositoryDao.getById(repoId)
                ?: return@withContext Result.failure(IllegalStateException("Repository not found."))
            try {
                // Fetch current workflow file SHA if it already exists on selectedBranch
                val existingResp = api.getFileContent(
                    owner = repo.owner,
                    repo = repo.name,
                    path = GitHubApiService.WORKFLOW_PATH,
                    ref = repo.selectedBranch
                )
                val existingSha = if (existingResp.isSuccessful) existingResp.body()?.sha else null

                val yaml = WorkflowTemplate.generateYaml(
                    branch = repo.selectedBranch,
                    autoBuildOnPush = repo.autoBuildEnabled,
                    javaVersion = repo.javaVersion
                )
                val putBody = PutContentRequestDto(
                    message = if (existingSha == null) {
                        "ci: add ForgeAPK Debug APK GitHub Actions workflow"
                    } else {
                        "ci: update ForgeAPK Debug APK GitHub Actions workflow"
                    },
                    content = WorkflowTemplate.encodeBase64(yaml),
                    branch = repo.selectedBranch,
                    sha = existingSha
                )

                val putResp = api.putFileContent(
                    owner = repo.owner,
                    repo = repo.name,
                    path = GitHubApiService.WORKFLOW_PATH,
                    body = putBody
                )
                if (!putResp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(apiClient.parseErrorMessage(putResp)))
                }

                val newSha = putResp.body()?.content?.sha
                val saved = repo.copy(
                    workflowConfigured = true,
                    workflowSha = newSha,
                    updatedAt = System.currentTimeMillis()
                )
                repositoryDao.update(saved)
                Result.success(saved)
            } catch (t: Throwable) {
                Result.failure(mapNetworkError(t))
            }
        }

    suspend fun triggerManualBuild(repoId: Long): Result<String> = withContext(Dispatchers.IO) {
        if (!hasToken()) {
            return@withContext Result.failure(
                IllegalStateException("Connect your GitHub Personal Access Token in Settings to trigger builds.")
            )
        }
        val repo = repositoryDao.getById(repoId)
            ?: return@withContext Result.failure(IllegalStateException("Repository not found."))

        try {
            // 1. Ensure workflow file exists
            val wfResp = api.getFileContent(
                owner = repo.owner,
                repo = repo.name,
                path = GitHubApiService.WORKFLOW_PATH,
                ref = repo.selectedBranch
            )
            if (wfResp.code() == 404) {
                repositoryDao.update(repo.copy(workflowConfigured = false, workflowSha = null))
                return@withContext Result.failure(
                    IllegalStateException("Workflow .github/workflows/build-debug-apk.yml is not installed on branch '${repo.selectedBranch}'. Tap 'Setup Workflow' first.")
                )
            }

            // 2. Fetch latest commit & existing runs to prevent duplicate builds
            val commitResp = api.getCommit(repo.owner, repo.name, repo.selectedBranch)
            val latestSha = if (commitResp.isSuccessful) commitResp.body()?.sha else repo.latestCommitSha

            val runsResp = api.getWorkflowRuns(
                owner = repo.owner,
                repo = repo.name,
                branch = repo.selectedBranch,
                perPage = 10
            )
            if (runsResp.isSuccessful && runsResp.body() != null) {
                val activeRun = runsResp.body()!!.workflowRuns.firstOrNull { r ->
                    val s = r.status.lowercase()
                    s == "queued" || s == "in_progress" || s == "waiting" || s == "requested" || s == "pending"
                }
                if (activeRun != null) {
                    syncRepository(repoId, allowAutoTrigger = false, notifyOnTerminal = false)
                    return@withContext Result.success(
                        "Build #${activeRun.runNumber} is already ${activeRun.status} on ${repo.selectedBranch}. Duplicate build prevented."
                    )
                }
            }

            // 3. Trigger workflow_dispatch
            val dispatchResp = api.triggerWorkflowDispatch(
                owner = repo.owner,
                repo = repo.name,
                body = WorkflowDispatchRequestDto(
                    ref = repo.selectedBranch,
                    inputs = mapOf("target_branch" to repo.selectedBranch)
                )
            )
            if (!dispatchResp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException(apiClient.parseErrorMessage(dispatchResp)))
            }

            repositoryDao.update(
                repo.copy(
                    workflowConfigured = true,
                    lastTriggeredCommitSha = latestSha ?: repo.lastTriggeredCommitSha,
                    updatedAt = System.currentTimeMillis()
                )
            )

            // Wait briefly for GitHub Actions to register the queued run, then sync
            delay(1800)
            syncRepository(repoId, allowAutoTrigger = false, notifyOnTerminal = false)
            Result.success("Debug APK build triggered on ${repo.selectedBranch}.")
        } catch (t: Throwable) {
            Result.failure(mapNetworkError(t))
        }
    }

    suspend fun retryBuildRun(buildRunId: Long): Result<String> = withContext(Dispatchers.IO) {
        if (!hasToken()) {
            return@withContext Result.failure(
                IllegalStateException("Connect a GitHub token in Settings to retry builds.")
            )
        }
        val run = buildRunDao.getById(buildRunId)
            ?: return@withContext Result.failure(IllegalStateException("Build run not found."))
        val repo = repositoryDao.getById(run.repoId)
            ?: return@withContext Result.failure(IllegalStateException("Repository not found."))

        try {
            val rerunResp = api.rerunWorkflow(repo.owner, repo.name, run.githubRunId)
            if (rerunResp.isSuccessful) {
                buildRunDao.update(
                    run.copy(
                        status = BuildStatus.QUEUED,
                        rawGithubStatus = "queued",
                        rawGithubConclusion = null,
                        errorMessage = null,
                        notifiedTerminalState = false,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
                delay(1500)
                syncRepository(repo.id, allowAutoTrigger = false, notifyOnTerminal = false)
                Result.success("Re-run requested for Build #${run.runNumber}.")
            } else {
                // Fallback to dispatching a fresh build if rerun is disallowed (e.g. >30d or immutable)
                triggerManualBuild(repo.id)
            }
        } catch (t: Throwable) {
            Result.failure(mapNetworkError(t))
        }
    }

    suspend fun syncAllRepositories(
        allowAutoTrigger: Boolean = true,
        notifyOnTerminal: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val repos = repositoryDao.getAllOnce()
        var firstError: Throwable? = null
        for (repo in repos) {
            syncRepository(repo.id, allowAutoTrigger, notifyOnTerminal).onFailure {
                if (firstError == null) firstError = it
            }
        }
        appPreferences.setLastSyncTimestamp(System.currentTimeMillis())
        if (firstError != null && repos.isNotEmpty()) {
            Result.failure(firstError!!)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun syncRepository(
        repoId: Long,
        allowAutoTrigger: Boolean = true,
        notifyOnTerminal: Boolean = true
    ): Result<RepositoryEntity> = withContext(Dispatchers.IO) {
        var repo = repositoryDao.getById(repoId)
            ?: return@withContext Result.failure(IllegalStateException("Repository not found."))

        try {
            // 1. Latest commit on selectedBranch
            val commitResp = api.getCommit(repo.owner, repo.name, repo.selectedBranch)
            var latestSha = repo.latestCommitSha
            var latestMsg = repo.latestCommitMessage
            var latestAuthor = repo.latestCommitAuthor
            var latestDate = repo.latestCommitDate
            if (commitResp.isSuccessful && commitResp.body() != null) {
                val c = commitResp.body()!!
                latestSha = c.sha
                latestMsg = c.commit.message.lineSequence().firstOrNull()?.take(160)
                latestAuthor = c.commit.author?.name
                latestDate = BuildStatusMapper.parseIsoTimestampMillis(c.commit.author?.date)
            } else if (commitResp.code() == 401 || commitResp.code() == 403) {
                return@withContext Result.failure(IllegalStateException(apiClient.parseErrorMessage(commitResp)))
            }

            // 2. Check workflow presence
            val wfResp = api.getFileContent(
                owner = repo.owner,
                repo = repo.name,
                path = GitHubApiService.WORKFLOW_PATH,
                ref = repo.selectedBranch
            )
            val workflowConfigured = wfResp.isSuccessful
            val workflowSha = if (wfResp.isSuccessful) wfResp.body()?.sha else null

            repo = repo.copy(
                workflowConfigured = workflowConfigured,
                workflowSha = workflowSha,
                latestCommitSha = latestSha,
                latestCommitMessage = latestMsg,
                latestCommitAuthor = latestAuthor,
                latestCommitDate = latestDate,
                updatedAt = System.currentTimeMillis()
            )
            repositoryDao.update(repo)

            // 3. Sync workflow runs if workflow exists
            val settings = appPreferences.settingsFlow.first()
            if (workflowConfigured) {
                val runsResp = api.getWorkflowRuns(
                    owner = repo.owner,
                    repo = repo.name,
                    branch = repo.selectedBranch,
                    perPage = 15
                )
                if (runsResp.isSuccessful && runsResp.body() != null) {
                    val remoteRuns = runsResp.body()!!.workflowRuns
                    for (remote in remoteRuns) {
                        val existing = buildRunDao.getByGithubRunId(remote.id)
                        val existingApks = if (existing != null) {
                            apkFileDao.getForBuildRunOnce(existing.id).filter { apkStorageManager.apkExistsLocally(it) }
                        } else emptyList()

                        val shouldFetchDetails = existing == null ||
                            existing.status.isActive ||
                            !remote.status.equals("completed", ignoreCase = true) ||
                            (remote.conclusion.equals("success", ignoreCase = true) && existing.artifactId == null) ||
                            (remote.conclusion.equals("failure", ignoreCase = true) && existing.errorMessage == null)

                        var jobs: List<WorkflowJobDto> = emptyList()
                        var artifacts: List<ArtifactDto> = emptyList()

                        if (shouldFetchDetails) {
                            val jobsResp = runCatching { api.getWorkflowJobs(repo.owner, repo.name, remote.id) }.getOrNull()
                            if (jobsResp?.isSuccessful == true) {
                                jobs = jobsResp.body()?.jobs.orEmpty()
                            }
                            if (remote.status.equals("completed", ignoreCase = true) &&
                                remote.conclusion.equals("success", ignoreCase = true)
                            ) {
                                val artResp = runCatching { api.getRunArtifacts(repo.owner, repo.name, remote.id) }.getOrNull()
                                if (artResp?.isSuccessful == true) {
                                    artifacts = artResp.body()?.artifacts.orEmpty()
                                }
                            }
                        }

                        val mappedStatus = if (shouldFetchDetails) {
                            BuildStatusMapper.mapStatus(remote, jobs, artifacts, existingApks.isNotEmpty())
                        } else {
                            // Keep existing terminal status unless local APKs changed
                            if (existing!!.status == BuildStatus.BUILD_SUCCESSFUL && existingApks.isNotEmpty()) {
                                BuildStatus.APK_READY
                            } else existing.status
                        }

                        val primaryJob = jobs.firstOrNull()
                        val validArtifact = artifacts.firstOrNull { !it.expired }
                        val stepsJson = if (jobs.isNotEmpty()) {
                            val summaries = jobs.flatMap { j ->
                                j.steps.map { s -> StepSummary(s.name, s.status, s.conclusion, s.number) }
                            }
                            runCatching { json.encodeToString(summaries) }.getOrNull()
                        } else existing?.stepsSummaryJson

                        var logExcerpt = existing?.logExcerpt
                        var errorMessage = existing?.errorMessage

                        if (mappedStatus == BuildStatus.BUILD_FAILED &&
                            (errorMessage.isNullOrBlank() || logExcerpt.isNullOrBlank()) &&
                            primaryJob != null
                        ) {
                            val fetchedLogs = fetchJobLogsInternal(repo.owner, repo.name, primaryJob.id)
                            if (!fetchedLogs.isNullOrBlank()) {
                                logExcerpt = fetchedLogs
                            }
                            errorMessage = BuildStatusMapper.extractErrorMessage(remote, jobs, artifacts, logExcerpt)
                        } else if (mappedStatus == BuildStatus.BUILD_FAILED && errorMessage.isNullOrBlank()) {
                            errorMessage = BuildStatusMapper.extractErrorMessage(remote, jobs, artifacts, logExcerpt)
                        }

                        val createdMillis = BuildStatusMapper.parseIsoTimestampMillis(remote.createdAt)
                        val updatedMillis = BuildStatusMapper.parseIsoTimestampMillis(remote.updatedAt)

                        val runEntity = BuildRunEntity(
                            id = existing?.id ?: 0L,
                            repoId = repo.id,
                            repoFullName = repo.fullName,
                            githubRunId = remote.id,
                            runNumber = remote.runNumber,
                            branch = remote.headBranch ?: repo.selectedBranch,
                            commitSha = remote.headSha,
                            commitMessage = remote.headCommit?.message?.lineSequence()?.firstOrNull()
                                ?: existing?.commitMessage
                                ?: if (remote.headSha == latestSha) latestMsg else null,
                            triggerEvent = remote.event,
                            status = mappedStatus,
                            rawGithubStatus = remote.status,
                            rawGithubConclusion = remote.conclusion,
                            htmlUrl = remote.htmlUrl,
                            jobId = primaryJob?.id ?: existing?.jobId,
                            currentStepName = BuildStatusMapper.extractCurrentStepName(jobs)
                                ?: existing?.currentStepName,
                            stepsSummaryJson = stepsJson,
                            artifactId = validArtifact?.id ?: existing?.artifactId,
                            artifactName = validArtifact?.name ?: existing?.artifactName,
                            artifactSizeBytes = validArtifact?.sizeInBytes ?: existing?.artifactSizeBytes,
                            errorMessage = errorMessage,
                            logExcerpt = logExcerpt,
                            createdAtMillis = createdMillis,
                            updatedAtMillis = updatedMillis,
                            notifiedTerminalState = existing?.notifiedTerminalState ?: false
                        )

                        val savedRunId = if (existing == null) {
                            buildRunDao.insert(runEntity)
                        } else {
                            buildRunDao.update(runEntity)
                            existing.id
                        }

                        var finalRun = runEntity.copy(id = savedRunId)

                        // Auto-download APKs if enabled and artifact just succeeded
                        if (settings.autoDownloadApks &&
                            finalRun.status == BuildStatus.BUILD_SUCCESSFUL &&
                            finalRun.artifactId != null &&
                            existingApks.isEmpty() &&
                            hasToken()
                        ) {
                            downloadAndExtractArtifacts(savedRunId).onSuccess { downloadedApks ->
                                if (downloadedApks.isNotEmpty()) {
                                    finalRun = buildRunDao.getById(savedRunId) ?: finalRun.copy(status = BuildStatus.APK_READY)
                                }
                            }
                        }

                        // Fire build completion notification once when reaching terminal state
                        val isTerminal = finalRun.status == BuildStatus.APK_READY ||
                            finalRun.status == BuildStatus.BUILD_SUCCESSFUL ||
                            finalRun.status == BuildStatus.BUILD_FAILED
                        val wasAlreadyTerminal = existing != null && !existing.status.isActive
                        if (isTerminal && !finalRun.notifiedTerminalState) {
                            if (notifyOnTerminal && settings.notificationsEnabled && (existing == null || !wasAlreadyTerminal)) {
                                val count = apkFileDao.getForBuildRunOnce(savedRunId).size
                                notificationHelper.notifyBuildResult(finalRun, count)
                            }
                            buildRunDao.update(finalRun.copy(notifiedTerminalState = true))
                        }
                    }

                    // 4. Duplicate-safe automatic build trigger fallback if push trigger didn't create a run
                    if (allowAutoTrigger &&
                        repo.autoBuildEnabled &&
                        settings.autoBuildsGlobalEnabled &&
                        hasToken() &&
                        latestSha != null &&
                        latestSha != repo.lastTriggeredCommitSha
                    ) {
                        val alreadyHasRunForCommit = remoteRuns.any { it.headSha == latestSha } ||
                            buildRunDao.getByRepoAndCommit(repo.id, latestSha) != null
                        val hasActiveRun = remoteRuns.any {
                            val s = it.status.lowercase()
                            s == "queued" || s == "in_progress" || s == "waiting" || s == "requested" || s == "pending"
                        }
                        if (!alreadyHasRunForCommit && !hasActiveRun) {
                            val dispatchResp = runCatching {
                                api.triggerWorkflowDispatch(
                                    owner = repo.owner,
                                    repo = repo.name,
                                    body = WorkflowDispatchRequestDto(
                                        ref = repo.selectedBranch,
                                        inputs = mapOf("target_branch" to repo.selectedBranch)
                                    )
                                )
                            }.getOrNull()
                            if (dispatchResp?.isSuccessful == true) {
                                repo = repo.copy(lastTriggeredCommitSha = latestSha)
                                repositoryDao.update(repo)
                            }
                        } else if (alreadyHasRunForCommit) {
                            repo = repo.copy(lastTriggeredCommitSha = latestSha)
                            repositoryDao.update(repo)
                        }
                    }
                }
            }

            Result.success(repo)
        } catch (t: Throwable) {
            Result.failure(mapNetworkError(t))
        }
    }

    suspend fun fetchOrRefreshBuildLogs(buildRunId: Long): Result<String> = withContext(Dispatchers.IO) {
        val run = buildRunDao.getById(buildRunId)
            ?: return@withContext Result.failure(IllegalStateException("Build run not found."))
        val repo = repositoryDao.getById(run.repoId)
            ?: return@withContext Result.failure(IllegalStateException("Repository not found."))

        try {
            var jobId = run.jobId
            if (jobId == null) {
                val jobsResp = api.getWorkflowJobs(repo.owner, repo.name, run.githubRunId)
                if (jobsResp.isSuccessful) {
                    jobId = jobsResp.body()?.jobs?.firstOrNull()?.id
                }
            }
            if (jobId == null) {
                return@withContext Result.failure(
                    IllegalStateException("Build logs are not available yet. GitHub generates job logs once a job starts or completes.")
                )
            }
            val logs = fetchJobLogsInternal(repo.owner, repo.name, jobId)
            if (logs.isNullOrBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Unable to load job logs. Ensure your token has 'repo' and 'actions:read' access.")
                )
            }
            buildRunDao.update(run.copy(jobId = jobId, logExcerpt = logs))
            Result.success(logs)
        } catch (t: Throwable) {
            Result.failure(mapNetworkError(t))
        }
    }

    private suspend fun fetchJobLogsInternal(owner: String, repo: String, jobId: Long): String? {
        return runCatching {
            val resp = api.getJobLogs(owner, repo, jobId)
            if (resp.isSuccessful) {
                apiClient.readTextBodySafely(resp.body())
            } else null
        }.getOrNull()
    }

    suspend fun downloadAndExtractArtifacts(
        buildRunId: Long,
        onProgress: (Float) -> Unit = {}
    ): Result<List<ApkFileEntity>> = withContext(Dispatchers.IO) {
        if (!hasToken()) {
            return@withContext Result.failure(
                IllegalStateException("GitHub requires an authenticated token to download GitHub Actions artifacts.")
            )
        }
        val run = buildRunDao.getById(buildRunId)
            ?: return@withContext Result.failure(IllegalStateException("Build run not found."))
        val repo = repositoryDao.getById(run.repoId)
            ?: return@withContext Result.failure(IllegalStateException("Repository not found."))

        try {
            val artResp = api.getRunArtifacts(repo.owner, repo.name, run.githubRunId)
            if (!artResp.isSuccessful || artResp.body() == null) {
                return@withContext Result.failure(IllegalStateException(apiClient.parseErrorMessage(artResp)))
            }
            val artifacts = artResp.body()!!.artifacts.filter { !it.expired }
            if (artifacts.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("No downloadable APK artifacts found for Build #${run.runNumber} (they may have expired).")
                )
            }

            val allExtracted = mutableListOf<ApkFileEntity>()
            artifacts.forEachIndexed { index, artifact ->
                val zipResp = api.downloadArtifactZip(repo.owner, repo.name, artifact.id)
                if (!zipResp.isSuccessful || zipResp.body() == null) {
                    return@withContext Result.failure(IllegalStateException(apiClient.parseErrorMessage(zipResp)))
                }
                val result = apkStorageManager.saveZipAndExtractApks(
                    body = zipResp.body()!!,
                    buildRunId = run.id,
                    repoId = repo.id,
                    repoFullName = repo.fullName,
                    artifactId = artifact.id,
                    commitSha = run.commitSha,
                    branch = run.branch,
                    buildDateMillis = run.updatedAtMillis,
                    onProgress = { itemProgress ->
                        val overall = (index.toFloat() + itemProgress) / artifacts.size.toFloat()
                        onProgress(overall)
                    }
                )
                result.onSuccess { list -> allExtracted.addAll(list) }
                    .onFailure { err -> return@withContext Result.failure(err) }
            }

            if (allExtracted.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("No .apk files were found inside the downloaded artifact archive.")
                )
            }

            apkFileDao.deleteForBuildRun(run.id)
            apkFileDao.insertAll(allExtracted)
            buildRunDao.update(
                run.copy(
                    status = BuildStatus.APK_READY,
                    artifactId = artifacts.first().id,
                    artifactName = artifacts.first().name,
                    artifactSizeBytes = artifacts.sumOf { it.sizeInBytes },
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            Result.success(allExtracted)
        } catch (t: Throwable) {
            Result.failure(mapNetworkError(t))
        }
    }

    private fun mapNetworkError(t: Throwable): Throwable {
        return when (t) {
            is IOException -> IllegalStateException("Network connection error: ${t.localizedMessage ?: "Please check your internet connection."}", t)
            else -> t
        }
    }
}
