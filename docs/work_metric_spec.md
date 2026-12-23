# SaiyanStrong: Work (kJ) instead of tonnage — spec + Claude Code prompts

## 1. Goal

Tonnage (weight × reps) ignores how far the weight moves, so it can't compare exercises.
200 kg × 20 calf raises shows 4× the tonnage of 200 kg × 5 squats, which is clearly wrong.

We add three numbers:

| Metric | What it measures | Where it's shown |
|---|---|---|
| **Work (kJ)** | Physical work done lifting the load and the moving part of the body | Headline number per set, session, week |
| **Hard sets per muscle** | Training effort per muscle group | Weekly view |
| **Tonnage (kg)** | The old number, for people used to it | Small, secondary |

We do NOT merge them into one score.

## 2. Work formula

Per rep (concentric/lifting phase only; lowering is not counted):

```
workJ = (externalLoadKg + bodyFraction × bodyweightKg) × 9.81 × romM
setWorkJ = workJ × reps × sideFactor
```

- `externalLoadKg`: the weight lifted, depending on `loadMode`:
  - `TOTAL`: barbell, machine and plate-loaded lifts: the logged weight as is
  - `PER_HAND`: dumbbells logged per hand, both moving: logged weight × 2
  - `PER_SIDE`: unilateral (single-arm press, lunges per leg): logged weight; `sideFactor = 2` if the set is logged for one side but done on both
  - `BODYWEIGHT_PLUS`: pull-ups, dips: added weight (negative for assisted)
- `bodyFraction`: share of bodyweight that moves the same distance as the load (table in section 5)
- `bodyweightKg`: the logged bodyweight closest to the set's date
- `romM`: range of motion in metres, resolved as in section 4
- Exercises of type `ISOMETRIC` or `CARRY` have no work (shown as "—"). They still count as hard sets.

Example (bodyweight 100 kg):

| Set | Tonnage | Work |
|---|---|---|
| Squat 200 kg × 5, ROM 0.60 m, bodyFraction 0.80 | 1,000 kg | 8.2 kJ |
| Calf raise 200 kg × 20, ROM 0.09 m, bodyFraction 0.97 | 4,000 kg | 5.2 kJ |
| Shrug 180 kg × 15, ROM 0.08 m, bodyFraction 0.10 | 2,700 kg | 2.2 kJ |

## 3. Body profile (measured once)

Stored with a date, so it can be updated later. All in cm/kg. Only height and bodyweight are required.

| Field | How to measure (barefoot, standing straight) |
|---|---|
| Height | Floor to top of the head |
| Bodyweight | From the existing bodyweight log |
| Knuckle height | Arms relaxed at the sides; floor to the middle knuckle |
| Shoulder height | Floor to the bony point on top of the shoulder |
| Upper arm | Shoulder point to the bony point on the outside of the elbow, arm hanging |
| Forearm | Elbow point to the wrist crease |
| Foot lever | Back of the heel to the big-toe joint |

Each field has a short instruction with a placeholder image now. A video guide per field comes later.

## 4. ROM per exercise: resolution order

For each exercise, use the first source that exists, and show it as a badge next to the ROM:

1. **Video**: median ROM of the last 5 VBT analyses of that exercise with confidence GREEN or AMBER
2. **Tape**: ROM the user measured directly (broomstick + wall method), with the date
3. **Body**: calculated from the body profile with the exercise's formula
4. **Default**: `defaultRomRatio × height`

Body formulas (only where they are reliable):
- Deadlift, paused deadlift: `knuckleHeight − plateRadius` (plateRadius 22.5 cm by default)
- Calf raise: `0.42 × footLever`
- Pull-up, chin-up: `upperArm + forearm`
- Shrug: `0.045 × height` (default only, no body formula)

Squat, bench, overhead press and other presses have NO body formula: depth, arch and grip vary too much.
They use Video, Tape or Default only. The app suggests filming one set or doing the tape method.

When the ROM of an exercise changes, all history for that exercise is recalculated with the new ROM,
so numbers stay comparable over time. Bodyweight stays per date.

## 5. Exercise mechanics table (JSON asset, editable without code changes)

`assets/exercise_mechanics.json`, one entry per exercise in our exercise library:

```json
{
  "id": "back_squat",
  "type": "DYNAMIC",              // DYNAMIC | ISOMETRIC | CARRY
  "loadMode": "TOTAL",            // TOTAL | PER_HAND | PER_SIDE | BODYWEIGHT_PLUS
  "defaultRomRatio": 0.32,        // × height, used when nothing better exists
  "romFormula": null,             // e.g. "KNUCKLE_MINUS_PLATE", "FOOT_LEVER_042", "ARM_LENGTH"
  "bodyFraction": 0.80,
  "muscles": { "quads": 1.0, "glutes": 1.0, "adductors": 0.5, "lower_back": 0.5 }
}
```

