# Spec: new bodies for the eight levels, and a heavier hit

Release v0.164.0. Orest accepted the bodies on 2026-12-28 and sends this spec once the video of the hit is fine for him too. Model for the look and the movement: `docs/new_levels/preview.html` (open it in a browser; under "New level" tap a name). It wins over this text for how things look. The code between the two "NEW" comments and the one after "NEW LEVEL: the impact" is written to be ported line by line.

No new database version. Names, limits and how power is earned don't change. Nothing goes over the internet.

## 1. The pictures

He is now the same 3D man as in the exercises, with more muscle, more detail and a heavier bar at every level. The files are finished, don't make or change any:

- `app/src/main/assets/levels/`: `human_day`, `human_night`, `peak_human_day`, `peak_human_night`, `enhanced_human_day`, `enhanced_human_night`, `superhuman`, `titan`, `mythic`, `planetary`, `cosmic`, all `.webp`, 1536 × 1536 px, without a background.
- `app/src/main/res/raw/level_hit_2.wav` to `level_hit_8.wav`: the hit for each new level, 2 = Peak human.
- `scripts/exercise_art/levels.py` and `level_hits.py` made them.

One picture is 256 × 256 units. The middle is x = 0, his feet stand on y = 0, which is 250 units below the top edge.

## 2. Drawing a level

- **The backgrounds stay as they are in the code**: paper, help lines, dots, wedges, rings, sun, ground, rocks, galaxy, stars. Only the lifter changes: after the background the picture is drawn over it. Cape, lightning, crown, eyes and bar are in the picture, so their code goes.
- Two ways to show him, `LevelView.WHOLE` and `LevelView.CLOSE`. The numbers are the part that must be seen (left, top, right, bottom in units): WHOLE = -114, -228, 114, 4, standing at the bottom. CLOSE = -74, -213, 74, -70, starting at the top. As big as fits, in the middle, see `place()` in the preview. The background is the same for both.
- `LevelHero` gets the parameter `view`, default WHOLE. CLOSE is for: Home (`PowerPanel`), the current level on the page with all levels, and the new panel on the "new level" page. WHOLE for everything else: rows, introduction, "Before", share card, previews.
- `isFramed` keeps working: with WHOLE nothing of him may be under the frame. With CLOSE the frame may cover the outer plates and the bottom, as in the preview.
- Levels 1 to 3 have a day and a night picture. The others have one.
- The finished picture is still made once per size and kept (`LevelPictures`); `view` belongs to the key. Load the file no bigger than needed (`inSampleSize`: the smallest that is still at least as big as it's drawn), draw it with filtering, and don't keep the loaded file. It must still come out in a share card, so no loading later: the first frame has the picture. A file that can't be read = only the background, no crash.
- Home: the words start 16 dp lower (`UnderTheBar` 120 dp) and the bubble is at most 128 dp wide (big text: as now), so his face stays free.
- Remove what nobody uses any more: the drawn lifter (`lifter`, `Build`, `Iron`, `Outline`, `muscles`, `eyes`, `bodyDots`, `wholeBody`, `silhouette`, continents, clouds, nebulas and so on), `PressFigure`, and colours that are left over. **The plate and the drawings of the exercises must not change.**

## 3. The hit on the "new level" page

The higher the level, the heavier it is. All numbers are in one table, as in the preview (`HIT`), plus vibration:

| New level | Word | Word size | Shake dp | Calms down | Holds s | Comes from | Cracks | Reach | Splinters | Tilt ° | Vibration ms / strength |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Peak human | ドン | 52 | 4 | 9 | 0.03 | 1.25 | 2 | 0.20 | 6 | 0 | 60 / 120 |
| Enhanced human | バン | 60 | 6 | 8 | 0.04 | 1.35 | 3 | 0.28 | 10 | 0.4 | 90 / 150 |
| Superhuman | ドカン | 64 | 9 | 7 | 0.05 | 1.5 | 4 | 0.38 | 14 | 0.8 | 120 / 180 |
| Titan | ズドン | 72 | 13 | 6 | 0.07 | 1.65 | 6 | 0.50 | 18 | 1.3 | 160 / 210 |
| Mythic | ズドン | 82 | 17 | 5.2 | 0.08 | 1.8 | 7 | 0.64 | 24 | 1.8 | 200 / 230 |
| Planetary | ドゴォ | 90 | 22 | 4.6 | 0.10 | 2.0 | 9 | 0.80 | 30 | 2.4 | 260 / 255 |
| Cosmic | ドゴォ | 100 | 28 | 4 | 0.12 | 2.3 | 12 | 1.0 | 38 | 3 | 320 / 255 |

1. 0 to 0.35 s: only the old body, "Before".
2. 0.35 to 0.55 s: the new panel comes at you, from "Comes from" times its size to its own size, faster and faster.
3. 0.55 s: he lands. Sound and vibration start here. For at most 0.05 s he is white, **once**, never a second flash. Then everything stands still for "Holds".
4. Then the page shakes and calms down, cracks grow from the new panel through the old one, the old panel is pushed askew, splinters fly, the sound word slams in, and the name follows 0.12 s later.
5. At the end cracks, tilt and word stay. Only the movement stops.

- The word size is in sp but never bigger than fits next to the name box; with big text or on its side it gets smaller, nothing important is covered. "Sound words" off = no word.
- "Moving panels" off, or animations off in the phone: the end picture at once, without flash and shake.
- The sound and the vibration follow the same switch in Settings as the bar that falls when a workout is finished. Extend `DropPlayer` for it. The sound of the finished workout must be over or fade out first.
- It happens once: not again after turning the phone, after "All levels" and back, or when Android brings the page back.
- "Continue" and "All levels" work from the first moment, and leaving the page stops the sound.
- Several levels at once: only the highest, as now.
- Random numbers have a fixed start, so nothing flickers. No new objects per frame where it's easy to avoid.
- Screen reader: nothing new; the name of the new level can be read from the start.

## 4. Tests to write (not run)

Every level has its files (day and night for the first three); `place` for wide, tall and tiny boxes in both views (WHOLE is always completely inside); every number of the table grows or stays the same from level to level; timeline before, at and after the hit and with movement off; vibration and sound for each level.

## 5. Phone check

Home in day and night; page with all levels; introduction; "new level" page with sound; share card; exercise drawings unchanged; 150% text; phone on its side.
