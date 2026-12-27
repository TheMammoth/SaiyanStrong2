# The man of the exercises

`build.py` makes `exercise_drawings.json`, `exercise_motion.json` and the folder `exercise_motion` for `app/src/main/assets`.

1. Get https://github.com/cihataykas/talktofit-3d-exercises at commit f28f0b3 (MIT) and set `TALKTOFIT` to its folder.
2. Copy `z_zudon.py` to its folder `motions/sets` and run `GOOD=1 python3 motions/build.py set:z_zudon` there: the 13 movements made for ZUDON.
3. `gcc -O3 -shared -fPIC raster.c -o raster.so -lm`
4. `python3 build.py out` (needs numpy and opencv; about 7 minutes on two cores).

`table.py` says for every exercise: movement, kind (`floor`, `drive`, `press`, `cycle`, `calm`), sound word and camera.
`sheet.py 1 39 out.png` draws a page to check them.
