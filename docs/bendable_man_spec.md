# Spec: the man you can change, in all four lifts (v0.170.0)

Orest approved the preview on 29 December: `docs/bendable_man/preview.html` (open in a browser). His words: "I need all lifts to
show like ddl and squat. Also all the sliders to adjust the length of each limb and they all change the lifting technique",
then "Yes make them all adjustable".

Today the overhead press and the bench press are one fixed animation, "Shoulder width" does nothing and there is no arm slider.
After this, every man in Body mechanics (Me, the four types, Custom) is drawn with his own lengths in all four lifts.

## Files in docs/bendable_man
- `man_overhead_press.json`, `man_bench_press.json`: the outlines of the man, 25 pictures per lift. Move them to `assets/biomechanics/`.
- `bend.js`: the calculation and drawing of the two presses. This is the reference: port it, don't invent another one.
- `side.js` and the script in `preview.html`: squat and deadlift with the new arm lengths, the slider texts, the numbers, the sizes.
- `check.json`: numbers for the tests. `pages.png`, `extremes.png`, `grip_widths.png`: how it should look.
- `bend.py`, `pack.py`: how the two files were made. Move them to `scripts/exercise_art/`. They need Orest's 3D sources, so don't run them.

## 1. The data
One file per lift, read only when that lift is opened, off the main thread, kept in memory after that. If a file can't be read, show the
text of the page without a picture; no crash.
mm; x = his left, y = up, z = forward. `joints` per picture. `man` = outlines: `line` false = body, true = muscle line; `at` = x,y,z per
point; `bones` = per point: count, then (bone, weight in thousandths) pairs. Bones in order: trunk, head, then thigh, shin, foot, upper arm,
forearm, hand of the left side, the same for the right. `bar` = outlines of bar and plates. `bench` = the bench, flat, in 640 units.
Overhead press: picture 0 = rack, 24 = lockout. Bench: 0 = lockout, 24 = chest.

## 2. The calculation (pure Kotlin in domain/util, no Android)
Port `pose`, `elbow`, `bone`, `movers`, `flat` and `alongBar` from `bend.js`.
- Input: how much longer each part is than the balanced man (1 = as drawn): thigh, shin, torso, upper arm, forearm, shoulder, hip, foot;
  the height in cm; optionally his own grip width in cm.
- Test against `check.json`: joints and picture points within 1 mm. Cases "same", "arms", "all" (their inputs):
  same = everything 1, height 183; arms = upper 1.2, forearm 0.9; all = thigh 1.2, shin 0.9, torso 1.1, upper 0.85, forearm 1.15,
  shoulder 1.2, hip 1.3, foot 1.2, height 170, grip 70 cm. `grip` = half the grip width. The key ends with the picture number.
- Also test every slider at both ends, and all at the lowest and all at the highest together, in both lifts and all 25 pictures:
  no NaN, the arm never longer than upper arm + forearm, feet on the floor.
- Use float arrays, not a list object per point. The points of a man in one picture are the same until his lengths change, so keep them
  per man and picture. While a slider is dragged, calculate only the picture that is shown.

## 3. The drawing
Port `drawTurned`: bench, body edge in the panel colour (2.4 cm), body, muscle lines, bar with its edge (1.8 cm). Colours from the theme.
Both halves of the rep use the same 25 pictures and RepTiming, as now.
- Size: `turnedScale` in the preview. On the cards and in Compare all men share one size, so the difference is visible. He never leaves the box.
- Red, on the big picture only, not on the cards: the line of force (dashed, from the middle of the bar to the floor), the path of the bar
  at its near end, and the thin dotted straight line next to it. The path is that man's own.

## 4. Lengths
- `LimbRatios`: add `upperArmRatio = 0.186f` and `forearmRatio = 0.146f` with defaults, so a saved Custom and an old backup still load.
  Values outside the slider ranges are brought to the nearest end when they're loaded.
- `BuildLengths`: every type gets upper arm, forearm, shoulder and hip.
  Long Femur: upper arm .197, forearm .155. Short Femur: .175 and .137. Proportional and Wide Hip: .186 and .146.
  Shoulder half .09 for all; hip half .07, Wide Hip .105.
- Deadlift arm = upper arm + forearm + .05 of the height. Wide hips or narrow shoulders make the grip wider, which costs reach: formula in
  `side` in the preview (`gs`, `arm0`, `d0`). For Me nothing changes there: his arm is measured.
- Squat: the drawn forearm gets longer or shorter with the forearm; nothing else.
- "Me" in the presses: thigh, shin, back, upper arm and forearm from his measurements. Forearm = the measured one; without it, the arm from the
  knuckle height minus the upper arm minus .05 of the height; without that, the average. Shoulder, hip and foot as in Proportional.
  Bring each to its slider range for the drawing only.
- Me on the bench: a style with a grip width is drawn with that width.
- Kilojoules, bar speed, range of motion and joint demand don't change. This is only the drawing and its own numbers.

## 5. The pages
- Body mechanics: four chips Squat, Deadlift, Overhead press, Bench press. All six cards show the chosen lift. Presses: "Bar moves ≈ 61 cm"
  under the name. Squat and deadlift keep "40° forward".
- The page of a man, "Compare with another build" and "Compare all four": for all four lifts.
- The page of a man has a new button "Change these lengths" (Me and the four types). It opens Custom in the same lift with that man's lengths.
  Nothing is saved until Save. If a Custom is already saved, one line above Save says "Save replaces your saved Custom."
  A turned phone or coming back to the app must not lose the lengths he is changing.
- Custom: the four chips, the big picture with red lines, three numbers, the rep slider, then eight length sliders, "Back to balanced", Save.
  The picture stays visible while he drags if the screen has room for it (it's the point of the page): keep it fixed at the top and let only the
  sliders scroll. On a low screen everything scrolls.
- Changing the lift keeps the lengths.

### Sliders (share of the height, shown in cm of his height)
Thigh .17–.30, Shin .19–.33, Back .22–.35, Upper arm .15–.225, Forearm .115–.18, Shoulder width .07–.115 (shown × 2), Hip width .05–.105
(shown × 2), Foot length .07–.14 (shown × 1.45). Order and the line under each slider change with the lift: take them from `DOES` in
`preview.html`, word for word. Each slider's name, value and line are read out by TalkBack.

### Three numbers under a press
- "≈ 61 cm the bar moves": the app's normal distance for the height (bench .20, press .332 of it) × how much further this man's bar moves
  than the balanced man's. For Me: the distance the app uses for him, with the same ≈ rule as today.
- "≈ 56 cm grip width". Me with a grip width in his style: that number, without ≈.
- "≈ 12 cm bar to shoulder line", in the shown moment.
The bench grip stops at 81 cm unless a style says more.

## 6. Texts
- Remove "This man is the same for every body. He shows the movement, not your own lengths."
- "Your arch and grip width aren't drawn." → "Your arch isn't drawn." If the style has no grip width, add "The grip width is an estimate."
- Card texts: Long Femur "Long thighs and arms, shorter back"; Short Femur "Short thighs and arms, longer back". The others stay.
- Check the texts of the four types in `build_texts.json` for the two presses: nothing may say that all men are the same any more. Long arms: a
  longer way for the bar. Short arms: a shorter way. Don't promise more than that.
- Keep the line that this is a model and the real body can differ.

## 7. Remove
`overhead_press.webp`, `bench_press.webp`, `turned.json` and the code that only they use. Keep `FrameSheet` and everything the Exercises tab uses.

## Not in this version
Arch, sumo, styles for the overhead press, joint demand for presses, red muscles (they belong to the Exercises tab).
