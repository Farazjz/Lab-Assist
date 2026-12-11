# Changelog

All notable changes to this project are documented in this file.
The format follows Keep a Changelog; the project uses Semantic Versioning.

## Unreleased

## 1.4.0

### Added

- **Run History (F-1)** — every completed or stopped protocol run is recorded
  automatically: protocol name snapshot, date, planned vs. active time (pauses
  excluded), completed/skipped steps and status. The new History screen (clock
  icon in the home top bar) lists runs newest-first with a detail dialog,
  per-run delete and a guarded "Clear all". History is kept until the user
  clears it. The share action exports the whole history as CSV
  (`date,protocol,status,planned_min,actual_min,notes`) through the Android
  share sheet.
- **Voice notes (F-2)** — during a run, saying "note …", "make a note …",
  "take a note …", "add a note …" (or "یادداشت …") captures everything after
  the trigger as a free-text note anchored to the current step. Notes are
  buffered during the run, stored in the run record at the end and shown in
  the history; the mic banner flashes a "Note saved" confirmation (voice
  confirmation with TTS on, a short beep with TTS off).
- **Materials checklist (F-3)** — protocols can now carry a materials list
  (editable in the protocol editor). Starting a protocol with materials opens
  a pre-run checklist with ephemeral check marks, a live counter, Skip and an
  always-available Start button; the checklist reminds but never blocks. All
  five Open-Protocol library protocols now ship with materials arrays.
- **Quick timers (F-4)** — a new Timers screen (timer icon in the home top
  bar) with four editable presets (Centrifuge 5:00, Quick spin 0:30, Water
  bath 15:00, Incubation 10:00; add/edit/delete freely). One timer at a time
  with pause/resume/restart, a repeating completion alarm with "Stop alarm",
  and the same voice commands as a run (pause, resume, time left, stop).
  Quick timers intentionally never write into the Run History.
- **Farsi (F-5)** — full Persian localization: every screen translated
  (values-fa), RTL layout via `supportsRtl`, and a Language setting (System /
  English / فارسی) in the app settings. The recognizer runs with `fa-IR` when
  the app language is Persian and understands بعدی، توقف موقت، ادامه، تکرار،
  چقدر مانده، یادداشت and the explicit stop forms پایان / متوقف کن / قطع کن.
  Per design, the bare word "توقف" pauses (an accidental stop aborts the run)
  — stopping requires an explicit verb form. Announcements are spoken in
  Persian when the device has Persian TTS data and fall back to English
  (with a settings hint) otherwise. Both languages stay active at once, so
  English commands keep working in the Farsi UI.

### Fixed

- **Back gesture exited the app** — the gesture (or back button) quit the app
  from screens like Protocol library instead of navigating back. Navigation
  now runs through a back stack with a top-level `BackHandler`: back always
  moves inside the app (Library → Home, Editor → discard check → Home,
  Checklist/Timers/History → Home), and Home remains the root.

### Changed

- versionCode 9, versionName 1.4.0.

## 1.3.0

### Added

- **Protocol library (Open-Protocol fetch)** — a second floating button on the
  home screen opens the shared Open-Protocol repository on GitHub
  (github.com/Farazjz/Open-Protocol). The app lists every `.json` protocol
  published there as a card (steps, total time, a preview of the first steps
  and the file name), and one tap on **Add** copies the protocol into your own
  library with fresh ids and creation time. A protocol whose name already
  exists locally shows a disabled "Added" button so it cannot be duplicated by
  accident, and a note lists how many repository files could not be read.
- Five real cell-culture protocols are published in the Open-Protocol library:
  Adherent Cell Passaging (T25), Thawing Cryopreserved Cells (Vial Recovery),
  Cell Counting with Trypan Blue (Hemocytometer), Lipofectamine 3000
  Transfection (24-well) and Immunofluorescence Staining (Adherent Cells).
- The fetch is dependency-free (HttpURLConnection + org.json on
  Dispatchers.IO) and reports no-connection, timeout, GitHub rate limiting,
  an empty repository and malformed files with clear messages; the top bar has
  a Refresh button and error states offer Retry.
- A new "Protocol library" screen with its own back navigation and loading /
  empty / error / ready states.

## 1.2.3

### Fixed

