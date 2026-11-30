# Spider Launcher

A native Android launcher with a jumping-spider companion and an opt-in, adaptive mischief game. The app is local-first and does not require an account or backend.

## What is implemented

- Android Home launcher activity and installed-app discovery.
- Home grid, app drawer/search, dock, long-press reordering, and grid spacing controls.
- Original jumping-spider mascot rendered with Compose Canvas and a subtle idle animation.
- Local game-profile persistence for XP, coins, hunts, encounter history, pause state, chaos preference, protected packages, and hidden-app recovery records.
- Adaptive, foreground-only encounter scheduler with cooldowns and an immediate pause control.
- Practice hunt flow, multiple-choice hunt, free clue, XP/coin rewards, level progression, and four evolution tiers.
- Temporary Home-screen hiding of one eligible app at a time. The app remains launchable from the Apps drawer and has a dedicated Recover action.
- Restore-all recovery control and user-protected app list.
- Safety rules exclude Phone, Settings, emergency/SOS, critical system functions, and user-protected packages. The game never uninstalls apps or changes third-party app permissions.

## Important behaviour

Automatic encounters are evaluated only while the launcher Home screen is resumed and visible. The scheduler stops while the user is in Apps, Spider, or Settings, while dragging icons, when an encounter is active, or when mischief is paused. It has no background service.

The first encounter is intentionally not immediate. To test the loop without waiting, open **Home** and tap **Practice hunt**. A hidden app can always be recovered in **Apps** using its Recover button or by selecting **Restore all hidden apps**.

## Build an APK

GitHub Actions builds and tests a debug APK on every push to `main`:

1. Open the repository's **Actions** tab.
2. Open the latest **Build Android APK** run and wait for Success.
3. Under **Artifacts**, download `spider-launcher-debug-apk`.
4. Extract the ZIP and install `app-debug.apk`.

The workflow caches the generated debug signing key so subsequent test builds can update the same installation. The first APK produced after enabling this cache may have a different signing key from an earlier pre-cache APK. If Android refuses the first update due to a signature mismatch, uninstall the older test APK once, then install the new one. Future cached builds should update in place.

Debug APKs are for device testing, not Play Store distribution. Production release signing, privacy review, accessibility testing, and OEM/device validation are still required.

## Current architecture and known MVP limits

- Kotlin, Jetpack Compose, Android Gradle Plugin 9.5.0, JDK 17.
- `compileSdk 36`, `targetSdk 36`, `minSdk 26`.
- Preferences and a single JSON game-state document currently use local SharedPreferences. A Room database with transactional workspace/recovery operations is the next persistence hardening step.
- Current hiding affects the launcher's Home grid only; the app is still available in the Apps drawer and Android package state is never changed.
- Spider character currently has a procedural Canvas idle animation. Dedicated crawl/jump/steal/hide/capture animation assets and more complex encounter choreography remain future work.
- Home workspace currently uses one primary grid page. Multi-page workspace, folders, widget hosting, and wallpaper customization are not yet implemented.
- No ads, analytics, cloud sync, accounts, or remote telemetry are included.
- Every generated APK must pass the repository CI workflow before it is treated as installable.

## Repository layout

- `app/src/main/java/com/spiderlauncher/launcher`: app discovery and workspace ordering.
- `app/src/main/java/com/spiderlauncher/gameplay`: state machine, adaptive encounter scheduler, theft policy, game profile, progression, and local persistence.
- `app/src/main/java/com/spiderlauncher/data`: launcher preference storage.
- `app/src/test`: unit tests for domain rules.
- `PRODUCT_SPEC.md`: product decisions, invariants, and planned capabilities.
