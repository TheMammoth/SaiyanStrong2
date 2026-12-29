# Spec: film pull-ups, chin-ups and dips with taps on the body

Release v0.167.0 (versionCode 218). Asked for by Orest on 2026-12-29: "it still asks me to tap on a plate. We have to tap on the hand and the shoulder." This is part B of `docs/grip_spec.md`, made smaller. Look: `docs/body_points/preview.html` (positions of the texts are examples, use the app's own components).

**Corrected in v0.167.1 (versionCode 219), only for dips:** the arm goes from the bony point of the shoulder to the crease of the wrist, exactly where the tape measure was. On a dip he's stacked on his wrist, so the 5% of the height for the hand made the arm too long, and the middle of the round part of the shoulder isn't where the upper arm is measured from. Pull-ups and chin-ups stay as they were until there's a real video of them. New for all body lifts: tap the middle of the belt.

No new database version. Nothing goes over the internet.

Lifts: Pull-Up (72), Chin-Up (73), Dips (Chest) (52), Dips (Triceps) (68). Called "body lifts" here. For all other exercises **nothing changes**: they keep the plate, also squat, bench and deadlift.

## 1. The idea

There's no plate, so:
- **The arm is the ruler.** On a picture with straight arms he taps his hand (dips: his wrist) and his shoulder. The app knows his arm in cm, so it knows how many cm a pixel is.
- **The belt is followed.** The shoulder can't be: tested on one picture of his, tilted by computer. The side of a dark belt was found within 1 cm up to 30° of tilt, with a pattern of 6 cm to each side. The shoulder and a plain shirt were up to 20 cm off.
- **Then tested on a real video of his** (dips, 8 reps, 30 pictures a second, filmed at an angle from behind, phone in the hand or leaning), with a copy of the app's follower in Python: pattern 6 cm to each side, cut once at the top of a rep and never changed. 432 of 432 pictures found, the worst match 0.92 (the limit is 0.55). All 8 reps found, the small hop at the start not counted. 33 to 41 cm per rep and 0.48 to 0.63 m/s, with an arm of 70 cm that was assumed. The shoulder gave a distance of 66 cm, which is wrong. The camera correction matters: without it single pictures were up to 13 cm off. Pull-ups weren't tested.
- **Which spot on the belt**, on a real video of his: the middle of the belt stayed within 2 cm, its edge and a white band slid up to 13 cm.

## 2. What Orest sees

After trimming, for a body lift:

**Step 1, pick the picture.** The player as now, with play and the red line. Title "Straight arms". Text for pull-ups and chin-ups: "Pause where you hang with straight arms". For dips: "Pause at the top, with straight arms". Red button "Use this picture". A tap on the video does nothing here.

**Step 2, the taps**, on that still picture, large. Title and text change with every tap, chips show where he is:
1. Dips: "Tap your wrist", "The crease of your wrist. The arm nearest to the phone." The chip and TalkBack say "Wrist". Pull-ups and chin-ups: "Tap your hand", "The middle of one hand, on the bar."
2. "Tap your shoulder". Dips: "The bony point on top of the same shoulder, at the outer edge. Where you measured your upper arm from." Pull-ups and chin-ups: "The joint of the same arm: the middle of the round part." A red line goes from the first tap to the shoulder.
3. "Tap your belt", "On the side nearest to the phone. Tap the middle of the belt, not its edge and not a white band. No belt? Take a spot with a clear edge or print, not plain cloth." (pull-ups and chin-ups: "The middle of your back." in place of the first sentence) A ring shows the size of the pattern.
4. Only pull-ups and chin-ups: "Tap your other hand", "For your grip width. You can skip it." with the button "Skip".

Every point can be dragged until he goes on. While a finger is on the picture, a round magnifier shows the spot under it, away from the finger. "Undo" takes the last point away, before the first point it goes back to step 1. After the last tap the red button "Follow it".

Refused with a clear sentence: a point outside the picture; hand (wrist) and shoulder closer than 8% of the picture's height ("Your arm is too small in the picture. Film closer."); the pattern around the belt isn't completely in the picture ("Your belt must be completely in the picture.").

**Step 3, following**, the screen that's there now, with "your belt" in place of "the plate" in every text. Lost: "Lost your belt. Tap it again." A tap there continues exactly at the tapped point; no plate is looked for.

**Step 4, "Is this right?"** in place of the plate check: the still picture with the points, then
- "Arm, shoulder to bar (cm)", for dips "Arm, shoulder to wrist (cm)", filled in from his body measurements, and he can change it for this video (30 to 110 cm). Below: "From your body measurements." or, when `BodyLengths` had to estimate a part of the arm, "Estimated from your height. Measure your arms once in Settings." Without a height the field is empty and has to be filled in; the text below then says from where to where: for dips "from the bony point of your shoulder to the crease of your wrist".
- Pull-ups and chin-ups with a fourth tap: "Grip width in the video ≈ 74 cm" and the button `Save it in "Normal"` with the name of the style of this set. It writes `gripWidthCm` of that style, rounded to whole cm. Only after a tap, never by itself. No button without a style.
- The fields that are there now: exercise, weight, RPE, set type, style. The weight's label is "Weight with your body (kg)" and it's filled in with his last bodyweight, if there is one.
- "Analyse", "Back to the video".
- No plate size anywhere.

**Result:** as for the other lifts: speed per rep, distance, speed loss, power, path, video to post, rep card, compare. Every number says "est.", never "Measured". The sheet behind it says why: "Your arm is the ruler here, not a plate. A tap that's 2 cm off makes the numbers about 3% wrong. Compare with your own videos, filmed the same way."

"Fix plate size" isn't offered for these videos. A distance far from the usual one says "… cm is far from your usual … cm. Were the taps on the hand and the shoulder?" (dips: "on the wrist and the shoulder") with the button "Tap again" for a new result (to step 1), without a button for a saved one.

**Where to start it:** Home, "Scan a lift"; the camera button of a set in the workout, now also for these four; "Film a set" on the exercise page; a video kept for later. All the same flow.

**Filming tips**, one line and the card, for body lifts:
- Dips: "From the side · 3 m away · phone still, at the height of your belt · wrist, shoulder and belt in view the whole time".
- Pull-ups, chin-ups: "From straight behind · 3 m away · phone still, at the height of your back · both hands and your belt in view the whole time".
- Also on the card: "Wear a belt, or tuck your shirt in: loose cloth moves on its own." and "Trim off climbing up and down."

## 3. How it's worked out

- `armCm` = the field of step 4. Pull-ups and chin-ups: `BodyLengths.armCm`, shoulder to the bar in the hand. **Dips: upper arm + forearm**, nothing for the hand, also with a knuckle height (that one goes to the hand). A missing or impossible upper arm or forearm is estimated from the height as in `BodyLengths`, and the page says so. `BodyLengths.armCm` itself doesn't change: body mechanics, grip distances and kJ use it.
- Pull-ups, chin-ups from behind: the whole arm is seen. `metersPerPixel = armCm / 100 / distance(hand, shoulder)`.
- Dips from the side: with wide bars the arm leans away from the camera. `seen = armCm × (1 − GripRom.lostCm(grip of the style, body) / BodyLengths.armCm)`, and `seen` in place of `armCm`: the same share is lost, and that share comes from the arm to the bar. No style or no width: `armCm`. A length he typed loses the same share.
- Grip width = distance(hand, other hand) × metersPerPixel.
- Following: `PlateHubTracker.trackClip/trackClipLive` as it is, with `outline = null`. In a `RepMark`: `plateRadiusPx` so that the pattern is **6 cm** to each side (6 cm / `TEMPLATE_RADIUS_FACTOR`), `maskRadiusPx` = 22 cm, both turned into px with a first scale from the arm. When there's no arm length yet, use 0.386 × 175 cm (dips 0.332 × 175 cm) for this first scale only. Don't change any number of the plate tracker.
- Reference = the still picture, tracked forwards and backwards from there. Reps, speed, smoothing, camera correction: the code that's there. No shift of the track, no plate tilt; how the phone was held (`phoneLeanAt`) counts as for a plate.
- Power: the weight that moves is the one the kJ use (`WorkCalculator`: added weight + bodyFraction × bodyweight, bodyweight closest to the day of the video). Without a known bodyweight: the logged weight. **Only** for power. Label, PR, "vs last time" and the saved weight stay the logged weight. A saved result that's opened again shows the same power.
- Trust: never better than AMBER; RED as now. A new value in `MeasurementConfidence` for "the arm is the ruler", so the text about the plate isn't shown. It's kept in the track file (a field with a default, so old files still open) and is right again when a saved result is opened.
- The measured distance goes into the range of motion as for other lifts ("Video", per style), so kJ follow it.

## 4. In the code

- One place says how an exercise is filmed, for example `ExerciseMechanics.filmedBy`: PLATE (today's `canFilm`), BODY (the four), or nothing. `canFilm` is also used for the warm-up start: that must not change for the four lifts. Where filming is offered, both PLATE and BODY count. "Scan a lift" with an exercise that has neither stays on the plate, as now.
- New class next to `BarPathPlatePicker`, for example `BodyPointPicker`, and its own screens. Don't put a second meaning into the plate classes. `SetTrackState` and `BarPathCaptureUiState` get the points; the flow is chosen in one place. `applyTrackState` must not call the plate check for a body lift.
- Leaving and coming back while it follows, turning the phone, and Android closing the app work as for the plate.
- Another exercise is picked before saving, from a plate lift to a body lift or the other way round: the track goes, back to the tap page of the new kind, with weight, RPE and trim kept. The same between dips and pull-ups or chin-ups, because the first two taps mean something else: back to the first tap, on the same picture, and a typed arm length goes too. From pull-up to chin-up, or from one dip to the other, everything stays and only the scale is worked out again.
- A saved result that's moved to another exercise keeps its numbers, as now.
- The tracking report works without a plate and gets the points, the arm length and the lift.
- Before a push, look for every text with "plate" that a body lift can still show.
- 150% text, phone on its side, Day and Night, TalkBack: the points have names, and Undo and Skip can be reached.

## 5. Tests to write (GitHub runs them)

Upper arm 36 and forearm 29 = 65 cm for a dip, with and without a knuckle height; scale from hand and shoulder; dips with a grip of 40, 50 and 65 cm; no style; arm typed by hand; grip width from two hands; too short arm; pattern outside the picture; the pattern is 6 cm and the mask 22 cm; power with 0, 20 and 40 kg added and without a bodyweight; the same power when opened again; never GREEN; an old track file opens; `filmedBy` for all exercises (the four are BODY, everything that could be filmed before is PLATE, the warm-up start of all exercises is as before); dips (down first) and pull-ups (up first) find 3 reps; changing the exercise in both directions; the follower on a made-up belt pattern that tilts by 25° and back stays within 2 cm.

## 6. Phone check for Orest

1. Home, scan a lift, Dips: no plate anywhere, but "Straight arms" and three taps: wrist, shoulder, belt.
2. Does the ring stay on the belt the whole set?
3. Is the number of reps right, and is the distance close to a tape measure?
4. Pull-ups from behind with the fourth tap: is the grip width right, checked with a tape?
5. A squat or bench video: everything as before, with the plate.
6. The camera button of a pull-up set in a workout.

## Later, don't build

Finding hands, shoulders and hips by itself; "did the shoulder go below the elbow" for dips; fixing the arm length of a saved result; the wrist for pull-ups.
