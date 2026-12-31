# Plate tracking spec: find the right plate, follow its centre

Status: T1, T2, C1, L1 and F1 built, waiting for Orest's phone check of F1. Written 2026-12-24 (app at v0.122.0). Order: **T1** (built, v0.123.0), **T2** (built, v0.124.0), **C1** (built, v0.125.0), **L1** (built, v0.126.0), **F1** (built, v0.126.1). **T3** is optional and comes later: Orest films himself and picks good conditions. T3 needs a trained model first (section 6, "Before T3"). Branch `tracking`, made from `manga`.
Reference code and pictures: `docs/plate_tracking/` (`reference.py`, `test_bench.jpg`, `test_deadlift.jpg`, `test_angled.jpg`).

## 1. What goes wrong today (measured on Orest's videos)

Bench 140 kg × 4, tripod, side-on (23372.mp4). True plate radius 107 px on a 720 px wide picture. True ROM about 32 cm (reps 2 to 4).

| What Orest saw | Why |
|---|---|
| The dot is always off centre | `PlateHubTracker` follows a square cut out around the **tap** and keeps the tap's offset. The found circle is only used for the scale. |
| The outline is bigger than the plate | One frame is searched, and the **largest** outline with enough edge wins (`plateStack`, `RimSearch.run`). Shirt, rack and lamps give edges too. Outline 10% too wide → ROM 29 cm. In the next try 1 px = 0.4 mm instead of 0.7 mm → ROM 18 cm. |
| Dashed circles that aren't plates | `detectAll` shows every circle in the frame. The dashed one in his screenshot has an edge on 28% of its outline, the plate 84%. |
| The last rep is cut short (10 cm) | Rep 4 is a grind: the bar slows to 0.06 m/s and goes on. With the wrong scale that became 0.035 m/s, and `concentricEnd` is the **first** moment under 0.05 m/s after the peak. Even with the right scale 0.06 is too close. |
| Tapping the middle picks the small plate | On a stack, the clearest circle is the small plate in front. So he taps beside it, and then the dot is off centre. |

**A sticker on the bar end is not the answer.** The bar end sticks out towards the camera, so it moves more on the picture than the plate: 13% more height in this video
(4 to 6 cm in one rep). Don't use the bar end for position or scale.

## 2. Rules

1. **Tap anywhere on the plates.** The tap only says "this bar". It never sets the tracked point.
2. **The tracked point is the plate's centre**, in every frame.
3. **The scale comes from the biggest plate on the bar**, also when smaller ones are in front.
4. A circle is only a plate if it **moves with the bar** in many frames. Nothing else is ever shown.
5. Not sure = ask for one more tap. Never guess silently.
6. Fixing by hand stays possible: another tap, dragging the outline, "Fix plate size" on saved results.

## 3. The method

All numbers are for frames at the analysis size (long side ≤ 1280). `W` = the picture's shorter side. Tuned on three videos only, so keep them in one place as named constants.

**Edge score of an outline.** Ellipse (centre, two axes, rotation), 180 points. At each point the brightness change across the outline (Sobel after blur 1.5), capped at 8 of 255 per px.
Score = the mean, 0 to 1. Black against black counts little, a white shirt can't dominate.
**The limit follows the light:** the edge strengths of every frame are scaled first, so that their 80th percentile is 4.0 (that of a normally lit gym), factor 1 to 12. If more than 1.6 is needed (dark or flat picture),
blur 2.5 instead of 1.5. Without this a dark deadlift clip gave the wrong plate (36% too small) and a very dark one nothing at all.

