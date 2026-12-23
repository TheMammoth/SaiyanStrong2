# SPEC: Your leverages (style, own-body stickman, joint demand, weak points)

Status: APPROVED 2026-12-23, all slices built (B4 in v0.104.0). Builds on work (kJ) W1–W4 and body measurements (v0.98.0).

## 1. Objective

Show a powerlifter how THEIR body and THEIR technique move the bar: how far it travels, which joints carry
the lift, and where it fails. Everything is calculated on the phone.

**First user:** Orest (IPF-style raw; low-bar squat, big bench arch, conventional deadlift; flat-back bench
and high-bar squat as accessories). Sensible defaults so others can use it without setup.
**Later, not in this spec:** a short setup for all powerlifters; coach view of an athlete's leverages.

### Decisions made
- Every user sets their own style. There is no fixed federation.
- Singles default to COMPETITION style, sets of 2+ to GYM style. Any set can be changed with one tap.
- A variation (high-bar squat, flat-back bench) is a style of the same lift, not a separate exercise.
- Touch-and-go and dead-stop reps count the same kJ; they are only kept apart for bar speed.
- B1 comes before W5 and includes W5's list of every exercise's ROM.
- All four features are in: style, own-body stickman, joint demand, weak-point finder.

## 2. Features and acceptance criteria

Built one slice at a time, each planned, approved, released and phone-tested before the next.

### B1. Lift style (foundation)
A **style** is a modifier of a lift: the same exercise done another way. Every lift starts with Competition and
Gym; the user adds their own, e.g. "High bar" or "Flat back".

| Lift | Settings |
|---|---|
| Squat | bar position (high / low), depth (hip height at the bottom, cm) |
| Bench | arch (flat / small / big), grip width (cm between index fingers), pause or touch and go |
| Deadlift | stance (conventional / sumo), pause or touch and go |

1. Styles are edited on the exercise's About tab. Every setting has a default; nothing blocks logging a set.
2. A logged set gets its style by rep count (1 = Competition, 2+ = Gym) and shows it as a small chip. Tap to change.
3. ROM is kept **per style**: a filmed or taped arched bench never changes flat-bench work. If a style has no
   ROM of its own, it uses the exercise's current ROM and shows "≈".
4. Pause vs touch and go never changes kJ (same distance). It does separate bar-speed comparisons: paused and
   touch-and-go reps are not mixed in the speed-based 1RM or in "vs last time".
5. Existing sets keep no style and their current kJ. Nothing is guessed about old sets.
6. All styles share the lift's history. Records, "last time" and charts can be filtered by style, so a flat-back
   bench never looks like a failed competition bench.
7. A screen lists every exercise with its ROM and source, per style where there is one (from W5).

### B2. Your body in the stickman
1. New build "Me" in Body mechanics, made from the body measurements. Missing lengths come from height and are
   listed on screen as estimated.
2. Squat stops at the user's own depth, with the bar at the high- or low-bar position of the chosen style.
3. Bar stays over mid-foot in squat and deadlift; limb lengths never change while it moves.
4. The bar distance drawn agrees with the app's body-formula ROM within 3 cm.
5. "Me" can be compared with the four fixed builds. Without a height: a button to Body measurements.

### B3. Joint demand
Estimated turning force (Nm) at each joint = weight above the joint × its horizontal distance from the joint.
Includes the bar and the body parts above the joint. Side view, slow movement.

0. Knee travel (knee joint in front of the ankle at the bottom of the squat) is an optional measurement, for the
   normal squat and per style. Without it the squat split is shown as a range and styles are not ranked, because the
   shin angle decides the split and bar distance can't show it (approved 2026-12-23).
1. Squat and deadlift: hip, knee and lower back. Bench: shoulder and elbow, from grip width.
2. Shown at every point of the movement on the "Me" stickman, plus a share bar, e.g. "Hips 62%, knees 38%".
3. Compare two styles side by side: high bar vs low bar, flat vs arch, conventional vs sumo.
4. Always marked "estimate". Sumo and bench need a front view, so they come after squat and conventional deadlift.
5. Wording describes mechanics only. Never "dangerous", "safe" or injury advice.

