# Spec: tripod mode, touch point and height above the bench

Status: **DRAFT of 31 December 2026. Don't build yet.** First the test videos (part 6), then the numbers marked (?) are filled in, then a preview, then Orest says yes.
Base: ZUDON v0.170.5. Kotlin + Compose only, metric units only.

## 0. The first rule: path and speed always come first

Most people only want the bar path and the speed. Those must work for every video: from an angle, by hand, imported.

- Everything in this spec is an **extra**. It appears by itself when the video allows it. If not, it's simply not there: no warning, no empty box, no lower confidence.
- No extra question or step before the result. The tap on the bench (part 5) is offered in Details afterwards, never asked.
- The result screen itself doesn't change. Extras are only in Details.
- Nothing here may change the path or speed of a video that wasn't filmed on a stand.

| Video | Path and speed | Touch point, depth | Height above the bench |
|---|---|---|---|
| By hand | yes | no | no |
| Stand, from an angle | yes | no | no |
| Stand, from the side | yes, a bit more exact | yes | only after tapping the bench |

**Before this spec:** the plate's size must come out the same every time from an angle too (the bench video gave 33 cm once and 29 cm once for the same rep). That helps everybody, this spec only some.

## 1. What Orest gets

1. **Tripod mode.** When the phone stands still, the app notices it by itself and doesn't correct for phone movement. More exact, and faster.
2. **Touch point of every rep.** Does the bar go equally deep every time?
   - Bench: the bar touches lower at the end of the set = chest or arch has dropped. Higher = he didn't touch any more.
   - Squat: the depth of every rep, compared with rep 1. "Cutting depth" when tired becomes visible.
3. **Height above the bench.** How high the bar is above the pad at the chest and at lockout. The chest number shows how high the arch is.

Not part of this: judging if a squat is deep enough for a competition (that needs the hip and the knee), and coaching tips.

## 2. The plate stays the ruler

The bench isn't used for the size:
- It's further from the phone than the plate. At 3 m from the bench the plate is about 2.2 m away, so the bench looks about 35% too small.
- Benches differ (competition: about 42 to 45 cm high), and the pad sinks in.

The bench is only the zero line for part 5.

## 3. Step 1: tripod mode

- **How it knows:** background points between the tapped frame and the other frames. Still = nearly all of them stay within about 1 px (?) for the whole range that is analysed. A slow turn of the phone also counts as movement.
- Look at about every 10th frame first. One that moved is enough to use today's way for the whole video. If all are still, the points of the other frames aren't searched, which saves time.
- Still: the place in the picture is used as it is. The confidence can then be "Measured", if nothing else speaks against it.
- A phone that stands still but gets **one bump**: today's way for the whole video.
- People who walk past, and the lifter, must not count as movement: what counts is whether most of the background stays.
- Saved videos: the track says whether it was a tripod video. Old tracks stay as they are.
- On the result: one short line in "How it was measured": "The phone stood still."

## 4. Step 2: touch point

**For:** lifts that start at the top and turn around at the bottom: squats, bench presses, dips. Not for deadlifts from the floor (the floor is always at the same height).

**How:** for every rep the lowest height of the steady track between the lowering and the lift. All in the same picture, so no zero line is needed. Difference to rep 1, in cm.

- A pause at the bottom: the middle value of the pause, not one single frame.
- Under 1 cm (?) = "same". Nothing smaller is shown as a difference.
- Only with a phone that stood still, otherwise not shown. (A moving phone can fake several cm.) The filming tips say once that a stand gives more numbers.
- Not above 15 degrees off the side: moving forwards or backwards then looks like up or down.
- Only from 2 reps on. Confidence "Path only": hidden.

**Texts (bench)**
- Heading: "Touch point"
- Per rep: "Rep 5: 2 cm lower than rep 1", "Rep 3: same", "Rep 6: 3 cm higher than rep 1"
- Below, only if the last reps are clearly different (2 cm (?) or more):
  - lower: "The bar came down further at the end. Your chest or arch may have dropped."
  - higher: "The bar stopped higher at the end. Maybe it didn't touch your chest."

