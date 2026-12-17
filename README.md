# OFFCUT — Android video editor foundation

Native Android project (Kotlin + Jetpack Compose + Room + Media3 dependencies). Permanent application ID: **`com.offcut.editor`**. Do not change `applicationId`, `namespace`, or package without a deliberate app migration; increment `versionCode` for each published update.

## Current implementation

This repository contains a native Android application shell with a dark editor UI, persistent project index, media import through Android's document picker (persisted URI read permission), recent projects, project reopen/delete, and saved trim-range metadata. The editor's trim controls and project saving are wired to Room.

**Important scope / honesty:** This is not yet the complete editor described in the product brief. Actual video playback inside the preview, clip-level non-destructive timeline, functional audio/text/effect/AI/body-split tools, real export pipeline/progress/cancel, scene/audio analysis, and device testing are not implemented. The preview is currently a placeholder and Export reports this limitation rather than producing a false output. No APK is attached: the build environment had no Java/Android SDK/Gradle installed. Do not distribute this as a finished editor.

## Build

Install Android Studio (JDK 17 and Android SDK 35), open this project, allow Gradle sync, then run `:app:assembleDebug`. The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. Set up a signing configuration using a securely stored keystore for release builds; never commit a keystore or passwords. Keep an encrypted offline backup of the release keystore and record its alias/password in your organization's secret manager. Without the original release key, Android will reject updates over the installed app.

For each compatible release: keep `applicationId = "com.offcut.editor"` and the same release signing key; increase `versionCode`, update `versionName`, run tests, and sign the APK/AAB with the original key. Install an update normally over the existing app; never clear app data or uninstall during upgrades.

## Data preservation

Room stores the project index in the app-private database `offcut-projects.db`; original media is referenced by URI and is not copied into project storage yet. Granting persistable read access works for supported document providers. Android Auto Backup is enabled in the manifest. Database migrations must be explicit, tested, and non-destructive. The current schema is version 2. An explicit 1-to-2 Room migration adds saved brightness and horizontal/vertical scale endpoints for keyframes while retaining existing projects. No destructive fallback migration is configured. Add a Room migration for every future schema change, preserve the existing database and stable project/media references, and test upgrade-from-previous-version before release. The current implementation does not yet provide complete project asset bundling, integrity manifests, or crash-recovery snapshots.
