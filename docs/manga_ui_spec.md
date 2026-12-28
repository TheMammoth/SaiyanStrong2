# Manga UI spec: post videos with the bar path, then a new look for the whole app

Status: accepted, all 6 defaults in section 3. Written 2026-12-24, against v0.117.3 (Room v25).

## 1. Why

- **Post a video:** the bar path is only drawn on the screen. "Share" gives a picture, never the video with the path in it.
- **The bottom of the video result is blocked:** up to five things are stacked over the video (label, speed-loss warning,
  two chips, colour legend, Details button), plus an 11-button column over the right side.
- **New look:** the app becomes a manga page: ink lines, white panels, one red, with a day and a night edition.

No change to: logging logic, analysis maths, Power Level maths, kJ, programs, the database, backups.

Pictures of every screen: `docs/manga/boards/*.png`. Fonts: `docs/manga/fonts/`. Hero drawings: `docs/manga/hero/*.svg`.

## 2. Rules for every prompt

- Prompts 1, 2a and 2 on branch `video-post`, merged to `main` before prompt 3. Prompts 3–9 on branch `manga`, both from `main`.
  Plan first and wait for Orest's OK. One prompt per session, `/clear` between.
- **No Room change** in this spec. New settings go in `UserPreferencesDataStore`.
- **The app's functions win over the boards.** Text and numbers on the boards are examples. If a board shows something the app
  doesn't have, leave it out and say so. Titles and short texts may be taken from the boards when they mean the same thing.
- **The boards show style, not positions.** Never copy x/y positions, fixed heights or example numbers from a picture.
  Lay everything out with Column / Row / FlowRow / LazyColumn from the real state.
- **Nothing gets lost.** The boards leave things out. Every button, number, label, dialog and state a screen has today
  must still be there after the restyle. In the plan, list what the screen has now and where each item goes.
