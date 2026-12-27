# Spec: levels in colour, animals, tape drawings

Accepted by Orest on 2026-12-27 ("ok as a first one, later we can tweak"). Written against v0.156.0. The model is `docs/fixes/preview.html` (open it in a browser). It wins over this text for how things look. He wants to change details later, so keep sizes, weights and places in tables in one file per part.
No new database version. How power, kJ and range of motion are calculated doesn't change. Nothing goes over the internet.

## 1. The page with all levels

- Levels to come show their **real body in full colour**, the same picture as when reached. The dark outline drawing (`drawComingLevel` and the "Coming" colours) goes.
- A small lock in front of "From 40 000 power" says it isn't reached yet. Not on the picture. The screen reader still says "Not reached yet".
- **Bug seen on his phone (Night, normal text):** in the small pictures the plates on top and the feet at the bottom are cut off. The row is lower than the picture was drawn for. The whole lifter with bar and feet must be seen, at every text size and with the phone on its side. The picture is a bit bigger than now, as in the preview.
- The current level stays the biggest.

## 2. What did I lift?

**Removed on 2026-12-27: confusing, because the work includes the lifter's own body.** (Built in v0.157.0, gone since v0.157.1. The preview still shows it.)

**Where:** at the end of a workout (session summary, under the numbers Work, Power, Hard sets) and on the recap page of a week or month. Not in the opening, not on the share card, not in the workout.

**What:** the lifter holds the animal above his head, speed lines, and "You lifted a giraffe 1.2 m into the air." Small above it "Your work: 14.5 kJ" (with ≈ if estimated), small below "For a giraffe of 1 200 kg."

Height = work in joules / (weight × 9.81).

| Animal | kg |
|---|---|
| a polar bear | 450 |
| a horse | 500 |
| a giraffe | 1 200 |
| a rhinoceros | 2 300 |
| an elephant | 6 000 |
| a T. rex | 8 000 |
| a humpback whale | 30 000 |
| a blue whale | 150 000 |

- An animal fits if the height is between 0.5 and 4 m. If several fit, take turns: the number of the workout (or of the week or month) decides, so the next workout usually has another one, but the same workout always shows the same one. No random numbers without a fixed start value.
- More work than fits the blue whale: blue whale, with the real height. Less than fits the polar bear, or no kJ known: show nothing, no empty place.
- Under 1 m: in steps of 5 cm ("80 cm"). From 1 m: one decimal ("1.2 m"), "1 m" without ".0". The number and its unit never on two lines.
- It's the same total kJ the page already shows. The recap page needs the total kJ of the period: use the calculation that is there (`WorkContext`, `WorkSummary`), no second formula.
- When a set is changed or deleted in the summary, the card follows.
- Day and Night. In Day the polar bear is white with a black line; in Night he is light like the others.
- One sentence for the screen reader.

## 3. Where to put the tape

**Where:** each length step of "Body measurements", in place of "Video guide coming soon". Bodyweight has no drawing. The instructions that are there stay as they are; the short texts in the preview are only for the preview.

**What:** 12 drawings: height, knee height, hip height, squat depth, knee travel, knuckle height, shoulder height, upper arm, forearm, calf range, foot lever, curl range. A red dot on the spot of the body, dashed help lines, and the red tape that comes out from one point to the other. Squat depth and knee travel: he goes down first. Calf: heel down, then up. Curl: arm hanging, then bent. It repeats about every 4.6 seconds.

- The drawing must be seen while he types. Today the keyboard opens by itself and takes half the screen. New: the keyboard opens only when he taps the field; with the keyboard open the drawing gets smaller but stays in sight. Field, Back, Next and Skip must stay reachable, also with text at 150% and the phone on its side.
- "Moving panels" off, or animations off in Android: one still picture with the tape fully out.
- Only the drawing that is on the screen moves. It stops when the page is left or the app is in the background.
- Side and direction are as in the preview; the measured value doesn't depend on them.
- Screen reader: no extra text, the instruction says it already.

## 4. Not now

Animals on the share card or as levels; a drawing for the tape method of a single exercise; other animals.

## 5. Tests to write (not run)

Height and text of the fact (0.5 m, 0.95 m, 1 m, 1.24 m, 4 m); which animals fit; taking turns; the same workout gives the same animal; too little and very much work; every length field has a drawing.

## 6. Phone check

Levels page in Day and Night, plates and feet whole; end of a workout; recap page of a week; all 12 drawings, with and without the keyboard; 150% text; phone on its side; "Moving panels" off.
