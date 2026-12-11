# PROGRESS

## Current goal

Voice-controlled lab protocol timer — v1.3.0 Open-Protocol library fetch
(feature complete locally; push + release pending GitHub credentials).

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
- v1.3.0 (commit + tag created locally this release): "Protocol library"
  fetch feature — second floating button on Home opens a new Library screen
  that lists every .json protocol in the public Open-Protocol repository
  (github.com/Farazjz/Open-Protocol) via the GitHub contents API and copies
  a chosen protocol into the local library with fresh ids (`addImported`);
  name-based "Already added" guard, Refresh, loading/empty/error states with
  Retry; dependency-free HttpURLConnection + org.json on Dispatchers.IO;
  five real cell-culture protocols (passaging, thawing, counting, Lipofectamine
  3000 transfection, IF staining) written into the Open-Protocol repository.
  versionCode 8.

## In progress

- Pushing v1.3.0 and publishing the release (blocked, see below).

## Blocked

- No GitHub credentials in this environment (no `GITHUB_TOKEN`, no
  authenticated `gh`, no stored `~/.git-credentials`), so `git push` to
  `Farazjz/Lab-Assist`, the initial push of `Farazjz/Open-Protocol`, and the
  CI release cannot run. Everything is prepared locally: lab-assist commit +
  tag `v1.3.0`, and a git repo for Open-Protocol with 5 protocol files +
  README at its root.

## Next 3 steps

1. Push `main` and tag `v1.3.0` to `Farazjz/Lab-Assist` — CI builds the APK
   and publishes the Release automatically (workflow `build.yml`).
2. Push the Open-Protocol repository (5 protocol .json files + README at the
   root of the default branch `main`).
3. Verify in the app: "Protocol library" lists the 5 protocols and Add copies
   one into the local library.

## Open questions

- The signing keystore (`keystore/labassist.keystore`) is committed with a
  documented password so GitHub Actions can sign releases. AGENTS.md §3.1
  says never to commit keystores. Keep as-is for this personal app, or move
  to GitHub Secrets (`KEYSTORE_BASE64` + workflow decode step)?


## 1.4.0 (2026-12-11)

- Implemented all five approved features from the v1.4.0 plan: Run History
  (`RunsRepository` + `HistoryScreen`, CSV export via share sheet), Voice
  Notes (prefix capture + buffered into the run record), Materials Checklist
  (`Protocol.materials` + `ChecklistScreen`, ephemeral ticks), Quick Timers
  (`TimerViewModel` + `TimersScreen`, presets in `SettingsStore`) and Farsi
  (values-fa, RTL, fa-IR recognizer, Persian announcements with English TTS
  fallback, `AppLang` setting).
- Fixed the back gesture: navigation runs through a back stack + top-level
  `BackHandler`, so back never exits the app from Library/History/Timers/
  Checklist/Editor; Home stays the root.
- Open-Protocol library JSONs gained materials arrays (11/8/10/12/10 lines).
- Parser verified with a 45-case harness (English + Persian + echo gates).
- Release: tag `v1.4.0` (versionCode 9), built locally as
  `LabAssist-v1.4.0.apk` and via GitHub Actions on tag push.
