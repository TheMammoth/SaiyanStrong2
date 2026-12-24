# Programs spec: smarter templates, programs, built-in library, workout extras

Status: accepted, all 6 defaults in section 3. P1 done (v0.111.0, v0.112.0), P2 done (v0.113.0), P3 done (v0.114.0, v0.115.0), P4 done (v0.116.0), P5 done (v0.117.0). Written 2026-12-23, against v0.110.0 (Room v22).

## 1. Why

A template today is just a name and a list of exercises. Starting one gives empty rows, so every workout
has to be typed in from memory. Programs (weeks × days with % or RPE targets) don't exist at all. These are
standard in strength apps: Boostcamp's whole product is a program library, Metric added 2–52-week schedules
with RPE/RIR targets, and powerlifting apps list blocks and peaking as core features
(`docs/vbt_accuracy_research.md` sources + the 2026-12-23 roadmap research). On the workout screen the
order of exercises can't be changed, two exercises can't be paired, and there's no place for a note like
"belt on the 3rd hole".

What we get:
- **Templates that remember the plan**: sets, reps, kg / % of max / RPE, set type, rest, notes, and a simple
  "add weight when all reps are done" rule. Starting one fills the rows.
- **Programs**: weeks × days, each day a full template, with "today's workout" on Home and the Workout tab.
- **A small built-in library**: 4 programs written for the app.
- **Workout extras**: reorder, replace, supersets, notes that come back next time.
- **CSV export** of all training data.

What does not change: logging sets, video analysis, Power Level, kJ, history. Old templates keep working
(they become templates with no targets). Coach-pushed templates stay an exercise list in this spec.

## 2. Rules for every prompt

- Branch `programs` from `main`. Plan first and wait for Orest's OK. One prompt per session, `/clear` between.
- **Real data is safe**: every schema change is a Room migration (never destructive), new columns nullable or
  defaulted, every new table in `BackupPayload`/`BackupSerializer` with defaults so old backups still load.
- No tests run (write unit tests for new pure functions, don't run them). Compile check only,
  `grep -r " lb" app/src` = nothing, no file over 500 lines.
- Metric only; weights through `WeightFormatter`; colours from the theme; UI from `SaiyanKit`.
- Commit + push + patch/minor release after each prompt, one short entry in `docs/PROGRESS.md`, phone
  checklist in the reply.

## 3. Decisions (Orest, please confirm or change)

1. **One "max for %" per exercise**, used by templates and programs: *Auto* = best estimated 1RM of the
   last 90 days (Epley, sets of 1–10 reps, same as the records tab), or a *fixed kg* the user types on the
   exercise screen. Shown wherever a % turns into kg. *Default: Auto.*
2. **Rounding**: % and RPE targets round to the exercise's existing step (2.5 kg barbell, 2 kg dumbbell /
   kettlebell). *Default: yes.*
3. **RPE targets** turn into a suggested kg from the max with the existing RPE chart (`RpeChart`), shown as
   "≈ 172.5 kg". The user can always overwrite it. *Default: yes.*
4. **A program day is its own template** (copied), so editing a program never changes your normal
   templates. *Default: yes.*
5. **No calendar dates**: a program moves on when you finish its workout. Missed a week? It just waits.
   You can skip or go back a day. *Default: yes.*
6. **Built-in programs are written for this app** (no famous program names or copied programs).
   *Default: yes.*

## 4. Prompts

### P1 — Templates with targets + template editor

Database (v23):
- New `template_sets`: id, template_exercise_id (FK cascade), set_number, set_type (WARMUP/WORK/TOP_SET/
  BACKOFF/DROP), reps_min, reps_max (equal = fixed reps), is_amrap, load_mode (NONE / KG / PERCENT / RPE),
  target_kg, target_percent, target_rpe, rest_sec (null = exercise/default rest). Agreed later: a fifth load_mode TOP_SET_PERCENT
  ("90% of the top set", recalculated when the top set is logged), and `exercises.fixed_max_kg` for decision 1.
- `template_exercises` + `note` (nullable text).
- Existing templates: no rows in `template_sets` = "no targets", they start exactly as today.

Editor (new screen, from Workout tab → My templates → template → Edit, and "New template"):
- Name; exercises (add with the existing picker, remove, move up/down); per exercise a set list:
  "Add set", duplicate last set, swipe to delete; per set: reps (or range "8–12", AMRAP toggle), load
  (none / kg / % of max / RPE), set type, rest. Per exercise note.
- "Save as template" on Session complete now saves the real sets as targets (kg, reps, set type).

Starting a template:
- Rows come pre-filled: kg from the target (kg as is; % → kg from the max, decision 1; RPE → ≈ kg,
  decision 3), reps, set type. The target shows under the row in grey: "5 × 80% · max 200 kg" or
  "8 @ RPE 8". Rest uses the set's rest if set.
- Pending rows can still be edited as today; nothing is logged until ✓.
- Exercise screen (About tab): "Max for %" row: Auto (shows the value) / Fixed kg (decision 1).

Phone check:
- Make a template: squat 1 × 3 @ RPE 8, then 3 × 5 @ 80%; bench 4 × 6–8 @ 70 kg. Start it: rows are filled,
  targets show, kg are rounded to 2.5.
- Change squat's max to fixed 200 kg on the exercise screen: a new start shows 160 kg for 80%.
- An old template starts with empty rows like before. Save a finished workout as a template and start it.
- Backup now → restore: the template keeps its sets.

### P2 — Workout screen extras: reorder, replace, supersets, notes

- **Reorder**: "Move up / Move down" in the exercise ⋮ menu, plus long-press drag on the exercise name if it
  stays simple. Order is saved with the workout (existing `order_index`).
