# Plan: the rest of the app in the manga look, and cleaning up (prompt 9)

**Accepted by Orest on 2026-12-26: 1A, 2A, 3A, 4A, 5A, 6A, 7A, 8A, 9A, 10A.**

- 1: Bangers and Chakra Petch stay, only for videos.
- 2: Version and build once, the rest under "Technical details", the line at the bottom goes.
- 3: "Restore" and "Revoke" look like delete, "Cancel" is solid.
- 4: Both coach prices solid black and equal, Redeem white.
- 5: Small drawings in the range of motion list.
- 6: "Video guide coming soon" is one small line.
- 7: Best 1RM in a recap with one decimal, like the shared picture.
- 8: Set rows of a finished workout stay white.
- 9: Bodyweight sheet says "Enter 20 to 400 kg."
- 10: In release 2: delete the two imports, `currentVersionCode`, `onBack` of `SettingsScreen` and the colour. The video code stays.

Branch `manga`. No database change. No number is calculated differently.

| Release | What |
|---|---|
| **v0.144.0** | Settings, body measurements, range of motion list, week, recaps, one recap, sheets on Home, old cards on the exercise page, set rows of a finished workout, superset mark |
| **v0.145.0** | Body mechanics, coach screens, crash screen, notification icon. Then the cleaning up. |

## One thing first: Bangers and Chakra Petch can't go

The numbers, the label and the PR badge **on the video** are written in these two fonts (`OverlayPainter`, also used by the new strip). Nothing else uses them.
If I remove them, every video you save looks different from before. You asked for both, so this is question 1.

## For every screen

- Day and night. Text at 150%. Small phone. Phone on its side.
- No text under 14 sp. Today these screens have a lot of 13 sp, one 10 sp and one 9 sp.
- One red button at most. "On" and "Off" become the switch you know from Look.
- Long names wrap. Nothing logged yet: "—" or one sentence. 0 stays 0.
- Everything you can tap is at least 48 dp high.
- I use the parts we have. **One new shared part:** a line with a name on the left and a value on the right. Settings, body measurements, week, recap and coach all need it. With big text the value goes under the name.

---

# Release 1: v0.144.0 (built on 2026-12-26, not tested on a phone yet)

## 1. Settings (`settings.png`)

New order, as on the board: Look, Training, Slowest speed, Body, Account, Data and app. Each group is one panel with lines, not loose boxes.

| Now | Where it goes |
|---|---|
| Look: Day, Night, Like phone, Moving panels, Sound words | Stay as they are |
| Default rest timer, −15s, +15s | Training. "−" and "+" around the time. "15 seconds per tap" stands under it. |
| Text "Used for every exercise unless…" | Stays, small, under the line |
| Rest timer sounds, with its text | Training, switch |
| Vibrate when the rest is over, with its text | Training, switch |
| Recap notifications, with its text. Asks for permission when you turn it on. | Training, switch. Still asks. |
| DOTS formula, tap to switch, with its text | Training. Two boxes: Male, Female. The chosen one is solid. |
| Minimum velocity per lift, − and +, m/s | Own group "Slowest speed", one line per lift |
| "Learn my MVT", on or off **per lift** | Switch "Learn mine" under each lift. The board has one switch for all, but the app has one per lift, so I keep that. |
| Text about the bar speed of a true max | Stays, above the group |
| Body measurements, with your height | Body |
| Range of motion | Body |
| Not signed in: text, "Sign in with Google", "Signing in…" | Account |
| Signed in as, last backup or "Never" | Account, first line |
| Back up now, "Backing up…" | Account, a line with an arrow |
| Restore from backup, "Restoring…", off without a backup | Account. **Still asks first**, with the date of the backup. |
| Sign out | Account. Works at once, as now. |
| Coach mode: Checking, Active until, "Not a coach yet", link to the coach page | Account, one line and its text. Only when signed in, as now. |
| Export my data, "Making the file…", error, text | Data and app |
| Replay intro | Data and app |
| App, version, build | Data and app |
| Updates: all states, percent, Download, Retry, Check for updates, errors | Data and app. Only in the GitHub version, as now. Percent gets the progress bar. |
| Debug info: package, version for comparison, update address | See question 2 |
| Line at the bottom with version and build | See question 2 |
| Messages at the bottom ("Backup complete") | Stay |

