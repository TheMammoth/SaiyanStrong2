# Plan: the right plate size when plates are filmed at an angle, v0.170.6 (versionCode 230)

Orest gave the task (`docs/stacked_plates/PROMPT.md`, numbers in its `README.md`).

## Where it stands (2027-01-01)

The code is in `main`. Results of the tests: `docs/test_results.md`. **Open: the phone check** (`docs/phone_test.md`).

## What was built

1. The shape: one plate swept along the bar (`PlateStack`).
2. The search for it, over all frames together, only at an angle or when the app isn't sure (`findStack`).
3. It sets the plate size, and the check pictures draw it. A line dragged by hand is a plain oval again.

## Decided without Orest

- At least 6 frames, because one frame is often wrong.
- "Something is in front of the plate" stays when the oval or the stack is hidden.
- When the oval isn't sure, its camera angle still counts together with a stack, so such a result stays "est." from 15 degrees on.
- The problem report has the numbers of the stack.

## Not tested

Nobody has seen it run on a phone, and the app's version never ran on the real bench. The time it takes on the phone isn't known.

## For Orest to decide later

Three drawn plates from 40 degrees give an oval of only 22 to 25 degrees. The limit is 25, so there the search often doesn't start, and the size stays about 5% too big. A lower limit (20) would find them, but it has to be tried on the real videos first.

## Still open from before

The phone checks of v0.170.5 (steady path, right floor, new speed curve), v0.170.4 (sideways path, texts), v0.170.3 (jumps of the plate) and v0.170.2 (moving the numbers), and the copied filter tables of real videos.
