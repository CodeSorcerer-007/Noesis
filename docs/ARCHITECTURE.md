# Architecture

Noesis uses a unidirectional MVVM + Clean Architecture layout inside `:app` with strict separation between Android framework calls, pure Kotlin domain logic, and Jetpack Compose Material 3 UI.

```
ui/
 ├── navigation/      # Type-safe Navigation Compose + adaptive NavigationBar / NavigationRail
 ├── screens/         # Stateless screens: Overview, Apps, AppDetail, Permissions, Activity, Device, Settings
 ├── components/      # Shared Material 3 cards, icon+label status pills, formatters, PackageManager icon loader
 ├── theme/           # Graphite dark & warm-stone light palettes, tabular numeric styles
 └── MainViewModel.kt # Single-source StateFlow + lifecycle-aware refresh + one-shot UiEvents
domain/
 ├── model/           # Pure Kotlin immutable models, AvailabilityState, SettingsDestination, CheckStatus
 ├── logic/           # PermissionCatalog, PrivacyReviewEngine, PermissionMatrixBuilder, ReportFormatter
 └── repository/      # Pure Kotlin repository interfaces
data/
 ├── platform/        # DeviceInfoDataSource, AppInventoryDataSource, UsageAndNetworkDataSource, SettingsNavigator
 ├── local/           # Room AuditDatabase, CryptoManager (Android Keystore AES-GCM), PreferencesStore (DataStore)
 ├── export/          # ReportExporter (JSON, Plain Text, PdfDocument, SAF + FileProvider)
 └── repository/      # Repository implementations + Package broadcast cache invalidation
worker/
 └── SnapshotWorker   # Opt-in WorkManager periodic snapshot task (24h, battery-not-low)
```

## Build Variants

| Flavor | Package ID | Visibility Scope |
|---|---|---|
| `scoped` | `com.noesis.privacylens` | Uses targeted `<queries>` declarations (launcher apps, browsers, Accessibility, Notification listeners, dialers, SMS, camera) — suitable for standard Play Store visibility. |
| `full` | `com.noesis.privacylens.full` | Adds `QUERY_ALL_PACKAGES` for complete on-device app auditing when sideloaded or distributed under Google Play's eligible device-security/app-management declaration policy. |
