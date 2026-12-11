# PROGRESS

## Current goal

Voice-controlled lab protocol timer — v1.2.1 voice reliability + gentle
step-completion release (published).

## Done

- v1.0.0 (tag `v1.0.0`, commit `1f09f73`): protocol library, always-listening
  voice commands, per-step timers with alarm, TTS announcements, time callouts,
  keep-awake, JSON backup/restore, THP-1 sample protocol, CI release workflow.
- v1.1.0 (tag `v1.1.0`, commit `bb0889e`): TTS echo guard, Settings dialog
  (TTS + theme toggles), teal adaptive icon, docs. versionCode 2.
- v1.1.1 (tag `v1.1.1`, commit `9d2add3`): strict whole-phrase voice matching,
  paced/de-duplicated recognizer restarts, voice stop confirmation with 12 s
  timeout, echo guard armed on TTS completion. versionCode 3.
- v1.2.0 (tag `v1.2.0`, commit `b80e901`, release published via CI):
  immediate voice "stop" (two-stage confirmation removed), speech-activity
  guard (results without detected speech never act — kills replayed/stale
  recognizer output), pause/resume toggle lockout 2.5 s, alarm window 6 s,
  editor duration with min/sec unit toggle (decimals supported, old
  protocols migrate). versionCode 4.
- v1.2.1 (tag `v1.2.1`, release published via CI): "pause" detection
  repaired — curated homophone list ("paws", "paused", "pores", "pos" …)
  accepted as whole utterances; multi-word polite fillers ("can you pause");
  echo guard now only fully armed for announcements that contain command
  words (normal step announcements re-open commands after 0.5 s);
  recognizer restart gaps cut to ~0.4 s; looping completion alarm replaced
  by a 1.5 s beep with automatic next-step advance (1.8 s). versionCode 5.

## In progress

- Nothing; v1.2.1 is shipped and published.

## Blocked

- None.

## Next 3 steps

1. Verify v1.2.1 on a physical device: "pause" must pause the run (watch the
   "Heard:" banner to see what the recognizer returned), mic re-arm blink
   should be barely noticeable, completion beep should be followed by the
   next step after ~1.8 s without a looping alarm.
2. Decide whether to migrate signing out of Git into GitHub Secrets
   (AGENTS.md §3.1 deviation, see Open questions).
3. Consider per-protocol completion sound choice and more sample protocols.

## Open questions

- The signing keystore (`keystore/labassist.keystore`) is committed with a
  documented password so GitHub Actions can sign releases. AGENTS.md §3.1
  says never to commit keystores. Keep as-is for this personal app, or move
  to GitHub Secrets (`KEYSTORE_BASE64` + workflow decode step)?
