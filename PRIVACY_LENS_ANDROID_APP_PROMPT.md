# Build Prompt: A CPU-Z-Class Privacy Lens for Android

## Your role

Act as a principal Android engineer, mobile security engineer, product designer, QA lead, and privacy-focused product architect. Build a complete, production-quality **native Android application** that acts as a transparent privacy and device-inspection console for the phone owner.

The product should feel as approachable and informative as CPU-Z, but its central purpose is different: help a normal person understand **what their phone is configured to allow, which apps have which permissions, what privacy-sensitive controls are enabled, what activity Android actually makes visible, and where to go to change a setting**.

Do not build a fake monitoring dashboard. Do not fabricate telemetry, simulate live activity, imply that a permission grant proves an app is currently using that permission, or claim system-level visibility that a normal third-party Android app does not have.

Build the best possible privacy lens within Android's real public APIs, user-granted special access, platform version, device-manufacturer behavior, and Google Play policy. Where Android does not expose data, explain the limitation in the UI and provide a direct route to the relevant Android Settings page when possible.

---

## 1. Product vision and philosophy

### The promise

A user should be able to open the app and quickly answer:

1. What phone do I have, and what important system features are enabled?
2. Which apps are installed and visible to this app?
3. What permissions has each app requested, and which ones are currently granted or denied?
4. Which apps have sensitive special access, such as Accessibility, Notification access, Usage access, VPN, or display-over-other-apps access?
5. What recent app usage and per-app data usage can Android legitimately expose?
6. Which device-wide privacy controls are on or off, such as camera and microphone access, location services, Wi-Fi, Bluetooth, NFC, and Airplane mode?
7. What should I review, why does it matter, and how can I change it safely?
8. What can this app not see, and why?

### Product principles

- **Customer-first, not engineer-first:** use plain language. Explain the consequence of a setting, not just its Android constant or API name.
- **Truth over spectacle:** an unavailable metric must look unavailable, not like zero. Estimates must be labeled as estimates. Never fabricate a permission history, active process, network destination, or risk score.
- **Understand before changing:** show the current state, its source, its last refresh time, and the impact of a change before taking the user to Settings.
- **Local-first privacy:** the app must not become another privacy risk.
- **Progressive disclosure:** show a calm summary first; expose technical detail when the user opens a card.
- **No fear marketing:** do not call an app spyware, malicious, or dangerous solely because it has a sensitive permission.
- **No unnecessary access:** never request a permission simply because it might be useful later. Explain each optional access before asking.
- **Respect Android:** never bypass platform protections, exploit OEM bugs, use hidden APIs, or rely on reflection to access restricted system services.

---

## 2. Platform and engineering requirements

Build a genuinely native Android app. Do not use a WebView, React Native, Flutter, Capacitor, or a web app wrapped in an APK.

### Preferred stack

- Language: Kotlin.
- UI: Jetpack Compose, Material 3, adaptive layouts, and accessible components.
- Architecture: clean, feature-oriented architecture with MVVM or an equally maintainable unidirectional state approach.
- Async work: Kotlin Coroutines and Flow.
- Dependency injection: Hilt or a well-justified lightweight alternative.
- Persistence: Room for user-created audit notes and local history; DataStore for preferences.
- Background work: WorkManager only for jobs that genuinely need deferrable background execution. Respect Android scheduling limits.
- Navigation: Navigation Compose.
- Charts: a maintained native Compose chart solution or custom Compose Canvas charts with accessibility descriptions.
- Testing: JUnit, coroutine tests, Compose UI tests, instrumentation tests, and static analysis.

Use stable, maintained AndroidX libraries and the latest stable Android SDK available in the build environment. Select a sensible minimum SDK after evaluating API coverage. Handle API-level differences explicitly. Do not blindly use preview APIs in a production build.

### Code quality

- Use Kotlin idioms, immutable UI state, lifecycle-aware collection, structured concurrency, and clear separation between UI and platform data providers.
- Keep Android framework calls behind testable repositories/data sources.
- Never perform package scans, disk work, network-stat queries, or other expensive calls on the main thread.
- Handle `SecurityException`, `RemoteException`, unsupported APIs, null results, OEM variations, revoked access, and user-profile restrictions gracefully.
- Make data refresh lifecycle-aware. Refresh when the app returns to the foreground and when relevant settings may have changed. Do not claim continuous monitoring when the app is not permitted to monitor continuously.
- Avoid battery-draining polling. Do not create a persistent foreground service merely to make the dashboard appear live.
- Include a clear README, architecture notes, setup instructions, permission rationale, build instructions, and a known-limitations section.

