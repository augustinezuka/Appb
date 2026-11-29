package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ApkFileEntity
import com.example.data.local.BuildRunEntity
import com.example.data.local.BuildStatus
import com.example.domain.StepSummary
import com.example.ui.components.ApkItemCard
import com.example.ui.components.BuildPipelineStepper
import com.example.ui.components.BuildStatusBadge
import com.example.ui.components.CommitShaChip
import com.example.ui.components.LiquidGlassSegmentedTabs
import com.example.ui.components.SectionHeader
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatFullDateTime
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalForgeStatusColors
import kotlinx.serialization.json.Json

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildDetailScreen(
    run: BuildRunEntity?,
    apks: List<ApkFileEntity>,
    downloadProgress: Float?,
    isLoadingLogs: Boolean,
    isTriggeringRetry: Boolean,
    onBack: () -> Unit,
    onFetchLogs: (Long) -> Unit,
    onDownloadApk: (Long) -> Unit,
    onRetryBuild: (Long) -> Unit,
    onInstallApk: (ApkFileEntity) -> Unit,
    onExportApk: (ApkFileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColors = LocalForgeStatusColors.current
    var errorsOnlyFilter by remember { mutableStateOf(false) }

    LaunchedEffect(run?.id, run?.logExcerpt) {
        if (run != null && run.logExcerpt.isNullOrBlank() && !run.status.isActive) {
            onFetchLogs(run.id)
        }
    }

    val parsedSteps = remember(run?.stepsSummaryJson) {
        run?.stepsSummaryJson?.let { raw ->
            runCatching { Json.decodeFromString<List<StepSummary>>(raw) }.getOrNull()
        }.orEmpty()
    }

    val displayedLogs = remember(run?.logExcerpt, errorsOnlyFilter) {
        val raw = run?.logExcerpt.orEmpty()
        if (!errorsOnlyFilter) {
            raw
        } else {
            raw.lineSequence().filter { line ->
                line.contains("error", ignoreCase = true) ||
                    line.contains("fail", ignoreCase = true) ||
                    line.contains("exception", ignoreCase = true) ||
                    line.startsWith("e: ")
            }.joinToString("\n")
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = run?.let { "Build #${it.runNumber}" } ?: "Build Details",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("build_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Navigate back"
                        )
                    }
                },
                actions = {
                    if (run != null) {
                        IconButton(onClick = { openExternalUrl(context, run.htmlUrl) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open run on GitHub"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (run == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Build run not found.")
            }
        } else {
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
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Summary Card
                    item {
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = run.repoFullName,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${run.branch} • ${run.triggerEvent} • ${formatFullDateTime(run.createdAtMillis)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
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
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                BuildPipelineStepper(
                                    status = run.status,
                                    currentStepName = run.currentStepName
                                )

                                if (!run.errorMessage.isNullOrBlank()) {
                                    Surface(
                                        color = statusColors.failedContainer,
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, statusColors.failed.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = run.errorMessage,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = statusColors.onFailedContainer,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (run.status == BuildStatus.BUILD_FAILED) {
                                        Button(
                                            onClick = { onRetryBuild(run.id) },
                                            enabled = !isTriggeringRetry,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("detail_retry_button")
                                        ) {
                                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Retry Build")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { openExternalUrl(context, run.htmlUrl) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open GitHub Run")
                                    }
                                }
                            }
                        }
                    }

                    // Download & APKs Section
                    if (run.status.isTerminalSuccess || apks.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "APK Artifacts",
                                icon = Icons.Rounded.Android,
                                trailing = {
                                    if (run.artifactId != null && downloadProgress == null) {
                                        OutlinedButton(onClick = { onDownloadApk(run.id) }) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (apks.isEmpty()) "Download & Extract" else "Re-download")
                                        }
                                    }
                                }
                            )
                        }

                        if (downloadProgress != null) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LinearProgressIndicator(
                                        progress = { downloadProgress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "Downloading ZIP & extracting APK(s) — ${(downloadProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }

                        if (apks.isEmpty() && run.status == BuildStatus.BUILD_SUCCESSFUL && downloadProgress == null) {
                            item {
                                Button(
                                    onClick = { onDownloadApk(run.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("detail_download_apk_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        run.artifactSizeBytes?.let {
                                            "Download & Extract APK (${formatFileSize(it)})"
                                        } ?: "Download & Extract APK"
                                    )
                                }
                            }
                        }

                        items(apks, key = { it.id }) { apk ->
                            ApkItemCard(
                                apk = apk,
                                onInstall = { onInstallApk(apk) },
                                onExportToDownloads = { onExportApk(apk) }
                            )
                        }
                    }

                    // Workflow Steps Breakdown
                    if (parsedSteps.isNotEmpty()) {
                        item {
                            SectionHeader(title = "Workflow Steps")
                        }
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    parsedSteps.forEach { step ->
                                        val isFailed = step.conclusion.equals("failure", ignoreCase = true)
                                        val isDone = step.conclusion.equals("success", ignoreCase = true)
                                        val isRunning = step.status.equals("in_progress", ignoreCase = true)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            when {
                                                isFailed -> Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "Failed",
                                                    tint = statusColors.failed,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                isDone -> Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = "Succeeded",
                                                    tint = statusColors.success,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                isRunning -> CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                else -> Icon(
                                                    Icons.Rounded.HourglassTop,
                                                    contentDescription = "Pending",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = "${step.number}. ${step.name}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isFailed) statusColors.failed else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Build Logs Section
                    item {
                        SectionHeader(
                            title = "Build Logs",
                            icon = Icons.Rounded.Terminal,
                            trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (!run.logExcerpt.isNullOrBlank()) {
                                        IconButton(
                                            onClick = {
                                                copyToClipboard(context, "Build Logs", run.logExcerpt)
                                            }
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy logs")
                                        }
                                    }
                                    IconButton(
                                        onClick = { onFetchLogs(run.id) },
                                        enabled = !isLoadingLogs,
                                        modifier = Modifier.testTag("refresh_logs_button")
                                    ) {
                                        if (isLoadingLogs) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh logs")
                                        }
                                    }
                                }
                            }
                        )
                    }

                    item {
                        LiquidGlassSegmentedTabs(
                            options = listOf(false, true),
                            selectedOption = errorsOnlyFilter,
                            labelFor = { errorsOnly -> if (errorsOnly) "Errors & Failures" else "Full Log" },
                            onSelect = { errorsOnlyFilter = it }
                        )
                    }

                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = when {
                                        isLoadingLogs && run.logExcerpt.isNullOrBlank() -> "Fetching logs from GitHub Actions..."
                                        displayedLogs.isBlank() && errorsOnlyFilter -> "No error lines matched in captured logs."
                                        displayedLogs.isBlank() -> "Logs are not available yet. Tap Refresh once the job finishes or starts."
                                        else -> displayedLogs
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
