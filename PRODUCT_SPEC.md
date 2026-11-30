# Spider Launcher — Product Specification

## Product direction

Android-first native launcher with a realistic jumping-spider companion and a playful, adaptive game layered over ordinary launcher use. Local-first MVP; no account or backend required.

## Implemented launcher capability

- Default Home activity with installed-app discovery and explicit component-based launching.
- Home grid, Apps drawer/search, app dock, persisted app order, adjustable columns/spacing, and long-press reorder.
- Apps remain installed and launchable; the drawer is never blocked by gameplay.

## Implemented game capability

- Procedural jumping-spider mascot with idle bob/sway animation.
- Finite-state-machine domain model: Rest, Idle, Observe, Explore, SelectTarget, Approach, Steal, Hide, Escape, Captured.
- Adaptive encounter scheduler with user-adjustable intensity, cooldowns, and lower encounter frequency after failed hunts, ignored encounters, or recent thefts.
- Encounter scheduling is foreground-only; no background service or animation while launcher is not visible.
- Practice hunt for deterministic user testing.
- Temporary Home-grid hiding for one app at a time; original position metadata is saved.
- Multiple-choice hunt, free clue, XP/coins, level/evolution progression.
- Free recovery from Apps drawer and Restore All.
- Persistent game state and user-protected package list stored locally.

## Safety and UX invariants

- Never uninstall, disable, modify permissions, or otherwise change third-party packages.
- Phone, Settings, emergency/SOS, known critical system functions, and user-protected apps are not eligible.
- All apps remain discoverable and launchable from the Apps drawer.
- Free recovery always available; never put app launching or essential recovery behind ads.
- Pause all mischief immediately in Settings.
- No theft during drag/reorder, search, dialogs, or when launcher is not resumed/visible.
- No backend, analytics or remote telemetry in MVP.

## Planned next hardening and expansion

1. Replace the JSON SharedPreferences game document with Room tables and transactional workspace/hide/recovery DAO operations.
2. Add robust package refresh/install/uninstall reconciliation, multi-page workspace and folders.
3. Build dedicated spider animation sequences (crawl, jump, descend, drag, hide, escape, capture, celebrate) with consistent visual identity.
4. Add encounter choreography and catch mini-game; retain free app-drawer recovery.
5. Add accessibility, low-memory, rotation, process-death, and OEM launcher validation.
6. Add wallpaper and widget support only after core launcher stability.
7. Consider monetization only after MVP; no ads in first user prototype.

## Current technical status

- Kotlin + Jetpack Compose; compileSdk/targetSdk 36, minSdk 26.
- CI compiles/tests with JDK 17 and Gradle 9.6.0.
- Debug APK only; no Play Store signing or release hardening.
- Current workspace storage and game-state storage use SharedPreferences; Room migration is outstanding.
