package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ApkFileEntity
import com.example.data.local.AppPreferences
import com.example.data.local.BuildRunEntity
import com.example.data.local.RepositoryEntity
import com.example.data.local.StoredGitHubUser
import com.example.data.local.ThemeMode
import com.example.data.local.UserSettings
import com.example.data.remote.GitHubBranchDto
import com.example.data.remote.GitHubRepoDto
import com.example.di.AppContainer
import com.example.domain.ApkStorageManager
import com.example.domain.GitHubBuildRepository
import com.example.domain.InstallCheckResult
import com.example.worker.WorkScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class Message(val text: String, val isError: Boolean = false) : UiEvent
    data class LaunchInstallApk(val apk: ApkFileEntity) : UiEvent
    data class RequestUnknownSources(val apk: ApkFileEntity) : UiEvent
}

data class MainUiState(
    val settings: UserSettings = UserSettings(),
    val user: StoredGitHubUser? = null,
    val hasToken: Boolean = false,
    val repositories: List<RepositoryEntity> = emptyList(),
    val selectedRepo: RepositoryEntity? = null,
    val allBuildRuns: List<BuildRunEntity> = emptyList(),
    val selectedRepoBuilds: List<BuildRunEntity> = emptyList(),
    val allApkFiles: List<ApkFileEntity> = emptyList(),
    val isSyncing: Boolean = false,
    val isTriggeringBuild: Boolean = false,
    val isAuthenticating: Boolean = false,
    val isAddingRepo: Boolean = false,
    val isConfiguringWorkflow: Boolean = false,
    val downloadProgressByRunId: Map<Long, Float> = emptyMap(),
    val loadingLogsRunIds: Set<Long> = emptySet(),
    val remoteUserRepos: List<GitHubRepoDto> = emptyList(),
    val isLoadingRemoteRepos: Boolean = false,
    val remoteBranches: List<GitHubBranchDto> = emptyList(),
    val isLoadingBranches: Boolean = false,
    val bannerError: String? = null
)

