# Plan: clearer texts for the sideways bar path, v0.170.4 (versionCode 228)

Orest gave the task (`docs/drift_labels/PROMPT.md`). Only texts: no new calculation, no new database version, no new permission.

## Where it stands (2026-12-31)

The code is in `main`, all 1070 tests pass on GitHub, and v0.170.4 is online with its checked APK. **Open: only the phone check** (list in `docs/phone_test.md`).

## What was built

1. Details: a group "Sideways path" with in, out and the full width, and a line that says from where they are measured.
2. The full width is exactly in + out (checked in the code, and a test).
3. An imported video has a line about a phone that leaned, with a number from the height of the lift.
4. "Wrong side? Then in and out are swapped." under "You face".
5. "Sideways, full width" in a finished workout and in Compare.

## Decided without Orest

- Every lift used "You face" until now. In and out are now only for lifts with the bar in front of the body: deadlifts, overhead press, push press, upright row, Pendlay row, shrug, curls. All others (squats, bench, hip thrust, trap bar, pull-ups, dips) have left and right, and "You face" is hidden there.
- Compare showed only the bigger side. Now it shows the full width, so this number can be bigger than before.
- A saved result doesn't know if its video was imported. When its track has no measured lean, it counts as imported.

## Not tested

Nobody has seen it run on a phone.

## Still open from before

The phone checks of v0.170.3 (jumps of the plate) and v0.170.2 (moving the numbers), and the copied filter tables of real videos.
