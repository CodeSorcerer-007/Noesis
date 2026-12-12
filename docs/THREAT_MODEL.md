# Security & Threat Model

## Scope & Architecture

Noesis is a local-only Android device and privacy inspection console built with Kotlin, Jetpack Compose, Hilt, Room, DataStore, and WorkManager.

- **Zero network capability:** `android.permission.INTERNET` is intentionally absent from `AndroidManifest.xml`. Android's network sandbox prevents the app from opening outbound sockets or transmitting data.
- **No third-party SDK telemetry:** No analytics, crash reporters, advertising IDs, or remote configuration endpoints are bundled.

## Threats & Mitigations

| Threat | Impact | Mitigation in Noesis | Residual Risk |
|---|---|---|---|
| **Unauthorized network exfiltration of app inventory** | High (installed app list is sensitive personal data) | `INTERNET` permission omitted completely; verified in instrumentation tests. | None while APK manifest omits `INTERNET`. |
| **Backup extraction (ADB / cloud backup)** | Medium (leaks local snapshots & audit notes) | `android:allowBackup="false"`, plus `backup_rules.xml` & `data_extraction_rules.xml` excluding Room DB, DataStore, and SharedPreferences. | Rooted devices can still access `/data/data` directly. |
| **Local database / note inspection on unlocked/compromised device** | Medium | Audit notes and snapshot permission lists stored in Room are encrypted at rest via Android Keystore AES-256-GCM (`CryptoManager`), failing closed (`IllegalStateException`) if Keystore encryption fails rather than downgrading silently to plaintext. Configurable retention (`Off`, `7d`, `30d`, `90d`, `Until deleted`) and one-tap **Delete all local data**. | Metadata timestamps and aggregate counts remain unencrypted SQL columns for indexing/purge queries; physical device compromise with lockscreen bypass grants Keystore access. |
| **Sensitive data leakage in exported reports** | Medium (user may share JSON/Text/PDF with support/community) | Explicit **Preview & Export** dialog before saving (`ACTION_CREATE_DOCUMENT`) or sharing (`FileProvider` on `cache/exports/`), with one-tap redaction for **Package IDs**, **App names**, and **Device identifiers**. | Once exported to shared storage or sent via another app, files are governed by the destination app/filesystem. |
| **Logcat / crash leakage** | Medium | No installed package lists, usage stats, or audit notes are logged to `android.util.Log`. | — |
| **Optional VPN monitor risks** | High (connectivity blackholing, DNS leaks, single-VPN slot conflict) | Intentionally omitted in favor of `NetworkStatsManager` statistics; prevents interfering with user VPNs or introducing unverified packet-forwarding bugs. | Per-domain network visibility is unavailable without a dedicated verified VPN engine. |