---

## 3. Mandatory truthfulness and Android capability contract

This section is non-negotiable. Before implementation, create an API capability matrix for every metric and feature. For each item, record:

- Data requested.
- Public Android API or system setting used.
- Minimum API level and known OEM differences.
- Required manifest permission, runtime permission, special user-granted access, or none.
- Whether it is live, recent, historical, aggregate, approximate, or unavailable.
- Whether it works on ordinary non-rooted consumer devices.
- What the UI must say when the data cannot be read.

### What a normal third-party app can usually inspect

Subject to Android version, package visibility, and access granted by the user, the app can usually provide:

- Device model, manufacturer, Android version, SDK version, build fingerprint where appropriate, security patch level, ABI/CPU information, memory, storage, display, battery state, and other ordinary device facts exposed by public APIs.
- The subset of installed applications that Android allows this app to query.
- Each visible app's package name, label, version, target SDK where available, install/update metadata where available, and icon.
- Permissions declared/requested by a visible package and current grant state for permissions that can be queried through public APIs.
- A subset of special app-access states, where public APIs expose them.
- Device-wide states exposed by public APIs, such as Wi-Fi/Bluetooth enabled state, location-services state, battery-saver state, and supported camera/microphone privacy toggles.
- Usage statistics after the user explicitly grants Usage Access in Android Settings. These are usage statistics, not a live process inspector.
- Per-UID network usage summaries/details where Android allows access after the user grants the required Usage Access and the device provides the data.
- Current connectivity information exposed by `ConnectivityManager`.

### What a normal third-party app cannot promise

The app must not claim it can do any of the following on every ordinary, non-rooted Android phone:

- Inspect every action performed by every app in real time.
- Read another app's private files, databases, messages, passwords, or internal memory.
- List every running process or reliably determine that an app is currently executing background code.
- Know that an app is actively using a permission merely because the permission is granted.
- Read the complete system Privacy Dashboard history through a universal public API.
- Reliably record every camera, microphone, location, contacts, or sensor access made by every app across all Android versions and OEMs.
- Read the content of other apps' HTTPS traffic, encrypted messages, or TLS-protected payloads.
- Identify every website or hostname contacted by every app from ordinary network statistics alone.
- Reliably inspect all system toggles, carrier features, tethering/hotspot details, private DNS state, or OEM-specific settings on every device.
- Change protected system settings silently or revoke another app's permissions without the user's action or an authorized device-management role.

When a feature is unavailable, show **Not exposed by Android on this device**, **Requires Usage Access**, **Not supported by this Android version**, or a similarly specific explanation. Do not show a misleading `0`, green success indicator, or fabricated history.

### Important implementation rules

- Use public SDK APIs only. Do not use hidden APIs, reflection against hidden services, root commands, ADB shell access, accessibility scraping, or undocumented OEM interfaces to bypass Android security.
- Do not use Accessibility Service as a general-purpose workaround to spy on other apps or read their screens.
- Do not request Device Owner, Profile Owner, privileged, signature, carrier, root, or system permissions. This is a consumer app, not an enterprise device-management agent.
- Do not overstate `AppOpsManager` access. Some app-op inspection/listening methods are restricted, version-dependent, or unavailable to ordinary apps. Use only documented public methods that are genuinely accessible to a normal app, and clearly label scope and freshness.
- A permission being declared is not the same as a permission being granted. A permission being granted is not proof it is being used now.
- A usage timestamp is not proof that an app is currently running.
- A network byte count is not a website history.

---

## 4. App experience and information architecture

Create a premium, clear, fast interface with these primary destinations:

1. **Overview** — device privacy posture and key system states.
2. **Apps** — installed/visible apps, search, filters, and app-by-app privacy details.
3. **Permissions** — permission-centric matrix showing which apps have access.
4. **Activity** — usage and network statistics that Android actually exposes.
5. **Device** — CPU-Z-style hardware, OS, connectivity, and system information.
6. **Settings** — refresh, privacy, data retention, export, and optional monitoring controls.

Use a bottom navigation bar on compact phones. On tablets/foldables, adapt to a navigation rail or suitable expanded layout. Maintain a consistent information hierarchy.