**Step 1, the clearest plate at each tap.** Circles with radius 0.08 to 0.30 × `W` whose centre is within 0.9 × radius of the tap, coarse grid, the best 14 refined to ellipses
(short side ≥ 0.72 × long side). With 2 or more taps: the outline of the **same size** that fits at **every** tap wins (the lowest of its scores counts). Often this is a small plate in front. That's fine.
*Second look* (v0.168.1): the first search can stop on a wrong hill. Around the 3 best outlines of a tap circles are scored again: radius 0.82 to 1.06 × theirs in steps of 2.5 px, centre up to 12 px each way in steps of 4 px. Of each the 3 best circles that differ
by more than 8 px (distance of the centres + difference of the radii) are refined, filtered as before and added. Reference: `second_look.py`. Bench on a tripod: 13 of 13 taps right within about 1% (before 11 of 13, up to 18% too big). 250 kg deadlift: up to about 4% off (before up to 7%).

**Step 2, follow it.** From each tap forwards and backwards to halfway the next tap. Size and rotation are fixed, only the centre moves: start at last centre + half the last step,
try ±8 px in finer and finer steps down to 0.1 px. Score per frame is kept.
**Covered plate** (score under 0.7 × its usual score): stay in place, don't drift along. Look around the last place in a circle that grows every frame, same size, until the score is back at 0.8 × usual.
Gaps up to 0.3 s are filled in between; longer inside a rep = ask for a tap, and the result is "est.".

**Step 3, the biggest plate.** 12 frames spread over the clip plus the tapped ones. Around the followed centre, look for bigger outlines (up to 2.4 ×). Every one is refined on all these frames
**together** (one size for the whole clip, a few px of play per frame), then:
- *seen all round* = share of the 180 points with an edge in at least half of the frames (median over the frames).
- A plate needs ≥ 0.77 and no 30° part under 0.15. Of those the **largest** wins; sizes within 4% are the same plate, then the best score wins.
- On the 250 kg stack: the true outer plate 0.83 to 0.99, everything larger under 0.67.
- *Last step* (v0.168.1), only when the chosen plate's score is 0.97 or more: the cap of 8 then gives many places the full score, so size and centre go to the sharpest edge over all frames (`toSharpestEdge`), at most 4% of the radius in size and 8% in the centre.
  Not for other plates: on the real deadlift it made the size worse (124 → 119.5 px).
- *Several plates at an angle* (v0.170.6, reference and numbers: `docs/stacked_plates`): one oval around them is too big, and how much depends on the tap. So a plate swept along the bar (half an oval at each end, straight in between) is fitted
  on the same frames together. Only when the oval is at 25° or more, or isn't sure, and with 6 frames or more. It's taken with 0.03 more score than the oval, 0.75 or more, and 25° or more itself. It then sets the size, and the size is sure unless the plate is cut off or hidden. The camera angle stays the oval's.

**Step 4, put them together.** Movement comes from the clearest plate (steadiest), scale from the biggest. Plates in front are nearer to the camera and move 5 to 6% more, so fit one line
`biggest = k × clearest + c` for x and for y over the frames where the biggest is seen well (leave out outliers), and use that line for every frame. Only one plate: nothing to do.

**Sure or not.** Sure = seen all round ≥ 0.85 and the outline found at every tap. In clear videos every wrong pick was under 0.80. With part of the plate hidden this isn't enough, see "Bad conditions".

Camera movement (`CameraMotionCompensator`), jump gate, interpolation, smoothing, confidence levels, tilt and lean corrections stay as they are and get the new point as input.

## 4. Test results (Python, not on a phone)

| Video | Taps | Right plate |
|---|---|---|
| Bench, tripod (23372) | 1, random spot | 4 of 5, the wrong one was marked "not sure" |
| Bench, tripod | 2 or 3, random spots | 10 of 10, centre within about 1.5 px (3 mm) |
| Deadlift 250 kg, 5 plates (22778) | 2, random spots | 8 of 8, ROM the same within 1 cm |
| Bench filmed at an angle (22783) | 2, random spots | 6 of 6 |

Limits: three videos, all with 45 cm plates; the limits in step 3 were tuned on the same videos; camera movement was not removed in the test. On the deadlift, step 4 makes the ROM about 5% smaller than following the front plate.
The app says 56 to 58 cm today. Which one is right can only be checked with a tape.

### What has to work every time (Orest, 2026-12-24)

