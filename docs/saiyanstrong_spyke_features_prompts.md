## Prompt 0: Read first, change nothing

```
Read the SaiyanStrong code and give me a short plan. Do not change any files in this step.

I am adding these features to the video analysis (VBT) part of the app:
1. Trim before analysis
2. Live analysis screen (magnifier + live path + progress)
3. Measurement confidence: green / amber / red, with a reason per metric
4. Video-first result screen with a side action rail and a details sheet
5. Speed-coloured bar path
6. Link every analysis to a logged set (set type, weight, PR badge)
7. Duo mode: compare two lifts rep by rep
8. Velocity loss per set + alerts
9. Estimated 1RM from bar speed (load-velocity profile)
10. Weekly / monthly recaps tied to the Power Level system
11. "Report a tracking problem" bundle + privacy audit

Summarise for me:
- Where VideoFrameSource, PlateHubTracker, CameraMotionCompensator, VideoRepDetector,
  LiftPhaseDetector, RepMetrics, the ExoPlayer overlay and the rep card generator live.
- The Room entities for workouts, sets and analyses, and how they relate today.
- The navigation graph for the analysis flow.
- Anything in the list above that already exists, fully or partly.

Then propose the order you would build them in, list open questions, and wait for my OK.
Keep everything in our own dark-crimson theme and Power Level style. Do NOT copy the
layout, icons or texts of any other app.
```

---

## Prompt 1: Trim before analysis

```
Add a trim step between picking a video and tapping the plate.

1. Screen: the video with a timeline strip of thumbnails (one every ~0.5 s) and a range
   selector with two handles. Show the selected length, e.g. "4.2 s of 17.0 s".
2. Default range: the whole video. Add an "Auto" button that runs a quick low-resolution
   pass (every 3rd frame, 320 px wide, frame-difference energy in the lower half of the image)
   and suggests a range from 1.0 s before the first big movement to 1.0 s after the last one.
3. Everything after this step (tap frame, tracking, rep detection, charts, overlay) only uses
   frames inside the range. Store trimStartUs / trimEndUs with the analysis in Room.
4. The plate-tap frame picker only shows frames inside the range.
5. Unit test: on 22778.mp4 the Auto range must contain the lift (8.4 s to 13.3 s) and cut
   most of the setup.
```

---

## Prompt 2: Live analysis screen

```
Replace the plain progress bar during analysis with a live view.

1. Background: the reference frame (the frame where the user tapped the plate), dimmed to ~35%.
2. A circular magnifier (diameter ≈ 40% of the screen width) centred on the tracked point,
   showing the CURRENT frame cropped around the point at 2.5x zoom, with a small dot on the point.
   Update it at most 15 times per second so the UI stays smooth.
3. The bar path drawn live on the reference frame, in reference-frame coordinates
   (the camera-compensated points), so it lines up even when the phone moved.
4. Big percentage, a status line ("Finding the plate…", "Tracking the bar…", "Finding reps…",
   "Calculating…"), an ETA from a moving average of frames per second, and a Stop button.
5. If confidence drops below 0.55 for 5 frames in a row, turn the magnifier ring red and show
   "Lost the plate — tap it again" with a button that pauses, lets the user re-tap the plate
   on the current frame, and continues from there.
6. The tracker must emit its points as a Flow so the UI can collect them; tracking itself
   stays on Dispatchers.Default. Keep the screen awake during analysis.
```

---

## Prompt 3: Measurement confidence (green / amber / red)

