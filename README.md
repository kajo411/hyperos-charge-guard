# HyperOS Charge Guard

Native Android battery monitoring app built with Kotlin and Jetpack Compose.

## Current implementation
- Native Kotlin + Jetpack Compose dashboard
- Adjustable alert threshold (default 90%)
- Foreground battery monitoring
- Notification when charging reaches the selected threshold
- No root permission, no `su` command, and no kernel/sysfs writes
- GitHub Actions debug APK build

## Important limitation
Standard Android APIs allow apps to read battery status, but do not provide ordinary third-party apps with permission to stop charging current at an arbitrary percentage. This no-root build therefore provides monitoring and alerts; the user must unplug the charger when notified.

A true automatic cutoff without root would require a supported official HyperOS/OEM API or a system-level charging protection feature. The app does not claim to provide automatic hardware cutoff.

## Build
`gradle assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

Target: Android / HyperOS. Device-level verification is still required for notification behavior and background execution.
