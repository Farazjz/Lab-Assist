# Lab Assist

A voice-controlled Android protocol runner for the laboratory bench. Build your
cell-culture or lab protocols as a list of timed steps, start a run, put the
phone on the bench and keep **both hands on your work**: the app speaks each
step aloud, counts down with a huge timer, plays a short beep when a step
finishes and moves on automatically, and you control everything with your
voice.

## Features

- **Protocol library** — create, edit, reorder and delete protocols; each
  protocol is a list of steps with name, spoken instructions and a duration
  you can enter in minutes or seconds.
- **Protocol library (fetch from GitHub)** — besides manual adding, the
  floating "Protocol library" button lists ready-made protocols published in
  the shared [Open-Protocol](https://github.com/Farazjz/Open-Protocol)
  repository; tap **Add** to copy one into your own library with a single tap.
- **Guided run** — each step announces itself with text-to-speech, shows a
  giant countdown, beeps for about 1.5 s when time is up, and automatically
  starts the next step.
- **Voice control (always listening during a run)** — say the command on its
  own; it is matched as a whole phrase, never as a keyword inside a longer
  sentence, so ordinary bench conversation cannot trigger it.
  | Say | Effect |
  |---|---|
  | “next” / “skip” / “go on” | jump to the next step immediately |
  | “pause” / “wait” / “hold on” / “freeze” | freeze the countdown (stops the completion beep) |
  | “resume” / “continue” / “unpause” | continue the countdown |
  | “repeat” / “say again” | re-read the current step and time left |
  | “time left” / “how long” | speak the remaining time |
  | “stop” | stop the run immediately |

  Short commands are misheard by recognizers surprisingly often — “pause”
  comes back as “paws”, “paused”, “pores” or “pos” — so those homophones are
  accepted too, as long as they are the whole utterance. You can also wrap a
  command in polite phrases like “okay pause”, “pause please” or
  “can you pause”.
- **Time callouts** — spoken “2 minutes remaining”, “1 minute…”, “30 seconds…”,
  “10 seconds” for steps long enough to need them.
- **Buttons, no voice needed** — Pause/Resume, Skip, Repeat and Stop sit right
  below the timer, and the ⋮ menu repeats them; a compact "?" button next to
  the "Voice commands" line opens the full phrase list in a dialog.
- **Settings** (top-right gear icon) — spoken-announcement (TTS) on/off toggle,
  dark/light theme toggle, microphone re-listen delay (Fast / Balanced /
  Relaxed), JSON backup/restore, plus app version and developer credit
  (FarazTech). Choices are saved immediately and survive app restarts.
- **Dark theme** — a dedicated dark “bench” palette; the status bar follows the
  theme, and Android 13+ themed (monochrome) launcher icons are supported.
- **Keep awake** — the screen never sleeps while a protocol is running.
- **Sample protocol** — a detailed 8-step THP-1 subculture protocol (50 min)
  ships with the app and is fully editable.

## Screens

1. **Home** — protocol cards (tap a card to start a run, pencil to edit, bin to
   delete, floating “+ New protocol” button).
2. **Editor** — protocol name plus one card per step (name, duration with a
   min/sec unit toggle, spoken instructions), with reorder and delete
   controls.
3. **Run** — step title, spoken instructions, giant timer, progress bar and
   step dots, a button row (Pause/Resume · Skip · Repeat · Stop), live
   microphone banner (“Listening… / Speaking — mic muted / Heard: …”), a "?"
   button with the complete voice command list, and a ⋮ menu as a backup for
   voice control.
4. **Protocol library** — cards for every protocol published in the
   Open-Protocol repository (steps, total time, first steps, file name) with
   an Add button; a refresh icon re-fetches, connection problems show Retry.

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
git tag v1.3.0
git push origin v1.3.0
```

## Install on your phone

Transfer `app-release.apk` (or the APK from the GitHub Release) to the phone,
tap it, and allow “install from unknown sources” when prompted. Android 8+ is
required (minSdk 26).

## Permissions

- **Microphone** — voice commands during a run. Nothing is recorded or stored;
  audio goes straight to the device speech recognizer.
- **Internet** — the stock Android speech recognizer may use Google's cloud
  service, and the Protocol library fetch downloads the shared protocols from
  GitHub. If your device supports offline recognition, voice works offline
  too.

## Notes & limits

- Speech recognition uses the built-in Android recognizer (Google app). On
  devices without it the app shows a clear error instead of failing silently.
- **Commands are strict on purpose.** The whole utterance must be a command
  phrase (optionally with a polite filler, e.g. “okay pause”, “pause please”).
  Sentences that merely contain the word — “... then continue with the next
  step ...” — are ignored. This is what stops a paused run from resuming or
  steps from skipping because of background talk, with or without TTS.
- **Microphone sessions restart regularly.** The stock recognizer ends every
  listening session after a few seconds of silence — that is how Android's
  speech recognition is designed, and there is no way to keep one session
  alive without also delaying every command by seconds. The app restarts
  listening right away; the delay between sessions is user-selectable in
  Settings (Fast 0.4 s / Balanced 0.9 s / Relaxed 2 s), so the periodic
  mic-indicator blink can be tuned manually.
- **Mic on/off chimes are muted.** The recognizer plays its own start-of-
  session sound every time it (re)starts; the app mutes the media stream
  while it listens and unmutes it for the app's own sounds (completion beep,
  announcements), so the bench is not beeped at every few seconds.
- **Echo guard & TTS mic mute** — while an announcement is speaking the
  microphone is suspended (the recognizer would otherwise transcribe the
  app's own voice instead of you), and it is handed back the instant the
  app falls silent. For a short grace period after announcements that contain
  command-like words, voice commands are still ignored — this prevents the
  app's own voice from ever pausing, resuming or stopping the run by itself.
  Commands you speak while an announcement is playing cannot be heard — say
  them in the silence afterwards, or tap the buttons. A ready-watchdog also
  rebuilds the recognizer if a session ever wedges, so the microphone cannot
  get stuck on "Starting microphone…".
- **Speech-activity guard** — a recognition result only acts as a command if
  the current listening session actually detected speech. Stale results that
  some recognizers replay when a session restarts are shown as “Heard: …”
  but never act.
- **Pause/resume lockout** — for 2.5 s after a voice pause, a “resume” is
  ignored (and vice versa), so a replayed result cannot undo the command you
  just gave.
- If the microphone engine ever stalls, tap the red listening banner to restart
  it, or use the ⋮ menu.
- This app is an organizational timer — it does not validate lab safety or
  protocol correctness. Follow your institution's SOPs.

## Tech stack

Kotlin, Jetpack Compose (Material 3), AndroidViewModel, SpeechRecognizer,
TextToSpeech, ToneGenerator completion beep, org.json persistence — no
third-party dependencies beyond AndroidX, so builds stay fast and reproducible.

Package: `com.farazjz.labassist` · version 1.3.0 · minSdk 26 / targetSdk 34.

Developer: FarazTech.

## Development rules

`AGENTS.md` in the repository root is the project-level source of truth for
anyone (human or agent) working on this codebase: session startup, scope
control, secret handling, verification checklist and release workflow.
