# Overhead press and bench press from 45 degrees (v0.169.0)

**Replaced in v0.170.0 by `docs/bendable_man_spec.md`:** the man now has the lengths of each body. The two pictures, `turned.json` and the scripts named here are gone.

Wanted by Orest on 2026-12-29: from the side these two lifts are hard to understand, so they're shown from **45 degrees**. The stick figure goes away. White man, ink muscle lines, **no red muscles**. Red is only for the line of force and the bar path. Goal: `docs/turned_man/reference.png`, painted by `scripts/side_man/draw_turned.py` from the app's files alone.

Squat and deadlift stay from the side (docs/side_man_v2_spec.md): there the levers count.

## 1. The files, in `app/src/main/assets/biomechanics/`

- `overhead_press.webp`, `bench_press.webp`: 25 frames of 640 x 640, five in a row, no gaps. Made like the pictures of `exercise_motion`: **red = the man and the bar, green = nothing, blue = the bench and rack**, each from 0 to 224.
- `turned.json`: `size`, `columns`, `frames`, and per lift (`OVERHEAD_PRESS`, `BENCH`):
  - `file`
  - `points`: per frame [middle of the bar, the floor under it, near end of the bar], each [x, y] in units of 640
  - `straight`: two points, a straight up and down line for comparison
- Frame 0 = rack (press) or lockout (bench). Frame 24 = lockout (press) or chest (bench). The frames lie at equal distances along the bar path.

## 2. Which frame

`half = 1 - |2 * progress - 1|` (0 at both ends of the slider, 1 in the middle), frame = round(half * 24). The lines always use the same frame as the picture. The slider's marks stay: Rack, Lock, Rack and Lock, Chest, Lock.

## 3. Painting, from back to front (units of 640)

1. Bench and rack in `colors.machine`.
2. The man in the panel colour, moved 3 units in 12 directions: his edge.
3. The man in ink.
4. **Line of force**: dashed from the middle of the bar to the floor, red 3.4 wide, dash 8, gap 7, with a panel-coloured edge.
5. **Straight line**: thin dots (2 wide, dash 4, gap 5) in `colors.muted`, between the two points of `straight`.
6. **Bar path**: the near end of the bar through all 25 frames as one red line, 4.6 wide, with a panel-coloured edge of 9. Always the whole path.
7. Red dots with a panel-coloured edge: near end of the bar (radius 7), middle of the bar (7), floor (5).

Use the code of `MotionPainter` that paints a frame with a `ColorFilter`; don't make a second copy of it. No pixel loops. No speed lines, shake, words or impact here: this is the calm page.

The picture is square, as big as the place allows, in the middle, nothing cut off. Decoration: no content description.

## 4. Movement

The same clock and controls as the squat (`rememberRepClock`, `ManControls`): it plays by itself, Stop / Play, the slider. "Moving panels" off or animations off: he stands still at the chest (bench) or halfway up (press).

## 5. Loading

Read `turned.json` once. Decode only the picture of the open page, off the main thread, as `RGB_565` (about 20 MB), and let it go when the page closes. Until then an empty panel. Broken or missing file: empty panel and the text below, no crash.

## 6. What the page says

He's one animation, the same for every body. The page must not claim that he has your lengths:
- Bench: instead of "The bar moves X cm here. The app uses ...": "The app uses **X cm** for your bench press (source)." with the ≈ as now.
- Both, instead of "This is a model made from your lengths. ...": "This man is the same for every body. He shows the movement, not your own lengths."
- New, both: "The red curve is the way of the bar. The dotted line is straight up, to compare."
- New, bench: "The bar goes from the lower chest back over the shoulders, so it also moves towards your head."
- New, press: "The bar goes around the face and ends over the middle of the feet."
- "Your arch and grip width aren't drawn" stays.
- No centimetres for the sideways movement: they belong to the animation, not to him.
- The facts of the four body types stay as they are.
- **"Compare with another build" isn't shown for these two lifts**: both men would be the same.

The six cards, their two chips, "Compare all four" and Custom stay with squat and deadlift only.

## 7. What goes away

Everything of the stick figure that nothing uses any more: `StickmanCanvas`, `StickmanRenderer`, `StickmanKinematics`, `StickmanInterpolator`, the `nodes`, the keyframe files, and their tests. **Check every use first** (for example `WeakPointFinder` and the texts in the keyframe files): numbers and texts that something still needs stay.