### First launch

1. Explain the app's purpose and its technical limits before requesting any special access.
2. Show a useful overview immediately using data that requires no special access.
3. Introduce optional access only when the user opens the related feature:
   - Usage Access for app-usage and supported per-app network statistics.
   - Broad package visibility only if the product's full-device app inventory genuinely requires it and the distribution policy permits it.
   - VPN permission only when the user deliberately enables the optional local network monitor.
4. Explain why each access is needed, what data it enables, whether data leaves the phone, how to revoke it, and what remains usable without it.
5. Never block the entire app because an optional permission was declined.
6. Provide a permissions/access checklist with clear states: Granted, Not granted, Not requested, Unsupported, or Needs review.

---

## 5. Overview dashboard

The home screen should answer the most important questions within a few seconds.

### Top summary

Show:

- Device name/model.
- Android version.
- Security patch date, if exposed.
- Last successful scan/refresh time.
- Count of visible apps.
- Count of apps with at least one sensitive permission granted.
- Count of special-access grants that the app can actually verify.
- Count of review suggestions, with transparent reasons.

Do not present these counts as a security certification or a definitive malware assessment.

### Device-wide privacy controls

Display compact state cards for the following wherever a public API or documented setting allows a reliable reading:

- Camera privacy toggle: On/Off/Unsupported/Unknown.
- Microphone privacy toggle: On/Off/Unsupported/Unknown.
- Location services: On/Off.
- Wi-Fi: On/Off/Unknown.
- Bluetooth: On/Off/Unknown.
- NFC: On/Off/Not supported/Unknown.
- Airplane mode: On/Off/Unknown.
- Battery Saver: On/Off.
- Data Saver / background data restriction state, where exposed.
- VPN transport detected on the active network, where exposed. Do not claim to identify every VPN app or tunnel if the API does not expose it.
- Charging state and battery level.
- Hotspot/tethering: show only when a supported public API on the device can reliably report it; otherwise explain the limitation.
- Developer options / USB debugging: include only where reading is supported, and label the source accurately.

Every card must have a source/availability detail and a tap action. For protected settings, open the relevant Android Settings screen and let the user make the change. Do not attempt to change system-wide toggles silently.

### Privacy attention section

Show a short list of explainable review suggestions, for example:

- An app has background location permission.
- An app has Accessibility access.
- An app has Notification Listener access.
- An app is allowed to display over other apps.
- An app has broad file access.
- An app is exempt from battery optimization.
- An app has permission to install unknown apps.
- An app has Usage Access.

Only raise a suggestion when the status can be verified. Include the app, the exact reason, the data source, and a one-tap route to the relevant system settings. Use neutral language such as **Worth reviewing**, not **Threat detected**.

---

## 6. Apps inventory and app detail pages

### App inventory

For each app visible to this app, show:

- App icon and display name.
- Package identifier.
- Version name/version code where available.
- Target SDK where available.
- System app / user-installed classification where it can be determined reliably.
- Install/update dates where exposed.
- Requested permissions count.
- Granted sensitive permissions count.
- Special access markers only when verifiable.
- Last used and screen-time information only when Usage Access is granted and data is available.
- Network usage only when the API returns valid data.

Provide search and filters:

- All visible apps.
- User-installed / system apps.
- Has sensitive permissions.
- Has background location.
- Has special access.
- Recently used (Usage Access required).
- Highest network usage (supported statistics required).
- Recently installed/updated (only when dates are available).

Sort by app name, recently used, data usage, permission count, and review priority where data exists. Make it clear when the inventory is incomplete because package visibility is restricted.

### App detail page

Create a high-quality page for each app, divided into tabs or sections:

**A. Identity**
- App name, icon, package ID, version, target SDK, installer/source where available, install/update metadata where available.
- Clearly distinguish information returned by Android from information inferred by the app.

**B. Permissions**
For each permission requested by the package, display:
- Human-readable name.
- Plain-language explanation of what it can permit.
- Whether the app declares/requests it.
- Current grant state when it is queryable.
- Permission type: runtime/dangerous, normal, signature/system-only, special app access, or other relevant category.
- Scope, if exposed: while in use, always/background, approximate/precise, selected photos/media, one-time, etc.
- Android version caveat where behavior differs.
- Link to the app's system App Info / permission settings.

