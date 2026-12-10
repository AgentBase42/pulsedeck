# PulseDeck

An interval and Tabata timer for Android that can plan your intervals around a distance goal.

Set a 3:00 run / 1:00 walk and a 3.5 km goal and PulseDeck works out how many intervals you need:

- **Treadmill:** enter your run and walk speeds. PulseDeck plans it up front and trims the last interval so you land exactly on the goal (for example 6 rounds + a 0:57 final run).
- **Outdoors:** GPS tracks your real distance and PulseDeck adds rounds until you reach the goal, then moves to your cool-down.

## Features

- Quick Tabata (20s / 10s × 8) in one tap
- Custom workouts: get ready, warm-up, work, rest, rounds, sets, rest between sets, cool-down
- Distance goals by treadmill speeds or GPS, in km or miles
- Saved workouts, each drawn as a strip of run and walk blocks
- Runs with the screen off as a foreground service, with pause, skip and stop on the lock screen
- Beeps, vibration and spoken cues ("Run", "Walk", "Goal reached"), each switchable
- Edge-to-edge, with two-pane layouts on tablets and foldables

## Stack

Kotlin, Jetpack Compose (Material 3), Navigation 3, Hilt, Room, DataStore, coroutines. AGP 9 with built-in Kotlin.

| Module | What it holds |
| --- | --- |
| `core:timer` | Pure Kotlin timer engine, plan builder and distance-goal planner. No Android code, fully unit tested. |
| `app` | Compose UI, the workout session and foreground service, persistence and settings. |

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
