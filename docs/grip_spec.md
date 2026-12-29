# Spec: grip width for pull-ups, chin-ups and dips

Release v0.165.0 (versionCode 216). Asked for by Orest on 2026-12-29. Only part A is built now. Part B (filming) is written down so it isn't forgotten: **don't build it, don't prepare code for it.**

No new database version: `lift_styles.grip_width_cm` and `set_logs.style_id` are there. Nothing goes over the internet.

# Part A: grip styles (build this)

## 1. What Orest sees

- Pull-Up (72), Chin-Up (73), Dips (Chest) (52) and Dips (Triceps) (68) get styles, like squat, deadlift and bench: the chip on every set, the filter and the card "Styles" on the exercise page, the range of motion list.
- They start with these. He can change, remove and add styles, as now:

| Exercise | Normal | Narrow | Wide |
|---|---|---|---|
| Pull-Up | 60 cm | 35 cm | 85 cm |
| Chin-Up | 40 cm | 25 cm | 60 cm |
| Dips (both) | 50 cm | – | 65 cm |

- A new set gets **Normal**, for any number of reps. If he picks another style by hand, the next sets of that lift get it too, as now. Normal removed = no style.
- Old sets don't change: they have no style and count as before.
- The editor has only a name and one number, from 20 to 120 cm, or empty:
  - Pull-Up, Chin-Up: "Grip width (cm)", and below: "From the middle of one hand to the middle of the other."
  - Dips: "Width of the bars (cm)", and below: "From the middle of one bar to the middle of the other."
- The text on the card for these lifts: "The same lift with another grip. New sets get Normal. Tap the style on a set to change it. A wide grip makes the way shorter, so it's less work." No word about Competition or Gym. The editor of Normal says "Used for new sets."
- The line of a style shows its width: "60 cm".
- On the exercise page, a distance that comes from the grip says where it's from: "From your arm length and a grip of 85 cm". It has "≈".

## 2. How the distance is worked out

A wide grip puts the arms at an angle, so he hangs less deep. One pure function, for example `GripRom` in `domain/util`:

- `arm` = shoulder to the bar in the hand = `BodyLengths.armCm`
- `shoulders` = 0.21 × height, the distance between the two shoulder joints (an estimate, it can't be measured with a tape; it changes the result very little)
- `lost(grip) = arm − √(arm² − ((grip − shoulders) / 2)²)`. Half of the difference is at most 0.9 × arm, so it always has a result.
- **Distance of a style = normal distance − lost(grip)**, never below 5 cm.

The normal distance:
- Pull-Up, Chin-Up: as today (upper arm + forearm; without those measurements 0.33 × height).
- Dips: new formula `DIP` in `RomFormula` and in `exercise_mechanics.json` for 52 and 68: the length of the upper arm, that is down to where the upper arm is level. It's an estimate ("≈"). Without the upper arm: 0.20 × height, as today. This also changes the kJ of old dips when the upper arm was measured. That's right and wanted: they are worked out live.

The order for a style stays as in `RomBook`: its own video, its own tape measure, then **the grip**, then the normal distance. Without a height there is no result, as now. Styles with the same settings share their tape measure, as now.

Not changed: the weight that moves (95% of the body + what's added), power, tonnage, PRs, 1RM. PRs aren't per style.

Example for the tests: height 180 cm, upper arm 33, forearm 27, no knuckle height (so arm = 69, shoulders = 37.8):

| Grip | Pull-Up, Chin-Up | Dips |
|---|---|---|
| 35 cm | 60.0 cm | 33.0 cm |
| 60 cm | 59.1 cm | 32.1 cm |
| 85 cm | 55.8 cm | 28.8 cm |
| 110 cm | 49.8 cm | 22.8 cm |

## 3. In the code

- `StyledLift` gets the four lifts. Every `when (lift)` must handle them; check every place that thinks "has styles" means squat, deadlift or bench (filming, speed-based 1RM, joint demand, compare, body mechanics): nothing may change for those three, and the new four stay not filmable.
- `StyleRole` stays. Normal has the role GYM. The style of a new set is decided in one place: a lift with a Competition style as now (1 rep = Competition), a grip lift = Normal for all reps. A removed Competition style of a squat must not make singles "Gym".
- `LiftStyleEntity.DEFAULTS`: fixed ids exercise × 10 + 1 (Normal), + 2 (Narrow), + 3 (Wide), all added in the same start, also after a restore. A removed or renamed one never comes back by itself.
- `gripWidthCm` means "between the index fingers" for the bench and "from middle to middle" for the four new lifts. Say so in the comment.
- Changing the exercise of a set (`ChangeSetExerciseUseCase`): the set gets the style a new set of the new exercise would get.
- Backup, restore of an older backup, CSV export (style name) and a template or a repeated workout work without special cases.

## 4. Tests to write (not run on the PC)

The table above; grip exactly at shoulder width; extreme grips; no arm lengths; no height; order video, tape, grip, normal; the default style for 1 and 5 reps for all seven lifts, also with a removed style; the defaults are added once and don't come back; old sets without a style keep their kJ for pull-ups; a set moved from bench to dips; every exercise id of `StyledLift` exists with the right name.

## 5. Phone check for Orest

1. Pull-ups in a workout: the chip says Normal. Change it to Wide: the kJ goes down.
2. Exercise page of the pull-up: card "Styles", change the width, distance and kJ follow.
3. Type in his own widths once, measured with a tape.
4. Squat, bench and deadlift: styles as before.
5. An old workout with pull-ups: same numbers.

# Part B: filming pull-ups and dips (later, don't build)

Needs test videos first. The idea so far:

- **Pull-ups from straight behind, dips exactly from the side**, phone on a stand at chest height, 3 to 4 m away.
- **The arm is the ruler**, because there's no plate: a pause with straight arms, a tap on hand and shoulder. The app knows the length of the arm (`BodyLengths.armCm`), so it knows the scale. A tap that's 2 cm off is about 3% off, so every number says "est.".
- **Grip width from the video** (pull-ups only): taps on both hands and both shoulders. From behind the arms lie flat in the picture, so it's right for narrow and wide. The app offers to save it in the style.
- **What is followed:** one clear spot on the body that he taps, like the back of the belt or a piece of tape. Finding hands, shoulders and hips by itself comes later, if at all: a bigger app and less exact with loose clothes.
- **Result:** speed per rep, height, speed loss, kJ. Dips also: did the shoulder go below the elbow?
- **Open questions:** does the follower hold on to cloth that folds; how much does swinging disturb; is the weight on a belt in the way.
