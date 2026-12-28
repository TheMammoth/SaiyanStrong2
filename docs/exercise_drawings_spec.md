# Exercise drawings: every exercise gets its own picture

Made 2026-12-25, built in v0.136.0. 100 drawings for all 150 exercises, each with a start and a finish. Boards: `docs/manga/boards/exercises_*.png`.
Data: `docs/manga/exercise_drawings.json` → goes to `app/src/main/assets/exercise_drawings.json` (447 KB, compressed in the APK).

## 1. The file

- `width` 240, `height` 255: the same units as `HeroStrokes.kt` (x from -120, y from -250, the floor at 0, the bottom edge at 5).
- `exercises`: exercise id → name of its drawing.
- `drawings.<name>`: `main` ("start" or "finish" = the picture for small places), `start` and `finish` = a list of layers, from back to front.
- A layer: `tone` ("body" = lifter and weights, "machine" = benches, machines, cables), `path` (SVG path data for `PathParser`, filled), and sometimes
  `rings` and `dots` = `[x, y, radius]`, the lines on a plate.
- Since v0.162.0 there are four tones (`docs/muscles_spec.md`): "machine", "body", "helper" (a helping muscle, light red) and "muscle" (a main muscle, bright red), in this order. The last two lie on the body, without a line around them.

## 2. How a picture is drawn

For each layer, in order: 1. the path as a stroke, 6 units wide, round joins, in the outline colour, and filled with it; 2. the path filled in its own colour;
3. rings (stroke 2.4) and dots (filled) in the outline colour. So a line stays between an arm and the body. Never merge the layers.

Colours: body = `ink`, outline = `panel`, machine = `machine` (a grey of its own in `MangaColors`, from the boards: Day 9B948A, Night 8F877B; decided 2026-12-25). In `DarkDrawing` always the night colours. A machine must stay readable on both.

## 3. Where

- **Exercise page, About:** two panels next to each other in one cut box, speed lines behind each, a line of ink between them. Under them "Start" and "Finish",
  never on the picture. The name isn't repeated: it's already on top of the page. With text at 150% the pictures stay, one under the other if it's too narrow.
