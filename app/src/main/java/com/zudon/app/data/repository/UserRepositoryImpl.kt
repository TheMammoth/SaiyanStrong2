package com.zudon.app.data.repository

import com.zudon.app.domain.model.Appearance
import com.zudon.app.data.datastore.UserPreferencesDataStore
import com.zudon.app.data.local.dao.BodyWeightDao
import com.zudon.app.data.local.entity.BodyWeightEntity
import com.zudon.app.data.mapper.toJson
import com.zudon.app.data.mapper.warmupSettingsOf
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.BodyWeightLog
import com.zudon.app.domain.model.LimbRatios
import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.inSliderRange
import com.zudon.app.domain.util.stageNamed
import com.zudon.app.domain.model.WarmupSettings
import com.zudon.app.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import com.zudon.app.domain.util.DEFAULT_VELOCITY_LOSS_TARGET_PCT
import com.zudon.app.domain.model.MvtSetting
import com.zudon.app.domain.util.MvtLift
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Matches archetypes.json's PROPORTIONAL entry — the sensible starting point for the Custom
 * sliders before the user has ever saved their own. Small, deliberate duplication of that JSON
 * entry's numbers rather than a cross-repository dependency on BiomechanicsRepository. */
private val DEFAULT_CUSTOM_RATIOS = LimbRatios(
    thighRatio = 0.230f, shankRatio = 0.270f, torsoRatio = 0.29f, headNeckRatio = 0.16f,
    footLenRatio = 0.10f, shoulderHalfRatio = 0.090f, hipHalfRatio = 0.070f,
    kneeHalfRatio = 0.050f, ankleHalfRatio = 0.045f, barRiseRatio = 0.04f, gripHalfRatio = 0.12f
)

