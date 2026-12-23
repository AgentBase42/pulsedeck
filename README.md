# PulseDeck by Wise Wallet Wares

**PulseDeck is a workout timer first.** Tabata, HIIT, circuits, EMOM: set your work, rest, rounds and sets, hit start, and PulseDeck counts you through it with beeps, vibration and voice cues.

Decisions and the reasoning behind them: [docs/project-notes.md](docs/project-notes.md).

It also works for running. Give a run/walk workout a distance goal and PulseDeck works out how many intervals you need to hit it.

## Features

**Workout timer (the core)**

- Quick Tabata (20s / 10s × 8) in one tap
- Ready-made workouts: 30/30 HIIT, full-body and core circuits, EMOM, boxing rounds, a run/walk starter, sprints, treadmill run/walk and a stretch. Start one straight away or tweak it first
- Name your moves (for example "Burpees") and your rest. Add several moves to make a circuit, each with its own time
- A weekly goal with a week streak on the home screen
- Custom workouts (the default "Workout" type, picked ahead of Outdoor GPS and Treadmill) with a start phase (get ready and warm-up), work and rest intervals, rounds, sets with rest between sets, and a finish phase (cool-down)
- Saved workouts, each drawn as a strip of work and rest blocks so you see the whole session at a glance
- Runs with the screen off as a foreground service, with pause, skip and stop on the lock screen
- Beeps, vibration and spoken cues, each switchable. Pick the voice, its speed and pitch, and a coach style (Plain, Calm, Hype, Drill or Inspirational), with a sample before you train. Optionally lowers your music while a voice cue plays
- Home screen widget (Quick Tabata or your latest workout) and a Quick Settings tile that starts Quick Tabata
- Edge-to-edge, with two-pane layouts on tablets and foldables

**Finish screen and workout log**

- A congrats screen with confetti when the timer ends, showing your time, distance and rounds
- Every finished workout is saved to the log automatically. Add calories, average heart rate, effort (1–10) and notes on the finish screen or later
- The Log page shows your week, month or year: workouts, total time, distance, calories, average effort and a minutes-trained chart. You can add workouts you did without the timer, and edit or delete any entry

**Health and heart rate**

- Optional Health Connect sync: workouts, distance, calories and notes are shared with the apps you allow, and heart rate from your watch comes back into the log
- Bluetooth heart rate straps (straps that use the standard Heart Rate Service): live BPM on the workout screen and average heart rate saved to the log

**Wear OS watch app**

- Run workouts on the wrist with haptic cues: Quick Tabata and a few built-ins work without the phone, and your saved workouts sync from the phone automatically
- Workouts finished on the watch are added to the phone's log (and Health Connect, if on)

**Share and back up**

- Share a 4:5 summary image (sized for TikTok, Instagram and Pinterest) from the finish screen or any log entry, branded "PulseDeck by Wise Wallet Wares"
- Android Auto Backup to the user's Google account, plus a backup file you can save anywhere and restore from, and a CSV export of the log

**PulseDeck Pro (one-time purchase)**

The free app is a complete workout timer: every timer feature, ready-made workouts, the widget, sharing, the weekly goal and the last 30 days of your log. A one-time Pro unlock through Google Play adds Health Connect sync, heart rate straps, your own circuits (two or more moves), full log history, and backup and CSV export. Create an in-app product with the id `pulsedeck_pro` in Play Console. Debug builds have a switch on the Pro screen to unlock Pro for testing.

**Two workout screens**

- **Pulse Ring** (default): a dark, low-glare screen with a glowing countdown ring. Lime means work, blue means rest.
- **Phase Flood** (optional): the whole screen turns the phase colour (red for work, teal for rest, yellow for warm-up and cool-down) with a countdown big enough to read from the floor. Switch in Settings, or tap the palette icon mid-workout.

**Running mode (optional)**

Set a 3:00 run / 1:00 walk and a 3.5 km goal, and PulseDeck adds or drops intervals to match:

- **Treadmill:** enter your run, walk, warm-up and cool-down speeds. PulseDeck plans it up front and trims the last interval so you land exactly on the goal (for example 6 rounds + a 0:57 final run).
- **Outdoors:** GPS tracks your real distance and PulseDeck adds rounds until you reach the goal, then moves to your cool-down.
- Kilometers or miles.

## Stack

Kotlin, Jetpack Compose (Material 3), Navigation 3, Hilt, Room, DataStore, coroutines. AGP 9 with built-in Kotlin.

| Module | What it holds |
| --- | --- |
| `core:timer` | Pure Kotlin timer engine, plan builder and distance-goal planner. No Android code, fully unit tested. |
| `core:wire` | The JSON the phone and watch send each other over the Wear OS Data Layer. |
| `app` | Compose UI, the workout session and foreground service, persistence and settings. |
| `wear` | Wear OS app (Compose for Wear OS) that runs the same timer engine on the watch. |

## Built with Android skills

Follows guidance from [android/skills](https://github.com/android/skills):

- `navigation-3`: `NavKey` routes, `rememberNavBackStack`, entry-scoped ViewModels with Hilt assisted injection
- `edge-to-edge`: `enableEdgeToEdge()` before `setContent`, insets from `Scaffold`, `adjustResize`
- `adaptive`: adaptive grid on Home, side-by-side workout layout from 600dp
- `agp-9-upgrade`: started on AGP 9 with built-in Kotlin and KSP (no kapt)
- `testing-setup`: Hilt for DI, logic kept in a JVM module so it is tested without a device

## Build

```bash
./gradlew :core:timer:test :app:testDebugUnitTest
./gradlew :app:installDebug
```

Requires JDK 17+ and the Android SDK (compileSdk 37).

## Releasing

See [docs/release.md](docs/release.md) for signing, Play Console setup, the Data safety answers and the pre-launch checklist, and [docs/play-store-listing.md](docs/play-store-listing.md) for the store copy. Crash reports come from Android vitals in Play Console, so no crash SDK is bundled.

## Privacy and legal

The [privacy policy](app/src/main/assets/legal/privacy-policy.md), [terms of use](app/src/main/assets/legal/terms.md) and [open-source licenses](app/src/main/assets/legal/licenses.md) ship inside the app (Settings, About). Edit those files only, then run `python3 scripts/build_legal_pages.py` to rebuild the web copies in `docs/web`.

## Credits

Numbers use [Barlow Condensed](https://fonts.google.com/specimen/Barlow+Condensed) by Jeremy Tribby, under the SIL Open Font License 1.1. The full license text ships in the app, as that license requires.

---

PulseDeck by Wise Wallet Wares.
