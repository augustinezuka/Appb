package com.example.domain

import android.util.Base64
import java.nio.charset.StandardCharsets

object WorkflowTemplate {

    fun generateYaml(
        branch: String,
        autoBuildOnPush: Boolean,
        javaVersion: String = "21"
    ): String {
        val safeBranch = branch.ifBlank { "main" }
        val safeJava = if (javaVersion == "17") "17" else "21"
        val pushSection = if (autoBuildOnPush) {
            """
  push:
    branches:
      - "$safeBranch""""
        } else {
            ""
        }

        return """
name: Build Debug APK

on:$pushSection
  workflow_dispatch:
    inputs:
      target_branch:
        description: 'Branch or ref metadata for manual trigger'
        required: false
        default: '$safeBranch'

concurrency:
  group: build-debug-apk-${'$'}{{ github.ref }}
  cancel-in-progress: false

jobs:
  build-debug-apk:
    name: Assemble & Upload Debug APK
    runs-on: ubuntu-latest

    steps:
      - name: Check out repository
        uses: actions/checkout@v4

      - name: Set up JDK $safeJava
        uses: actions/setup-java@v5
        with:
          distribution: 'temurin'
          java-version: '$safeJava'

      - name: Setup Android SDK
        shell: bash
        run: |
          set -euo pipefail
          SDK_ROOT="${'$'}{ANDROID_HOME:-${'$'}{ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
          if [ ! -d "${'$'}SDK_ROOT" ]; then
            echo "::error::Android SDK directory not found at ${'$'}SDK_ROOT"
            exit 1
          fi
          echo "ANDROID_HOME=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          echo "ANDROID_SDK_ROOT=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"

          SDKMANAGER=""
          if [ -x "${'$'}SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" ]; then
            SDKMANAGER="${'$'}SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
          else
            SDKMANAGER="${'$'}(find "${'$'}SDK_ROOT/cmdline-tools" -type f -name sdkmanager 2>/dev/null | head -n 1 || true)"
          fi

          if [ -n "${'$'}SDKMANAGER" ]; then
            echo "Using sdkmanager: ${'$'}SDKMANAGER"
            printf 'y\n%.0s' {1..200} | "${'$'}SDKMANAGER" --sdk_root="${'$'}SDK_ROOT" --licenses >/dev/null
            if [ ! -d "${'$'}SDK_ROOT/platform-tools" ]; then
              "${'$'}SDKMANAGER" --sdk_root="${'$'}SDK_ROOT" "platform-tools"
            fi
          elif [ ! -d "${'$'}SDK_ROOT/licenses" ]; then
            echo "::error::sdkmanager not found and Android SDK licenses are missing."
            exit 1
          fi

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4

      - name: Verify and prepare Gradle wrapper
        shell: bash
        run: |
          if [ ! -f "./gradlew" ]; then
            echo "::error::Gradle wrapper (./gradlew) not found at repository root."
            exit 1
          fi
          sed -i 's/\r$//' ./gradlew
          chmod +x ./gradlew

      - name: Build Debug APK
        run: ./gradlew assembleDebug --no-daemon --stacktrace

      - name: Locate generated Debug APKs
        id: locate_apks
        shell: bash
        run: |
          set -euo pipefail
          rm -rf build_apks_output
          mkdir -p build_apks_output

          mapfile -t APK_FILES < <(find . -type f -path "*/build/outputs/apk/*" -name "*.apk" ! -name "*unsigned*" ! -path "./build_apks_output/*")
          if [ ${'$'}{#APK_FILES[@]} -eq 0 ]; then
            mapfile -t APK_FILES < <(find . -type f -path "*/build/outputs/apk/*" -name "*.apk" ! -path "./build_apks_output/*")
          fi

          if [ ${'$'}{#APK_FILES[@]} -eq 0 ]; then
            echo "::error::Compilation completed but no APK files were generated under */build/outputs/apk/."
            exit 1
          fi

          echo "Located ${'$'}{#APK_FILES[@]} Debug APK file(s):"
          for apk in "${'$'}{APK_FILES[@]}"; do
            echo " - ${'$'}apk"
            base_name="${'$'}(basename "${'$'}apk")"
            module_prefix="${'$'}(dirname "${'$'}apk" | sed 's|^\./||; s|/build/outputs/apk.*||; s|/|_|g')"
            dest_name="${'$'}base_name"
            if [ -e "build_apks_output/${'$'}dest_name" ] && [ -n "${'$'}module_prefix" ] && [ "${'$'}module_prefix" != "." ]; then
              dest_name="${'$'}{module_prefix}_${'$'}{base_name}"
            fi
            cp "${'$'}apk" "build_apks_output/${'$'}dest_name"
          done

      - name: Upload Debug APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: debug-apk
          path: build_apks_output/*.apk
          if-no-files-found: error
          retention-days: 30
""".trimStart()
    }

    fun encodeBase64(content: String): String {
        return Base64.encodeToString(content.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
    }
}
