# HyperOS Charge Guard

Native Android battery monitoring app built with Kotlin and Jetpack Compose.

## Current implementation
- Native Kotlin + Jetpack Compose dashboard
- Adjustable alert threshold (default 90%)
- Foreground battery monitoring
- Notification when charging reaches the selected threshold
- No root permission, no `su` command, and no kernel/sysfs writes
- GitHub Actions debug APK build

## Automatic cutoff compatibility

The 90% slider in this build is an **alert threshold**, not a hardware charge limit.

Research against the open-source Amply OEM adapter shows:
- Xiaomi / Redmi / POCO on HyperOS 2 exposes an Intelligent Charging mode, but that is adaptive and does not provide a selectable 90% cap.
- A qualified HyperOS 3 implementation exposes Battery Protection as a fixed 80% cap, not an arbitrary percentage. Its currently documented device qualification is model-specific; it must not be assumed to work on POCO X8 Pro.
- Shizuku is a non-root authorization mechanism, but it does not create a 90% control when the firmware only exposes a fixed 80% mode.

Therefore this app does **not** claim that Shizuku or a settings write can turn the POCO X8 Pro's 80% protection into 90%. No undocumented setting keys are guessed or written. Automatic 90% cutoff can only be added after the exact POCO X8 Pro firmware exposes a supported setting and its hardware behavior is verified.

## Current no-root behavior

Standard Android APIs allow apps to read battery status, but do not provide ordinary third-party apps with permission to stop charging current at an arbitrary percentage. This build therefore monitors the battery and alerts at the selected threshold; the user must unplug the charger when notified.

A true automatic cutoff without root requires a supported official HyperOS/OEM control or an independently verified system-level charging protection feature.

## Build
`gradle assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

Target: Android / HyperOS. Device-level verification is still required for notification behavior and background execution.
