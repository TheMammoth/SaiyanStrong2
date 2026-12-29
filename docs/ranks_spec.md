# Spec: ranks between the levels, and widths for the big lifts

Release v0.166.0 (versionCode 217). Accepted by Orest on 2026-12-29. Model for the look and the movement of part A: `docs/ranks/preview.html` (open it in a browser, tap a rank). It wins over this text for how things look. Its script after "NEW: RANKS" is written to be ported line by line.

Nothing goes over the internet. Names and limits of the eight levels, and how power is earned, don't change.

# Part A: ranks

## 1. The limits

| Level | I | II | III |
|---|---|---|---|
| Human | 0 | 13 000 | 26 000 |
| Peak human | 40 000 | 75 000 | 110 000 |
| Enhanced human | 150 000 | 230 000 | 310 000 |
| Superhuman | 400 000 | 600 000 | 800 000 |
| Titan | 1 000 000 | 1 300 000 | 1 650 000 |
| Mythic | 2 000 000 | 2 500 000 | 3 000 000 |
| Planetary | 3 500 000 | 4 300 000 | 5 100 000 |
| Cosmic | 6 000 000 | – | – |

One place in the code has them (with `ZudonStage`). A rank = level + 1, 2 or 3. Its name is "Titan II"; rank I is "Titan I"; Cosmic is only "Cosmic". The rank always comes from the power there is now, like the level.

## 2. The files (finished, don't make or change any)

- `app/src/main/assets/levels/`: 20 new pictures, `<level>_2` and `<level>_3`, for Human, Peak human and Enhanced human with `_day` and `_night` (`human_2_day.webp`). Same size and same place as the pictures that are there; those are rank I and stay.
- `app/src/main/res/raw/plate_on.wav`: the plate hits at 0.11 s.
- `scripts/exercise_art/levels.py` (now with the ranks) and `plate_on.py` made them.

Rank II has one small plate more on each side, rank III two. The next level has a big one instead.

## 3. Where ranks show

- **`LevelHero`** gets the rank and shows its picture; the rank belongs to the key of the kept pictures. The real rank of the user: Home, "You are here", share card. Rank I: rows of the other levels to come, introduction. Rank III: rows of levels he has passed, and "Before" on the page of a new level.
- **`StageLine`** (Home, finished workout, introduction): "Titan II", the bar and the text go to the next rank: "265 000 to Titan III", from rank III "350 000 to Mythic I". With 0 power as now, but to Human II.
- **Bubble on Home:** "265 000 more and I get another plate!"; from rank III the text of the next level, as now.
- **Page with all levels:** three boxes I, II, III on every level except Cosmic.
  - Reached: filled, with the date ("29 Dec"), for old ranks too: worked out from the workouts, like the levels. It replaces the line "Reached 14 Sep".
  - Not reached: dashed and pale. On the current level with its limit ("1 650 000"), on the levels to come without.
  - "You are here": name with rank, the bar and "265 000 to go to Titan III, about 10 weeks at your pace" go to the next rank.
  - A box can be tapped, at least 48 dp high. I = the page with the hit of that level, as today's tap on the row (which stays; Human I does nothing). II and III = a sheet with the panel of section 4, which plays at once. Also for ranks to come. It saves nothing.
  - 150% text: the boxes may go under each other, nothing is cut off.
- **Share card and coach page:** the name with the rank.
- **Recaps, milestones:** unchanged, they talk about levels.

## 4. A new rank: the panel

A panel on the page of the finished workout, right above its power panel; when it's there, the page has nothing else new. Only right after finishing a workout, never when an old one is opened.

