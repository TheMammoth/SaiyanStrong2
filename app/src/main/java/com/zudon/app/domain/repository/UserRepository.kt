package com.zudon.app.domain.repository

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.BodyWeightLog
import com.zudon.app.domain.model.LimbRatios
import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.model.WarmupSettings
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun getLifetimePowerEarned(): Flow<Int>
    fun getLastDismissedUpdateVersion(): Flow<String>
    suspend fun addPowerEarned(amount: Int)
    suspend fun saveDismissedUpdateVersion(version: String)

    fun getBodyWeightLogs(): Flow<List<BodyWeightLog>>
    suspend fun logBodyWeight(weightKg: Double)
    suspend fun deleteBodyWeightLog(id: Long)

    fun getUseFemaleDotsFormula(): Flow<Boolean>
    suspend fun setUseFemaleDotsFormula(useFemale: Boolean)

    fun getDefaultRestSeconds(): Flow<Int>
    suspend fun setDefaultRestSeconds(seconds: Int)

    fun getPlateDiameterCm(): Flow<Double>
    suspend fun setPlateDiameterCm(cm: Double)

    fun getLifterFacesRight(): Flow<Boolean>
    /** Target speed loss for [exerciseId] in percent (default 20). */
    fun getVelocityLossTargetPct(exerciseId: Int): Flow<Int>
    suspend fun setVelocityLossTargetPct(exerciseId: Int, percent: Int)
    /** Exercise id → what the user picked for its warm-up sets. */
    fun getWarmupSettings(): Flow<Map<Int, WarmupSettings>>
    suspend fun setWarmupSettings(exerciseId: Int, settings: WarmupSettings)
    /** Minimum velocity threshold per lift (default or edited) and whether "Learn my MVT" is on. */
    fun getMvtSettings(): Flow<Map<com.zudon.app.domain.util.MvtLift, com.zudon.app.domain.model.MvtSetting>>
    suspend fun setMvt(lift: com.zudon.app.domain.util.MvtLift, mvtMs: Double)
    suspend fun setLearnMvt(lift: com.zudon.app.domain.util.MvtLift, learn: Boolean)
    fun getRecapNotifications(): Flow<Boolean>
    suspend fun setRecapNotifications(on: Boolean)
    /** Start (ms) of the last weekly / monthly recap already notified (0 = none). */
    suspend fun getRecapNotified(): Pair<Long, Long>
    suspend fun setRecapNotified(weekStart: Long?, monthStart: Long?)
    /** Start of the newest (week, month) whose opening was seen; 0 = none yet. */
    suspend fun getOpeningSeen(): Pair<Long, Long>
    suspend fun setOpeningSeen(weekStart: Long?, monthStart: Long?)
    fun getPathColorBySpeed(): Flow<Boolean>
    suspend fun setPathColorBySpeed(bySpeed: Boolean)
    fun getPostVideoOptions(): Flow<com.zudon.app.domain.model.PostVideoOptions>
    suspend fun setPostVideoOptions(options: com.zudon.app.domain.model.PostVideoOptions)
    fun getAppearance(): Flow<com.zudon.app.domain.model.Appearance>
    suspend fun setAppearance(appearance: com.zudon.app.domain.model.Appearance)
    suspend fun setLifterFacesRight(facesRight: Boolean)

    fun getOnboardingComplete(): Flow<Boolean>
    suspend fun setOnboardingComplete(complete: Boolean)

    fun getRestTimerSoundsEnabled(): Flow<Boolean>
    suspend fun setRestTimerSoundsEnabled(enabled: Boolean)

    /** kg and reps are typed with the app's own number pad; false = the phone's keyboard. */
    fun getHasOwnNumberPad(): Flow<Boolean>
    suspend fun setOwnNumberPad(isOwn: Boolean)

    /** Vibrate when the rest is over. */
    fun getRestVibrationEnabled(): Flow<Boolean>
    suspend fun setRestVibrationEnabled(enabled: Boolean)

    /** A heavy bar hits the floor when a workout is finished. */
    fun getDropSoundEnabled(): Flow<Boolean>
    suspend fun setDropSoundEnabled(enabled: Boolean)

    /** Page sounds and the falling bar in the opening of a recap. */
    fun getOpeningSoundEnabled(): Flow<Boolean>
    suspend fun setOpeningSoundEnabled(enabled: Boolean)

    /** The app asked once whether it may show the rest on the lock screen. */
    fun getRestNotificationAsked(): Flow<Boolean>
    suspend fun setRestNotificationAsked()

    /** The one-time "measure your body" card was used or closed. */
    fun getMeasureBodyCardDone(): Flow<Boolean>
    suspend fun setMeasureBodyCardDone()

    /** The finished program whose result card was closed. */
    fun getClosedProgramRunId(): Flow<Long?>
    suspend fun setClosedProgramRunId(runId: Long)

    /** The last stage whose drawing the user has seen; null = never stored. */
    fun getLastShownStage(): Flow<ZudonStage?>
    suspend fun setLastShownStage(stage: ZudonStage)

    /** The highest rank that counts as shown; null = never stored. */
    fun getLastShownRank(): Flow<Rank?>
    suspend fun setLastShownRank(rank: Rank)

    fun getBarPathTipsDismissed(): Flow<Boolean>
    suspend fun setBarPathTipsDismissed(dismissed: Boolean)
    /** The same card for pull-ups, chin-ups and dips. */
    fun getBodyFilmTipsDismissed(): Flow<Boolean>
    suspend fun setBodyFilmTipsDismissed(dismissed: Boolean)
    /** "Drag to move" next to the numbers on a video was seen. */
    fun getNumbersMoveHintSeen(): Flow<Boolean>
    suspend fun setNumbersMoveHintSeen()

    /** The body type the user picked; null = none yet. */
    fun getSelectedArchetype(): Flow<Archetype?>
    suspend fun setSelectedArchetype(archetype: Archetype)

    fun getBiomechanicsDisclaimerShown(): Flow<Boolean>
    suspend fun setBiomechanicsDisclaimerShown(shown: Boolean)

    /** Defaults to PROPORTIONAL's ratios (a sensible starting point for the sliders) until the
     * user saves their own. */
    fun getCustomLimbRatios(): Flow<LimbRatios>
    suspend fun setCustomLimbRatios(ratios: LimbRatios)
}
