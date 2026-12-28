# Clearer muscles and a muscle map (v0.162.0)

Accepted by Orest on 2026-12-28: thinner ink lines between the muscles, bright red for the main muscles, light red for the helping ones, the map on the page of an exercise. Written against v0.161.0.
The model is `docs/muscles/preview.html`. It reads the files of the app: `python -m http.server` in the repo root, then `/docs/muscles/preview.html`.
No new database version. Nothing is calculated differently. Nothing goes over the internet.

## 1. The files

`docs/muscles/files.zip` has everything ready. Unpack it, put the files in their places, then **delete the zip. Never commit it**.

| In the zip | Goes to |
| --- | --- |
| `assets/exercise_drawings.json`, `assets/exercise_motion.json`, `assets/muscle_map.json` | `app/src/main/assets/` |
| `assets/exercise_motion/*.webp` (142) | `app/src/main/assets/exercise_motion/`, replaces all old ones |
| `scripts/exercise_art/` | `scripts/exercise_art/`, replaces the old ones (makes the files again; don't run it) |

What changed in them:
- **Ink lines** between the muscles of the man. They are holes in `body`, so they always have the colour behind him.
- **The red comes from the app's own list** (`exercise_mechanics.json`: 1.0 = main, 0.5 = helper). So the picture, the map and "Hard sets per muscle" always say the same. Whoever changes that list has to make the pictures again.
- **New camera angles** where the working muscle couldn't be seen (rows, deadlifts, shrugs, face pulls, calves, pushdowns).
- `parallel-bar-dips-triceps` is new: chest dips and triceps dips have different main muscles.

## 2. A fourth tone

`DrawingTone.HELPER`, in the file `helper`: a helping muscle. Like `muscle` it lies on `body` and has **no line around it**. Order in the file: machine, body, helper, muscle.

Two new colours in `MangaColors`:

| | Day | Night |
| --- | --- | --- |
| `muscle` (main) | `#F01030` | `#FF2C44` |
| `helper` | `#FF8CA0` | `#FF93A3` |

They are only for pictures, never for text or buttons. Every place that paints a `MUSCLE` with `redText` today takes `muscle`; `HELPER` takes `helper`: `ExerciseArt.kt`, `MotionPainter.kt`, `OpeningPanelPainter.kt`. The sound word keeps `redText`.
- On red (PR page, PR cards, the red panel of the opening) neither of the two is drawn.
- `SketchPicture` (empty pages) leaves both out, as it does with `MUSCLE` today.
- `boundsOf` in the opening keeps working with `BODY` only.
- Check every `when` and every filter on `DrawingTone`.

## 3. The moving panel

The pictures still have three channels, 0 to 224, but a helping muscle is now **red and green together**:

| | Red | Green | Blue |
| --- | --- | --- | --- |
| Body and weights | 224 | 0 | 0 |
| Main muscle | 0 | 224 | 0 |
| Helping muscle | 224 | 224 | 0 |
| Machine | 0 | 0 | 224 |

Paint the man in this order, with the alpha of each pass:
1. ink: red + green (as today)
2. `helper`: green
3. `muscle`: green − red

`toneFilter` can do that: `red = -1f, green = 1f`. Alpha is cut at 0 and 1 by itself. The edge around the man and the machine stay as they are. One more draw per frame, no pixel loops. Correct the comment of `MotionScene`.

## 4. The muscle map

A panel under the moving picture on the About tab, above the 1RM card: "Muscles".
- On the left the man from the front and from the back, next to each other. On the right "Main" with a small red square and the names, under it "Helps" with a light red square and the names. No helpers = no "Helps". With big text: the men above, the names below.
- `muscle_map.json`: `width` 100, `height` 200, and for `front` and `back` a `body` path and `muscles` (name of `Muscle` → path). Each man is 100 × 200, top left = 0, 0. A muscle that can't be seen from a side isn't in that side.
- Paint per man: `body` in `ink`, then the helping muscles in `helper`, then the main ones in `muscle`. Nothing gets an outline: the lines are holes.
- The names come from `ExerciseMechanics.muscles` with `Muscle.label`, in the order of the file.
- It takes the place of the panels "Primary muscles" and "Secondary muscles", which come from an older and rougher list. An exercise without mechanics keeps those two panels and has no map.
- Read the file once in `ExerciseDrawingRepository`, like the other two, not on the main thread. Missing or broken: only the names, no crash.
- The men are decoration for a screen reader; the names are text. Say "Main muscles: …" and "Helping muscles: …", so the colours aren't needed.
- The panel is an ordinary box of the app (`MangaPanel`), size and ink follow its rules.

## 5. Speed

The drawings have many more points than before (see the size of the file). Paths are made once, as today. Long lists use the kept bitmaps (`tileOf`, `pictureOf`); nothing in a list may draw the paths again while scrolling. `ExercisePicture` with `dark = false` draws its paths directly: where it stands in a list, draw it once into a bitmap like `CardPicture` does.
The drawings are read off the main thread, as today. The first screen doesn't wait for them.

## 6. Tests (written, not run)

- `ExerciseDrawingsTest`: four tones; `helper` and `muscle` come after the last `body`; at every place in the tests where only `MUSCLE` is meant, add `HELPER`.
- Every seeded exercise: its picture shows a `muscle` in start, finish or tile, except the ids where the muscle is hidden (only 136, Smith Machine Shoulder Press).
- `muscle_map.json`: every path can be parsed, every value of `Muscle` is on the front or the back, no unknown name.
- `ExerciseMotionsTest` stays as it is.

## 7. Not changed

Text, buttons, colours of everything else, the wet ink boxes, the size and the timing of the movement, the hit and the sound word, the side man of Body mechanics, the figures of the levels.

## 8. Papers

`docs/moving_man_spec.md`: one line at the top that this file replaces its colours and channels. `docs/exercise_drawings_spec.md`: the fourth tone. `scripts/exercise_art/README.md` comes with the zip. Progress log and "What's next" as always.
