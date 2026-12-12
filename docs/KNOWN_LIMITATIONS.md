# Known Limitations (For Device Owners)

Noesis is intentionally designed to work strictly within Android's public security boundaries—without root access, ADB privileges, hidden APIs, or Accessibility screen scraping. Here is what that means in everyday use:

1. **A granted permission does not prove an app is using it right now.**  
   When Android reports that an app is **Allowed** to use Camera or Location, that means the app is permitted to request it under Android's policy (for example, while open on screen). It does **not** prove the app is actively recording or tracking you right now.

2. **System Privacy Dashboard history belongs to Android.**  
   Android's built-in Privacy Dashboard shows which apps recently accessed Camera, Microphone, or Location. Third-party apps cannot read that full timeline, so Noesis links you directly to Android's Privacy Dashboard instead of guessing.

3. **Camera and Microphone hardware toggles hide their current state.**  
   On Android 12+, Noesis can check whether your phone *supports* system-wide camera/microphone mute toggles, but Android keeps the current On/Off state private from third-party apps.

4. **Hotspot/tethering and several special-access toggles for other apps are private to Android.**  
   Android allows Noesis to verify **Accessibility services**, **Device Admin**, **Battery optimization exemptions**, and **Default roles** for visible apps, plus its own special access. For other apps' **Display over other apps**, **Install unknown apps**, **All files access**, **Modify system settings**, or **Usage access**, Noesis tells you honestly when the app *declares* the capability and gives a one-tap shortcut to check the toggle in Android Settings.

5. **Per-core CPU clock speeds are often restricted by SELinux.**  
   On many modern phones (including Pixel devices), Android blocks ordinary apps from reading `/sys/.../cpufreq`. When blocked, Noesis prints **Not exposed by Android** instead of showing fake frequencies.

6. **Usage & Network statistics are historical totals, not live processes or website histories.**  
   Granting optional **Usage Access** lets Android share foreground screen-time totals and Wi-Fi/mobile byte counters per app UID. Byte totals cannot show which domains, URLs, or message contents an app sent—and Noesis never intercepts HTTPS traffic. When a transport query (`Wi-Fi` or `Mobile`) succeeds with zero traffic during the active window, Noesis displays `0 B`, reserving `Unavailable` strictly for restricted or failed queries.

7. **Play-scoped vs. Full build variants.**  
   Because installed-app lists are sensitive, Android restricts visibility on API 30+:
   - The `scoped` build uses targeted `<queries>` declarations (launcher apps, browsers, Accessibility/Notification services, dialers, SMS, camera) without `QUERY_ALL_PACKAGES`.
   - The `full` build adds `QUERY_ALL_PACKAGES` for complete local device auditing when sideloaded or distributed under Google Play's eligible device-security/app-management declaration rules.

8. **Local snapshots only record the state at scan time.**  
   Optional **Privacy Lens snapshots** compare permission changes between manual or daily scans. They cannot observe a permission that was granted and immediately revoked between two scans.