He films his own sets and sets the phone up well. A slight angle is normal, so the plate is an ellipse, not a circle. **Top, bottom and centre of the plate are visible; a side may be covered** (rack post, arm, leg).

- **Turned to the side** (camera not exactly side-on): the width shrinks, the **height stays the true diameter**. The longest axis sets the scale, as now. Tested by squeezing the bench clip to 10, 20 and 30°: size within 2.5%, up and down within 0.5 cm.
  The real clip filmed at an angle (22783) also gave the right plate, 6 of 6.
- **One side covered:** measure mostly from the top and the bottom. Edge score = 0.35 × top + 0.35 × bottom + 0.22 × better side + 0.08 × worse side (each part = the points where the outline's direction is within 45° of it).
  Tested with a grey post over the left or the right side: height within 2%, up and down within 0.5 cm. With the normal score the right side gave a height 5% too small.
- **Use this score only when a side really isn't there:** left or right seen in under half of the frames while top and bottom are both seen. On the stack without anything in front it was worse than the normal score (centre up to 5 cm off).
- One covered side is **not** a warning, and the numbers aren't "est." because of it. Warnings only when the top or the bottom is missing, when both sides are covered (the test then picked the inner ring, 21% too small), or when the plate leaves the picture.
- When no outline is good enough (v0.168.1), the followed plate's own outline is looked at too, exactly where it was followed: both sides, the top or the bottom missing = "Something is in front of the plate". The outline that was found can lie on the edges of the posts. A plate that is good enough never gets the warning from this.

**Tested and not built: the plate's height in every frame as the ruler** (Orest's idea, 2026-12-24). In exact geometry the plate's height is the right ruler for up and down, at every angle. The app already does this with one height for the whole lift:
the longest axis together with `verticalFactor` gives the plate's height. A new height for every position of the bar didn't help: on the bench clip, leaned by computer by 5 to 15° (true ROM 34.1 cm), one size gave 33.4 to 34.8 cm and the changing height 33.0 to 35.6 cm.
A lean of 15° changes the ROM by only about 0.5 cm when the size comes from the whole lift, less than the error in measuring the height. So keep one size, taken from frames over the **whole** lift, never from the lowest or highest frame only.

### Bad conditions

Orest's rule: the gym is never perfect, so it must work there too, or say that it doesn't. The bench and the deadlift were made worse on purpose, 2 random taps each, 2 tries per case.

| Condition | One plate (bench) | Stack (250 kg deadlift) |
|---|---|---|
| Dark, very dark | good | good |
| Grainy picture, compressed like WhatsApp | good | good |
| Bright light behind the plate | good | good |
| Moving fast (blur) | good, centre within 1.5 cm | size within 4%, centre 1 to 3 cm |
| Out of focus | good | size 2 to 6% off, centre 1 to 4 cm |
| Phone moves | good | size good, sometimes loses the centre for a moment |
| Rack post in front of the plate | good | **wrong** (marked "not sure") |
| Somebody walks past in front | **loses the plate** until the next tap | **wrong** in 1 of 2 |
| A third of the plate hidden the whole time | size good, **centre wrong** | **wrong, and it doesn't notice** |

"Good" = size within 2%, centre within about 1 cm in 95% of the frames. The "seen all round" number doesn't catch a hidden part of the plate, so these are extra checks:

- The outline touches or leaves the edge of the picture → "The whole plate must be in the picture", result "est.".
- The top or the bottom, or both sides, have no edge in most frames → "Something is in front of the plate", not sure, ask for a tap. One covered side is fine (see above).
- The three pictures are always shown, also when the app is sure. They are the last safety net for a wrong size.
- Two taps that lead to different sizes → not sure.
- Edge tracker and the old hub tracker both run in T2: if they differ by more than 3 cm after removing the constant difference, mark those frames as lost. (Idea, not tested.)
- The filming tip before recording gets one line: "Whole plate in view, nothing in front of it."

## 5. What Orest sees