```
Add a confidence level to every analysis, and decide per metric what we show.

Compute from CameraMotionCompensator and PlateHubTracker, ONLY between liftOff and the end
of the lowering:
- camShift = max translation of the accepted homographies vs the reference frame, as % of frame width
- rejectedFrac = share of frames with a rejected homography or a LOST track point
- medianInliers = median homography inliers

Level:
- GREEN: camShift < 1% and rejectedFrac == 0
- AMBER: camShift < 8%, rejectedFrac < 10% and medianInliers >= 60
- RED: anything else

Rules per metric:
- Path: always shown.
- Height / ROM, velocity, power, force: GREEN → shown normally; AMBER → shown with an
  "estimated" label; RED → hidden, with the reason under the metric name:
  "The phone moved too much to measure this" or "This needs velocity".
- Power and force need the weight; if the weight is missing: "Add the weight to see this".

UI: a small coloured chip at the top of the result ("Measured", "Estimated", "Path only")
that opens a sheet explaining why and how to film better (fixed phone, side-on, hip height,
whole plate visible, 60 fps).
Store level, camShift, rejectedFrac and medianInliers with the analysis.
Expected: 22778.mp4 → AMBER, 22783.mp4 → GREEN or AMBER. Add both to the regression test.
```

---

## Prompt 4: Video-first result screen

```
Redesign the analysis result screen around the video. Use our own theme.

1. The video plays full screen with the bar path overlay (2–3 px line) and a small dot on the bar.
2. Bottom-left label: lift name · set n/N · set type · weight × reps, plus a PR badge when it is a PR.
3. A vertical action rail on the right with icons + content descriptions:
   playback speed (0.25x / 0.5x / 1x), frame step (long-press = step one frame back/forward),
   trim, Duo compare, share, save to set, delete, measurements.
4. "Details" opens a bottom sheet (half height, draggable to full) with: the confidence chip,
   the key numbers (mean velocity, peak velocity, ROM, sticking point, drift, power), the
   per-rep table and the two stacked charts (height on top, velocity below, one shared time axis).
5. Tapping a rep in the table seeks the video to that rep's liftOff and plays only that rep.
6. Keep the existing charts and metrics code; this is a layout change, not a rewrite.
```

---

## Prompt 5: Speed-coloured bar path

```
Colour the bar path overlay by bar speed.

1. Draw the path as short segments. Colour each segment by |velocity| on a SINGLE-hue ramp
   from a light tint to our full primary crimson (sequential scale, no rainbow).
   Scale: 0 m/s → lightest, the rep's peak velocity → darkest.
2. The lowering phase is drawn thinner (1.5 px) in neutral grey so the lifting phase stands out.
3. A small legend chip in the corner: "slow → fast" with the ramp and the min/max values in m/s.
4. Setting in the measurements sheet: path colour = speed / single colour. Save it in DataStore.
5. The rep card generator uses the same colouring.
```

---

## Prompt 6: Link analyses to logged sets

```
Every video analysis belongs to a logged set.

1. Room: add setId (foreign key to the set, nullable for unsaved analyses) to the analysis entity,
   with a migration. A set can have at most one analysis.
2. Set types: WARMUP, WORK, TOP_SET, BACKOFF (add to the set entity if missing).
3. Starting an analysis from a set pre-fills lift, weight and reps. Starting from the gallery asks
   for lift and weight BEFORE the analysis (weight is required for power, force and PRs).
4. When the analysis finds a different rep count than the logged set, ask:
   "The video shows 4 reps, the set says 5. Update the set?"
5. The workout and history screens show a small video thumbnail on sets that have an analysis;
   tapping it opens the result screen.
6. PR badge: show it when the set is a weight PR for that rep count, or an estimated-1RM PR.
```

---

## Prompt 7: Duo mode (compare two lifts)

```
Add Duo mode to compare two analysed sets or two reps.

1. Entry points: the Duo icon on the result screen ("compare with…"), and long-press on a set in history.
   The picker shows analyses of the same lift, newest first, with weight, date and mean velocity.
   It also allows two reps of the same set (e.g. rep 1 vs rep 5).
2. Alignment: align both clips on liftOff (deadlift, squat) or on the chest touch (bench).
3. Layout: two players stacked (portrait) or side by side (landscape), playing in sync,
   with one shared scrubber and speed control.
4. Ghost path: optionally draw the path of clip B on top of clip A, translated so both
   liftOff points coincide and scaled with each clip's own metersPerPixel.
5. Below the players: one chart of velocity vs bar height with both reps
   (2 series, legend + direct labels), and a delta table:
   mean velocity, peak velocity, ROM, sticking point height, drift, concentric time.
   Show differences as "+0.04 m/s" / "−3 cm", coloured only as text emphasis, not as good/bad.
```

