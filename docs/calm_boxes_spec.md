# Calm boxes: crooked rectangles with straight sides (v0.163.0)

Accepted by Orest on 2026-12-28 ("A"), after he saw v0.161.0 on his phone: the wet ink is good, but the waves make him dizzy. Written against v0.162.0.
Model: `docs/calm_boxes/preview.html`, open it in a browser (360 units = 360 dp). The maths is in `box()` and `brush()` there; it wins over this text.
It replaces sections 1 and 2 of `wet_ink_spec.md`. The font (section 3) and everything in section 4 stay.
No new database version, no new files in the app.

## 1. The box

A rectangle cut by hand with a ruler:
- **Four straight sides.** No bend, no wobble, no waves anywhere.
- **Every box is crooked.** One corner stands far inwards, the one across from it a little, the other two hardly. So opposite sides have different lengths and nothing is level.
- **Every line changes its thickness evenly from its start to its end**, thin to thick or thick to thin. The top and bottom go one way, the left and right the other.
- The inner corners are where the inner edges of two sides meet: sharp, never cut off.

| | dp |
|---|---|
| How far a corner stands inwards, at most | 7 (wider than 200), 5 (from 90), 3.5 (below), and never more than 1/6 of the short side |
| The far corner / the one across / the other two | 80 to 100% / 30 to 65% / 5 to 30% of that |
| Thin end of a line | 0.55 to 0.8 × the normal line |
| Thick end | 1.35 to 1.7 × |
| Normal line, at most | 1/7 of the short side |
| Line plus corner, inside the bounds, at most | 12, and 30% of the short side in small boxes. The corners give way, not the line (`most` in the preview) |
| Outside the bounds | nothing, except the brush |

- All numbers stay in `InkSizes`. Delete the ones nobody uses any more (bend, wobble, waves, points, drips), and the code for them. The box needs only four outer and four inner corners: simple paths.
- `cutBox`, `Modifier.cutBox`, `CleanBoxes`, `BoxInk` and `InkRoom` keep their names, so the screens don't change.
- `slant` works as today, on top of the crooked corners. A dashed box has the same four corners, one even line, no brush. The hard shadow has the shape of the box.
- `cutTop` (sheets): one straight line, a little higher on one side, that gets thicker to one end.
- Same seed = same shape. A box that grows keeps its corners.

## 2. The brush: as little ink as possible

- **WET** (boxes wider than 140 and higher than 38): only **one** corner, at the thickest end of a line. Five hairs shoot past the corner (at most 11), three thin dry lines in the line before it, two small dots.
- **LITTLE**: three short hairs (at most 4.5) at one corner. No dry lines, no dots.
- **CLEAN**: nothing. The same places as today. They get the crooked shape and the changing line too, with smaller corners because they are small.
- **SPILLED** (poster of a new PR, page of a new level): like WET, plus three hairs (at most 6) at a second corner. No drips.
- **No drips anywhere, no splashes** besides the two dots.
- The rules for the room stay: never over text, a number or a tap area of a neighbour; less where boxes stand closer. Colour of the line; the dry lines have the colour of the page. Drawn behind the content. It never moves.

## 3. Text inside

Corners can now reach 12 inside at one place. Check the padding of boxes with text at the left or right edge: at least 14 from the bounds, 12 at the top and bottom. Where today's padding is smaller, add the difference; nothing else in the layout changes. Set rows and number cells: check that no digit touches a line, also with "182.5".

## 4. Tests (written, not run)

`CutShapeTest` and `InkShapeTest`, for the sizes 24 × 24 to 420 × 400 and many seeds: same seed = same points · every side is straight · nothing outside the bounds · inner corners inside the limit of the table · the inner shape is convex and never crosses itself · both ends of a line have clearly different thickness (at least × 1.5) · brush inside its limits · none for CLEAN and dashed.

## 5. Papers

One line at the top of `wet_ink_spec.md` that sections 1 and 2 are replaced. Section 5.3 of `manga_ui_spec.md`: straight sides, crooked corners, changing line. Progress log and "What's next" as always.
