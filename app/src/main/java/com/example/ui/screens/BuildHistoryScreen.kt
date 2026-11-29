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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BuildRunEntity
import com.example.data.local.BuildStatus
import com.example.ui.MainUiState
import com.example.ui.components.BuildStatusBadge
import com.example.ui.components.CommitShaChip
import com.example.ui.components.LiquidGlassSegmentedTabs
import com.example.ui.components.LiquidGlassTabChip
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatFullDateTime
import com.example.ui.theme.JetBrainsMonoFontFamily

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    READY("APK Ready"),
    ACTIVE("Active"),
    FAILED("Failed")
}

@Composable
fun BuildHistoryScreen(
    uiState: MainUiState,
    onOpenBuildDetail: (Long) -> Unit,
    onDownloadApk: (Long) -> Unit,
    onRetryBuild: (Long) -> Unit,
    onSyncAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var selectedRepoFilterId by remember { mutableStateOf<Long?>(null) }

    val filteredRuns = remember(uiState.allBuildRuns, statusFilter, selectedRepoFilterId) {
        uiState.allBuildRuns.filter { run ->
            val matchesRepo = selectedRepoFilterId == null || run.repoId == selectedRepoFilterId
            val matchesStatus = when (statusFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.READY -> run.status.isTerminalSuccess
                HistoryFilter.ACTIVE -> run.status.isActive
                HistoryFilter.FAILED -> run.status == BuildStatus.BUILD_FAILED
            }
            matchesRepo && matchesStatus
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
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
                            text = "Build History",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${uiState.allBuildRuns.size} runs • ${uiState.allApkFiles.size} APKs stored locally",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onSyncAll,
                        enabled = !uiState.isSyncing,
                        modifier = Modifier.testTag("history_sync_button")
                    ) {
                        if (uiState.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh build history")
                        }
                    }
                }
            }

            // Status filter liquid glass segmented tabs
            item {
                LiquidGlassSegmentedTabs(
                    options = HistoryFilter.entries,
                    selectedOption = statusFilter,
                    labelFor = { it.label },
                    onSelect = { statusFilter = it },
                    testTagFor = { "history_filter_${it.name.lowercase()}" }
                )
            }

            // Repo filter chips if multiple repos
            if (uiState.repositories.size > 1) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassTabChip(
                            label = "All Repos",
                            selected = selectedRepoFilterId == null,
                            onClick = { selectedRepoFilterId = null }
                        )
                        uiState.repositories.forEach { repo ->
                            LiquidGlassTabChip(
                                label = repo.name,
                                selected = selectedRepoFilterId == repo.id,
                                onClick = { selectedRepoFilterId = repo.id }
                            )
                        }
                    }
                }
            }

            if (filteredRuns.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No matching builds",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Trigger a Debug APK build from the Dashboard or push a commit to a connected repository.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredRuns, key = { it.id }) { run ->
                    val apksCount = uiState.allApkFiles.count { it.buildRunId == run.id }
                    BuildHistoryItemCard(
                        run = run,
                        apkCount = apksCount,
                        downloadProgress = uiState.downloadProgressByRunId[run.id],
                        onClick = { onOpenBuildDetail(run.id) },
                        onDownload = { onDownloadApk(run.id) },
                        onRetry = { onRetryBuild(run.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BuildHistoryItemCard(
    run: BuildRunEntity,
    apkCount: Int,
    downloadProgress: Float?,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("history_build_card_${run.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${run.repoFullName} #${run.runNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${run.branch} • ${run.triggerEvent} • ${formatFullDateTime(run.createdAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                BuildStatusBadge(status = run.status)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CommitShaChip(sha = run.commitSha)
                if (!run.commitMessage.isNullOrBlank()) {
                    Text(
                        text = run.commitMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (downloadProgress != null) {
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (apkCount > 0) "APKs ($apkCount) & Logs" else "Logs & Details")
                }

                if (run.status == BuildStatus.BUILD_SUCCESSFUL && downloadProgress == null) {
                    FilledTonalButton(
                        onClick = onDownload,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(run.artifactSizeBytes?.let { formatFileSize(it) } ?: "Download")
                    }
                } else if (run.status == BuildStatus.APK_READY) {
                    FilledTonalButton(
                        onClick = onClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Install APK")
                    }
                } else if (run.status == BuildStatus.BUILD_FAILED) {
                    FilledTonalButton(
                        onClick = onRetry,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }
    }
}