Do not classify every normal permission as a meaningful privacy risk. Group permissions by data type: Location, Camera, Microphone, Photos and Videos, Files, Contacts, Calendar, Phone, SMS, Nearby Devices/Bluetooth, Notifications, Sensors/Activity, Health, and Other.

**C. Special access**
Show all supported special access relevant to this app, including:
- Accessibility service enabled.
- Notification listener access.
- Usage Access.
- Display over other apps.
- Modify system settings.
- Install unknown apps.
- All files access.
- Manage full-screen intents, where relevant and supported.
- Exact alarm access, where relevant and supported.
- Battery optimization exemption.
- Device administrator status, where publicly queryable.
- VPN role/active VPN state, where publicly queryable.
- Default app roles when available.

Do not claim a special-access state has been checked if the API is not available. For unsupported checks, provide an **Open relevant Settings** action.

**D. Activity and data usage**
- Last foreground use and screen-time totals from `UsageStatsManager`, only after Usage Access is granted.
- Network data totals from `NetworkStatsManager`, only when accessible and returned by Android.
- Distinguish Wi-Fi and mobile data if available.
- Provide 24-hour, 7-day, and 30-day views only if data granularity supports them.
- Include a clear time zone and date range.
- Show missing/partial data honestly.

**E. Review guidance**
Give practical, neutral context. Example: “This app has background location permission. That may allow location access when the app is not visible, subject to Android's controls. Review whether this is necessary for how you use the app.”

Do not infer the app's intent from its name or permissions alone.

### App inventory coverage and Google Play compliance

Android package visibility is restricted. Evaluate `QUERY_ALL_PACKAGES` carefully because installed-app inventory is personal and sensitive data and Google Play limits broad visibility to eligible core use cases.

- Do not add `QUERY_ALL_PACKAGES` automatically.
- First evaluate whether targeted `<queries>` declarations or the automatically visible package set can support a useful subset of the feature.
- If the product's core purpose requires a comprehensive local app inventory, document the exact justification and Google Play declaration requirements before adding broad visibility.
- Never transmit, sell, advertise against, or monetize installed-app inventory.
- If distributed outside Google Play, still explain the access to users and request only what is necessary.
- If broad visibility is not approved or is unavailable, label the inventory **Apps visible to Privacy Lens**, not **All apps**.

---

## 7. Permission explorer

Build a permission-first view so a user can tap a permission and see which visible apps have requested it and which have it granted.

### Views

- By permission category.
- By individual permission.
- Granted vs denied vs not requested.
- Sensitive permissions only.
- Background-capable permissions.
- Recently changed, only if the app has actually recorded its own historical snapshots.

### Permission matrix

For each permission row, show:

- Permission name and plain-language meaning.
- Number of visible apps requesting it.
- Number granted, denied, or unknown.
- App list with each app's state.
- Link to system permission settings.

Do not suggest that the app can universally read every permission access event. Separate **permission state** from **permission usage** throughout the UI.

### Recommended explanations

Use clear distinctions:

- **Allowed:** Android currently reports that this app has permission.
- **Denied:** Android reports that the permission is not granted.
- **Not requested:** the app does not declare the permission in the package information visible to this app.
- **Unknown:** Android did not provide a reliable answer.
- **Recently accessed:** show only when supported evidence is available; include source and timestamp.
- **Currently active:** show only when a documented API provides a reliable current state. Never infer this from a grant.

---

## 8. Privacy activity and history

This screen must be honest about what Android provides.

### A. Usage activity

Use `UsageStatsManager` after the user grants Usage Access through Android Settings. Display supported app usage events, last foreground use, and aggregated screen time.

- Clearly state that usage statistics are not a live process list.
- Do not say an app is “running now” based on a recent usage timestamp.
- Show the exact period covered and the last refresh time.
- Handle apps with no returned events without asserting that they were never used.

### B. Permission access timeline

Android's own Privacy Dashboard provides access timelines for important sensitive categories on supported Android versions, but a normal third-party app must not assume it can read the complete system timeline.

- Where a documented public API exposes a specific access event, show it with source, timestamp, app, permission, and confidence.
- If no public API provides the timeline, show an honest explanation and a button that opens Android's Privacy Dashboard or Privacy Settings using supported intents/actions with a safe fallback.
- Do not scrape Settings UI with Accessibility.
- Do not generate fake historical events from current permission grants.

### C. Optional local snapshots

