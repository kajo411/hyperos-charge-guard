# HyperOS Charge Guard

Native Android prototype for monitoring battery level and notifying the user at a configurable charge threshold.

## Current implementation
- Kotlin + Jetpack Compose dashboard
- Adjustable alert threshold (default 90%)
- Foreground battery monitoring service
- Notification when charging reaches 90%
- GitHub Actions debug APK build

## Important limitation
Android does not provide a public API for third-party apps to electrically stop charging. This first version is monitoring/notification only; it does not disconnect power. Actual cutoff requires a verified device- and firmware-specific privileged interface, supported system feature, or compatible root integration. The app deliberately does not write undocumented battery sysfs nodes.

## Build
`gradle assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

Target: Xiaomi HyperOS / Android. Hardware cutoff compatibility must be verified for each device and firmware before enabling a privileged controller.