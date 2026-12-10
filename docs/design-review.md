# PulseDeck design review (mobile-taste-skill)

PulseDeck by Wise Wallet Wares is a workout timer first, with running as a secondary
mode. This review ran the `mobile-design-review` flow from
[draftbit/mobile-taste-skill](https://github.com/draftbit/mobile-taste-skill) in fix mode.
The skill targets React Native; its rules were applied to the Compose code as-is
(tells, rubric categories, scoring math). The Pulse Ring look was kept.

**Static pass only.** No emulator or device can run in this environment, so nothing was
checked on screen. See "Not verified" below.

## Scores

| | Before | After |
|---|---|---|
| Design Score | **B** (mean 3.55, capped at B by one open high finding) | **A** (4.0) |
| AI Slop Score | **A-** (3.65) | **A** (4.0) |

| Category | Before | After |
|---|---|---|
| Navigation | A | A |
| Anatomy | A- | A |
| Typography | A- | A |
| Colour & icons | A- | A |
| Surfaces | C+ | A |
| States | A | A |
| Interaction | C+ | A |
| Forms | A | A |
| Performance | A | A |
| Copy | A | A |

Polish findings are listed but don't move the score (skill rule). An A here means the
code has none of the catalogued template patterns. It is not proof the screens look
right on a phone.

## Findings fixed (one commit each, `style(design): FINDING-NNN`)

| ID | Impact | What was wrong | Fix |
|---|---|---|---|
| 003 | high | Watch Pause/Skip/Stop were text glyphs with no labels for TalkBack | Material icons with content descriptions |
| 001 | medium | Log summary was four equal stat tiles | One hero count in lime, the rest on one quiet line |
| 002 | medium | Every log entry was its own card | One grouped surface with hairline dividers |
| 004 | medium | ♥ ✓ ▶ used as icons | Words ("bpm") and a real check icon |
| 005 | medium | 12 different corner radii | Three shape tokens: Card 20, Tile 16, Pill |
| 006 | medium | Font sizes typed per screen | Type tokens: FigureSize, PhaseLabelStyle, ButtonLabelStyle |
| 007 | medium | Preset start button was 40dp | 48dp |
| 008 | medium | System permission prompts appeared cold | Short primer first (why location, why notifications), once per run, with "Start without" |
| 009 | polish | En-dashes in dates and widget text | Plain hyphens and words |
| 010 | polish | Inline hex on the home card border | `PulseColors.LimeEdge` token |
| 011 | polish | Exclamation marks in purchase messages | Plain statements |
| 014 | polish | No design commitments file | [MOBILE-DESIGN.md](../MOBILE-DESIGN.md) |

## Still open (polish, not scored)

- **012 States.** The log shows an empty frame for the first Room read. It is a local
  read that usually finishes in one frame, so a spinner would flash. Revisit if it is
  visible on a low-end device.
- **013 Surfaces.** The weekly goal card adds a fourth card to Home. Fold it into the
  hero card if Home starts to feel stacked.

## Hits reviewed and kept on purpose

- Quick Tabata glow gradient: the single signature element on Home.
- Dark-only theme: a product decision for a gym screen.
- Finish screen stat tiles: a summary where every number matters equally.
- "Congrats!" on the finish screen: requested by the owner.
- Phase Flood's red work colour: a phase colour on an optional screen, not a progress or
  error colour.
- 36dp icon inside the 88dp workout buttons: the touch target is the button.

## Not verified (no device reachable)

Keyboard behaviour in the builder and log sheet, 1.3x and 2x font scale, edge-to-edge
insets, TalkBack reading order, log scroll performance on a long history, and Wear OS
round-screen clipping. Check these on the CI debug APK.

Baseline for the next run: [design-baseline.json](../design-baseline.json).
