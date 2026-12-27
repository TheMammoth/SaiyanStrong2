package com.zudon.app.data.backup

import kotlinx.serialization.Serializable

/**
 * The settings in a backup. A value that is missing changes nothing on the phone. The names are part of the backup
 * file: never rename one. Not here, because it belongs to one install: tips and questions already seen, the update that
 * was put off, the last stage, recap and opening that were shown, and the time of the last backup.
 */
@Serializable
data class SettingsDto(
    val restTimerSoundsEnabled: Boolean? = null,
    val restVibrationEnabled: Boolean? = null,
    val dropSoundEnabled: Boolean? = null,
    val openingSoundEnabled: Boolean? = null,
    val ownNumberPad: Boolean? = null,
    val plateDiameterCm: Double? = null,
    /** Only in backups up to v0.157.1, where it could also be the default. Not used any more. */
    val selectedArchetype: String? = null,
    /** The own proportions, as they are stored on the phone. */
    val customLimbRatiosJson: String? = null,
    val recapNotifications: Boolean? = null,
    /** "LIFT:value,…" and "LIFT,…"; see `UserPreferencesDataStore`. */
    val mvtOverrides: String? = null,
    val mvtLearn: String? = null,
    /** "exerciseId:percent,…" */
    val velocityLossTargets: String? = null,
    val pathColorBySpeed: Boolean? = null,
    val postWholeClip: Boolean? = null,
    val postShowNumbers: Boolean? = null,
    val postShowLabel: Boolean? = null,
    val lifterFacesRight: Boolean? = null,
    /** Name of the `AppLook`. */
    val look: String? = null,
    val movingPanels: Boolean? = null,
    val soundWords: Boolean? = null,
    /** The program run whose "Program finished" card was closed. Its id is the one in this backup. */
    val closedProgramRunId: Long? = null,
    /** Name of the `Archetype` the user picked; null = none, so "Me" as soon as there are measurements. */
    val pickedBuild: String? = null,
)
