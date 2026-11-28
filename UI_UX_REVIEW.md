# Assured Focus — UI/UX review (applied)

The existing Compose architecture was kept intact while the UI layer was upgraded and
the data boundary was clarified. ViewModels, DAOs, services, alarms and persistence
logic remain the source of truth.

## Brand

- User-facing name is **Assured Focus** across the app label, top bar, notifications,
  settings and documentation.
- Package, repository and keystore names remain legacy `reassure*` identifiers so
  existing installs and signing data keep working.

## Design system

| Area | Applied |
|---|---|
| Colour | Deep charcoal `#0B0B0F`, violet `#8B5CF6` primary, green reserved for success |
| Type | One Material 3 scale with tighter display/headline spacing and tabular timer digits |
| Tokens | `Spacing`, `Radius`, `IconSize` used across every screen |
| Buttons | Reusable `PrimaryButton` / `SecondaryButton` with consistent height and shape |
| Cards | Single `SectionCard` treatment; hero sections use a quiet violet border |
| Dialogs | `ConfirmDialog` for destructive schedule and website actions |
| Navigation | Typed `AssuredDestination` list and one shared `AppNavigationBar` |
| Feedback | Snackbars and haptics for start/pause/stop, add/remove and schedule actions |
| States | `LoadingState`, `ErrorState` and designed `EmptyState` with clear next actions |
| Permissions | Repeated permission explanations consolidated into `PermissionCTA` |
| Accessibility | Content descriptions on icon-only controls and semantic labels where needed |

## Architecture

- `AssuredRepository` is the single UI-facing boundary for Room and DataStore.
- `UiState<T>` makes loading, failure and empty data distinct at the screen level.
- `FocusInsights` holds pure derivations for daily totals, streaks, weekly trends and
  best-focus windows.
- Navigation uses typed destinations instead of loose route strings.

## Screen polish

- **Focus** — quick presets, quiet tabs, status pill, violet progress ring, daily
  momentum and clear controls.
- **Stats** — compact metric tiles, daily-goal progress, weekly bars, best-focus-window
  insight and readable app usage.
- **Controls** — grouped sections, permission CTA, searchable app list and website
  confirmation dialog.
- **Plan** — clear time fields, labelled repeat rules and a real upcoming empty state.
- **Rooms** — visibly marked as a local demo, with live session feedback.
- **Settings** — grouped defaults, permission actions and a clearly labelled demo flag.

## Removed or made honest

- The unused focus-music toggle and its Media3 dependencies are gone.
- Rooms and Pro remain labelled demos; no non-functional control is presented as real.

Verdict: ready to ship as an installable, signed APK.
