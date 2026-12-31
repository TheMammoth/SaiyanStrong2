# The camera correction adds shake, and rep 3 starts from the wrong floor

`bench_160x6_track.csv`: debug CSV of a real bench, 160 kg x 6, touch and go, hand-held phone, 30 fps, camera about 40 degrees off the side.
`deadlift_250_after_fix_track.csv`: the 250 kg deadlift with v0.170.3. It's fine and must stay fine.

I followed the hub in the same video with my own Python tracker and compared.

## 1. The correction is rougher than the shake

Jitter = standard deviation of the height minus a Savitzky-Golay fit (7 frames, degree 3), between the first and the last rep.

| | bench |
|---|---|
| Place in the picture (yImg) | 0.7 to 1.0 px |
| After the camera correction (yRef) | 4.4 to 4.6 px, 3.7 mm |
| The correction alone (yRef - yImg) | 4.4 px |

So every frame's homography is a bit different by chance, and that lands in the speed. The real phone movement between two frames is far smaller. The path in the video is a zigzag because of it. Edge and template are both smooth in the picture, so tracking isn't the cause.

Test: smooth only the correction at the bar's place (median of 5 frames, then Savitzky-Golay, degree 2), and add it to yImg again:

| Window | bench jitter | peak BW 4 Hz, reps 1-6 | peak BW 5 Hz | deadlift peak BW 5 Hz |
|---|---|---|---|---|
| none (now) | 3.69 mm | .452 .446 .522 .538 .551 .481 | .487 .477 .521 .566 .572 .536 | .365 |
| 21 frames (0.7 s) | 0.74 mm | .383 .450 .536 .534 .498 .390 | .380 .454 .534 .537 .501 .383 | .364 |
| 31 frames (1.0 s) | 0.73 mm | .401 .481 .551 .542 .522 .395 | .405 .484 .551 .546 .525 .393 | .365 |
| my own tracker | 0.37 mm | .430 .488 .577 .580 .544 .421 | .432 .483 .573 .580 .540 .416 | |

Deadlift jitter: 0.43 mm now, 0.12 mm after.

## 2. Rep 3: "0.02 m/s, 1 cm"

The debug app shows ROM 1 cm for rep 3 (the main app had luck). `VideoRepDetector.floorBefore` takes every still sample (under 0.05 m/s) in the 0.5 s before lift-off. In a fast touch and go the lowering takes less than 0.5 s, so the only still sample is the lockout of the rep BEFORE: 16.86 s, 22.3 cm above the chest. Lift-off is at 17.36 s. The floor is then the lockout, and the ROM is about 1 cm.

Right for all six reps: the lowest point (chest).

## 3. The edge shakes, the template drifts: use both

`squat_220_track.csv`: 220 kg x 1 squat, from the side, 30 fps (saved as a bench press by mistake). In the same video I followed the whole plate; my circle lies on the plate in every frame I looked at.

- Edge (yImg): right on average, but jumps by 0.5 to 1 cm from frame to frame (a rack post beside the plate). Jitter 2.1 mm.
- Template (yOther): very steady, but it follows the end of the bar, which sticks out. When the bar is low the camera sees that end lower than the plate. So it drifts by up to 1 cm, slowly.

Together they're right: place = template + (edge - template), with the bracket smoothed over time (median of 5 frames, then about 0.8 s). So the slow part comes from the edge and the fast part from the template. Then add the smoothed camera correction from part 1.

| | jitter now | jitter after | peak now BW 4/5/6 Hz | peak after BW 4/5/6 Hz | my tracker 5 Hz |
|---|---|---|---|---|---|
| Squat | 2.10 mm | 0.29 mm | .726 .738 .744 | .717 .721 .722 | .720 |
| Deadlift v0.170.3 | 0.51 mm | 0.09 mm | .363 .365 .367 | .361 .361 .361 | |
| Deadlift before the jump fix (docs/edge_jumps) | 4.50 mm | 0.10 mm | .382 .403 .429 | .361 .361 .361 | |
| Bench, 6 reps | 3.75 mm | 0.41 mm | see part 1 | 5 Hz: .424 .454 .543 .560 .525 .406 | .433 .483 .574 .581 .544 .419 |

## 4. Today's filter reads the peak too low

With the steady track, 4, 5 and 6 Hz give nearly the same, so the shake is gone and the rest is real movement. Savitzky-Golay over 0.3 s (used for lifts of 1.5 s or more) cuts it: squat 0.65 instead of 0.72 m/s (9% too low), bench reps 5 and 6 by 8 to 12%, slow deadlift 1 to 2%.
Decision: Butterworth, 5 Hz final cutoff after both passes.

## Expected after all repairs (scale of each CSV, Butterworth 5 Hz)

| | reps | ROM cm | peak m/s | slow point | second peak |
|---|---|---|---|---|---|
| Bench | 6 | 23, 23, 24, 26, 31, 30 (+/- 1.5) | .424 .454 .543 .560 .525 .406 (+/- .02) | | |
| Squat | 1 | 61.7 (+/- 1.5) | .721 at 55 cm (+/- .02, 4 cm) | .187 at 24 cm (+/- .015, 3 cm) | the peak itself |
| Deadlift | 1 | 53 to 54 as today | .361 at 19 cm (+/- .01, 3 cm) | .287 at 29 cm (+/- .015, 3 cm) | .343 at 43 cm (+/- .015, 3 cm) |

## 5. Known, not solved here: the scale

The outline went around the whole stack of three plates (its centre is 119 px beside the hub). In the 4K frame at 9.0 s the big plate is 445 px high. With 45 cm that is 1.0 mm per px, the app has 0.8. So all lengths and speeds of this video are about 20% too small. Speed loss in % isn't affected.
