# The muscle man in Body mechanics (v0.168.0)

**Accepted by Orest on 2026-12-29: look A.** The plain tube man of Body mechanics is replaced by the muscle man of the exercises, for the **squat and the deadlift**. He is white with ink muscle lines. **No red or light red muscles here**: those are in the Exercises tab. The only red is the line of force: the levers from the bar to the floor, the hip and the knee.

Pictures: `docs/side_man_v2/preview_six_bodies.png` (goal), `docs/side_man_v2/reference.png` (made from the app's file by `scripts/side_man/draw.py`).

## 1. What changes and what doesn't

- Changes: only how he is drawn. Everywhere `SideManPicture` is used: the cards, the big page, Compare, Custom.
- Stays: `BodyStickmanBuilder`, `BuildLengths`, `ManPose`, all numbers, the clock, the slider, the controls, the view height, the levers (`levers()` in `SideManPainter`), the floor. Bench and overhead press keep the stick figure.
- Cards still have no levers, as now.

## 2. The file `app/src/main/assets/biomechanics/side_man.json`

`parts`: `leg`, `trunkSquat`, `upperArm`, `forearm`, `trunkDeadlift`, `armDeadlift`. Cm, y up, he looks right. Each part:
- `bones`: `name`, `from`, `to` = where the bone is in the drawing.
- `paths`: `tone` (`body` = the outline, ink colour; `line` = muscle line, panel colour), `points` (x, y, x, y, ...), `weights` (per point a list of [bone index, share], shares add up to 1). `body` comes first.
- trunks also: `neck`, `shoulder`.

## 3. Where the bones are now (from `ManPose`)

`along(from, to, share, forward)` as in `SideMan`. `left(d) = (-d.y, d.x)`.

- `shoulder'` = along(hip, shoulder, 0.95, forward = 4.5 in the squat, 0 in the deadlift)
- Squat: `elbow` = `SideMan.elbowOf(pose)`, `wrist` = along(elbow, bar, 0.8)
- Deadlift: `elbow` = along(shoulder', bar, 0.5, forward = -1), `wrist` = 7 cm before the bar on the line shoulder' to bar
- `thigh` hip to knee, `shin` knee to ankle, `foot` ankle to ankle + (10 * footShare, 0), `back` hip to shoulder', `upperArm` shoulder' to elbow, `forearm` elbow to wrist, `hand` wrist to wrist + 5 cm in the direction of the forearm
- `head`: with d0 / d1 = direction of the back in the drawing / now, and n = neck - shoulder in the drawing: neck' = shoulder' + (n·d0) d1 + (n·left(d0)) left(d1). The head bone keeps its length and turns by **half** of the angle the back turned.

## 4. Moving a point

For each of its bones, with from0/to0 (drawing), from1/to1 (now), l0/l1 the lengths, d0/d1 the directions:

    u = (p - from0)·d0,  v = (p - from0)·left(d0)
    u' = u           if u < 0
         u - l0 + l1 if u > l0
         u * l1 / l0 otherwise
    q = from1 + u' * d1 + v * left(d1)

The point is the sum of share * q. So a limb gets longer or shorter, never thicker. `u` and `v` are the same for every pose: work them out once when the file is loaded.

## 5. Drawing order

A part = first every `body` path as a closed line of 2.8 cm in panel colour (round joins), then filled in ink colour with **PathFillType.NonZero** (he folds at the hip, EvenOdd makes holes), then the `line` paths filled in panel colour.

- **Squat**: far leg, plate, trunkSquat, near leg, upperArm, forearm, bar end.
- **Deadlift**: far leg, trunkDeadlift, near leg, armDeadlift, plate, bar end.
- Far leg = `leg` with the knee 4 cm and the ankle 5 cm further back, the hip the same.
- Near leg: the 2.8 cm line only on pieces that end in a point whose share of `back` is below 0.55. Otherwise there is a line across his hip.
- Plate as now. Bar end: 2.8 cm panel, 1.4 cm ink.

## 6. Speed

About 1,800 points per man, and six men move at the same time. Load and prepare the file once, off the main thread, shared by all pictures. Per picture: float arrays and `Path`s that are reused (`rewind`), no new objects per frame. Until it is loaded, draw only the floor.

## 7. Check numbers (tolerance 0.05 cm)

Squat: ankle (0, 7.1), knee (24.7, 49.882), hip (-17.3, 49.882), shoulder (7.621, 96.657), bar (6.588, 94.719), lean 28.047, foot 1. First `body` path, points 0, 20, 40:

| Part | 0 | 20 | 40 |
|---|---|---|---|
| leg | -11.56, 65.64 | 15.86, 44.90 | -4.09, 5.12 |
| trunkSquat | 39.40, 125.52 | 9.64, 105.51 | -7.91, 77.87 |
| upperArm | 16.99, 98.14 | -4.79, 79.55 | 9.03, 76.53 |
| forearm | -1.00, 79.08 | 7.04, 90.56 | 6.83, 95.07 |

Deadlift: ankle (0, 7.1), knee (10.248, 55.425), hip (-31.609, 58.891), shoulder (10.248, 91.403), bar (6.588, 22.5), lean 52.162, foot 1:

| Part | 0 | 20 | 40 |
|---|---|---|---|
| leg | -21.10, 71.88 | 1.01, 51.08 | -3.74, 4.69 |
| trunkDeadlift | 43.56, 116.45 | 13.32, 102.12 | -20.48, 76.64 |
| armDeadlift | 8.29, 98.67 | 4.43, 56.76 | -1.16, 18.99 |

## 8. Two small things on the cards

- "39° forward" has a gap that is much too wide after the degree sign (probably the wide ° of the Japanese font). It should look like one normal space.
- On Orest's phone Wide Hip and Custom were at another moment of the squat than the other cards, although all get the same clock. Find out why and make all six squat together.

## 9. The deadlift is easy to find

The cards of Body mechanics have two chips on top, **Squat** and **Deadlift** (Squat first). All six men do the chosen lift at the same time, also standing still. The lean text on the card belongs to the chosen lift. A tap on a card still opens the same page as now, with the chosen lift already picked if that page lets you pick one.
