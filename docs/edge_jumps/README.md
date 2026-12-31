# Edge jumps in the bar track

`deadlift_250_track.csv`: debug CSV of a real 250 kg deadlift (30 fps, one rep). Test data.

## What goes wrong

On 8 frames the plate outline jumps about 2.2 cm up for one or two frames, then comes back:

| t (ms) | edgeScore |
|---|---|
| 9666, 9766, 9866, 9966 (lift) | 0.723, 0.721, 0.713, 0.705 |
| 12398, 12432, 12632, 12732 (lowering) | 0.725, 0.724, 0.702, 0.703 |

- The frames around them score 0.98 to 1.00.
- `EdgeFollower.COVERED_BELOW` is 0.7, so all 8 are just good enough to be accepted.
- `TrackGate` allows 3 m/s, so it lets them through too.
- `xOther, yOther` (template match) stays right on all 8. Its distance to the edge place suddenly changes by 2.1 to 2.3 cm.
  No other frame in the file changes by more than 0.6 cm (compared with the median of 7 frames before and 7 after).
- The bar bounces on the floor at 13198 to 13465. Edge and template agree there: that is real movement and must stay.

## Numbers of the lift (separate Python calculation, the 8 frames replaced by a straight line)

| | with the jumps | without |
|---|---|---|
| Peak, SG today | 0.360 m/s | 0.358 m/s |
| Peak, Butterworth 4 / 5 / 6 Hz | 0.378 / 0.397 / 0.414 | 0.365 / 0.367 / 0.367 |
| Height of the peak | about 34 cm | about 17 cm |
| Slowest place in the middle | hidden | about 0.29 m/s at 29 cm |
| Second peak | wrong (0.03 m/s at 53 cm) | about 0.34 m/s at 42 to 43 cm |