- **Replace exercise**: ⋮ → Replace → picker. Only if no set is logged yet for it; keeps the pending rows
  and targets.
- **Supersets**: ⋮ → "Superset with next" / "Remove from superset". Grouped cards get a coloured bar on the
  left and a "Superset" label. The rest timer starts only after the last exercise of the group. Saved:
  `exercise_logs.superset_group` (nullable int, v24) and the same field on `template_exercises`, so a
  template remembers its supersets.
- **Notes that come back**: ⋮ → Note on any exercise. New table `exercise_notes` (exercise_id PK, note,
  updated_ms). The note shows in grey under the exercise name every time, in any workout, until changed or
  cleared. A template's note (P1) shows above it.

Phone check:
- Move bench above squat, finish, open the session: order kept. Replace an exercise with no sets.
- Superset two accessories: rest timer starts after the second one. Save as template → the pair stays.
- Add a note to deadlift, finish, start a new workout with deadlift: the note is there.

### P3 — Programs

Database (v25):
- `programs`: id, name, description, created_ms, built_in_key (nullable), weeks, days_per_week.
- `program_days`: id, program_id (FK cascade), week (1-based), day (1-based), name, template_id (FK).
- `program_runs`: id, program_id, started_ms, finished_ms (nullable), current_week, current_day.
  Only one run active at a time.
- `sessions` + `program_day_id` (nullable), so history can show "Week 3 · Day 2".
- `template_exercises` + `progression` (NONE / ADD_KG) + `progression_kg`: after a workout where every
  work set reached its target reps, the next time that template (or that program day's lift) is started,
  its kg targets go up by that amount. Stored per run, so restarting a program starts from the base.

Screens:
- **Programs list** (Workout tab → Programs): mine + built-in (P4), with weeks, days per week, level.
- **Program editor**: name, weeks, days per week, a week × day grid; tap a day to edit its template (P1
  editor). Helpers: "Copy week to the next week", "Copy week and change": +x% on % targets, +x kg on kg
  targets, +0.5 RPE, ±1 set. Day names ("Heavy squat", "Bench volume").
- **Running a program**: "Start program" → run created. Home "Start workout" area and the Workout tab show
  "Today: Week 3 · Day 2 — Heavy squat" with Start, Skip, ◀ back. Finishing that workout moves the run to
  the next day; after the last day: "Program finished" card with a summary (sessions done, best e1RM change
  per main lift) and "Run again".
- History cards show the program day when there is one.

Phone check:
- Make a 2-week × 3-day program with "Copy week and change +2.5%". Start it, do Day 1: next is Day 2.
  Skip Day 2, go back: works. Week 2 targets are 2.5% heavier.
- A template with "+2.5 kg when all reps done": finish all reps → next start is 2.5 kg heavier; miss a rep →
  same weight.
- Backup → restore keeps programs and the current position.

### P4 — Built-in program library

- Programs as JSON in `assets/programs/` (exercise ids from `ExerciseSeeder`, checked when loaded; a
  missing id skips that exercise and logs it). "Use this program" copies it into the user's programs
  (decision 4), so it can be edited.
- Library screen: card per program (level, weeks, days per week, what it's for) + a details page listing
  every day.
- The 4 programs (first pass; Orest checks the numbers before P4 ships):
  1. **First steps** — beginner, 3 days, 12 weeks. Days A/B alternate: squat 3 × 5, bench or overhead press
     3 × 5, deadlift 1 × 5 or row 3 × 8. Kg targets with "+2.5 kg when all reps done" (+5 kg deadlift).
  2. **Upper/lower RPE** — intermediate, 4 days, 8 weeks. Main lift: top set 1 × 5 @ RPE 8, back-off 3 × 5 at
     −10%; 2–3 accessories 3 × 8–12 @ RPE 8. Week 8 = lighter (RPE 6, half the sets).
  3. **Powerlifting block** — intermediate/advanced, 4 days, 9 weeks. Weeks 1–3: 4 × 6 at 70–75%; weeks 4–6:
     5 × 4 at 77–82%; weeks 7–8: 4 × 3 at 85–88% + a single @ RPE 8; week 9: light, then a heavy single @ RPE 9.
  4. **Meet peak** — 3 weeks, 3–4 days. Week 1: single @ RPE 8–9 + 3 × 3 at 85%; week 2: opener single
     @ RPE 7 + 2 × 2 at 80%; week 3: two short light days, then meet day.
- Text in plain English, short; no claims that a program "guarantees" results.

Phone check: open the library, read each program, "Use" one, start it, and edit one day: the built-in copy
in the library is unchanged.

### P5 — CSV export

- Settings → "Export my data" → share a .zip (cache, deleted after sharing): `sets.csv` (date, session,
  exercise, set number, set type, style, kg, reps, RPE, failure, kJ), `bodyweight.csv`, `video_reps.csv`
  (date, exercise, set, rep, mean/peak m/s, ROM cm, confidence), `programs.csv` (program, week, day, date
  done). Metric units, dot decimals, UTF-8, header row.
- No upload anywhere; the file only goes where the user shares it.

Phone check: export, open `sets.csv` in Google Sheets: columns line up, a known set has the right numbers.

## 5. Later (not in this spec)

- Coach push of full templates/programs (needs the Supabase payload to carry sets).
- Meet tools: attempt planner and warm-up ladder.
- Auto-regulation from bar speed (adjust the day's kg from the warm-up speed).
- Import a program from a spreadsheet.

## 6. Done when

- A template with targets starts pre-filled with correct, rounded kg.
- A program runs day by day, survives a backup/restore, and finishing a workout moves it on.
- Reorder, replace, supersets and notes work and are kept.
- The 4 built-in programs can be copied, started and edited.
- CSV export opens cleanly in a spreadsheet.
