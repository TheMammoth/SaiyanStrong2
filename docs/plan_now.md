# Plan: own number pad and two small fixes (v0.146.0)

**Accepted by Orest on 2026-12-26: 1A, 2A, 3A, 4A, 5A, 6A.**

- 1: The pad is light in Day and dark in Night.
- 2: Finish asks first when a row he typed in isn't ticked. Once only, and not for rows the app filled in. "Go back" changes nothing, "Finish" does the same as today.
- 3: The gaps of section 3 are closed for the pad and for the phone's keyboard. With "Phone" the cells look and work as today.
- 4: After turning the phone the pad is closed, one tap opens it again.
- 5: The cells show the full number (101.25, not 101.3).
- 6: "Tick" is red, Next and Done are solid.
- Not touched: the rest timer, the bell, GO!, the notification, and how a set is ticked.

Branch `manga`. No database change. v0.145.0 hasn't been tested on a phone yet; its checklist stays open.

## 1. The pad

```
1    2    3    [ hide  ]
4    5    6    [ − | + ]
7    8    9    [  RPE  ]
.    0    ⌫    [ Next  ]
```

- As on the board, but the right column is twice as wide. On the board − and + are only about 38 dp wide, and your rule is 56 dp. This way every key is at least 56 dp, also on a small phone.
- − and + show their step: "−2.5" and "+2.5" (2 for dumbbells and kettlebells), "−1" and "+1" for reps. The − and + under the row go away while the pad is on.
- No sound. A short vibration only if touch vibration is on in the phone. A key that does nothing doesn't vibrate.
- The cell is no longer a text field when the pad is on, so the phone's keyboard can't flash. The window for the workout time keeps the phone's keyboard.

## 2. What each key does

A tap on a cell **selects** the whole number (the cell turns dark). A second tap on it keeps the number, and you go on at its end.

| Key | kg | reps |
|---|---|---|
| 0–9, selected | Starts a new number | The same, but 0 does nothing |
| 0–9, not selected | Added at the end. At most 4 digits, then 2 after the point. More does nothing | At most 3 digits |
| 0–9 after a single 0 | 0 then 5 = 5 | – |
| Point | Selected or empty: "0.". A second point does nothing | Grey, does nothing |
| ⌫ | Selected: empties the cell, as now. Else the last digit goes | The same |
| ⌫, hold | Empties the cell | The same |
| − / + | One step from the number, never under 0 or over 9999. Then the number is selected | One rep, 1 to 999 |
| − / +, hold | Keeps going until you let go | The same |
| RPE | The same RPE sheet as now | The same |
| Hide | Closes the pad, the number stays, nothing is ticked | The same |
| Next | Goes to reps, all selected | "Tick" or "Done", see below |

**The last key on reps**
- A row that isn't ticked: "Tick". It does the same as the tick in the row. No kg to start from: the cursor goes to kg, as now.
- A set that is already ticked: "Done". It saves and closes.
- A finished workout: "Done", saves as now. There is no RPE key there, because those rows have no RPE today.

**Special numbers**
- **Empty:** it counts as the number the row started with, as now. On a ticked set or in a finished workout: the saved number. New: when you leave an empty cell, that number shows again. No such number: the cell stays empty.
- **0 kg** is allowed (bodyweight). **"102."** counts as 102.
- **Longest:** 9999.99 kg and 999 reps. The text gets smaller, down to 14 sp. If it still doesn't fit, you see its end while typing.
- An older weight with 3 decimals stays exact until you change it.

## 3. A typed number never gets lost

A row that isn't ticked already keeps every key. I found these gaps in today's app:

| Gap today | Fix |
|---|---|
| You change a **ticked** set and tap Finish, turn the phone, lock it, or go to another exercise: the new number can be lost, because it's only saved when the cell loses the cursor | Every key goes to the ViewModel. It's saved when you leave the cell, before Finish, when the exercise closes, and when the app goes to the background |
| The file is written half a second after the last key. Back within that time can lose the last digits | Written at once when the pad closes and when the app goes to the background |
| Finished workout, turning the phone: the cell can show the old number for a moment, and could save it again | An untouched cell always follows the saved number |
| Finish drops rows that aren't ticked, also one you just typed in | Question 2 |

A ticked set isn't saved with every key: a top set moves your back-off sets, and they would jump at every digit.

## 4. Where it stands

- **Upright:** the pad takes the place of the whole bar at the bottom (rest and next set). It's about 260 dp high. When it closes, the bar is back. In a finished workout it takes the place of Delete and Done.
- **Rest time:** at the top under the clock, "Rest 2:19", where it is now while you type. The bell, the vibration, the notification and GO! aren't touched. −30, +30 and Skip are back when you hide the pad.
- **Phone on its side:** the pad is on the right over the full height, the list on the left. "Last time" goes under the cells there, so they stay wide enough.
- **The row:** when the pad opens, and with every key, the line with kg, reps and tick scrolls into view. The chips under it only if there is room.
- **150% text:** the keys keep their size, their text shrinks to fit.
- The pad stays open when you go from one cell to another. Nothing jumps.

## 5. Back, scrolling, turning, keyboard, TalkBack

- **Back** closes the pad first and keeps the number. The next Back does what it does today.
- **Scrolling** by hand is free and the pad stays. The next key brings the row back.
- **Turning** the phone keeps the number and closes the pad (question 4).
- **Locking** or another app: number saved. When you come back, the pad is still open. If Android closed the app: number there, pad closed.
- **Real keyboard:** digits, point or comma, Backspace, Delete (empties), − and +, Tab, Enter (= Next / Tick / Done), Esc (hides).
- **TalkBack:** a cell says "Set 3, kg, 102.5, double tap to change". Every key has a name ("Delete last digit", "Plus 2.5 kg", "Tick set"), the new number is read after each key, and "Empty" is an extra action because holding is hard there.

