# Noesis · Privacy Lens

An offline-first **Android Privacy & Device Inspection Console** built in Kotlin and Jetpack Compose. Inspired by hardware profilers like CPU-Z, Noesis inspects visible apps, runtime & special permissions, device security posture, and optional usage statistics using strictly public Android SDK APIs—and surfaces `Not exposed by Android` honestly wherever the OS restricts access.

![Noesis Privacy Lens Demo](docs/demo.gif)

---

## Core Design Guarantees

- **Offline by Manifest:** `android.permission.INTERNET` is intentionally absent from `AndroidManifest.xml`, enforced by the Android sandbox and verified by instrumentation tests.
- **Zero Fabricated Telemetry:** Never simulates hidden `/sys/.../cpufreq` frequencies, never fakes OS-private toggle states (`SensorPrivacyManager` hardware mute state or Hotspot/tethering), and clearly labels permission grants as static policy states (`Permission state ≠ live usage`).
- **Encrypted Local State:** Optional snapshot history and per-app audit notes are encrypted at rest in Room using Android Keystore AES-256-GCM (`CryptoManager`), failing closed (`IllegalStateException`) if Keystore encryption fails so unencrypted notes are never persisted silently. Backed by configurable retention (`Off`, `7d`, `30d`, `90d`, `Until deleted`), `android:allowBackup="false"`, and one-tap wipe.
- **Explicit Redacted Exports:** Preview before saving via Storage Access Framework (`ACTION_CREATE_DOCUMENT`) or sharing (`FileProvider`) in **JSON**, **Plain Text**, or **PDF** (`PdfDocument`) with independent toggles to redact package IDs, app names, and device identifiers.

## Features Overview

| Surface | What It Inspects | Public Android Sources |
|---|---|---|
| **Overview** | Interactive stat shortcuts (`Visible apps`, `Sensitive grants`, `Verified special`, `Needs review`), device privacy controls, expandable review checklist with Rule ID & Settings shortcuts | `PackageManager`, `SensorPrivacyManager`, `LocationManager`, `ConnectivityManager`, `Settings` |
| **Apps & App Detail** | Searchable & filterable inventory, LruCache app icons, single-inset detail tabs (`Identity`, `Permissions`, `Special Access`, `Activity`, `Review`) & encrypted notes | `PackageManager.getInstalledPackages`, `AccessibilityManager`, `DevicePolicyManager`, `PowerManager` |
| **Permissions Explorer** | 14 permission categories grouping requesting apps lazily by `Allowed`, `Denied`, and `Unknown` states with `QUERY_ALL_PACKAGES`, API 33+ descriptors & version caveats | `PermissionInfo`, `PackageInfo.requestedPermissionsFlags` |
| **Activity & Network** | Optional Usage Access screen-time & launch events (with duplicate-name package suffix disambiguation) + per-UID Wi-Fi/mobile byte totals (`0 B` vs. `Unavailable`) | `UsageStatsManager`, `NetworkStatsManager` |
| **Device & Security** | Build/security patch, SoC/ABIs, RAM/storage, display metrics, battery health, sensor list, Developer/ADB flags, active VPN transport | `Build`, `ActivityManager`, `StatFs`, `SensorManager`, `WindowManager` |
| **Settings & Exports** | Snapshot schedule & diffing, Keystore-encrypted retention, Light/Dark theme override, accessible redaction checkboxes, formatted doc sheets, JSON/TXT/PDF exports | `DataStore`, `Room`, `WorkManager`, `PdfDocument`, `FileProvider` |

## Prebuilt Release APKs

Signed, R8-minified, and resource-shrunk release builds for **v1.0.0** are included under `releases/`:

| Artifact | Package ID | Size | SHA-256 |
|---|---|---|---|
| [noesis-privacy-lens-v1.0.0-full-release.apk](releases/noesis-privacy-lens-v1.0.0-full-release.apk) | `com.noesis.privacylens.full` | `1,868,030` bytes (~`1.78 MiB`) | Verified in [SHA256SUMS.txt](releases/SHA256SUMS.txt) |
| [noesis-privacy-lens-v1.0.0-scoped-release.apk](releases/noesis-privacy-lens-v1.0.0-scoped-release.apk) | `com.noesis.privacylens` | `1,868,030` bytes (~`1.78 MiB`) | Verified in [SHA256SUMS.txt](releases/SHA256SUMS.txt) |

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
./gradlew :app:testFullDebugUnitTest :app:testScopedDebugUnitTest :app:lintFullDebug :app:assembleFullDebug :app:assembleScopedDebug :app:assembleFullDebugAndroidTest :app:assembleScopedDebugAndroidTest :app:assembleFullRelease :app:assembleScopedRelease

# Windows PowerShell
.\gradlew.bat :app:testFullDebugUnitTest :app:testScopedDebugUnitTest :app:lintFullDebug :app:assembleFullDebug :app:assembleScopedDebug :app:assembleFullDebugAndroidTest :app:assembleScopedDebugAndroidTest :app:assembleFullRelease :app:assembleScopedRelease
```

Outputs are generated under `app/build/outputs/apk/` (and prebuilt signed release APKs in `releases/`):
- `app/build/outputs/apk/full/debug/app-full-debug.apk`
- `app/build/outputs/apk/scoped/debug/app-scoped-debug.apk`
- `app/build/outputs/apk/full/release/app-full-release-unsigned.apk`
- `app/build/outputs/apk/scoped/release/app-scoped-release-unsigned.apk`
- `app/build/outputs/apk/androidTest/full/debug/app-full-debug-androidTest.apk`
- `app/build/outputs/apk/androidTest/scoped/debug/app-scoped-debug-androidTest.apk`

### 2. Install and run instrumentation tests on an ADB device

```bash
adb install -r app/build/outputs/apk/full/debug/app-full-debug.apk
adb install -r app/build/outputs/apk/androidTest/full/debug/app-full-debug-androidTest.apk
adb shell am instrument -w com.noesis.privacylens.full.test/androidx.test.runner.AndroidJUnitRunner

