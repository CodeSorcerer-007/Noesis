# Noesis · Privacy Lens

An offline-first **Android Privacy & Device Inspection Console** built in Kotlin and Jetpack Compose. Inspired by hardware profilers like CPU-Z, Noesis inspects visible apps, runtime & special permissions, device security posture, and optional usage statistics using strictly public Android SDK APIs—and surfaces `Not exposed by Android` honestly wherever the OS restricts access.

![Noesis Privacy Lens Demo](docs/demo.gif)

---

## Core Design Guarantees

- **Offline by Manifest:** `android.permission.INTERNET` is intentionally absent from `AndroidManifest.xml`, enforced by the Android sandbox and verified by instrumentation tests.
- **Zero Fabricated Telemetry:** Never simulates hidden `/sys/.../cpufreq` frequencies, never fakes OS-private toggle states (`SensorPrivacyManager` hardware mute state or Hotspot/tethering), and clearly labels permission grants as static policy states (`Permission state ≠ live usage`).
- **Encrypted Local State:** Optional snapshot history and per-app audit notes are encrypted at rest in Room using Android Keystore AES-256-GCM (`CryptoManager`) with configurable retention (`Off`, `7d`, `30d`, `90d`, `Until deleted`), `android:allowBackup="false"`, and one-tap wipe.
- **Explicit Redacted Exports:** Preview before saving via Storage Access Framework (`ACTION_CREATE_DOCUMENT`) or sharing (`FileProvider`) in **JSON**, **Plain Text**, or **PDF** (`PdfDocument`) with independent toggles to redact package IDs, app names, and device identifiers.

## Features Overview

| Surface | What It Inspects | Public Android Sources |
|---|---|---|
| **Overview** | Visible app summary, sensitive grants, verified special access, items needing review, device privacy controls, quick shortcuts | `PackageManager`, `SensorPrivacyManager`, `LocationManager`, `ConnectivityManager`, `Settings` |
| **Apps & App Detail** | Searchable & filterable inventory, interactive Privacy Review Engine (`NEEDS_REVIEW`, `LOOKS_OKAY`, `NOT_CHECKED`) with Rule ID & Android Settings deep links | `PackageManager.getInstalledPackages`, `AccessibilityManager`, `DevicePolicyManager`, `PowerManager` |
| **Permissions Explorer** | 14 permission categories grouping requesting apps by `Allowed`, `Denied`, and `Unknown` states with Android version caveats | `PermissionInfo`, `PackageInfo.requestedPermissionsFlags` |
| **Activity & Network** | Optional Usage Access screen-time & launch events + per-UID Wi-Fi/mobile byte totals (never intercepts packets or inspects URLs) | `UsageStatsManager`, `NetworkStatsManager` |
| **Device & Security** | Build/security patch, SoC/ABIs, RAM/storage, display metrics, battery health, sensor list, Developer/ADB flags, active VPN transport | `Build`, `ActivityManager`, `StatFs`, `SensorManager`, `WindowManager` |
| **Settings & Exports** | Snapshot schedule & diffing, Keystore-encrypted retention, Light/Dark theme override, usage-access status, redacted JSON/TXT/PDF exports | `DataStore`, `Room`, `WorkManager`, `PdfDocument`, `FileProvider` |

## Build Variants

Noesis defines two product flavors on the `visibility` dimension (`app/build.gradle.kts`):

| Variant | Application ID | Package Visibility Scope |
|---|---|---|
| `scoped` | `com.noesis.privacylens` | Uses targeted `<queries>` declarations (launcher apps, browsers, Accessibility/Notification services, dialers, SMS, camera) suitable for Google Play visibility rules. |
| `full` | `com.noesis.privacylens.full` | Adds `QUERY_ALL_PACKAGES` for complete device-wide package auditing when sideloaded or distributed under eligible device-security policy. |

## Tech Stack

- **Language & Build:** Kotlin `2.3.20`, AGP `9.0.1`, Gradle, KSP `2.3.12` (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`)
- **UI:** Jetpack Compose (`2026.03.01` BOM), Material 3, Material 3 Adaptive Navigation Suite (`NavigationBar` / `NavigationRail`), Type-safe Navigation Compose (`2.8.5`)
- **Architecture & Persistence:** Clean Architecture + Unidirectional MVVM inside `:app`, Hilt (`2.59.2`), Room (`2.7.1`) + Android Keystore AES-256-GCM, Preferences DataStore (`1.1.3`), WorkManager (`2.10.1`), Kotlinx Serialization (`1.8.0`)

## Build & Verification

### 1. Run JVM unit tests, Android Lint, and build APKs

```bash
# Linux / macOS
./gradlew :app:testFullDebugUnitTest :app:testScopedDebugUnitTest :app:lintFullDebug :app:assembleFullDebug :app:assembleScopedDebug :app:assembleFullRelease

# Windows PowerShell
.\gradlew.bat :app:testFullDebugUnitTest :app:testScopedDebugUnitTest :app:lintFullDebug :app:assembleFullDebug :app:assembleScopedDebug :app:assembleFullRelease
```

Outputs are generated under `app/build/outputs/apk/` (e.g. `full/debug/app-full-debug.apk`, `scoped/debug/app-scoped-debug.apk`, `full/release/app-full-release-unsigned.apk`).

### 2. Install and run instrumentation tests on an ADB device

```bash
adb install -r app/build/outputs/apk/full/debug/app-full-debug.apk
adb install -r app/build/outputs/apk/full/androidTest/debug/app-full-debug-androidTest.apk
adb shell am instrument -w com.noesis.privacylens.full.test/androidx.test.runner.AndroidJUnitRunner
```

> Tested on a physical **Google Pixel 3a XL (Android 12, API 32)** in both Light and Dark themes (`9/9` instrumentation & Compose UI tests passing; `0` Lint errors).

## Project Structure

```text
app/src/main/java/com/noesis/privacylens/
 ├── domain/       # Pure Kotlin immutable models, catalog, review engine, matrix builder & formatters
 ├── data/         # Platform data sources, Keystore crypto, Room database, DataStore, SAF/PDF exporters
 ├── di/           # Hilt dependency injection bindings
 ├── worker/       # Opt-in WorkManager 24h snapshot job
 └── ui/           # Compose theme, reusable components, Navigation Compose & 7 feature screens
```

## Documentation

- [Android Capability Matrix](docs/CAPABILITY_MATRIX.md) — Exact API mapping and fallback behavior for every metric and control
- [Known Limitations](docs/KNOWN_LIMITATIONS.md) — Plain-language guide to Android privacy sandboxes and permission boundaries
- [Security & Threat Model](docs/THREAT_MODEL.md) — Data-at-rest encryption, backup exclusions, redaction, and offline guarantees
- [Architecture](docs/ARCHITECTURE.md) — Layer boundaries and flavor details
- [Original Specification](PRIVACY_LENS_ANDROID_APP_PROMPT.md) — Full product & engineering prompt
