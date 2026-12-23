# Measurement accuracy spec: right scale, steadier camera, honest numbers

Status: accepted, all 5 decisions in section 3 as the defaults. M1 (v0.105.0), M2 (v0.106.0), M3 (v0.107.0) M4 (v0.108.0) and M5 (v0.110.0) done. Written 2026-12-23, after `docs/housekeeping_spec.md` (do housekeeping
first). Evidence: `docs/vbt_accuracy_research.md` (two independent research passes agreed on every item here).

## 1. Why

The research found that the tracker is no longer the weak spot. The most accurate phone app studied
(Qwik VBT: 0.01–0.04 m/s from motion capture, Renner et al. 2024) works like ours: side view, a plate of
known size as the ruler, a tap from the user. The bigger errors are geometric:

1. **Scale under camera yaw.** `PlateCircleDetector` uses the plate's *horizontal* diameter. That is right
   when the phone is above/below the bar (pitch), but when the phone is turned off the bar's axis (yaw), the
   horizontal axis shrinks and every speed and ROM reads too high by 1/cos θ: +1.5% at 10°, +6.4% at 20°,
   +15.5% at 30°. The long axis of the plate ellipse is the true diameter in both cases. (Geometry, not a
   published validation; the phone check below tests it.)
2. **Pitch makes vertical travel look shorter** by the same factor as the plate's height (−1.5% at 10°,
   −6% at 20°). Not corrected today.
3. **Rep start/end are snapped to a sample.** At 30 fps one sample is 33 ms, which is 3–7% of a concentric.
4. **Peak velocity is over-smoothed.** The 0.3 s Savitzky-Golay window suits the path and rep detection but
   flattens peaks. Metric found the same and gained 17% on peak error by fixing it.
5. **Camera compensation trusts the wrong background.** The mask (a band up to 60% of the frame width)
   hides the rack uprights and bench next to the bar, which are the features that cancel camera *sliding*.
   Far walls cancel tilting but leave 40–80% of any sliding in the bar's numbers.
6. **In-app recording is 720p** (`Quality.HD`), 30 fps, with no filming checks. Metric warns before
   recording ("Reduce movement", "Device tilted") instead of trying to fix it afterwards.
7. **Some numbers are shown as more certain than they are**: peak velocity, speed-based 1RM (studies: off
   by 10–15% for one person), weak-point advice (no study tests choosing accessories from a sticking point).

What does not change: the tap-the-plate flow, screens (only labels, hints and the outline handles), Room
(no migration), velocity thresholds and rep rules (see decision 3).

## 2. Rules for every prompt

