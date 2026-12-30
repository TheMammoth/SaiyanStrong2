# Plan: move the numbers on a video, v0.170.2 (versionCode 226)

Orest gave the task and said: start without waiting. No new database version, no new permission.

## Where it stands (2026-12-30)

The code is in `main` (commit `5116ab9`). GitHub compiled it and all tests pass (run 52796488470). **Only the APK and the release v0.170.2 are open.**
Orest was playing on this PC, so nothing was built here. When he writes "build it": release APK, check script, release, then the papers
(`docs/PROGRESS.md`, `docs/phone_test.md`, `docs/test_results.md`, `CLAUDE.md`).

## What was built

1. The box starts in a corner where it covers neither the bar path nor the plate (`NumbersPlace.kt`, `NumbersPlaceTest`).
2. It can be dragged on the result page and on the "Save video" page; double tap = automatic place (`NumbersMove.kt`).
3. The place is a share of the free room, kept in `OverlayScene.numbersPlace`: screen, preview and saved video use the same one.
4. A wide video: the strip goes to the top or the bottom.
5. "Drag to move" once, for 5 seconds or until the first drag. Actions for TalkBack.

## Decided without Orest

- The automatic place is worked out with a box 20% bigger, because the text on the result page can be bigger than in the saved video.
- Only the reps count, not the walk to the rack. Without a plate (pull-ups, dips) there is a margin of about 5% of the width around the path.
- When both bottom corners are free, the one on the same side as today's place wins.
- The place isn't saved with the analysis: a saved video that is opened again starts at the automatic place.
- A saved video that is opened again takes the plate size typed last, because its own isn't stored. Only the automatic corner depends on it.
- The numbers can't be dragged while the video is being made.
- The hint isn't on the "Save video" page.

## Not tested

Nobody has seen it run: dragging, double tap, the hint, TalkBack, the saved video.
