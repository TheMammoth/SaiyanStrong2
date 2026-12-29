# Spec: eight power levels

**Since v0.166.0 every level but Cosmic has three ranks (I, II, III): `docs/ranks_spec.md`.** The limits of the levels are still from here.

**Since v0.164.0 the bodies and the "new level" page are in `docs/new_levels_spec.md`.** Names, limits and how power is earned are still from here.

Built in v0.156.0. Accepted by Orest on 2026-12-27 ("for now they are ok"). Written against v0.155.0. The model for the look is `docs/levels/preview.html` (open it in a browser; picture: `docs/levels/all_levels.png`). It wins over this text for how things look.
No new database version. How power is earned doesn't change. Nothing goes over the internet.

## 1. The levels

| # | Name | From power | Body |
|---|---|---|---|
| 1 | Human | 0 | Pencil: thin, pale, help lines, one plate a side |
| 2 | Peak human | 40 000 | Ink: fit, abs, black shorts, two plates |
| 3 | Enhanced human | 150 000 | Solid black, bigger, muscle lines, dots behind him, three plates |
| 4 | Superhuman | 400 000 | Blue energy, lightning in and around him, bright eyes, red cape, yellow |
| 5 | Titan | 1 000 000 | Stone, by far the widest, fire in the cracks, red |
| 6 | Mythic | 2 000 000 | Gold, crown, ring and rays, green |
| 7 | Planetary | 3 500 000 | His body is a planet: oceans, land, clouds; rocks and a big sun |
| 8 | Cosmic | 6 000 000 | His body is stars, a galaxy behind him |

- The numbers are in one place (`PowerLevel.kt`), because Orest wants to change them later.
- They replace Sketch, Ink, Tone, Impact, Red print and Full colour everywhere: the enum, `milestones.json`, recaps, introduction, coach pages, share card, accent colour of the videos, previews, tests, texts for the screen reader.
- **"Power Level" becomes "Power"** in every text the user reads. The word for a step is "level", no longer "stage".
- The number is always the sum of the workouts, as now. The limits are higher than before, so with an old backup somebody can stand on a lower number than before. That's fine: Orest has no old workouts in the app and there are no other users yet.
- A saved "last shown stage" with an old name counts as "nothing shown yet": no false "new level" page after the update, and no crash.

## 2. The drawings

- Port the drawing code of the preview to Kotlin in the units of `HeroStrokes.kt`: body wider or thinner per level, body and iron drawn separately, the texture cut out with the shape of the body. The random numbers have a fixed start, so a picture never changes or flickers.
- Only the pose PRESS is needed: it's the only one the app shows with the user's level. The other poses in the preview are only for looking.
- **The drawings of the exercises must stay as they are.** `ExerciseArt.kt` and `LookSection.kt` use `Hero(…, ZudonStage.IMPACT)` for a neutral black figure, and `ActiveWorkoutScreen.kt` uses SKETCH. They keep today's look with their own neutral style and must never get a cape, stone or gold. The drawings in the opening don't change either.
- Levels 1 to 3 follow Day and Night. Levels 4 to 8 have the same colours in both.
- Draw a finished picture once per size and keep it: Home must scroll as before. It must also come out in the share card (see the comment at `clipDrawing`).
- Nothing on top may become hard to read: number, sound word and texts on the hero need their own plate or outline on all eight backgrounds, in Day and Night.
- Speech bubbles ("… more and I get inked!") get one sentence for each new body, for example "… more and I turn to stone!".

## 3. All levels, always reachable

- **A tap on Power on Home opens a page with all eight levels under each other**, as in the preview. The "?" opens the same page. It replaces the sheet "What is Power Level?"; one short text on top says how power is earned.
- **Reached:** drawn in full, "Reached 14 Sep" (with the year if it isn't this year). The date is the day of the workout with which the sum passed the limit; for Human the first workout. Calculated from the workouts, not saved.
- **Current:** the biggest, "You are here", bar, "**238 000 to go** to Superhuman, about 10 weeks at your pace".
- **Coming:** a dark outline of that body with a little of its colour, name and "From 1 000 000 power". Cosmic is there from the first day.
- Cosmic reached: no bar, "You are at the top."
- **Pace** = average power per week of the last 4 finished weeks, weeks without a workout count as 0. Shown only if there were workouts in at least 2 of them. Under 1 week: "less than a week". Over 2 years: leave it out.
- The page opens at the current level. Reachable from the "new level" page too.
- No workouts yet: Human is current, "40 000 to go to Peak human", no date and no pace.
- Text at 150% and phone on its side: nothing cut off. Screen reader: one sentence per level.

## 4. Other places

- "New level" page: before and after with the new bodies, new name, sound and time as now. More than one level at once: show the highest.
- Introduction: the page about growing shows the eight bodies, small.
- Recap and coach pages: new names. A recap of an old week is calculated with the new limits.

## 5. Not now

Comparing kJ with animals; other poses with the user's level; changing how power is earned.

## 6. Tests to write (not run)

Limits (one below, exactly, above) for all eight; date a level was reached, also after a workout is deleted; pace (0, 1, 2 and 4 weeks with workouts); old saved stage name; every stage in `milestones.json` exists.

## 7. Phone check

Update installs over v0.155.0; Home in Day and Night; all eight on the page; exercise drawings unchanged; "new level" page; share card; introduction; 150% text; phone on its side.
