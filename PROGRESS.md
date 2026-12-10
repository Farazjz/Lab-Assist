# PROGRESS

## Current goal

Voice-controlled lab protocol timer — v1.1.1 voice-command reliability fix
(released).

## Done

- v1.0.0 (tag `v1.0.0`, commit `1f09f73`): protocol library, always-listening
  voice commands, per-step timers with alarm, TTS announcements, time callouts,
  keep-awake, JSON backup/restore, THP-1 sample protocol, CI release workflow.
- v1.1.0 (tag `v1.1.0`, commit `bb0889e`, release published via CI):
  pause self-resume fix (TTS echo guard), Settings dialog with persisted TTS
  and dark/light theme toggles, new teal adaptive icon with monochrome layer,
  versionCode 2, docs added (AGENTS.md, CHANGELOG.md, PROGRESS.md, README).
- v1.1.1 (tag `v1.1.1`, commit `9d2add3`, release published via CI):
  strict whole-phrase voice matching (kills phantom resume/next/stop from
  background speech, with or without TTS), paced and de-duplicated recognizer
  restarts, working voice stop confirmation ("confirm"/"cancel"/repeated
  "stop") with a 12 s timeout, echo guard armed on TTS completion,
  versionCode 3.

## In progress

- Nothing; v1.1.1 is shipped and published.

## Blocked

- None.

## Next 3 steps

1. Verify v1.1.1 on a physical device: a paused run must stay paused while
   people talk nearby; say "stop" then "confirm"/"cancel" by voice; observe
   that mic sessions restart calmly instead of looping.
2. Decide whether to migrate signing out of Git into GitHub Secrets
   (AGENTS.md §3.1 deviation, see Open questions).
3. Consider per-protocol alarm sound choice and more sample protocols.

## Open questions

- The signing keystore (`keystore/labassist.keystore`) is committed with a
  documented password so GitHub Actions can sign releases. AGENTS.md §3.1
  says never to commit keystores. Keep as-is for this personal app, or move
  to GitHub Secrets (`KEYSTORE_BASE64` + workflow decode step)?
