package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ApkFileEntity
import com.example.data.local.BuildStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalForgeStatusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

fun formatRelativeTime(timestampMillis: Long?): String {
    if (timestampMillis == null || timestampMillis <= 0L) return "Never"
    return DateUtils.getRelativeTimeSpanString(
        timestampMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS
    ).toString()
}

fun formatFullDateTime(timestampMillis: Long): String {
    val sdf = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault())
    return sdf.format(Date(timestampMillis))
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

@Composable
fun BuildStatusBadge(
    status: BuildStatus,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalForgeStatusColors.current
    val (bg, fg, icon) = when (status) {
        BuildStatus.QUEUED -> Triple(
            statusColors.queuedContainer,
            statusColors.onQueuedContainer,
            Icons.Rounded.HourglassTop
        )
        BuildStatus.RUNNING -> Triple(
            statusColors.runningContainer,
            statusColors.onRunningContainer,
            Icons.Rounded.PlayCircle
        )
        BuildStatus.UPLOADING_ARTIFACT -> Triple(
            statusColors.queuedContainer,
            statusColors.onQueuedContainer,
            Icons.Rounded.CloudUpload
        )
        BuildStatus.BUILD_SUCCESSFUL -> Triple(
            statusColors.successContainer,
            statusColors.onSuccessContainer,
            Icons.Rounded.CheckCircle
        )
        BuildStatus.APK_READY -> Triple(
            statusColors.successContainer,
            statusColors.onSuccessContainer,
            Icons.Rounded.Android
        )
        BuildStatus.BUILD_FAILED -> Triple(
            statusColors.failedContainer,
            statusColors.onFailedContainer,
            Icons.Rounded.Error
        )
    }

    val animatedBg by animateColorAsState(targetValue = bg, label = "statusBg")
    val animatedFg by animateColorAsState(targetValue = fg, label = "statusFg")

    Surface(
        modifier = modifier,
        color = animatedBg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, animatedFg.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (status.isActive) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = animatedFg
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = status.label,
                    tint = animatedFg,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium,
                color = animatedFg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun BuildPipelineStepper(
    status: BuildStatus,
    currentStepName: String?,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalForgeStatusColors.current
    val stages = listOf(
        "Queued",
        "Running",
        "Uploading",
        if (status == BuildStatus.BUILD_FAILED) "Failed" else "APK Ready"
    )
    val activeIndex = when (status) {
        BuildStatus.QUEUED -> 0
        BuildStatus.RUNNING -> 1
        BuildStatus.UPLOADING_ARTIFACT -> 2
        BuildStatus.BUILD_SUCCESSFUL -> 3
        BuildStatus.APK_READY -> 4
        BuildStatus.BUILD_FAILED -> 3
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            stages.forEachIndexed { index, label ->
                val isFailedNode = status == BuildStatus.BUILD_FAILED && index == 3
                val isCompleted = index < activeIndex && !isFailedNode
                val isCurrent = index == activeIndex && status.isActive

                val nodeColor = when {
                    isFailedNode -> statusColors.failed
                    isCompleted || (status == BuildStatus.APK_READY && index == 3) -> statusColors.success
                    isCurrent -> statusColors.running
                    status == BuildStatus.BUILD_SUCCESSFUL && index == 3 -> statusColors.success
                    else -> MaterialTheme.colorScheme.outlineVariant
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(nodeColor.copy(alpha = 0.16f))
                            .border(1.5.dp, nodeColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isFailedNode -> Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Failed",
                                tint = nodeColor,
                                modifier = Modifier.size(13.dp)
                            )
                            isCompleted || status == BuildStatus.APK_READY -> Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = label,
                                tint = nodeColor,
                                modifier = Modifier.size(13.dp)
                            )
                            isCurrent -> CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 1.8.dp,
                                color = nodeColor
                            )
                            else -> Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(nodeColor)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isFailedNode) statusColors.failed
                        else if (isCompleted || isCurrent || status == BuildStatus.APK_READY) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (!currentStepName.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Step: $currentStepName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CommitShaChip(
    sha: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shortSha = sha.take(7)
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { copyToClipboard(context, "Commit SHA", sha) },
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = shortSha,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Copy commit SHA",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
fun ErrorAlertBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalForgeStatusColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = statusColors.failedContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, statusColors.failed.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Error,
                contentDescription = "Error",
                tint = statusColors.failed,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = statusColors.onFailedContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    tint = statusColors.onFailedContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ApkItemCard(
    apk: ApkFileEntity,
    onInstall: () -> Unit,
    onExportToDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalForgeStatusColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, statusColors.success.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(statusColors.successContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = "Android APK",
                        tint = statusColors.success,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = apk.fileName,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${formatFileSize(apk.fileSizeBytes)} • ${apk.commitSha.take(7)} • ${formatFullDateTime(apk.buildDateMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onInstall,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("install_apk_button_${apk.id}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.InstallMobile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Install APK")
                }
                OutlinedButton(
                    onClick = onExportToDownloads,
                    modifier = Modifier.testTag("export_apk_button_${apk.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SaveAlt,
                        contentDescription = "Save APK to Downloads",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save")
                }
            }
        }
    }
}

@Composable
fun ExternalLinkIconButton(
    url: String,
    label: String = "Open on GitHub",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    FilledTonalButton(
        onClick = { openExternalUrl(context, url) },
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = label,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label)
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}
