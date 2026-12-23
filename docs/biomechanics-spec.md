# SaiyanStrong — Biomechanics Visualizer
## Product Specification v1.0

**Author:** Orest  
**Status:** Draft — ready for implementation  
**Target:** SaiyanStrong Android app (Kotlin, MVVM + Clean Architecture, Hilt, Jetpack Compose)  
**Scope:** MVP Phase 1 (Weeks 1–3) + Phase 2 roadmap

---

## 1. Problem Statement

Every powerlifting coaching cue assumes a "standard" body. It doesn't exist.
A lifter with long femurs and a short torso mechanically cannot squat like a lifter 
with short femurs and a long torso — and no amount of coaching will change that. 
The result is lifters who feel like they're doing something wrong when the problem 
is that the advice was never meant for their body.

No powerlifting app currently addresses this. SaiyanStrong will be the first.

---

## 2. Feature Goal

Give lifters a visual, interactive way to understand how their body proportions 
determine their optimal squat and deadlift mechanics — without requiring them to 
know biomechanics terminology, measure their limbs with a tape, or receive 
one-size-fits-all coaching cues.

**What it is:** A proportion-aware stickman animator that shows how different 
body structures move through compound lifts differently.

**What it is NOT:** A coaching prescription tool. The app shows mechanics, 
not instructions. Design language throughout must reflect this distinction.

---

## 3. Design Language Policy (Non-Negotiable)

Every label, tooltip, and description in this feature must use mechanical 
language, never prescriptive language.

| ❌ Never say | ✅ Always say |
|---|---|
| "You should squat like this" | "This proportion produces this torso angle" |
| "Your correct stance is..." | "Lifters with this structure typically find..." |
| "Fix your form by..." | "Notice how the bar path changes when..." |
| "You have long femurs" | "Select the proportion that feels most like yours" |

Add a one-time disclaimer on first open:  
> *"This tool shows how body proportions affect movement mechanics. It is not 
> medical or coaching advice. Consult a qualified coach for individual programming."*

---

## 4. Body Proportion Archetypes (MVP)

Phase 1 uses **4 fixed archetypes** — no continuous sliders. This eliminates the 
need for real-time inverse kinematics solving and ships in 3 weeks instead of 3 months.

### Archetype Definitions

| ID | Name | Femur/Tibia | Torso | Hip Width | Common in |
|---|---|---|---|---|---|
| A | `LONG_FEMUR` | Femur long (>54% of leg), tibia average | Short | Average | Tall lifters, long-legged builds |
| B | `SHORT_FEMUR` | Femur short (<46% of leg), tibia average | Long | Average | Stocky builds, "built to squat" |
| C | `PROPORTIONAL` | Femur/tibia balanced | Medium | Average | Statistical average proportions |
| D | `WIDE_HIP` | Average femur | Average | Wide (hip:shoulder > 0.85) | Common in female lifters; affects deadlift setup significantly |

Each archetype stores precomputed joint angle keyframes for:
- Squat: STANDING → DESCENT_MID → PARALLEL → BOTTOM
- Deadlift: SETUP → FIRST_PULL → KNEE_PASS → LOCKOUT

### Per-Archetype Content (required for each)