1. **Trim** as now.
2. **Tap the plate.** "Tap the plate, anywhere on it." The outline and a dot in its centre appear at once (step 1 only, may still be the small plate; say "Checking the size…").
3. **Checking the plate**: the clip is followed (progress in %, the live view we have). This is the tracking itself, it isn't done again later.
4. **Is the line on the biggest plate?** Three pictures: where you tapped, the lowest point, the highest point, each with the outline and the centre dot. Under them plate size, weight, set type and RPE, as on today's confirm screen.
   - Good: "Analyse" (red). Nothing else to do.
   - Not good: tap a picture, it opens large, tap the plate there. That tap is added and steps 1 to 4 run again on the frames already kept, or from the video if needed. The first tap can be removed too.
   - Still wrong: drag the outline (as now). Its size is then fixed and only the position is followed.
   - Not sure: the picture with the lowest score is marked: "I'm not sure here. Tap the plate." "Analyse" still works, and the result is marked "est.".
5. If the plate is lost during step 3, the clip stops there and asks for a tap (exists already). That tap counts as one more tap.

Texts must match the colours on the screen (now it says "green outline" and the line is yellow).

## 6. Prompts

### T1: the right plate, the real centre, the whole last rep

- New `util/barpath/PlateFinder.kt` (steps 1 and 3) with the maths in pure functions on `FloatArray` gradients, so it can be unit tested without OpenCV. Replaces `detectPlateCircle` / `detectAll` / `fitPlateEllipse` for new analyses.
- The tap screen and the "three pictures" screen from section 5. `ScaleStep` is over 400 lines: split it while changing it.
- Edge strengths scaled to the light (section 3) and the checks under "Bad conditions" that concern the outline. Unit tests: the same drawn plate at 100%, 25% and 10% brightness gives the same outline; a plate a third outside the picture gives the warning.
- For T1 the movement still comes from `PlateHubTracker`, but its template is centred on the **found plate centre**, not on the tap.
- "Fix plate size" for saved results uses the same finder on the saved clip.
- **End of a rep** (`RepMetricsCalculator`): the concentric ends at the top. The first moment under 0.05 m/s after the peak only counts as the end if the bar gains less than 2 cm between there and the rep's top.
  Same rule wherever this limit is used. A deadlift that is held at the top must not get a longer time: the end is the last moment the bar was faster than 0.05 m/s before the top.
  Unit test with rep 4 (m/s, every 0.1 s from the chest): 0.00 0.36 0.43 0.34 0.26 0.20 0.13 0.09 0.07 0.06 0.07 0.07 0.06 0.08 0.09 0.11 0.11 0.09 0.12 0.14 0.14 0.05 → one rep of about 32 cm in about 2.1 s;
  and the same numbers × 0.6 → still one whole rep.
- Find out why the ROM check from prompt 2a showed nothing for an 18 cm bench press. If nothing was known about this lift, leave it.

**Phone check:** the tripod bench: tap off centre, the dot jumps to the middle · outline on the plate's edge in all three pictures · ROM about 32 cm for reps 2 to 4, average of rep 2 about 0.25 m/s ·
rep 4 goes to the top · 250 kg deadlift, tap on the small grey plate: the line goes to the biggest plate · no circles around lamps or the bench.

### C1: record with the main camera

Orest: a video recorded in the app isn't the same as one from the phone's own camera app. `BarPathVideoRecorder` takes `DEFAULT_BACK_CAMERA` and assumes that this is the main lens. On some Samsung phones CameraX gives the ultra-wide one
(reports for the S20 and S21 Ultra). Ultra-wide bends the picture, so a round plate changes shape while it moves. That hurts the scale and the bar path.

- Go through all back cameras and their physical cameras, work out the 35 mm focal length of each from focal length and sensor width (`36 × focal / sensorWidth`), and take the main one: between 20 and 35 mm, nearest to 24. Several = the biggest sensor.
  Pure function with unit tests (S21-like list, one camera only, no values given).
