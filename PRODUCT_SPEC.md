# Spider Launcher — Locked MVP Product Specification

## Product direction
- Platform: Android, native Kotlin.
- Product: daily-use launcher with a persistent, adaptive jumping-spider game.
- Spider: realistic 3D jumping spider, mischievous/adaptive personality.
- Layout: hybrid app grid with configurable columns and spacing.
- Theft cadence: adaptive based on foreground launcher activity, recent gameplay, user success/failure, and frustration signals; no fixed daily quota.
- Recovery: normal app drawer access and optional rewarded hunt. Ads must never be required to launch or recover an app.
- Scope: MVP first; local-first; no backend required.

## Core launcher
- Default Home activity.
- App discovery and explicit app launching.
- Home workspace, app drawer/search, dock, folders (later in launcher foundation), wallpaper support (later), configurable grid.
- Persist workspace positions and settings.

## Game loop
1. User uses launcher normally.
2. Spider appears only when an eligible encounter is scheduled.
3. Spider performs an interaction such as explore, observe, steal, web-cover, hide, or escape.
4. User can find the app, use a clue, or recover it from the app drawer.
5. Optional hunt completion grants XP/coins.
6. Difficulty adapts to performance and frustration.

## Spider behaviour
Use a finite-state machine plus weighted eligible actions. States: Idle, Observe, Explore, SelectTarget, Approach, Steal, Hide, Escape, Captured, Rest. No continuous background animation. Pause simulation when launcher is not visible or user is interacting with icons, dialogs, or system UI.

## Theft safety
- Never uninstall, disable, alter permissions, or modify third-party apps.
- Never steal protected/critical apps; ship with Phone, Settings, emergency/SOS and user-selected packages protected by default where detectable.
- Record original page/cell and current hiding state transactionally.
- Every app remains discoverable and launchable from the app drawer.
- Provide restore-original-layout and pause-mischief controls.

## Adaptive difficulty
Inputs: spider level, recent challenge success, failed hunts, catch frequency, ignored encounters, recent theft count, user-selected chaos preference, launcher foreground time. Clamp difficulty and impose cooldowns. Reduce challenge complexity after repeated failures; increase complexity gradually after repeated success. Do not infer sensitive traits or transmit usage patterns.

## MVP modules
1. Launcher and workspace.
2. Spider rendering/animation layer (sprite sequences initially; 3D source assets rendered offline).
3. Spider state machine and encounter scheduler.
4. Icon theft, web cover, hiding and recovery.
5. Hunt and clue flow.
6. Catch mini-game.
7. XP, coins and four evolution tiers.
8. Settings, protected apps and restore.

## Excluded from first MVP
- Cloud accounts/sync, leaderboards, social play, live 3D simulation, multiple species, boss battles, widget hosting, subscriptions, cosmetic marketplace, ads in the first functional prototype.

## Non-negotiable UX
- One tap launches a visible app.
- User can pause all mischief.
- Free app drawer recovery is always available.
- No ad blocks app launching or essential recovery.
- No gameplay action while user is dragging, arranging, typing in search, using dialogs, or launcher is not visible.