**Texts (squat)**
- Heading: "Depth"
- "Rep 5: 3 cm higher than rep 1" and below: "You went less deep at the end of the set."
- Small line: "Compared with rep 1. This doesn't say if it's deep enough for a competition."

The app says "may" and "maybe": it sees the bar, not the body.

**Where:** in Details, under "Each rep", as a small panel with one short line per rep. A picture with 5 to 6 small marks on one line shows it at a glance. Preview first.

## 5. Step 3: height above the bench

- In Details the user can tap "Measure from the bench" and then the **top edge of the pad on the side of the phone**, once. Optional, only for lying bench presses, and only when the phone stood still.
- Shown: "Chest: 27 cm above the bench", "Lockout: 58 cm above the bench". Measured to the middle of the bar.
- Rounded to whole cm, always with "about".

**The phone's height decides how exact it is.** Calculated (100 cm above the floor = bar at lockout, plate at 2.3 m, phone angle right within 1 degree, sizes within about 3%):

| Lens above the floor | If only the plate's size is used | With the distance worked out |
|---|---|---|
| 45 cm = bench height | about 0 cm wrong | +/- 1 to 2 cm |
| 90 cm | about 8 cm wrong | +/- 2 to 2.5 cm |
| 140 cm | about 17 cm wrong | +/- 4 cm |

At bench height the pad lies on the horizon of the camera, so it doesn't matter that it's further away.

- **Recorded in ZUDON:** the app knows the lens (`BackLens`) and the angle of the phone (`PhoneTilt`). Distance to the plate = focal length in px x plate size / plate size in px. The edge of the pad is about 50 cm (?) further away. From both heights in the picture the real difference follows.
- **Imported video:** lens and angle aren't known. Then only with the phone at bench height, and only if the test shows that it works. Otherwise not offered.
- If the test isn't within 3 cm of the tape: this step isn't built.

## 6. The test videos

Phone on a stand, straight from the side, 2.5 to 3.5 m from the bench, 1x, stabilization off, lens **at bench height**. The whole plate and the whole bench in the picture. Record in ZUDON.

| Set | What | Shows |
|---|---|---|
| A | Bench, 5 normal reps | how much the touch point changes by itself |
| B | Light bench, 5 reps: reps 1 and 2 on the chest, reps 3 to 5 on a folded towel | does the app see a known difference? |
| C | Squat, 3 to 5 reps | depth |
| D | Like A, but with the phone at about 1.4 m | does the distance calculation work? |
| E | Like A, and somebody bumps the stand once | tripod mode must switch off |

**With the tape:** floor to the top of the pad, floor to the lens, lens to the pad, lens to the plate, plate diameter, towel thickness (pressed together), and the bar above the pad once at lockout (held in the rack at that height, or with a helper).

Claude works out all sets by hand first and fills in the numbers marked (?).

## 7. When is it good enough?

| Step | Passed when |
|---|---|
| 1 | Sets A to D are "still" and E isn't. A known still video has under 0.3 mm of shake, and the numbers of older test videos stay the same. |
| 2 | Towel difference right within 1 cm on all three reps, and the two reps before it within 1 cm of each other. |
| 3 | Chest and lockout within 3 cm of the tape, in A and in D. |

A step that doesn't pass isn't built. The others don't depend on it, except that 2 and 3 need step 1.

## 8. How it's built

One update per step, in this order. Between them Orest checks on his phone.

1. v0.171.0: tripod mode
2. v0.172.0: touch point and depth
3. v0.173.0: height above the bench (needs one more tap and one more number saved with the track)

- No new database version: everything is worked out again from the saved track.
- New rules in their own files under `domain/util`, tested without a phone. The tracks of the test videos (CSV, no videos) become test data.
- Nobody but the user sees it: nothing is sent anywhere.

## 9. Open questions for Orest

1. ~~Compare with rep 1, or with the middle of all reps?~~ **Decided by Orest, 31 December 2026: every rep is compared with rep 1.**
2. Show it for warm-up sets too? Suggestion: yes, in Details, without the sentence below.
3. Later: the touch point over weeks ("your arch got 2 cm higher")? That would need the height above the bench, so only after step 3.
