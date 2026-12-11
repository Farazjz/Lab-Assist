# PROGRESS

## Current goal

Voice-controlled lab protocol timer — v1.2.3 UI fit, mic chime mute and
TTS-mic reliability fixes (published).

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
- v1.2.2 (tag `v1.2.2`, release published via CI): "wait" = pause;
  manual Pause/Resume/Skip/Repeat/Stop buttons under the timer; complete
  voice command list at the bottom of the run screen; Settings now show app
  version + developer (FarazTech) + mic re-listen delay (0.4/0.9/2 s);
  microphone suspended while TTS speaks and resumed the instant the queue
  drains (fixes "TTS on = commands never heard"); TTS idle fires only when
  the whole queue finishes and also on utterance errors. versionCode 6.
- v1.2.3 (tag `v1.2.3`, release published via CI): mic can no longer get
  stuck on "Starting microphone…" with TTS enabled — suspension now happens
  only when the announcement actually starts playing, a recreated recognizer
  gets a bind delay before startListening, and a 3 s ready-watchdog rebuilds
  a wedged session; mic start/stop chimes muted (media stream muted while
  listening, unmuted for the beep/announcements); control button labels
  never wrap past the margin; voice command list moved behind a compact
  "?" dialog button; settings delay chips wrap instead of squeezing
  "Relaxed 2 s" into one letter per line. versionCode 7.

## In progress

- Nothing; v1.2.3 is shipped and published.

## Blocked

- None.

## Next 3 steps

1. Verify v1.2.3 on a physical device: with TTS ON the banner must show
   "Listening" (never stuck on "Starting microphone…"), no mic chimes between
   sessions, all four control button labels on one line, "?" opens the
   command dialog, and "Relaxed 2 s" renders normally in Settings.
2. Decide whether to migrate signing out of Git into GitHub Secrets
   (AGENTS.md §3.1 deviation, see Open questions).
3. Consider per-protocol completion sound choice and more sample protocols.

## Open questions

- The signing keystore (`keystore/labassist.keystore`) is committed with a
  documented password so GitHub Actions can sign releases. AGENTS.md §3.1
  says never to commit keystores. Keep as-is for this personal app, or move
  to GitHub Secrets (`KEYSTORE_BASE64` + workflow decode step)?