- No ViewModel or use case changes for a restyle, except where this spec says so.
- No tests run (write unit tests for new pure functions, don't run them). Compile check only,
  `grep -r " lb" app/src` = nothing, no file over 500 lines.
- Numbers only through `WeightFormatter` / `WorkFormatter` / `formatSpeed`. Metric only.
- Commit, push, release (version +1), one entry in `docs/PROGRESS.md`, update "What's next", then a short phone checklist.

## 3. Defaults (change before prompt 1 if you disagree)

1. Look: follows the phone (day or night), with a switch in Settings: Day / Night / Like phone.
2. Hero: a plain silhouette, not customisable.
3. Stage names: Sketch, Ink, Tone, Impact, Red print, Full colour. Same thresholds as now.
4. App name stayed "SaiyanStrong" at first; it's ZUDON since v0.149.0. The package name never changes.
5. Posted videos have no app watermark and no sound.
6. Japanese sound words are decoration only. Every message is in plain English.

## 4. Everything is dynamic (the most important section)

Every screen is drawn from its `UiState`. When the state changes, only the parts that show it redraw. Tested on 5 boards
with the same components and different data: `data_*.png`.

### 4.1 Layout rules

| Case | Rule |
|---|---|
| Panel height | Always from its content. Never a fixed height for a panel with text. |
| Slanted edge | A fixed 10 dp drop on the top edge, whatever the height. The content starts below the slant. Sides, inputs and text stay straight. |
| Long names | Wrap between words, up to 5 lines on the exercise you're doing and 2 lines in lists, then "…". Never break a word: shrink the title until its longest word fits. |
| Big numbers | One line, never "…". Shrink in 1 sp steps until it fits, minimum 14 sp. Unit in a smaller size next to it. |
| Numbers that change while you look | Timers, inputs, live percent: Potta One with `fontFeatureSettings = "tnum"`, so they don't jump. All other numbers without tnum: it leaves gaps around the 1 ("1 2,480"). |
| Several tiles in a row | Same height (`IntrinsicSize.Min` + `fillMaxHeight`), as tall as the tallest. |
| Chips | `FlowRow`, they wrap to a new line. |
| Many items | `LazyColumn`, with stable keys. 1 set or 30 sets, 1 exercise or 15. |
| Narrow phone (< 340 dp) or font scale > 1.3 | Set row: "last time" moves under the inputs. Rest bar: buttons under the time. Tiles: 1 per row at > 1.6. Exercise panel: title box over the full width, no drawing. |
| No data | Every panel has an empty state: "—" for a number, one sentence that says what to do for a list. |
| Loading | Panel outline with "…". Never a 0 that later jumps. |
| Text on art | Only on a flat ink, white or red box. Never straight on dots, lines or a photo. |

`BasicText` auto-size isn't in our Compose version (1.7): write a small `FitText` with `rememberTextMeasurer`.

### 4.2 What you put in, what you see

| Input | What redraws |
|---|---|
| Type kg or reps | Red border and cursor on that cell, − / + buttons under the row. The typed text is shown as it is. |
| Tick a set | Row turns solid ink, kJ appears, header total updates, rest bar starts, sound word for under 1 s. |
| Tick a set that is a PR | Same, plus the burst (section 7). |
| Add, delete, undo, reorder, replace | The row or panel slides in or out, the others move. |
| Pair a superset | The two panels sit in one frame with "Superset". |
| RPE, set type, lift style, failure, note | The chip or line changes on the spot. Set number shows W / D / F. |
| Change set 1 of "% of top set" | The planned kg of the rows you haven't touched change. |
| Finish a workout | Session page: one panel per exercise, as many as there are. PR panels are red. |
| Power Level or stage changes | Number, bar, stage name and the hero's drawing style. |
| Scrub or change speed in a video | Path, dot and numbers follow the frame. |
| Change the look in Settings | The whole app at once, no restart. |

### 4.3 What is not dynamic

The drawings are a fixed set (`docs/manga/hero/`): `squat`, `bench`, `deadlift`, `ohp`, plus `press` (bar locked out) for Home and general use.
A pure function `poseFor(exercise)` picks one: SQUAT → squat · HINGE → deadlift · PUSH with chest as the first muscle → bench ·
PUSH with shoulders first → ohp · everything else (rows, curls, pushdowns) → a plate, drawn in the same style. So a new or own exercise always gets something.
The lift's own drawing is used in: the exercise panel in a workout, the exercise page, the finished workout, the PR page, history and today's program
(the day's first exercise). Boards: `lift_panels_day.png`, `lift_panels_night.png`, `pr_squat.png`, `pr_bench.png`, `pr_overhead_press.png`.

## 5. The parts (board: `parts_day.png`, `parts_night.png`)

### 5.1 Colours

| Token | Day | Night | Use |
|---|---|---|---|
| paper | F6F2E9 | 0B0A09 | screen background |
| panel | FFFFFF | 1A1816 | panels, inputs, sheets |
| ink | 111111 | F6F2E9 | lines, text, selected and logged things |
| onInk | FFFFFF | 1A1816 | text on ink |
| red | D8001F | E8142F | the main button, the tick of a logged set, PR, a switch that is on |
| redText | D8001F | FF2C44 | red lines, icons, text |
| onRed | FFFFFF | FFFFFF | text on red |
| muted | 55514A | C9C2B4 | second text |

All pairs above have a contrast of at least 4.5:1. Don't lower the alpha of text.

**One red button per screen.** Delete is never a red button: dashed ink border, red cross, ink text, and it asks first.
Warnings: ink box with a "!" icon and words, never colour alone.

The speed colours of the bar path (red slow → green fast, `SpeedRamp`) stay as they are, as their own fixed tokens.

### 5.2 Type

Potta One (`potta_one.ttf`, since v0.161.0) for titles, numbers and sound words; Dela Gothic One only for the letters ZUDON in the opening of a recap. Zen Kaku Gothic New 500 / 700 / 900 for text.
The files are already cut down to Latin + katakana (about 50–60 KB each) and cover ë and ç. Android falls back to its own
font for other letters. Copy both licences to `docs/`.

Big number 56, Screen title 30, Panel title 20, Number 20 (Potta). Label 16 (900), Text 15 (700), Small 14 (700). Nothing under 14 sp.
Titles of screens and main buttons in capitals, everything else in sentence case.

### 5.3 Pieces (in `presentation/components/`)

`MangaPanel` (3–4 dp ink line, slant left or right, optional halftone strip), `MangaButton` (red, 4 dp line, 5 dp hard shadow that
closes when pressed), second button, dashed "add" button, delete button, icon button (48 dp), chip, segmented choice, switch, input,
stat tile, `FitText`, `Burst`, `SpeechBubble`, `SoundWord`, `Halftone`, `SpeedLines`, `Hero`.

- **Hand-cut boxes** (since v0.163.0, `docs/calm_boxes_spec.md`; the look: `docs/calm_boxes/preview.html`). No panel, button, chip or input is a perfect rectangle: it's cut with a ruler, so it has
  four straight sides, but it's crooked, and every line gets thicker or thinner from its start to its end. No bends, no waves, no rounded corners. All numbers are in `InkSizes`. Rules:
  - Corner offset, always inwards: up to 7 dp for boxes wider than 200 dp, 5 dp from 90 to 200 dp, 3.5 dp below that, never more than 1/6 of the short side. One corner has 80 to 100% of it, the one across
    from it 30 to 65%, the other two 5 to 30%. Offsets are in dp, not a share of the size, so a panel that grows with its text keeps its corners.
  - Line: the thin end 0.55 to 0.8 times the normal line, the thick end 1.35 to 1.7 times. Top and bottom go one way, left and right the other. The inner corners are sharp.
  - Nothing outside the bounds except the brush. Corner and line together at most 12 dp inside (small boxes: 30% of the short side); the corners give way, not the line.
  - Brush: WET (wider than 140 and higher than 38 dp) has at one corner five hairs, three dry lines and two dots; LITTLE (smaller) three short hairs;
    CLEAN has none: everything somebody reads or types in during a set, everything over a video, dashed boxes, boxes lower than 34 dp or in the colour of their own line; SPILLED only for the poster of a new PR and the page of a new level, with three hairs at a second corner. No drips, no splashes.
  - Hairs go at most 11 dp past the corner (LITTLE 4.5, the second corner 6), and never further than the gap to the next text, number or button (`InkRoom`).
  - The shape comes from a fixed seed (the box's key or text), so it's the same every time you open the screen and never jumps while you type, scroll or tick a set. Boxes next to each other differ. The ink never moves.
  - The hard shadow has the same shape as its button. Dashed boxes have the same four corners and one even line.
  - Text and icons stay straight. Content is inset enough that it never touches the line. The tap area stays the full rectangle.
  - Not cut: the video and the numbers box in it, bottom bar, rest bar, progress bars, charts, inside lines between rows, the 12 week boxes.
- **Selected** is always solid ink (tab, chip, segment, row). **Focus** is a red outline (the cell you type in). Red fill is only for the main button,
  a logged tick, today's day, a PR and a switch that is on.
- **Switch:** on = filled red, a white block on the right with a ✓. Off = no fill, a thin grey line, a small grey block on the left, no ✓. Can't be used now = the same, paler.
  Always readable without colours.
- **Back** is an arrow to the left. The chevron down is only for minimising a running workout and for opening a closed row.
- **Bottom bar:** black in both editions. The open tab has white bold text and a red line on top. Labels 14 sp.
- **Always dark, in both editions:** bottom bar, rest bar, small drawing tiles, the "Scan a lift" drawing. In the night edition nothing big and bright
  may appear except logged sets.
- **Can't use it yet:** muted line and text, no fill, no shadow.
- **Exercise panel** (`lift_panels_*.png`): drawing band on top with a flat title box on the left, 3-dot button on the right, ink line, then the sets.
- **Closed row:** small drawing tile, name, one line of facts, chevron. Used for the exercises you're not doing, sets after a workout, repeat last workout.
- **Sheets, menus, questions, undo, errors, empty lists:** `sheets_day.png`, `sheets_night.png`. An error says what happened and gives the next step as a button.
- **Burst** only for a PR, the Power Level and the rest timer's end. **Bubble** only for a tip or good news.
- `Hero(pose, stage)`: 5 poses (4.3). Draw the strokes of the SVGs in Canvas, first wide in the outline colour, then normal in the fill colour.
- Art is drawn with `drawWithCache` and a fixed seed, so it isn't recalculated and doesn't flicker. Art has no content description.
- Touch targets at least 48 dp.

### 5.4 How the old code moves over

About 70 files use the old colour names, so keep the names in prompt 3 and change what they return:
`val Void: Color @Composable @ReadOnlyComposable get() = LocalManga.current.paper`, and so on.

`Void`, `MatteBlack` → paper · `Armor`, `ArmorRaised`, `SaiyanGray` → panel · `TextHigh` → ink · `TextMuted` → muted ·
`Hairline` → ink · `GiOrange` → red · `KiGold`, `NeonGreen`, `PowerAmber`, `ScouterGreen`, `TelemetryGreen`, `LocalSaiyanAccent` → ink ·
`Danger`, `DangerRed` → redText.

Watch out for:
- **Text on a coloured surface.** `Void` was used as "dark text on the accent". On red it must be onRed, on ink onInk.
- **Code that isn't composable** (Canvas lambdas, `SpeedRamp`, `RepCardGenerator`, `ShareCard`, top-level values): read the colour
  before the lambda, or use the fixed palettes `MangaDay` / `MangaNight` / `VideoColors`.
- **The video, trim, analysis, result and Duo screens are always night**, whatever the setting.
- Status bar and navigation bar icons must be dark in the day edition. The window background (start of the app) follows the edition too.
- Old names are removed in prompt 9, once no screen uses them.

## 6. Movement

- Screen opens: panels slide in 24 dp, 40 ms apart, 250 ms in total. Only the first time, not when coming back or scrolling.
- Sound word on a logged set: 500 ms, over the row, never takes a tap and never moves the layout. Heavier than last time = bigger.
  ドン set logged, バン new stage, ズン workout finished. PR: ズン squat, グン bench, ガン deadlift and other lifts, ドン overhead press.
- Rest timer: no movement except the number. Existing sounds and vibration stay.
- Settings: "Moving panels" and "Sound words on screen", both on by default.
  If the phone's animation scale is 0, everything appears at once.

## 7. Prompts

### Prompt 1: clear the bottom of the video result

Board: `video_result.png`. Files: `VideoResultScreen.kt`, `SetResultPlayer.kt`. Use the current theme; it's restyled later.

- `Column`: the video takes all the space that's left (`weight(1f)`), **the controls sit under it, not on it**. The controls are at most
  150 dp tall plus the navigation bar.
- Row 1: one frame back (hold repeats), play / pause, one frame forward, a scrub bar over the trimmed part with the reps marked, speed.
- Row 2, with words under the icons: **Details** (main), **Post** (until prompt 2 it shares the rep card as Share does now),
  **Save** (saving / hidden when already saved), **Compare** (Duo), **More**.
- More: rep card, trim, show / hide numbers, path colour, report a problem, delete (still asks first). Everything from the old
  right-hand column is somewhere.
- Over the video, only at the top: close, label (one line), PR, and the numbers box. Put the numbers box on the side where the bar path isn't.
- The speed-loss warning is a line between the video and the controls, with OK. The two speed chips and the colour legend move into the
  numbers box or Details.
- A landscape video, or the phone in landscape: the video still isn't covered; the controls may go to the side.
- Check that the path still sits on the plate after the video area changed size, also after More / Details opens and closes.

**Phone check:** the feet and the bar on the floor are visible · scrub, frame step, speed · Details, Save, Compare and all items in More ·
a landscape video · a video with a speed-loss warning · "Path only" video.

### Prompt 2a: the right plate, and a way to correct it

**What went wrong (Orest's 250 kg clip, v0.118.0):** ROM 90 cm, 0.40 / 0.60 m/s. The same clip gave 58 cm, 0.27 / 0.39 m/s before. All three are about
1.5 times too big, so the tracking is fine and the **scale** is wrong: the grey 10 kg plate in front (about 216 px wide on the screenshot) was used as the 45 cm plate
(about 340 px). With the outer plate the same path gives about 56 cm.
Why: the tap was on the hole above the hub. Its distance to the outer plate's centre was about 0.29 of the radius, and `MAX_CENTRE_OFFSET_FRACTION` is 0.15, so the outer plate was
thrown away. On a stack of plates seen a little from above, the centres of the front and back plates also don't line up.
The same detection steps, run on the screenshot, do find the outer plate (radius 175 of 992 px) for this tap when up to 0.5 is allowed.

- **Picking:** among circles that contain the tap, take the largest whose centre is within 0.45 of its radius. A plate standing next to the tapped one must not win:
  the tap has to be inside it. Nothing found = the default circle, and the confirm screen says "I couldn't find the plate. Drag the line onto the outside edge."
- **Warn on the confirm screen** when a bigger found circle contains the chosen one: "There's a bigger plate behind this one." with a "Use the bigger one" button. Never switch by itself.
- **Check the result:** compare ROM with what's known for this lift: tape, else body measurements, else the median of at least 3 earlier videos. More than 25% off:
  a line under the video "90 cm is far from your usual 58 cm. Is the line on the biggest plate?" with "Fix plate size". The numbers stay visible, marked "est.".
  Pure function with unit tests. Nothing known = no message.
- **Fix plate size** (in More, for new and saved results): the confirm frame with the current outline and plate size. "Done" works everything out again from the
  track that's already there, without tracking again, and updates the saved analysis (numbers, reps, scale). Because kJ uses the ROM of the videos, it corrects itself too.
- The tracked point stays where the user tapped. The hint for the tap says "Tap the middle of the bar end".
- **Numbers box and label:** keep them 8 dp inside the picture, not inside the screen. On a narrower video they now start in the black border, so the text looks cut off.

**Phone check:** open the saved 250 kg result, Fix plate size, pick the outer plate: about 56 to 58 cm, 0.27 / 0.39 m/s · the same clip again with the tap on the hole: outer plate chosen ·
a clip with one plate only · a second plate leaning in the background isn't chosen.

### Prompt 2: save and post the video with the overlay in it

Board: `post_video.png`. **The saved video looks the same as the result screen while it plays, without the buttons:** the clip, the label on top
("Deadlift (Barbell) · Set 1/1 · Top set · 250 kg × 1"), PR, the numbers box with speed and height changing live and average, peak and ROM after the rep, the coloured path that
grows with the bar, the thin lowering line and the dot. This is what Orest means by "export with the analysis overlay".

New: `util/barpath/PathVideoExporter.kt`, a `PostVideoSheet.kt`, and the export state next to `BarPathResultSharing`.
Add `media3-transformer` and `media3-effect` with the **same version** as the Media3 we have (1.4.1).

- **"Post" opens the sheet.** It no longer shares the picture; the rep card stays in More.
- **Sheet:** a preview that plays, "Save to my phone" (main button), "Share", and three choices: whole clip / this rep (hidden with 1 rep), numbers box on / off, label on / off.
  First time: whole clip, everything on. The choices are remembered. One tap on "Save to my phone" is enough.
- **Export:** Media3 `Transformer` + `OverlayEffect` with a `CanvasOverlay`. For each frame it draws `overlaySegments(...)`, the speed colours, the dot, the label and
  `readoutAt(...)`. **One shared drawing function for the player and the export**, so they can't differ; it takes a canvas, the picture's size and the time.
  All sizes are a share of the picture's width, so it looks the same at 720, 1080 and on the phone. Add a thin dark line under the path so it's readable on light clothes.
- **Same honesty as the player:** RED = path in one colour, no numbers. AMBER = "est." in the box.
- **Time:** the overlay needs original-video ms (`timeOffsetMs` for saved clips, the trim start for new ones). Check in the first
  version whether `presentationTimeUs` starts at 0 after clipping; a wrong offset puts the path ahead of or behind the bar.
- **Position:** check the canvas size with a portrait phone clip (they are stored sideways with a rotation flag).
- **Size:** at most 1080 on the short side, H.264, MP4, no sound in this version. HDR clips are changed to SDR. This rep = 0.5 s before lift-off to 0.5 s after the end.
- **Progress** in % with Cancel. Leaving the screen cancels it. If it fails: a sentence and "Try again", and the analysis is untouched. Keep the screen on.
- **Save to my phone:** MediaStore, `Movies/ZUDON`, so it's in the Gallery. No permission needed from Android 10. On Android 8–9 hide the button, share works.
  Then "Saved to your gallery" with "Open".
- **Share:** write to `cache/shares/`, delete the previous exported video first, then `shareFile(file, "video/mp4", …)`.
- Nothing is uploaded by the app.
- Unit tests (not run): media time → original time for a new and a saved clip, rep range clamped to the trim, scaling to 1080.

**Phone check:** the 250 kg clip: save it, play it in the Gallery next to the app: same label, box, path and dot · the path is on the plate from start to finish ·
one rep and the whole clip · a saved analysis from History · a hand-held clip · share to WhatsApp and Instagram · cancel halfway.

### Prompt 3: theme and parts

Sections 5 and 6. Boards: `parts_*.png`, `sheets_*.png`, `lift_panels_*.png`, `settings.png` (only the Look part now, the rest in prompt 9).

- `Color.kt`, `Type.kt`, `Shapes.kt`, `SaiyanTheme.kt`: day and night, `LocalManga`, old names redirected (5.4), fonts in `res/font`.
- Rebuild the inside of `SaiyanKit` (`ScreenHeader`, `SectionTitle`, `ArmorCard`, `SecondaryButton`, `StatTile`, `SaiyanChip`), `SaiyanButton`,
  `ArmorTextField`, `SetInputCell`, `ConfirmDialog`, the sheets and `SaiyanBottomBar`. **Same function names and parameters**, so all screens change at once.
- New pieces from 5.3 with a `@Preview` in both editions, and previews with a long name, a big number, empty, and font scale 1.5.
- Settings: Look (Day / Night / Like phone), Moving panels, Sound words on screen.
- Stage names: only the `label` of `SaiyanStage` changes, never the enum names (backups and milestones use them). Also change the texts in
  `assets/recaps/milestones.json`, onboarding, recaps, share card and the Power Level sheet. `grep -ri "saiyan" app/src/main` and list what's left.
- After this prompt every screen must be readable in both editions, even if it isn't nice yet.

**Phone check:** open every screen in day and in night · nothing white on white or black on black · status bar icons visible · dialogs and sheets · keyboard and inputs.

### Prompt 3b: hand-cut boxes, and three small fixes

Section 5.3 "Hand-cut boxes". Boards: `parts_day.png`, `parts_night.png`, `sheets_day.png`, `settings.png`, `workout_day.png`. Only the shapes of the parts change: screens keep their layout until their own prompt.

- One place for the shape: a pure function (size, density, seed → outer and inner corners) with unit tests (corners inside the box, same seed = same shape, small boxes stay readable),
  and one modifier that draws shadow, line and fill and clips the content. `SlantShape` becomes a case of it: the slanted top stays, the other corners are cut.
- Use it in `MangaPanel`, `ShadowButton` and every other piece of 5.3, and in the places that still draw their own `border(...)` or `RoundedCornerShape`
  (about 30 files). List those that you leave for their own prompt.
- Draw with `drawWithCache`. Scrolling a long workout must stay smooth.
- **Fix 1, empty strip under the status bar:** `NavGraph` pads its content with the Scaffold's insets but doesn't consume them, so every screen with its own `Scaffold` adds them again
  (Home, workout, Settings, History and more). Add `consumeWindowInsets(innerPadding)` after that padding and check top, bottom and keyboard on screens with and without their own `Scaffold`.
- **Fix 2, Settings:** a long value ("Update API") squeezes its label to one letter per line. The label gets at least 40% of the row, the value wraps.
- **Fix 3, chips with text only** ("Gym", "+ RPE" in the workout) have no box yet: use the chip from 5.3.

**Phone check:** open and close a screen twice, the boxes look the same both times · type a number, tick a set: nothing jumps · no empty strip on top of Home, workout and Settings ·
the last button of each screen isn't behind the bar · keyboard open in a workout · text at 150%.

### Prompt 4: Home, first day, new stage

Boards: `home_day.png`, `home_night.png` (the whole screen, top to bottom), `data_home_*.png`, `new_stage.png`, `stages.png`.

- Power Level panel: hero + burst + number, stage name, progress bar, "x to Ink". Tap still opens the Power Level sheet.
- The hero's drawing changes with the stage: grey construction lines → ink outline → dots → speed lines → red background → full colour (blue, yellow and orange, as in `stages.png`, so it differs from Red print; `data_home_top_stage.png` is wrong here).
  On Home, Sketch and Ink keep the black speed lines, the burst and the sound word around the hero; only the figure is grey lines or outline.
- Keep: update banner with progress, today's program card, streak / week / DOTS, bodyweight, recaps, best estimated 1RMs, 12 weeks, version line, video quota.
- With an active program the red button is the program's day, and "Start another workout" is a second button. Without one, red = "Start workout".
- The last 12 weeks are boxes with the number of workouts in them, not only a colour. This week has a red line under it.
- The bubble's text comes from the data: power left to the next stage, or the top stage. If there's nothing to say, no bubble.
- First day (no workouts): "The first lift" on the sketch, start, two built-in programs and "See all programs". No power number yet.
- New stage: one page with the old and the new drawing and "Continue". Only the hero's drawing changes with the stage, not the rest of the app. Shown once, after the workout that reached it, never in the middle of a workout. Remember the last stage shown; on the first start of this
  version store the current stage without showing anything.
- Onboarding in the same style.

**Phone check:** your real Home · a fresh install or cleared app on another device or emulator · no program / program active · text at 150%.

### Prompt 5: the workout

Boards: `workout_tab.png`, `workout_day.png`, `workout_night.png`, `lift_panels_*.png`, `sheets_*.png`, `data_difficult.png`, `data_empty.png`, `data_small_phone_text_150.png`.

- Workout tab, active workout, set rows, exercise picker, rest bar, RPE sheet, set type menu, note, superset, undo bar.
- Exercise panel: the lift's drawing on the right, never behind text; name, target and last time in a flat box on the left that grows with the text.
  With 4 or more exercises, only the one you're doing is open; the others are closed rows. Tap a row to open it; more than one may be open.
  An exercise with a set being typed never closes by itself. With 1 to 3 exercises all are open.
- Superset: a thick ink line on the left joins its exercises, with "Superset" and "Rest after both" on top.
- Set row: number, last time, kg, reps, tick (48 dp). Chips and kJ under it. Kept: tap last time to copy, swipe to delete + Undo, − / + buttons, suggestion,
  target, thumbnail, lift style, failure.
- Second values stay visible: a grey "kg" in an empty cell, the suggestion under "last time".
- Rest bar at the bottom, over the keyboard only when nothing is being typed.
- Bug to fix: the header still says "Add an exercise to begin" after an exercise is added.
- Typing must stay as fast as now: one row redraws, not the whole list.

**Phone check:** a full real workout in the gym, in the night edition · one-handed · superset · a long exercise name · leave the app and come back.

### Prompt 6: templates and programs

Boards: `template_editor.png`, `program.png`, `workout_tab.png`, `data_home_first_day.png`. Template editor, set target sheet, programs, program editor, built-in library, today card, finished card.
A program looks like a contents page: weeks are chapters, days are boxes (done = ink, today = red, later = empty). "Start", "Back" and "Skip" on the today panel; edit and delete behind the 3 dots. 1 to 7 days a week and 1 to 52 weeks must fit.

### Prompt 7: finished workout, PR, history, exercises

Boards: `session_complete.png`, `pr_splash.png` (deadlift), `pr_squat.png`, `pr_bench.png`, `pr_overhead_press.png`, `history.png`, `exercises.png`, `exercise_detail.png`.

- Finished workout: one panel per exercise, any number, in 1 or 2 columns; every set can still be edited
  (closed rows under the art). PR panels are red. "Next chapter" only shows when a program is active. Kept: name, save as template, share, delete, work, hard sets,
  power, the body measurements card.
- PR page: only after finishing (never during a workout), once per workout. With several PRs: the biggest first, the others listed under it.
- History: months are volumes, workouts are chapters. The Recaps button, swipe to delete, video icons and PR counts stay. Chapter number = position in time, so it's right after a delete.
- Exercise list: small drawing, name, muscles, times done and last time; sections, search, A–Z and filters stay.
- Exercise detail (4 tabs, style filter, 3 months / 1 year / all), charts in ink with one red line, ROM and style cards, speed-based 1RM, weak point.
- Share card and share recap in the new look, always the day edition, any number of exercises.

### Prompt 8: video flow in the new look

Boards, in order: `video_trim.png`, `video_plate.png`, `video_analysing.png`, `video_result.png`, `video_details.png`, `post_video.png`. Record, trim, plate check, analysis, result, details, post sheet, Duo, rep card. Always night.
Colours of the exported video stay as in prompt 2.

- Trim: the kept part is bright with red handles (at least 44 dp to grab), the rest is dimmed.
- Plate check: the outline is red with white dots and a dark edge, so it's visible on any plate. Other plates found stay dashed. The filming tip for imported videos stays.
- Details: the speed colours stay on the video; the charts are ink with a red star at the sticking point, always with the words next to it. Confidence chip with
  its sheet, tilt and lean lines, coach summary, drift direction, speed loss limit and path colour all stay. Confidence is a word and an icon, never only a colour.

### Prompt 9: the rest, and cleaning up

Boards: `settings.png`, `recap.png`. Settings, body measurements, ROM list, week, recaps, body mechanics, coach screens, crash screen, notifications' icon colour.
Then: remove the old colour names, Bangers and Chakra Petch, unused parts; update the Theme section and rule 3 in `CLAUDE.md`; go through every screen with font scale 1.5
in both editions. App icon: only if Orest asks.

## 8. Not in this spec

A new app name and icon, a customisable hero, a drawing for every exercise, a monthly comic as PDF, music or slow motion in the posted video, posting directly to Instagram, Room changes.

## 9. Known risks

- Prompt 2 depends on the phone's video encoder. If export fails on one phone, note the model and the error text.
- The name "Power Level" stays in this spec. The app's old name was a trademark risk for the Play Store; it's ZUDON since v0.149.0.
