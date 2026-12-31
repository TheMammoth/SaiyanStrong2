# v0.170.6: the right plate size when several plates are filmed at an angle

Read CLAUDE.md, `docs/plate_tracking_spec.md` section 3 (step 3) and `docs/stacked_plates/README.md` first. `docs/stacked_plates/stack.py` is the tested reference: read it for the steps and numbers, don't copy its style. Orest has seen the results and wants this.

Goal: the same video gives the same plate size, wherever the user taps. Videos from the side don't change at all.

## Step 1: the shape

New file `util/barpath/PlateStack.kt`: a plate swept along the bar. Centre, `a` (half axis along the bar), `b`, `rotation`, `length` (px).
- 180 points: `u = cos(t) * a + sign(cos(t)) * length / 2`, `v = sin(t) * b`, turned by `rotation`. The direction across the line at a point is the one of the plain ellipse. `length` 0 = exactly today's oval.
- Same edge score as `OutlineShape` (cap 8). Reuse its code instead of a copy, as long as today's results stay the same to the last digit.
- Limits: `0 <= length <= 0.8 * b`, `0.4 * b < a <= 1.03 * b`, `|rotation| < 0.7`, `b` under 0.32 x the shorter side.

## Step 2: finding it

After `biggestAround` has picked its plate (today's code stays as it is), look for a stack in the same frames:
- Only if the picked outline's angle is 25 degrees or more, **or** the app isn't sure about it (`seenAllRound` under `SURE_SEEN`). Never for an outline drawn by hand.
- Starts: the three best refined outlines and the picked one, each as it is and with `a` x 0.85, `b` x 0.97, length 30; and `b` = 0.8, 1.0, 1.2, 1.4 x the picked radius with `a` = 0.7 `b`, length 20. Bring `a` to the short axis first (swap and turn by 90 degrees if needed). The bigger starts matter: a tap can land on the small plate in front.
- Refine all six values over **all frames together** as in `fit` of stack.py (every frame gets +/- 6 px of play in steps of 3).
- Compare with the picked outline refined and scored in exactly the same way with length 0.
- Take the stack only if all are true: score at least 0.03 higher, score at least 0.75, its own angle at least 25 degrees. Otherwise today's plate stays.

Name these numbers as constants with a short comment. Log starts, scores, gain, chosen or not, and the time it took under the existing tag. If it takes more than about 3 s on the phone, say so in the summary.

## Step 3: using it

- `BiggestPlate` gets the stack as an optional part. If it's there, metres per px and `verticalFactor` come from its `a`, `b` and `rotation` (`2ab / hypot(a cos rot, b sin rot)` px = the plate's diameter of vertical travel; that's what the formula in `PlateTiltCalculator` gives).
- The **camera angle** still comes from today's oval: the stack trades `a` against `length`, so its angle is too big (54 instead of about 40 degrees). Confidence, texts and the sideways path use the angle as today.
- What is followed, and `lineTo`, don't change.
- If the stack was taken, the size counts as sure, unless part of the plate is outside the picture or something is in front of it.
- The check pictures and "Fix plate size" draw the line of the stack (with its straight parts), so the user sees what was measured. When he drags the line, he gets the plain oval as today, starting from the stack's centre, `a + length / 2` and `b`; from then on his line counts.
- Saved results stay as they are. "Fix plate size" on a saved result finds the new size.
- No new database version.

## Tests (they run on GitHub, not on this PC)

- length 0 gives the same points and score as `OutlineShape`.
- Drawn stacks with a known size, 12 frames in which the bar moves up and down: 3 plates of 45 cm (4 cm thick) and a small one, camera 40 degrees off the side, with perspective, on a background **with texture** (seeded, not flat grey: there every score is 1). Size right within 2%, and closer than one oval.
- The same drawn from the side (0 and 10 degrees): the stack isn't even tried and the result is exactly today's.
- One plate at 30 degrees: size right within 4%, whichever shape is taken.
- An outline drawn by hand is never changed.
- All existing tests stay green without being loosened.

## Rules

- Work in the folder on this PC, on `main`. Only compile here (`assembleGithubDebug`): no tests and no emulator on this PC.
- Kotlin and Compose only, metric only, files under 500 lines, no hardcoded colours.
- Commit and push after each step. Then wait for the "Tests" run on GitHub (look at most every 2 minutes, stop after 15). If a test fails, find the cause and fix it, don't loosen the test. Write the result in `docs/test_results.md` and push with [skip ci].
- Commit `docs/stacked_plates/` and `docs/touch_point_spec.md` (a draft: don't build it) too.
- Leave uncommitted files that aren't yours alone (docs/opening/flips_*.wav, "docs/Phone VBT tracking and pose accuracy.md", docs/drift_labels, and a folder clips/ if it's there: never commit it, the repo is public). Never copy a video into the repo.
- Never open, print or copy the password file, and never put anything from %USERPROFILE%\zudon-keys in the repo, the chat or a log. Don't run make_signing_key.ps1 again. If a password is needed, Orest types it himself.
- No passwords, keys or tokens in the repo, the chat or a log.
- Don't deploy anything to Supabase and don't change anything in Google Cloud, Paddle or the GitHub Pages settings.
- Never create a repo named SaiyanStrong2. ACCOUNT_DELETION_READY stays false.

## At the end

- Release **v0.170.6** (next versionCode) with the APK, as in the release rules.
- Update `docs/PROGRESS.md`, `docs/phone_test.md`, `CLAUDE.md`, `docs/plate_tracking_spec.md` (step 3) and `docs/plan_now.md` (commit it).
- Summary in short, plain English: what changed, what you decided yourself, and what nobody has tested yet.
