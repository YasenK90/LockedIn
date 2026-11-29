# LockedIn — Brand Guidelines

v1.0 · 2026-11-29

## The name

**LockedIn** fuses two ideas: being *locked in* — the deep-work state — and
*locking* the apps that keep stealing your attention. One word, both sides of
the deal.

## Messaging

**Mission.** We help people reclaim their attention by locking distraction at
the OS level, so deep work stops depending on willpower.

**Value proposition.** For people who doomscroll when they should be building,
LockedIn is an Android app blocker that makes distraction physically
inconvenient — with Pomodoro sessions, a face-down wall timer, auto-block
schedules, and streaks that make focus feel rewarding.

**Tagline.** *Your attention, reclaimed.*

**Supporting lines** (use sparingly):
- Deep work beats doomscrolling.
- Willpower is a bad strategy. Use a lock.
- Future you is watching what present you does next.

## Voice

| Trait | Meaning | Do | Don't |
|---|---|---|---|
| Confident | Commands, not pleas | "Stay LockedIn." | "Please try not to open…" |
| Dry-witty | One sly line lands better than three | "The phone is a slot machine you carry in your pocket." | Meme-speak, sarcasm at the user |
| Empowering | Future-you framing | "+50 XP — that's the streak alive" | Guilt-tripping |
| Concrete | Real numbers, real time | "Unlocks in 23:14" | Vague reassurance |

Tone shifts: firm-but-warm on block screens, celebratory at milestones,
encouraging-without-judgment when a session ends early ("Ended early —
+40 XP. Tomorrow's streak starts now.").

Never: exclamation-mark spam, shame language, corporate filler.

## Palette

| Token | Hex | Role | Lives in |
|---|---|---|---|
| Ink | `#0B0F14` | Backgrounds (app, banners) | `ui/theme/Theme.kt` → `Bg` |
| Surface | `#121923` / `#1A2330` | Cards, chips | `surface` / `surfaceVariant` |
| Signal Teal | `#2DD4BF` | Primary — actions, timer, lock | `primary` |
| Focus Amber | `#F59E0B` | Accent — streaks, warnings, breaks | `secondary` |
| Indigo Haze | `#818CF8` | Tertiary — charts, gradients | `tertiary` |
| Alert Red | `#F87171` | Destructive actions | `error` |
| Text | `#E6EDF3` / `#8B98A9` | Primary / secondary text | `onSurface` / `onSurfaceVariant` |

The gradient signature is **Signal Teal → Indigo Haze** (used on the focus
ring). Focus Amber is a pinch, never a wash.

## Typography

- **App:** Material 3 default sans; timer numerals use tabular figures
  (`fontFeatureSettings = "tnum"`) so digits don't jitter.
- **Marketing:** bold geometric sans for the wordmark; letterspaced monospace
  for tech tags (`ANDROID · KOTLIN · COMPOSE`).

## Logo rules

1. The padlock always sits inside the focus ring; the amber "focus dot" lives
   at roughly 1–2 o'clock.
2. Wordmark: "Locked" in text color, "In" always Signal Teal.
3. Minimum height 24 px; never recolor the teal; never outline the lock.

## Assets

| File | Purpose |
|---|---|
| `assets/brand/hero-banner.svg` | README hero (1280×320) |
| `assets/brand/social-preview.svg` / `.png` | GitHub social card (1280×640) |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | Adaptive launcher icon |
| `app/src/main/res/drawable/ic_stat_lock.xml` | Notification icon |
