package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.BuildRunEntity
import com.example.data.local.BuildStatus

class BuildNotificationHelper(private val context: Context) {

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun notifyBuildResult(run: BuildRunEntity, apkCount: Int = 0) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureNotificationChannel()

        val title = when (run.status) {
            BuildStatus.APK_READY -> "APK Ready: ${run.repoFullName}"
            BuildStatus.BUILD_SUCCESSFUL -> "Build Succeeded: ${run.repoFullName}"
            BuildStatus.BUILD_FAILED -> "Build Failed: ${run.repoFullName}"
            else -> return
        }

        val shortSha = run.commitSha.take(7)
        val body = when (run.status) {
            BuildStatus.APK_READY -> {
                val apkLabel = if (apkCount > 1) "$apkCount APKs downloaded" else "APK downloaded"
                "Run #${run.runNumber} (${run.branch} @ $shortSha) — $apkLabel and ready to install."
            }
            BuildStatus.BUILD_SUCCESSFUL ->
                "Run #${run.runNumber} (${run.branch} @ $shortSha) completed. Artifact ready to download."
            BuildStatus.BUILD_FAILED ->
                run.errorMessage?.lineSequence()?.firstOrNull()
                    ?: "Run #${run.runNumber} (${run.branch} @ $shortSha) failed. Tap to view logs."
            else -> ""
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_BUILD_ID, run.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            run.id.toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(run.id.toInt(), notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "forgeapk_build_status"
        const val EXTRA_BUILD_ID = "extra_build_id"
    }
}
