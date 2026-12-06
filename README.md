# Assured Focus — Digital Wellbeing & Focus

**Author:** Personal self-project for increasing focus and productivity  
**Product name:** Assured Focus  
**Package:** `com.reassure.app` (legacy package retained so existing installs keep their data)  
**Version:** 1.0.0  
**Platform:** Android 8.0 (API 26) and above

Assured Focus is an original, working Android implementation of a digital-wellbeing
feature set: focus sessions, blocking controls, screen-time insight and planning. It
is a personal self-project and uses no proprietary source code or backend credentials.

---

## Installable APKs

| File | Description |
|---|---|
| `AssuredFocus-v1.0.0-release.apk` | Signed release build (recommended) |
| `AssuredFocus-v1.0.0-debug.apk` | Debug build with tooling |

Both were installed and launched successfully on an Android 16 (API 37) emulator.
The signing keystore `reassure.jks` is intentionally not committed to Git.

```bash
adb install -r AssuredFocus-v1.0.0-release.apk
```

On the phone, open **Settings → Security → Install unknown apps** for the app/file
manager you use, then tap the APK.

---

## What is implemented

### Focus management
- **Focus timer** — 1–180 min picker, quick presets, tag selection and strict mode.
  Sessions use a monotonic end timestamp so they stay accurate when the UI is suspended.
- **Foreground service** — keeps the session alive, publishes progress and restores
  state after process restart or reboot.
- **Pause / Resume** — stores remaining duration and recomputes the end timestamp.
- **Stopwatch and Pomodoro tabs** — share the same session engine.
- **Session history** — every start, completion and cancellation is written to Room.

### Blocking engine
- **Installed-app picker** — queries launcher apps and stores selected packages.
- **Accessibility service** — detects foreground apps and launches a full-screen
  block screen when a rule matches.
- **Short-form detection** — inspects accessibility nodes for Reels / Shorts /
  Spotlight signals. This is best-effort and fragile against target-app UI changes.
- **Website blocking** — local `VpnService` that drops DNS queries for configured
  domains. Encrypted DNS, QUIC and IP-based bypasses are known limitations.

### Analytics and planning
- **Screen time** — `UsageStatsManager` with user-granted `PACKAGE_USAGE_STATS`.
- **Productive time / streaks / tag distribution** — derived from completed sessions.
- **Weekly trend and best-focus window** — calm, readable insights from session history.
- **Schedule planner** — one-off, daily and weekly sessions with an `AlarmManager`
  reminder that starts a focus session automatically.
- **Rooms** — an explicitly labelled local demonstration of create / join / live
  state / leaderboard. It is not a live server.

### Design system and architecture
- Deep charcoal backgrounds, violet primary actions and subtle green success states.
- Reusable tokens (`Spacing`, `Radius`, `IconSize`) and components (`AppScreen`,
  `SectionCard`, `PrimaryButton`, `SecondaryButton`, `StatusPill`, `SwitchRow`,
  `Stepper`, `EmptyState`, `LoadingState`, `ErrorState`, `PermissionCTA`,
  `ConfirmDialog`, `MetricTile`).
- Typed navigation destinations in `AssuredDestination`.
- Screens observe explicit `UiState<T>` values from `AssuredRepository`; UI code no
  longer talks to Room or DataStore directly.
- Pure insight derivations live in `FocusInsights` and are unit-testable.
- No placeholder controls: demo features are labelled as demos.

---

## Architecture map

```
UI (Jetpack Compose + typed Navigation + shared design system)
        │
        ├── ViewModels / StateFlow ──── SessionManager (timer state)
        │                                     │
        │                                     ▼
        │                         FocusTimerService (foreground)
        │                                     │
        ├── AssuredRepository ──── Room DB ◄───┘
        │     focus_sessions, blocked_apps, blocked_websites,
        │     allowed_channels, schedules, daily_analytics, user_prefs
        │
        ├── FocusInsights ──── derived weekly and daily summaries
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
| `POST_NOTIFICATIONS` | Session progress and completion reminders |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Foreground service with special-use type (focus timer + VPN filter) |
| `PACKAGE_USAGE_STATS` | Screen-time analytics via `UsageStatsManager` (user-granted in Settings) |
| `BIND_ACCESSIBILITY_SERVICE` | Detecting foreground app and short-form content during focus sessions |
| `SCHEDULE_EXACT_ALARM` | Scheduled sessions start on time; CTA in Settings opens exact-alarm settings |
| `RECEIVE_BOOT_COMPLETED` | Restoring an active session after reboot |
| `INTERNET` | Network-capable (future Play Billing validation; currently offline-only) |

A note on removed permissions:
- `FOREGROUND_SERVICE_MEDIA_PLAYBACK` — removed; the focus service uses `FOREGROUND_SERVICE_SPECIAL_USE`.
- `SYSTEM_ALERT_WINDOW` — removed; no overlay UI is needed.
- `QUERY_ALL_PACKAGES` — removed; app blocklist is populated from the launcher, not a platform query.
- `ACCESS_NETWORK_STATE` — removed; not needed for offline-first design.

Permissions requiring a user toggle are exposed as clear calls to action in
**Settings** and **Controls**.

---

## Build and test from source

Requirements: Android Studio / JDK 17, Android SDK platform 35, Gradle 8.11.1.

```bash
gradle testDebugUnitTest
gradle assembleDebug
gradle assembleRelease
```

Outputs:

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

---

## Honest limitations

1. Rooms are a local client-side simulation, not a live server.
2. Subscription unlock is a demo flag, not real Play Billing validation.
3. Short-form detection depends on accessibility text/IDs and needs updates when
   target apps change their UI.
4. DNS-based website filtering cannot see URLs inside HTTPS/QUIC or encrypted DNS.
5. Uninstall prevention is not implemented: ordinary apps cannot guarantee it, and
   device-owner provisioning is outside the scope of a sideloaded APK.

These limitations are deliberate and surfaced in the UI where users can see them.
