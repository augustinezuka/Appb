package com.example.data.remote

import com.example.data.local.KeystoreCredentialManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class GitHubApiClient(
    private val credentialManager: KeystoreCredentialManager,
    baseUrl: String = GITHUB_API_BASE_URL
) {

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
            .header("User-Agent", "ForgeAPK-Android")

        // Only attach GitHub API headers & token to GitHub API host (never leak token to S3/Azure redirects)
        if (original.url.host.equals("api.github.com", ignoreCase = true) ||
            original.url.host.equals("localhost", ignoreCase = true) ||
            original.url.host == "127.0.0.1"
        ) {
            builder
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
            val token = credentialManager.getToken()
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
        }
        chain.proceed(builder.build())
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .addInterceptor(loggingInterceptor)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val api: GitHubApiService = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GitHubApiService::class.java)

    fun parseErrorMessage(response: Response<*>): String {
        val code = response.code()
        val rawBody = runCatching { response.errorBody()?.string() }.getOrNull()
        val parsedMsg = if (!rawBody.isNullOrBlank()) {
            runCatching {
                moshi.adapter(GitHubApiErrorDto::class.java).fromJson(rawBody)?.message
            }.getOrNull()
        } else null

        val detail = parsedMsg ?: response.message().takeIf { it.isNotBlank() } ?: "Request failed"
        return when (code) {
            401 -> "GitHub authentication failed (401): $detail. Check your Personal Access Token."
            403 -> "Access denied or rate limit hit (403): $detail. Ensure token has 'repo' and 'workflow' scopes."
            404 -> "Resource not found (404): $detail."
            422 -> "GitHub rejected request (422): $detail."
            else -> "GitHub API error ($code): $detail"
        }
    }

    fun readTextBodySafely(body: ResponseBody?, maxChars: Int = 250_000): String {
        if (body == null) return ""
        return body.charStream().use { reader ->
            val buffer = CharArray(8192)
            val sb = StringBuilder()
            var read: Int
            while (reader.read(buffer).also { read = it } != -1 && sb.length < maxChars) {
                val toAppend = minOf(read, maxChars - sb.length)
                sb.append(buffer, 0, toAppend)
            }
            if (sb.length >= maxChars) {
                sb.append("\n... [Log truncated to last 250k chars] ...")
            }
            sb.toString()
        }
    }

    companion object {
        const val GITHUB_API_BASE_URL = "https://api.github.com/"
    }
}
