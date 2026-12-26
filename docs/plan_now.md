# Plan: film now, analyse later (G7, v0.147.0)

**Accepted by Orest on 2026-12-26: 1A, 2A, 3A, 4A, 5A, 6B, 7 yes.**

- 1: "Later" is red after STOP.
- 2: The line on Home opens a list where you can also delete. With one video it opens at once.
- 3: "Next video, 2 left" after Save, only when you came from Home.
- 4: The question about videos older than 14 days is only in the list on Home.
- 5: One clip per set. Filming again asks before it replaces the first one.
- 6: "Without a set" videos don't count for the 5 free ones a month.
- 7: One check of the database change on the computer before the release, also with workouts, sets and analyses in the old database. If it fails: no release.
- Only the one place that may delete a clip does it. Never because its set is deleted or replaced in the database.
- Not touched: tracking, calculations, rest timer, bell, GO!, number pad.

Branch `manga`. Database 25 → 26. "Clip" = a video you filmed and haven't analysed yet.

## 1. What you see and tap

**After STOP** (a set of the running workout)
1. The set is ticked and the rest starts at the moment of STOP, as now.
2. New page: "Set 3 is filmed", the length and the MB, the rest time on top, and three choices:
   - **Later**: back to the workout at once.
   - **Analyse now**: trim, plate, result, as today.
   - **Throw away**: small, and it asks first. The set stays ticked.
3. The phone's Back does the same as Later, so a wrong tap never loses a clip.

**In the workout**
- The set has a chip "▶ Analyse". The closed row says "Video to analyse".
- A tap on the chip opens trim, plate, result. After Save the chip is gone and the small picture is there, as now.
- Stop halfway: Back asks nothing, the clip and the chip stay. Your trim is remembered, the plate tap isn't.
- Film a set again that already has a clip: it asks "Replace the video of set 3?" before the camera opens. The old clip goes only when the new one is there.
- A set with an analysed video that you film again: the old analysis stays until the new one is saved.

**After Finish**
- The finished workout opens as now. Sets with a clip have the same chip in their open lift, and one line on top says "2 videos to analyse".
- Finish doesn't ask about these clips: nothing gets lost.

**In History**
- The card says "2 to analyse" next to the video icon. Open the workout, open the lift, tap the chip.

**On Home**
- One line: "3 videos to analyse, 420 MB". It's not there when there are none. Clips of a workout that still runs don't count yet.
- A tap opens a list: exercise, kg × reps, date, MB, and a delete button that asks. A tap on one opens it. After Save: "Next video, 2 left".

Videos from Home, from an exercise page and from the gallery work as today, without "Later".

## 2. The database, 25 → 26

- **One new, empty table: `pending_clips`.** Each row has: the set, the exercise, the time of the set, the name of the file, when it was filmed, the trim, and when to ask you again.
- **No existing table is touched.** Nothing is copied, changed or deleted, so your workouts, videos and numbers stay as they are.
- **If the update stops halfway** (battery empty, app closed): Android does the change completely or not at all. The database is then still 25, and the next start does it again.
- **What can go wrong:** if the new table isn't exactly what the app expects, the app stops at every start. Your data is still there, but you'd need a fixed version. So I compare the table with the exported `26.json` before the release.
- You can't go back to an older version afterwards. Make a backup in Settings before you install it.
- A workout that is running during the update opens as normal: the new field in its file has a default.

## 3. What is saved with the clip

The clip is the **whole recording, exactly as filmed**, not made smaller. A small file next to it has:

| Saved | Why |
|---|---|
| How the phone was held, during the whole video, and the start time of the video | The lean correction needs it |
| Lens, size and frames per second | For the report |
| Plate size and "You face left/right" as they were | So a later change in between doesn't count |
| Time of filming, exercise, kg × reps | To find the set again if something goes wrong |

I found three things that would make "later" different from "now". I fix them:
- **The date.** Today a result gets the date of saving. A Friday video analysed on Sunday would count for Sunday in charts and recaps. It will get the time of filming.
- **"vs last time"** and the check of your usual range of motion would also look at newer videos. They will only look at videos from before this one.
- **A full phone.** Today the numbers are saved even if the video can't be. For a clip: not enough space means nothing is saved, the clip stays, and the app says so.