### B4. Weak-point finder
1. Uses filmed sets with Measured or Estimated confidence, at 80%+ of estimated 1RM, same lift and same style.
2. Needs at least 3 such sets whose sticking points fall within 15% of the bar's distance of each other.
   Below that it says how many more sets it needs and makes no claim.
3. Shows: where it slows ("34 of 57 cm, 60% up"), which joint has the highest demand there, how consistent it
   is, and up to 3 accessory lifts from the app's own exercise list with one plain reason each.
4. Fixed rules in a readable JSON file. No AI, no upload.
   Per set the slowest rep with a clear sticking point counts, worked out again from the saved bar track
   (the database only keeps the fastest rep).
5. Says "usually matches", not "caused by". A sticking point has more than one possible cause.

### Not included
Knee wraps, suits and bench shirts; meet planning and attempts; injury or medical advice; live joint demand
from video (one camera on the plate can't see the joints); muscle forces (needs lab equipment).

## 3. Known limits (shown to the user where they matter)
- Joint demand is a slow-motion side view. Real joint load is higher because opposing muscles also pull.
- Body-part weights are population averages scaled to bodyweight.
- A big arch and leg drive are only captured through the measured bar distance.

## 4. Commands
- Build: `.\gradlew assembleGithubDebug compilePlayDebugKotlin --parallel -q` (PowerShell)
- Tests, only when Orest asks: `.\gradlew testGithubDebugUnitTest`
- Release: push `main`, then `gh release create vX.Y.Z` with the APK (rules in CLAUDE.md)

## 5. Project structure
| Slice | New | Changed |
|---|---|---|
| B1 | `domain/model/LiftStyle.kt`, `LiftStyleRepository` + Impl, `lift_styles` table, `exercises/LiftStyleCard.kt` | `set_logs.style` (nullable), `exercise_roms` (per style), `video_analyses.style`, `WorkCalculator`, set rows, backup |
| B2 | `domain/util/BodyStickmanBuilder.kt` | `StickmanKinematics`, `GetArchetypeAnimationUseCase`, Body mechanics screens |
| B3 | `domain/util/JointDemand.kt` (with the body-part shares), `biomechanics/JointDemandPanel.kt` | visualizer and compare screens |
| B4 | `domain/util/WeakPointFinder.kt`, `assets/weak_point_rules.json`, `exercises/WeakPointCard.kt` | exercise detail |

B1 changes the database: Room v20. B3 adds two empty knee travel columns (v22). It adds a table and columns, and rebuilds `exercise_roms` with its
rows copied. B2 and B4 are calculated live.

## 6. Code style
As in CLAUDE.md: Kotlin + Compose, Clean Architecture, Hilt, StateFlow, metric only, theme tokens only, files
under 500 lines. Physics is pure Kotlin with units in names:

```kotlin
/** Turning force at a joint: everything above it, times how far in front of or behind it that sits. */
fun demandNm(massKg: Double, horizontalOffsetCm: Double): Double = massKg * G * horizontalOffsetCm / 100.0
```

## 7. Testing
- Orest tests on the phone after each slice, from a short checklist.
- Written with each slice, run only on request: hand-calculated joint demand, rigid limbs, bar over mid-foot,
  style by rep count, ROM per style, weak-point thresholds (including "not enough data").
- Every migration is compared with Room's exported schema before release.
- Plausibility: low bar shows more hip share than high bar; longer thighs show more hip demand.

## 8. Boundaries
- **Always:** plan and wait for OK per slice; keep all workouts; mark estimates "≈"; keep data on the phone.
- **Ask first:** new dependencies, new permissions, changing kJ of existing sets, anything touching Power Level.
- **Never:** injury or safety claims, uploads for these features, destructive migrations, "lb".
