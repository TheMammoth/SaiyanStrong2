## Prompt 0: Read the code first, change nothing

```
Before writing any code, read my VBT feature and give me a short summary. Do not change any files in this step.

I want to replace HSV colour-marker tracking in the VIDEO UPLOAD flow with markerless tracking:
template matching on the plate hub, plus camera-motion compensation from background features.
The live-camera flow stays as it is for now.

Find and summarise:
1. How uploaded videos are decoded today: MediaMetadataRetriever, MediaCodec or something else?
   Which frame size and pixel format do we get, and do we use real frame timestamps or index/fps?
2. Where VideoRepDetector, LiftPhaseDetector, the Savitzky-Golay filter and the
   pixel-to-meter calibration live. What does each one expect as input (data classes and units)?
3. Where the HSV tracker plugs into the pipeline, so a new tracker can replace it behind the same interface.
4. How the bar path overlay on the ExoPlayer view gets its points.
5. Whether OpenCV is already a dependency.

Then list your open questions and a step-by-step plan. Wait for my OK before coding.
```

---

## Prompt 1: OpenCV and frame decoding

```
Add OpenCV to the project and build a frame source for uploaded videos.

1. Add the OpenCV Android SDK from Maven Central (org.opencv:opencv, latest 4.x or newer).
   Initialise it once with OpenCVLoader.initLocal(). Provide it through Hilt if that fits our DI setup.
   Check that it builds for arm64-v8a and armeabi-v7a, and tell me how much the APK size grows.

2. Create `VideoFrameSource` in the data layer:
   - Decode with MediaCodec (not MediaMetadataRetriever.getFrameAtTime, which is too slow)
     and emit frames as a Flow<AnalysisFrame>.
   - AnalysisFrame(index: Int, timestampUs: Long, gray: Mat, width: Int, height: Int)
   - Downscale so the LONG side is 1280 px (4K portrait 2160x3840 becomes 720x1280).
     Keep the scale factor so points can be mapped back to the original video.
   - Apply the video's rotation metadata so portrait videos come out upright.
   - Use the REAL presentation timestamp of every frame. Phone videos are often variable frame rate.
     Never compute time as index / fps.
   - Release every Mat after use. Run everything on Dispatchers.Default and support cancellation.

3. Add a unit test that decodes a short test clip and checks the frame count, the timestamps
   (strictly increasing) and the output size.
```

---

## Prompt 2: Plate hub tracker (replaces HSV)

```
Create `PlateHubTracker` behind the same tracker interface the HSV tracker uses today.

Input: the frames from VideoFrameSource, plus one tap point (the plate centre) on a reference frame
the user chooses. Output per frame: TrackPoint(timestampUs, xImg, yImg, confidence).

Algorithm:
1. On the reference frame, apply GaussianBlur 5x5, then cut a square template centred on the tap.
   Half-size r = 0.65 * plateRadiusPx (plateRadiusPx comes from Prompt 4; until it exists, use 0.09 * frame width).
2. For every frame (forwards from the reference frame, then backwards to the start of the video):
   - Blur the frame the same way.
   - Search only a window around the previous position: previous point ± (r + searchMargin),
     with searchMargin = 0.9 * plateRadiusPx at 30 fps (scale it with the real frame interval).
   - Run Imgproc.matchTemplate with TM_CCOEFF_NORMED, then minMaxLoc.
   - Refine to sub-pixel with a parabola fit through the peak and its two neighbours, in x and in y separately.
   - confidence = the peak correlation score.
3. Keep the ORIGINAL template. Do not update it every frame (that causes drift).
   If confidence < 0.55: mark the point as LOST, double the search window for the next frame,
   and after 5 lost frames stop and report a tracking failure.
4. Points with confidence < 0.55 are interpolated later. Never use them for velocity peaks.

On the test video, scores stay around 0.72–1.0 through the lift because the plate rotates a little.
Write the tracker so it is easy to unit test with a synthetic moving circle image.
```

---

## Prompt 3: Camera-motion compensation

```
Create `CameraMotionCompensator`. Hand-held phones move. Without this step,
phone shake shows up as bar speed.

For each frame:
1. Detect ORB features (nFeatures = 2000) using a BACKGROUND MASK that excludes the lifter and the bar:
   mask out a vertical band centred on the plate's x position, 3 plate diameters wide, over the full image height.
   Everything else (ceiling, walls, rack, floor at the sides) counts as background.
2. Match against the reference frame's features with BFMatcher(NORM_HAMMING, crossCheck = true).
   Keep the best 500 matches.
3. Calib3d.findHomography(current -> reference, RANSAC, 3.0). Count the inliers.
4. Map the frame's hub point into reference-frame coordinates with Core.perspectiveTransform.
   This compensated point is the one that goes to the rest of the pipeline.
5. If inliers < 30: use the last good homography and flag the frame as LOW_STABILITY.
   If more than 20% of the lift's frames are LOW_STABILITY, show a warning in the result:
   "The camera moved too much — use a fixed phone next time."

Performance: ORB is the slowest step. Compute features for the reference frame once.
If total analysis time for a 20 s clip exceeds 30 s on my phone, run ORB every 2nd frame and
interpolate the homography between those frames. Log the timing of each stage so we can measure it.
```