The numbers can still differ when you tap or trim differently, when you changed the kg, or when a newer app version measures better. That's the same as analysing one video twice.

## 4. What happens with a clip when...

| You... | The clip |
|---|---|
| Throw away the workout | Goes too. The question says it: "4 sets and 2 videos, 1 not analysed yet" |
| Delete the set in the workout | It asks first, because of the clip. Then the Undo bar as now. The clip goes when that bar is gone |
| Tap Undo | Comes back with the set |
| Untick the set | Stays with the row and is there again when you tick it, like an analysed video now. The question says so |
| Finish while that row isn't ticked | Finish asks, as it does now for an analysed video. "Go back" keeps it, "Finish" deletes the set and the clip |
| Change kg or reps, in the workout or later | Stays. The analysis uses the kg and reps the set has at that moment |
| Change the exercise | The clip goes with the set. In a workout "Replace" isn't there for an exercise with a clip, as now with a video |
| Delete a set or a workout in History | Goes too, and the question says how many videos |
| Restore a backup | Stays on the phone. It finds its set again by exercise and time. Is that set not in the backup? Then it's in the list on Home as "Without a set", and analysing it makes a "Video analysis" workout with the day of filming |

Clips are **not in the cloud backup**. On a new phone they are simply not there: no chip, no error.

## 5. When something goes wrong

| What | What happens |
|---|---|
| Little space before filming | The camera page says "Only 600 MB free, about 5 minutes of video". You can still film |
| Phone full while filming | As today: the recording stops, "not enough storage", the set isn't ticked. Your workout is safe |
| Phone full at "Later" | Keeping the clip only moves it, that takes no extra space. If even the small file doesn't fit, you stay on the page and it says why. Nothing is deleted |
| App closed **while filming** | That video is lost, as today: a video without its end can't be opened. The set isn't ticked |
| App closed **on the page with the choices** | The clip is safe: it's moved and written in the workout file before you see the page. It has its chip |
| App closed during Later or Finish | The set and the clip go into the database together, or not at all. Then the workout is still there to finish |
| App closed during the analysis | The clip is still there, you start again |
| The clip's owner can't be found (for example a broken workout file) | It's in the list on Home as "Without a set". It's not deleted |
| The file is gone | No chip and not counted on Home. If it goes while you look: "This video isn't on the phone any more". The set stays |

## 6. Space

- About 2 MB per second. A set of 20 seconds is 40 MB, ten sets are 400 MB.
- **A clip is deleted only:** after its analysis is saved together with the trimmed video, or after you said yes to a question.
- **After 14 days** the list on Home asks: "2 videos are older than 14 days (80 MB). Delete them?" With "Keep them" it asks again 14 days later. Nothing goes by itself.
- The clips are in a folder of the app that Android's own backup skips and that "Clear cache" doesn't touch. "Clear data" or removing the app deletes them, like everything else in the app.
- The clean-up of old files at the start of the app never touches this folder.

## 7. "Analyse now"

The same screens, the same steps, the same numbers. The video goes back to where it is today and is deleted at the same moments as today. The only new thing is the one page before it. The tracking and the calculations aren't touched.

## 8. Files that change

**New**
- `domain/model/PendingClip.kt`, `domain/repository/PendingClipRepository.kt`, `data/repository/PendingClipRepositoryImpl.kt`
- `data/local/entity/PendingClipEntity.kt`, `data/local/dao/PendingClipDao.kt`
- `util/barpath/PendingClipFiles.kt`: the folder, moving, the small file, free space
- `domain/util/ClipRules.kt`: what may be deleted, when to ask, which set a clip belongs to (pure)
- `screens/barpath/FilmedStep.kt` (the page after STOP), `screens/barpath/ClipOpener.kt`
- `screens/home/PendingClipsSheet.kt`