- With TTS enabled the microphone got stuck on "Starting microphone…" for the
  whole run. Two root causes, both fixed: the mic was suspended while the TTS
  engine was still initializing (before it ever became ready), and a
  recognizer recreated right after being destroyed accepted
  `startListening()` silently without ever starting. The mic is now suspended
  only when the announcement actually begins to play, a fresh recognizer is
  given a moment to bind before starting, and a ready-watchdog tears down and
  rebuilds a recognizer that neither became ready nor reported an error, so
  the microphone can no longer wedge permanently.
- The mic on/off chimes are muted. The recognizer plays a start-of-session
  sound every time it (re)starts — every few seconds on every device — which
  made continuous listening feel like beeping at the bench. The media stream
  is muted while the recognizer listens and unmuted for the app's own sounds
  (completion beep, spoken announcements), so the chimes are gone without
  touching the announcement volume.
- The Pause/Repeat/Stop buttons could wrap their labels mid-word ("Paus e",
  "Repe at") past the button edge on narrow screens. Buttons now use tight
  padding and one-line labels, so Pause, Resume, Skip, Repeat and Stop always
  fit.

### Changed

- The voice command list no longer takes a third of the run screen. A compact
  "?" button next to "Voice commands — say the whole phrase" opens the full
  phrase list in a dialog; the banner also shows "Speaking — mic is muted
  during the announcement" while the app is talking.
- The settings "Microphone re-listen delay" chips now wrap onto a second line
  instead of squeezing "Relaxed 2 s" into one letter per line.

## 1.2.2

### Added

- Manual control buttons below the timer: Pause/Resume, Skip, Repeat and
  Stop — the full command set usable with gloved hands or when the microphone
  cannot hear well. The ⋮ menu keeps working as before.
- The complete voice command list is now written at the bottom of the run
  screen (every accepted phrase per command), instead of a single-line hint.
- Settings dialog: app version, developer credit (FarazTech), and a
  "Microphone re-listen delay" selector (Fast 0.4 s / Balanced 0.9 s /
  Relaxed 2 s) so the mic on/off cycling can be tuned manually. The choice
  is persisted and applied to runs immediately.
- "wait" is now a pause command, in addition to "pause", "hold on",
  "wait a second" and "freeze" (it previously had to be part of a longer
  phrase such as "wait a second").

### Fixed

- With TTS enabled the microphone could not hear commands: the recognizer
  kept transcribing the app's own voice — announcement after announcement —
  and a command spoken during or right after an announcement drowned in the
  echo. The microphone is now suspended while the app speaks and handed back
  the instant the announcement queue falls silent, so every silence window
  between announcements is cleanly available for commands.
- A failed TTS utterance previously left the announcement queue stuck: the
  engine never reported idle, keeping voice handling blocked. Utterance
  errors now count as finished, and the "queue fully drained" idle signal
  only fires when every utterance is done.

## 1.2.1

### Fixed

- "pause" is detected again. The strict whole-utterance matching added in
  1.1.1 silently rejected the ways recognizers actually mishear the word —
  "paws", "paused", "pores", "pos", "pors", "pods" and similar — so a spoken
  pause looked like it was never heard. Each command now also accepts a
  curated homophone list, still only as the WHOLE utterance, so background
  conversation stays immune. "stop"/"next"/"resume"/"repeat" gained the same
  treatment ("stops", "nexus", "resumed", "go ahead", "next one", …).
