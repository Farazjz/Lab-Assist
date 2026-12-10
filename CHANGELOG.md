# Changelog

All notable changes to this project are documented in this file.
The format follows Keep a Changelog; the project uses Semantic Versioning.

## Unreleased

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