**Changed**
- Database: `AppDatabase`, `DatabaseModule`, `RepositoryModule`, `26.json`
- Workout file: `SetLog`, `OpenRow`, `WorkoutDraft`
- Workout: `WorkoutChanges`, `SetTicker`, `WorkoutSetRows`, `ExercisePanel`, `WorkoutVideoLinks`, `TypedSets` (the Finish question), `RunningWorkoutHost`, `ActiveWorkoutViewModel`
- Video: `BarPathCaptureScreen` + ViewModel, `BarPathSession`, `Filming`, `RecordingStep`, `BarPathVideoLoader`, `BarPathResultSaver`, `BarPathResultStore`, `BarPathAnalyzer` (only the date), `GravityTimeline` (save and read)
- Saving: `SessionRepositoryImpl`, `BarPathRepositoryImpl`, `DeleteSessionUseCase`, `BackupSerializer` (only finding the sets again after a restore)
- Screens: finished workout, History card, Home, Settings (the restore question), `Screen`, `NavGraph`, `BarPathNav`

`ActiveWorkoutViewModel` (495 lines) and `BarPathCaptureViewModel` (479) are nearly at the limit of 500, so new code goes in its own files.

## 9. Order

Each step is one commit and compiles.

1. Table, migration, folder and small file. Nothing to see yet.
2. The page after STOP, "Later", and the chip in the workout, with throw away, delete, undo and untick.
3. Finish: from the workout file to the database in one transaction.
4. Analysing from the chip: trim remembered, date of filming, and the clip goes only after a complete save.
5. Finished workout, History and Home with the list.
6. The 14 days, restoring a backup, missing files, little space.
7. Release v0.147.0 (versionCode 193), one release: without step 4 you'd have clips you can't open.

## 10. Risks and tests

**Risks, the biggest first**
1. **The migration.** See section 2. It's small, but a mistake stops the app at the start.
2. **Deleting a clip that's still needed.** So there is one place that deletes, and a file without a known owner is shown to you, not deleted.
3. **Analysing for a set from History.** The code for a new video of a finished set exists, but no button ever used it. I expect small mistakes there, so test this first.
4. **Filling the phone.** That's why the MB are on Home and on the page after STOP.
5. **The workout file.** An old file must open. The new field has a default and gets a test.

**Unit tests I will write (not run, unless you ask)**
- `WorkoutDraftFileTest`: a file of v0.146.1 opens; a clip survives writing and reading.
- `WorkoutChangesTest`: tick, untick, delete, undo and film again, each with a clip.
- `ClipRulesTest`: what may be deleted, 14 days and "Keep them", a file without an owner, a missing file.
- `ClipRelinkTest`: after a restore, same set, no set, two sets that look the same.
- `ClipInfoTest`: how the phone was held is the same after saving and reading, also after a restart of the phone.
- `ClipPathTest`: from the workout to the set to the analysis, and the app closed at every step in between.
- `FinishQuestionTest` and the texts of the questions with 0, 1 and more videos.

A real migration test needs a phone or an emulator, so that one is question 7.

## 11. Questions for you

1. **Which button is red after STOP?** A: Later, because you're resting. B: Analyse now. **My suggestion: A.**
2. **A tap on the line on Home.** A: a list, where you can also delete. B: straight to the oldest video, as the spec says. **My suggestion: A**, and with only one video it opens at once.
3. **After Save, when there are more.** A: a button "Next video, 2 left". B: back to where you came from. **My suggestion: A**, only when you came from Home.
4. **Clips older than 14 days.** A: ask only in the list on Home. B: a question when the app opens. **My suggestion: A.** It never interrupts a training.
5. **A set you film twice.** A: one clip per set, and it asks before replacing. B: keep both. **My suggestion: A.** A set also has only one analysis.
6. **"Without a set" clips and the 5 free videos a month.** A: they count, like a video from Home. B: they don't. **My suggestion: B.** You filmed them in a workout. Videos of a set never count, as now.
7. **May I run one check of the migration on my computer?** It makes an empty v25 database, adds the new table and compares it with `26.json`. It isn't the test suite, needs no phone and takes a few seconds. **My suggestion: yes**, because of risk 1.

You can answer "all as you suggest", or for example "1B, rest as you suggest".