---

## Prompt 8: Velocity loss per set + alerts

```
Add velocity loss tracking.

1. For every set with 2+ reps: velocityLoss = (best rep mean velocity − last rep mean velocity)
   / best rep mean velocity. Show it on the result screen and in the per-rep table header,
   e.g. "Speed loss 18%".
2. Setting per lift: target velocity loss (default 20%). In the LIVE camera mode, when a rep's
   mean velocity falls below best × (1 − target), vibrate and play a short sound, and show
   "Speed loss 21% — end the set?". Never stop the recording automatically.
3. "Change vs last time": compare the set's rep 1 mean velocity with the last analysed set of the
   same lift at the same weight (±2.5 kg), e.g. "+0.03 m/s vs 14 Dec". Show it only if such a set exists.
4. Store velocityLoss with the set for the recaps (Prompt 10).
```

---

## Prompt 9: Estimated 1RM from bar speed

```
Estimate 1RM from a load-velocity profile per lift.

1. Data: for each analysed set use (weight, mean velocity of the FASTEST rep).
   Only GREEN or AMBER analyses from the last 90 days.
2. Fit a least-squares line velocity = a + b × load. Require at least 3 different loads that are
   at least 10% apart; otherwise show "Analyse sets at 3 different weights to unlock this".
3. e1RM = the load where the line reaches the minimum velocity threshold (MVT).
   Default MVT per lift, editable in settings: deadlift 0.15, squat 0.30, bench 0.17,
   overhead press 0.19 m/s. Add a "Learn my MVT" option that uses the user's own logged
   true singles at RPE 10 when there are any.
4. Show the profile chart (points + line), R², the e1RM, and a range of ±1 standard error.
   If R² < 0.8, label it "rough estimate".
5. Do NOT overwrite the program's max automatically. Show it next to the max from the singles
   log as a second opinion: "Speed-based e1RM: 262 kg (singles log: 267 kg)".
```

---

## Prompt 10: Weekly / monthly recaps with Power Level

```
Add recaps that tie training and bar speed to the Power Level system.

1. Weekly (Monday) and monthly (1st of the month) recap screens, generated locally from Room:
   sessions, total sets and volume (kg), PRs, best e1RM per lift and its change,
   average speed loss in work sets, the fastest rep at each weight, and Power Level progress
   (e.g. "Super Saiyan 1 → 2: 64% of the way").
2. A milestone list: first analysed set, first 200 kg deadlift, new e1RM highs, 10 sessions in a month, etc.
   Milestones are defined in a JSON asset so new ones need no code change.
3. A share card per recap in our DBZ style (no real photos of other people, metric units only).
4. A WorkManager job sends a local notification when a new recap is ready. It can be turned off in settings.
```

---

## Prompt 11: Report a tracking problem + privacy audit

```
1. "Report a tracking problem" in the result screen's menu:
   - Build a zip with: the debug CSV (one row per frame), the analysis JSON (settings, tap point,
     scale, confidence, metrics), app version, device model and Android version.
   - Optional checkbox "Include the trimmed video clip" (off by default).
   - Open the Android share sheet so the user can send it by email or any app. No server needed.
2. Privacy audit:
   - List every network call the app makes and every SDK that can send data (analytics, crash
     reporting, Supabase).
   - Make sure videos, frames and health/fitness data never leave the phone unless the user
     shares them or turns on cloud backup.
   - Write a short "Data safety" draft for the Play Store listing from what you found, and a
     one-line privacy note in the analysis screen: "Analysis runs on your phone. Your videos stay on your phone."
3. Run the regression tests for 22778.mp4 and 22783.mp4 after every prompt in this file.
```
