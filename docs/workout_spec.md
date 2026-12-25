# Workout spec: faster in the gym

Accepted by Orest on 2026-12-25, from screenshots of two workout apps he uses. We take how things work, not how those apps look.
Build it on branch `manga`, after his gym test of v0.128.0 and before prompt 6 of `docs/manga_ui_spec.md`. It's all on the workout screen, so he tests that screen once.

## 1. Why

| Today (v0.128.0) | What it costs him |
|---|---|
| "Repeat last" opens every exercise with 1 empty row, and only the very last workout can be repeated | He adds 8 rows and types every weight. He deadlifts once a week, so "last" is usually another day |
| The rest timer lives in the screen's ViewModel, there is no notification | Phone locked or another app open: the sound can come late or not at all |
| No warm-up sets | He works them out in his head |
| The rest of one set can't be changed | 4 minutes after a light set, 4 minutes after a heavy single |
| A set can't be unticked, and a skipped rest can't come back | One wrong tap: delete the row and type it again |
| Filming a set is in the ⋮ menu, and only for a set that is already logged | Bar speed is the best part of the app, and it's hidden |
| Every open row shows a line with chips | With 8 rows only 4 fit on the screen |

## 2. Rules for every prompt

- The rules in sections 2, 4, 5 and 6 of `docs/manga_ui_spec.md` stay. Plan first, wait for his OK. Compile check only: write unit tests, don't run them. Commit, push and release after every prompt.
- **An unfinished workout can't get lost.** Everything new in a running workout goes into `WorkoutDraft` with a default value, and comes back after closing the app or an update. A draft of v0.128.0 must open in every later version.
- Typing stays fast: one row redraws, not the list. The rest time redraws only the bar.
- Everything a tap does can be undone or asks first.
- No database change, except in G7.
- This spec wins over `manga_ui_spec.md` in two places: the rest bar shrinks again, and the rest is shown between the sets that aren't done.

**Boards** (`docs/manga/boards/`): `workout_sets_night.png`, `workout_bar_night.png`, `warmup_night.png`, `workout_extras_night.png`. Day is the same with the day colours.

**Defaults, change them before G1 if you disagree:** repeated sets keep kg, reps and set type, not RPE · rest after a warm-up 2:00 · vibrate when the rest is over: on · own number pad: on.

## 3. Prompts

### G1: all sets of last time, and rows that fit

Board: `workout_sets_night.png`.

1. **Repeat any workout with all its sets.** Every set of that workout is a row with its kg, reps and set type. Supersets and order come too.
   - "Repeat last workout" on the Workout tab, and "Do it again" on a finished workout opened from History (board `workout_extras_night.png`). Both go through `rememberWorkoutStarter`, so an unfinished workout asks first.
   - Build it on `PlannedSet` with `SetLog.toTemplateSet()`. These rows are not a plan: no "Target" line on the rows. The exercise's box says "Same as 18 Dec, 8 sets".
   - A repeated workout doesn't belong to the template or the program day of the old one.
2. **Adding an exercise** still opens 1 row. If there is a last time with 2 or more sets, a button "Same as last time (8 sets)" stands next to "Add set" until the first set is ticked.
3. **"Previous" next to the right row.** Warm-ups are matched with last time's warm-ups, the other sets with the other sets, each by order. If last time had no set marked as warm-up, match by row number as now. Show the RPE when there is one: "250 × 1", under it "RPE 9".
4. **Compact rows.** The line with chips shows only on the next set to do and on the last ticked set. Another row shows it when he taps the row outside its cells, or while one of its cells has the cursor. What is already set there (RPE, set type other than Work, style picked by hand, failure, video) stays visible in short: "RPE 8 · Top set". 8 sets of one exercise with their rest lines fit on a phone screen of 800 dp plus one short scroll.
5. **Rest between the sets.** Between rows that aren't ticked: a thin line with the time in the middle, 26 dp high, with a touch area of at least 40 dp. Between ticked rows: nothing. The running one says "Resting 2:19". In a superset only after its last exercise.
   - A tap opens the sheet on `workout_bar_night.png`: −15 / +15 s, five times to pick from, then "Only this set" or "All sets of <exercise>" (what the ⋮ menu changes today). A set with its own rest has a small pencil next to the time.
   - It's kept in the draft per row and moves with its row.
   - The small "Rest 4:00" at the top of the exercise goes away.