`SettingsScreen.kt` is 465 lines, so I split it: one file for the account, one for data and app.

## 2. Body measurements

| Now | Where it goes |
|---|---|
| Step 3 of 13, name, "(optional)", explanation | Stay. The steps also get a progress bar. |
| Box "Video guide coming soon" | See question 6 |
| Field with cm or kg, error text | Stay. The error gets a "!". |
| Back, Next / Save, Skip this one | Stay. Next is red. |
| Overview: date, 11 measurements, bodyweight, "—" when empty | One panel with lines |
| Text at the end, Measure again | Stay. The button is red. |

## 3. Range of motion list

| Now | Where it goes |
|---|---|
| Search, explanation, your recent lifts first | Stay |
| Exercise, cm, "≈", "—", where it comes from (Video, Tape, Body, Default) | Stay, in one box per exercise. With big text the cm goes under the name. |
| Styles under the exercise | Stay, inside the same box |
| "No exercise found." | Stays |

## 4. Week

| Now | Where it goes |
|---|---|
| "Why kJ?" and its sheet | Stay |
| Earlier week, later week, name of the week | Two square buttons around the name. "Can't use" is a grey line, no longer faded. |
| Work, kWh, hard sets, tonnage, sessions, "not counted" text | Panel with the kJ as big number |
| Work per lift, with bars | Panel. Straight black bars, long names wrap. |
| Hard sets per muscle, with its text | Panel with lines |
| "No sets logged this week." | Stays |

## 5. Recaps

| Now | Where it goes |
|---|---|
| Weekly, Monthly, Milestones | Three boxes next to each other, the chosen one solid |
| Recap: name, sessions, volume, "Open >" | Box with an arrow |
| Milestones: "4 of 20 reached", star, title, date or "locked" | Stay. Reached = full star and ink text, locked = open star and grey text. |
| Texts for empty lists, "Loading…" | Stay |
| Asks once for permission for notifications | Stays |

## 6. One recap (`recap.png`)

| Now | Where it goes |
|---|---|
| Title "Recap" and the period | The period is the title: "DECEMBER 2026" |
| Sessions, sets, volume, PRs | Top panel with the lifter. **Red only with a PR**, else white. Without PRs it says "0 PRs". |
| Power level: earned, total, new stage, percent, bar | Panel with the progress bar |
| Best e1RM: every lift, change, "first time" | Panel "Best estimated 1RM", all lifts, not only three |
| Speed: average speed loss, number of sets, fastest reps per lift and weight | Panel "Bar speed", one line per weight |
| Milestones with date | Panel |
| Share recap | Red button. **The shared picture doesn't change.** |
| "This recap isn't available.", "Loading…" | Stay |

## 7. Sheets on Home

| Now | Where it goes |
|---|---|
| Power level sheet, update box | Already new. I only check them. |
| Bodyweight: last weight, change, small chart, field, Save | Stay. The field becomes the normal text field with a red line while you type. |

"Why kJ?" opens from the week and a finished workout. It gets the new colours, same text.

## 8. Cards on the exercise page

| Now | Where it goes |
|---|---|
| Max for %: number, text, Auto / Fixed kg, window to type it | Stay. The window becomes our own window with hard shadow. |
| Range of motion: cm, source, hints, Measure ROM, Add your height | Stay |
| Its sheets: where it comes from, film a set, tape method with steps, remove tape, free limit | Stay. Remove tape gets the dashed delete button. It works at once, as now. |
| Lift styles: list, edit, add, bring back | Stay, lines between the styles |
| Its sheet: all fields and choices, errors, Save, Remove (asks first) | Stay. Remove gets the dashed delete button. |
| Weak point: height, text, "Worth trying" lifts, notes | Stay |
| Speed-based 1RM | Already new |

## 9. Set rows of a finished workout

