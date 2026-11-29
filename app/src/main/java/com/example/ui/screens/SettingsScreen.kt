package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.local.ThemeMode
import com.example.domain.WorkflowTemplate
import com.example.ui.MainUiState
import com.example.ui.components.ErrorAlertBanner
import com.example.ui.components.LiquidGlassSegmentedTabs
import com.example.ui.components.SectionHeader
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalForgeStatusColors

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onAuthenticateToken: (String) -> Unit,
    onSignOut: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAutoBuildsGlobal: (Boolean) -> Unit,
    onSetBackgroundSync: (Boolean) -> Unit,
    onSetAutoDownloadApks: (Boolean) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onTriggerSyncNow: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusColors = LocalForgeStatusColors.current
    var tokenInput by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetNotificationsEnabled(granted)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "GitHub authentication, automation, and build notifications",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

            // GitHub Authentication Section
            item {
                SectionHeader(title = "GitHub Authentication", icon = Icons.Rounded.Key)
            }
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
                        val user = uiState.user
                        if (uiState.hasToken && user != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!user.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = user.avatarUrl,
                                        contentDescription = "GitHub profile avatar",
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.name?.takeIf { it.isNotBlank() } ?: "@${user.login}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "@${user.login} • Scopes: ${user.scopes?.ifBlank { "fine-grained" } ?: "fine-grained"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = statusColors.successContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Security,
                                        contentDescription = null,
                                        tint = statusColors.success,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Token encrypted with Android Keystore (AES-256-GCM)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = statusColors.onSuccessContainer
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sign_out_github_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Disconnect GitHub Account")
                            }
                        } else {
                            Text(
                                text = "Authenticate with a GitHub Personal Access Token (PAT) having 'repo' and 'workflow' scopes to access private repos, commit workflows, trigger builds, and download APK artifacts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                label = { Text("GitHub Personal Access Token") },
                                placeholder = { Text("ghp_... or github_pat_...") },
                                singleLine = true,
                                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showToken = !showToken }) {
                                        Icon(
                                            imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showToken) "Hide token" else "Show token"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("github_token_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        openExternalUrl(
                                            context,
                                            "https://github.com/settings/tokens/new?scopes=repo,workflow&description=ForgeAPK"
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Token")
                                }
                                Button(
                                    onClick = {
                                        onAuthenticateToken(tokenInput)
                                        tokenInput = ""
                                    },
                                    enabled = tokenInput.isNotBlank() && !uiState.isAuthenticating,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("connect_github_button")
                                ) {
                                    if (uiState.isAuthenticating) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Connect")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Automation & Background Sync
            item {
                SectionHeader(title = "Automatic Builds & Sync", icon = Icons.Rounded.AutoMode)
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SettingsSwitchRow(
                            title = "Automatic Builds",
                            subtitle = "Enable push-triggered & commit-detected builds across enabled repositories",
                            checked = uiState.settings.autoBuildsGlobalEnabled,
                            onCheckedChange = onSetAutoBuildsGlobal,
                            tag = "settings_auto_builds_switch"
                        )
                        SettingsSwitchRow(
                            title = "Background Synchronization",
                            subtitle = "Periodic WorkManager sync every 15m (last synced: ${formatRelativeTime(uiState.settings.lastSyncTimestamp)})",
                            checked = uiState.settings.backgroundSyncEnabled,
                            onCheckedChange = onSetBackgroundSync,
                            tag = "settings_bg_sync_switch"
                        )
                        SettingsSwitchRow(
                            title = "Auto-Download APKs",
                            subtitle = "Automatically download & extract APK artifacts when a build succeeds",
                            checked = uiState.settings.autoDownloadApks,
                            onCheckedChange = onSetAutoDownloadApks,
                            tag = "settings_auto_download_switch"
                        )
                        OutlinedButton(
                            onClick = onTriggerSyncNow,
                            enabled = !uiState.isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_sync_now_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (uiState.isSyncing) "Syncing..." else "Sync All Repositories Now")
                        }
                    }
                }
            }

            // Notifications & Appearance
            item {
                SectionHeader(title = "Notifications & Theme", icon = Icons.Rounded.Notifications)
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SettingsSwitchRow(
                            title = "Build Completion Notifications",
                            subtitle = "Notify when Debug APKs finish building, are ready to install, or fail",
                            checked = uiState.settings.notificationsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onSetNotificationsEnabled(true)
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onSetNotificationsEnabled(enable)
                                }
                            },
                            tag = "settings_notifications_switch"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DarkMode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Appearance", style = MaterialTheme.typography.titleSmall)
                            }
                            LiquidGlassSegmentedTabs(
                                options = ThemeMode.entries,
                                selectedOption = uiState.settings.themeMode,
                                labelFor = { it.label },
                                onSelect = onSetThemeMode,
                                testTagFor = { "theme_chip_${it.name.lowercase()}" }
                            )
                        }
                    }
                }
            }

            // Workflow Template Reference
            item {
                OutlinedButton(
                    onClick = { showTemplateDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Inspect .github/workflows/build-debug-apk.yml Template")
                }
            }
        }
    }

    if (showTemplateDialog) {
        val sampleYaml = remember {
            WorkflowTemplate.generateYaml(branch = "main", autoBuildOnPush = true, javaVersion = "21")
        }
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            title = { Text(".github/workflows/build-debug-apk.yml") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = sampleYaml,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showTemplateDialog = false }) {
                    Text("Close")
                }
            },
            dismissButton = {
                TextButton(onClick = { copyToClipboard(context, "Workflow YAML", sampleYaml) }) {
                    Text("Copy YAML")
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
