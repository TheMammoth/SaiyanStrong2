# CLAUDE.md — ZUDON (Android)

The app is called **ZUDON**, always in capitals. Since v0.153.0 it's a new app with its own ID, `com.zudon.app`, and its own key. **Work goes on in branch `main`** (since 2026-12-27; `manga` and `zudon` stay where they are, don't delete them). The old app (`com.saiyanstrong`, up to v0.152.0) is at the tag `v0.152.0`. Both can be on one phone.
The old name (SaiyanStrong) is left only where it must be: tests that read a backup of the old app, Supabase, Paddle ids, old specs and old entries in `docs/PROGRESS.md`, the folder of the APKs. The GitHub repo is `TheMammoth/ZUDON`. Never make a new repo called
`SaiyanStrong2`: apps up to v0.150.0 look for updates at the old address, and GitHub leads them on only as long as that name is free. Pictures and sounds of the brand: `docs/brand`.
The versionCode of the old app must stay below that of the new one (199 and up), so that a backup of the old app never counts as "newer".

Native Android powerlifting tracker with a black-and-white manga look. Users log sets, earn power and
reach eight levels. Main features: workout logger (templates, RPE, set types, lift styles, rest
timer), history and exercise charts, bar-speed video analysis (VBT), work in kJ from measured range of
motion, body measurements, biomechanics men with joint demand and weak points, recaps, cloud backup
and a paid Coach tier.

Package `com.zudon.app` · min SDK 26 · target/compile SDK 35 · **Kotlin only, no Java** ·
**Jetpack Compose only, no XML layouts.** Current version: `versionName` in `app/build.gradle.kts`.

## Where things are

- **History of every change: `docs/PROGRESS.md`.** It is long: never read it whole. `grep` it for the
  feature you're touching and read only those entries.
