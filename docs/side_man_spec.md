# Spec: the side-view man (body mechanics and squat drawings)

**The drawing of the man (section 1) is replaced by the muscle man of `docs/side_man_v2_spec.md` since v0.168.0.** The page around him stays as written here.

Accepted by Orest on 2026-12-27 ("looks fine, let's see how it looks in the app first, then make changes"). Written against v0.157.1. The model is `docs/side_man/preview.html` (open it in a browser). It wins over this text for how things look. He will change details later: keep sizes, speeds and body lengths in one place each.
No new database version. kJ, range of motion, joint demand and power are calculated as before. Nothing goes over the internet.

## 1. The man

- A solid man seen from the side, in the style of the front squat drawing: body parts with round ends and a thin gap between them, the far leg a little behind the near one, a 45 cm plate with rings, a real upper arm, forearm and hand on the bar.
- **One painter, used everywhere below.** It gets a pose (ankle, knee, hip, shoulder, bar, lean) and draws it. The flesh is the same for everybody; only the lengths change.
- The poses come from the calculation that is there (`BodyStickmanBuilder`, side view in cm). The preview uses the same formulas. No second formula in the painter.
- In the squat the elbow is always below and behind the bar. It never flips over during the rep.
- Day and Night: ink and panel colours, red only for the lines of section 2.
- Slowly down, a short stop, up, a short stop, about 5.6 seconds, as in the preview.
- "Moving panels" off or animations off in Android: a still picture at the bottom of the squat (deadlift: at the start). It stops when the page is left or the app is in the background.

## 2. Body mechanics

- **Squat and deadlift** use the man instead of the stick figure. Bench and overhead press keep today's figure for now.
- Red dashed line from the bar to the floor, red bars from hip and knee to that line, red points on hip, knee and bar. Under it three numbers that follow the movement: back leans forward (°), hip to bar line (cm), knee to bar line (cm).
- He plays by himself. "Stop" / "Play" and the slider: touching the slider stops him. The marks on the slider (parallel, bottom, knees, lock) stay.
- What is there stays and must still work: style chips, joint demand panel, facts, comparing two builds. Turning the figure with a finger goes away for squat and deadlift, because it's a side view.
- If depth or knee travel isn't measured, one line says so: "Depth and shin angle are assumed until you measure squat depth and knee travel."

### The page with the types

- Order: Me, Long Femur, Short Femur, Proportional, Wide Hip, Custom. All six stay.
- "Me" is selected as soon as body measurements are saved. If he picks another one after that, that choice stays.
- All cards squat together, at the same time and to the same depth (thighs level, or Me to his own depth). Under each name how far the back leans at the bottom, for example "45° forward", calculated, not typed in.
- The types use the same calculation as Me, with lengths from their proportions (body height of the user, or 180 cm). In the preview, at 183 cm: Long Femur 45°, Short Femur 16°, Proportional 28°, Wide Hip 18°. Check that the new numbers are close to that and that the facts texts don't say the opposite.
- Wide Hip: a wider stance, so the thigh looks up to 20% shorter from the side at the bottom. Text: "Wider stance, knees out".
- Custom uses the saved custom proportions. Its own page shows the man too, following the sliders at once.
- Compare: two men with the same time.
- Only cards that are on the screen are drawn. Scrolling must stay smooth.

## 3. The squat drawings of the exercises

- **Squat (Barbell), Pause Squat, Smith Machine Squat** and **Box Squat** are drawn from the side now (`squat` and `box_squat` in `exercise_drawings.json`, start and finish). Build: Proportional, no red lines. Box squat: he sits down on the box.
- Make them from the painter's geometry with a small script in `scripts/`, so they can be made again after a change. Same format, size and tones as the other drawings.
- They change everywhere an exercise picture is shown: lists, workout, summary, share card, PR page, recap and opening. Nowhere may the old barbell squat from the front be left for these four exercises. The levels of the hero don't change.
- **All other exercises stay as they are**, also Sumo Squat (front view on purpose), front squat, goblet, Zercher, hack.
- **In lists and everywhere else: still pictures, start and finish, as today.** Only on the page of the exercise itself (the big drawing) the four squats move. Build it so that other exercises can get a moving model later: an exercise either has one or it shows its two pictures.

## 4. Body measurements: three mistakes

1. The bottom bar covers "Skip this one". Hide the bottom bar during the steps of measuring (not on the summary page).
2. The head is cut off in the drawings of squat depth (standing) and knee travel. The whole man must be seen in both.
3. **Numbers that don't fit together:** the arm from shoulder to knuckles is shoulder height − knuckle height. It should be close to upper arm + forearm + 5% of the height. More than 8 cm apart: "These numbers don't fit together. Check shoulder height, knuckle height, upper arm and forearm." Don't say which one is wrong. It's a note, not a stop: he can save anyway. Shown when the last of the four is entered and on the summary page. Only when all four are there.

## 5. Tests to write (not run)

Lean of the types at the bottom (order: short < wide < proportional < long); the bar stays over mid-foot; the elbow never above the bar in the squat; still picture when nothing may move; the four exercises have the new drawing and the others are unchanged; the note about the arm: 146/86/37/29 at 183 cm = note, 146/72/37/29 = no note, one value missing = no note.

## 6. Phone check

Body mechanics in Day and Night: Me, deadlift, slider, Stop; all six cards; Custom sliders; compare; joint demand. Squat in the list, in a workout, on its own page (moves), PR page, share card. Box squat. Other exercises unchanged. Measuring: Skip, heads, the note. 150% text, phone on its side, "Moving panels" off.