- A logical camera that holds several lenses: zoom 1.0 and, if the phone allows it, fix the main lens with `Camera2Interop.Extender(...).setPhysicalCameraId` on the preview and the video. CameraX 1.4.0 has reports of this having no effect, so read the lens that is really used
  (`LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID`, Android 10+) and write it to the log. If it can't be fixed, use zoom 1.0. Any failure = today's camera, recording always works.
- No zooming between lenses while recording. Video stabilisation off (it moves and crops the picture).
- Quality: 1080p at 60 fps first (better for speed than 4K at 30), then 1080p at 30.
- The preview shows the **whole** picture that is recorded (`FIT_CENTER`), now the edges are cut off on the screen.
- Small line on the camera screen: "Main camera · 24 mm · 1080p · 60 fps", with the real values. When it isn't the main lens: "Wide camera. Better: record with your camera app and import the video."
- `focalMm` and `sensorWidthMm` come from the camera in use, not from the first back camera in the list.

**Phone check:** same spot, same set: record in the app and with the phone's camera at 1×: the plate has the same size and shape and the same things are in the picture · the line shows about 23 to 26 mm · the preview shows the same as the video ·
a whole analysis of an app recording.

### T2: follow the plate's edge

- Section 4, "What has to work every time": the top and bottom score and the new warning rules, in `PlateFinder` as well as in the tracker.

- New `util/barpath/PlateEdgeTracker.kt` behind `BarPathVideoTracker` (steps 2 and 4), several taps, same live events, camera movement in the same frame loop. `PlateHubTracker` stays as the fallback for clips where the edge score is too low (median under 0.5), with the centred template from T1.
- A frame counts as lost under a score of 0.4 or when the centre jumps (existing `TrackGate`). Same rules as now for asking for a tap.
- Gradients are only needed in a square of about 2.6 × the radius around the last centre. Aim: not slower than today. Log the time per frame.
- The debug CSV gets the edge score and which method was used.
- Old saved analyses keep their numbers.

**Phone check:** the tripod bench again, one turned about 20° to the side, one where the rack post covers a side of the plate, then one hand-held clip, one in a dark corner and one where somebody walks past · the dot stays in the plate's centre from start to finish, also at the chest · bar path of a bench press has no extra sideways part ·
the video export looks the same as the player · time for a 20 s clip compared with before. **If you can: measure the ROM of one deadlift with a tape** and compare.

### L1: show the lowering in squat and bench

Orest: "on squat, even on bench, why isn't the lowering part tracked?" It is tracked, but given to the wrong rep and drawn almost invisibly. On his bench clip (23372, 4 reps):

| Rep | Lowering the app takes now | Real lowering before the lift |
|---|---|---|
| 1 | 29.9 to 30.4 s, that is rep 2's | 27.6 to 28.8 s, 32 cm, 1.2 s, **not drawn at all** |
| 2 | 31.7 to 32.4 s, that is rep 3's | 29.9 to 30.4 s, 0.5 s |
| 3 | 0 cm (stops at the first short pause) | 31.8 to 32.4 s, 0.6 s |
| 4 | 4 cm, putting the bar back in the rack | 34.5 to 35.7 s, 1.2 s |

Why: `concentricFirst` = "the first movement in the clip is up". Taking the bar out of the rack goes up 11 cm, so the bench counts as a deadlift.

