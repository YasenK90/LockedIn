<p align="center">
  <img src="assets/brand/hero-banner.svg" alt="LockedIn — your attention, reclaimed" width="100%">
</p>

# LockedIn

<p align="center">
  <a href="https://github.com/YasenK90/LockedIn/actions/workflows/build.yml"><img src="https://github.com/YasenK90/LockedIn/actions/workflows/build.yml/badge.svg" alt="Build status"></a>
  <img src="https://img.shields.io/badge/license-MIT-2DD4BF?style=flat-square" alt="License: MIT">
  <img src="https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?style=flat-square" alt="Platform: Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-2.0-8B5CF6?style=flat-square" alt="Kotlin 2.0">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square" alt="Jetpack Compose Material 3">
  <img src="https://img.shields.io/badge/privacy-100%25%20local-F59E0B?style=flat-square" alt="100% local, no tracking">
</p>

> **Your attention, reclaimed.**
> LockedIn locks your doomscrolling apps while you work — with a Pomodoro
> engine, a face-down "wall timer", auto-block schedules, screen-time stats and
> a streak system that makes focus feel rewarding.

---

## Why

Willpower loses to infinite scroll. Every time.

LockedIn doesn't ask you to *want* to focus — it makes distraction physically
inconvenient. When a blocked app opens during a focus window, it gets covered
by a full-screen interstitial in under a second. You can grind the back button
all you like; the app is locked until the timer says otherwise. And because
every resisted attempt is counted, resisting starts to feel like a win instead
of a loss.

Everything runs locally. No accounts, no analytics, no network calls.

## ✨ Features

| | |
|---|---|
| 🔒 **App blocking engine** | Accessibility service intercepts blocked apps instantly — never reads screen content. Per-app modes: **Sessions** or **24/7** |
| ⏱ **Quick focus** | Lock everything for 15–180 minutes with a live countdown ring |
| 🍅 **Pomodoro** | Configurable work / short break / long break cycles and rounds, with auto phase transitions |
| 📵 **Wall timer** | Face-down commitment: pick the phone up mid-focus and get a full-screen warning |
| 🗓 **Schedules** | Recurring auto-block windows (days of week + time range) that run without a timer |
| 📊 **Stats** | 7-day screen-time chart, top apps today, blocked-attempt counter, session history |
| 🏆 **Gamification** | XP per focused minute, levels, daily streaks, 14 achievements (Gatekeeper, Zen Mode, Iron Will…) |
| 🧘 **Block screen styles** | Countdown / motivational quote / animated breathing circle |
| 🛡 **Strict mode** | Removes the "I need this app for 60 seconds" escape hatch. Maximum commitment |

## 📲 Install

Grab the APK from the [latest CI build artifact](https://github.com/YasenK90/LockedIn/actions/workflows/build.yml)
(available on every `main` push), or build it yourself:

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

**First-run permission checklist** — the app walks you through these with
banners on Home:

1. **Accessibility service** — `Settings → Accessibility → LockedIn`. Without
   it nothing gets blocked. It only observes which app is in the foreground.
2. **Usage access** — powers the screen-time charts and per-app usage.
3. **Notifications** — the live countdown, completion alerts and wall-timer
   warnings.

## 🖼 Screenshots

> 🚧 Coming soon — the app is a native Android build; screenshots will land
> here once hardware capture is set up. Until then, imagine a very confident
> dark UI with a big teal countdown ring.

## 🧠 How it works

```mermaid
flowchart LR
    A[Accessibility Service] --> S[(BlockingState)]
    W[Schedule Worker] --> S
    T[Timer Service] --> S
    P[Proximity Sensor] --> T
    S -->|blocked app launch| O[Block Overlay]
    R[(Room DB)] --> S
    D[(DataStore)] --> S
    U[Compose UI] --> T
```

- **`FocusAccessibilityService`** watches window-change events; when a blocked
  app surfaces during a lock window it launches the overlay in milliseconds —
  and a 5-second safety loop re-blocks if a grace period expires while you're
  still inside the app.
- **`FocusTimerService`** is a foreground service that ticks the countdown,
  advances Pomodoro phases and listens to the proximity sensor for the wall
  timer.
- **`ScheduleWorker`** evaluates auto-block windows every 15 minutes; the
  accessibility service makes the final call so windows can't silently expire.
- **`BlockingState`** is the tiny in-memory decision core — zero I/O on the hot
  path.

## 🛠 Build from source

Requirements: JDK 17–21 (CI uses Temurin 21), Android SDK with platform 35.

```bash
git clone https://github.com/YasenK90/LockedIn
cd LockedIn
./gradlew assembleDebug        # APK → app/build/outputs/apk/debug/
```

`local.properties` is not committed — point `sdk.dir` at your SDK or set
`ANDROID_HOME`. The project builds clean with `./gradlew assembleDebug`.

## 🗺 Project layout

```
app/src/main/java/com/lockedin/app/
├── core/BlockingState.kt          # hot-path blocking decisions
├── data/
│   ├── StateStore.kt              # DataStore: session/schedule/settings state
│   ├── Repo.kt                    # sessions, schedules, XP, achievements
│   └── db/                        # Room: blocked apps, sessions, attempts…
├── service/
│   ├── FocusAccessibilityService.kt
│   ├── FocusTimerService.kt       # countdown FGS + pomodoro + flip sensor
│   ├── ScheduleWorker.kt
│   └── BootReceiver.kt
├── blocking/BlockOverlayActivity.kt
├── stats/UsageStatsHelper.kt
├── gamification/Gamification.kt
└── ui/                            # theme, components, 7 screens
```

## 🧭 Roadmap ideas

- [ ] Release signing + F-Droid / Play publishing
- [ ] Per-app daily time budgets ("30 min of X, then it's gone")
- [ ] Distraction reports ("you tried TikTok 14 times during deep work")
- [ ] Widget + Wear OS glance timer
- [ ] Offline-first backup/export

## 🤝 Contributing

Issues and PRs welcome — look for `good first issue`. Keep PRs focused; run
`./gradlew assembleDebug` before pushing.

## ⚖️ License

[MIT](LICENSE) © Yasen Khaled

<p align="center">
  <sub><i>Deep work beats doomscrolling.</i></sub>
</p>
