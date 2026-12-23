# PulseDeck design commitments

PulseDeck by Wise Wallet Wares is a **workout timer first**. Running with distance goals
(outdoor GPS or treadmill) is a secondary mode. Read this file before any UI change; it
is the design source of truth. Refresh it when a commitment changes, don't regenerate it.

## App Read

```
APP READ: fitness interval/workout timer for people training alone, glanceable at arm's
length mid-set, dark high-contrast language, Compose Material 3 with custom tokens.
platforms: Android phone first-class · Wear OS companion · no iOS/web
posture: unified-brand (Pulse Ring), dark-only by decision
```

Context of use: phone propped on the floor or a bench, sweaty hands, one glance between
reps. That is why the figures are huge, the controls are 88dp on the workout screen and
nothing important hides behind a gesture.

## Nav Read

```
Home (root) ─ Builder(workoutId?, presetId?)
            ─ Workout (also reached from the notification, widget and watch)
            ─ Log
            ─ Settings ─ Pro
```

Single stack (Navigation 3), no bottom tabs. Four destinations off Home do not justify
a tab bar, and the workout screen must own the whole display.

## Dials

| Dial | Value | Why |
|---|---|---|
| DESIGN_EXPRESSION | 6 | Branded ring and lime accent, but Material components and system back. |
| MOTION_INTENSITY | 4 | Ring sweep, phase colour cross-fade, confetti on finish only. Confetti is skipped when system animations are off. |
| VISUAL_DENSITY | 3 | One hero figure per screen. Mid-workout must read from two metres. |

## Tokens (ui/theme/Theme.kt)

- **Colour.** Ink, InkSoft, Surface, SurfaceHigh, Border, Lime `#C6F432` (work, primary
  accent, the only accent), Blue `#3D8BFF` (rest), LimeWash, LimeEdge. No inline hex in
  screens.
- **Field borders.** `FieldBorder` `#7A828C`, at least 4:1 on every surface. Don't use the quiet `Border` tones for text fields.
- **Shape.** `PulseShapes.Card` 20dp, `Tile` 16dp, `Pill` 50%. No other radii.
- **Type.** Material type scale for text; `FigureStyle` (condensed, tabular) for numbers;
  `FigureSize.Tile` 28sp and `Hero` 44sp; `PhaseLabelStyle`, `ButtonLabelStyle`. Display
  numbers on the timer (52 to 72sp) are deliberate one-offs.
- **Touch.** 48dp minimum everywhere; workout controls 88dp.

## Standing decisions

- Pulse Ring (Option 1) is the look. Do not apply the Wise Wallet Wares design system;
  the brand appears as the name only.
- Phase Flood (Option 2) is an optional workout screen (Settings > Workout screen).
  Its own palette: work red `#D63324` (darkened from `#E8402F` so white labels pass WCAG AA), rest teal `#0F7C78`, warm-up/cool-down yellow
  `#FFD23F`. Red there is a phase colour, not a progress or error colour.
- The Quick Tabata glow on Home is the one gradient in the app. Don't add another.
- Builder type order: Workout, Outdoor GPS, Treadmill.
- Lists are one grouped surface with hairline dividers, not a card per row.
- Summaries lead with one hero metric; secondary stats go on one quiet line.
- Icons are Material Symbols, never text glyphs. Copy is plain, no exclamation marks
  except the finish screen's "Congrats!" (asked for by the owner).
- Ask for a runtime permission only after a short in-app primer says why.