- 190 dp high, on its side and with big text as high as the picture needs. He is shown with a third `LevelView`, `BAR` = -114, -228, 114, -128, starting at the top: the whole bar with all plates.
- The course, `rankPanel()` in the preview, times in seconds from its start: until 0.50 the old rank; from 0.34 the two plates fly in from outside with speed lines; at 0.50 they hit: from now the new picture, a star at each plate for 0.2 s, the panel's drawing shakes, the bar dips a little, the name box jumps from "Titan I" to "Titan II" with the numeral in red. The name box grows from its bottom left corner and never gets out of the panel; a long name gets a smaller font. Then it stands still.
- `PLATE` and `CLANK` in the preview = place of the plates and strength for every level.
- **Sound and vibration** at the hit: `plate_on.wav` with its 0.11 s, so it starts earlier, and one vibration of 40 ms, strength 140. Through `DropPlayer`, with the same switch.
- **After the bar that falls at the end of a workout, never over it:** the panel starts when that sound is over, or 0.6 s after the page is there when there's no sound. It waits at most 3 s. It also waits until at least half of it is on the screen.
- "Moving panels" off or animations off: the end picture at once; the sound and vibration still come.
- Turning the phone or coming back doesn't play it again.
- Screen reader: "New rank: Titan II."

**When:** once per rank, like levels. The last shown rank is saved (DataStore, like the last shown level).
- After the update, and after restoring a backup, the rank of now counts as shown. So nothing plays for old ranks.
- Several ranks at once: only the highest.
- A new level with the same workout: no panel, only the page of the level, as now. The rank of now counts as shown.
- A deleted workout makes the rank go down, without a word. Reaching it again plays nothing.

# Part B: widths

- **Squat and deadlift:** a new optional field in the style editor, "Stance width (cm)", 10 to 150. Below it: "From the middle of one heel to the middle of the other." The line of the style shows "stance 45 cm".
- **Bench:** has "Grip width" already. Nothing changes.
- **Overhead Press (Barbell), exercise 4:** gets styles, with one at the start: "Normal", without a width. Field "Grip width (cm)", 30 to 120, below it: "Between your index fingers." More styles can be added, like "Wide".
- **These widths are notes: they change no distance, speed, kJ, 1RM or drawing.** Stance width doesn't count as a different setting (`sameSetupIds`), like knee travel.

For the overhead press nothing he has may get lost or change:
- New sets get Normal, for any number of reps.
- Sets, videos and tape measurements without a style belong together with Normal: `sameSetupIds` gives both for each of them, only for this lift, also after he typed in a width for Normal. So distance, "vs last time", speed-based 1RM and charts are the same as before the update. Another style with another width is separate, like the bench.
- It is not a grip lift like the pull-up: the width doesn't shorten the distance. Texts of the card: "The same lift done another way. New sets get Normal. Tap the style on a set to change it." The choice when filming says "Normal" instead of "By reps".
- Whatever is only for squat, deadlift and bench (weak point, joint demand) must not start for exercise 4. Check every `when (lift)` and every `StyledLift.of`.

Database 26 → 27: one nullable column `stance_width_cm` in `lift_styles` (ALTER TABLE … ADD COLUMN … REAL). Also in the backup, with a default, so old backups can be read. Compare the SQL with the exported schema 27.

# Tests to write (not run on the PC)

Limits go up everywhere; rank at every limit, one below and one above; names; next rank from III and at Cosmic; dates of ranks; which rank step comes: first start, several at once, together with a new level, after a deleted workout, after a restore; replays save nothing; every picture and `PLATE` entry exists; `BAR` is whole in every shape of box; course before, at and after the hit and without movement; bubble and line texts. Overhead press: old sets without a style and Normal give the same distance and the same analyses, also with a width; the default style for 1 and 5 reps; stance width doesn't split squat styles; the other seven lifts as before; an old backup can be read.

# Phone check for Orest

1. First a backup. After the update everything is there, and nothing plays by itself.
2. Home: name with rank, the bar goes to the next rank.
3. Tap Power: boxes with dates. Tap II and III of a few levels, with sound.
4. Finish a workout that brings a new rank: first the bar falls, then the panel.
5. Overhead press: distance, 1RM and charts as before, chip "Normal".
6. Squat and deadlift: type in the stance width; nothing else changes.
7. 150% text, phone on its side, Day and Night.
