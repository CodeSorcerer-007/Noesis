# Android Capability Matrix (Noesis · Privacy Lens)

Every metric and control in Noesis is mapped to documented public Android SDK APIs. Unavailable or OS-restricted capabilities are surfaced honestly in the UI rather than fabricated.

| Feature / Metric | Public Android API / Setting | Min API & OEM Variance | Access Required | Freshness / Type | Ordinary Device Support | UI Behavior When Unavailable |
|---|---|---|---|---|---|---|
| Device model, brand, codename, build, security patch | `android.os.Build.*`, `Build.VERSION.*` | API 26+ (security patch API 23+) | None | Static | Supported | Shows `Not exposed` |
| SoC manufacturer & model | `Build.SOC_MANUFACTURER`, `Build.SOC_MODEL` | API 31+ (Android 12+) | None | Static | Device / API dependent | Shows `Requires Android 12+` or `Not exposed by Android` |
| CPU core count & ABIs | `Runtime.availableProcessors()`, `Build.SUPPORTED_ABIS` | API 26+ | None | Static | Supported | — |
| Per-core CPU frequency | `/sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq` | Often blocked by SELinux on Android 8+ | None | Live | Device / API dependent | Shows `Not exposed by Android` (never simulated) |
| RAM & internal storage | `ActivityManager.getMemoryInfo`, `StatFs(/data)` | API 26+ | None | Live / Aggregate | Supported | Shows `Unavailable` |
| Display metrics & refresh rate | `WindowManager.currentWindowMetrics`, `DisplayManager` | API 30+ / 26+ fallback | None | Live | Supported | Falls back to `DisplayMetrics` |
| Battery level, status, health, temp, voltage | `Intent.ACTION_BATTERY_CHANGED` | API 26+ | None | Live | Supported | Shows `Unknown` / `Not exposed` |
| Hardware & virtual sensors | `SensorManager.getSensorList(TYPE_ALL)` | API 26+ | None | Static | Supported | Clearly labeled `Installed (not live usage)` |
| Camera / Mic privacy toggles | `SensorPrivacyManager.supportsSensorToggle` | API 31+ (toggle On/Off state is `@SystemApi` / OS-private) | None | Static | Device / API dependent | Shows `Supported (state private)` + Settings shortcut |
| Location services | `LocationManager.isLocationEnabled` (API 28+) / `Settings.Secure` | API 26+ | None | Live | Supported | Shows `Unknown` + Location Settings |
| Wi-Fi / Bluetooth / NFC / Airplane / Battery Saver / Data Saver | `WifiManager`, `BluetoothManager`, `NfcAdapter`, `Settings.Global`, `PowerManager`, `ConnectivityManager` | API 26+; NFC absent on some devices | `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `BLUETOOTH` (≤30) | Live | Supported / Device dependent | Shows `Not supported` or `Unknown` |
| Active VPN transport | `NetworkCapabilities.hasTransport(TRANSPORT_VPN)` | API 26+ | `ACCESS_NETWORK_STATE` | Live | Supported | Reports active transport only; never inspects tunnel internals |
| Hotspot / tethering state | No public third-party read API | All APIs (`isWifiApEnabled` is `@SystemApi`) | — | Unavailable | Not possible for ordinary apps | Shows `Not exposed by Android` + Wireless Settings |
| Developer options / USB debugging | `Settings.Global` (`DEVELOPMENT_SETTINGS_ENABLED`, `ADB_ENABLED`) | Readable on most devices; OEMs may restrict | None | Live | Device / API dependent | Shows `Unknown` + Developer Settings |
| Visible app inventory | `PackageManager.getInstalledPackages(GET_PERMISSIONS)` | Restricted on Android 11+ unless `<queries>` or `QUERY_ALL_PACKAGES` | `<queries>` (`scoped` variant) or `QUERY_ALL_PACKAGES` (`full` variant) | Live | Supported (variant-scoped) | Labeled `Apps visible to Privacy Lens` |
| Runtime & normal permission states | `PackageInfo.requestedPermissionsFlags`, `PermissionInfo` | API 26+ | Visible package | Live | Supported | Separates `Allowed`, `Denied`, `Unknown`; maps core, `QUERY_ALL_PACKAGES`, and API 33+ permissions |
| Accessibility, Device Admin, Battery exemption, Default roles | `AccessibilityManager`, `DevicePolicyManager`, `PowerManager.isIgnoringBatteryOptimizations`, `resolveActivity` | API 26+ | Visible package | Live | Supported | Verified via public API |
| Notification Listener state | `Settings.Secure("enabled_notification_listeners")` + service query | Readable on many builds; restricted on some OEMs/APIs | Visible package | Live / Dependent | Device / API dependent | Shows `Unknown` + Notification Access Settings |
| Other apps' Overlay / Write Settings / Install Unknown / All Files / Usage Access | Only self-check APIs are public (`canDrawOverlays`, etc.); `AppOpsManager` rejects cross-UID without privileged perm | API 26+ | — | Unavailable for other apps | Not possible for ordinary apps | Shows `Not exposed · Declared` + per-app Settings shortcut |
| Foreground app usage & events | `UsageStatsManager.queryUsageStats`, `queryEvents` | API 26+ | User-granted **Usage Access** | Recent / Aggregate | Supported with user access | Shows explanation card + Usage Access shortcut |
| Per-UID Wi-Fi & mobile byte totals | `NetworkStatsManager.querySummary` | API 26+; Mobile bucket may omit without carrier ID on Android 10+ | User-granted **Usage Access** | Aggregate | Supported with user access / API dependent | Shows `0 B` when query succeeds cleanly with zero bytes; shows `Unavailable` only when a transport query fails/is unsupported |
| System Privacy Dashboard timeline | No universal third-party read API | API 31+ system-only | — | Unavailable | Not possible for ordinary apps | Explains limitation + opens Privacy Dashboard |
| Optional local VPN packet monitor | `VpnService` | Single-VPN-slot conflict; requires full IPv4/IPv6/TCP/UDP/DNS stack | User VPN consent | Intentionally omitted | Conservative omission | Explained in Network & Settings; avoids broken tunnel |