- **Everywhere an exercise has a picture today** (workout panel, exercise lists, templates, landing, today's program, the three best lifts on Home): one picture, `main`.
  History has no pictures yet: they come with prompt 7 of `docs/manga_ui_spec.md` (decided 2026-12-25).
- **Stays as it is:** the hero of the Power Level on Home, Settings, new stage, recap and the PR page (`Hero` with `HeroPose`), also for the plate tile.
- An exercise that isn't in the file: as today, `poseFor(exercise)`.
- Nothing moves. No content description on the picture: the name is next to it.

## 4. Code

- `ExerciseDrawingRepository`: reads the file once, off the main thread, and keeps it. Parsed paths are cached per drawing, not per frame.
- Until it's loaded (and if the file is broken) the panel keeps its size and shows only the speed lines. No jump, no crash.
- One composable for a picture, used everywhere. Lists must scroll smoothly: `drawWithCache`.
- The app doesn't draw on the main path what can't be seen.

**Tests:** every seeded exercise has a drawing · every name in `exercises` exists · every path can be parsed · an unknown id falls back.
**Phone check:** scroll the whole exercise list fast · 10 exercises of different kinds, page and workout · Day and Night · text at 150% · flight mode.

## 5. Which drawing goes with which exercise

- `squat`: Squat (Barbell), Smith Machine Squat, Pause Squat
- `box_squat`: Box Squat
- `front_squat`: Front Squat
- `goblet`: Goblet Squat
- `sumo_squat`: Sumo Squat
- `zercher`: Zercher Squat
- `split_squat`: Bulgarian Split Squat
- `lunge`: Walking Lunge, Reverse Lunge
- `step_up`: Step-Up
- `box_jump`: Box Jump
- `hack`: Hack Squat, Pendulum Squat
- `leg_press`: Leg Press, Single-Leg Press
- `leg_ext`: Leg Extension
- `seated_leg_curl`: Seated Leg Curl
- `lying_leg_curl`: Lying Leg Curl
- `calf`: Standing Calf Raise, Hack Machine Calf Raise, Donkey Calf Raise
- `seated_calf`: Seated Calf Raise
- `bridge`: Glute Bridge
- `hip_thrust`: Hip Thrust, Barbell Hip Thrust
- `abduction`: Hip Abduction Machine
- `sissy`: Sissy Squat
- `deadlift`: Deadlift (Barbell), Trap Bar Deadlift, Deficit Deadlift, Snatch-Grip Deadlift, Block Pull
- `rack_pull`: Rack Pull
- `sumo`: Sumo Deadlift (Barbell)
- `rdl`: Romanian Deadlift (Barbell), Stiff-Leg Deadlift, Jefferson Curl
- `good_morning`: Good Morning
- `sl_rdl`: Single-Leg Romanian Deadlift
- `swing`: Kettlebell Swing
- `pull_through`: Cable Pull-Through
- `back_ext`: Back Extension, Glute Ham Raise
- `nordic`: Nordic Hamstring Curl
- `clean`: Power Clean
- `snatch`: Snatch
- `clean_press`: Clean and Press
- `thruster`: Thruster
- `bench`: Bench Press (Barbell), Close-Grip Bench Press, Smith Machine Bench Press, Pin Press
- `db_bench`: Bench Press (Dumbbell)
- `incline_bench`: Incline Bench Press (Barbell)
- `incline_db`: Incline Bench Press (Dumbbell)
- `decline_bench`: Decline Bench Press (Barbell)
- `floor_press`: Floor Press
- `top_fly`: Dumbbell Fly
- `cable_fly`: Cable Chest Fly, Cable Crossover, Incline Cable Fly
- `pec_deck`: Pec Deck
- `rev_pec_deck`: Reverse Pec Deck
- `push_up`: Push-Up, Diamond Push-Up
- `dip`: Dips (Chest), Dips (Triceps)
- `ohp`: Overhead Press (Barbell), Push Press, Smith Machine Shoulder Press, Behind-the-Neck Press
- `db_ohp`: Overhead Press (Dumbbell), Arnold Press
- `landmine_press`: Landmine Press
- `lateral_raise`: Lateral Raise (Dumbbell)
- `cable_lateral`: Cable Lateral Raise
- `front_raise`: Front Raise (Dumbbell)
- `cable_front`: Cable Front Raise
- `upright_row`: Upright Row
- `cable_upright`: Upright Cable Row
- `pushdown`: Tricep Pushdown, Single-Arm Cable Pushdown, Rope Pushdown, V-Bar Pushdown
- `face_pull`: Face Pull, Rope Face Pull
- `rear_delt`: Rear Delt Fly
- `rev_cable_fly`: Reverse Cable Fly
- `skull`: Skull Crusher (Barbell)
- `oh_ext`: Overhead Tricep Extension
- `bar_oh_ext`: Barbell Overhead Tricep Extension
- `cable_oh_ext`: Cable Overhead Tricep Extension
- `kickback`: Tricep Kickback, Dumbbell Kickback
- `pullup`: Pull-Up
- `chinup`: Chin-Up
- `pulldown`: Lat Pulldown Wide, Lat Pulldown Close, Behind-the-Neck Pulldown
- `seated_row`: Seated Cable Row, Close-Grip Cable Row, Wide-Grip Seated Row
- `machine_row`: Machine Row
- `bent_row`: Pendlay Row (Barbell), T-Bar Row, Meadows Row
- `db_row`: Bent Over Row (Dumbbell)
- `one_arm_row`: One Arm Row (Dumbbell)
- `chest_row`: Chest-Supported Row, Incline Dumbbell Row
- `straight_pd`: Straight-Arm Pulldown, Cable Pullover
- `pullover`: Dumbbell Pullover
- `curl`: Curl (Barbell), Reverse Curl, EZ Bar Curl, Reverse Barbell Curl
- `db_curl`: Curl (Dumbbell), Hammer Curl, Zottman Curl, Cross-Body Hammer Curl
- `preacher`: Preacher Curl, Machine Curl, Machine Preacher Curl
- `incline_curl`: Incline Dumbbell Curl
- `cable_curl`: Cable Curl, Rope Hammer Curl
- `high_curl`: High Cable Curl
- `concentration`: Concentration Curl
- `spider`: Spider Curl
- `carry`: Farmer's Walk
- `shrug`: Barbell Shrug, Trap Bar Shrug
- `db_shrug`: Dumbbell Shrug
- `ab_wheel`: Ab Wheel Rollout
- `cable_crunch`: Cable Crunch
- `leg_raise`: Hanging Leg Raise
- `captain`: Captain's Chair Leg Raise
- `situp`: Decline Sit-Up, Decline Crunch
- `twist`: Russian Twist
- `dragon`: Dragon Flag
- `pallof`: Pallof Press
- `landmine_twist`: Landmine Twist
- `crunch`: Oblique Crunch
- `plank`: Weighted Plank
- `side_plank`: Weighted Side Plank
- `getup`: Turkish Get-Up