Let the user enable a local audit log that periodically records snapshots of the permission/special-access states this app can genuinely query.

- Clearly label records as **Privacy Lens snapshots**, not system access history.
- Record the observation time and the data source.
- Explain that snapshots can miss changes made between scans.
- Allow immediate deletion, retention controls, and export.
- Keep the feature battery-conscious and avoid unnecessary periodic scans.

---

## 9. Network activity and optional local VPN monitor

Build two separate features and never confuse them.

### A. Standard Android network usage

Use public `NetworkStatsManager` functionality where the required user-granted access and device support allow it.

- Display per-app/UID data usage totals for supported periods and networks.
- Label values as Android-reported network usage statistics.
- Do not imply that byte totals reveal domains, URLs, content, or intent.
- If data is missing or permission is unavailable, show a reason and a Settings action.
- Use background threads for queries; these calls may be slow.

### B. Optional advanced local network monitor (opt-in)

Evaluate an implementation based on Android `VpnService` to observe network metadata locally. This is an optional advanced feature, not a prerequisite for the core app.

Before enabling it, present a prominent disclosure that:

- Android will ask the user to authorize a VPN connection.
- Android generally permits only one active VPN service/profile at a time, so this may conflict with another VPN.
- The monitor operates as a local VPN tunnel and may affect connectivity, battery, and latency.
- It must not silently route traffic to a remote server.
- It must not upload DNS queries, IP addresses, traffic metadata, or packet contents.
- It cannot decrypt ordinary HTTPS/TLS traffic or reveal protected message contents.
- Domain visibility is best-effort and may be absent due to encrypted DNS, VPN routing, DoH/DoT, QUIC, caching, or other technical limitations.

If implemented:

- Keep packet processing local to the device.
- Attribute traffic to an app only when UID attribution is reliable; otherwise show **Unknown app**.
- Display only defensible metadata, such as timestamp, app/UID when attributable, destination IP, port, protocol, byte counts, and hostname only when reliably observed from an unencrypted DNS exchange or other legitimate source.
- Do not claim a hostname is verified when it is inferred from an IP address or a third-party database.
- Never perform TLS interception, certificate installation, man-in-the-middle inspection, or certificate pinning bypass.
- Do not capture or persist packet payloads. Prefer aggregate counters and short-lived metadata.
- Provide pause, stop, clear history, and disable controls that work immediately.
- Ensure traffic is safely forwarded so enabling the monitor does not accidentally blackhole connectivity. Handle IPv4, IPv6, DNS, UDP, TCP, app exclusions if legitimately supported, reconnects, and service failures.
- Explain the impact on any existing VPN and provide a clear conflict warning.
- Test for battery use, throughput, DNS leaks, reconnect behavior, and network failure recovery.

If a reliable, secure VPN implementation cannot be completed and tested, ship the standard Android network-usage feature only. Do not ship a broken VPN prototype or a fake network monitor.

---

## 10. CPU-Z-style device information

Create a dedicated Device section with clean technical cards and readable values.

### Device overview

- Manufacturer, model, device codename where public, product/board where public.
- Android release, API level, build ID, security patch date, kernel version where available.
- Bootloader state only if a reliable public source exists; otherwise omit it.
- Device uptime if available.
- Screen resolution, density, refresh rate where available, and display size where meaningful.
- Supported ABI/architectures and runtime bitness where available.
- RAM total/available and storage total/available with clear units and source.
- Battery percentage, charging state, battery health/temperature/voltage only where public APIs provide meaningful data.

### CPU and SoC

- SoC/model identification only when the device exposes a reliable identifier.
- CPU architecture, ABI, core count where discoverable through public system interfaces.
- Current frequency per core only if reliably accessible without restricted interfaces; otherwise show **Not exposed by Android**.
- Do not invent a chipset name from a model-name lookup. If using an offline model database, label it **Estimated identification** and include its database version/source.
- Do not create a fake real-time temperature/frequency graph.

### Sensors and radios

- List sensors reported by `SensorManager.getSensorList()` with vendor, version, resolution, maximum range, power information, and wake-up status where available.
- List supported connectivity/radio information using public APIs: Wi-Fi capability/state, Bluetooth support/state, NFC support/state, cellular network type/state where permitted, and active transport.
- Do not imply that a listed sensor is currently being read by any app.
- Distinguish **Sensor installed** from **Sensor currently in use**.

### Storage