- `docs/release_spec.md` (ready for other people: R1 to R5 built, R7 open), `docs/new_app_spec.md` (the new app, in place of R6), `docs/new_key_steps.md` (the key, steps for Orest). Web pages: `docs/*.html`, served from `main` by GitHub Pages; `docs/privacy.html` = `PRIVACY_POLICY.md`, change both.
- Specs (all built): `docs/moving_man_spec.md` (the man of all 150 exercises, moving on their page; the look and all numbers: `docs/moving_man/preview.html`), `docs/bendable_man_spec.md` (the man with changeable lengths in all four lifts, eight sliders; the look: `docs/bendable_man/preview.html`; it replaced the fixed pictures of `docs/turned_man_spec.md`), `docs/side_man_v2_spec.md` (the muscle man in body mechanics, squat and deadlift; the look: `docs/side_man_v2/*.png`, made by `scripts/side_man`), `docs/side_man_spec.md` (the page around him; its drawing of the man was replaced by v2), `docs/levels_animals_tape_spec.md` (levels in colour, tape drawings; its section 2, the animals, was built and removed again: don't bring it back; the look: `docs/fixes/preview.html`), `docs/power_levels_spec.md` (eight levels: names and limits), `docs/ranks_spec.md` (ranks I to III inside a level, stance width, styles of the overhead press; the look: `docs/ranks/preview.html`), `docs/new_levels_spec.md` (their bodies and the hit of a new level; the look: `docs/new_levels/preview.html`), `docs/manga_ui_spec.md` (prompts 1–9), `docs/exercise_drawings_spec.md`, `docs/plate_tracking_spec.md` (tested Python in `docs/plate_tracking/`), `SPEC.md` (Your leverages, B1–B4), `docs/work_metric_spec.md` (work in kJ, W0–W5),
  `docs/saiyanstrong_spyke_features_prompts.md` (video features 1–11), `docs/vbt_plate_tracking_prompts.md`,
  `docs/biomechanics-spec.md`.
  `docs/grip_spec.md` (grip width for pull-ups, chin-ups and dips; part A; its part B was replaced by the next one),
  `docs/body_points_spec.md` (pull-ups, chin-ups and dips filmed with taps on hand, shoulder and belt; the look: `docs/body_points/preview.html`),
  `docs/muscles_spec.md` (ink lines between the muscles, main and helping muscles, the muscle map; the look: `docs/muscles/preview.html`),
  `docs/calm_boxes_spec.md` (crooked boxes with straight sides and a little brush; the look: `docs/calm_boxes/preview.html`), `docs/wet_ink_spec.md` (Potta One; its sections 1 and 2, the bent boxes, are replaced: don't bring the waves back),
  `docs/opening_and_1rm_spec.md` (1RM next to each exercise O1, the opening of a recap O2, the opening as a video O3; all built; the model of O2 is `docs/opening/preview.html`).
- Play Store steps: `docs/PLAY_STORE.md`. Privacy: `PRIVACY_POLICY.md`, `docs/privacy_audit.md`.
- Supabase: `supabase/` (migrations; edge functions `paddle-webhook`, `reconcile-entitlements`, `vbt-summary`, `delete-account`; the last two aren't deployed).

## Non-negotiable rules

1. **Metric units only.** kg, cm, m/s, kJ. The string "lb" must never appear in code or resources. Weight
   columns in Room end in `_kg`.
2. **One formatter per unit.** Weight only through `util/WeightFormatter.kt`, work only through
   `util/WorkFormatter.kt`, horsepower and watts only through `util/PowerFormatter.kt`, MB and GB only through `util/SizeFormatter.kt`. No screen formats numbers inline.
3. **No hardcoded colours.** Only `LocalManga.current`; `VideoColors` over a video; `MaterialTheme.colorScheme` only where one of Android's own parts needs it.
4. **StateFlow everywhere.** ViewModels expose `StateFlow<UiState>`; screens use `collectAsStateWithLifecycle()`.
5. **Room + Flow.** Queries that feed a screen return `Flow<T>`; one-shot writes are `suspend fun`.
6. **Clean Architecture, no skipping.** Screen → ViewModel → Use Case → Repository interface. Repository
   implementations live in `data/` and are never imported by ViewModels or use cases.
7. **Hilt for all injection.** Every ViewModel `@HiltViewModel`, every repository `@Singleton`.
8. **Files under 500 lines.** Split before adding to a file that is already over.
9. **Database changes:** every schema change gets a Room Migration (never `fallbackToDestructiveMigration`),
   check it against the exported JSON in `app/schemas/`, and add new fields to the backup DTOs with defaults
   so old backups still decode.
10. **Never show or log the message of a cloud or network error:** it can have the sign-in token in it. Every Supabase call goes through `cloudCall`
    (`data/remote/CloudCall.kt`), a screen shows `userText("…")` (`ErrorText.kt`), our own text for the user is an `OwnMessageException`.
11. **After every completed task:** add ONE short entry (max 6 lines: what changed, Room version if it changed,
    known gaps, versionCode/versionName) at the end of `docs/PROGRESS.md`, and update "What's next" below.
    Never add progress notes to this file. Commit message format: `feat(layer): short description`.

## Working with Orest

- Plan first and wait for his OK, then build. One prompt or slice at a time.
- **Every plan goes into `docs/plan_now.md` first** (choices for him at the end), **every phone checklist into `docs/phone_test.md`**. Replace the old content, but keep what he hasn't tested yet. Then show it in the chat. Never commit these two files.
- **Don't run tests or the regression video unless he asks** — it costs too many tokens. He tests every
  change on his phone. Still write unit tests for pure logic (`domain/util`), just don't run them.
- GitHub runs the unit tests after every push to main (`.github/workflows/tests.yml`). Claude Code still doesn't run tests itself and doesn't wait for the result.
- After a task: compile check only, commit, push, then give him a short checklist of what to test on the phone.
- Keep UI text and messages to him in plain, short English.

## Build and verify (PowerShell — the rtk hook makes `./gradlew` hang in bash)

- Compile check: `.\gradlew assembleGithubDebug compilePlayDebugKotlin --parallel -q` → report "build OK" or
  only the error lines.
- If the machine is low on memory: add `--no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx1024m"
  -Pkotlin.compiler.execution.strategy=in-process`.
- `grep -r " lb" app/src` must return nothing.
- Only when asked: unit tests `.\gradlew testGithubDebugUnitTest`; on an ARM phone
  `.\gradlew connectedGithubDebugAndroidTest` (needs `22778.mp4` in `app/src/androidTest/assets/`).
- Unit tests that need OpenCV use the desktop `org.openpnp:opencv` build; the Android AAR is excluded from
  the unit-test classpath.

## Tech stack (versions live only in `gradle/libs.versions.toml`)

AGP 8.7.3 · Kotlin 2.1.0 · KSP · Compose BOM 2024.12.01 (Compose UI 1.7.6) · Navigation 2.8.4 ·
Lifecycle 2.8.7 · Room 2.6.1 · DataStore 1.1.1 · Hilt 2.55 · Coroutines 1.8.1 · Coil 2.7.0 ·
WorkManager 2.10.0 · kotlinx-serialization 1.7.3 · supabase-kt 3.1.4 (auth, storage, postgrest, functions) +
Ktor 3.0.3 · Credential Manager 1.3.0 · CameraX 1.4.0 · Media3 1.4.1 · OpenCV 4.14.0 (arm64-v8a and
armeabi-v7a only). Never hardcode a version in `build.gradle.kts`.

## Code map (`app/src/main/java/com/zudon/app/`)

- `data/` — `draft/` (the file of a running workout), `local/` (Room: `AppDatabase`, dao, entity, seed with 150 exercises), `datastore/`
  (`UserPreferencesDataStore`), `backup/` (`BackupPayload`, `BackupSerializer`), `remote/` (Supabase client),
  `repository/` (implementations), `mapper/`, `video/` (`VideoFrameSource`), `worker/` (backup, recaps).
- `domain/` — `model/`, `repository/` (interfaces), `usecase/`, `util/` (pure Kotlin, unit-tested: bar-path
  physics, signal smoothing, rep detection, work and ROM, poses of the man from the side, joint demand, recaps).
- `presentation/` — `theme/`, `components/` (`ZudonKit.kt` and shared UI), `navigation/` (`NavGraph`,
  `Screen.kt`, `ZudonBottomBar`), `screens/<feature>/` (home, workout, session_complete, history, exercises,
  week, body, biomechanics, barpath, recaps, coach, settings, onboarding).
- `util/` — formatters, updater, share saver, sounds, notifications. `util/rest/` = rest timer (`RestTimerController`, `RestService`, `RestNotifications`, `RestAlert`). `util/barpath/` = video analysis
  (`PlateFinder`, `PlateEdges`, `PlateFrame`, `PlateEdgeTracker`, `EdgeFollower`, `PlateHubTracker`, `HubTracking`, `CameraMotionCompensator`, decoder) and recording (`BarPathVideoRecorder`, `CameraStarter`).
- `assets/` — `exercise_mechanics.json`, `exercise_drawings.json` (start, finish and tile of every exercise), `exercise_motion.json` and `exercise_motion/` (the moving pictures: red = man, green = main muscle, red + green = helping muscle, blue = machine), `muscle_map.json` (the man from the front and the back); all made by `scripts/exercise_art`, don't change them by hand. Their red comes from the `muscles` of `exercise_mechanics.json`: who changes that list has to make the pictures again, `licences/` (the same texts as `docs/licences`; a new one goes into both and into `LicenceFile`), `weak_point_rules.json`, `biomechanics/`, `recaps/milestones.json`, `programs/library.json`.

## Database

Room version **27**; `AppDatabase.kt` and `app/schemas/` are the source of truth. Tables: exercises,
sessions, exercise_logs, set_logs, templates, template_exercises, template_sets, exercise_notes, body_weight_logs, bar_path_metrics,
video_analyses, coach_summaries, body_profiles, exercise_roms, lift_styles, programs, program_days,
program_runs, program_run_loads, pending_clips (videos not analysed yet; on this phone only, not in the backup). A program day is its own template, left out of `TemplateRepository.getAllTemplates()`. The backup must carry every
other user table.

## Key business logic

- **1RM:** Epley `weight × (1 + reps / 30)`; 1 rep = the weight.
- **1RM in the workout:** the number is always `GetExerciseMaxUseCase`; "today" and the set behind it are `OneRmSets`. Never read the history for a tick.
- **Number of a set on a screen:** only `setNumbers` / `SetPlace` (`SetNumbers.kt`): warm-ups have their own count, all other types count together; the letter in a row is `rowLabel`. `SetLog.setNumber`, `set_number` and `setIndex` are the place in the list, for order and links; never show them. Totals count all sets.
- **Power:** per set `volumeKg × intensity` (≤3 reps 1.5, ≤5 1.25, ≤8 1.0, else 0.85). The total is
  always `SUM(sessions.power_earned)`, never a stored counter. In texts it's "Power", a step is a "level". The eight levels, Human to Cosmic (`ZudonStage`, not in the backup), have their limits only in `PowerLevel.kt`, with their ranks I, II and III (`Rank`; Cosmic has one). Texts, pictures and the bar go by the rank.
  Dates and pace: `LevelHistory`, from the workouts, never saved. Power is written with `powerText`. It stays on tonnage, not kJ.
- **PR:** one rule, `PersonalRecord.prOf`, two kinds (`PrKind`): "1RM PR" = a single with more kg than any earlier set; "Rep PR" = 2+ reps: more kg than all sets with as many or more reps, more reps than ever with this kg, or never this many reps with a better estimated 1RM. A better estimate alone, warm-ups and the first time are none. `SessionPrs` works them out from the sets as they are now, at most one of each kind per exercise: red panels, PR page, count in History. Never store them. Recaps still count their own way.
- **Tape drawings:** places in `TapePlaces.kt`, drawn by `TapePainter` for any second (`screens/body/`). A new `BodyField` with a length needs a place there.
- **The man from the side:** poses only from `BodyStickmanBuilder` (`BodyMotion.manAt`), his shape in `assets/biomechanics/side_man.json` (made by `scripts/side_man`, don't change it by hand), moved by `ManBones` (where the bones are) and `ManShape` (the points), drawn by `SideManPainter`; `LocalManFigure` = read once for all pictures. White, never red muscles: red is only the line of force. Speed: `RepTiming`. Lengths of the body types: `BuildLengths`. Only squat and deadlift (`isDrawnFromTheSide`).
  One `RepClock` per page moves everybody on it; read `progress` only while drawing. `picked_build` null = nobody picked: "Me" with measurements, else Proportional.
- **The two presses in body mechanics:** from 45 degrees, with the lengths of each body: `man_overhead_press.json` and `man_bench_press.json` in `assets/biomechanics/` (made by `scripts/exercise_art/bend.py` and `pack.py`, don't change them by hand), read once by `getPressFigure`. `PressPoser` (joints) → `PressPoints` (points of a picture) → `PressMan` (one man, keeps his pictures) → `PressManPainter`; frame and slider names from `TurnedMan`. A port of `docs/bendable_man/bend.js`, tested against `check.json`. Make a man and ask for his pictures off the main thread. kJ, range of motion and speed never come from him.
- **Lengths of a man:** only `Limb` (eight parts: slider range, balanced value, shown cm), the types in `BuildLengths`. Custom: `CustomProportionsViewModel` keeps unsaved lengths in the saved state; `from` in its route = "Change these lengths" of that man. Nothing is saved before Save. The lines under the sliders: `lengthTexts`.
  Reading and painting a frame of a moving exercise: only `FrameSheet.kt`. What the page says about the four body types: `build_texts.json`; an entry without `archetype` is for all four (the presses). ° in a text with Zen Kaku: `degrees` / `withNormalDegrees`.
- **Moving exercise:** `MovingPanel` on the exercise page, only there. When and how fast: `MotionTiming`; all sizes: `MotionSizes`; drawn by `MotionPainter` (colour filters on one picture, no pixel loops). `ExerciseMotionViewModel` decodes only the picture of the open page and lets it go 5 s after. Nothing may move, still loading or broken: the still picture in the same panel. The sound word only in the first rep (`showsWord`).
- **Muscles of an exercise:** `GetExerciseMusclesUseCase` (1.0 = main, less = helper) → `MusclePanel` on the About tab. The panels "Primary muscles" and "Secondary muscles" are only for an exercise without mechanics.
- **Share cards:** `HiddenShareCard` + `ShareCardPage` (360 × 450 dp, day edition). No `graphicsLayer`, `clip`, `clipToBounds` or `alpha` modifiers inside: they stay empty. Use `cutBox(clip = true)` or `clipDrawing()`.
- **Running workout:** kept in `files/workout_draft.json` (`WorkoutDraft`, `WorkoutDraftRepository`), written on every change. Every row not ticked yet is an `OpenRow` with its own key. `startedMs` is its identity and never changes; show and calculate with `startMs`. Sessions are found by `date_ms`, so no two may be equal (`freeTime`). It's deleted only after the
  finished workout is in the database or after "Throw away" is confirmed; a broken file is kept under another name; new fields need defaults. Every way into
  the workout goes through `rememberWorkoutStarter`. A set is ticked only in `SetTicker` (row, bar, camera).
- **Backup:** `BackupRules` decides. Only a backup this install uploaded or restored (same `timestampMs`), or surely none, may be replaced without asking; not known = no upload. The names in the backup file (`BackupPayload`, `SettingsDto`) and the
  stored enum names never change. A new setting goes into `SettingsDto` (null = changes nothing) and `UserPreferencesDataStore`.
- **Video to analyse later ("clip"):** filmed in a workout, kept by `PendingClipRepository` in `noBackupFilesDir/pending_clips` with a small file (`ClipInfo`: how the phone was held, camera, plate, time). While the workout runs it's `SetLog.clip` / `OpenRow.clip` in its file; Finish moves it to `pending_clips` in the same transaction as the set.
  `PendingClipRepository.delete` is the only place that deletes one: after its analysis is saved with the video (`saveWhole`), or after the user said yes. A deleted or restored set only takes away the link (SET NULL); `findSetsAgain` (`ClipRules.relink`) links by exercise and time, never by a guess. The analysis gets the time of filming as its date.
- **Typed numbers:** kg and reps typed in a ticked set wait in `TypedSets` and are saved by `onStopTyping()`: when a cell is left, before anything that reads or moves the sets, and in ON_PAUSE. Never with every key: back-off sets follow the top set.
- **Running workout outside its screen:** only `RunningWorkoutBar` above the tabs (`NavGraph`). Never two workout screens in the back stack: open it with `WorkoutStarter.onContinue`; a tab doesn't keep a stack with a workout in it. Minimise = `onLeaveRunning` (saves), then Home.
- **Rest timer:** only through `RestTimerController` (`@Singleton`); the workout screen copies its state. `RestService` (foreground, type `health`) and its wake lock keep it going with the phone locked; every new end time starts
  the limit of the wake lock again. What comes next (bar and notification) is `barContent()` in `NextSet.kt`.
  "GO!" over the whole app is `GoFlash` in `NavGraph`: never more than three black-and-white changes (seizures).
- **Drop sound:** one per finished workout (`OneDrop`, remembered in the saved state), only through `DropPlayer`: `drop_pr` with the PR page, else `drop_workout`. The vibration is timed by what the
  speaker really plays (`WavPlayer`, shared with the rest bell). Never at the same time as the bell. Continue or leaving fades it out, turning the phone doesn't.
- **Hit of a new level:** all numbers and times in `LevelHit.kt` (pure), drawn by `HitDrawings`, once per page (`NewStageViewModel`). White only once (seizures). Sound and vibration only through `DropPlayer.playLevel`, with the switch "Drop sound".
  A tap on a level replays it (`Screen.LevelReplay`, `NewStageUseCase.replayOf`, routes in `LevelsNav.kt`): the same page, `onAllLevels` null; it saves nothing.
- **New rank:** `NewStageUseCase.takeRank` once per finished workout (never from History), shown by `RankPanel` above the power; it waits for the drop (`awaitRankTurn`) and until it's in sight. Several at once = the highest; with a new level = none. Numbers and times in `RankHit.kt`, places of the plates in `RankPlates.kt`, sound `RankSound`.
- **Opening of a recap:** `OpeningInputs` → `OpeningPlanner` (panels, wall) and `OpeningTiming` (times of `docs/opening/times.json`; the page sounds fit only these) → `OpeningPainter.draw(canvas, seconds)` (`screens/recaps/opening/`), for any canvas and size, also for the video.
  All pictures are made in `prepare`, nothing while it plays; more than 1 s = no opening. `OpeningSound` mixes pages and drop into one sound, and the picture waits for the speaker. Its PR follows the rule of the recap, not `SessionPrs`. Seen once per kind (`setOpeningSeen`), not in the backup.
- **Video of a recap:** `OpeningVideoRunner` (app scope, one at a time, the same content isn't made twice) → `OpeningVideoMaker` (blank image + `OpeningPainter` as overlay + WAV); length, bitrate and last picture only in `OpeningVideo`. `OverlayVideoMaker` runs media3 for it and for `PathVideoExporter`: a change there changes both. Its files have a prefix of their own.
- **Work (kJ):** `(load + bodyFraction × bodyweight) × 9.81 × ROM × reps` (`WorkCalculator`). ROM is picked
  by `RomBook`: style's video → tape → the style's squat depth or grip (`GripRom`) → the lift's normal number (body measurement → default × height).
- **Styles:** the lifts of `StyledLift`: squat, deadlift, bench, overhead press, and the grip lifts (`isGripLift`: pull-up, chin-up, both dips), which only have a width and are filmed without a plate. "Has styles" doesn't mean squat, bench or deadlift. The overhead press has "Normal" for any reps (`startsWithNormal`), and its sets, videos and tapes without a style count as Normal, both ways (`withoutStyle`); its width and `stanceWidthCm` are only notes. The style of a new set only through `LiftStyle.forReps`. First styles: `LiftStyleEntity.DEFAULTS`, fixed ids exercise × 10 + 1 to 3 (press: 401). Which analyses to compare: `LiftStyle.comparableIds`.
- **Horsepower:** average power of the fastest rep, 1 hp = 735.5 W, only from a video. `powerOf` (`SetPower.kt`) decides: "est.", or none for "Path only", no level, no weight, or a weight changed after the video. Never in workout, week or recap totals.
- **Exercise of a saved video:** only through `ChangeSetExerciseUseCase` (set, video, `bar_path_metrics` and the saved checks together, in one transaction).
- **Numbers over a video:** `OverlayPainter` draws the box; a video wider than high gets `StripPainter` (`NumbersStrip.kt`): sizes only from the picture, never from the phone's text size, so screen = saved video. Its automatic top or bottom is decided once per video (`stripAtBottom`).
  Where the box is: only `OverlayScene.numbersPlace` (`NumbersPlace` = share of the free room, 0..1): `movedNumbers` of the page, else `automaticPlace`, worked out once per video, never pixels. Dragging: `NumbersMove.kt`. The place isn't saved with the analysis.
  The sticking point is always `metrics.stickingPoint` (`stickingFrameIndex` on a path), never the slowest frame: the bar must speed up again after it (`speedsUpAgain`).
- **Sideways path:** texts only in `SidewaysPath.kt`; one number alone is always `SIDEWAYS_WIDTH`. "In" and "out" only for the lifts of `isBarInFront` (`BarInFront.kt`), all others: left and right of the picture, without "You face".
- **Picking a video:** only `rememberVideoImport` (`VideoImport.kt`): the gallery app (ACTION_PICK) or the file list, the photo picker only when no app answers. The copy is `copyUnlessStuck` (`VideoCopy.kt`): nothing new for 30 s = given up.
- **How an exercise is filmed:** only `ExerciseMechanics.filmedBy` (`FilmKind`: PLATE, DIP, PULL_UP, null). `canFilm` is only the plate and also decides where warm-ups start.
- **Body lifts on video** (pull-up, chin-up, dips): `BodyPointPicker` → `BodyScale` (arm = scale, points in the order of the taps; its length is `KnownArm.rulerCm`: shoulder to bar, for dips shoulder to wrist = upper arm + forearm) → `beltMark` → the same tracker, reps and numbers. Never a plate text or "Fix plate size" for them. `ArmRuler` on the samples marks such a result, also when it's opened again: never better than AMBER; its `powerKg` is only for power. Another exercise before saving: between plate, dips and pull-ups/chin-ups the taps start over (`isOtherTrack`), within one kind only the scale is worked out again.
- **Steady track:** `SteadyTrack`, last step of `cleanTrack` (`EdgeJumps` → `TrackGate` → `SteadyTrack`): the plate's place = template + smoothed way to the edge (starts again at a new `templateNumber`), then the camera correction smoothed over 0.8 s (`TimeSmoother`), measured again where the phone made a jolt (`PhoneJolts`). Results only in `steady…` of `BarPathSample`: never saved, never over the raw places. Numbers and paths read `referenceXPx/YPx`, a place in its own picture `pictureXPx/YPx`, a path goes onto a frame only with `ontoFrame`. `MeasurementConfidence` stays on the raw values. Test data and numbers: `docs/shaky_correction`.
- **Two speeds:** `BarSignal.velocityMs` (Savitzky-Golay 0.3 s) finds reps, start and end, ROM, times, average speed and average power. `curveVelocityMs` (`SpeedCurve`, Butterworth 5 Hz, each part between gaps on its own) gives peak, sticking point, second peak, fastest lowering, peak power and everything drawn; only places of `isMeasured` count. The floor of a rep: only the rest right before lift-off (`floorBefore`).
- **Jumps in a track:** `EdgeFollower.secondLook` while following, then `EdgeJumps` + `TrackGate` in `cleanTrack`: every way that reads a track goes through it. Test data of a real lift: `docs/edge_jumps`.
- **Plates at an angle:** `PlateStack` (one plate swept along the bar), found by `findStack` (`StackFinder.kt`, limits there) only at the end of `biggestAround`, never for a line drawn by hand. `BiggestPlate.stack` then sets the scale: read `PlateCheckUi.diameterPx` and `tilt`, never the oval's size. The camera angle, `lineTo` and what is followed stay the oval's. Reference: `docs/stacked_plates`.
- **Video analysis:** a tap anywhere on the plate → `PlateFinder` (its centre) → `PlateHubTracker` (the plate's edge, template match as reserve, ORB camera
  compensation) → `PlateChecker` (biggest plate = scale and centre, three pictures the user checks) →
  `BarSignal` (smoothing) → `VideoRepDetector` → `RepMetricsCalculator`. Confidence
  GREEN / AMBER / RED decides which numbers are shown.

## Theme (ZudonTheme.kt)

Black-and-white manga look with one red, in a day and a night edition (`docs/manga_ui_spec.md`, v0.121.0+). Settings → Look picks it.

- Colours: `LocalManga.current` (`MangaColors` in `Color.kt`): `paper`, `panel`, `ink`, `onInk`, `red`, `redText`, `onRed`, `muted`, `machine`, `muscle`, `helper` (these three only in exercise drawings). It's composable, so read it
  before a draw lambda. Don't lower the alpha of text.
- One red button per screen (`ZudonButton` / `MangaButton`). Red is also a switch that is on (`SwitchRow`: red with a ✓; off = thin grey frame, small grey block). Everything else that is selected = solid ink with `onInk`. Delete is never red (`DeleteButton`, asks first).
- Anything drawn over a video uses the fixed `VideoColors`; saved videos must never change with the theme. Bangers and Chakra Petch are only for the numbers on a video (`OverlayPainter`, `NumbersStrip`): don't use them anywhere else, don't remove them. `AlwaysNight { }` = video screens,
  bottom bar, rest bar, share cards.
- Type (`Type.kt`): Potta One for titles, numbers and sound words, Zen Kaku Gothic New for the rest, Dela Gothic One only for the letters ZUDON in the opening (`OpeningFonts`); `ZudonType.BigNumber/Display/Title/Heading/Body/
  Small` (56/30/20/16/15/14 sp), `Number`, `MovingNumber` (timers, inputs). Nothing below 14 sp. Labels in sentence case.
- Boxes are cut by hand with a ruler (four straight sides, crooked corners, every line from thin to thick; no waves, no drips): `Modifier.cutBox(seed, fill, line)`, never `border` or `RoundedCornerShape`. Shape = `CutShape.kt`, ink = `InkShape.kt`, all numbers = `InkSizes` (`docs/calm_boxes_spec.md`).
  Text in a panel, card, tile or button: at least 14 dp from the side and 12 from the top and bottom (`padding`), because a corner reaches up to 12 inside. Small parts may have less, their corners are smaller.
  Ink (`BoxInk`): WET or LITTLE by size; `ink = BoxInk.CLEAN`, or `CleanBoxes { }` around a part, for everything somebody reads or types in during a set and over a video (not sure = CLEAN); SPILLED only for a new PR and a new level.
  Closer than 12 dp to a text, number or button, or in a parent that cuts off: give the gap as `inkRoom`. Dashed, see-through, lower than 34 dp or filled with the line's colour = never ink. The seed is a fixed label or key, never a value
  that changes and never a random or navigation id. A picture inside `cutBox(clip = true)`: the frame covers up to 12 dp of each side, so what has to be seen whole stays `FrameRoom` from the edge (`LevelHero(isFramed = true)`). Not cut: video, bottom bar, rest bar, progress bars, charts, week boxes, crash screen
  (straight boxes and no shared parts, so it always opens).
- kg and reps of a set: only `NumberCell` inside a `NumberPadLayout` (`NumberPad.kt`, `PadCell.kt`; what a key does is `PadNumber`). `LocalNumberPad` null = the phone's keyboard.
- Text fields: `MangaTextField` / `ArmorTextField`; sheets: `MangaSheet`; `AlertDialog`: `Modifier.dialogBox(seed)` + see-through container.
- On a solid ink box (a logged set) wrap the content in `OnInk { }`; sheets, menus and dialogs switch back by themselves (`OnPage`).
- Parts in `components/`: `SmallButton`, `MangaSlider` (a list or a range; `SliderLine` = only the line), `MangaMenu`, `MangaDialog`, `LiftParts` (`LiftPicture`, `LiftRow`), `ZudonKit` (`ScreenHeader`, `ArmorCard`, `StatRow`, `ValueRow` = a name and a value on one line, `RowLine` between them, …), `MangaParts` (`MangaPanel`, buttons, `SegmentedChoice`,
  `SwitchRow`), `FitText`, `MangaArt` (`Burst`, `SpeechBubble`, `Halftone`, `SpeedLines`), `MangaMotion` (`panelEnter`, `SoundWord`), `Hero.kt` (`DarkPlate`
  = the plate as a small drawing), `PowerPanel` (`StageLine`, `ProgressBar`), `StageDrawings`, `ProgramWeeks` (`WeekLine`, `PictureLine`, in `screens/program/`), `StickmanLayout` (every page with men, also on its side, in `screens/biomechanics/`), `ScreenPreviews`, `TextSize` (`isBigText`, `isVeryBigText`). Only `LevelHero` changes with the user's level: background from `LevelPainter`, `LevelWorlds`, `LevelBrush` (colours in `LevelColors`), the man from `assets/levels` (made by `scripts/exercise_art/levels.py`), placed by `LevelView` (WHOLE, or CLOSE on Home, "You are here" and the new level); one finished picture per size, kept.
- An exercise's picture is always `ExercisePicture(artFor(exercise))` (`ExerciseArt.kt`, `dark = true` for a small tile); its page uses `MovingPanel`. A dark tile is drawn once (`ExerciseArtBook.tileOf`) and then copied. Main muscles are `muscle`, helping ones `helper` (`DrawingTone.isOnBody`): only for pictures, without a line, never on red. The paths have many points: a big picture is drawn once too (`ExerciseArtBook.manOf`), never again while a list scrolls. On red (a PR) use `LiftScene(isPr = true)` or `RedLifter`: black lifter, white machine. Never draw one any other way. `poseFor` is only for exercises without their own drawing: a `HeroPose` takes the drawing of exercise 1, 2, 3 or 4, or the plate. `SketchPicture` = the pale one on the blank workout.

---

## Coding style

- `when` expressions over `if/else` chains for state handling
- Prefer `data class` over `class` for all models
- Extension functions go in a companion `Extensions.kt` next to the class they extend
- No abbreviations in variable names: `weightKg` not `wKg`, `exerciseLog` not `exLog`
- All `suspend fun` in Use Cases take named parameters, never positional-only
- `TODO("Phase N:")` comments for anything deferred to a later phase
- Compose previews for every screen composable using `@ScreenPreviews` (day, night, 150%, small phone)

---

## What's next (as of 2027-01-01, v0.170.6)

Read this when asked "what's next" or "what should we improve". Keep it current: after each release, remove what's
done and add what came up.

**The move is done (N6 of `docs/new_app_spec.md`, 2026-12-27):** Orest uses `com.zudon.app` and uninstalled the old app. He had no workouts then, so a restore with workouts in it is still not proven. If the old app ever needs a fix: from the tag `v0.152.0`, with its old key, and the new app must keep the higher versionCode.

**Next, in this order:**
1. `docs/opening_and_1rm_spec.md` (accepted; O1 = v0.154.0, O2 = v0.155.0, O3 = v0.160.0, all built): his phone check of v0.170.6 (plates at an angle, first the bench 160 kg x 6 with other taps), of v0.170.5 (steady track, the same bench), of v0.170.4 (only texts), of v0.170.3, of v0.170.2, of v0.170.1, of v0.170.0, of v0.169.1 (only the texts), of v0.168.1, of v0.168.0, of v0.167.1 (with the list of v0.167.0), of v0.166.0, of v0.165.0, of v0.164.2, of v0.164.1, of v0.164.0, of v0.163.0, of v0.162.0, of v0.161.0 (only the font), of v0.160.0, of v0.159.2, of v0.159.1, of v0.159.0, of O2, of the eight levels (v0.156.0), of v0.158.0 (he will change details of the man: sizes, speed and lengths have one place each) and of v0.157.1 (he wants to change details of the tape drawings later: the table is ready).
   Later: a second recap video waits for the first one instead of stopping it.
2. `delete-account` online and tested (`docs/deploy_delete_account.md`), `ACCOUNT_DELETION_READY = true`, an e-mail address and a name for the privacy policy. Coach mode can't be bought until the checkout was tested: `COACH_PURCHASE_READY` (`QuotaDialog.kt`).
3. R7: his list of small visual fixes, in one release. He gives the list.
4. A few friends with the GitHub link, then the Play Store list (`docs/PLAY_STORE.md`) and its closed test.

Orest on 2026-12-26, about the app up to v0.149.0: everything works fine. He named no points, so the list below stays open.

Phone test of 2026-12-26: v0.143.1 (Details follows the tapped rep, the rep card shows the chosen rep, Replay, saving a video) and v0.144.0 (Back up now, the restore question with Cancel, a changed kg in a finished workout, the bodyweight message, one recap, Settings with large text) are fine. The rest of those lists stays open.

Phone test of v0.142.0 (2026-12-25, one video): trim, the plate check, analysing and recording work. Everything else on the lists stays open.

Phone test of 2026-12-25: v0.137.0 (templates and programs) and v0.138.0 (horsepower) are good, and what Orest tried of v0.138.1 to v0.141.0 is OK. He hasn't done a real training with those versions yet, and didn't say which points he tried. Still open: that training, the 5-minute rest with the screen off and the old video checks
(list below); he hasn't confirmed those one by one. What he finds later is fixed first, in its own commit.

**Where it stands:** `docs/manga_ui_spec.md` is built (9 prompts + 2a; 7 = v0.139.0 and v0.140.0, 8 = v0.142.0 and v0.143.0, 9 = v0.144.0 and v0.145.0, all on `manga`): prompts 1 (v0.118.0), 2a (v0.119.0) and 2 (v0.120.0) are in `main`; 3 (v0.121.0, theme and
parts), 3b (v0.122.0, hand-cut boxes), 4 (v0.127.0, Home, first day, new stage; phone check good) and 5 (v0.128.0, the workout) and 6 (v0.137.0, templates and programs; phone check good) are on `manga`, with G1 (v0.129.0), G4 (v0.130.0), G2 (v0.131.0), G3 (v0.132.0) and G5 (v0.133.0) of `docs/workout_spec.md`; what he tried of them works (2026-12-25), except that the 5-minute rest with the screen off is not confirmed. `docs/plate_tracking_spec.md` is built and also on `manga` (fast-forwarded from `tracking` on 2026-12-25): T1 (v0.123.0), T2 (v0.124.0),
C1 (v0.125.0), L1 (v0.126.0) and F1 (v0.126.1, phone check good). T3 is optional and later (needs a trained model first). Earlier work: `docs/programs_spec.md` is built (P1–P5) and in `main`. P1 is done
(v0.111.0 planned sets, v0.112.0 template editor and %/RPE loads). P2 is done (v0.113.0: reorder, replace,
supersets, notes). P3 is done (v0.114.0: make and run programs; v0.115.0: "+kg when all reps are done", "Program finished" card).
P4 is done (v0.116.0: library in `assets/programs/library.json`). P5 is done (v0.117.0: Settings → Export my data). `docs/measurement_accuracy_spec.md` is built (M1–M5, v0.105.0–v0.110.0) and in `main`; Orest's phone
results for M3, M4 and the lean correction are still owed (list below). If hand-held videos still end as "Path only": gyro backup (its section 5, plan first). Housekeeping (`docs/housekeeping_spec.md`, H1–H5) is done and in `main`.

**Specs.** All built: `docs/work_metric_spec.md` (W0–W5), `SPEC.md` (Your
leverages, B1–B4), `docs/saiyanstrong_spyke_features_prompts.md` (prompts 1–11). A new feature needs a new spec or
short plan and the user's OK first.

**Check first (built, not confirmed on a phone)**. What stands here for v0.152.0 and older is tested in the new app now; the updates of the old one don't count any more.
- Plates at an angle (v0.170.6, never seen running): the bench 160 kg x 6 with 3 or 4 different taps: about the same plate size and distance every time; the line has straight parts and lies on ONE plate's edge, also in "Fix plate size"; dragging makes it an oval that counts; the tripod bench, the 250 kg deadlift and the 220 kg squat have the same size as before; how long "Checking the size" takes.
- Steady track, floor, 5 Hz curve (v0.170.5, never seen running): the bench 160 kg x 6: 6 reps of about 23 to 31 cm, none near 1 cm; path without shake and on the plate in every frame, also in a saved video and in Compare; a hand-held clip, one with a bump against the phone, one with a second tap; peaks of fast lifts a little higher than before, average speed the same; more than 30° off the side: the new text, and dragging the line around one plate works; analysing not clearly slower.
- Sideways path (v0.170.4, never seen running): a deadlift: in, out and full width; "You face" swaps the first two, the width stays; a squat and a bench: left and right, no "You face"; an imported video has the line about the leaning phone, a recording doesn't; a finished workout and Compare: "Sideways, full width"; 150%, TalkBack.
- Edge jumps and sticking point (v0.170.3, never seen running): the saved 250 kg deadlift (peak about 17 cm, sticking point about 29 cm); analysed again: no teeth in the path, not slower; a slow lockout has no sticking point, a real grind has one; a partly covered plate is still followed.
- Moving the numbers on a video (v0.170.2, never seen running): a press starts at the bottom, a deadlift at the top, no jump; dragging, also while it plays, whole in the picture and not over the label; double tap; the same place in the preview and the saved video; the rest of the page as before; turning, hiding, Post and back; a wide video top or bottom; the hint once; 150%, on its side; TalkBack.
- Picking a video (v0.170.1, never seen running): "Import from gallery" opens Samsung's gallery with the newest videos; "Browse files" under the buttons, also when the camera gives no picture; both can't be tapped while recording; nothing picked = as before, the camera comes back; a video only in the cloud, in flight mode: a message within about 30 s; then cut and tap as before; 150%, on its side.
- The man you can change (v0.170.0, never seen running): like `docs/bendable_man/pages.png` and `extremes.png`, Day and Night; four chips, six cards in every lift, all equally scaled, smooth; the first opening of a press isn't slow; Compare in every lift; "Change these lengths" from Me and the four types; eight sliders to both ends in all four lifts, the man follows the finger; "Back to balanced"; the line above Save; turning the phone and coming back keep the lengths; Me on the bench with the grip width of the style; small phone, 150%, on its side; TalkBack; squat and deadlift as before, except arms, wide hips and shoulders.
- Texts of the presses (v0.169.1, never seen running): the same text for all four body types, plus one line for long and short arms (v0.170.0); the normal ° in the sentence about shins and torso.
- Plate finder and Custom page (v0.168.1, never seen running): the tripod bench and the 250 kg deadlift with a few taps in other places: the line on the edge of the biggest plate every time; a clear plate never says "Something is in front of the plate"; the tap isn't noticeably slower; Custom with Squat and Deadlift, opened with the lift of the cards, and Save opens that lift; the normal ° in the big numbers and under the men on Compare, also at 150%.
- The muscle man (v0.168.0, never seen running): like `docs/side_man_v2/preview_six_bodies.png`, Day and Night; smooth with all cards; Squat and Deadlift on the cards; all six at the same moment, also in a long screenshot; the head whole at the top of the deadlift; "39° forward"; Custom at the ends of its sliders; compare; 150%, on its side.
- Body lifts on video (v0.167.0 and v0.167.1, never seen running): dips: wrist, bony point of the shoulder, "Arm, shoulder to wrist (cm)" = upper arm + forearm; from dips to pull-ups the taps start over; dips and pull-ups without any plate text; the ring stays on the belt; reps, distance and grip width against a tape; losing the belt; the camera button in a workout; changing the exercise in both directions; the same power when opened again; squat and bench as before with the plate; 150%, on its side, Day and Night.
- Ranks, stance width, overhead press (v0.166.0, never seen running): old data all there (database 27), nothing plays right after the update; Home with rank and bar to the next one; boxes with dates, sheet with sound; the panel after a workout: first the drop, then the plates, once, not after turning or from History; share card; press: distance, 1RM, charts and "vs last time" as before, chip "Normal", Charts tab opens; stance width changes nothing else; 150%, on its side, Day and Night.
- Grip width (v0.165.0, never seen running): pull-ups, chin-ups and dips get Normal, also a single; Wide = less kJ; card, editor, "60 cm", range of motion list; own widths; the pull-up page opens on every tab; squat, bench and deadlift as before; old pull-ups the same kJ, old dips a little different when the upper arm was measured.
- Set numbers (v0.164.2, never seen running): the first set after the warm-ups is 1, in rows, bar, notification, rest, Undo and Finish; T, D and F count; a changed type or a deleted set moves all numbers at once; the right set gets its video; label on a video; W in the finished workout; templates; `sets.csv`; the totals as before.
- Replay of the hit (v0.164.1, never seen running): a tap on a level of the page with all levels, also one to come; Human nothing; "Level", only "Back", the same place in the list; turning; the real new level after a workout still comes.
- New bodies and the hit (v0.164.0, never seen running): like `docs/new_levels/preview.html`, Day and Night; Home (face free, words 16 dp lower), levels page, introduction, share card with the man in it; the first open of Home isn't slower; the hit: picture, sound and vibration together, white only once, word not over the name, once only (turning, "All levels" and back), "Moving panels", "Sound words" and "Drop sound" off, 150%, on its side; plate and exercise drawings unchanged.
- Clearer muscles and the muscle map (v0.162.0, never seen running): like `docs/muscles/preview.html`, Day and Night; ink lines, main and helping muscles in the moving picture, the still one, tiles, the opening; none of the two reds on a PR and on the blank page; the panel "Muscles" with the right names, no "Helps" without helpers, 150%, TalkBack;
  lists, the open exercise of a workout, Home and the finished workout scroll smoothly; app start as fast as before; big pictures sharp, also on share cards.
- Calm boxes (v0.163.0, never seen running): not dizzy any more; like `docs/calm_boxes/preview.html`, Day and Night; no text or digit touches a line, also "182.5", a focused cell and 150%; the tick against the frame of its set row; hairs never over a neighbour's text, number or button; menus, dialogs, sheets and panels while they slide in not cut off;
  the same shape after closing and opening; nothing jumps while typing; a long workout scrolls smoothly; PR poster and new level with a second corner; share cards and the last picture of the recap video complete, with a little less room for the picture; the switch.
- Potta One (v0.161.0, never seen running): the opening: ZUDON as before, words and numbers in Potta; timer, kg and reps, big numbers not cut off; 150%, small phone, on its side; Licences page.
- Video of a recap (v0.160.0, never made one): Picture as before; week and month, with and without a PR; hit and sound together in the finished file, also in WhatsApp and the gallery; the change to the last picture; size below 15 MB and how long it takes; leave the page and come back, Cancel, another recap, twice the same; a phone with little memory; a lift video saved and shared as before; the 45° line at the first tap.
- Sideways drift of a turned camera (v0.159.2, never seen running): one lift filmed from the side and turned about 30° at the same time shows about the same drift; height, ROM and speed of an old video as before; the note over 30° on the plate check, Analyse still works, the result doesn't say "wasn't sure about the plate"; the new filming tips. Known: a deviation saved before stays old in the finished workout (until "Fix plate size") and where the video is gone; the first tap on the plate doesn't have the 45° line.
- Minimise and the bar above the tabs (v0.159.1, never seen running): Minimise goes to Home, a double tap too; workout time, rest and "GO!" in the bar; back to the workout from every tab and from an exercise page, never a second one; typed numbers kept; after closing the app; gone after Finish and "Throw away"; the raised button covers nothing; 150%, on its side.
- The new man for all exercises (v0.159.0, never seen running): panel like the preview for a floor, drive, press, calm and cycle exercise; smooth, also on an older phone; word only in the first rep; "Moving panels" and "Sound words" off; feet whole in the list, scrolling smooth; PR page and red cards without the muscle; share card, recap and opening;
  Look and the blank workout; the eight levels as before; memory after opening many exercises; Settings, Licences.
- The man from the side (v0.158.0, never seen running): Me, deadlift, slider, Stop, the three numbers, Day and Night, 150%, on its side; six cards together and smooth; Custom follows the sliders; compare; joint demand and style chips; "Moving panels" off;
  measuring: no bottom bar, heads whole, the note about the arm; "Me" chosen after the first measurements.
- Animal card removed (v0.157.1): a finished workout goes from "Why kJ?" straight to Power, a recap from the totals to Power, no gap; kJ and kWh as before.
- Levels in colour, tape drawings (v0.157.0, never seen running): plates and feet whole in the small pictures of the levels page, the introduction and the new-level page, Day and Night; the lock;
  all 12 tape drawings like the preview; the keyboard opens only with a tap, the drawing stays in sight above it, also at 150% and on its side; "Moving panels" off = one still picture.
- Eight levels (v0.156.0, never seen running): all eight on the page like the preview, Day and Night, 150%, on its side; Home scrolls as before and opens as fast; drawings of the exercises, Look, the blank workout and the opening unchanged; date reached, "to go", pace; no "new level" page right after the update; a new level; share card with the small body; introduction; recap.
- Opening of a recap (v0.155.0, never seen running, not even on an emulator): Settings → "Show me an example", Week and Month, like the preview; does it start at all (over 1 s to get ready = it's skipped without a word); smooth; hit, sound and vibration together, also with Bluetooth; Day, Night, on its side (that layout is new, the preview is only upright);
  Skip, tap, Back; turning, leaving, a call; switch "Sound in the opening"; moving panels off; TalkBack; a real week: once, then "Play the opening"; with and without a PR; one exercise with one set.
- 1RM in the workout (v0.154.0): the update installs over v0.153.0, the first update of the new app; the number is the same as "Max for %"; "today" follows a tick, an untick and a changed set; nothing for a plank or a carry; 150%, on its side; a long workout as fast as before.
- The new app (v0.153.0; the move is confirmed, he didn't name the points): same numbers and settings after "Restore"; "Back up now" doesn't ask; Check for updates says "Up to date"; `BackupFormatTest` was never run.
- Backup (v0.152.0): the update installs by itself; Settings shows the date of the cloud backup; "Back up now" doesn't ask; Restore gives the same numbers in Technical details and brings the settings; flight mode never says
  "There is no backup yet"; "Become a coach" is gone. With a second install: "We found your backup", and "Replace the backup?" before it's overwritten. An analysis whose video isn't there.
- Safety fix and new addresses (v0.151.0): v0.150.0 finds this update by itself; in flight mode "Back up now", "Restore", "Check for updates" and the coach screens say "No internet connection", and signing out works;
  Privacy policy and the checkout page open; `CloudCallTest` was never run.
- Release build (v0.150.0): installs over the old one, all data and the login are there; Google sign-in, backup, filming, analysing, saving a video and cards work as before; smoother; Privacy policy opens.
- New name, icon and drop sound (v0.149.0): the update installs over the old app and all data, the login and the backup are there; icon (round, themed) and start of the app, day and night; first intro page upright, on its side, 150%;
  the drop with and without a PR: once, vibration exactly at the hit (also with Bluetooth), turning, Continue, leaving, the bell still ringing, music, media at 0, switch off; "ZUDON" on cards, files and in the gallery.
- Film now, analyse later (v0.147.0): first a backup; old workouts and videos all there after the update; Later, Analyse now, Throw away; the chip in the workout, the finished workout, History, Home; the same numbers as at once; delete, undo, untick, throw away, restore; a clip never goes without a question; analysing for a set from History (never used before).
- Switches (v0.146.1): on and off clear at a glance, Day and Night, 150%; the block slides, at once with "Moving panels" off; a switch that can't be used (Post video while saving); TalkBack.
- Own number pad (v0.146.0; confirmed: the pad opens and typing in a workout works): kg and reps, Next, Tick, Done, hold − + and ⌫, RPE; no typed number lost (other cell, other exercise, Finish, scrolling, turning, lock, leaving the app), also with "Phone"; the question at Finish; rest time at the top while typing; the row always visible; small phone, 150%, on its side; TalkBack, real keyboard. A tap on the stickman in "Choose a body"; the names in Custom proportions.
- Prompt 9, second release (v0.145.0): body mechanics (tick on the chosen body, back arrow on the lift page, names under the slider, dots in the bar, phone on its side), the stickman moves as before with the same numbers; coach screens with a real coach and athlete (links, code, redeem, revoke, push template); crash screen; red dumbbell in the notifications; everything else looks as before.
- Prompt 9, first release (v0.144.0; confirmed: Back up now, the restore question with Cancel, a changed kg in a finished workout, the bodyweight message, one recap, Settings with large text): everything in Settings is there and works (rest time, switches, slowest speed per lift, backup, updates, export); Restore asks first with the date of the backup; body measurements, range of motion list, week, recaps; a recap is red only with a PR; share cards and saved videos look as before; day, night, 150%.
- Fixes (v0.143.1; the low strip under the label is confirmed with the phone upright): the strip at the bottom when the path would go behind it, easy to read, the same when saved and shared; high and square videos as before;
  Replay and the rep card mark the same sticking point as the charts, or none; the rep card says which rep it is (that it's the chosen one is confirmed).
- The result (v0.143.0; a tap on a rep in Details, Replay and saving a video are confirmed): ▶ plays a rep, and it's still chosen after; each number once; replay of a saved, trimmed video on time; compare chart; rep card complete, with the date of the video; a saved video looks the same as before; buttons in two rows at 150%.
- Video flow up to the result (v0.142.0; with one video trim, plate check, analysing and recording work, the details are open): trim with the two red handles, also close together and at the edge of the screen (no Android Back); plate line red with white dots, easy to drag; record, tap, analysing, "Lost the plate";
  main button always visible on its side and at 150%; analysis as fast as before (`msPerFrame` in the report).
- Change exercise (v0.141.0): a saved squat video becomes a bench press, with set, video, records and PRs right for both; more sets in the workout: the question, "Only this set" and "All"; before saving on the plate screen and the result; Power Level the same; back again.
- History and exercises (v0.140.0): long History scrolls smoothly; a tap on a month jumps there; drawings red only with a PR; whole exercise page scrolls; 1RM is a real single; "1RM PR" and "Rep PR" right on real sets; typed kg saved with Done, Back and Share card; recap card complete.
- Finished workout (v0.139.0): PR page once and only right after finishing; red panels and the PR count in History follow a changed or deleted set; lifter and machine clear on red; both cards complete, also with a long name; text at 150%.
- Live numbers box (v0.138.1): every row runs and ends on the number in Details, no jump; squat and bench start with the lowering; same size all the time; scrubbing, slow motion, a saved and posted video; plays smoothly.
- Rest with the phone locked (v0.131.0, G2): a 5-minute rest with the screen off ends on time, with sound and vibration.
- New video (v0.134.0): "New video" and Back step by step for a video from Home or an exercise page; a set's video as before.
- If Samsung ever stops the rest with the phone locked: battery use "Unrestricted".
- Fixes (v0.126.1): camera and deadlift are confirmed. The black camera was "Sensors off" on Orest's phone (camera error 5), not the app. If it's ever black again: ask for a
  screenshot of the small line (camera id, state, error per try). Not checked: tripod bench still 23/32/32/32 cm, down 1.2/0.6/0.7/1.2 s.
- The lowering (v0.126.0): the tripod bench is confirmed. Not checked: a squat. Dot always on the bar, also at the rack. "Play this rep" starts at the lowering. Saved video the same. Compare. An old saved bench.
- Main camera (v0.125.0): same spot, in the app and with the phone's camera at 1×: same plate size and shape; the line says "Main camera", about 23 to 27 mm, 1080p, up to 60 fps;
  preview = video; RECORD always visible (tips open, big text, phone on its side); a whole analysis of an app recording. The report has `camera`.
- Follow the plate's edge (v0.124.0): the dot stays in the plate's centre from start to finish, also at the chest; no extra sideways part in a bench path. A side behind the
  rack post: no warning, numbers not "est.". Somebody walks past: the dot waits and comes back. 250 kg deadlift: ROM about 5% smaller than before (tape?). Turned ~20°,
  hand-held, dark. Saved video = player. Time for a 20 s clip; the report has `msPerFrame` and `followedBy`.
- Right plate and centre (v0.123.0): the tripod bench is confirmed (right plate, ROM 32 cm for reps 2–4). 250 kg deadlift, tap on the small grey plate: the line goes to the
  biggest plate. Plate cut off or covered: warning and "est.". Dark clip. Tap, remove and drag on a picture. Lost plate. Fix plate size, new and saved.
- Hand-cut boxes (v0.122.0): same shape after closing and opening a screen; nothing jumps when typing or ticking a set; long workout scrolls smoothly;
  no empty strip on top of Home, workout, Settings, History; last button not behind the bar; keyboard in a workout; text at 150%.
- Theme (v0.121.0): every screen, dialog and sheet in Day and in Night: all text readable, status bar icons visible; Look changes at once; panels
  slide in on Settings; ドン on a logged set, bigger when heavier; both switches off; big phone font; a saved video looks the same as in v0.120.0.
- H1 (v0.104.1): does Record work without a marker, all the way to a result?
- H2 (v0.104.2): numbers match, but the path looked slightly different to Orest. Tap spot? Analyse one clip twice to compare.
- H3 (v0.104.3): do all main screens open, and does one video analysis work end to end?
- M1 + M2: the 250 kg clip is confirmed (v0.106.0: 0.27 / 0.39 m/s, ROM 58 cm). Not checked: a video from ~20° to the side, a tape
  measure, a fast light set (higher peak).
- M3 (v0.107.0): the 250 kg clip stays within 1% of that; a hand-held clip that said "Path only" now gives "est." numbers?
- M4 (v0.108.1): do the hints say the right way to turn the phone? Is a recording 1080p and 60 fps (report file)? Analysis time still OK?
- Lean correction (v0.109.0): a lift filmed ~10° sideways and one filmed level show about the same drift? If the lean doubles the drift,
  the direction is wrong (`PathCorrection`, `PhoneTilt`).
- M5 (v0.110.0): wording on the speed-based 1RM card (now needs 4 weights), "Where it slows" and the speed loss line in Details.
- P1 part 1 (v0.111.0): old data intact after the update; a saved workout starts with the same kg, reps and set types; backup keeps them.
- P1 part 2 (v0.112.0): template editor, kg from % / RPE / % of top set, "Max for %" on the About tab; back-offs follow the lifted top set.
- P2 (v0.113.0): old data intact; order kept after finishing; replace keeps planned reps; rest starts after the last of a superset; pair and note come back.
- P3 part 1 (v0.114.0): old data intact; make a program, copy a week, start, skip, back; only the program's workout moves it on; backup keeps the place.
- P3 part 2 (v0.115.0): kg goes up only after all reps at the planned kg (template and program); "Run again" starts from the plan's kg; the finished card stays closed.
- P4 (v0.116.0): read the 4 built-in programs, use one, edit a day: the library stays the same. Are the numbers right in real training?
- P5 (v0.117.0): export, open `sets.csv` in Google Sheets: columns line up, a known set has the right numbers, dots as decimals.
- Share fix (v0.117.2, `ShareCardCapture`): "Share card" and "Share recap" give a full picture (crash, then black before). Fine on an emulator.
- H4 (v0.104.4): rest timer, a new video saved, a saved one opened. Are the new path colours (red slow → green fast) clear?
- B4 weak-point card and kWh (v0.104.0): does the height match where the bar slows in the video?
- Video tracking on real lifts: ask the user how recent videos went before changing thresholds.
- Regression test never run: needs `22778.mp4` in `app/src/androidTest/assets/`, an ARM phone and
  `.\gradlew connectedGithubDebugAndroidTest` (results: `adb logcat -s VideoSetRegression`).
- Save and post (v0.120.0): 250 kg clip saved and played in the Gallery: same label, box, path and dot as the app, path on the plate from start to
  finish; a new and a saved (History) clip, one rep, hand-held, HDR, 4K; share to WhatsApp and Instagram; Cancel halfway. How long does it take?
- ROM message (v0.119.0): not shown on good videos. The wrong bench videos count as "usual" for that style until they are fixed or deleted.
- Video result (v0.118.0): path stays on the plate at the new video size and with the phone on its side; feet and floor visible; scrub bar,
  More, numbers box on the free side; turning the phone keeps the place.
- Camera fix (v0.117.3): the 250 kg clip and a hand-held clip give about the same numbers as before; no new "Path only"?
- Unit tests: all 391 passed on 2026-12-24 (v0.117.3). Since 2026-12-28 GitHub runs them after every push to `main` (Actions → Tests). Results: `docs/test_results.md`. The two of `PlateFinderTest` that failed were weak spots of the app, repaired in v0.168.1.

**Owed outside the app**
- Paddle: if the default payment link in the dashboard is still `.../SaiyanStrong2/checkout.html`, change it to `https://themammoth.github.io/ZUDON/checkout.html` (the old page is gone since 2026-12-26).
- Paddle key `saiyanstrong-reconcile` was due to expire on 2026-10-07. Not known if it was replaced; without it the
  daily subscription check fails.
- Coach summary is hidden until it's deployed: migration 0005, the `ANTHROPIC_API_KEY` secret, the `vbt-summary` function.
- Before the Play Store: `delete-account` deployed and switched on, a Play signing key, screenshots, an e-mail address in the privacy policy (see
  `docs/PLAY_STORE.md` and `docs/privacy_audit.md`).

**Ideas, not decided**
- Saved for later by the user: a short setup for all powerlifters; a coach view of an athlete's leverages.
- Weak points: the squat's "knees" accessories rarely show, because the hips nearly always win past the bottom.
  A mix with quad work would be a change to `assets/weak_point_rules.json`.
- Joint demand for sumo and bench needs a front view.

**Cleanup, ask first**
- The claude-flow (ruflo) toolkit was removed from `.claude/` on 2026-12-23 (backup: `.claude/claude-flow-backup.zip`).
  Its `cmd /c` hooks were the likely source of the empty junk files named after code fragments; if new ones
  still appear, delete them if they're empty and tell Orest.

## Release rules

- **Updates must never pile up on the phone.** Every release APK is ~67 MB and the in-app
  updater saves it to `cache/updates/`. Keep `UpdateInstaller.clearDownloadedUpdates()` called
  both before each download and in `ZudonApp.onCreate()`. If the updater, the APK file
  name or its folder ever changes, the cleanup must change with it (fixed in v0.89.1 after
  ~40 updates had piled up). Same rule for any other big file written to cache (share images,
  report zips, clips): delete it when it's no longer needed.
- The project now has two build flavors (`github`, `play`) — see "Play Store
  distribution" below for the full scheme. Everyday GitHub releases use the `github`
  flavor exclusively; nothing below changes for that channel except the task names.
- **Before every release run `.\scripts\check_release_apk.ps1`** on the APK that will be uploaded: package `com.zudon.app`, version, not debuggable, signed with the new key and not with the old one, and (through `check_apk_config.py`) that the
  Supabase url, the anon key and the Google client id aren't empty. It ends with an error = don't release, tell him. Never print the values.
- **No GitHub workflow may build or upload an APK.** It has no `local.properties`: the old `release.yml` replaced every release up to v0.133.0 with
  an APK without the three values, so sign-in and backup didn't work (removed in v0.134.0).
- Always build the APK locally, and always the **release build** (`.\gradlew assembleGithubRelease` → `app/build/outputs/apk/github/release/app-github-release.apk`), never the debug build: that one is slower,
  anybody with a cable can read its data, and Google sign-in doesn't work in it (another key). R8 is off (`isMinifyEnabled = false`) until it was tried on a phone.
- **The key** is in `%USERPROFILE%\zudon-keys`, made once by Orest with `scripts/make_signing_key.ps1` (`docs/new_key_steps.md`). Never run that script, never open, print or copy the password file, only pass its path; nothing of that folder in the
  repo, the chat or a log. Gradle signs `githubRelease` with it and stops when it isn't there. Never go around that stop: no unsigned APK, no debug key, no old key (`59ae14f6…28c7`, public). Lost key = no update ever again.
- Compare it with the last release (`aapt2 dump badging`): same package and SDK, no permission missing, no `application-debuggable`. If not: no release, tell him.
- Copy the checked APK to `C:\Users\User\SaiyanStrong-apks\ZUDON-<tag>.apk` and upload that, as the only APK of the release, with
  `gh release upload <tag> <file> --clobber` immediately after `gh release create`. Then check that the SHA-256 of the uploaded file is the same as
  that of the APK you checked. Never put an APK in the repo folder.
- Bump `versionCode` (+1) and `versionName` (= release tag without "v") in
  `app/build.gradle.kts` on every release so the in-app updater compares correctly.
  This single version stream is shared by both flavors — never give `play` its own
  versionCode sequence, or Play's own update mechanism and any future github/play
  parity checks will drift.

## Play Store

Two flavors from one codebase, same `applicationId` and the same versionCode/versionName stream:
`github` (self-updater; `REQUEST_INSTALL_PACKAGES` only via `app/src/github/AndroidManifest.xml`) and `play`
(no updater, `BuildConfig.DISTRIBUTION == "play"`). `playRelease` has an upload key of its own (`play-keystore.properties`, not made yet) and stops without it.
Full checklist before submitting: `docs/PLAY_STORE.md`.

---

# Behavioral guidelines

Behavioral guidelines to reduce common LLM coding mistakes. Merge with project-specific instructions as needed.

**Tradeoff:** These guidelines bias toward caution over speed. For trivial tasks, use judgment.

## 1. Think Before Coding

**Don't assume. Don't hide confusion. Surface tradeoffs.**

Before implementing:
- State your assumptions explicitly. If uncertain, ask.
- If multiple interpretations exist, present them - don't pick silently.
- If a simpler approach exists, say so. Push back when warranted.
- If something is unclear, stop. Name what's confusing. Ask.

## 2. Simplicity First

**Minimum code that solves the problem. Nothing speculative.**

- No features beyond what was asked.
- No abstractions for single-use code.
- No "flexibility" or "configurability" that wasn't requested.
- No error handling for impossible scenarios.
- If you write 200 lines and it could be 50, rewrite it.

Ask yourself: "Would a senior engineer say this is overcomplicated?" If yes, simplify.

## 3. Surgical Changes

**Touch only what you must. Clean up only your own mess.**

When editing existing code:
- Don't "improve" adjacent code, comments, or formatting.
- Don't refactor things that aren't broken.
- Match existing style, even if you'd do it differently.
- If you notice unrelated dead code, mention it - don't delete it.

When your changes create orphans:
- Remove imports/variables/functions that YOUR changes made unused.
- Don't remove pre-existing dead code unless asked.

The test: Every changed line should trace directly to the user's request.

## 4. Goal-Driven Execution

**Define success criteria. Loop until verified.**

Transform tasks into verifiable goals:
- "Add validation" → "Write tests for invalid inputs, then make them pass"
- "Fix the bug" → "Write a test that reproduces it, then make it pass"
- "Refactor X" → "Ensure tests pass before and after"

For multi-step tasks, state a brief plan:
```
1. [Step] → verify: [check]
2. [Step] → verify: [check]
3. [Step] → verify: [check]
```

Strong success criteria let you loop independently. Weak criteria ("make it work") require constant clarification.

---

**These guidelines are working if:** fewer unnecessary changes in diffs, fewer rewrites due to overcomplication, and clarifying questions come before implementation rather than after mistakes.
