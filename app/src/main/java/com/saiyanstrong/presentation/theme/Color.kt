package com.saiyanstrong.presentation.theme

import androidx.compose.ui.graphics.Color

// ── Saiyan armor + ki aura palette ────────────────────────────────────────────────────────────
/** Background: deep crimson-black. */
val Void = Color(0xFF14080B)
/** Cards and sheets. */
val Armor = Color(0xFF22101A)
/** Raised surfaces inside cards (inputs, chips, tiles). */
val ArmorRaised = Color(0xFF2E1622)
/** Super Saiyan aura gold — the accent at stages SSJ1–SSJ3. */
val KiGold = Color(0xFFFFC83D)
/** Goku's gi orange — the one main action on a screen. */
val GiOrange = Color(0xFFFF7A1A)
/** Scouter readout green — measured numbers only (speeds, heights, kg readouts). */
val ScouterGreen = Color(0xFF5CFF8A)
/** Delete, failure, warnings. */
val Danger = Color(0xFFFF4D4D)
/** Main text: warm white. */
val TextHigh = Color(0xFFF7EDE4)
/** Secondary text. */
val TextMuted = Color(0xFFB59A92)
/** Hairline borders / dividers. */
val Hairline = Color(0x1FF7EDE4)

// ── Stage accents: the app's accent transforms with the user's Saiyan stage ──────────────────
/** Base Saiyan: white-blue ki. */
val AccentBase = Color(0xFFCFE3FF)
/** Saiyan God: crimson. */
val AccentGod = Color(0xFFFF3D5A)
/** Ultra Instinct: silver. */
val AccentUltra = Color(0xFFD9DDE6)

// ── Legacy names, redirected to the new palette (screens move to the tokens above step by step) ──
val NeonGreen = KiGold
val PowerAmber = GiOrange
val MatteBlack = Void
val SaiyanGray = Armor
val TelemetryGreen = ScouterGreen
val DangerRed = Danger

/** Speed-coloured bar path: slow (pale gold) → PowerAmber → fast (deep Saiyan orange). */
val SpeedRampSlow = Color(0xFFFFF0C2)
val SpeedRampFast = Color(0xFFD9480F)

// Biomechanics visualizer stickman — light grey body reads clearly against the dark theme;
// the bar/floor tones are deliberately muted so the (amber-highlighted) active joint pops.
val StickmanBody = Color(0xFFE0E0E0)
val StickmanBar = Color(0xFF888888)
val StickmanFloor = Color(0xFF444444)
