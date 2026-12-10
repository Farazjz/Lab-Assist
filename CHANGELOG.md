# Changelog

All notable changes to this project are documented in this file.
The format follows Keep a Changelog; the project uses Semantic Versioning.

## Unreleased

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
