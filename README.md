# Lab Assist

A voice-controlled Android protocol runner for the laboratory bench. Build your
cell-culture or lab protocols as a list of timed steps, start a run, put the
phone on the bench and keep **both hands on your work**: the app speaks each
step aloud, counts down with a huge timer, rings an alarm when a step finishes,
and you control everything with your voice.

## Features

- **Protocol library** — create, edit, reorder and delete protocols; each
  protocol is a list of steps with name, spoken instructions and a
  minutes/seconds timer.
- **Guided run** — each step announces itself with text-to-speech, shows a
  giant countdown, and rings the alarm when time is up, then automatically
  moves to the next step.
- **Voice control (always listening during a run)** —
  | Say | Effect |
  |---|---|
  | “next” / “skip” / “go on” | jump to the next step immediately |
  | “pause” / “wait” / “hold on” | freeze the countdown (silences the alarm) |
  | “resume” / “continue” / “unpause” | continue the countdown |
  | “repeat” / “say again” | re-read the current step and time left |
  | “time left” / “how long” | speak the remaining time |
  | “stop” | asks for confirmation, then say “confirm” / “cancel” |
- **Time callouts** — spoken “2 minutes remaining”, “1 minute…”, “30 seconds…”,
  “10 seconds” for steps long enough to need them.
- **Settings** (top-right gear icon) — spoken-announcement (TTS) on/off toggle,
  dark/light theme toggle, and JSON backup/restore. Both toggles are saved
  immediately and survive app restarts.
- **Dark theme** — a dedicated dark “bench” palette; the status bar follows the
  theme, and Android 13+ themed (monochrome) launcher icons are supported.
- **Keep awake** — the screen never sleeps while a protocol is running.
- **Sample protocol** — a detailed 8-step THP-1 subculture protocol (50 min)
  ships with the app and is fully editable.

## Screens

1. **Home** — protocol cards (tap a card to start a run, pencil to edit, bin to
   delete, floating “+ New protocol” button).
2. **Editor** — protocol name plus one card per step (name, min/sec, spoken
   instructions), with reorder and delete controls.
3. **Run** — step title, spoken instructions, giant timer, progress bar and
   step dots, live microphone banner (“Listening… / Heard: …”), and a small
   ⋮ menu with Pause / Resume / Skip / Stop as a backup for voice control.

## Building

### Android Studio
Open the project folder, let it sync, then **Build ▸ Generate Signed App
Bundle / APK** or simply run the release variant. The signing keystore is
committed at `keystore/labassist.keystore` (alias `labassist`, password
`labassist2024`) so release builds work out of the box. For a production
release, regenerate your own keystore and update `app/build.gradle.kts`.

### Command line
```bash
./gradlew assembleRelease
# output: app/build/outputs/apk/release/app-release.apk
```

### GitHub Actions
The included workflow (`.github/workflows/build.yml`) builds the signed APK on
every `v*` tag push or manual dispatch and attaches it to a GitHub Release.
Just push a tag:

```bash
git tag v1.0.1
git push origin v1.0.1
```

## Install on your phone

Transfer `app-release.apk` (or the APK from the GitHub Release) to the phone,
tap it, and allow “install from unknown sources” when prompted. Android 8+ is
required (minSdk 26).

## Permissions

- **Microphone** — voice commands during a run. Nothing is recorded or stored;
  audio goes straight to the device speech recognizer.
- **Internet** — the stock Android speech recognizer may use Google's cloud
  service. If your device supports offline recognition, voice works offline
  too.

## Notes & limits

- Speech recognition uses the built-in Android recognizer (Google app). On
  devices without it the app shows a clear error instead of failing silently.
- **Echo guard** — after every spoken announcement the app ignores the
  microphone for ~2.5 s while the recognizer returns its final result for the
  announcement. This prevents the app's own voice from ever pausing, resuming
  or stopping the run by itself; if you speak immediately after an
  announcement, say the command again once the announcement has fully ended.
- If the microphone engine ever stalls, tap the red listening banner to restart
  it, or use the ⋮ menu.
- This app is an organizational timer — it does not validate lab safety or
  protocol correctness. Follow your institution's SOPs.

## Tech stack

Kotlin, Jetpack Compose (Material 3), AndroidViewModel, SpeechRecognizer,
TextToSpeech, MediaPlayer alarm, org.json persistence — no third-party
dependencies beyond AndroidX, so builds stay fast and reproducible.

Package: `com.farazjz.labassist` · version 1.1.0 · minSdk 26 / targetSdk 34.

## Development rules

`AGENTS.md` in the repository root is the project-level source of truth for
anyone (human or agent) working on this codebase: session startup, scope
control, secret handling, verification checklist and release workflow.
