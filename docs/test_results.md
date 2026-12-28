# Unit tests on GitHub

Run 52381583714 of 2026-12-28, commit `9792daf` (v0.163.0): **915 tests, 6 failed.** Nothing was repaired.

| Class | Test | Message |
|---|---|---|
| `RepeatTest` | same as last time fills the rows and keeps what was done in them | expected [row 0, row 1, row 2, row 3] but was [row 0, row 2, row 3, row 4] |
| `InkShapeTest` | hairs go past the box only as far as their kind may | box 188, 60.0 x 34.0, WET: 11.105542 |
| `PlateFinderTest` | one side behind a post is fine, both sides are not | expected HIDDEN but was UNSURE |
| `PlateFinderTest` | a tap on the small plate in front leads to the biggest one behind it | x expected 320.0 but was 326.095 |
| `FilmingTest` | back after STOP asks on every step until the result is saved | expected ASK_THROW_AWAY but was LATER |
| `VideoRepPipelineTest` | debug CSV has a header and one row per frame | expected 13 but was 17 |

All six are `java.lang.AssertionError`.