- **Which one is it:** the lowering comes **before** the lift when the first real rep has a way down of at least 50% of its own ROM directly before its bottom. Else after (deadlift, overhead press, a clip that starts at the bottom). The rack doesn't count. Same answer for all reps of the set.
- **Where it starts and ends:** between the top and the bottom next to the lift: from the last moment within 2 cm of the top to the first moment within 2 cm of the bottom, then out to where the speed passes 0.05 m/s. A slow moment or a pause halfway stays part of it.
  At least 50% of the rep's ROM, else there's no lowering for this rep (putting the bar back isn't one).
- **Drawing** (`OverlayPainter`, so player and saved video): 2.5 instead of 1.5 wide, a light blue (new fixed colour in `VideoColors`, 0xFFBFD9FF) instead of grey, same dark edge. The lift stays coloured by speed and is drawn on top.
- **The dot** is always on the bar while the clip plays, also between the reps and at the rack. Now it stops at the last drawn piece.
- **Numbers:** a "Down" column in the table of reps ("1.2 s"), and "Lowering 1.2 s" in the numbers box from the end of the lowering on. "—" when there's none. RED as now: no numbers.
- "Play this rep" and the marks on the scrub bar start at the lowering when it comes before the lift.
- kJ, average speed, ROM, speed loss and the 1RM stay about the lift only. Texts that say "lift-off" keep their meaning.
- Saved analyses: worked out again when opened, as now. No database change.
- Unit tests with drawn height curves: bench with an 11 cm way out of the rack, squat with 2 cm, deadlift, deadlift with a second rep, overhead press, a pause halfway down, a clip that starts at the bottom, putting the bar back.

**Phone check:** the tripod bench: every rep has a light blue line down and a coloured line up, also rep 1 · times about 1.2, 0.5, 0.6 and 1.2 s · no blue line for putting the bar back · a squat · the 250 kg deadlift: the lowering still comes after the lift ·
the saved video shows the same.

### F1: fixes after the phone test of v0.126.0

Orest's phone, 2026-12-25. The tripod bench is right: big plate, 4 reps, ROM 23/32/32/32 cm, down 1.2/0.6/0.7/1.2 s. Don't change how the plate is found or followed.

**1. The app camera is black (most important).** The picture stays black, RECORD is on, there is no camera line, and a recording fails with "code 8: no valid data". So `CameraStarter` got to its last try and not one frame came in there either. The reason isn't known: there is no log from the phone. v0.124.0 gave a picture on this phone, so go back to what worked and add as little as possible:
- Start with the default back camera, bound the way v0.124.0 did it. Only added: preview in 16:9, `FIT_CENTER`, stabilisation off. No `HIGHEST_AVAILABLE_STRATEGY`.
- Never call `setPhysicalCameraId`. A combined camera at zoom 1.0 already uses its main lens. Take another camera only when the default one's own values are outside 20–35 mm and another back camera is inside it.
- If no frame comes within 3 s, or the camera reports an error: `unbindAll()`, wait until the camera is really closed (`CameraState` CLOSED, at most 2 s), then one more try with exactly the v0.124.0 code. No other tries.
- RECORD is on only after the first frame, on the last try too.
- No frame after both tries: say it in the picture's place: "The camera gives no picture.", under it one small line with camera id, try and `CameraState` error code (Orest has no cable, a screenshot is the only log), and the buttons "Start again" and "Import from gallery".
- Leaving the camera screen unbinds the camera.
- Say in the plan which difference with v0.124.0 is the most likely cause.

**2. The plate check keeps asking for taps.** On the 250 kg stack: "I'm not sure here. Tap the plate." on the lowest point, after that tap on another picture, then on the lowest one again. Two reasons in the code: `weakest` always marks a picture while there is a warning, also one that is already tapped; and in `retap` a centre 15% of the radius away tracks the whole clip again, but in a stack the front and back plates are further apart than that. A tap can't fix it either, because the app is unsure about the size, not about the place.
- Ask at most once per clip, and never on a picture that has a tap or a line set by hand.
- The text says what helps: "Not sure about the size. Drag the line to the edge of the biggest plate." Tapping the picture opens the editor with the line ready to drag.
- A button "The line is right" under the pictures takes the warning away. The numbers stay "est.", unless he dragged the line.
- Analyse always works, as today.
- `retap` tracks again only when the tap is really on something else: 45% of the radius, the same as for a line drawn by hand.

**3. Deadlift lowering 4.70 s, it is about 1.3 s.** The track drops 6 cm in the last frames of the clip, so "within 2 cm of the bottom" is only true at the very end. Rule: when the lift comes first, the bottom is never lower than the rep's own floor (`floorM`), the mirror of the rule for the top. The scrub mark, the blue line and "play this rep" then end there too.

**4. Sticking point 0.01 m/s at 54 cm, at lockout.** The lift ended too late: the bar was already slower than 0.05 m/s but still 2–3 cm under its top. Rule: the lift also ends at the first sample below 0.05 m/s after which the bar doesn't get faster than 0.05 m/s again before the top. A grind that slows down and goes on stays one lift. Average speed gets a little higher and ROM up to 2 cm lower on such lifts; that is right.

**5. Small.** Never show "-0 cm" or "-0.00 m/s". In the height chart two reps draw double lines where they overlap: draw a rep only until the next one starts.

Unit tests for 2 (ask once, 45%), 3 (drop at the end of the clip), 4 (slow lockout, grind that goes on). Don't run them. No database change. v0.126.1.

Phone check: the camera shows a picture, and a recording goes all the way to the result; close and open the camera screen 3 times, also after "Import from gallery"; the 250 kg deadlift asks once at most, lowering about 1.3 s, no sticking point at the lockout; the tripod bench gives the same numbers as above.

### Before T3: the model (Claude in the chat and Orest, not Claude Code)

Why: WL Analysis finds the plate by itself and fast (Orest's test, 2026-12-24). How isn't published; a small trained detector is the likely explanation. The open-source BarTrace did the same step: circle search to make the
examples, then a network that was faster and more accurate. Nothing is copied from other apps. Metric calls its method patented: check that before the Play Store.

- **Model:** YOLOX-Nano at 416 × 416, one class "weight plate" (the biggest plate on the bar, on the camera's side). Apache-2.0, about 2.2 MB as LiteRT. Not Ultralytics YOLO (AGPL).
- **Examples:** frames from Orest's videos, marked by `reference.py` and checked by eye; public CC BY sets after looking at each one, with their names in the licences screen. Also frames **without** a plate on a bar, and with
  round things that aren't plates (lamps, fans, balls, plates on a rack or on the floor).
- **Bad conditions** made on purpose from good frames: dark, bright light, blur, noise, strong compression, somebody in front, cut off, turned a few degrees.
- **Split by video, never by frame.** At least 5 whole videos are kept apart and never used for training: the 250 kg deadlift, a bench filmed at an angle, a dark one, one with a person walking past, a hand-held one.
- **Good enough for the app:** on the kept videos the right plate is found in at least 95% of the frames where it's visible, its centre within 10% of the radius, and no other thing is preferred for more than 3 frames in a row.
  If not: more examples, not lower limits.
- Result: `app/src/main/assets/plate/plate_detector.tflite`, a short note on what it was trained on, and the licences.

### T3 (later, optional): find the plate without a tap

Only when the model has passed the check above.

- New `util/barpath/PlateDetector.kt` with LiteRT: GPU, falling back to CPU. Loaded when a video is opened, released afterwards. Any failure = today's tap flow, never a crash.
- **After trimming:** run it on about 12 frames of the clip. Several plates in view: the one that moves with the clip wins, then the biggest. Its box replaces the tap in step 1 (the centre of the box, the size as a first guess), so step 1 only searches near it.
- The three pictures appear without a tap. Found nothing or two plates that both fit: "Tap the plate." Taps always win over the model.
- **During tracking:** only when the edge tracker has lost the plate, run it on every 3rd frame until it finds a plate of the same size (within 15%), then the edge tracker goes on from there.
- The model never sets the centre or the scale. Those come from the edge (steps 1 to 4), so ROM and speed stay exact.
- Settings: nothing. Debug CSV: a column that says where the model was used.
- Report in the plan: how much bigger the APK gets, and the time per frame on the phone (log it).

**Phone check:** a normal video needs no tap · dark · somebody walks past: the line comes back to the plate · plates on a rack behind the lifter aren't chosen · several plates on the bar: the biggest · an old phone or GPU off: still works, maybe slower ·
the same video in WL Analysis and in our app next to each other.

## 7. Not in this spec

Stickers or markers, several bars in one video, a change of the speed or smoothing formulas, live tracking while recording.