Same as the housekeeping spec: own branch `measurement` (started from `main` after housekeeping is merged),
plan first and wait for Orest's OK, no tests run
(write unit tests for new pure functions, don't run them), compile check only, `grep -r " lb" app/src` =
nothing, commit + push + patch release after each prompt, one entry in `docs/PROGRESS.md`, phone checklist
in the reply.

**Before M1, note the numbers of one known clip** (e.g. 22778.mp4: ROM, mean, peak, lift-off time) so each
prompt can be compared against them.

## 3. Decisions (confirmed by Orest: all defaults)

1. **Angle alone never makes a result RED.** More than 15° off square → AMBER ("est.") with the angle shown.
   The ellipse already corrects the scale, so RED stays for camera movement. *Default: yes.*
2. **Peak velocity gets an "approx." label** everywhere it's shown, even on GREEN. *Default: yes.*
3. **Keep the 0.05 m/s rep start/end threshold.** Research suggests 0.02 m/s + 10 cm (like transducers),
   but that would change lift-off on every clip and break "vs last time" comparisons. We only interpolate
   between samples. *Default: keep 0.05.*
4. **In-app recording at 1080p and up to 60 fps** (asks the camera for a 30–60 fps *range*, never a fixed
   rate, the thing that crashed in Sprint 33; falls back to 30 fps / 720p silently). *Default: yes.*
5. **Speed-based 1RM needs 4 loads (was 3)** and is always labelled "rough estimate" with its range.
   *Default: yes.*

## 4. Prompts

### M1 — Plate scale from the ellipse (yaw + pitch)

- In `PlateCircleDetector`, after Hough finds the circle: Canny in a ring 0.85–1.15 × the Hough radius, keep
  edge points whose gradient points roughly away from the centre (drops bar, sleeve, collar and hand edges),
  fit with `Imgproc.fitEllipseDirect` inside a small RANSAC loop. Use the fitted ellipse's **major axis** as
  the diameter and keep its axis ratio (minor/major) and which axis is short. If the fit fails (too few
  points, ratio < 0.7, or major axis more than 20% off the Hough diameter), fall back to today's
  horizontal radius.
- The confirm screen already draws an ellipse with width dots and height dots. Fill it from the fit
  (width and height). Scale = the **longer** of the two axes, whether detected or dragged by the user.
- Pitch: when the short axis is vertical, divide vertical bar displacement by the axis ratio before velocity
  (`BarSignal`). When the short axis is horizontal (yaw), do nothing extra.
- Show the angle: "Camera ≈ 18° off square" under the scale label (`acos(ratio)`). Over 15° → AMBER with that
  reason in the confidence sheet (decision 1). Below 3° show nothing.
- Unit tests (write, don't run): ellipse fit on synthetic rims at 0/10/20/30°, axis choice, fallback,
  vertical correction maths.

Phone check:
- The known clip: ROM and speeds within ~1% of before if it was filmed square on; the angle line says < 5°.
- Film one deadlift twice, square on and about 20° off the bar's end. Before M1 the angled one read ~6% faster;
  now ROM and mean speed should match within ~2%, and the angled one shows "≈ 20° off square" + AMBER.
- Tape the floor-to-lockout bar travel once; the app's ROM should be within ~2 cm.

**Built (v0.105.0), different from the text above:** RANSAC on edge points scored by how much of the outline has an
edge, not by inliers (the ring inside the rim won otherwise). The angle shows from 10°, not 3° (1 px on the rim reads as
5–6°), and only when 85% of the rim is visible. The vertical correction also needs those two. The tilt is stored in the
track file. Thick bumpers show their side: the angle reads too low and the size up to ~4% too big.

**Baseline before M1** (Orest, v0.104.4, deadlift 250 kg × 1, probably 22778.mp4): mean 0.28 m/s, peak 0.41 m/s, ROM 62 cm,
AMBER. Measured on the screenshot, the path is ~56–57 cm for a 45 cm plate, so expect lower numbers, not the same ones.

### M2 — Sub-sample timing and a lighter peak filter

- Lift-off and concentric end: interpolate the exact time the velocity crosses the threshold between the two
  samples around it (linear on the smoothed velocity). Use the interpolated times for concentric time, mean
  velocity (= ROM / concentric time), the chart markers and the video overlay. Same for the end of lowering.
- Keep the 0.3 s SG (`BarSignal`) for the path, rep detection, lift-off search and sticking point.
- Peak velocity (and peak power) from a second, lighter SG pass on the same resampled heights: 0.15 s window
  (odd, min 5 samples). Use it only for the peak numbers and the velocity chart line.
- Label peak velocity "approx." (decision 2). In DETAILS add one line: "Mean speed = lift height ÷ time
  from lift-off (bar faster than 0.05 m/s) to the end of the lift."
- Unit tests: crossing interpolation, short-window SG keeps a sharp peak better than 0.3 s.

Phone check:
- Known clip: mean speed changes by a few % at most; peak speed may go up a little; lift-off time changes
  by less than one frame.
- A fast, light set (e.g. 60% squat): peak readings look higher and the velocity chart has sharper peaks.

**Built (v0.106.0), different from the text above:** the 0.15 s window is only used for lifts under 1.5 s. In a simulation it read
slow 2.1 s lifts 1–4% too high (tracking jitter), while 0.3 s was within 1%; on 0.6 s lifts 0.3 s read 6% too low. Expect mean speed
+1–2% on heavy lifts and +2–4% on fast ones, because the old lift time was up to two frames too long.

### M3 — Camera compensation that trusts the near background

- Motion model: try `Calib3d.estimateAffinePartial2D` (similarity: move, roll, zoom) with RANSAC first; fall
  back to today's homography only if the similarity has too few inliers. Keep today's sanity checks.
- Narrower mask: band = 2 plate diameters wide around the plate (was 3, capped at 60% of width). Then a
  second pass: fit, drop features whose leftover movement is over 2 px (the lifter leaking in), fit again.
- Inlier spread: accept a fit only if its inliers cover at least 3 of the 4 frame quarters outside the mask.
- Looser RANSAC threshold (5 px instead of 3) when the camera moved a lot between frames (rolling shutter
  bends lines on a shaking phone).
- Debug CSV: add a column `model` (similarity/homography) and `inlierQuarters`.

Phone check:
- Known tripod clip: same numbers as after M2 (within 1%), still GREEN.
- A hand-held clip that showed "Path only" before: fewer rejected frames in the CSV
  (`homographyAccepted`), and ideally AMBER instead of RED. Compare ROM with the tape value from M1.
- Gym clip with people walking behind: path stays on the plate, no jumps.

**Built (v0.107.0), different from the text above.** A simulation (error at the plate, phone turning and sliding in a deep gym) showed:
- The similarity is not better in general: the same when the phone slides, worse when it turns (95%: 0.8 cm against 0.06 cm). It is
  better only when the background points sit in one corner (typical error 0.4 cm against 1.1 cm). So the homography stays first, and
  the similarity takes over when the points cover fewer than 3 quarters. Spread alone never rejects a frame.
- The second pass (drop > 2 px, fit again) changed nothing: left out.
- 5 px is a second try when 3 px gives nothing trusted: far fewer rejected frames, same accuracy.
- Added: the limits against the last good frame (5% shift, 3% zoom, 2° turn) grow with each rejected frame, up to 3 times. Before,
  one lost stretch could reject the rest of the video.
What stays: a phone that slides sideways or up and down can't be fully corrected (about 1–4 cm in the simulation).

**M1 + M2 on the phone** (Orest, v0.106.0, the 250 kg clip): mean 0.27, peak 0.39 m/s, ROM 58 cm, AMBER (before M1: 0.28 / 0.41 / 62).

### M4 — Better in-app recording and filming checks

- Recorder: `Quality.FHD` first, falling back to HD/SD; ask for a 30–60 fps range where the device supports
  it, falling back to 30 (decision 4). Main (1×) lens only. Report the real fps of the saved file in the
  tracking report / debug CSV.
- Before recording, on the camera preview:
  - "Hold the phone still", green when steady. H1 deleted `StabilityMonitor` + `CameraStability`; bring them
    back from git (`git show 6bed11f:<path>`, both files and the test) rather than writing new ones;
  - "Phone tilted X°" from the accelerometer (gravity vs the phone's axes), green under 10°;
  - one short line: "Side on to the bar end · 2–3 m away · whole plate in view · no bright window behind".
  These are hints only; RECORD always works.
- Same filming line on the gallery-upload confirm screen.

Phone check:
- Record in the app: the hints react when you tilt or shake the phone; the saved video is 1080p (and 60 fps
  if the phone allows it: check the report file / CSV).
- Record → trim → tap → result works as before. If recording fails, the error text says why.

**Built (v0.108.0), different from the text above:** the tilt hint is green under 10° up or down but only under 3° sideways (10°
sideways reads as ~10 cm of drift on a 58 cm lift). The plate counts as lost after 5 frames AND 0.16 s, or 60 fps would ask for a new
tap twice as soon. The real fps is in the report file (`videoFps`), not in the CSV. Tracking still works on frames shrunk to 1280 px,
so 1080p mainly looks better; 60 fps is what helps the timing.

### M5 — Honest labels

- Speed-based 1RM: needs 4 loads (decision 5), always shows the range and "rough estimate", plus one line:
  "Studies find this off by 10–15% for one person. Your logged singles are the real number."
- Weak-point card: "probably" and "worth trying" wording ("The bar probably slows where your hips work
  hardest. Worth trying: …"), and a line that no study has tested picking accessories this way.
- Results DETAILS: one line that velocity loss within a set is the most reliable number (same video, same
  scale).
- No maths changes in this prompt.

Phone check: open an exercise with a speed-based 1RM, a weak-point card, and a result's DETAILS: wording as
above, nothing else changed.

## 5. Later (not in this spec)

In the order the research suggests, each its own spec when Orest wants it:

1. **Gyro rotation correction for in-app recordings** as a backup when the background can't be followed; Orest is interested, after M5.
   The steady lean is already corrected from the gravity sensor (v0.109.0). (Needs camera frame timestamps + EIS off; removes phone
   tilting almost exactly; uploads can't use it).
2. **Person mask** (MediaPipe segmentation) instead of the band, so every rack/bench feature next to the bar
   is used.
3. **Plate re-detection every frame** (ellipse of the known size near the predicted spot) as a check on the
   template tracker; survives legs covering part of the plate.
4. **Pose model** (MediaPipe Pose, offline) for knee travel and real hip/knee positions; about ±8–10° per
   frame, so it helps users who didn't measure, not those who did.
5. **Own plate detector** (Apache-licensed, never Ultralytics YOLO, which is AGPL) for tap-free start and
   recovery.
6. A real check against a linear position transducer (GymAware/RepOne) if Orest ever gets access to one.

## 6. Done when

- Square-on and 20°-off films of the same lift give the same ROM and mean speed (within ~2%).
- App ROM matches a tape-measured lift height within ~2 cm.
- Known tripod clip: mean speed within a few % of the pre-M1 value; still GREEN.
- At least one former "Path only" hand-held clip now gets AMBER.