---

## Prompt 4: Scale from the plate (no manual calibration)

```
Replace the manual pixel-to-meter calibration in the upload flow with a scale taken from the plate.

1. After the user taps the plate centre, run Imgproc.HoughCircles in a region around the tap
   (radius range 0.08–0.30 of the frame width) and pick the circle whose centre is closest to the tap.
   Draw it on screen. The user can drag its edge to fix it if it's wrong.
2. Plate diameter setting: default 45 cm (20/25 kg plates and bumpers). Let the user change it for
   smaller plates. Save the last value in DataStore.
3. metersPerPixel = plateDiameterMeters / circleDiameterPx, measured on the reference frame.
   Use the HORIZONTAL diameter: the camera is often a bit above the bar, so the plate looks slightly oval.
4. Show the scale in the debug overlay, e.g. "1 px = 1.2 mm".
```

---

## Prompt 5: Signal processing and metrics

```
Connect the compensated track to the existing smoothing, rep detection and metrics.

1. Convert to metres, with UP POSITIVE:
   y_m = -(yRef - yRefFloor) * metersPerPixel, and the same for x (no sign flip).
   yRefFloor = the median y over the stationary period before the rep, taken from LiftPhaseDetector.
2. Resample to a uniform time grid at the video's median frame interval (linear interpolation over the
   real timestamps), and interpolate the LOST points.
3. Savitzky-Golay: polynomial order 2, window ≈ 0.3 s (9 samples at 30 fps; always odd). Use it for both
   position and velocity (the derivative form). Reuse our existing SG implementation.
4. Rep detection: feed the new signal into VideoRepDetector. Do not rewrite it, only check that the
   noise-floor calibration still works with this signal.
5. Metrics per rep (add them to the existing RepMetrics if it exists):
   - liftOff: first sample where height > 0.5 cm after the stationary period
   - concentricEnd: first sample after the peak velocity where v < 0.05 m/s
   - rom = height at concentricEnd; fullLockout = max height before the eccentric
   - meanConcentricVelocity = rom / (concentricEnd - liftOff)
   - peakVelocity and the height where it happens
   - stickingPoint: minimum velocity between the first velocity peak and concentricEnd,
     searched only in the first 60% of that span; report its velocity and height
   - secondPeak (after the sticking point), with height
   - horizontal drift: min and max x relative to lift-off. Add a "lifter faces left/right" toggle
     so the result can say "towards the body" or "away from the body".
   - eccentric duration and peak eccentric speed
6. Keep the full time series (t, height, velocity, x) in Room with the rep, so charts can be redrawn later.
```

---

## Prompt 6: Overlay, UI flow and regression test

```
Finish the upload flow and add a regression test.

UI flow (Compose):
1. Pick a video, then show the frame scrubber. The user picks a frame where the bar is still on the floor
   and taps the plate centre. The detected plate circle is shown (Prompt 4); the user confirms.
2. Analysis screen with a progress bar (frames processed / total) and a Cancel button.
3. Result: the ExoPlayer overlay draws the bar path in the CURRENT frame's coordinates
   (apply the inverse of that frame's homography to the reference-frame points).
   Draw the concentric part in the theme's primary colour (6 px) and the eccentric part in a second colour (4 px).
   Add a live readout box: Speed, Height, and after the rep: Average, Peak, ROM.
4. Under the video: two stacked charts sharing one time axis — height (cm) on top, velocity (m/s) below.
   Mark the peak, the sticking point and the second peak. Never put both on one chart with two y-axes.
5. The existing shareable rep card generator gets the new metrics.

Regression test (instrumented, using the file 22778.mp4 placed in androidTest assets;
tap point = plate hub at (1222, 3430) in original 4K pixels at t = 3.0 s; plate diameter 45 cm):
   - rom 57 cm ± 3
   - meanConcentricVelocity 0.28 m/s ± 0.03
   - peakVelocity 0.39 m/s ± 0.04, at 19 cm ± 4
   - sticking point at 34 cm ± 5
   - exactly 1 rep detected
Report the measured analysis time on a real device.
```

---

## Prompt 7 (later, Coach tier only): coaching text with the Claude API

```
Add an optional "Coach summary" for Coach-tier users only.

1. Create a Supabase edge function `vbt-summary`. It receives the rep metrics JSON
   (no video, no personal data), the lift type, the load in kg and the RPE the user logged.
   It calls the Anthropic Messages API with the key stored as a Supabase secret (never in the app).
2. The prompt asks for 4–6 short sentences: what the speed says about the RPE, where the sticking point is,
   what the bar path says, and one accessory or variation to target the weak point. Metric units only.
3. Cache the answer in Room per rep so the same rep is never sent twice.
   Rate-limit to 30 summaries per user per day.
4. Show it in a card under the charts. If the call fails, hide the card. The rest of the result must
   never depend on it.
```
