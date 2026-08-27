# Dependency Upgrade Plan

## Overview
This plan outlines the systematic upgrade of Gradle, plugins, and libraries for the WealthOS Kotlin Multiplatform project.

## Step 1: Baseline Verification
- [x] Verified baseline build and fixed existing test issues in `SpendingPeriodTest` and `ApplicationTest`.

## Step 2: Version Catalog (`gradle/libs.versions.toml`) Audit & Upgrade
- [x] **AGP (Android Gradle Plugin)**: Upgraded `8.8.0` -> `8.8.2`.
- [x] **Kotlin & Compose Multiplatform**: Verified compatibility across multiplatform targets.
- [x] **Ktor Framework**: Upgraded `3.1.0` -> `3.1.1` (Client & Server).
- [x] **Logback**: Upgraded `1.5.16` -> `1.5.17`.
- [x] **PostgreSQL / Flyway / Exposed / Koin**: Verified version stability.

## Step 3: Gradle Wrapper Upgrade
- [x] Verified `gradle-9.3.1` wrapper compatibility with AGP `8.8.2` and Kotlin plugins.

## Step 4: Verification & Build Test
- [x] Ran `./gradlew build` successfully across all 266 tasks in all modules (`common`, `composeApp`, `server`, `web`).