@Singleton
class UserRepositoryImpl @Inject constructor(
    private val userPreferencesDataStore: UserPreferencesDataStore,
    private val bodyWeightDao: BodyWeightDao
) : UserRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun getLifetimePowerEarned(): Flow<Int> =
        userPreferencesDataStore.lifetimePowerEarned

    override fun getLastDismissedUpdateVersion(): Flow<String> =
        userPreferencesDataStore.lastDismissedUpdateVersion

    override suspend fun addPowerEarned(amount: Int) {
        userPreferencesDataStore.addPowerEarned(amount)
    }

    override suspend fun saveDismissedUpdateVersion(version: String) {
        userPreferencesDataStore.saveDismissedUpdateVersion(version)
    }

    override fun getBodyWeightLogs(): Flow<List<BodyWeightLog>> =
        bodyWeightDao.getAll().map { logs ->
            logs.map { BodyWeightLog(id = it.id, dateMs = it.dateMs, weightKg = it.weightKg) }
        }

    override suspend fun logBodyWeight(weightKg: Double) {
        bodyWeightDao.insert(
            BodyWeightEntity(dateMs = System.currentTimeMillis(), weightKg = weightKg)
        )
    }

    override suspend fun deleteBodyWeightLog(id: Long) {
        bodyWeightDao.deleteById(id)
    }

    override fun getUseFemaleDotsFormula(): Flow<Boolean> =
        userPreferencesDataStore.useFemaleDotsFormula

    override suspend fun setUseFemaleDotsFormula(useFemale: Boolean) {
        userPreferencesDataStore.setUseFemaleDotsFormula(useFemale)
    }

    override fun getDefaultRestSeconds(): Flow<Int> =
        userPreferencesDataStore.defaultRestSeconds

    override suspend fun setDefaultRestSeconds(seconds: Int) {
        userPreferencesDataStore.setDefaultRestSeconds(seconds)
    }

    override fun getPlateDiameterCm(): Flow<Double> =
        userPreferencesDataStore.plateDiameterCm

    override suspend fun setPlateDiameterCm(cm: Double) {
        userPreferencesDataStore.setPlateDiameterCm(cm)
    }

    override fun getVelocityLossTargetPct(exerciseId: Int): Flow<Int> =
        userPreferencesDataStore.velocityLossTargets.map { decodeTargets(it)[exerciseId] ?: DEFAULT_VELOCITY_LOSS_TARGET_PCT }

    override suspend fun setVelocityLossTargetPct(exerciseId: Int, percent: Int) {
        val targets = decodeTargets(userPreferencesDataStore.velocityLossTargets.first()).toMutableMap()
        targets[exerciseId] = percent
        userPreferencesDataStore.setVelocityLossTargets(targets.entries.joinToString(",") { "${it.key}:${it.value}" })
    }

    private fun decodeTargets(encoded: String): Map<Int, Int> =
        encoded.split(',').mapNotNull { entry ->
            val parts = entry.split(':')
            val id = parts.getOrNull(0)?.toIntOrNull()
            val pct = parts.getOrNull(1)?.toIntOrNull()
            if (id != null && pct != null) id to pct else null
        }.toMap()

    override fun getWarmupSettings(): Flow<Map<Int, WarmupSettings>> = userPreferencesDataStore.warmupSettings.map(::warmupSettingsOf)

    override suspend fun setWarmupSettings(exerciseId: Int, settings: WarmupSettings) {
        val others = getWarmupSettings().first() - exerciseId
        val all = if (settings == WarmupSettings()) others else others + (exerciseId to settings)
        userPreferencesDataStore.setWarmupSettings(all.toJson())
    }

    override fun getMvtSettings(): Flow<Map<MvtLift, MvtSetting>> =
        combine(userPreferencesDataStore.mvtOverrides, userPreferencesDataStore.mvtLearn) { overrides, learn ->
            val values = decodeMvt(overrides)
            val learning = learn.split(',').filter { it.isNotBlank() }.toSet()
            MvtLift.entries.associateWith { MvtSetting(values[it] ?: it.defaultMvtMs, it.name in learning) }
        }

    override suspend fun setMvt(lift: MvtLift, mvtMs: Double) {
        val values = decodeMvt(userPreferencesDataStore.mvtOverrides.first()).toMutableMap()
        values[lift] = mvtMs
        userPreferencesDataStore.setMvtOverrides(values.entries.joinToString(",") { "${it.key.name}:${it.value}" })
    }

    override suspend fun setLearnMvt(lift: MvtLift, learn: Boolean) {
        val set = userPreferencesDataStore.mvtLearn.first().split(',').filter { it.isNotBlank() }.toMutableSet()
        if (learn) set += lift.name else set -= lift.name
        userPreferencesDataStore.setMvtLearn(set.joinToString(","))
    }

    private fun decodeMvt(encoded: String): Map<MvtLift, Double> =
        encoded.split(',').mapNotNull { entry ->
            val parts = entry.split(':')
            val lift = MvtLift.entries.firstOrNull { it.name == parts.getOrNull(0) }
            val value = parts.getOrNull(1)?.toDoubleOrNull()
            if (lift != null && value != null) lift to value else null
        }.toMap()

    override fun getRecapNotifications(): Flow<Boolean> = userPreferencesDataStore.recapNotifications

    override suspend fun setRecapNotifications(on: Boolean) = userPreferencesDataStore.setRecapNotifications(on)

    override suspend fun getRecapNotified(): Pair<Long, Long> =
        userPreferencesDataStore.recapNotifiedWeekStart.first() to userPreferencesDataStore.recapNotifiedMonthStart.first()

    override suspend fun setRecapNotified(weekStart: Long?, monthStart: Long?) =
        userPreferencesDataStore.setRecapNotified(weekStart, monthStart)

    override suspend fun getOpeningSeen(): Pair<Long, Long> =
        userPreferencesDataStore.openingSeenWeekStart.first() to userPreferencesDataStore.openingSeenMonthStart.first()

    override suspend fun setOpeningSeen(weekStart: Long?, monthStart: Long?) = userPreferencesDataStore.setOpeningSeen(weekStart, monthStart)

    override fun getPathColorBySpeed(): Flow<Boolean> = userPreferencesDataStore.pathColorBySpeed

    override suspend fun setPathColorBySpeed(bySpeed: Boolean) {
        userPreferencesDataStore.setPathColorBySpeed(bySpeed)
    }

    override fun getPostVideoOptions(): Flow<com.zudon.app.domain.model.PostVideoOptions> = userPreferencesDataStore.postVideoOptions

    override suspend fun setPostVideoOptions(options: com.zudon.app.domain.model.PostVideoOptions) =
        userPreferencesDataStore.setPostVideoOptions(options)

    override fun getAppearance(): Flow<Appearance> = userPreferencesDataStore.appearance

    override suspend fun setAppearance(appearance: Appearance) = userPreferencesDataStore.setAppearance(appearance)

    override fun getLifterFacesRight(): Flow<Boolean> =
        userPreferencesDataStore.lifterFacesRight

    override suspend fun setLifterFacesRight(facesRight: Boolean) {
        userPreferencesDataStore.setLifterFacesRight(facesRight)
    }

    override fun getOnboardingComplete(): Flow<Boolean> =
        userPreferencesDataStore.onboardingComplete

    override suspend fun setOnboardingComplete(complete: Boolean) {
        userPreferencesDataStore.setOnboardingComplete(complete)
    }

    override fun getRestTimerSoundsEnabled(): Flow<Boolean> =
        userPreferencesDataStore.restTimerSoundsEnabled

    override suspend fun setRestTimerSoundsEnabled(enabled: Boolean) {
        userPreferencesDataStore.setRestTimerSoundsEnabled(enabled)
    }

    override fun getHasOwnNumberPad(): Flow<Boolean> = userPreferencesDataStore.hasOwnNumberPad

    override suspend fun setOwnNumberPad(isOwn: Boolean) = userPreferencesDataStore.setOwnNumberPad(isOwn)

    override fun getRestVibrationEnabled(): Flow<Boolean> = userPreferencesDataStore.restVibrationEnabled

    override suspend fun setRestVibrationEnabled(enabled: Boolean) = userPreferencesDataStore.setRestVibrationEnabled(enabled)

    override fun getDropSoundEnabled(): Flow<Boolean> = userPreferencesDataStore.dropSoundEnabled

    override suspend fun setDropSoundEnabled(enabled: Boolean) = userPreferencesDataStore.setDropSoundEnabled(enabled)

    override fun getOpeningSoundEnabled(): Flow<Boolean> = userPreferencesDataStore.openingSoundEnabled

    override suspend fun setOpeningSoundEnabled(enabled: Boolean) = userPreferencesDataStore.setOpeningSoundEnabled(enabled)

    override fun getRestNotificationAsked(): Flow<Boolean> = userPreferencesDataStore.restNotificationAsked

    override suspend fun setRestNotificationAsked() = userPreferencesDataStore.setRestNotificationAsked()

    override fun getMeasureBodyCardDone(): Flow<Boolean> = userPreferencesDataStore.measureBodyCardDone

    override suspend fun setMeasureBodyCardDone() = userPreferencesDataStore.setMeasureBodyCardDone()

    override fun getClosedProgramRunId(): Flow<Long?> = userPreferencesDataStore.closedProgramRunId

    override suspend fun setClosedProgramRunId(runId: Long) = userPreferencesDataStore.setClosedProgramRunId(runId)

    override fun getLastShownStage(): Flow<ZudonStage?> =
        userPreferencesDataStore.lastShownStage.map(::stageNamed)

    override suspend fun setLastShownStage(stage: ZudonStage) = userPreferencesDataStore.setLastShownStage(stage.name)

    override fun getLastShownRank(): Flow<Rank?> = userPreferencesDataStore.lastShownRank.map(Rank::ofKey)

    override suspend fun setLastShownRank(rank: Rank) = userPreferencesDataStore.setLastShownRank(rank.key)

    override fun getBarPathTipsDismissed(): Flow<Boolean> =
        userPreferencesDataStore.barPathTipsDismissed

    override suspend fun setBarPathTipsDismissed(dismissed: Boolean) {
        userPreferencesDataStore.setBarPathTipsDismissed(dismissed)
    }

    override fun getBodyFilmTipsDismissed(): Flow<Boolean> =
        userPreferencesDataStore.bodyFilmTipsDismissed

    override suspend fun setBodyFilmTipsDismissed(dismissed: Boolean) {
        userPreferencesDataStore.setBodyFilmTipsDismissed(dismissed)
    }

    override fun getNumbersMoveHintSeen(): Flow<Boolean> = userPreferencesDataStore.numbersMoveHintSeen

    override suspend fun setNumbersMoveHintSeen() = userPreferencesDataStore.setNumbersMoveHintSeen()

    override fun getSelectedArchetype(): Flow<Archetype?> =
        userPreferencesDataStore.selectedArchetypeName.map { name ->
            name?.let { runCatching { Archetype.valueOf(it) }.getOrNull() }
        }

    override suspend fun setSelectedArchetype(archetype: Archetype) {
        userPreferencesDataStore.setSelectedArchetypeName(archetype.name)
    }

    override fun getBiomechanicsDisclaimerShown(): Flow<Boolean> =
        userPreferencesDataStore.biomechanicsDisclaimerShown

    override suspend fun setBiomechanicsDisclaimerShown(shown: Boolean) {
        userPreferencesDataStore.setBiomechanicsDisclaimerShown(shown)
    }

    override fun getCustomLimbRatios(): Flow<LimbRatios> =
        userPreferencesDataStore.customLimbRatiosJson.map { rawJson ->
            rawJson?.let { runCatching { json.decodeFromString<LimbRatios>(it).inSliderRange() }.getOrNull() }
                ?: DEFAULT_CUSTOM_RATIOS
        }

    override suspend fun setCustomLimbRatios(ratios: LimbRatios) {
        userPreferencesDataStore.setCustomLimbRatiosJson(json.encodeToString(ratios))
    }
}
