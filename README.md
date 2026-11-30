# Spider Launcher — Android MVP foundation

A native Android launcher foundation for the Spider Launcher product. This first implementation milestone focuses on a usable home activity, launchable-app discovery, app launching, a customizable grid, a simple dock, search, and locally persisted workspace order/settings.

## Current implementation

- Registers `MainActivity` as an Android Home activity (`ACTION_MAIN`, `CATEGORY_HOME`, `CATEGORY_DEFAULT`).
- Discovers launchable activities using a launcher-intent query and a matching `<queries>` declaration.
- Launches apps using explicit component intents.
- Provides Home, Apps, and Settings surfaces.
- Supports 3–6 grid columns and adjustable icon spacing.
- Supports long-press drag-and-drop reordering on the Home surface.
- Persists order, columns, and spacing locally.
- Excludes Spider Launcher itself from the app grid.

## Not implemented yet

This is the launcher foundation, not the complete game. There is no spider animation asset, theft/hiding engine, clue flow, catch mini-game, rewards, ads, widget host, or Room database yet. Those are subsequent milestones. The status panel explicitly labels the spider engine as inactive.

## Build

1. Open this folder in Android Studio with JDK 17 or newer.
2. Install Android SDK Platform 37 and Build Tools 36/37 as required by the selected Android Gradle Plugin.
3. Allow Gradle sync to download dependencies.
4. Run the `app` configuration on an Android device or emulator (API 26+).
5. Press Home and choose **Spider Launcher** when Android asks for the default Home app.

The repository includes Gradle wrapper properties. If your checkout does not include the wrapper launcher JAR/scripts, use Android Studio's Gradle integration or generate wrapper scripts with a local Gradle 9.6.0 installation.

## Technical choices

- Kotlin + Jetpack Compose
- Android Gradle Plugin 9.5.0
- Kotlin Compose compiler plugin 2.4.20
- Compose BOM 2026.04.01
- `compileSdk 36`, `targetSdk 36`, `minSdk 26`

The current small workspace preference store uses `SharedPreferences` to keep the first milestone lightweight. Before gameplay persistence is added, move workspace and game event data to Room with transactional icon-theft/recovery operations. Do not persist hidden-app state only in UI memory.

## Product rules carried into implementation

- No app is uninstalled or modified by gameplay.
- The app drawer remains a recovery route for every launchable app.
- Protected/critical apps will be excluded from future theft eligibility.
- Ads are not included in this foundation build.
- Spider simulation must pause when the launcher is not visible.

## Build validation status

The source scaffold was generated and reviewed, but an APK build has **not** been run in this workspace because an Android SDK and Gradle installation are not available here. Android Studio should perform the first full dependency resolution and compile. Resolve any environment-specific Gradle/SDK setup prompts before running on a device.


## Build an APK with GitHub Actions

A workflow is provided at `.github/workflows/android-apk.yml`.

1. Open the repository on GitHub and select **Actions**.
2. Open **Build Android APK**. The first run starts automatically after a push to `main`. You can also select **Run workflow** to start one manually.
3. Open the completed run. Under **Artifacts**, download `spider-launcher-debug-apk`.
4. Extract the downloaded ZIP. It contains `app-debug.apk`.
5. Transfer the APK to your Android phone and install it. Android may ask you to allow installation from that source.

The artifact is a **debug APK** for testing, not a signed Play Store release. The workflow runs the unit tests before packaging the APK. A failed run will show the Gradle error in its build log.