- Show device-wide storage and app storage only where Android provides reliable public API access.
- Do not inspect another app's private file contents.
- If per-app storage size is not accessible, label it unavailable and link to Android App Info.

---

## 11. Security and privacy review engine

Create an explainable rule-based review engine, not a black-box malware detector.

### Example review rules

- Background location access is granted.
- Camera or microphone permission is granted.
- Accessibility access is enabled.
- Notification Listener access is enabled.
- Display-over-other-apps access is enabled.
- All-files access is enabled.
- Permission to install unknown apps is enabled.
- Usage Access is enabled.
- Battery optimization is disabled for an app.
- App has a sensitive permission that may not match the user's expected use case, but only phrase this as a review prompt—not proof of abuse.

### Explain every recommendation

Each rule must include:

- Rule ID and version.
- Exact observed fact.
- App/package affected.
- Data source and observation timestamp.
- Why the setting matters in plain language.
- What the user can review.
- Relevant Android Settings destination.
- Confidence/availability state.

Do not produce a single dramatic “phone security score” without explaining the math. Prefer a **Privacy review checklist** with categories such as Needs review, Looks okay, and Not checked. Make it clear that “Looks okay” only means the app found no enabled rule in the data it could inspect.

Never accuse an app or developer of malicious behavior solely from permission declarations or special access.

---

## 12. Settings shortcuts and user control

Provide safe, version-aware shortcuts to Android system screens wherever supported:

- App details for a selected package.
- Per-app permissions.
- Global App Permission Manager.
- Privacy Dashboard / Privacy settings.
- Camera and microphone controls.
- Location settings.
- Usage Access settings.
- Notification Listener settings.
- Accessibility settings.
- Display-over-other-apps settings.
- All-files-access settings.
- Install-unknown-apps settings.
- Battery optimization settings.
- VPN settings.

Use documented Settings actions and intents. Always catch failures and provide a fallback path, such as “Open Android Settings and navigate to Privacy → Permission manager.” Never imply a Settings shortcut has changed a setting; refresh state after the user returns.

---

## 13. Privacy and data protection of this app

The privacy lens must itself have a minimal privacy footprint.

- No account or sign-in requirement.
- No advertising SDKs.
- No analytics, tracking, fingerprinting, or ad identifiers.
- No cloud backend required for core functionality.
- No upload of installed-app inventory, package names, permission states, usage history, network metadata, or device identifiers.
- No unnecessary internet permission. If a feature genuinely needs internet access, justify it and isolate it from private audit data.
- No hidden data collection.
- No sharing data with third parties.
- Provide a readable in-app privacy policy and a concise “What stays on your phone” page.
- Store only the minimum data needed for user-enabled features.
- Make local history retention configurable: Off, 7 days, 30 days, 90 days, or Until deleted.
- Provide **Delete all local data** and **Export my report** actions.
- Use Android Keystore-backed encryption if sensitive local history is persisted and encryption is warranted. Do not invent claims such as “military-grade encryption.”
- Exclude sensitive databases and logs from backups unless the user explicitly chooses a secure export flow.
- Never write personal data, package inventories, network metadata, or permission history into production logs or crash reports.
- Include a threat model covering local device compromise, malicious exported reports, backups, screenshots, and optional VPN metadata.

### Export

Allow the user to export a local report as JSON and a human-readable PDF or shareable text report, generated on-device.

- Ask before sharing.
- Show a preview of exactly what will be included.
- Offer redaction of package IDs, device identifiers, and app names.
- Never automatically send the report anywhere.

---

## 14. Interface and visual direction

The design should feel like a premium system utility: calm, precise, restrained, and information-dense without becoming intimidating.

### Visual language

- Native-feeling Material 3 foundations, but with a refined custom identity.
- Dark theme and light theme, both carefully designed.
- Use a near-black/graphite base for dark mode and warm neutral surfaces for light mode.
- Use one restrained accent color for emphasis; reserve red/amber/green for meaningful states only.
- Avoid neon overload, excessive gradients, glowing borders, glassmorphism everywhere, decorative stars, and generic AI-generated dashboard styling.
- Typography must be crisp and legible. Use tabular numerals for metrics.
- Use simple, consistent line icons.
- Charts must have readable axes, units, time ranges, and accessible text summaries.
- Use skeleton loading only for genuinely asynchronous loading. Avoid fake animated live indicators.
- Use empty, loading, unsupported, denied, and error states designed as carefully as success states.

