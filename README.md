# HyperOS Charge Guard

Native Android app for battery monitoring and an optional kernel-backed charge threshold.

## Current implementation
- Kotlin + Jetpack Compose dashboard
- Adjustable charge threshold (default 90%)
- Foreground battery monitoring and threshold notification
- Optional hardware charge-limit integration using the documented Linux `charge_control_end_threshold` ABI
- Root permission is requested by the system only when hardware cutoff is enabled
- Kernel value is read back after every write; a rejected/rounded value is rolled back
- GitHub Actions debug APK build

## Hardware cutoff compatibility
Hardware cutoff is conditional. The app checks only the standard path exposed by the kernel for the battery power supply. It does not guess vendor-specific paths or modify undocumented charging controls.

The POCO X8 Pro / `klee` firmware has not yet been verified to expose this control. If the node or root access is unavailable, the hardware switch stays off and the app remains in monitoring-only mode. A successful UI toggle is not enough: the app reports hardware cutoff active only after reading back the exact requested threshold from the kernel.

The setting may reset after a reboot; opening the app re-applies the saved limit if hardware cutoff was previously enabled. Disabling the feature attempts to restore the kernel value captured before activation.

## Build
`gradle assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

Target: Android / HyperOS. Device-level verification is still required before claiming support for a particular firmware.