| Now | Where it goes |
|---|---|
| Number, tap for F (failure), hold to delete (asks first) | Stay. The number gets a bigger area to tap. |
| kg, reps, − and + | Stay. **I don't touch how typed numbers are saved.** |
| Style, horsepower, kJ | Stay |
| Speed icon and its numbers, video picture (tap = open, hold = compare) | Stay |

## 10. Superset mark

Only in the template editor. The thick line and the word "Superset" stay, in the same letters as in the workout.

---

# Release 2: v0.145.0 (accepted, not started)

## 11. Body mechanics

| Screen | Now | Where it goes |
|---|---|---|
| Choose a body | Text, Me, 4 body types, Custom, chosen one | Boxes with the stickman. The chosen one gets a red line **and a ✓**. |
| | "Not sure? Compare all four", "About this tool" (once) | Button; our own window |
| Pick a lift | 4 lifts | 4 buttons. **New: a back arrow.** Now you can only go back with the phone. |
| The lift | Styles, one or two stickmen, slider through the rep | Stay. Turning by dragging and double tap stay. |
| | Names under the slider (Stand, Parallel, Bottom…) | Stay, from 9 sp to 14 sp. On two lines when they don't fit next to each other. |
| | Joint demand, facts, cues, Compare | Panels. On its side: stickman left, text right. |
| Joint panel | Hips, knees, lower back, split, notes, −10 −2.5 +2.5 +10, compare, text | Stay. The unsure part of the bar gets dots, not a faded colour. |
| Custom body | Stickman, slider, 6 sliders with numbers, Save / Saved | Stay. On its side: stickman left, sliders right. |
| Compare | Choices, 2 to 4 stickmen, slider | Stay |

The stickman, its movement and all numbers stay the same.

## 12. Coach

| Screen | Now | Where it goes |
|---|---|---|
| Coach mode, coach | Dashboard button, invite text, code, Share, Generate | Stay. Dashboard is red, the rest is white. |
| Coach mode, not a coach | Text, €12 / month, €120 / year. Opens the website. | Stay, same links. Colours: question 4. |
| Everybody | Invite code field, Redeem, consent question, linked coaches, Revoke (asks first) | Stay. Revoke becomes a real button. |
| My athletes | Name, last session, this week, stage, warning, loading, error, empty | Boxes. The warning is "!" with words, not only red. |
| Athlete history | Read-only, Push template with its sheet, workouts, loading, error, empty | Stay. Push template becomes a real button. |

I can't see the coach screens with real athletes, so you or a test account must check them.

## 13. Crash screen

Text, Copy, Dismiss, and the report. Same words, our letters and colours, report from 10 sp to 14 sp.
**I keep it very plain:** straight boxes, no drawings. If a drawing part ever causes the crash, this page must still open.

## 14. Notifications

- Red colour behind the icon, for rest and recap.
- The recap notification uses the app icon now. Android only takes its outline, so it probably shows as a plain blob. It gets the dumbbell of the rest timer.
- Texts, sound, vibration and buttons don't change. The app icon doesn't change.

## 15. Cleaning up (last, when no screen uses it any more)

| What | Found |
|---|---|
| 16 old colour names and `LocalSaiyanAccent` | About 350 places in 32 files, plus the theme itself. Three of the names are already unused. |
| Old shapes: `ArmorShape`, `ArmorShapeSmall`, `ButtonShape`, `ChipShape` | Only `ChipShape` is used, 3 times |
| `ScouterGauge.kt`, `PowerLevelBar.kt` | Used by nobody, also not by each other. Whole files go. |
| `CLAUDE.md` | Theme section and rule 3: only `LocalManga`, `VideoColors` for videos, `MaterialTheme` where Android's own parts need it |

`ArmorCard`, `SaiyanButton` and `ArmorTextField` are old names too, but they are the new parts and used everywhere. I leave them.

---

# Order of the work

One commit per step, compile check after each.

**v0.144.0**
1. Shared parts: the new line, and the old colours out of the parts that many screens use
2. Settings
3. Body measurements, range of motion list
4. Week, recaps, one recap
5. Bodyweight sheet, exercise cards, set rows, superset mark
6. Search for old names in these files, " lb" check, release, checklist