### Interaction principles

- One tap from a summary card to the detailed explanation.
- Search apps instantly and preserve filters.
- Make sensitive state labels understandable without requiring technical knowledge.
- Keep technical details expandable rather than hiding them completely.
- All interactive elements need appropriate touch targets, semantics, screen-reader labels, and keyboard/focus support.
- Support dynamic font sizes, contrast, landscape orientation, and tablet/foldable layouts.
- Do not use color as the only indicator of status.

---

## 15. Performance and reliability

- Initial overview should render quickly using cached, non-sensitive device information where appropriate.
- Package inventory and permission scans must be incremental or paginated where sensible.
- Cache results carefully and invalidate them when package install/remove/replace events are observed or when the app resumes.
- Do not scan continuously.
- Use background dispatchers for package, storage, usage, and network queries.
- Avoid retaining Activity or Context references in long-lived objects.
- Handle work cancellation and lifecycle changes.
- Do not crash if an OEM omits a field, returns null, blocks an API, or reports an unexpected state.
- Provide a clear last-updated timestamp and a manual refresh action.
- Keep battery and memory use low.

---

## 16. Testing and validation requirements

Do not declare the app complete because it compiles once. Validate the actual behavior.

### Test matrix

Test across:

- Multiple Android API levels supported by the app, including the minimum SDK and latest stable SDK available.
- At least one stock-like Android emulator and, where possible, physical devices from different manufacturers.
- Devices with and without NFC, cellular hardware, and camera/microphone privacy toggles.
- User-installed and system apps.
- Apps with granted, denied, one-time, approximate, precise, foreground-only, and background permissions where applicable.
- Usage Access granted and denied.
- Package visibility restricted and broad visibility only in a properly eligible build variant.
- Existing VPN active/inactive if the optional VPN feature is implemented.
- Work profiles or secondary users where applicable; never silently merge user/profile inventories.

### Required test cases

1. Install and first launch with no optional access granted.
2. Grant and revoke Usage Access while the app is running.
3. Grant and revoke a runtime permission for another app, then refresh.
4. Install, update, disable, and uninstall an app; verify inventory handling.
5. Test apps that declare permissions they do not currently hold.
6. Test missing/unsupported fields and OEM-specific failures.
7. Verify Settings shortcuts and fallback behavior.
8. Verify no private data is sent over the network.
9. Verify export redaction and deletion.
10. Verify history labels distinguish local snapshots from Android system access history.
11. Confirm the UI never labels a permission grant as current usage.
12. Confirm unavailable data is not shown as zero.
13. If VPN is implemented: test connectivity continuity, IPv4/IPv6, DNS, UDP/TCP, reconnects, existing VPN conflicts, battery impact, stop behavior, and absence of remote packet routing.

### Quality gates

- Unit tests for permission-state mapping, availability states, risk/review rules, and data formatting.
- Instrumentation tests for platform repositories and Settings intents.
- Compose UI tests for main navigation, filters, permission matrix, app details, empty states, and accessibility semantics.
- Static analysis and formatting checks.
- No unresolved TODOs in core features.
- No placeholder data or hard-coded sample app records in production builds.
- No swallowed exceptions that silently turn failures into zero values.
- No high-severity security issues.

---

## 17. Deliverables

Produce a complete Android Studio project, not just a visual prototype.

Required deliverables:

1. Full Kotlin source code and Gradle configuration.
2. Android manifest with only justified permissions and package visibility declarations.
3. Complete Jetpack Compose UI for all implemented screens.
4. Working platform repositories for all supported device, app, permission, toggle, usage, and network metrics.
5. Clear permission/onboarding flows for optional Usage Access and optional VPN monitoring.
6. Local data storage, retention controls, deletion, and export.
7. Unit, UI, and instrumentation tests.
8. README with build/run instructions, architecture, supported Android versions, permission rationale, and troubleshooting.
9. A feature capability matrix documenting **Supported**, **Supported with user access**, **Device/API dependent**, and **Not possible for ordinary apps**.
10. A known-limitations document written for normal users.
11. Release-ready app icon, splash screen, adaptive icon, and polished empty/error states.
12. A signed-debug or debug APK for local testing, plus reproducible release-build instructions. Do not include private signing keys in the repository.

---

## 18. Definition of done

The app is complete only when all of the following are true:

