# Spec: the manga opening of a recap, and the 1RM next to each exercise

Asked for by Orest on 2026-12-26. His answers are in section 5. **Not before the new app (`docs/new_app_spec.md`, N1 to N6) is on his phone.** Written against v0.152.0.
No new database version, no calculation is changed, nothing goes over the internet.

| Step | What | Release |
|---|---|---|
| O1 | 1RM next to each exercise in the workout | first, small |
| O2 | The opening before the recap of a week or month, with sound | second |
| O3 | Save and share the opening as a video | third |

## 1. O1: 1RM in the workout

- Under the exercise's name in the workout, on the line of "Last time" or next to it: **"1RM ~182 kg"**. Small, never red, no new box.
- The number is the one that % and RPE targets use already (`GetExerciseMaxUseCase`): the user's own max if he typed one, else the best estimate of the last 90 days from sets of 1 to 10 reps. No second formula.
  "~" = estimated. Without it = typed in, or really lifted for 1 rep.
- Check and decide: today that use case also counts warm-ups. That does no harm, because a warm-up is never the best.
- **Today:** as soon as a ticked set of this workout gives a number: "1RM ~182 kg, today ~176". Better than before: "today ~185" bold, with ▲. That's all, the PR page keeps its moment. Unticking or changing a set
  changes it at once.
- Sets with more than 10 reps, warm-ups and sets without kg give no number for today.
- No number yet: nothing is shown, no "—". Never for holds and carries (`exercise_mechanics.json`).
- With another lift style picked: still the lift's number, as for the targets.
- Tap = the progress sheet that exists already. There one line explains it: "Estimated from your best set of the last 90 days: 150 kg × 6."
- Text at 150% and phone on its side: it wraps to its own line, and is never cut off.
- Also in the list where an exercise is picked, behind the count: "12×, 3 days ago, 1RM ~182 kg". Only if it can be read in one go for all exercises, else leave it out.
- Tests: number of today from sets, limits (10 and 11 reps, warm-up, 0 kg, unticked), text with and without "~".

## 2. O2: the opening

### 2.1 What you see

Week about 6 s, month about 10 s. The picture fills the screen, upright and on its side.

1. **Start (15%).** One panel: the first exercise of the week, big, with speed lines. A page turns.
2. **Faster (45%).** Panels of the user's own exercises fly past like turned pages, first about 3 a second, then more and more. Start and finish of a drawing follow each other, so the lifter moves. Between them a few panels with
   his numbers: "182.5 kg × 3", "PR", "Thursday", a sound word.
3. **Wall (15%).** The camera goes back: many small panels next to each other, a whole manga page of his week.
4. **ZUDON (15%).** The panels move into the letters ZUDON: you see the drawings inside the letters. The bar falls, the ground cracks, the letters turn solid. The drop sound hits exactly here.
5. **Number (10%).** Under it: "24 500 kg", then "Week 51" or "December". Then the recap page.

A month has more panels, a second, larger wall, and the letters crack the whole page.

### 2.2 Which panels

- Only exercises that were really done in this period. An exercise with more sets comes more often, but never twice in a row, and each comes at least once (month: at most 24 different ones, those with the most sets).
- Order: as they were done, Monday to Sunday. It's his week, not a random mix. The same period always gives the same opening (no random numbers without a fixed start value).
- A PR gets its own red panel with kg and reps, the best one last, right before the wall. No PR: no red panel, no empty place.
- **Few exercises** (1 to 3): start, finish, close-ups of the drawing (plate, hands, legs) and the numbers fill it. It must look good with one exercise and one set.
- No workout in the period: no opening.
- Pure function: recap in, list of panels with times out. Tested: 1 set, 3 exercises, 40 exercises, PRs, same result twice, length.

### 2.3 Look

- Only what is there: `exercise_drawings.json` (100 drawings, each with start and finish), speed lines, cut boxes, sound words, the stage's look, the letters of the app. Paper, ink and one red. Day and Night.
- Our own thing: no logo, letters, colours, music or picture of a film or comic company, and none of their names in code, texts or the store.
- **Safe for the eyes:** no flashing. All panels have the same paper brightness, never black-white-black on the whole screen, and at most 3 big changes of brightness in a second. The feeling of speed comes from movement. Red never
  covers the whole screen for less than half a second.

### 2.4 How it behaves

- It plays the first time a finished week or month is opened, from the message or from Recaps. After that the page opens directly, with **"Play the opening"** on top. When both are new: only that of the one that was opened.
- "Skip" is always visible, and a tap anywhere or Back skips too. Skipping counts as seen.
- "Moving panels" off, or the phone's animations off: no opening, only the last picture (ZUDON made of panels, the number) for a moment, without movement.
- Turning the phone, a call, leaving the app: it stops, and it's not started again by itself. No sound in the background.
- Screen reader: "Opening of your week. Skip." and nothing else.
- Smooth on a mid-range phone: drawings are made into pictures before it starts (shared cache, limited memory), nothing is parsed while it plays. If that takes longer than 1 s: go straight to the page.

### 2.5 Sound

- Page turns that get faster, then the drop of the app (`drop_pr` with a PR in the period, else `drop_workout`), its hit exactly on "ZUDON". Through `WavPlayer`, as media, quieter music underneath.
- New switch in Settings → Training: "Sound in the opening", on by default. Vibration once at the hit, by the rule of the drop sound.
- **The page sound is made outside of Claude Code and approved by Orest first.** Until the file is there: only the drop.

### 2.6 Settings and backup

Seen openings are remembered per kind (start of the newest period seen), like the messages. Not in the backup; after a restore no old opening comes up. The new switch is in the backup.

## 3. O3: as a video

- On the recap page: "Share recap" asks "Picture" or "Video". The video: 1080 × 1920, 30 pictures a second, H.264, with sound, 6 or 10 s, at most about 15 MB. The same opening, plus 2 s of a last picture with the numbers, "ZUDON" small.
- Drawn picture by picture from the same description as on the screen (time in, picture out), not recorded from the screen. So O2 must be built as "draw the opening at time t" from the beginning.
- With what `PathVideoExporter` already does. No new library.
- Progress with "Cancel", goes on when the page is left, a clear text when it fails. Files are cleaned up like the other shared files.
- Shown before sharing: what is in it (exercises, kg, PRs). No name, no e-mail, no bodyweight.

## 4. Order and stops

1. O1, release, phone check.
2. **Before O2:** a moving preview for Orest in the browser, made with the real drawings and example numbers. He says OK or what to change: speed, wall, letters.
3. O2, release, phone check: does the hit fit the picture, is it smooth, is it too long after the fifth time?
4. O3, release.

Tests are written, not run. One commit per step or smaller, compile check and push after each.

## 5. Decided by Orest (2026-12-26)

- Ending: the panels form ZUDON, slam, then the numbers. · The recap page stays, the opening plays first. · With sound, shareable as a video, a month longer and bigger than a week.
- 1RM hint: the best one, and today's while training.