Starting values. These are estimates from body-segment mass tables and typical ROMs, to be tuned with real measurements:

| Exercise | defaultRomRatio | bodyFraction |
|---|---|---|
| Back squat (low/high bar), duck-stance squat | 0.32 | 0.80 |
| Front squat | 0.33 | 0.80 |
| Deadlift, paused deadlift | 0.32 | 0.50 |
| Romanian deadlift | 0.22 | 0.45 |
| Bench press, paused bench, close-grip bench | 0.20 | 0.00 |
| Incline bench press | 0.22 | 0.00 |
| Overhead press | 0.33 | 0.05 |
| Single-arm dumbbell press | 0.33 | 0.03 |
| Pendlay row, T-bar row | 0.22 | 0.05 |
| Pull-up, chin-up | 0.33 | 0.95 |
| Dip | 0.20 | 0.95 |
| Push-up | 0.20 | 0.65 |
| Lunge, split squat | 0.25 | 0.80 |
| Calf raise (standing) | 0.05 | 0.97 |
| Shrug | 0.045 | 0.10 |
| Biceps curl | 0.20 | 0.02 |
| Triceps extension | 0.18 | 0.02 |
| Leg press (45° sled) | 0.18 | 0.15 |
| Hip thrust | 0.12 | 0.35 |

For the leg press and cable/machine exercises the work is marked "estimated", because sled angles and pulley ratios differ.

## 6. Hard sets per muscle

- A set is **hard** if RPE ≥ 7 (RIR ≤ 3). If no RPE is logged: WORK, TOP_SET and BACKOFF sets count as hard; WARMUP sets don't.
- Each hard set adds the exercise's muscle weights: main muscles 1.0, helpers 0.5.
- Weekly view: a list of muscle groups with hard sets this week, e.g. "Quads 12 · Calves 8 · Traps 6".

## 7. UI

1. **Profile → Body measurements**: step-by-step setup (one field per screen, instruction + placeholder image + input in cm,
   "Skip" for optional fields). Editable later. Shows the date of the last measurement.
2. **Exercise detail**: ROM with its source badge (Video / Tape / Body / Default), plus "Measure ROM" with two options:
   "Film a set" (opens the VBT flow) and "Tape method" (instructions + input).
3. **Set row**: small work value, e.g. "8.2 kJ". "—" when the ROM or bodyweight is missing, with a hint.
4. **Session summary**: Work (kJ) as the headline, hard sets, tonnage small underneath.
5. **Weekly view**: work per lift (bar list) and hard sets per muscle.
6. **"Why kJ?" info sheet**: the squat vs calf raise example from section 2, in plain words.

All units metric. Our dark-crimson theme and Power Level style. Code, comments and UI text in English.

## 8. Data model

- `BodyProfileEntity(id, measuredAt, heightCm, knuckleHeightCm?, shoulderHeightCm?, upperArmCm?, forearmCm?, footLeverCm?)`.
  Keep history; the newest entry is used.
- `ExerciseRomEntity(exerciseId, romCm, source: TAPE, measuredAt)`: manual tape measurements.
  Video ROMs come from the existing analysis table.
- `ExerciseMechanics`: loaded from the JSON asset, cached in memory.
- `WorkCalculator` (domain layer, pure Kotlin, no Android imports): `workForSet(...)`, `resolveRom(...)`,
  `hardSetsByMuscle(...)`. Returns value + source + `estimated` flag.
- Weekly aggregates computed on the fly from sets; cache only if it's slow.

## 9. Manual check values (Orest)

- Deadlift ROM from video: 57 cm. Bench ROM from video: 35 cm.
- After entering the body profile, the Deadlift "Body" ROM (knuckle height − 22.5) should be within ±4 cm of 57.
- The example table in section 2 must give the same kJ when entered with bodyweight 100 kg.

## 10. Open questions (Claude Code should ask before deciding)

- Should Power Level XP use work (kJ) instead of tonnage? Default: no change until decided.
- Which exercises in our library are missing from the table in section 5?

---

# Claude Code prompts

## Prompt W0: Read first, change nothing