- A user can open it and immediately see a useful device and privacy overview without granting optional access.
- A user can browse the apps visible to the app and inspect each app's declared permissions and queryable grant states.
- The permission explorer correctly separates requested, granted, denied, unknown, and unsupported states.
- Device-wide toggles are shown only when their state can be reliably obtained.
- Usage and network views work only when Android returns data and the required access is granted.
- The app offers useful Settings shortcuts and refreshes state after the user returns.
- Every metric has a defensible source, scope, and freshness label.
- The app never claims to monitor all app behavior or all permission usage in real time.
- No fake telemetry, demo values, hidden API workarounds, or misleading security scores are present.
- The app itself collects no unnecessary data and does not transmit private audit information.
- Core screens work without optional access, and every denied/unsupported state is handled gracefully.
- The project builds cleanly and passes the defined test suite on the supported device/API matrix.

---

## 19. Required build workflow for the AI agent

Work in this order. Do not skip directly to UI mockups.

### Phase 1 — Platform research and feasibility

1. Inspect the current Android SDK and toolchain available in the environment.
2. Read current official Android documentation for package visibility, runtime permissions, AppOps, UsageStatsManager, NetworkStatsManager, SensorPrivacyManager, Settings actions, and VpnService if the optional network monitor is considered.
3. Produce the capability matrix and list all required permissions/accesses.
4. Identify anything that cannot be implemented through public APIs on ordinary consumer devices.
5. Make conservative implementation decisions and document them.

### Phase 2 — Architecture and foundation

1. Create the native Kotlin/Compose project.
2. Define modules, repositories, domain models, availability states, and navigation.
3. Implement theme, typography, icon system, and adaptive layout foundations.
4. Add automated build and static-analysis checks.

### Phase 3 — Core working features

Implement in this order:

1. Device information.
2. Visible app inventory.
3. App permission inspection.
4. Permission explorer.
5. Device-wide toggle/status overview.
6. Special app-access checks and Settings shortcuts.
7. Usage statistics with opt-in Usage Access.
8. Network usage statistics where accessible.
9. Local snapshots, privacy review checklist, export, and deletion.
10. Optional VPN-based network metadata monitor only if it can be safely and fully implemented.

### Phase 4 — UI polish and accessibility

Finish all screen states, animations, adaptive layouts, dark/light themes, accessibility, empty states, and error states. Do not sacrifice accuracy for animation or visual effects.

### Phase 5 — Verification

Run the full test suite, build debug and release variants, test on emulator/physical hardware where available, verify data-source labels, inspect manifest permissions, and audit network activity to ensure private data is not transmitted.

### Phase 6 — Final handoff

Provide:

- A summary of what is implemented.
- A table of features and their actual support status.
- Exact permissions and special access requested, with reasons.
- Known Android/OEM limitations.
- Test results and device/API coverage.
- Build and installation instructions.
- Any incomplete feature clearly marked as incomplete—never describe it as finished.

**Do not stop at a plan, architecture diagram, mock UI, or static prototype. Implement, build, test, and deliver the working application. When a requested capability is blocked by Android's security model, ship the best honest alternative and explain the boundary in the product.**

---

## 20. Official documentation starting points

Use the latest official documentation during implementation; these links are starting points, not substitutes for checking the current SDK behavior.

- Android package visibility: https://developer.android.com/training/package-visibility
- Declare package visibility needs: https://developer.android.com/training/package-visibility/declaring
- Google Play `QUERY_ALL_PACKAGES` policy: https://support.google.com/googleplay/android-developer/answer/10158779
- Android permission overview: https://developer.android.com/guide/topics/permissions/overview
- Explain access to sensitive information and Privacy Dashboard: https://developer.android.com/training/permissions/explaining-access
- Android privacy indicators (AOSP): https://source.android.com/docs/core/permissions/privacy-indicators
- `UsageStatsManager`: https://developer.android.com/reference/android/app/usage/UsageStatsManager
- `NetworkStatsManager`: https://developer.android.com/reference/android/app/usage/NetworkStatsManager
- `AppOpsManager`: https://developer.android.com/reference/android/app/AppOpsManager
- `SensorPrivacyManager`: https://developer.android.com/reference/android/hardware/SensorPrivacyManager
- `VpnService`: https://developer.android.com/reference/android/net/VpnService
- Android Settings actions: https://developer.android.com/reference/android/provider/Settings

