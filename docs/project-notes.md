# PulseDeck: what we built and why

**PulseDeck by Wise Wallet Wares is a workout timer first.** It handles Tabata, HIIT, EMOM,
circuits and boxing rounds. Running with a distance goal (outdoors or on a treadmill) is a
secondary mode. This file records what was built and the reasoning behind the main choices,
so later work starts from the same decisions. Last updated 2026-12-10.

## How it was built

- **Following [android/skills](https://github.com/android/skills).** These are Google's
  Android agent skills, and the stack and patterns come from them. The stack is Kotlin,
  Jetpack Compose with Material 3, Navigation 3, Hilt, Room and DataStore, built with
  AGP 9.5 and its built-in Kotlin. compileSdk is 37.1, targetSdk 36, and minSdk 26
  (minSdk 30 on Wear).
- **Modules:**
  - `core:timer`: pure Kotlin timer engine, unit tested without Android.
  - `core:wire`: phone/watch message format.
  - `app`: the phone app.
  - `wear`: the Wear OS companion.
- **The timer runs in a foreground service.** It keeps counting with the screen off or the
  app in the background, which is the main thing a workout timer has to get right.
- **CI builds every push.** GitHub Actions runs the unit tests, builds debug APKs for phone
  and watch, and checks that release (R8) builds compile. The cloud workspace can't
  download the Android SDK, so CI is where the app is actually built.

## Decisions and the reasoning

| Decision | Why |
|---|---|
| **Workout timer first, running second** | This is the core use and the bigger market. Every doc, the store listing and the builder lead with workouts. |
| **Builder order: Workout, Outdoor GPS, Treadmill** | It follows the positioning: the common case comes first. |
| **Distance goals add or trim intervals** | For example, 3 min run / 1 min walk until 3.5 km. The app adds rounds until the goal is reached and shortens the last one so it lands exactly on the distance. |
| **Treadmill distance from speeds you type in, not Bluetooth** | Typed-in speeds work on every treadmill. Bluetooth (FTMS) only works on newer connected machines, adds pairing problems, and needs more permissions. Warm-up and cool-down each get their own speed. |
| **Warm-up and cool-down phases** | Requested, so every workout can start and end gently. They are separate from "Get ready". |
| **Design: Option 1, Pulse Ring** | Picked from five options built with Mobbin references. It's dark and high-contrast, with lime for work, blue for rest and a glowing countdown ring, so it reads at arm's length mid-set. |
| **Phase Flood as an optional screen** | The owner liked Option 2's full-screen phase colours, so it's a choice under Settings > Workout screen (and a palette button during a workout). Pulse Ring stays the default. |
| **Brand appears as the name only** | The app is "PulseDeck by Wise Wallet Wares". The Wise Wallet Wares design system is not applied, because PulseDeck has its own look. |
| **Confetti finish screen and workout log** | Finishing should feel rewarding. The log has week, month and year views and lets you add your own stats. |
| **Pro is a one-time unlock for power features** | The timer, presets, log (last 30 days), voice and widgets are free. Pro (`pulsedeck_pro`, suggested $4.99) adds Health Connect, heart rate straps, circuits with 2+ moves, full log history, and backup/CSV export. Free users get a complete timer, and people who train seriously pay once with no subscription. |
| **Music ducking is optional, off by default** | Some people want their music untouched, so it's left off unless they turn it on. |
| **Pace coaching was skipped** | Left out of the improvement list on purpose to keep the app timer-focused. |
| **Crash reports from Play Console Android vitals, not Firebase** | There's no SDK and no extra data collection, so the privacy policy's "no analytics" promise stays true. |
| **Legal text lives in `app/src/main/assets/legal`** | The app and the web pages are built from the same files, so the policy people read is always the one that ships. |
| **No brand names for training plans or partner apps** | "Couch to 5K" is a registered trademark of Active Network, so the preset is "Run/walk starter". Health Connect copy doesn't name other apps, because we can't vouch for them. |
| **Deleting the log is free** | People must be able to erase entries the free 30-day log no longer shows. |
| **Voice options are free** | You can pick any speech voice already on the phone (offline voices are listed first, so cues work in a gym with no signal) and set its speed and pitch. Every change plays a sample. |
| **Coach styles: Plain, Calm, Hype, Drill, Inspirational** | Each style adds a short line after the phase name. The name always comes first, so a half-heard cue still works. Phases under 8 seconds only get the name. Plain is the default. |
| **Inspirational lines are original** | They are written in a motivational-speaker style, but they never use real speakers' names, quotes, catchphrases or voice imitation. That avoids likeness and copyright problems on the Play Store. |
| **Code lives on one branch, no `main` or PR yet** | The owner chose to keep everything on `claude/project-thread-vumkh9` for now. CI still runs on every push. |

## Design review (mobile-taste-skill)

The app was reviewed against [draftbit/mobile-taste-skill](https://github.com/draftbit/mobile-taste-skill),
and the review kept the Pulse Ring look. The Design Score went from B to A and the Slop
Score from A- to A. The fixes were:

- labelled watch controls
- one hero stat with a grouped list on the Log screen
- three corner-radius tokens
- type tokens
- 48dp touch targets
- a short explanation before each permission prompt

The details are in [design-review.md](design-review.md). The standing design rules are in
[MOBILE-DESIGN.md](../MOBILE-DESIGN.md), and that file should be read before any UI change.

## Features, in the order they were built

1. MVP: interval timer, distance goals (GPS and treadmill), warm-up and cool-down, workout builder.
2. Workout-first positioning and the PulseDeck by Wise Wallet Wares name.
3. Pulse Ring design, plus Phase Flood as an option.
4. Confetti finish screen and the workout log.
5. Ready-made workouts, named moves and circuits, weekly goal and streak.
6. Home screen widget, Quick Settings tile, optional music ducking.
7. Share card, backup and restore, CSV export.
8. Health Connect sync, Bluetooth heart rate straps, privacy policy.
9. PulseDeck Pro one-time unlock (Play Billing).
10. Wear OS companion app with phone sync.
11. Play Store readiness: release signing, release workflow, R8 check, store docs.
12. Design review fixes.
13. Voice choice, speed and pitch.
14. Coach styles.

## Still open

- **Nothing has been tested on a real phone or emulator yet.** Install the debug APK from CI
  and check font scaling, TalkBack, keyboard behaviour and the watch's round screen.
- **Two minor design findings are open:** the log's first-load state and the home goal card.
- **Publishing:** add the `PULSEDECK_KEYSTORE_*` secrets, run "Release bundles", and set
  up the store listing (see [release.md](release.md) and
  [play-store-listing.md](play-store-listing.md)).