adb install -r app/build/outputs/apk/scoped/debug/app-scoped-debug.apk
adb install -r app/build/outputs/apk/androidTest/scoped/debug/app-scoped-debug-androidTest.apk
adb shell am instrument -w com.noesis.privacylens.test/androidx.test.runner.AndroidJUnitRunner
```

> Verified on a physical **Google Pixel 3a XL (Android 12, API 32)**: `12/12` JVM unit tests per variant, `19/19` instrumentation & Compose UI tests passing on both `fullDebug` and `scopedDebug`, `0` Lint issues, and `0` compiler warnings. Both R8-minified signed release APKs (`v1.0.0-full-release` and `v1.0.0-scoped-release`) were additionally verified on Pixel 3a XL (`368 ms` / `434 ms` cold starts, `14 ms` median frame time, `5.58%` jank, `~108.6 MiB` PSS, and `0` runtime crashes). Note: local Android 36 emulator (`ArcheionPixel`) encountered a host QEMU2 WHPX CPU-thread hang on boot, so runtime verification ran on physical hardware.

## Supported Android Versions

- **Minimum SDK:** Android 8.0 (`API 26`)
- **Compile / Target SDK:** Android 16 (`API 36`)
- **Version-Specific Handling:**
  - `API 28+`: Uses `PackageInfo.longVersionCode`, `LocationManager.isLocationEnabled`, and modern runtime protections.
  - `API 30+`: Enforces Android package visibility (`<queries>` vs `full` variant `QUERY_ALL_PACKAGES`), `InstallSourceInfo`, `WindowMetrics`, and `MANAGE_EXTERNAL_STORAGE` self-checks.
  - `API 31+`: Reads `Build.SOC_MANUFACTURER`/`SOC_MODEL`, checks `SensorPrivacyManager.supportsSensorToggle` (displaying state as private), and supports exact-alarm self checks.
  - `API 33+`: Maps `POST_NOTIFICATIONS` accurately (`UNSUPPORTED` notice on `API < 33`) and uses typed `PackageManager.PackageInfoFlags`.
  - `API 34+`: Uses `ContextCompat.registerReceiver(..., RECEIVER_EXPORTED)` for live package updates and reports `READ_MEDIA_VISUAL_USER_SELECTED` & `USE_FULL_SCREEN_INTENT` scopes.

## Permission & Special Access Rationale

| Declaration | Variant | Why Requested | Reversible / Optional |
|---|---|---|---|
| `INTERNET` | None (Omitted) | Guarantees zero outbound network connections at OS sandbox level | N/A |
| `ACCESS_NETWORK_STATE` | All | Inspects active network transport (`Wi-Fi`, `Cellular`, `VPN`), metered, and validated flags | Standard install-time state |
| `ACCESS_WIFI_STATE` | All | Reads Wi-Fi enabled state for Device & Controls cards | Standard install-time state |
| `BLUETOOTH` (`maxSdkVersion="30"`) | All | Reads Bluetooth power state on Android 8–10 (`API 26–30`) | Automatically capped at API 30 |
| `PACKAGE_USAGE_STATS` | All (Optional) | Enables `UsageStatsManager` screen-time stats & `NetworkStatsManager` per-UID byte totals | Optional; grant or revoke anytime in Usage Access Settings |
| `QUERY_ALL_PACKAGES` | `full` only | Audits all installed packages offline; omitted from `scoped` Play-compliant flavor | Use `scoped` APK for Play-scoped visibility |

## Troubleshooting

- **"Apps visible to Privacy Lens" shows fewer apps than expected:** You are running the `scoped` flavor, which only sees apps matched by `<queries>` (launchers, browsers, Accessibility/Notification services, dialers, SMS, camera). Install [noesis-privacy-lens-v1.0.0-full-release.apk](releases/noesis-privacy-lens-v1.0.0-full-release.apk) (or `app-full-debug.apk`) for full-device inspection.
- **Activity & Network screens ask for Usage Access:** Android restricts `UsageStatsManager` and `NetworkStatsManager` behind user-granted **Usage Access**. Tap **Open Usage Access Settings** and toggle Noesis on; returning automatically refreshes the app.
- **CPU core frequencies or Hotspot show "Not exposed by Android":** SELinux on Android 8+ commonly blocks `/sys/.../cpufreq`, and Android provides no public API to read Wi-Fi hotspot state for third-party apps. This is expected honest behavior—Noesis never fabricates missing telemetry.
- **System Privacy Dashboard vs. Local Snapshots:** Third-party apps cannot read Android's full Privacy Dashboard timeline. Use the button in **Activity → Snapshots** to open Android's native Privacy Dashboard, or capture opt-in **Privacy Lens snapshots** to diff permission changes locally.
- **Gradle `connectedAndroidTest` UTP reports 0 tests on Windows:** Install the debug and `androidTest` APKs directly with `adb install -r` and run `adb shell am instrument -w ...` as shown above.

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
