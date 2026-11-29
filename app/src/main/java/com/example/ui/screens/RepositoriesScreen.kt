package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RepositoryEntity
import com.example.domain.WorkflowTemplate
import com.example.ui.MainUiState
import com.example.ui.components.CommitShaChip
import com.example.ui.components.ErrorAlertBanner
import com.example.ui.components.LiquidGlassTabChip
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalForgeStatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepositoriesScreen(
    uiState: MainUiState,
    onAddRepository: (url: String, branch: String?, autoBuild: Boolean, setupWorkflow: Boolean, onDone: () -> Unit) -> Unit,
    onLoadUserRepos: () -> Unit,
    onLoadBranches: (owner: String, repo: String) -> Unit,
    onUpdateRepoConfig: (repoId: Long, branch: String, autoBuild: Boolean, javaVersion: String, syncWorkflow: Boolean, onDone: () -> Unit) -> Unit,
    onInstallWorkflow: (Long) -> Unit,
    onRemoveRepository: (Long) -> Unit,
    onSelectAndOpenDashboard: (Long) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var configRepo by remember { mutableStateOf<RepositoryEntity?>(null) }
    var deleteConfirmRepo by remember { mutableStateOf<RepositoryEntity?>(null) }
    var yamlPreviewRepo by remember { mutableStateOf<RepositoryEntity?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (uiState.hasToken && uiState.remoteUserRepos.isEmpty()) {
                        onLoadUserRepos()
                    }
                    showAddSheet = true
                },
                modifier = Modifier
                    .padding(bottom = 86.dp)
                    .testTag("add_repository_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add repository")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 160.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Repositories",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${uiState.repositories.size} connected Android repositories",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                if (uiState.hasToken && uiState.remoteUserRepos.isEmpty()) {
                                    onLoadUserRepos()
                                }
                                showAddSheet = true
                            },
                            modifier = Modifier.testTag("add_repository_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Repo")
                        }
                    }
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
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountTree,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No repositories added",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Add any public or private Android GitHub repository by URL or select directly from your GitHub account.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        if (uiState.hasToken) onLoadUserRepos()
                                        showAddSheet = true
                                    },
                                    modifier = Modifier.testTag("empty_repos_add_button")
                                ) {
                                    Text("Add GitHub Repository")
                                }
                            }
                        }
                    }
                } else {
                    items(uiState.repositories, key = { it.id }) { repo ->
                        RepositoryManageCard(
                            repo = repo,
                            isSelected = repo.id == uiState.selectedRepo?.id,
                            isConfiguringWorkflow = uiState.isConfiguringWorkflow,
                            onOpenDashboard = { onSelectAndOpenDashboard(repo.id) },
                            onConfigure = {
                                onLoadBranches(repo.owner, repo.name)
                                configRepo = repo
                            },
                            onInstallWorkflow = { onInstallWorkflow(repo.id) },
                            onPreviewYaml = { yamlPreviewRepo = repo },
                            onDelete = { deleteConfirmRepo = repo }
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            AddRepositorySheetContent(
                uiState = uiState,
                onLoadUserRepos = onLoadUserRepos,
                onSubmit = { url, branch, autoBuild, setupWf ->
                    onAddRepository(url, branch, autoBuild, setupWf) {
                        showAddSheet = false
                    }
                },
                onClose = { showAddSheet = false }
            )
        }
    }

    configRepo?.let { repo ->
        ModalBottomSheet(
            onDismissRequest = { configRepo = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            RepositoryConfigSheetContent(
                repo = repo,
                uiState = uiState,
                onSave = { branch, autoBuild, javaVer, syncWf ->
                    onUpdateRepoConfig(repo.id, branch, autoBuild, javaVer, syncWf) {
                        configRepo = null
                    }
                },
                onClose = { configRepo = null }
            )
        }
    }

    deleteConfirmRepo?.let { repo ->
        AlertDialog(
            onDismissRequest = { deleteConfirmRepo = null },
            title = { Text("Remove Repository") },
            text = {
                Text("Remove ${repo.fullName} and its cached build history from this device? Your GitHub repository is not modified.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveRepository(repo.id)
                        deleteConfirmRepo = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmRepo = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    yamlPreviewRepo?.let { repo ->
        val context = LocalContext.current
        val yaml = remember(repo.id, repo.selectedBranch, repo.autoBuildEnabled, repo.javaVersion) {
            WorkflowTemplate.generateYaml(
                branch = repo.selectedBranch,
                autoBuildOnPush = repo.autoBuildEnabled,
                javaVersion = repo.javaVersion
            )
        }
        AlertDialog(
            onDismissRequest = { yamlPreviewRepo = null },
            title = { Text(".github/workflows/build-debug-apk.yml") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = yaml,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onInstallWorkflow(repo.id)
                        yamlPreviewRepo = null
                    },
                    enabled = uiState.hasToken
                ) {
                    Text(if (repo.workflowConfigured) "Update on GitHub" else "Commit to GitHub")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { copyToClipboard(context, "Workflow YAML", yaml) }
                ) {
                    Text("Copy YAML")
                }
            }
        )
    }
}

@Composable
private fun RepositoryManageCard(
    repo: RepositoryEntity,
    isSelected: Boolean,
    isConfiguringWorkflow: Boolean,
    onOpenDashboard: () -> Unit,
    onConfigure: () -> Unit,
    onInstallWorkflow: () -> Unit,
    onPreviewYaml: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColors = LocalForgeStatusColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpenDashboard)
            .testTag("repo_manage_card_${repo.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (repo.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                        contentDescription = if (repo.isPrivate) "Private repo" else "Public repo",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = repo.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_repo_button_${repo.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove repository",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = repo.selectedBranch,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (!repo.latestCommitSha.isNullOrBlank()) {
                    CommitShaChip(sha = repo.latestCommitSha)
                }
                Surface(
                    color = if (repo.workflowConfigured) statusColors.successContainer else statusColors.queuedContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (repo.workflowConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (repo.workflowConfigured) statusColors.success else statusColors.queued,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (repo.workflowConfigured) "Workflow Ready" else "Workflow Missing",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (repo.workflowConfigured) statusColors.onSuccessContainer else statusColors.onQueuedContainer
                        )
                    }
                }
            }

            Text(
                text = "Auto-build: ${if (repo.autoBuildEnabled) "Enabled (Push)" else "Disabled"} • Java ${repo.javaVersion} • Updated ${formatRelativeTime(repo.updatedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onConfigure,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("configure_repo_button_${repo.id}")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Configure")
                }
                if (!repo.workflowConfigured) {
                    Button(
                        onClick = onInstallWorkflow,
                        enabled = !isConfiguringWorkflow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("install_workflow_button_${repo.id}")
                    ) {
                        Text("Install Workflow")
                    }
                } else {
                    OutlinedButton(
                        onClick = onPreviewYaml,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Workflow YAML")
                    }
                }
            }
        }
    }
}