- Commands work again right after normal step announcements. The echo guard
  previously blocked voice input for the speech length + ~3 s after EVERY
  announcement, which swallowed most of the first seconds of a step — the
  moment you naturally try to pause. The guard is now fully armed only when
  an announcement actually contains command-like words ("Paused. The timer is
  frozen.", step instructions mentioning "pause"/"wait"/…); harmless
  announcements (step name + duration) re-open voice commands after 0.5 s.
- The microphone no longer feels like it is switching off. Android's
  recognizer ends each session after a few seconds of silence by design (it
  cannot be kept open without delaying every command by seconds), but the
  restart gap is cut from 0.6-0.9 s to ~0.4 s, so the mic is effectively
  always on and commands said between sessions are far less likely to be
  lost. A brief mic-indicator blink every few seconds remains normal.

### Changed

- Step completion no longer rings a looping alarm. A short beep (~1.5 s)
  plays and the run automatically moves to the next step about 1.8 s after
  the timer reaches zero — no waiting, no "say next". Pausing or stopping
  during the beep still works and takes precedence.
- The completion beep uses the media volume (same stream as the spoken
  announcements) instead of the alarm stream.
- Polite filler phrases can now be multi-word: "can you pause",
  "could you stop the protocol", "would you pause the timer" all parse.

## 1.2.0

### Added

- Step durations can be entered in minutes OR seconds: each step has one
  Duration field with a min/sec unit toggle (decimals like "1.5 min" work)
  and the exact length is shown underneath. Existing protocols migrate
  automatically — whole minutes stay minutes, anything else becomes seconds.

### Fixed

- "stop" now ends the run immediately. The old two-stage confirmation was
  silent when TTS was off, waited 12 s for "confirm"/"cancel" and then
  quietly cancelled itself, so after saying "stop" the run appeared to keep
  going.
- Phantom commands can no longer fire from recognition results that arrive
  without any detected speech in the current listening session — the way
  some recognizer implementations replay stale results when sessions
  restart. Such results are still shown as "Heard: …" but never act.
- A "resume" landing within 2.5 s of a voice pause — and a "pause" within
  2.5 s of a voice resume — is treated as a replay and ignored, so a paused
  run can no longer un-pause itself about a second later.
- The step-complete alarm now rings for 6 s (was 3.5 s) before the run moves
  on, so a "pause" spoken while the completion announcement is still playing
  can be repeated and still land.
- Identical final results within 1.2 s are discarded as replays (was 0.8 s).

### Changed

- Confirmation vocabulary removed: "confirm", "cancel", "yes", "no" and
  "okay" are no longer commands (they only existed for the removed two-stage
  stop), which further shrinks the false-trigger surface.

## 1.1.1

### Fixed

- Voice commands no longer trigger from ordinary conversation. A command is
  accepted only when the whole utterance equals a known phrase (optionally
  wrapped in polite fillers such as "okay pause" or "pause please"). The
  previous keyword matching let sentences like "... then continue with the next
  step ..." fire RESUME/NEXT/STOP on their own — the cause of runs resuming
  after a pause and of phantom stop/next/skip commands, even with TTS
  disabled.
- Microphone restart churn: restarts after each recognition session were spaced
  120-250 ms apart, which produced `ERROR_RECOGNIZER_BUSY` loops, a constantly
  restarting microphone and re-delivered stale final results. Restarts are now
  spaced (600 ms after a result, 900 ms after a quiet timeout, 2 s when the
  recognizer reports busy), only one restart is ever scheduled, and identical
  final results within 800 ms are treated as a replay and ignored.
- Stop confirmation never worked by voice: the recognizer was never told that a
  stop was being confirmed, so "confirm"/"cancel" parsed as nothing. The app
  now parses the confirmation vocabulary in that mode, accepts a repeated
  "stop" as confirmation, and cancels the pending confirmation after 12 s.
- Announcement echo guard now stays armed until the speech engine actually
  finishes (utterance-completion callback) instead of a fixed 2.5 s window
  that could expire while a long step description was still being read.
- Commands are rate-limited to one per 600 ms so a replayed result cannot fire
  the same command twice.

### Changed

- Single risky words are no longer commands: "wait", "hold", "again",
  "forward", "advance", "ok", "yes" and "no" are ignored in normal operation.
  Say "pause", "hold on", "repeat", "next"/"skip" instead; confirmation words
  ("yes", "ok", "no") apply only while a stop confirmation is pending.

## 1.1.0

### Fixed

- A paused run could resume on its own: the speech recognizer returned the
  app's spoken announcement ("Paused. Say resume when you are ready.") as a
  voice command right after the announcement finished, so the word "resume"
  self-triggered. Announcements are now rephrased to contain no command words,
  and a 2.5 s echo-guard ignores all voice commands in the window after any
  announcement.

### Added

- Settings dialog (gear icon on the home screen) with a persisted
  spoken-announcement (TTS) on/off toggle and a dark/light theme toggle.
- Dark "bench" theme with matching status-bar colors; both toggles apply
  immediately and survive app restarts.
- Android 13+ monochrome (themed) launcher icon support.

### Changed

- New, modern adaptive launcher icon: teal gradient background with a rounded
  flask and voice-waveform bars (keeps the previous teal identity).
- Announcement wording: pause/resume/time readouts use "remaining" instead of
  "left" so announcements can never re-trigger voice commands.

### Docs

- Added `AGENTS.md` (project development rules), `PROGRESS.md`, and this
  changelog; README updated for the new settings, theme and echo-guard notes.
