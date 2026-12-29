# The man of Body mechanics

- `draw.py`: draws him from `side_man.json` alone. This is the reference for the Kotlin code. `python draw.py ../../app/src/main/assets/biomechanics/side_man.json out.png --numbers`
- `parts.py`, then `export.py side_man.json`: cut him out of the 3D man again (needs the TalktoFit files, see `scripts/exercise_art/README.md`). Only needed to change his look.
- `turn.py <folder>`: makes the two presses from 45 degrees (`overhead_press.webp`, `bench_press.webp`, `turned.json`). `draw_turned.py <folder> out.png` paints them from these files alone.