Each archetype × lift combination ships with:
1. **4 keyframe poses** (joint angles — see Section 7)
2. **3 mechanical facts** (what changes vs the "standard" model)
3. **1 stance cue** (the single most actionable adjustment)
4. **1 common mistake** (the coaching cue that doesn't apply to this archetype)

Content is defined in a JSON asset file — not hardcoded in Kotlin — so it can 
be updated without an app release.

---

## 5. User Flow

```
ENTRY POINTS:
  Bottom nav "Body" tab  (new tab, icon: figure/person outline)
  OR Coach tier: athlete profile → "View Biomechanics"

─────────────────────────────────────────────────────────

SCREEN 1 — ARCHETYPE SELECTION
  Header: "How is your body built?"
  Subheader: "Pick the proportion that feels most like yours. 
              You can change this anytime."

  4 cards displayed in a 2×2 grid:
  ┌─────────────┐  ┌─────────────┐
  │  [figure A] │  │  [figure B] │
  │ Long Femur  │  │ Short Femur │
  │             │  │             │
  │"Long legs,  │  │"Compact     │
  │ shorter     │  │ legs, longer│
  │ torso"      │  │ torso"      │
  └─────────────┘  └─────────────┘
  ┌─────────────┐  ┌─────────────┐
  │  [figure C] │  │  [figure D] │
  │Proportional │  │  Wide Hip   │
  │             │  │             │
  │"Balanced    │  │"Wider hip   │
  │ proportions"│  │ relative to │
  │             │  │ shoulders"  │
  └─────────────┘  └─────────────┘

  Each card shows a static standing stickman 
  silhouette with the proportions exaggerated 
  clearly (not subtly).

  [Not sure? Compare all four →] 
  → opens a 4-up comparison view at PARALLEL depth

─────────────────────────────────────────────────────────

SCREEN 2 — LIFT SELECTOR
  After archetype tap:
  "Now pick a lift to explore"
  [Squat]  [Deadlift]
  (Phase 2: [Bench] [OHP])

─────────────────────────────────────────────────────────

SCREEN 3 — MAIN VISUALIZER
  ┌─────────────────────────────────┐
  │  [← Back]   Long Femur · Squat  │
  │                                 │
  │                                 │
  │      [stickman animation]       │  ← 60% of screen height
  │                                 │
  │                                 │
  │  ◀━━━━━━━━━━━━━━━━━━━━━━━━━▶   │  ← scrub slider
  │  STANDING         BOTTOM        │
  │                                 │
  │ ─────────────────────────────── │
  │ What's happening mechanically:  │
  │                                 │
  │ • Forward torso lean is greater │  ← 3 mechanical facts
  │   than standard. This is        │    scrollable card
  │   structurally necessary, not   │    below the animation
  │   a form error.                 │
  │                                 │
  │ • Knee travel is more forward   │
  │   to keep the bar over mid-foot.│
  │                                 │
  │ • Hip crease reaches parallel   │
  │   later in the descent arc.     │
  │                                 │
  │ ─────────────────────────────── │
  │ Common cue that doesn't apply:  │
  │ "Keep your torso upright"       │
  │ → With long femurs, an upright  │
  │   torso moves the bar forward   │
  │   of mid-foot. The lean is the  │
  │   solution, not the problem.    │
  │                                 │
  │ ─────────────────────────────── │
  │ [Compare with another build →]  │
  └─────────────────────────────────┘

─────────────────────────────────────────────────────────

SCREEN 4 — COMPARE MODE (optional, from Screen 3 button)
  Side-by-side: selected archetype vs any other archetype
  Both animated, synchronized scrub slider controls both
  Same phase position shown simultaneously
  Useful for coaches showing athletes why two people lift differently

─────────────────────────────────────────────────────────

PHASE 2 ONLY — VBT INTEGRATION SCREEN
  "Your bar path vs your model"
  Shows: stickman expected bar path (from archetype) 
         overlaid with actual recorded bar path (from VBT session)
  Entry: post-rep VBT analysis screen → "Compare to model" button
```

---

## 6. Stickman Design Spec

### Visual Style
- Minimalist, clean — NOT cartoon, NOT realistic anatomy
- Joint dots: filled circles, 8dp radius
- Limb segments: rounded stroke lines, 4dp stroke
- Color scheme:
  - Default body: `#E0E0E0` (light grey on dark background)
  - Active joint (currently moving in animation): `#F5C842` (gold — matches SaiyanStrong accent)
  - Bar: `#888888` with end caps in archetype accent color
  - Floor line: `#444444` dashed
- Background: app dark background (`#1A1A1A`), no grid

### Skeleton Node Map

```
         HEAD (circle, r=12dp)
           │
        NECK_BASE
       ╱         ╲
  L_SHOULDER   R_SHOULDER
      │               │
  L_ELBOW         R_ELBOW
      │               │
  L_WRIST         R_WRIST ← hands on bar
           ╲   ╱
            BAR (horizontal line between wrists)
        HIP_CENTER
       ╱           ╲
  L_HIP           R_HIP
    │                 │
  L_KNEE           R_KNEE
    │                 │
  L_ANKLE          R_ANKLE
    │                 │
  L_TOE            R_TOE
```

Node count: 17 body nodes + 1 bar node = 18 total  
Store as `List<StickmanNode>` where each node is `(id, x: Float, y: Float)` 
in normalized coordinates [0.0, 1.0] relative to the canvas.

### Segment Rendering Order (back to front)
1. Floor line
2. Bar
3. Right leg segments
4. Left leg segments  
5. Torso
6. Right arm segments
7. Left arm segments
8. Head
9. Joint dots (all, on top)

---

## 7. Animation System

### Keyframe Data Structure

```kotlin
data class StickmanKeyframe(
    val phase: LiftPhase,          // STANDING, DESCENT_MID, PARALLEL, BOTTOM (squat)
    val nodes: List<NodePosition>  // 18 node positions in normalized coords
)

data class NodePosition(
    val id: NodeId,
    val x: Float,  // 0.0 = left edge, 1.0 = right edge of canvas
    val y: Float   // 0.0 = top, 1.0 = bottom of canvas
)

data class ArchetypeAnimation(
    val archetype: Archetype,
    val lift: LiftType,
    val keyframes: List<StickmanKeyframe>,  // ordered by lift phase
    val mechanicalFacts: List<String>,      // 3 items
    val stanceCue: String,                  // 1 item
    val irrelevantCue: String               // 1 coaching cue that doesn't apply
)
```

### Interpolation

Between keyframes, interpolate ALL node positions using `LinearInterpolator` 
as the baseline. For joints that rotate (knees, hips), apply 
`AccelerateDecelerateInterpolator` to make the motion feel less mechanical.

```kotlin
fun interpolateKeyframes(
    fromFrame: StickmanKeyframe,
    toFrame: StickmanKeyframe,
    progress: Float  // 0.0 to 1.0 from scrub slider
): List<NodePosition> {
    return fromFrame.nodes.zip(toFrame.nodes).map { (from, to) ->
        NodePosition(
            id = from.id,
            x = lerp(from.x, to.x, progress),
            y = lerp(from.y, to.y, progress)
        )
    }
}
```

The scrub slider maps its value across ALL keyframe segments:
- 4 keyframes = 3 segments
- Slider [0.0, 1.0] → segment index + local progress within that segment

### Keyframe Values (Phase 1 hand-computed)

These are the joint angles Orest must define per archetype. 
Values below are starting approximations — validate visually, adjust:

**LONG_FEMUR · Squat**

| Phase | Hip Angle | Knee Angle | Torso Angle (from vert.) |
|---|---|---|---|
| STANDING | 180° | 180° | 5° |
| DESCENT_MID | 130° | 120° | 35° |
| PARALLEL | 95° | 95° | 55° |
| BOTTOM | 80° | 80° | 60° |

**SHORT_FEMUR · Squat**

| Phase | Hip Angle | Knee Angle | Torso Angle |
|---|---|---|---|
| STANDING | 180° | 180° | 5° |
| DESCENT_MID | 125° | 110° | 20° |
| PARALLEL | 90° | 85° | 30° |
| BOTTOM | 75° | 75° | 32° |

**PROPORTIONAL · Squat**

| Phase | Hip Angle | Knee Angle | Torso Angle |
|---|---|---|---|
| STANDING | 180° | 180° | 5° |
| DESCENT_MID | 128° | 115° | 27° |
| PARALLEL | 92° | 90° | 42° |
| BOTTOM | 78° | 78° | 45° |

*(Convert angles to normalized (x,y) node coordinates using the limb segment 
lengths defined per archetype before storing in keyframe files.)*

---

## 8. Data Architecture

### Asset File (JSON — not hardcoded)

```
app/src/main/assets/biomechanics/
    archetypes.json          ← archetype definitions + content
    keyframes_squat.json     ← all 4 archetypes × squat keyframes
    keyframes_deadlift.json  ← all 4 archetypes × deadlift keyframes
```

This means content updates ship without app releases.  
Parse once at feature entry, cache in ViewModel.

### Domain Layer

```
domain/biomechanics/
    model/
        Archetype.kt          ← enum: LONG_FEMUR, SHORT_FEMUR, PROPORTIONAL, WIDE_HIP
        LiftType.kt           ← enum: SQUAT, DEADLIFT (Phase 2: BENCH, OHP)
        StickmanKeyframe.kt
        ArchetypeAnimation.kt
        NodeId.kt             ← enum of 18 skeleton nodes
    repository/
        BiomechanicsRepository.kt     ← interface
        BiomechanicsRepositoryImpl.kt ← loads from assets/
    usecase/
        GetArchetypeAnimationUseCase.kt
        GetArchetypeComparisonUseCase.kt
```

### Presentation Layer

```
ui/biomechanics/
    archetype/
        ArchetypeSelectionFragment.kt (or Composable)
        ArchetypeSelectionViewModel.kt
    visualizer/
        BiomechanicsVisualizerFragment.kt
        BiomechanicsVisualizerViewModel.kt
        StickmanCanvasView.kt         ← custom View, does all drawing
        StickmanRenderer.kt           ← pure drawing logic, no Android View deps
    compare/
        CompareVisualizerFragment.kt
        CompareVisualizerViewModel.kt
```

---

## 9. StickmanCanvasView Implementation Contract

This is the single most complex class. Define its contract before implementing:

```kotlin
class StickmanCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    // Set the nodes to render — triggers invalidate()
    fun setNodes(nodes: List<NodePosition>)
    
    // Set canvas dimensions reference (camera/video size)
    // Nodes are in normalized [0,1] coords; this maps to actual canvas px
    fun setCanvasSize(widthPx: Int, heightPx: Int)
    
    // Highlight a specific joint (turns it gold)
    fun setActiveJoint(nodeId: NodeId?)
    
    // Toggle bar rendering
    fun showBar(visible: Boolean)
    
    // All Paint objects pre-allocated in init{} — zero allocations in onDraw
    // Canvas size obtained from onSizeChanged, not constructor
}
```

`StickmanRenderer` is a pure Kotlin object (no View/Context dependencies) 
that takes a `Canvas`, a `List<NodePosition>`, and draw parameters, and 
produces the drawing. This makes it testable and reusable for the 
rep card share image.

---

## 10. Phase 1 MVP Scope (Weeks 1–3)

### In Scope
- [ ] 4 archetypes defined with keyframe data
- [ ] Squat animation only (deadlift: Phase 1.5 if time allows)
- [ ] Scrub slider interaction
- [ ] Mechanical facts + stance cue cards
- [ ] Archetype selection screen
- [ ] Compare mode (side-by-side, same slider controls both)
- [ ] Archetype preference saved to DataStore (persists across sessions)
- [ ] First-run disclaimer
- [ ] "Body" tab added to bottom navigation

### Out of Scope (Phase 2)
- [ ] Continuous proportion sliders (requires IK solver)
- [ ] VBT bar path overlay integration
- [ ] Bench press / OHP lifts
- [ ] Coach tier: per-athlete archetype assignment
- [ ] Femur-ratio slider (single continuous variable — first slider to add)
- [ ] Share/export the visualization

---

## 11. Phase 2 Roadmap

### Phase 2A — Single Continuous Slider (Femur Ratio)
Add one slider: femur ratio (short ↔ long).  
Implementation: interpolate between `SHORT_FEMUR` and `LONG_FEMUR` keyframes 
using the slider value as the blend factor. No IK solver needed.  
This gives the "interactive" feel with bounded complexity.

```kotlin
fun blendArchetypes(
    a: ArchetypeAnimation,  // SHORT_FEMUR
    b: ArchetypeAnimation,  // LONG_FEMUR  
    t: Float,               // slider 0.0 → 1.0
    phase: LiftPhase
): List<NodePosition> {
    val framesA = a.keyframes.first { it.phase == phase }.nodes
    val framesB = b.keyframes.first { it.phase == phase }.nodes
    return framesA.zip(framesB).map { (na, nb) ->
        NodePosition(na.id, lerp(na.x, nb.x, t), lerp(na.y, nb.y, t))
    }
}
```

### Phase 2B — VBT Bar Path Integration

This is the long-term differentiator. No other product can do this because 
no other product has both the biomechanics model AND the tracking data.

Entry point: post-rep VBT analysis screen  
Button: "Compare to your model"

What it shows:
- Stickman archetype animation plays alongside (or behind) the bar path 
  recorded in the VBT session
- Archetype expected bar path: derived from the wrist/bar node positions 
  across keyframes → a smooth curve
- Actual recorded bar path: from VBT TrackedFrame centroid list → the curve 
  Orest already draws in the VBT replay screen
- Gap between curves: highlighted in yellow where they diverge significantly 
  (threshold: >3cm deviation)

The gap IS the insight:
- Bar drifts forward of model → too much forward lean for this archetype
- Bar drifts backward → not enough hip hinge
- Model and actual match closely → mechanics are well-aligned with structure

Label the gap: "Your bar drifted Xcm forward of your model at this point."  
No prescription. The coach interprets it.

### Phase 2C — Coach Tier Integration

Coaches can assign archetypes to athletes from the athlete management screen.  
Athletes see their coach-assigned archetype as the default in the visualizer.  
Coaches can compare two athletes' archetypes side-by-side in a coaching session view.

---

## 12. Claude Code Implementation Prompts

### Prompt 1 — Data Layer

```
In my Android SaiyanStrong app (Kotlin, Clean Architecture, Hilt),
create the biomechanics feature data layer.

Task:
1. Create the following in domain/biomechanics/model/:
   - Archetype.kt: enum LONG_FEMUR, SHORT_FEMUR, PROPORTIONAL, WIDE_HIP
   - LiftType.kt: enum SQUAT, DEADLIFT
   - NodeId.kt: enum with 18 nodes: HEAD, NECK_BASE, L_SHOULDER, R_SHOULDER,
     L_ELBOW, R_ELBOW, L_WRIST, R_WRIST, HIP_CENTER, L_HIP, R_HIP,
     L_KNEE, R_KNEE, L_ANKLE, R_ANKLE, L_TOE, R_TOE, BAR
   - NodePosition.kt: data class(id: NodeId, x: Float, y: Float)
   - StickmanKeyframe.kt: data class(phase: LiftPhase, nodes: List<NodePosition>)
     where LiftPhase enum is: STANDING, DESCENT_MID, PARALLEL, BOTTOM (squat)
                          and: SETUP, FIRST_PULL, KNEE_PASS, LOCKOUT (deadlift)
   - ArchetypeAnimation.kt: data class(archetype, lift, keyframes,
     mechanicalFacts: List<String>, stanceCue: String, irrelevantCue: String)

2. Create assets/biomechanics/keyframes_squat.json with the structure:
   [
     {
       "archetype": "LONG_FEMUR",
       "lift": "SQUAT",
       "keyframes": [
         { "phase": "STANDING", "nodes": [...] },
         { "phase": "DESCENT_MID", "nodes": [...] },
         { "phase": "PARALLEL", "nodes": [...] },
         { "phase": "BOTTOM", "nodes": [...] }
       ],
       "mechanicalFacts": ["...", "...", "..."],
       "stanceCue": "...",
       "irrelevantCue": "..."
     },
     ... (repeat for SHORT_FEMUR, PROPORTIONAL, WIDE_HIP)
   ]
   
   Populate with placeholder node positions (all nodes at 0.5, 0.5) 
   for now — the actual values will be set manually after visual testing.

3. Create BiomechanicsRepository interface and impl that:
   - Loads and parses the JSON asset on first call
   - Caches the result in memory (no re-parse on subsequent calls)
   - Exposes: suspend fun getAnimation(archetype, lift): ArchetypeAnimation
   - Exposes: fun getSupportedArchetypes(): List<Archetype>
   - Use Moshi or kotlinx.serialization for JSON parsing (check which 
     is already in the project)

4. Bind the repository in a Hilt module as a singleton.

Do not create any UI yet.
```

### Prompt 2 — StickmanCanvasView

```
In my Android SaiyanStrong app, create the StickmanCanvasView custom View
for the biomechanics visualizer.

Context:
- Nodes are in normalized [0.0, 1.0] coordinates (x=0 left, y=0 top)
- 18 nodes defined in NodeId enum (see domain/biomechanics/model/NodeId.kt)
- Segments connect specific node pairs (see skeleton map in spec)

Task:
1. Create ui/biomechanics/visualizer/StickmanRenderer.kt as a pure Kotlin 
   object (zero Android View or Context dependencies):
   
   object StickmanRenderer {
     fun draw(
       canvas: Canvas,
       nodes: List<NodePosition>,
       canvasWidthPx: Float,
       canvasHeightPx: Float,
       activeJoint: NodeId?,
       paints: StickmanPaints  // pre-allocated paint objects
     )
   }
   
   Draw order: floor line → bar → right leg → left leg → torso → 
   right arm → left arm → head → all joint dots
   
   Segment pairs (from → to):
   NECK_BASE→HEAD, NECK_BASE→L_SHOULDER, NECK_BASE→R_SHOULDER,
   NECK_BASE→HIP_CENTER,
   L_SHOULDER→L_ELBOW, L_ELBOW→L_WRIST, L_WRIST→BAR,
   R_SHOULDER→R_ELBOW, R_ELBOW→R_WRIST, R_WRIST→BAR,
   HIP_CENTER→L_HIP, HIP_CENTER→R_HIP,
   L_HIP→L_KNEE, L_KNEE→L_ANKLE, L_ANKLE→L_TOE,
   R_HIP→R_KNEE, R_KNEE→R_ANKLE, R_ANKLE→R_TOE
   
   BAR is rendered as a horizontal line between L_WRIST and R_WRIST 
   (extend 20dp beyond each wrist for the bar ends).

2. Create StickmanPaints.kt: a class that pre-allocates all Paint objects 
   in its constructor (called once, reused forever):
   - limbPaint: stroke 4dp, color #E0E0E0, ROUND cap
   - barPaint: stroke 6dp, color #888888, ROUND cap
   - jointPaint: fill, color #E0E0E0
   - activeJointPaint: fill, color #F5C842 (gold)
   - floorPaint: stroke 1dp, color #444444, DASHED (DashPathEffect 8dp on, 4dp off)

3. Create ui/biomechanics/visualizer/StickmanCanvasView.kt:
   - Extends View
   - Holds current nodes list and activeJoint
   - Creates StickmanPaints in init{}
   - In onSizeChanged: store width/height as Float fields
   - In onDraw: delegate entirely to StickmanRenderer.draw()
   - Exposes: fun setNodes(nodes: List<NodePosition>) → stores + invalidate()
   - Exposes: fun setActiveJoint(nodeId: NodeId?) → stores + invalidate()
   - ZERO object allocation in onDraw or setNodes — pre-allocate everything

4. Write a unit test for StickmanRenderer that:
   - Creates a mock Canvas
   - Passes 18 nodes all at position (0.5f, 0.5f)
   - Verifies drawLine is called exactly the expected number of times 
     (count the segment pairs above)
   - Verifies no exceptions thrown with null activeJoint
```

### Prompt 3 — Visualizer Screen

```
In my Android SaiyanStrong app, create the main biomechanics visualizer 
screen that combines the StickmanCanvasView with a scrub slider and 
mechanical facts cards.

Context:
- StickmanCanvasView exists at ui/biomechanics/visualizer/StickmanCanvasView.kt
- BiomechanicsRepository is injectable via Hilt
- ArchetypeAnimation contains keyframes List<StickmanKeyframe> and 
  mechanicalFacts, stanceCue, irrelevantCue strings

Task:
1. Create BiomechanicsVisualizerViewModel (Hilt ViewModel):
   - Injected: GetArchetypeAnimationUseCase, SavedStateHandle
   - Receives archetype: Archetype and lift: LiftType from nav args
   - Loads ArchetypeAnimation on init
   - Exposes StateFlow<VisualizerUiState> where:
     data class VisualizerUiState(
       val nodes: List<NodePosition> = emptyList(),
       val mechanicalFacts: List<String> = emptyList(),
       val stanceCue: String = "",
       val irrelevantCue: String = "",
       val isLoading: Boolean = true,
       val sliderProgress: Float = 0f   // 0.0 = standing, 1.0 = bottom
     )
   - fun onSliderChanged(progress: Float):
     - Determines which keyframe segment [progress] falls in
     - Interpolates node positions between surrounding keyframes
     - Updates nodes in UiState
     
   Interpolation logic:
     val segmentCount = keyframes.size - 1
     val globalT = progress * segmentCount
     val segmentIndex = globalT.toInt().coerceIn(0, segmentCount - 1)
     val localT = globalT - segmentIndex
     val fromFrame = keyframes[segmentIndex]
     val toFrame = keyframes[segmentIndex + 1]
     // lerp all node positions between fromFrame and toFrame using localT

2. Create BiomechanicsVisualizerFragment (or Composable — match existing 
   UI pattern in the project):
   
   Layout (top to bottom):
   - Toolbar: back button, title "{ArchetypeName} · {LiftName}"
   - StickmanCanvasView: weight=1, fills available space above slider
   - Scrub Slider (Material3 Slider): 0.0 to 1.0, step=0.001
     Label left: "Standing"   Label right: "Bottom"
   - ScrollView containing:
     - Section header: "What's happening mechanically"
     - 3 fact cards (MaterialCardView, each with bullet text)
     - Section header: "Coaching cue that doesn't apply here"
     - 1 card with irrelevantCue text in italic
     - Section header: "Try this instead"
     - 1 card with stanceCue text
     - [Compare with another build →] button at bottom

3. Slider → ViewModel wiring:
   - slider.addOnChangeListener { _, value, _ → viewModel.onSliderChanged(value) }
   - Collect UiState.nodes → stickmanView.setNodes(nodes)
   - On fragment start, call viewModel.onSliderChanged(0f) to render 
     STANDING position immediately

4. Navigation: add this fragment to the nav graph, accepting 
   archetype: String and lift: String as arguments (serialize enums as strings).
```

### Prompt 4 — Archetype Selection Screen

```
In my Android SaiyanStrong app, create the archetype selection screen 
that is the entry point to the biomechanics visualizer.

Task:
1. Create ArchetypeSelectionFragment showing 4 archetype cards in a 2×2 grid 
   (use a 2-column RecyclerView or a 2×2 GridLayout — match existing patterns).
   
   Each card contains:
   - Static stickman at STANDING position for that archetype (use StickmanCanvasView)
   - Archetype name (e.g., "Long Femur")
   - One-line description (e.g., "Long legs, shorter torso")
   - Card is fully tappable (ripple effect)

2. Above the grid:
   - Header: "How is your body built?"
   - Subheader: "Pick the proportion that feels most like yours. 
     You can change this anytime."

3. Below the grid:
   - "Not sure? Compare all four →" TextButton
     → navigates to CompareFragment (create as stub for now if not built)

4. On card tap:
   - Navigate to LiftSelectionFragment (simple 2-button screen: [Squat] [Deadlift])
   - Pass selected Archetype as nav arg
   - Save selected Archetype to DataStore so it persists across sessions 
     (key: "selected_archetype", default: PROPORTIONAL)

5. Load saved archetype preference on screen open — pre-select that card 
   with a visual indicator (colored border, checkmark overlay).

6. First-run: on the very first open of this screen (check DataStore flag 
   "biomechanics_disclaimer_shown"), show a Dialog before the screen renders:
   Title: "About this tool"
   Body: "This tool shows how body proportions affect movement mechanics. 
          It is not medical or coaching advice. Consult a qualified coach 
          for individual programming."
   Button: "Got it"
   → Set the flag to true on dismiss.

7. Add "Body" tab to the bottom navigation bar 
   (icon: use the person/figure outline icon from Material Icons).
   Place it between the existing tabs — check current nav graph for 
   correct position.
```

---

## 13. Acceptance Criteria (Phase 1 Complete)

- [ ] All 4 archetypes visible on selection screen with correct stickman proportions
- [ ] Squat animation scrubs smoothly from STANDING to BOTTOM on all 4 archetypes
- [ ] Mechanical facts, stance cue, irrelevant cue display correctly per archetype
- [ ] Selected archetype persists after app kill and relaunch
- [ ] Compare mode shows two archetypes side-by-side with synchronized scrub
- [ ] Disclaimer shown on first open, not on subsequent opens
- [ ] Zero crashes on devices running Android 8.0+ (API 26+)
- [ ] Zero object allocations in onDraw (verified with Android Profiler)
- [ ] All content sourced from JSON asset, not hardcoded strings
- [ ] "Body" tab navigates correctly from all existing screens

---

## 14. Open Questions (Resolve Before Prompt 2)

1. **Keyframe values:** The joint angle table in Section 7 is approximate. 
   Before implementing Prompt 2, Orest should sketch or mock the 4 archetype 
   poses on paper and estimate the normalized (x,y) node positions for each 
   keyframe. These become the JSON asset values.

2. **Navigation pattern:** Does the project use Jetpack Navigation Component 
   with Fragments, or full Jetpack Compose navigation? Prompts above assume 
   Fragments. Confirm before implementing Prompt 3.

3. **Existing bottom nav:** How many tabs currently exist and what are they? 
   The "Body" tab placement depends on current nav structure.

4. **Stickman proportions per archetype:** The standing stickman on each 
   selection card must visibly differ between archetypes. Long Femur should 
   have noticeably longer thigh segments. Establish the segment length ratios 
   (as fractions of total body height) before implementing Prompt 1.

---

*End of spec. Phase 1 target: 3 weeks. Run prompts in order: 1 → 2 → 3 → 4.*
