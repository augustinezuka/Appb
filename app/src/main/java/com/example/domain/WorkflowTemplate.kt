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
          set -euo pipefail
          PROJECT_DIR=""
          GRADLEW_PATH=""

          if [ -f "./gradlew" ]; then
            GRADLEW_PATH="./gradlew"
          else
            GRADLEW_PATH="${'$'}(find . -maxdepth 4 -type f -name "gradlew" ! -path "*/.git/*" | awk -F/ '{print NF, ${'$'}0}' | sort -n | head -n 1 | cut -d' ' -f2- || true)"
          fi

          if [ -n "${'$'}GRADLEW_PATH" ]; then
            PROJECT_DIR="${'$'}(cd "${'$'}(dirname "${'$'}GRADLEW_PATH")" && pwd)"
            echo "Found Gradle wrapper at: ${'$'}GRADLEW_PATH"
          else
            BUILD_MARKER="${'$'}(find . -maxdepth 4 -type f \( -name "settings.gradle.kts" -o -name "settings.gradle" -o -name "build.gradle.kts" -o -name "build.gradle" \) ! -path "*/.git/*" ! -path "*/buildSrc/*" | awk -F/ '{print NF, ${'$'}0}' | sort -n | head -n 1 | cut -d' ' -f2- || true)"
            if [ -z "${'$'}BUILD_MARKER" ]; then
              echo "::error::No Gradle wrapper (gradlew) or Gradle project files (settings.gradle / build.gradle) found in repository."
              exit 1
            fi
            PROJECT_DIR="${'$'}(cd "${'$'}(dirname "${'$'}BUILD_MARKER")" && pwd)"
            echo "::notice::Gradle wrapper (./gradlew) was not found; bootstrapping wrapper in ${'$'}PROJECT_DIR"
          fi

          cd "${'$'}PROJECT_DIR"
          echo "PROJECT_DIR=${'$'}PROJECT_DIR" >> "${'$'}GITHUB_ENV"

          if [ ! -f "./gradlew" ] || [ ! -f "gradle/wrapper/gradle-wrapper.jar" ]; then
            DIST_URL=""
            TARGET_VER=""
            if [ -f "gradle/wrapper/gradle-wrapper.properties" ]; then
              DIST_URL="${'$'}(grep -E '^distributionUrl=' gradle/wrapper/gradle-wrapper.properties | head -n 1 | cut -d= -f2- | sed 's/\\:/:/g; s/\r${'$'}//' || true)"
              TARGET_VER="${'$'}(echo "${'$'}DIST_URL" | grep -oE 'gradle-[0-9]+(\.[0-9]+)*' | head -n 1 | sed 's/^gradle-//' || true)"
            fi
            TARGET_VER="${'$'}{TARGET_VER:-8.13}"
            DIST_URL="${'$'}{DIST_URL:-https://services.gradle.org/distributions/gradle-${'$'}{TARGET_VER}-bin.zip}"
            echo "Bootstrapping Gradle wrapper (version ${'$'}TARGET_VER)..."

            TMP_WRAPPER_DIR="${'$'}(mktemp -d)"
            TMP_DIST_DIR="${'$'}(mktemp -d)"
            if curl -fsSL "${'$'}DIST_URL" -o "${'$'}TMP_DIST_DIR/gradle.zip" && unzip -q "${'$'}TMP_DIST_DIR/gradle.zip" -d "${'$'}TMP_DIST_DIR"; then
              GRADLE_BIN="${'$'}(find "${'$'}TMP_DIST_DIR" -maxdepth 3 -type f -name gradle | head -n 1)"
              (cd "${'$'}TMP_WRAPPER_DIR" && "${'$'}GRADLE_BIN" wrapper --gradle-version "${'$'}TARGET_VER" --no-daemon)
            elif command -v gradle >/dev/null 2>&1; then
              (cd "${'$'}TMP_WRAPPER_DIR" && gradle wrapper --gradle-version "${'$'}TARGET_VER" --no-daemon)
            else
              echo "::error::Unable to bootstrap Gradle wrapper for version ${'$'}TARGET_VER."
              rm -rf "${'$'}TMP_WRAPPER_DIR" "${'$'}TMP_DIST_DIR"
              exit 1
            fi

            mkdir -p gradle/wrapper
            if [ ! -f "./gradlew" ]; then
              cp "${'$'}TMP_WRAPPER_DIR/gradlew" ./gradlew
            fi
            if [ ! -f "gradle/wrapper/gradle-wrapper.jar" ]; then
              cp "${'$'}TMP_WRAPPER_DIR/gradle/wrapper/gradle-wrapper.jar" gradle/wrapper/gradle-wrapper.jar
            fi
            if [ ! -f "gradle/wrapper/gradle-wrapper.properties" ]; then
              cp "${'$'}TMP_WRAPPER_DIR/gradle/wrapper/gradle-wrapper.properties" gradle/wrapper/gradle-wrapper.properties
            fi
            rm -rf "${'$'}TMP_WRAPPER_DIR" "${'$'}TMP_DIST_DIR"
          fi

          sed -i 's/\r${'$'}//' ./gradlew
          chmod +x ./gradlew

      - name: Prepare debug keystore
        working-directory: ${'$'}{{ env.PROJECT_DIR }}
        shell: bash
        run: |
          set -euo pipefail
          while IFS= read -r -d '' b64_file; do
            target_keystore="${'$'}{b64_file%.base64}"
            if [ ! -f "${'$'}target_keystore" ]; then
              echo "Decoding keystore from ${'$'}b64_file to ${'$'}target_keystore"
              tr -d '\r\n ' < "${'$'}b64_file" | base64 -d > "${'$'}target_keystore"
            fi
          done < <(find . -maxdepth 3 -type f -name "*.keystore.base64" -print0)

          if [ ! -f "./debug.keystore" ] && grep -rnq "debug\.keystore" . --include="*.gradle*" 2>/dev/null; then
            echo "Generating fallback Android debug.keystore for debug signing..."
            keytool -genkeypair -noprompt \
              -keystore ./debug.keystore \
              -storepass android \
              -alias androiddebugkey \
              -keypass android \
              -keyalg RSA \
              -keysize 2048 \
              -validity 10000 \
              -dname "CN=Android Debug,O=Android,C=US"
          fi

      - name: Build Debug APK
        working-directory: ${'$'}{{ env.PROJECT_DIR }}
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
