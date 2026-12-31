# Stacked plates seen at an angle: what was tested (31 December 2026)

Problem: the app fits one oval around the plate. Filmed at an angle, several plates next to each other on the bar are one plate **swept along the bar**. One oval around all of them is too big, and how much depends on the tap. The bench 160 kg x 6 (about 40 degrees off the side) gave 33 cm for rep 6 once and 29 cm once.

`stack.py` = the shape that was tested (Python, reference only, not used by the app).

**The size that counts:** px for 45 cm of vertical travel = `2ab / hypot(a cos rot, b sin rot)`. That's what the app already uses (longest axis x `verticalFactor`).

## Real bench, the size from different taps (720 px wide picture)

One plate measured by eye: 147 px high.

| Tap (frame, x, y) | One oval, today | Stack |
|---|---|---|
| 380, 617, 547 | 152.5 | 147.8 |
| 380, 630, 547 | 159.7 | 146.1 |
| 380, 600, 550 | 143.5 | 146.7 |
| 380, 650, 560 | 156.2 | 147.8 |
| 380, 590, 520 | 157.4 | 145.1 |
| 450, 617, 560 | 158.4 | 147.5 |
| 560, 575, 662 | 121.0 | 148.2 |
| 560, 560, 665 | 100.2 | 148.3 |
| 560, 600, 670 | 183.4 | 143.9 |
| 560, 540, 640 | 159.2 | 146.3 |
| 700, 610, 550 | 156.1 | 146.6 |
| 760, 640, 530 | 126.8 | 147.0 |
| 760, 600, 520 | 120.6 | 148.3 |
| 560, 630, 650 | 167.7 (not sure) | nothing found, stays "not sure" |

Edge score: one oval 0.64 to 0.77, stack 0.82. In the app (v0.170.5) the same video came out at about 173 px.

## Videos that must not change

| Video | Angle | Today | Stack would give | Gain in score | Result |
|---|---|---|---|---|---|
| Bench, tripod (23372) | 6 to 9 | 214 | 215 | 0.01 | today's stays |
| Deadlift 250 kg (22778) | 5 to 6 | 247 | 152 (a small plate) | big | today's stays: not at an angle |
| Squat 220 kg (22587) | 11 to 12 | 158 | 143 | 0.02 | today's stays |
| Bench at an angle, 2 plates (22783) | 25 | 253 | 253 | 0.005 | today's stays |

## Drawn stacks with a known size

54 cases: 1 to 3 plates and a small one, 20 to 40 degrees, camera level or 10 degrees down, 12 frames, drawn into real gym pictures. With a gain of 0.03 or more (8 cases) the average error went from 5.4% to 0.7%, never worse than one oval. In the other 46 today's size stays, about 3% too big on average, up to 6%.

With **one** frame instead of 12 the stack is often wrong (up to 17%). It needs all frames together. On a flat grey background every score is 1.00 and the test says nothing: draw the background with texture.
