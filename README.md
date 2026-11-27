# Reassure — Study Timer for Focus

**Author:** Personal self-project for increasing focus and productivity  
**Package:** `com.reassure.app`  
**Version:** 1.0.0  
**Platform:** Android 8.0 (API 26) and above  

Reassure is an independent, working Android implementation of the digital-wellbeing
features described in the ReGain technical investigation brief. It is **not** a copy of
ReGain's proprietary source code; every module below is an original implementation that
follows the documented *observable* behaviour and labels architectural guesses as
hypotheses.

---

## Installable APKs

| File | Description |
|---|---|
| `Reassure-v1.0.0-release.apk` | Signed release build (recommended) |
| `Reassure-v1.0.0-debug.apk` | Debug build with tooling |

Both were installed and launched successfully on an Android 16 (API 37) emulator.
The signed certificate is stored in `reassure.jks` (password / alias: `reassure123`).

To install from your computer:

```bash
adb install -r Reassure-v1.0.0-release.apk
```

On the phone, open **Settings → Security → Install unknown apps** for the app/file
manager you use, then tap the APK.

---

## What is implemented

### Focus management
- **Focus timer** — duration picker (1–180 min), tag selection, strict-mode toggle.
  Uses a monotonic end timestamp (`System.currentTimeMillis()` wall-clock anchor with
  a foreground service ticking) rather than decrementing a variable, so it stays
  accurate when the UI is suspended.
- **Foreground service** (`FocusTimerService`) — keeps the active session alive,
  publishes a progress notification, and survives process restarts. State is
  persisted in `SharedPreferences` and rehydrated on cold start and after boot.
- **Pause / Resume** — stores remaining duration and recomputes the end timestamp.
  Strict sessions disable the Stop control.
- **Stopwatch and Pomodoro tabs** — share the same session engine; Pomodoro can be
  configured through the duration picker and tagged like a normal session.
- **Session history** — every start/completion/cancellation is written to Room.

### Blocking engine
- **Installed-app picker** — queries the launcher apps, shows labels and package names,
  and stores selected packages in Room.
- **AccessibilityService** (`BlockingAccessibilityService`) — listens for window
  changes, reads the foreground package, evaluates blocking rules during an active
  session, and launches a full-screen `BlockingActivity` when a rule matches.
- **Short-form detection** — inspects the visible accessibility node hierarchy for
  Reels / Shorts / Spotlight related text and view IDs. This is explicitly a
  *hypothesis* of ReGain-style behaviour and is fragile against app UI changes.
- **Strict mode** — disables early exit in the UI and keeps restrictions active for
  the whole session.
- **Website blocking** — local `VpnService` that drops DNS queries for configured
  domains. Encrypted DNS, QUIC and IP-based bypasses are known limitations.

### Analytics and planning
- **Screen time** — uses `UsageStatsManager` with `PACKAGE_USAGE_STATS`.
- **Productive time / streaks / tag distribution** — derived from completed Room
  sessions and daily aggregates.
- **Schedule planner** — creates one-off, daily and weekly sessions with an
  `AlarmManager` reminder that starts a focus session automatically.
- **Rooms** — local demonstration model of create / join / live state / leaderboard.
  A production build would connect to an authoritative WebSocket or Firestore backend.

### Others
- **Theme** — fixed dark theme with a near-black background, green controls/buttons and white text across every screen.
- **Focus music** — toggle in the UI (media hook prepared via Media3 dependencies).
- **Rega companion** — rule-based reminder copy shown in Settings.
- **Subscription** — demo Pro flag; production must validate Google Play Billing
  purchase tokens server-side.

---

## Architecture map

```
UI (Jetpack Compose + Navigation)
        │
        ├── ViewModels / StateFlow ──── SessionManager (timer state)
        │                                     │
        │                                     ▼
        │                         FocusTimerService (foreground)
        │                                     │
        ├── Room DB ◄──────────────────────────┘
        │     focus_sessions, blocked_apps, blocked_websites,
        │     allowed_channels, schedules, daily_analytics, user_prefs
        │
        ├── DataStore (preferences)
        ├── AccessibilityService ──► blocking rules ──► BlockingActivity
        ├── VpnService ──► DNS domain filter
        ├── UsageStatsManager ──► analytics
        └── AlarmManager / BootReceiver ──► SessionAlarmReceiver
```

---

## Permissions and why they are requested

| Permission | Purpose |
|---|---|
| `POST_NOTIFICATIONS` | Timer progress and completion reminders |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Long-running session service |
| `PACKAGE_USAGE_STATS` | Screen-time analytics (user-granted in Settings) |
| `BIND_ACCESSIBILITY_SERVICE` | Detecting foreground app and short-form content |
| `SYSTEM_ALERT_WINDOW` | Optional overlay support |
| `QUERY_ALL_PACKAGES` | Populating the app blocklist |
| `BIND_VPN_SERVICE` | Local website filter |
| `RECEIVE_BOOT_COMPLETED` | Restoring an active session after reboot |
| `INTERNET` | Backend-ready networking (rooms/billing) |

Permissions requiring a user toggle are exposed as buttons in **Settings** and **Block**.

---

## Build from source

Requirements: Android Studio / JDK 17, Android SDK platform 35, Gradle 8.11.1.

```bash
gradle assembleDebug
gradle assembleRelease
```

Outputs:

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

---

## Honest limitations

1. No proprietary ReGain code, API endpoints or backend credentials are used.
2. Multiplayer rooms are a local client-side simulation, not a live server.
3. Subscription unlock is a demo flag, not real Play Billing validation.
4. Short-form detection depends on accessibility text/IDs and will need updates when
   target apps change their UI.
5. DNS-based website filtering cannot see URLs inside HTTPS/QUIC or encrypted DNS.
6. Uninstall prevention is not implemented: ordinary apps cannot guarantee it, and
   device-owner provisioning is outside the scope of a sideloaded APK.

These limitations are deliberate and match the evidence boundaries in the investigation
plan.
