# PROGRESS

## Current goal

Voice-controlled lab protocol timer — post-v1.0.0 bug fix and settings work
(release v1.1.0).

## Done

- v1.0.0 (tag `v1.0.0`, commit `1f09f73`): protocol library, always-listening
  voice commands, per-step timers with alarm, TTS announcements, time callouts,
  keep-awake, JSON backup/restore, THP-1 sample protocol, CI release workflow.
- Fixed pause self-resume bug (TTS echo guard + announcement rephrasing).
- Added Settings dialog: TTS toggle, dark/light theme toggle (persisted via
  `SettingsStore`, applied app-wide with status-bar sync).
- New adaptive launcher icon (teal gradient, flask + waveform, monochrome
  variant for Android 13 themed icons).
- Version bumped to 1.1.0 (versionCode 2); docs updated (README, CHANGELOG,
  AGENTS.md added to repo root).

## In progress

- Nothing pending; awaiting verification build and v1.1.0 release.

## Blocked

- None.

## Next 3 steps

1. Verify v1.1.0 on a physical device, especially echo-prone scenarios
   (pause during alarm, stop confirmation, long step details read aloud).
2. Decide whether to migrate signing out of Git into GitHub Secrets
   (AGENTS.md §3.1 deviation, see Open questions).
3. Consider per-protocol alarm sound choice and more sample protocols.

## Open questions

- The signing keystore (`keystore/labassist.keystore`) is committed with a
  documented password so GitHub Actions can sign releases. AGENTS.md §3.1
  says never to commit keystores. Keep as-is for this personal app, or move
  to GitHub Secrets (`KEYSTORE_BASE64` + workflow decode step)?
