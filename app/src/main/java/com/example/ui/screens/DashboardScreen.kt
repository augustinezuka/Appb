package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Commit
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ApkFileEntity
import com.example.data.local.BuildRunEntity
import com.example.data.local.BuildStatus
import com.example.data.local.RepositoryEntity
import com.example.ui.MainUiState
import com.example.ui.components.ApkItemCard
import com.example.ui.components.BuildPipelineStepper
import com.example.ui.components.BuildStatusBadge
import com.example.ui.components.CommitShaChip
import com.example.ui.components.ErrorAlertBanner
import com.example.ui.components.LiquidGlassTabChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalForgeStatusColors

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onSelectRepo: (Long) -> Unit,
    onTriggerBuild: (Long) -> Unit,
    onSetupWorkflow: (Long) -> Unit,
    onSyncRepo: (Long) -> Unit,
    onOpenBuildDetail: (Long) -> Unit,
    onDownloadApk: (Long) -> Unit,
    onRetryBuild: (Long) -> Unit,
    onInstallApk: (ApkFileEntity) -> Unit,
    onExportApk: (ApkFileEntity) -> Unit,
    onNavigateToRepositories: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedRepo = uiState.selectedRepo
    val latestBuild = uiState.selectedRepoBuilds.firstOrNull()
    val latestBuildApks = if (latestBuild != null) {
        uiState.allApkFiles.filter { it.buildRunId == latestBuild.id }
    } else emptyList()
    val repoReadyApks = if (selectedRepo != null) {
        uiState.allApkFiles.filter { it.repoId == selectedRepo.id }.take(5)
    } else emptyList()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Brand & Account Header
            item {
                DashboardTopHeader(
                    uiState = uiState,
                    onSyncClick = {
                        if (selectedRepo != null) onSyncRepo(selectedRepo.id)
                    },
                    onAccountClick = onNavigateToSettings
                )
            }

            if (uiState.bannerError != null) {
                item {
                    ErrorAlertBanner(
                        message = uiState.bannerError,
                        onDismiss = onDismissError
                    )
                }
            }

            if (uiState.repositories.isEmpty()) {
                item {
                    EmptyDashboardHero(
                        hasToken = uiState.hasToken,
                        onConnectGitHub = onNavigateToSettings,
                        onAddRepository = onNavigateToRepositories
                    )
                }
            } else {
                // Repository Selector Chips
                item {
                    RepositorySwitcherRow(
                        repositories = uiState.repositories,
                        selectedRepoId = selectedRepo?.id ?: -1L,
                        onSelectRepo = onSelectRepo,
                        onAddRepo = onNavigateToRepositories
                    )
                }

                if (selectedRepo != null) {
                    // Selected Repository + Latest Commit Card
                    item {
                        RepositoryCommitCard(
                            repo = selectedRepo,
                            isConfiguringWorkflow = uiState.isConfiguringWorkflow,
                            onSetupWorkflow = { onSetupWorkflow(selectedRepo.id) }
                        )
                    }

                    // Primary Build Status & Trigger Card
                    item {
                        BuildActionAndStatusCard(
                            repo = selectedRepo,
                            latestBuild = latestBuild,
                            hasToken = uiState.hasToken,
                            isTriggering = uiState.isTriggeringBuild,
                            isConfiguringWorkflow = uiState.isConfiguringWorkflow,
                            downloadProgress = latestBuild?.let { uiState.downloadProgressByRunId[it.id] },
                            latestBuildApkCount = latestBuildApks.size,
                            onBuildApk = { onTriggerBuild(selectedRepo.id) },
                            onSetupWorkflow = { onSetupWorkflow(selectedRepo.id) },
                            onOpenLogs = { latestBuild?.let { onOpenBuildDetail(it.id) } },
                            onDownloadApk = { latestBuild?.let { onDownloadApk(it.id) } },
                            onRetryBuild = { latestBuild?.let { onRetryBuild(it.id) } },
                            onConnectGitHub = onNavigateToSettings
                        )
                    }

                    // Ready-to-Install APKs for selected repo
                    if (repoReadyApks.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Downloaded APKs",
                                icon = Icons.Rounded.Android,
                                trailing = {
                                    Text(
                                        text = "${repoReadyApks.size} saved",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        }
                        items(repoReadyApks, key = { it.id }) { apk ->
                            ApkItemCard(
                                apk = apk,
                                onInstall = { onInstallApk(apk) },
                                onExportToDownloads = { onExportApk(apk) }
                            )
                        }
                    }

                    // Recent Builds Preview
                    if (uiState.selectedRepoBuilds.size > 1) {
                        item {
                            SectionHeader(
                                title = "Recent Pipeline Runs",
                                icon = Icons.Rounded.Terminal
                            )
                        }
                        items(uiState.selectedRepoBuilds.drop(1).take(4), key = { it.id }) { run ->
                            CompactBuildRunRow(
                                run = run,
                                onClick = { onOpenBuildDetail(run.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTopHeader(
    uiState: MainUiState,
    onSyncClick: () -> Unit,
    onAccountClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "ForgeAPK",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (uiState.settings.lastSyncTimestamp > 0L) {
                    "Synced ${formatRelativeTime(uiState.settings.lastSyncTimestamp)}"
                } else {
                    "GitHub Actions APK Builder"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.selectedRepo != null) {
                IconButton(
                    onClick = onSyncClick,
                    enabled = !uiState.isSyncing,
                    modifier = Modifier.testTag("dashboard_sync_button")
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync repository",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onAccountClick)
                    .testTag("header_account_chip"),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val user = uiState.user
                    if (user != null && uiState.hasToken) {
                        if (!user.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = user.avatarUrl,
                                contentDescription = "GitHub avatar",
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Connected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "@${user.login}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = "Connect GitHub",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Connect GitHub",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDashboardHero(
    hasToken: Boolean,
    onConnectGitHub: () -> Unit,
    onAddRepository: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_pipeline),
                contentDescription = "GitHub to APK build pipeline illustration",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Ship Debug APKs straight from GitHub",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Connect a repository, attach the GitHub Actions Debug APK workflow, and download installable APKs right onto your phone whenever commits are pushed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OnboardingCheckRow("1. Authenticate securely with GitHub (Keystore encrypted)", hasToken)
                    OnboardingCheckRow("2. Add any public or private Android repository", false)
                    OnboardingCheckRow("3. Build, monitor logs, and install generated APKs", false)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!hasToken) {
                        Button(
                            onClick = onConnectGitHub,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("empty_connect_github_button")
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Connect GitHub")
                        }
                    }
                    FilledTonalButton(
                        onClick = onAddRepository,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("empty_add_repo_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Repository")
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingCheckRow(text: String, done: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.AutoMode,
            contentDescription = null,
            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RepositorySwitcherRow(
    repositories: List<RepositoryEntity>,
    selectedRepoId: Long,
    onSelectRepo: (Long) -> Unit,
    onAddRepo: () -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(repositories, key = { it.id }) { repo ->
            val selected = repo.id == selectedRepoId
            LiquidGlassTabChip(
                label = repo.fullName,
                selected = selected,
                onClick = { onSelectRepo(repo.id) },
                leadingIcon = if (repo.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                modifier = Modifier.testTag("repo_chip_${repo.id}")
            )
        }
        item {
            OutlinedButton(
                onClick = onAddRepo,
                modifier = Modifier.testTag("dashboard_add_repo_chip"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add repository", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
    }
}

@Composable
private fun RepositoryCommitCard(
    repo: RepositoryEntity,
    isConfiguringWorkflow: Boolean,
    onSetupWorkflow: () -> Unit
) {
    val statusColors = LocalForgeStatusColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = repo.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountTree,
                                    contentDescription = "Branch",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = repo.selectedBranch,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Surface(
                            color = if (repo.autoBuildEnabled) statusColors.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (repo.autoBuildEnabled) "Auto-Build ON" else "Manual Only",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (repo.autoBuildEnabled) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Latest Commit Row
            Surface(
                color = MaterialTheme.colorScheme.background,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Commit,
                        contentDescription = "Latest commit",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!repo.latestCommitSha.isNullOrBlank()) {
                                CommitShaChip(sha = repo.latestCommitSha)
                            } else {
                                Text(
                                    text = "No commit fetched",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (repo.latestCommitDate != null) {
                                Text(
                                    text = formatRelativeTime(repo.latestCommitDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = repo.latestCommitMessage ?: "Sync repository to load latest commit details",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Workflow Status Check
            if (!repo.workflowConfigured) {
                Surface(
                    color = statusColors.queuedContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, statusColors.queued.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Workflow missing",
                            tint = statusColors.queued,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Workflow not installed",
                                style = MaterialTheme.typography.titleSmall,
                                color = statusColors.onQueuedContainer
                            )
                            Text(
                                text = "Commit .github/workflows/build-debug-apk.yml to ${repo.selectedBranch} to build APKs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.onQueuedContainer
                            )
                        }
                        FilledTonalButton(
                            onClick = onSetupWorkflow,
                            enabled = !isConfiguringWorkflow,
                            modifier = Modifier.testTag("setup_workflow_button")
                        ) {
                            if (isConfiguringWorkflow) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Setup")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuildActionAndStatusCard(
    repo: RepositoryEntity,
    latestBuild: BuildRunEntity?,
    hasToken: Boolean,
    isTriggering: Boolean,
    isConfiguringWorkflow: Boolean,
    downloadProgress: Float?,
    latestBuildApkCount: Int,
    onBuildApk: () -> Unit,
    onSetupWorkflow: () -> Unit,
    onOpenLogs: () -> Unit,
    onDownloadApk: () -> Unit,
    onRetryBuild: () -> Unit,
    onConnectGitHub: () -> Unit
) {
    val context = LocalContext.current
    val statusColors = LocalForgeStatusColors.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (latestBuild != null) "Latest Build #${latestBuild.runNumber}" else "Build Pipeline",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (latestBuild != null) {
                        Text(
                            text = "${latestBuild.triggerEvent} • ${formatRelativeTime(latestBuild.updatedAtMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (latestBuild != null) {
                    BuildStatusBadge(status = latestBuild.status)
                }
            }

            if (latestBuild != null) {
                BuildPipelineStepper(
                    status = latestBuild.status,
                    currentStepName = latestBuild.currentStepName
                )

                if (latestBuild.status == BuildStatus.BUILD_FAILED && !latestBuild.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = statusColors.failedContainer,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, statusColors.failed.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = latestBuild.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = statusColors.onFailedContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (downloadProgress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Downloading & extracting APK (${(downloadProgress * 100).toInt()}%)...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            } else {
                Text(
                    text = "No builds recorded for ${repo.selectedBranch} yet. Trigger a Debug APK build to compile with Gradle on GitHub Actions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Primary CTA: Build APK or Setup Workflow
            if (!hasToken) {
                Button(
                    onClick = onConnectGitHub,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("dashboard_connect_github_cta")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Connect GitHub Token to Build")
                }
            } else if (!repo.workflowConfigured) {
                Button(
                    onClick = onSetupWorkflow,
                    enabled = !isConfiguringWorkflow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("dashboard_setup_workflow_cta")
                ) {
                    if (isConfiguringWorkflow) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Install Debug APK Workflow")
                }
            } else {
                val buildBusy = isTriggering || (latestBuild?.status?.isActive == true)
                Button(
                    onClick = onBuildApk,
                    enabled = !buildBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("build_apk_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (isTriggering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Triggering Build...")
                    } else if (latestBuild?.status?.isActive == true) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("${latestBuild.status.label}...")
                    } else {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Build Debug APK")
                    }
                }
            }

            // Secondary Action Row for latest run
            if (latestBuild != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenLogs,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_view_logs_button")
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Logs & Details")
                    }

                    if (latestBuild.status == BuildStatus.BUILD_SUCCESSFUL && downloadProgress == null) {
                        FilledTonalButton(
                            onClick = onDownloadApk,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_download_apk_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                latestBuild.artifactSizeBytes?.let { "Get (${formatFileSize(it)})" } ?: "Download APK"
                            )
                        }
                    } else if (latestBuild.status == BuildStatus.BUILD_FAILED) {
                        FilledTonalButton(
                            onClick = onRetryBuild,
                            enabled = !isTriggering,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_retry_build_button")
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { openExternalUrl(context, latestBuild.htmlUrl) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (latestBuildApkCount > 0) "GitHub" else "Actions")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactBuildRunRow(
    run: BuildRunEntity,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("compact_build_row_${run.id}"),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Run #${run.runNumber} • ${run.commitSha.take(7)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = run.commitMessage ?: "${run.branch} (${run.triggerEvent})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            BuildStatusBadge(status = run.status)
        }
    }
}
