# Housekeeping spec: remove old video code, split big files, stop APK pile-up

Status: decisions in section 3 accepted as the defaults. H1 (v0.104.1), H2 (v0.104.2), H3 (v0.104.3) and H4 (v0.104.4) done, H5 to do. Written 2026-12-23, against v0.104.0.

## 1. Why

Over about 40 sprints the video feature tried many ways of tracking the bar: colour markers, a live camera
session, template matching, TrackerVit, colour re-detection, two-mark and whole-clip tracking. Only one is
used now: tap the plate hub → `PlateHubTracker` (+ `CameraMotionCompensator`, `PlateCircleDetector`) →
`AnalyzeVideoSetUseCase`. The others are still compiled, still in the APK, and still read by Claude Code
every time it opens the video files. That costs build time, APK size and tokens, and makes mistakes more
likely (editing a dead path by accident).

What we get:
- **APK about 34 MB smaller**: `assets/anatomy` (33 MB, only used by the dead `visualizer/` screen) and
  `assets/vittrack` (0.7 MB, only used by TrackerVit).
- **Roughly 5,000–7,000 fewer lines** in the video code, so the video files are cheaper to read.
- **No file over 500 lines** (rule from CLAUDE.md).
- **One real bug fixed**: recording a video in the app still starts with the old *colour marker* calibration
  step, and START RECORDING only unlocks once a colour marker is locked on. The plate tracker needs no
  marker, so this step only gets in the way.
- **No more APKs in the repo folder**: 37 APKs (2.0 GB) sit in the project root, inside OneDrive. Two of them
  (v0.9.0, v0.9.1) are even committed to git.

What does not change: what the user sees in the upload flow, the numbers, the database, backups. No Room
migration in this work.

## 2. Rules for every prompt

- Work on branch `housekeeping`. Commit and push after each prompt so Orest can test on his phone.
- Before deleting a file, grep for its class/function names. If something live still uses it, move the part
  that is used (e.g. into a small helper file) instead of keeping the whole file.
- Delete the unit tests of code you delete. Don't add new tests and don't run tests.
- Check with the compile check from CLAUDE.md only (`assembleGithubDebug compilePlayDebugKotlin`), plus
  `grep -r " lb" app/src` = nothing.
- No behaviour change unless the prompt says so. Moving code between files must not change what it does.
- At the end of each prompt: one short entry in `docs/PROGRESS.md`, update the code map in CLAUDE.md if
  files moved, release a patch version (v0.104.1, v0.104.2, …) so the phone updater picks it up.
- Then write the phone checklist for that prompt (below) in the reply.

## 3. Decisions (Orest, please confirm or change)

1. **Recording in the app: remove the colour-marker calibration step.** RECORD opens the camera and records
   straight away (Preview + Video, as before the marker sprint). The video then goes through the same trim →
   tap the plate → analyse flow as an uploaded video. *Default: yes.*
2. **Keep the gyroscope recording** (`GyroTimeline`, recorded during in-app recording). Nothing uses it now,
   but the research running now may suggest using it to correct camera movement. It's small. *Default: keep.*
3. **Old code is not kept "just in case".** It stays in git history (last commit before this work), so it can
   be brought back. *Default: delete.*
