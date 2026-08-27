# Android App Target for WealthOS

This document details the configuration and design of the Android native application target for WealthOS.

## Architecture & Code Reuse

Because WealthOS is built on top of **Kotlin Multiplatform (KMP)** and **Compose Multiplatform**, we reuse **100%** of the shared code across Android, Web, and macOS targets:
* **Business Logic & ViewModels:** Contained in the `:common` module, using shared `Ktor Client` for networking and `Koin` for dependency injection.
* **UI Components:** Contained in `composeApp/src/commonMain`, utilizing Compose Material 3 components.

---

## Android Specific Features

### 1. Cleartext Traffic for Local Debugging
During development, the Android Emulator connects to the local backend on the host machine using `http://10.0.2.2:8080`.
To allow non-HTTPS traffic for development:
* Enforced `android:usesCleartextTraffic="true"` in `AndroidManifest.xml`.
* For production builds, the app connects securely via Cloudflare Tunnel HTTPS endpoints.

### 2. Network Connectivity & Permissions
To ensure network access, the manifest defines:
* `<uses-permission android:name="android.permission.INTERNET" />`

### 3. Application Branding & Launcher Icon
The Android target uses an adaptive purple-themed app icon to match the desktop and web design language:
* **Background:** Solid purple color resource.
* **Foreground:** Vector shape of the WealthOS "Wo" emblem.
* Optimized for modern launcher grids across all Android OEM versions.

---

## Technical Configuration

### Dependencies (`composeApp/build.gradle.kts`)
* `implementation(libs.androidx.activity.compose)` provides Compose activity hosting.
* `implementation(libs.ktor.client.okhttp)` provides the OkHttp-backed HTTP engine for Ktor.

---

## Verification & Commands

### 1. Build Debug APK
Compiles the debug application:
```bash
./gradlew :composeApp:assembleDebug
```

### 2. Run / Install on Device or Emulator
Deploys the application to the active device/emulator:
```bash
./gradlew :composeApp:installDebug
```

### 3. Running Unit Tests
Runs targeted androidMain tests:
```bash
./gradlew :composeApp:testDebugUnitTest
```
