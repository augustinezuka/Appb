package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ApkFileEntity
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.navigation.ForgeApkNavShell
import com.example.ui.theme.ForgeApkTheme
import com.example.worker.BuildNotificationHelper

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as ForgeApkApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialBuildId = intent?.getLongExtra(BuildNotificationHelper.EXTRA_BUILD_ID, -1L)
            ?.takeIf { it > 0L }
        val apkStorageManager = (application as ForgeApkApp).container.apkStorageManager

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            var pendingPermissionApk by remember { mutableStateOf<ApkFileEntity?>(null) }

            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        is UiEvent.Message -> {
                            snackbarHostState.showSnackbar(event.text)
                        }
                        is UiEvent.LaunchInstallApk -> {
                            runCatching {
                                startActivity(apkStorageManager.createInstallIntent(event.apk))
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(
                                    err.localizedMessage ?: "Unable to open Android Package Installer."
                                )
                            }
                        }
                        is UiEvent.RequestUnknownSources -> {
                            pendingPermissionApk = event.apk
                        }
                    }
                }
            }

            ForgeApkTheme(themeMode = uiState.settings.themeMode) {
                ForgeApkNavShell(
                    viewModel = viewModel,
                    uiState = uiState,
                    snackbarHostState = snackbarHostState,
                    initialBuildId = initialBuildId,
                    onInstallApk = viewModel::requestInstallApk
                )

                pendingPermissionApk?.let { apk ->
                    AlertDialog(
                        onDismissRequest = { pendingPermissionApk = null },
                        title = { Text("Allow APK Installation") },
                        text = {
                            Text(
                                "To install ${apk.fileName}, enable \"Install unknown apps\" for ForgeAPK in Android Settings, then tap Install APK again."
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    pendingPermissionApk = null
                                    startActivity(apkStorageManager.createUnknownSourcesSettingsIntent())
                                }
                            ) {
                                Text("Open Settings")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingPermissionApk = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }
    }
}