@Composable
private fun AddRepositorySheetContent(
    uiState: MainUiState,
    onLoadUserRepos: () -> Unit,
    onSubmit: (url: String, branch: String?, autoBuild: Boolean, setupWorkflow: Boolean) -> Unit,
    onClose: () -> Unit
) {
    var repoInput by remember { mutableStateOf("") }
    var branchInput by remember { mutableStateOf("") }
    var autoBuild by remember { mutableStateOf(true) }
    var setupWorkflow by remember { mutableStateOf(uiState.hasToken) }
    var repoFilter by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Add GitHub Repository",
            style = MaterialTheme.typography.headlineSmall
        )
        OutlinedTextField(
            value = repoInput,
            onValueChange = { repoInput = it },
            label = { Text("Repository URL or owner/repo") },
            placeholder = { Text("https://github.com/owner/android-app") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("repo_url_input")
        )
        OutlinedTextField(
            value = branchInput,
            onValueChange = { branchInput = it },
            label = { Text("Branch (optional, defaults to repo default)") },
            placeholder = { Text("main") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("repo_branch_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Automatic Builds", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Build automatically when commits are pushed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = autoBuild, onCheckedChange = { autoBuild = it })
        }

        if (uiState.hasToken) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Commit Build Workflow", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Add .github/workflows/build-debug-apk.yml if missing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = setupWorkflow, onCheckedChange = { setupWorkflow = it })
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    onSubmit(
                        repoInput.trim(),
                        branchInput.trim().takeIf { it.isNotBlank() },
                        autoBuild,
                        setupWorkflow
                    )
                },
                enabled = repoInput.isNotBlank() && !uiState.isAddingRepo,
                modifier = Modifier
                    .weight(1f)
                    .testTag("confirm_add_repo_button")
            ) {
                if (uiState.isAddingRepo) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Connect Repo")
                }
            }
        }

        if (uiState.hasToken) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Your GitHub Repositories", style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = onLoadUserRepos, enabled = !uiState.isLoadingRemoteRepos) {
                    if (uiState.isLoadingRemoteRepos) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh repositories")
                    }
                }
            }
            OutlinedTextField(
                value = repoFilter,
                onValueChange = { repoFilter = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Filter your public & private repos") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val filtered = remember(uiState.remoteUserRepos, repoFilter) {
                uiState.remoteUserRepos.filter {
                    repoFilter.isBlank() || it.fullName.contains(repoFilter, ignoreCase = true)
                }.take(12)
            }
            filtered.forEach { remote ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            repoInput = remote.htmlUrl
                            branchInput = remote.defaultBranch
                        },
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (remote.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = remote.fullName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = remote.defaultBranch,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun RepositoryConfigSheetContent(
    repo: RepositoryEntity,
    uiState: MainUiState,
    onSave: (branch: String, autoBuild: Boolean, javaVersion: String, syncWorkflow: Boolean) -> Unit,
    onClose: () -> Unit
) {
    var selectedBranch by remember(repo.id) { mutableStateOf(repo.selectedBranch) }
    var autoBuild by remember(repo.id) { mutableStateOf(repo.autoBuildEnabled) }
    var javaVersion by remember(repo.id) { mutableStateOf(repo.javaVersion) }
    var syncWorkflowOnSave by remember(repo.id) { mutableStateOf(uiState.hasToken && repo.workflowConfigured) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Configure ${repo.fullName}", style = MaterialTheme.typography.headlineSmall)

        Text("Target Branch", style = MaterialTheme.typography.titleSmall)
        if (uiState.isLoadingBranches) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Loading branches from GitHub...", style = MaterialTheme.typography.bodySmall)
            }
        } else if (uiState.remoteBranches.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.remoteBranches.forEach { br ->
                    LiquidGlassTabChip(
                        label = br.name,
                        selected = selectedBranch == br.name,
                        onClick = { selectedBranch = br.name }
                    )
                }
            }
        }
        OutlinedTextField(
            value = selectedBranch,
            onValueChange = { selectedBranch = it },
            label = { Text("Selected Branch") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Automatic Builds on Push", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Enable GitHub Actions push trigger and background commit monitoring",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = autoBuild, onCheckedChange = { autoBuild = it })
        }

        Text("Workflow JDK Version", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("21", "17").forEach { ver ->
                LiquidGlassTabChip(
                    label = "JDK $ver (Temurin)",
                    selected = javaVersion == ver,
                    onClick = { javaVersion = ver }
                )
            }
        }

        if (uiState.hasToken) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sync Workflow File on Save", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Updates .github/workflows/build-debug-apk.yml push trigger & JDK on $selectedBranch",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = syncWorkflowOnSave, onCheckedChange = { syncWorkflowOnSave = it })
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                Text("Cancel")
            }
            Button(
                onClick = { onSave(selectedBranch.trim(), autoBuild, javaVersion, syncWorkflowOnSave) },
                enabled = selectedBranch.isNotBlank() && !uiState.isConfiguringWorkflow,
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_repo_config_button")
            ) {
                if (uiState.isConfiguringWorkflow) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Save Changes")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
