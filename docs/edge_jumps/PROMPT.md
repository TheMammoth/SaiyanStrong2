# Task: v0.170.3, edge jumps, sticking point, update text

Read docs/edge_jumps/README.md first. It explains a real tracking mistake and has the CSV of a real 250 kg deadlift.
The app is Kotlin + Compose only, metric units only.

ALREADY DONE: another session (in the cloud) made steps 3 and 4 and pushed them to main (commits 52a25d8, a6a09be, e955a1d), and their tests passed. It couldn't do steps 1 and 2, because this folder was only on this PC. So first: git fetch, switch to main, and pull (fast-forward only). If main has more commits than these three, read them before you go on. Don't make steps 3 and 4 again; only check the last sentence of step 3 (weak points), and that both still work after steps 1 and 2.

Finish everything on main, as v0.170.3 (versionCode 227). Commit docs/edge_jumps with it.

1. EDGE JUMPS, at the source (EdgeFollower): 0.7 of the usual score is too low to trust a place without a second look. When the score is clearly under the usual one, also search around the expected place (findNear) and compare with where the template match says the plate should be. Take the better place. If none is good, mark the frame lost, so it's filled in from its neighbours. A wrong frame must not change the expected place of the next one. Keep it fast: the extra search only runs on doubtful frames.

2. EDGE JUMPS, second safety net, before any filter and before reps are found: compare the edge place with the template place (xOther, yOther). When their distance suddenly changes by more than 1 cm from the median of the 7 frames before and after, and goes back, the frame is lost and gets filled in. Without a template place, leave the frame as it is, unless its edge score is also clearly under the frames around it and it jumps away and back. Real movement stays: the bar bouncing on the floor must not be removed. This also has to work when a saved analysis is opened again, because its track is recalculated.

3. (DONE, see above) STICKING POINT: a slow place only counts when the bar clearly speeds up again after it. It must rise by at least 0.03 m/s and at least 10% of the rep's peak speed, and reach at least 30% of the peak speed again. So the slow end at lockout is never a sticking point. Of the places that count, take the slowest. The second peak is the fastest place after it. If none counts, show no sticking point and no second peak. Check that "Where it slows" (weak points) uses the same rule, and calculates old saved sets again from their track where there is one.

4. (DONE, see above) UPDATE CHECK: when GitHub answers 403 or 429 because its limit is reached (x-ratelimit-remaining is 0, or there is a Retry-After), Settings says "Too many checks from this network. Try again in about an hour." Other errors keep today's text.

TESTS, with the real CSV as test data:
- Exactly these 8 frames are repaired: 9666, 9766, 9866, 9966, 12398, 12432, 12632, 12732 ms. Nothing between 13198 and 13465 ms is changed.
- After the repair, with today's filter: 1 rep, peak 0.358 +/- 0.01 m/s at 17 +/- 3 cm, sticking point 0.29 +/- 0.015 m/s at 29 +/- 3 cm, second peak 0.34 +/- 0.015 m/s at 42 +/- 3 cm. These come from a separate Python calculation. If yours differ, find out why and tell me, don't just change the limits.
- The slow end at lockout gives no sticking point. A real grind (0.30, down to 0.05, up to 0.15, lockout) still gives one.
- EdgeFollower: one frame whose edge pulls the outline 40 px away doesn't move the result, and the next frame is right.
- The update text for 403 with the limit reached, and for another error.

Then release v0.170.3 on GitHub with the APK, as always.

5. AFTER the release: merge main into better-smoothing and build the debug APK there, so the filter table uses the repaired track. The normal app keeps today's filter. Don't merge better-smoothing into main. Put the debug APK on GitHub as a PRE-RELEASE with a new tag debug-filters-2 on better-smoothing. It must never be "latest": check that releases/latest gives v0.170.3. Give me the direct link.

RULES
- Only compile here, don't run tests or an emulator on this PC. Commit and push after each step. Wait for the "Tests" run on GitHub (check at most every 2 minutes, stop after 15). If a test fails, find the cause and fix it, don't loosen the test. Write the result in docs/test_results.md and push with [skip ci].
- Never open, print or copy the password file, and never put anything from %USERPROFILE%\zudon-keys in the repo, the chat or a log. Don't run make_signing_key.ps1 again. If a password is needed, Orest types it himself.
- No passwords, keys or tokens in the repo, the chat or a log.
- Don't deploy anything to Supabase and don't change anything in Google Cloud, Paddle or the GitHub Pages settings.
- Leave uncommitted files that aren't yours alone (docs/opening/flips_*.wav, "docs/Phone VBT tracking and pose accuracy.md", and a folder clips/ if it's there: never commit it, the repo is public).
- Never create a repo named SaiyanStrong2. ACCOUNT_DELETION_READY stays false.
- Update docs/PROGRESS.md, docs/phone_test.md, CLAUDE.md and docs/plan_now.md. End with a summary in short plain English: what changed, what you decided, what nobody tested.