**v0.145.0**
1. Body mechanics
2. Coach
3. Crash screen, notifications
4. Cleaning up. A search for every old name must find nothing.
5. `CLAUDE.md`, release, checklist

# Risks

| Risk | What I do |
|---|---|
| A button or text gets lost in Settings, because so much moves | I go through the table line by line after building |
| Restore, sign in or coach purchase changes by accident | I only touch how it looks. The code behind it isn't in the commit. |
| Typed kg or reps get lost in a finished workout | I don't touch the saving. It's on the checklist. |
| Share cards use the same number boxes as the screens | The old names already give exactly these colours, so the pictures stay the same. On the checklist. |
| A changed colour on a video | I don't touch `OverlayPainter`, `NumbersStrip` and `VideoColors`. In the player I replace one old name with the same black. |
| Phone on its side in body mechanics is a new layout | Own point on the checklist |
| Nobody has seen it on a phone before you | As always: compile check only, then your checklist |

# Questions

**1. Bangers and Chakra Petch**
- **A (my choice): keep both files, only for videos.** I write that in the theme section. Costs about 170 KB in an app of 75 MB.
- B: remove them. New saved videos then get other letters than your old ones.

**2. The version is in Settings five times, and there is a debug part**
- **A (my choice): version and build once. "Technical details" is a closed line; tap it for package, version for comparison and update address. The line at the bottom goes.** No fact is lost.
- B: everything stays where it is, in the new look.

**3. The button "Restore" in the question**
It's red now, and it replaces what's on your phone.
- **A (my choice): like delete. "Cancel" is solid, "Restore" has the dashed line with a red cross. The same for "Revoke" of a coach.**
- B: it stays red.

**4. The two prices for coach**
Both are red now, and Redeem too. The rule is one red button.
- **A (my choice): both prices solid black and equal, Redeem white. Nothing red on that page.**
- B: €12 / month red, the rest white.

**5. Range of motion list: small drawings?**
- **A (my choice): yes, the same small drawing as in Exercises.** You find a lift faster. The list gets longer.
- B: no drawings, more lifts on one screen.

**6. "Video guide coming soon" in body measurements**
It's a large empty box, and with the keyboard open it pushes the field down.
- **A (my choice): one small line with the same words.**
- B: the large box stays.

**7. Best 1RM in a recap**
The screen says 258 kg, the shared picture says 257.6 kg. Same number, rounded differently.
- **A (my choice): 257.6 kg on both, like everywhere else in the app.** The change stays "+5 kg".
- B: leave it.

**8. Set rows of a finished workout: white or black?**
In a workout a logged set is black, so you see what is done.
- **A (my choice): white, as now.** Here every set is done, so all of it would be black.
- B: black with a white number, as in the workout.

**9. Bodyweight sheet: Save does nothing with a number under 20 or over 400 kg**
You get no message. This is a small change in what it does, so I ask.
- **A (my choice): one line, "Enter 20 to 400 kg."**
- B: leave it.

**10. Dead code outside this job.** I found this with a search by name. I delete nothing without your OK.
- Not used at all: `currentVersionCode` (`SettingsViewModel`), `onBack` of `SettingsScreen`, `noiseSigmaM` (`VideoRepDetector`), `referenceFeatureCount` (`CameraMotionCompensator`), the colour `ic_launcher_background` in `colors.xml`, two imports (`BarPathCaptureScreen`, `ActiveWorkoutViewModel`)
- Only used by tests: `driftDirection` (`RepMetrics`), `cumulativeAngleAt` (`GyroTimeline`), `sameWeight` (`VelocityLoss`), `stationaryEndIndex` (`VideoRepDetector`)
- **A (my choice): delete the two imports, `currentVersionCode`, `onBack` and the colour in release 2. Leave the video code alone**, because the gyro backup may still need it.
- B: delete nothing.
- C: delete all of it, with the tests.

**Answer like this: "1A 2A 3A 4A 5A 6A 7A 8A 9A 10A", or "all A".**
