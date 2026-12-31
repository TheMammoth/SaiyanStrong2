# Task: v0.170.5, a steady bar track, the right floor in fast reps and the new speed filter

ZUDON, Kotlin + Compose only, metric units only. Read docs/shaky_correction/README.md first: real mistakes, with CSV files and numbers from my own check of two videos.

Work on main: fetch, switch to main, pull (fast-forward only).

1. FLOOR of a rep (VideoRepDetector): the floor may only come from the rest directly before this lift-off. Going back from lift-off, stop as soon as the bar is really moving; what lies before that belongs to the rep before. No rest there = the height at lift-off. Setup before a deadlift, a pause at the chest and a jittery still bar must keep working as now. Check the same mistake wherever else a fixed time before or after a rep is searched (lowering, lockout, start of the next rep).

2. CAMERA CORRECTION: smooth how the correction moves over time, at the bar's place, before it's used for height, speed and sideways path. Against single wrong frames first (median), then smooth over about 0.7 to 1.0 s of real time, not a fixed number of frames (30, 60 and 120 fps). Rejected frames don't count. At both ends of the clip nothing may bend away. If the phone really makes a quick jolt that the smooth correction can't follow (place in the picture and correction jump together), keep the measured correction there, so a jolt never becomes bar speed.
   - Use it for the numbers AND for the drawn path. The path has to sit on the bar in every frame of the video.
   - It also has to work for saved analyses, when their track is calculated again. Don't write smoothed values over the raw ones in the saved track or the CSV; add columns to the CSV instead.
   - The confidence level (Measured, Estimated, Path only) stays based on the raw homographies.

3. EDGE + TEMPLATE TOGETHER (README part 3): when the clip goes by the plate's edge, the place is the template's place plus the smoothed distance from template to edge. Order: first the jump repair (EdgeJumps), then this, then the camera correction.
   - Frames without a template place (or where it's lost) use the edge as now, without a step where it changes over.
   - After a new tap the template follows another point: start the smoothing again there, never smooth across it.
   - Clips that go by the template alone stay as they are. Works for saved tracks too.

4. NEW SPEED FILTER in the normal app: Butterworth, 5 Hz final cutoff after the forward and backward pass. The tested code is on better-smoothing (ZeroLagButterworth, TrackParts for gaps): take only what's needed to main, not the filter table.
   - It's used for the speed curve, peak speed, sticking point, second peak and everything calculated from that curve, for slow and fast lifts alike. The special case for lifts under 1.5 s then isn't needed any more.
   - Finding the reps, start and end of the lift, ROM, lift time and average speed stay with today's method, so old and new average speeds can still be compared ("vs last time", speed loss, 1RM from speed).
   - Frame rates where 5 Hz isn't possible, and pieces between gaps that are too short: today's filter. A gap never makes a peak.
   - Saved analyses with a track are calculated again when they're opened. Tell me where an old saved peak without a track is compared with a new one; don't change saved numbers in the database.

5. PLATE CHECK with the camera more than 30 degrees off the side: say clearly on that screen: "The camera is far from the side. Put the outline around ONE big plate, not around all of them." The user must be able to correct the outline by hand there. Only this text and the check that it works; don't change how the plate is found.

## Tests, with the CSV files

- Bench: 6 reps, every ROM as in the README, none under 20 cm. Jitter after the correction under 1.0 mm (3.7 now). Peaks as in the README.
- Squat and deadlift: reps, ROM, peak, slow point and second peak as in the table at the end of README's "Expected". Average speed: within 2% of today's in the deadlift and the squat.
- docs/edge_jumps: still exactly the 8 repaired frames. Its expected peak and slow points move a little with the new filter: use the deadlift line of the README table there, and say so in docs/test_results.md.
- After smoothing, the drawn path sits on the plate: in every frame of all three files at most 1.2 cm from the edge place, apart from repaired frames.
- New tap in the middle of a clip: no step in height or speed.
- Touch and go with a lowering of 0.3 to 0.5 s: the floor is the chest, not the lockout before.
- A drawn clip with a real jolt of the phone (30 px within 3 frames) and a still bar: no speed above 0.05 m/s.
- A slow walk of the phone over the clip is still removed.
If your numbers differ from the README, find out why and tell me; don't just change the limits.

## Release

v0.170.5 (versionCode 229) on GitHub with the APK, as always. Then merge main into better-smoothing (never the other way round) and build the debug APK there; keep the filter table, with today's old filter as one row for comparing. Publish it as a PRE-RELEASE with the tag debug-filters-3. It must never be "latest": check that releases/latest gives v0.170.5. Give me the direct link.

## Rules

- Commit docs/shaky_correction with it.
- Only compile here, don't run tests or an emulator on this PC. Commit and push after each step. Wait for the "Tests" run on GitHub (check at most every 2 minutes, stop after 15). If a test fails, find the cause and fix it, don't loosen the test. Write the result in docs/test_results.md and push with [skip ci].
- Never open, print or copy the password file, and never put anything from %USERPROFILE%\zudon-keys in the repo, the chat or a log. Don't run make_signing_key.ps1 again. If a password is needed, Orest types it himself.
- No passwords, keys or tokens in the repo, the chat or a log.
- Don't deploy anything to Supabase and don't change anything in Google Cloud, Paddle or the GitHub Pages settings.
- Leave uncommitted files that aren't yours alone (docs/opening/flips_*.wav, "docs/Phone VBT tracking and pose accuracy.md", docs/drift_labels, and a folder clips/ if it's there: never commit it, the repo is public). Never copy a video into the repo.
- Never create a repo named SaiyanStrong2. ACCOUNT_DELETION_READY stays false.
- Update docs/PROGRESS.md, docs/phone_test.md, CLAUDE.md and docs/plan_now.md. At the end, switch the folder back to main. Finish with a summary in short plain English: what changed, what you decided, what nobody tested.
