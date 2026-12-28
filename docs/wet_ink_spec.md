# Wet ink: boxes that look painted, and a painted title font

**Sections 1 and 2 are replaced since v0.163.0 by `docs/calm_boxes_spec.md`** (straight sides, much less ink). Sections 3 (the font) and 4 still count.

Accepted by Orest on 2026-12-28. Model: `docs/wet_ink/preview.html` ("Wet ink", Potta). Open it in a browser: 360 units = 360 dp, the sizes in it are dp.
It replaces "Straight lines only, no wobble" in section 5.3 of `manga_ui_spec.md`. All other rules there stay.

## 1. The box

`cutBox()` in `CutShape.kt` stays the one pure function, `Modifier.cutBox` the one modifier. Take the maths from `box()`, `spill()` and `slits()` in the preview.
All numbers in one object, `InkSizes`, so the look can be changed in one place.

| | Value (dp) |
|---|---|
| Corner offset | 1.6 × today's (4 / 3 / 2), at most 1/7 of the short side |
| Bend of a side | up to 3.4, less for sides under 110 and boxes under 62 high |
| Wobble | 1.1, long waves (80 to 190), none at the corners |
| Thickness | today's 0.75 to 1.45, plus 40% that changes along the line |
| Limits | never more than 2 outside the bounds, the line never more than 12 inside (small boxes: 1/5 of the short side) |
| Points | one every 5 dp, at most 64 per side |

- Inner corners are whole corners, not cut off (see `f2` in the preview).
- The hard shadow has the same bent shape. A dashed box follows the bent line, without ink.
- `slant` works as today.
- `FrameRoom` becomes 12 dp. Everything that uses it follows.
- Same seed = same shape. A box that grows keeps its corners; the bend may change with it, but never while typing or ticking (the size doesn't change then).

## 2. The ink

| Kind | Where | What |
|---|---|---|
| WET | boxes wider than 140 and higher than 38: panels, cards, dialogs, big buttons | one thick wet end, streaks past up to 3 corners, thin dry lines inside the thick end, 1 drip, up to 5 splashes |
| LITTLE | smaller buttons and labels | one thicker end with a few streaks |
| CLEAN | everything you read or type in during a set | only the bent line |
| SPILLED | only the poster of a new PR and the page of a new level | 3 drips, more and longer streaks |

- WET or LITTLE follows from the size. CLEAN and SPILLED are given by the caller.
- CLEAN: set rows and everything in them, `SetInputCell`, `NumberCell`, the keys of the number pad, text fields, RPE, chips, segments, switches, set type, rows in a sheet, dashed boxes, everything over a video, boxes lower than 34.
  Also a box whose fill is the ink colour itself: there is no line to see.
- Ink outside the box: streaks at most 12, drips at most 10 (SPILLED 20 and 16). Never over text, a number or a tap target of a neighbour. Gaps between boxes are 12: where they are smaller, less ink.
- It's drawn behind the content of its own box, in the colour of the line. The dry lines are only inside the thick end and have the colour of the page.
- `clip = true` clips the content, not the ink outside.
- It never moves and never changes the size or the tap area. No random numbers without the seed.
- Screen readers don't notice it.

## 3. The font

- **Potta One** (OFL 1.1, commercial use is fine) replaces Dela Gothic One in `Type.kt`: `BigNumber`, `Display`, `Title`, `Number`, `MovingNumber`. Same sizes: line height is the same, words are 3 to 30% narrower.
  File: `docs/wet_ink/potta_one.ttf` (105 KB, Latin with ë and ç, katakana, ≈ × − ★ ▲, `tnum`). Move it to `res/font`.
- Sound words (ズドン) too: `MovingPanel`, `SoundWord`, the opening and its video.
- **Dela stays** for the letters ZUDON (logo) in the opening, because the panels are fitted into those letters. Nothing else uses it.
- Zen Kaku for all other text, Bangers and Chakra Petch over videos: unchanged.
- Licence: `docs/wet_ink/OFL-PottaOne.txt` to `assets/licences` and `docs/licences`, and a line on the Licences page.

## 4. Not changed

Video and the numbers on it, bottom bar, rest bar, bar of the running workout, progress bars, charts, 12 week boxes, crash screen, app icon, logo, exercise pictures, colours, sizes, texts, layout.

## 5. Speed

Paths are made once per box and size, in the same cache as today. No blur, no bitmap, no layer. A long workout must scroll as smoothly as before.
Share cards and the last picture of the recap video use the same boxes, so the ink must also work when drawn straight into a bitmap.

## 6. Tests (written, not run)

Same seed = same points · outer points at most 2 outside the bounds, inner at most 12 inside · the inner shape never crosses itself, also at 24 × 24, 60 × 34 and 360 × 40 · streaks and drips inside their limits · no ink for CLEAN and dashed · WET / LITTLE by size.
