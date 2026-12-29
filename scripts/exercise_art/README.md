# The man of the exercises

`build.py` makes `exercise_drawings.json`, `exercise_motion.json`, `muscle_map.json` and the folder `exercise_motion` for `app/src/main/assets`.

1. Get https://github.com/cihataykas/talktofit-3d-exercises at commit f28f0b3 (MIT) and set `TALKTOFIT` to its folder.
2. Copy `z_zudon.py` to its folder `motions/sets` and run `GOOD=1 python3 motions/build.py set:z_zudon` there: the 13 movements made for ZUDON.
3. `gcc -O3 -march=native -shared -fPIC raster.c -o raster.so -lm`
4. `python3 build.py out` (needs numpy, scipy, scikit-image and opencv; about 20 minutes on two cores).

`table.py` says for every exercise: movement, kind (`floor`, `drive`, `press`, `cycle`, `calm`), sound word and camera. `own=...` gives an exercise its own picture.
`body.py` finds the muscles on the skin. Which ones an exercise uses comes from `app/src/main/assets/exercise_mechanics.json`: 1.0 = main (red), less = helping (light red). After a change there, make the pictures again.
`man.py` draws him; `SLIM` = how thin the ink lines are.
`sheet.py 1 39 out.png` draws a page to check them.

## The two presses of Body mechanics

`bend.py bend.json`, then `pack.py bend.json <folder>`: makes `man_overhead_press.json` and `man_bench_press.json` for `app/src/main/assets/biomechanics` (outlines with depth and bones, 25 pictures per lift). It needs the files above and the modules of `scripts/side_man` (`parts.py`), so put that folder into `PYTHONPATH`. How they are bent: `docs/bendable_man/bend.js`.
