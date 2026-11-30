# Spider Arcade (standalone Android app)

A portrait-only Android arcade game based on the uploaded buGspidY v10.20 userscript. This project is independent of the Spider Launcher application and builds as its own Android application (`com.spiderarcade`).

## Gameplay port

- Discovers launchable apps installed on the device and uses their real launcher icons as in-game objects. The game only animates these objects; it does not change, hide, uninstall, or move installed apps.
- Starts only after the player presses Start / Hit.
- Spider swarm, ant movement and eating, icon hunting/carrying/throwing, silk/web visuals, machine-gun touch shooting, impact/blood effects, audio and reload feedback.
- Five lives, score, high score, levels, score multiplier and difficulty scaling.
- All seven power-ups: Freeze, Fire Blast, Invisibility, Mega Bomb, Score Multiplier, Lightning and Spider Magnet.
- Portrait layout with touch-and-hold shooting and pause/sound controls.

## Build

Open this directory as an Android Gradle project, or run:

```bash
gradle :app:assembleDebug
```

The CI workflow builds `app-debug.apk` and uploads it as `spider-arcade-debug-apk`.

## Port status

This is a native Android/WebView gameplay port, not a line-for-line execution of the browser userscript. The gameplay systems and tuning are adapted to a fixed portrait game arena. Device-specific performance, touch feel, and audio still require physical-device QA.
