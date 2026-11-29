package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.KeystoreCredentialManager
import com.example.data.remote.GitHubApiClient
import com.example.domain.ApkStorageManager
import com.example.domain.GitHubBuildRepository
import com.example.worker.BuildNotificationHelper
import com.example.worker.WorkScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val credentialManager = KeystoreCredentialManager(appContext)
    val appPreferences = AppPreferences(appContext)
    val database = AppDatabase.getInstance(appContext)
    val apiClient = GitHubApiClient(credentialManager)
    val apkStorageManager = ApkStorageManager(appContext)
    val notificationHelper = BuildNotificationHelper(appContext)
    val workScheduler = WorkScheduler(appContext)

    val repository = GitHubBuildRepository(
        apiClient = apiClient,
        credentialManager = credentialManager,
        repositoryDao = database.repositoryDao(),
        buildRunDao = database.buildRunDao(),
        apkFileDao = database.apkFileDao(),
        apkStorageManager = apkStorageManager,
        appPreferences = appPreferences,
        notificationHelper = notificationHelper
    )
}