6. **Untick a set.** Today the red tick does nothing. A tap on it makes the set an open row again.
   - It keeps its kg, reps, RPE, set type, failure and style, and what it was in the plan (target, own rest). It becomes the first row that isn't ticked, right under the ticked ones. After ticking the last set by accident, it stays exactly where it was.
   - No question, because one more tap logs it again with the same numbers. A set with a video asks first; the video stays with the row and is there again after ticking.
   - The rest that this set started stops, and an older rest doesn't come back. "% of top set" goes back to what it was before the top set was ticked. kJ and the number of sets follow.
   - TalkBack: "Logged. Tap to undo".
7. **A skipped rest can come back.** After Skip the bar stays for 10 seconds: "Rest skipped" with "Undo". Undo goes on with the same end time, so the seconds in between count. If the end time has passed, the button isn't there.
   - Later, or if no rest is running: the line under the last ticked set shows its time in grey. A tap opens the rest sheet with "Start now", which starts the full rest. The same button is in the sheet of any rest line, and "Start rest" is in the ⋮ menu of the exercise.
   - The skipped rest and its 10 seconds don't have to survive closing the app.

**Tests:** untick (last set, a set in the middle, a planned one, a top set, one with a video) and tick again; undo of Skip before and after the end time; repeat with warm-ups, a superset and a top set; matching of "Previous" with and without marked warm-ups; the rest per row after ticking, swiping and undo; a draft of v0.128.0.
**Phone check:** tick a set and untick it · Skip, then Undo · start a rest again later · repeat the last deadlift day from History · tick 3 sets · change the rest of one set · close the app and come back.

### G2: rest that keeps running, and one bar at the bottom

Board: `workout_bar_night.png`.