4. **APKs:** move the 37 APKs out of the repo folder to `C:\Users\User\SaiyanStrong-apks\` (outside OneDrive),
   and from now on build release APKs there. Orest can delete that folder whenever he likes. *Default: move,
   not delete.*

## 4. Prompts

### H1 — Recording without marker calibration, remove the live camera session

Goal: in-app recording works like this: Record → Stop → trim screen. Nothing live runs during recording.

Remove from the recording screen and its ViewModel:
- the pre-record calibration step (`calibrating`, `bindCalibration`, `requestCalibrationSample`,
  `CalibrationOverlay`, `CalibrationAdviceBanner`, `CalibrationControls`, `onMarkerCalibrated`,
  "Before you film" tips may stay);
- the live session leftovers: `onLiveResult`, live rep summary / save / discard / share / end session,
  `LockOnTracker`, `LiveTrailOverlay`, `LockOnReticle`, `LiveSessionUi` (0 users), the high-speed toggle and
  `HighSpeedCapabilityChecker`, `StabilityMonitor` + `CameraStability`, `onRetapColor`.
- In `BarPathVideoRecorder`: the ImageAnalysis stream and calibration bind. Keep Preview + VideoCapture, the
  quality fallback, the bind-complete gate, the error reporting, and the gyro recording (decision 2).

Then delete the files nothing uses any more: `BarPathLiveAnalyzer`, `ImageProxyPixels`,
`MarkerCalibrationAnalyzer`, `MarkerColourAdvisor`, `BackgroundClashDetector`, `ColorPatchSampler`,
`LiftPhaseDetector`, `KalmanTracker2D`, `LockOnTracker` (+ their tests).

Phone check:
- Analyse a lift → Record: camera opens, RECORD works without tapping any marker.
- Record 10 s → Stop → trim screen shows the clip → tap the plate → analysis runs → result.
- Upload from the gallery still works.

### H2 — Delete the old trackers

Live path to keep: `PlateHubTracker`, `CameraMotionCompensator`, `PlateCircleDetector`, `VideoFrameSource`,
`BarPathVideoTracker` (interface), `BarPathTrackingRunner`, `AnalyzeVideoSetUseCase` and what they call.

Delete:
- `MarkerlessPlateTracker`, `ColorPlateTracker` (inside `BarPathVideoTracker.kt`);
- in `BarPathFrameTracker`: `trackWithVit`, `trackPlateByRedetection`, `trackPlateTwoMark`,
  `trackPlateWholeClip`, `trackPlateReps`, `trackMarker`, `trackTemplate`, `trackMarkerPair` and the helpers
  only they use. Keep what live code calls (`extractFrameAt`, `videoDimensions`, `readTiming` if still used).
  Move `fillGaps` / `mergeDetections` / `findBlobs` only if live code uses them (`PlateHubTracker` uses
  `fillGaps`) into a small `TrackGaps.kt`;
- `VitBarTracker`, `VitBarTrackerSupport`, the `vittrack` asset and the model copy in `OpenCvInitializer`
  (keep `ensureInitialized`);
- `TemplateMatcher`, `PlateSegmenter`, `RepSegmenter`, `ShakeCompensator`, `MarkerColor*` files,
  `BarPathVideoDecoder` if nothing uses it after this;
- check `AnalyzeBarPathUseCase`, `ConcentricDetector`, `ScaleCorrection`, `TrackedFrame`: delete only if the
  result screen / replay / Duo / rep card no longer need them.
- the tests of everything deleted.

If `BarPathFrameTracker` ends up small, rename it to what it does now (e.g. `VideoFrames`).

Phone check:
- Upload a deadlift clip → trim → tap plate → analysis → same numbers as before on the same clip (note them
  before installing).
- Open a saved analysis from History → video, path and charts show.
- Duo compare and Share rep card still work.

### H3 — Delete other dead code and assets

- `presentation/screens/visualizer/` (5 files, not reachable from any screen) and `assets/anatomy` (33 MB).
- Unused helpers in `BarPathTrackPlaybackContent.kt` (`currentSampleIndex`, `smoothedPathPoints`,
  `loupeSource`) and their tests, if nothing calls them.
- Any other class the compiler or a grep shows as unused in `presentation/screens/barpath/` and
  `util/barpath/`. List them in the reply before deleting.
- Report the new debug APK size (before: about 100 MB).

Phone check:
- App opens, Home, Workout, History, Exercises, Body mechanics, Settings all open.
- One video analysis end to end.

### H4 — Split the files over 500 lines

No behaviour change, only moving code. After H1–H3 some files will already be smaller; split what is still
over 500 lines. Likely:
- `BarPathCaptureViewModel` → keep the ViewModel; move saving/reopening, report/CSV export, Coach summary and
  Duo preparation into helper classes or files.
- `BarPathCaptureScreen` → one file per step (recording, scale/confirm, results).
- `PlateHubTracker` (641) → the template matching core vs the clip/rep adapter.
- `ActiveWorkoutScreen` (631) → move the top bar and exercise card into their own files.

Phone check: one workout with 2 logged sets, one video analysis, open a saved one. Everything as before.

### H5 — APKs out of the repo

- `git rm --cached SaiyanStrong-v0.9.0-debug.apk SaiyanStrong-v0.9.1-debug.apk` (`*.apk` is already in
  `.gitignore`).
- Move all APKs from the repo root to `C:\Users\User\SaiyanStrong-apks\` (decision 4).
- Change the release rule in CLAUDE.md: copy the APK to that folder for `gh release upload`, never into the
  repo root.
- Delete the junk empty files with code-like names in the repo root, if any are left.

No phone check (no app change, no release).

## 5. Done when

- Debug build compiles, no file in `app/src/main` over 500 lines.
- Recording needs no marker; upload and recording both end in a result.
- Same numbers as before on a known clip.
- No APK in the repo folder or in git.