```
Read @docs/work_metric_spec.md. It describes replacing tonnage with Work (kJ) and hard sets per muscle.

Rules for this whole file:
- Work on ONE prompt at a time (W0–W5), only when I say which one.
- Before coding a prompt, give me a short plan (files, new classes, Room migrations) and wait for my OK.
- Do NOT run tests. I test everything myself on my phone.
- After coding, only check that it compiles: run `./gradlew assembleDebug -q` and report
  "build OK" or just the error lines.
- If it compiles: commit ("W<N>: <feature>") and push to the current branch.
  If it doesn't: fix it first, never push broken code.
- Room migrations must keep all existing workouts and sets. No destructive fallback.
- Keep our dark-crimson theme and Power Level style. Metric units only. English code and UI text.
- When a prompt is pushed, give me a short checklist of what to test on my phone, then stop.

Now do W0: tell me where the exercise library, sets (weight, reps, RPE, set type), bodyweight log,
VBT analyses and weekly/session summaries live. List every exercise in our library that is missing
from the table in section 5 of the spec, with your suggested values. Answer the open questions
in section 10 with options. Don't change any files.
```

## Prompt W1: Mechanics table + WorkCalculator

```
Do W1 from @docs/work_metric_spec.md. Plan first, wait for my OK.

1. Create assets/exercise_mechanics.json for every exercise in our library, using the table in
   section 5 plus the values I approved in W0.
2. Create the ExerciseMechanics model and a loader (Hilt singleton, parsed once, cached).
3. Create WorkCalculator in the domain layer (pure Kotlin) with:
   - resolveRom(exercise, bodyProfile, tapeRom, videoRoms) -> RomResult(romCm, source, estimated)
     following the order and formulas in section 4
   - workForSet(set, exercise, bodyweightKg, rom) -> WorkResult(joules, estimated) using section 2,
     including loadMode, sideFactor and ISOMETRIC/CARRY = no work
   - hardSetsByMuscle(sets) -> Map<Muscle, Double> using section 6
4. No UI in this prompt.
```

## Prompt W2: Body profile setup

```
Do W2 from @docs/work_metric_spec.md. Plan first, wait for my OK.

1. Add BodyProfileEntity (section 8) with a Room migration that keeps all existing data.
2. Add Profile → "Body measurements": a step-by-step setup, one field per screen, with the instruction
   from section 3, a placeholder image area (we'll add videos later), a cm input and "Skip" for optional fields.
   Height is required; bodyweight comes from the existing bodyweight log (ask for it if empty).
3. Show a summary screen with all values, the date, and "Measure again".
4. Validate inputs (e.g. height 120–230 cm, knuckle height 50–110 cm) with friendly error text.
```

## Prompt W3: ROM per exercise

```
Do W3 from @docs/work_metric_spec.md. Plan first, wait for my OK.

1. Add ExerciseRomEntity (section 8) with a migration that keeps all existing data.
2. Exercise detail screen: show the resolved ROM with its source badge (Video / Tape / Body / Default).
   Tapping it explains where the number comes from.
3. "Measure ROM" with two options:
   - "Film a set": opens the existing VBT flow for this exercise
   - "Tape method": instructions for this exercise (broomstick + wall: start height, end height,
     ROM = difference) and an input in cm
4. Video ROM = median ROM of the last 5 GREEN/AMBER analyses of this exercise. If confidence levels
   don't exist yet, use all analyses and mark it estimated.
5. When the ROM changes, history for that exercise uses the new ROM (recalculate on the fly).
```

## Prompt W4: Show work and hard sets

```
Do W4 from @docs/work_metric_spec.md. Plan first, wait for my OK.

1. Set rows: show work per set ("8.2 kJ"), "—" with a hint when ROM or bodyweight is missing,
   and a small "≈" when the result is estimated.
2. Session summary: Work (kJ) as the headline, then hard sets, then tonnage in small text.
3. Weekly view: work per lift (horizontal bars, one colour) and hard sets per muscle (list or bars).
4. Add the "Why kJ?" info sheet from section 7, with the squat vs calf raise example.
5. Keep tonnage everywhere it exists today, just smaller. Don't remove it.
```

## Prompt W5: Polish

```
Do W5 from @docs/work_metric_spec.md. Plan first, wait for my OK.

1. If the body profile is empty, show a one-time card on the session summary:
   "Measure your body once to see real work instead of tonnage" → opens the setup.
2. Exercises still using the Default ROM get a small "Measure ROM" hint on the exercise detail screen.
3. Apply my decision on Power Level XP from W0 (or leave it unchanged if I didn't decide).
4. Give me a short list of every exercise with its current ROM and source, so I can check my own numbers.
```
