# Spec: the new man for all 150 exercises (v0.159.0)

**Since v0.162.0 `docs/muscles_spec.md` replaces the colours and the channels of the pictures described here (main muscle, helping muscle, 142 pictures).**

Accepted by Orest on 2026-12-27: the look, the impact ("perfect"), only the right form, the squat pages too, the lists too, the sound word only on the first rep. Written against v0.158.0. The model is `docs/moving_man/preview.html`; it wins over this text for how things look and move. It reads the files of the app, so serve the repo root (`python -m http.server`) and open `/docs/moving_man/preview.html`.
No new database version. Nothing is calculated differently. Nothing goes over the internet.

## 1. The files

`docs/moving_man/files.zip` has everything ready. Unpack it, put the files in their places, then **delete the zip. Never commit it** (the pictures would be in the repo twice).

| In the zip | Goes to |
| --- | --- |
| `assets/exercise_drawings.json` | `app/src/main/assets/`, replaces the old one |
| `assets/exercise_motion.json`, `assets/exercise_motion/*.webp` (141) | `app/src/main/assets/` |
| `scripts/exercise_art/` | `scripts/exercise_art/` (makes the files again; don't run it) |
| `licences/*.txt` | `docs/licences/` |

**`exercise_drawings.json`**: the same format as before, with two additions.
- A third tone, `muscle`: the working muscle. It lies on top of `body`. It has **no line around it**.
- `tile`: a list of layers like `start` and `finish`, one picture for small dark tiles. The man fills it, from the angle where you know the exercise best, with thicker lines.
- Paths use small letters (`l`, relative) and holes. Fill rule: non-zero, the default. No rings and dots any more; the fields may stay.

**`exercise_motion.json`**: `size` 480, `columns` 5, and per drawing name (the same names as in `exercises` of the drawings file):
- `kind`: `floor`, `drive`, `press`, `cycle` or `calm`. `frames`: 20, or 30 for `cycle`.
- `seconds`: only `cycle`, one whole round. `hit`: only some `cycle`, the frame of the hit.
- `weights`: per frame the two plates as [x, y, radius], in units of 480. Only for barbells of the big lifts.
- `word` and `wordAt`: the sound word and the middle of it.

**The pictures**: frames of 480 × 480, five in a row, no gaps. They aren't pictures to show: **red = the man and his weights, green = the working muscle, blue = the machine**, each from 0 to 224 (soft edges). The app paints them, so Day and Night need only one file.

## 2. The page of an exercise: one moving panel

`StartAndFinish` becomes one square panel for every exercise that has a motion (all 150). As wide as the page allows, at most 340 dp. The panel shape, the numbers and all formulas are in `frame()` of the preview, in units of 480; keep them in one object, like `SideManSizes`.

From back to front:
1. The panel (slightly crooked), speed lines, machine, all cut off at the panel.
2. The frame of the panel.
3. The man with an edge in the colour of the panel. **He isn't cut off**: head, feet and plates go over the frame. So the panel is smaller than the square around it.
4. The sound word lies behind the man and above the frame.

**Painting:** draw the frame three times with a `ColorFilter.colorMatrix`: the man (red + green as alpha) in ink, the muscle (green) in red, the machine (blue) in the machine colour. The edge: the man in the panel colour, moved 5 units in 12 directions. No pixel loops in Kotlin.

**Movement** (`PH` and `at()` in the preview): per kind the seconds, the curve and the moment of the hit.
- `floor`: explosive up, short stop, down faster and faster, hit when the plates land. `drive`: slowly down, stop, explosive up, hit at the top. `press`: explosive up, hit at the top, slowly down. `calm`: slow and even, no hit. `cycle`: one round after the other, hit at `hit`.
- At the hit: shake, a slightly bigger man, a burst of speed lines; for `floor` also splinters under the plates. While he drives: stronger lines and streaks behind the plates. Never a flash of the whole panel.
- `calm` and `cycle` without `hit`: quiet lines, no shake, no word.
- **The sound word only on the first rep** after the page is opened, and only if "Sound words on screen" is on. No sound, no vibration.
- It plays by itself while the panel is on the screen and the page in front. "Moving panels" off or animations off in Android: a still picture (the `main` side), quiet lines, no word.
- Decoration: no content description, as before.

**Loading:** read `exercise_motion.json` once. Decode only the picture of the open page, not on the main thread, as `RGB_565` (about 9 MB, 14 MB for `cycle`), and let it go when the page closes. Until it's there: the `main` picture in the same panel. If a file is missing or broken: that still picture stays, no crash.

## 3. Everywhere else: the new still pictures

One man in the whole app, so the change is in `ExerciseArt.kt` and in the painter of the opening, not in the screens.
- **Small dark tiles** (`dark = true`): `tile`. The whole man with some air around him, nothing cut off at the bottom (today the feet are cut off in the list of exercises). In the middle of the tile, however high the row is.
- **All other pictures** (cards, workout, summary, share card, history, recap): `start` / `finish` / `main` as today, with the muscle in red.
- **On red** (PR page, PR cards): the man black with a white edge, the machine as today, **without the muscle**: red on red can't be seen.
- **The opening of a recap**: the muscle in red too, on a red panel without it. `boundsOf` works with `body`.
- **Pictures without an exercise**: `HeroPose` squat, bench, deadlift and press take the drawings of exercise 1, 3, 2 and 4, so no old figure stands next to a new one. The plate stays. The figures of the eight levels stay as they are.
- Share cards: no graphics layers, they stay empty there (see `clipDrawing`).
- The paths are longer than before (up to about 11 KB). Scrolling must stay smooth: draw a tile once into a picture and only copy it, like `pictureOf` for the cards. Parse the file in the background, as today.

## 4. What goes away

`MovingModels.kt`, `MovingLift`, the box in `SideMan` (`boxUnder`, `ManPart.Box`), `scripts/make_squat_drawings.py`, `SquatDrawings.kt` and their tests. The side-view man stays in Body mechanics: he has the user's own lengths and nothing changes there.

## 5. Licences

Both are MIT and must come with the app. If there is no place for licences yet: Settings, Data and app, a row "Licences" that shows the texts of `docs/licences` (also the fonts and the bell). They have to be in the APK, so keep one copy in the assets. Never use the name or logo of TalktoFit in the app outside this page.

## 6. Tests (write them, don't run them)

- Every seeded exercise has a drawing with `start`, `finish` and `tile`, and a motion; every motion has its picture file.
- Every path can be parsed. Only the three tones.
- `frames`, `weights` and `hit` fit together. The time table: every kind starts at frame 0, reaches the last frame, and the hit is where it belongs.
- The word: only in the first round, not with the switch off, not for `calm`.
- The old tests that compare with `docs/manga/exercise_drawings.json` go away.

## 7. Release

v0.159.0, versionCode 206. The APK gets about 11 MB bigger. Say the real number.