class MainViewModel(
    private val repository: GitHubBuildRepository,
    private val preferences: AppPreferences,
    private val apkStorageManager: ApkStorageManager,
    private val workScheduler: WorkScheduler
) : ViewModel() {

    private val _transientState = MutableStateFlow(TransientState())
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        preferences.settingsFlow,
        repository.repositoriesFlow,
        repository.allBuildRunsFlow,
        repository.allApkFilesFlow,
        _transientState
    ) { settings, repos, builds, apks, transient ->
        val selected = repos.firstOrNull { it.id == settings.selectedRepoId } ?: repos.firstOrNull()
        val selectedBuilds = if (selected != null) {
            builds.filter { it.repoId == selected.id }
        } else {
            emptyList()
        }
        MainUiState(
            settings = settings,
            user = transient.user ?: repository.getStoredUser(),
            hasToken = repository.hasToken(),
            repositories = repos,
            selectedRepo = selected,
            allBuildRuns = builds,
            selectedRepoBuilds = selectedBuilds,
            allApkFiles = apks,
            isSyncing = transient.isSyncing,
            isTriggeringBuild = transient.isTriggeringBuild,
            isAuthenticating = transient.isAuthenticating,
            isAddingRepo = transient.isAddingRepo,
            isConfiguringWorkflow = transient.isConfiguringWorkflow,
            downloadProgressByRunId = transient.downloadProgressByRunId,
            loadingLogsRunIds = transient.loadingLogsRunIds,
            remoteUserRepos = transient.remoteUserRepos,
            isLoadingRemoteRepos = transient.isLoadingRemoteRepos,
            remoteBranches = transient.remoteBranches,
            isLoadingBranches = transient.isLoadingBranches,
            bannerError = transient.bannerError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(
            user = repository.getStoredUser(),
            hasToken = repository.hasToken()
        )
    )

    init {
        startActiveRunPolling()
        if (repository.hasToken()) {
            syncAll(silent = true)
        }
    }

    private fun startActiveRunPolling() {
        viewModelScope.launch {
            while (true) {
                delay(8_000L)
                val state = uiState.value
                val hasActiveBuild = state.allBuildRuns.any { it.status.isActive }
                if (hasActiveBuild && !state.isSyncing) {
                    repository.syncAllRepositories(allowAutoTrigger = false, notifyOnTerminal = true)
                }
            }
        }
    }

    fun clearBannerError() {
        _transientState.update { it.copy(bannerError = null) }
    }

    fun selectRepository(repoId: Long) {
        viewModelScope.launch {
            preferences.setSelectedRepoId(repoId)
            syncRepository(repoId, silent = true)
        }
    }

    fun authenticateToken(token: String) {
        viewModelScope.launch {
            _transientState.update { it.copy(isAuthenticating = true, bannerError = null) }
            repository.authenticateWithToken(token)
                .onSuccess { user ->
                    _transientState.update {
                        it.copy(isAuthenticating = false, user = user)
                    }
                    _events.emit(UiEvent.Message("Connected GitHub account @${user.login}"))
                    loadUserRepositories()
                    syncAll(silent = true)
                }
                .onFailure { err ->
                    _transientState.update {
                        it.copy(isAuthenticating = false, bannerError = err.message)
                    }
                    _events.emit(UiEvent.Message(err.message ?: "Authentication failed", isError = true))
                }
        }
    }

    fun signOutGitHub() {
        repository.signOut()
        _transientState.update {
            it.copy(user = null, remoteUserRepos = emptyList(), bannerError = null)
        }
        viewModelScope.launch {
            _events.emit(UiEvent.Message("GitHub credentials removed from Android Keystore."))
        }
    }

    fun loadUserRepositories() {
        viewModelScope.launch {
            _transientState.update { it.copy(isLoadingRemoteRepos = true) }
            repository.fetchUserRepositories()
                .onSuccess { list ->
                    _transientState.update {
                        it.copy(isLoadingRemoteRepos = false, remoteUserRepos = list)
                    }
                }
                .onFailure { err ->
                    _transientState.update { it.copy(isLoadingRemoteRepos = false) }
                    _events.emit(UiEvent.Message(err.message ?: "Failed to load repositories", isError = true))
                }
        }
    }

    fun loadBranches(owner: String, repo: String) {
        viewModelScope.launch {
            _transientState.update { it.copy(isLoadingBranches = true, remoteBranches = emptyList()) }
            repository.fetchBranches(owner, repo)
                .onSuccess { branches ->
                    _transientState.update {
                        it.copy(isLoadingBranches = false, remoteBranches = branches)
                    }
                }
                .onFailure { err ->
                    _transientState.update { it.copy(isLoadingBranches = false) }
                    _events.emit(UiEvent.Message(err.message ?: "Unable to fetch branches", isError = true))
                }
        }
    }

    fun addRepository(
        urlOrSlug: String,
        branch: String? = null,
        autoBuildEnabled: Boolean = true,
        setupWorkflowImmediately: Boolean = false,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _transientState.update { it.copy(isAddingRepo = true, bannerError = null) }
            repository.addRepositoryByInput(urlOrSlug, branch, autoBuildEnabled)
                .onSuccess { saved ->
                    if (setupWorkflowImmediately && !saved.workflowConfigured && repository.hasToken()) {
                        repository.installOrUpdateWorkflow(saved.id)
                    }
                    _transientState.update { it.copy(isAddingRepo = false) }
                    _events.emit(UiEvent.Message("Added ${saved.fullName} (${saved.selectedBranch})"))
                    onComplete()
                }
                .onFailure { err ->
                    _transientState.update {
                        it.copy(isAddingRepo = false, bannerError = err.message)
                    }
                    _events.emit(UiEvent.Message(err.message ?: "Failed to add repository", isError = true))
                }
        }
    }

    fun updateRepositoryConfig(
        repoId: Long,
        branch: String,
        autoBuildEnabled: Boolean,
        javaVersion: String,
        syncWorkflowPushTrigger: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _transientState.update { it.copy(isConfiguringWorkflow = true, bannerError = null) }
            repository.updateRepositoryConfig(
                repoId = repoId,
                selectedBranch = branch,
                autoBuildEnabled = autoBuildEnabled,
                javaVersion = javaVersion,
                syncWorkflowPushTrigger = syncWorkflowPushTrigger
            )
                .onSuccess {
                    _transientState.update { it.copy(isConfiguringWorkflow = false) }
                    _events.emit(UiEvent.Message("Repository configuration updated."))
                    onComplete()
                }
                .onFailure { err ->
                    _transientState.update {
                        it.copy(isConfiguringWorkflow = false, bannerError = err.message)
                    }
                    _events.emit(UiEvent.Message(err.message ?: "Failed to update config", isError = true))
                }
        }
    }

    fun installOrUpdateWorkflow(repoId: Long) {
        viewModelScope.launch {
            _transientState.update { it.copy(isConfiguringWorkflow = true, bannerError = null) }
            repository.installOrUpdateWorkflow(repoId)
                .onSuccess { repo ->
                    _transientState.update { it.copy(isConfiguringWorkflow = false) }
                    _events.emit(
                        UiEvent.Message("Committed .github/workflows/build-debug-apk.yml to ${repo.selectedBranch}")
                    )
                }
                .onFailure { err ->
                    _transientState.update {
                        it.copy(isConfiguringWorkflow = false, bannerError = err.message)
                    }
                    _events.emit(UiEvent.Message(err.message ?: "Workflow setup failed", isError = true))
                }
        }
    }

    fun removeRepository(repoId: Long) {
        viewModelScope.launch {
            repository.removeRepository(repoId)
            _events.emit(UiEvent.Message("Repository removed."))
        }
    }

    fun triggerBuild(repoId: Long) {
        viewModelScope.launch {
            _transientState.update { it.copy(isTriggeringBuild = true, bannerError = null) }
            repository.triggerManualBuild(repoId)
                .onSuccess { msg ->
                    _transientState.update { it.copy(isTriggeringBuild = false) }
                    _events.emit(UiEvent.Message(msg))
                }
                .onFailure { err ->
                    _transientState.update {
                        it.copy(isTriggeringBuild = false, bannerError = err.message)
                    }
                    _events.emit(UiEvent.Message(err.message ?: "Unable to trigger build", isError = true))
                }
        }
    }

    fun retryBuild(buildRunId: Long) {
        viewModelScope.launch {
            _transientState.update { it.copy(isTriggeringBuild = true, bannerError = null) }
            repository.retryBuildRun(buildRunId)
                .onSuccess { msg ->
                    _transientState.update { it.copy(isTriggeringBuild = false) }
                    _events.emit(UiEvent.Message(msg))
                }
                .onFailure { err ->
                    _transientState.update {
                        it.copy(isTriggeringBuild = false, bannerError = err.message)
                    }
                    _events.emit(UiEvent.Message(err.message ?: "Retry failed", isError = true))
                }
        }
    }

    fun syncAll(silent: Boolean = false) {
        viewModelScope.launch {
            _transientState.update { it.copy(isSyncing = true) }
            repository.syncAllRepositories(allowAutoTrigger = true, notifyOnTerminal = true)
                .onSuccess {
                    _transientState.update { it.copy(isSyncing = false, bannerError = null) }
                    if (!silent) {
                        _events.emit(UiEvent.Message("Repositories synced with GitHub."))
                    }
                }
                .onFailure { err ->
                    _transientState.update { it.copy(isSyncing = false) }
                    if (!silent) {
                        _events.emit(UiEvent.Message(err.message ?: "Sync failed", isError = true))
                    }
                }
        }
    }

    fun syncRepository(repoId: Long, silent: Boolean = false) {
        viewModelScope.launch {
            _transientState.update { it.copy(isSyncing = true) }
            repository.syncRepository(repoId, allowAutoTrigger = true, notifyOnTerminal = true)
                .onSuccess {
                    _transientState.update { it.copy(isSyncing = false, bannerError = null) }
                    if (!silent) {
                        _events.emit(UiEvent.Message("Synced latest commits & workflow runs."))
                    }
                }
                .onFailure { err ->
                    _transientState.update { it.copy(isSyncing = false) }
                    if (!silent) {
                        _events.emit(UiEvent.Message(err.message ?: "Sync failed", isError = true))
                    }
                }
        }
    }

    fun fetchBuildLogs(buildRunId: Long) {
        viewModelScope.launch {
            _transientState.update { it.copy(loadingLogsRunIds = it.loadingLogsRunIds + buildRunId) }
            repository.fetchOrRefreshBuildLogs(buildRunId)
                .onSuccess {
                    _transientState.update { it.copy(loadingLogsRunIds = it.loadingLogsRunIds - buildRunId) }
                }
                .onFailure { err ->
                    _transientState.update { it.copy(loadingLogsRunIds = it.loadingLogsRunIds - buildRunId) }
                    _events.emit(UiEvent.Message(err.message ?: "Failed to load logs", isError = true))
                }
        }
    }

    fun downloadAndExtractApk(buildRunId: Long) {
        viewModelScope.launch {
            _transientState.update {
                it.copy(downloadProgressByRunId = it.downloadProgressByRunId + (buildRunId to 0.05f))
            }
            repository.downloadAndExtractArtifacts(buildRunId) { progress ->
                _transientState.update {
                    it.copy(downloadProgressByRunId = it.downloadProgressByRunId + (buildRunId to progress))
                }
            }
                .onSuccess { apks ->
                    _transientState.update {
                        it.copy(downloadProgressByRunId = it.downloadProgressByRunId - buildRunId)
                    }
                    val label = if (apks.size == 1) apks.first().fileName else "${apks.size} APKs"
                    _events.emit(UiEvent.Message("Extracted $label — ready to install!"))
                }
                .onFailure { err ->
                    _transientState.update {
                        it.copy(downloadProgressByRunId = it.downloadProgressByRunId - buildRunId)
                    }
                    _events.emit(UiEvent.Message(err.message ?: "APK download failed", isError = true))
                }
        }
    }

    fun requestInstallApk(apk: ApkFileEntity) {
        viewModelScope.launch {
            when (val check = apkStorageManager.checkInstallCapability(apk)) {
                InstallCheckResult.Ready -> _events.emit(UiEvent.LaunchInstallApk(apk))
                InstallCheckResult.NeedsUnknownSourcesPermission ->
                    _events.emit(UiEvent.RequestUnknownSources(apk))
                is InstallCheckResult.MissingFile ->
                    _events.emit(UiEvent.Message(check.message, isError = true))
            }
        }
    }

    fun exportApkToDownloads(apk: ApkFileEntity) {
        viewModelScope.launch {
            apkStorageManager.exportApkToPublicDownloads(apk)
                .onSuccess { path ->
                    _events.emit(UiEvent.Message("Saved to $path"))
                }
                .onFailure { err ->
                    _events.emit(UiEvent.Message(err.message ?: "Export failed", isError = true))
                }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setAutoBuildsGlobal(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoBuildsGlobal(enabled) }
    }

    fun setBackgroundSync(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBackgroundSync(enabled)
            workScheduler.setPeriodicSyncEnabled(enabled)
        }
    }

    fun setAutoDownloadApks(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoDownloadApks(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setNotificationsEnabled(enabled) }
    }

    fun triggerBackgroundSyncWorker() {
        workScheduler.enqueueImmediateSync()
        syncAll(silent = false)
    }

    fun observeBuildRun(buildRunId: Long) = repository.observeBuildRun(buildRunId)
    fun observeApksForBuildRun(buildRunId: Long) = repository.observeApksForBuildRun(buildRunId)

    private data class TransientState(
        val user: StoredGitHubUser? = null,
        val isSyncing: Boolean = false,
        val isTriggeringBuild: Boolean = false,
        val isAuthenticating: Boolean = false,
        val isAddingRepo: Boolean = false,
        val isConfiguringWorkflow: Boolean = false,
        val downloadProgressByRunId: Map<Long, Float> = emptyMap(),
        val loadingLogsRunIds: Set<Long> = emptySet(),
        val remoteUserRepos: List<GitHubRepoDto> = emptyList(),
        val isLoadingRemoteRepos: Boolean = false,
        val remoteBranches: List<GitHubBranchDto> = emptyList(),
        val isLoadingBranches: Boolean = false,
        val bannerError: String? = null
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = container.repository,
                preferences = container.appPreferences,
                apkStorageManager = container.apkStorageManager,
                workScheduler = container.workScheduler
            ) as T
        }
    }
}