## 6. Settings, Training

"Number pad": SaiyanStrong / Phone, under the rest timer switches. SaiyanStrong is on from the start. "Phone" uses today's cells with today's − and +. It works at once, also in a running workout, and typed numbers stay.

## 7. Body mechanics

- **Choose a body:** the stickman catches the tap for its double tap (turn back). On this page it gets no gestures any more, so the whole card is one button, and you can also scroll with your finger on a stickman. Turning stays on all other pages.
- **Custom proportions:** the slider gets Stand, Parallel, Bottom, Grind, Stand, from the same movement data and the same code as the page of a lift. Bottom is then in the middle, where the stickman really is at the bottom.
- The page of a lift has the same wrong "Bottom" at the end for a moment while it loads. I take that out too. "Compare builds" says "Start" and "End of rep", that's right.

## 8. The work

**Order, one commit each, compile check after each**
1. The two fixes in body mechanics.
2. What a key does to a number, as pure code, with tests.
3. The pad and the new cell, with previews (day, night, 150%, small phone, on its side).
4. The workout: pad, rest time, scrolling, saving.
5. The finished workout.
6. The switch in Settings.
7. Version 0.146.0 (191), `PROGRESS.md`, `CLAUDE.md`, phone checklist, release.

**New files**
- `domain/util/PadNumber.kt`: what a cell contains after a key
- `components/NumberPad.kt`: the pad, and which cell it types in
- `components/PadCell.kt`: the cell
- `screens/workout/TypedSets.kt`: typed numbers of ticked sets until they're saved
- `screens/biomechanics/PhaseTicks.kt`: the names under the slider

**Changed files**
- Workout: `SetRowParts`, `WorkoutSetRows`, `ExercisePanel`, `ActiveWorkoutScreen`, `ActiveWorkoutViewModel`, `WorkoutActions`
- Finished workout: `SessionResultsSection`, `SessionCompleteScreen`, `SessionCompleteViewModel`
- Settings: `TrainingSection`, `SettingsScreen`, `SettingsViewModel`, `UserRepository` with its implementation, `UserPreferencesDataStore`
- Body mechanics: `StickmanCanvas`, `ArchetypeSelectionScreen`, `CustomProportionsScreen` and its ViewModel, `BiomechanicsVisualizerScreen` and its ViewModel
- Not touched: `SetInputCell`, `RowInputs`, `WorkoutBar`, `SetTicker`, the rest timer

`ActiveWorkoutViewModel` has 482 lines, so the saving goes into its own file.

**Risks**

| Risk | What I do |
|---|---|
| Next and Tick are the same key: a double tap on Next would tick the set | Tick and Done don't count in the first half second after Next |
| "Done" on the pad lies over "Done" of the finished workout: a double tap would close the page | The buttons under the pad wait half a second after it closes |
| Opening the pad on its side could rebuild the list, lose the cell and close the pad again | The list keeps its place in the layout, the pad only comes next to it |
| Holding − or + in a finished workout would write to the database many times | Saved once, when you let go |
| Phones that write 102,5 with a comma | The pad reads both, and types a point |
| Small phone on its side with 150% text is very tight | You see the end of a long number. Please check this one |
| Typing must stay fast | Only the cell, its row and the pad's labels redraw, not the list. I can't measure it here |

**Unit tests (written, not run)**
- `PadNumberTest`: every key in the table for kg and for reps, with a selected, empty, 0, "102.", comma, 3-decimal and longest number; steps at their limits; the first digit; ⌫ and hold ⌫.
- `NumberPadTest`: the name of the last key in all three cases; Next then Tick too soon; hold: when it starts, repeats and stops.
- `TypedSetsTest`: saved before Finish and in the background, once only; an empty cell changes nothing; a deleted or unticked set isn't saved again.
- `RowInputsTest` gets: typed with the pad and then switched to the phone's keyboard, the number is the same.
- `PhaseTicksTest`: squat gives Stand, Parallel, Bottom, Grind, Stand, with Bottom in the middle.

How it looks, scrolling, TalkBack and a real keyboard can only be checked on the phone.

## 9. Questions

1. **Colour of the pad in Day.** A: light in Day, dark in Night, as the spec says. B: always dark, like the bar it replaces. **My suggestion: A.**
2. **Finish while a row with typed numbers isn't ticked.** Today it's dropped without a word. A: ask first: "Set 4 isn't ticked: 102.5 kg × 5", with "Finish" and "Go back". Only for rows you typed in. B: as today. **My suggestion: A.**
3. **The gaps in section 3 also exist with the phone's keyboard**, but you said "phone" must work exactly as today. A: close them for both. The keyboard looks and works the same, it only loses nothing. B: only with the new pad. **My suggestion: A.**
4. **After turning the phone.** A: the pad is closed, one tap opens it again. B: it opens again in the same cell; more code, more can go wrong. **My suggestion: A.**
5. **101.25 kg shows as 101.3 in the cell after you tick it.** It's saved right, only shown rounded. A: these cells show the full number. B: as now. **My suggestion: A**, or it looks as if your number was changed.
6. **Colour of "Tick".** A: red, like the tick in the bar. Next and Done are solid (ink), as on the board. B: all solid. **My suggestion: A.**

You can answer "all A", or for example "1B, rest A".