1. **The timer moves out of the screen** into one `@Singleton` (`RestTimerController`): start, −30, +30, skip, end time, and which set is next. The ViewModel only watches it. The end time also stays in the draft: when the app starts again with a rest still running, it goes on.
2. **It runs with the phone locked.** A foreground service of type `health` runs while there is a rest, started from the open app.
   - Android asks for `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_HEALTH` and one condition we already meet: `HIGH_SAMPLING_RATE_SENSORS` in the manifest (checked in Google's documentation on 2026-12-25). No exact alarms: Google allows those only for alarm and calendar apps.
   - A partial wake lock for the length of the rest (at most 10 minutes, with a timeout), or the phone sleeps through the end. Released on skip, finish and throw away.
   - Notification, quiet and always there during a rest: the time counts down by itself (`setUsesChronometer`, `setChronometerCountDown`), "Next: Deadlift, set 3 of 8, 160 kg × 1", buttons −30 s, +30 s, Skip. Visible on the lock screen. A tap opens the workout.
   - Rest over: the sound as now, a vibration, and the notification says "GO!" for 30 seconds. It uses its own channel with vibration, so it also works with the phone on silent. "Vibrate when the rest is over" in Settings, on.
   - The permission for notifications is asked once, at the first rest, with one sentence why. Without it everything else works as today.
   - If the service can't start, the timer runs in the app as today. Never a crash.
3. **One bar, three states:**
   - **Resting:** the light part is what is left and shrinks to the left, over the whole width behind the time. Time, −30, +30, Skip. Text and buttons stay readable on both halves. Under it one line with the next set, the film button (G3) and a tick.
   - **Not resting:** the next set, big: "Deadlift, set 3 of 8", "160 kg × 1", film button, red tick.
   - **The exercise is done:** "Deadlift is done", "Next: Barbell row", "Open". After the last one: "All sets done" and "Finish".
4. The next set = the first row that isn't ticked in the exercise he's in; in a superset the next exercise of the round. The bar shows what is in the row right now, also while it was typed and not ticked. The tick does exactly what the tick in the row does, with the same Undo.
5. A row without a weight: the bar says "Type the kg" and a tap goes to that cell.
6. While he types, the bar makes room as now, and the rest time shows at the top.

**Tests:** next set (normal, superset, all done, no weight), the text of the notification, time left after the app was closed.
**Phone check:** tick a set, lock the phone, wait for the end: sound and vibration on time · −30, +30 and Skip on the lock screen · music keeps playing · phone on silent · battery saver on · Samsung: a rest of 5 minutes with the screen off.

### G3: film the next set

1. The film button in the bar opens the camera for the next set, with its lift, kg, reps, RPE, set type and style already known.
2. **STOP ticks the set and starts the rest**, with the time of STOP. Not when he comes back from the analysis: that can take a minute. Do it through the running workout itself, not through the screen, and save it in the draft at once.
3. After STOP it goes on as today: trim, plate, analysis. The result goes to that set. If the video counts other reps, the question that exists today comes.
4. Back before RECORD: nothing is ticked. Back after STOP: the set stays ticked, and the app asks before it throws the video away.
5. Recording failed: the set isn't ticked, and he sees why.
6. The ⋮ entry "Film the bar" stays, for a set that is already logged.
7. The rest time shows small on top of the trim, plate and result screens while it runs.

**Tests:** the set is ticked once with the right numbers; the time of the rest; back before and after STOP; the draft in between.
**Phone check:** film a real set from the bar · the rest starts at STOP · the result is on the right set · go back in the middle.

### G4: warm-up sets

Board: `warmup_night.png`. "+ Warm-up" next to "Add set", and "Warm-up sets" in the ⋮ menu. The sheet starts from the first row that isn't a warm-up: its kg and reps.

1. **Bars** with kg and reps, the work set in red at the end. They move while he drags.
2. **Sliders:** Sets 1–10 · Start (empty bar 20 kg, then 40, 50, 60 … up to 70% of the work set) · Jumps (even, a little smaller at the top, smaller at the top) · Reps at the start 1–10 · Round to 1, 2.5, 5 or 10 kg · Rest after each 0:30–5:00. The name and the value stand above the slider, never under its handle.
3. **Tap a bar:** − / + for the kg and reps of that set only. "Reset" brings the calculated one back. Moving a slider calculates all bars again.
4. **Remember for <exercise>**, on by default: next time the same sliders, and sets he changed by hand as a share of the work weight. Stored as JSON in the app settings (like `velocity_loss_targets`) and in the backup, with defaults, so old backups still open.
5. **"Add 7 sets"** puts them before the work sets as planned rows of type Warm-up with their rest, new keys, nothing already ticked changes. If there are warm-up rows that aren't ticked, the button says "Replace 5 with 7".
6. They are normal rows: change, swipe, Undo. Warm-ups count in kJ but not in hard sets and PRs, as now.
7. Not for holds, carries and bodyweight lifts (`ExerciseMechanics`): the button isn't there. Work set not heavier than the start: "Too light for warm-up sets".

**How it's calculated** (pure, `domain/util/WarmupPlanner`). W = work kg, S = start, n = sets:
- S: 20 kg; 60 kg for a hinge with the bar on the floor (plates of 45 cm); dumbbells, machines, cables and one-arm lifts: 40% of W.
- n, when he hasn't chosen: `round((W − S) / 35) + 1`, between 1 and 8.
- Top T: 92% of W for 1–3 work reps, 88% for 4–6, 82% for 7 or more. The last warm-up must not cost strength.
- Set i of n, p = i / (n − 1): `S + (T − S) × (1 − (1 − p)^c)`, c = 1 for even, 1.5 for a little smaller at the top (default), 2 for smaller at the top.
- Reps by the share of W: under 50% the start reps, under 65% at most 3, under 80% at most 2, else 1.
- Rounded by the work set: all its warm-ups to 5 kg when W is 100 kg or more, else to 2.5 kg; dumbbells to `weightStepKg`. Leave out a set that isn't heavier than the one before or isn't lighter than W.

| Work set | Start | Warm-up |
|---|---|---|
| 240 × 1 | 20 | 20×5, 70×5, 110×5, 150×3, 180×2, 205×1, 220×1 |
| 250 × 1 | 60 | 60×5, 110×5, 150×3, 185×2, 215×1, 230×1 |
| 220 × 4 | 60 | 60×5, 100×5, 130×3, 160×2, 180×1, 195×1 |
| 140 × 4 | 20 | 20×5, 65×5, 105×2, 125×1 |
| 100 × 8 | 20 | 20×5, 60×3, 80×1 |
| 60 × 5 | 20 | 20×5, 52.5×1 |

These six are the unit tests, calculated on 2026-12-25 with the rules above.

**Phone check:** squat 240 × 1: the same seven sets as above · drag every slider · change one bar · next workout it's remembered.

### G5: chart button and workout menu

Board: `workout_extras_night.png`.

1. **Chart button** next to the ⋮ of every open exercise: a sheet with best estimated 1RM, heaviest set, the 1RM line of the last 3 months (the chart that exists), the last 3 times, and "Open the exercise page". Closing it brings him back to the same place. The figure is never covered by the two buttons.
2. **Name of the workout** on top: his own name, else the template's or program day's name, else "Evening workout". The ⋮ next to it: Name, Note, Start time, Throw away (asks first).
3. **Name and note** go into the draft and into `sessions.title` and `sessions.notes`, which exist. The finished workout and History show them.
4. **Start and end time:** the start in the running workout, both on the finished workout. The start can't be in the future or after the first ticked set, the end can't be before the start. The duration follows. After a change on a finished workout, History, weeks and recaps are right by themselves, because they are calculated live. The bodyweight for kJ goes by the time of each set, so it stays as it was (corrected with v0.133.0).
   - **Careful:** `startedMs` is how a running workout is found again, in the file and in the database (`finishOnce`, `stillRunning`). Keep it as the workout's identity. The chosen start is a new field; the date that is written to the database must be the same value in both functions, or a workout is saved twice.

**Tests:** changed start time and closing the app while it saves: saved once; limits of the times; which name wins.
**Phone check:** open the chart in the middle of a workout · name and note · move the start 20 minutes back, finish, look in History.

### G6: own number pad

Board: `workout_bar_night.png`, right side. For kg and reps in the workout and on the finished workout.

1. Keys of at least 56 dp: 0–9, point, delete (hold = empty), − / + with the step of the exercise (hold = keeps going), RPE, hide, Next. Next goes from kg to reps; on reps it says "Tick" and ticks the set.
2. The first digit replaces the old number, as now. A comma isn't possible. At most 4 digits and one decimal place of 2 digits; reps at most 3 digits.
3. The pad takes the place of the bar, and the row being typed in is always visible above it. The phone's Back button closes it.
4. The phone's own keyboard never flashes. A real keyboard and TalkBack work.
5. Settings: "Number pad: SaiyanStrong / phone". If it gives trouble in the gym, he changes it back in 2 taps.
6. No sound; a short vibration if the phone has touch vibration on.

**Tests:** what a cell contains after every key, the first digit, hold on − / +.
**Phone check:** one-handed, a whole exercise · decimal weight · text at 150% · turn the setting off and on.

### G7: film now, analyse later

For the gym: film, STOP, rest. The trim, plate and analysis can wait until home. This one needs a database change (v26); do it only after G3 works on his phone.

1. After STOP: "Analyse now" and "Later". Later = straight back to the workout. The set has a chip "▶ Analyse" (board `workout_extras_night.png`).
2. The clip is kept in the app's own files, with the lean of the phone and the camera data the analysis needs. Table `pending_clips`: set, file, time, trim. While the workout runs it's in the draft, at Finish it moves to the set in one transaction with the session.
3. History shows the chip too, and Home has one line: "3 videos to analyse". A tap opens the first one.
4. Clips are big (about 2 MB per second): delete the clip after the analysis is saved (only the trimmed one stays, as today), after throwing the workout or the set away, and after a question when it's older than 14 days. The line on Home says how many MB they use. Never delete one that isn't analysed without asking.
5. Not in the cloud backup. After restoring a backup a missing file shows nothing, no crash.

**Tests:** the clip from draft to set to analysis; cleaning up; a missing file.
**Phone check:** film 3 sets with "Later", finish the workout, close the app, analyse them at home.

## 4. Order

G1 → G2 → G3 → G4 → G5 → G6 → G7, one prompt per session. After G3 one real training, then go on. G5 and G6 don't depend on the others and can wait. After G7: prompt 6 of `manga_ui_spec.md`.

## 5. Not in this spec

Plate calculator (Orest: no), photo of the workout, tempo, unilateral, ticking a set from the lock screen (too easy by accident), a watch app.
