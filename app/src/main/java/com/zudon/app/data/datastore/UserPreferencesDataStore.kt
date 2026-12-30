package com.zudon.app.data.datastore

import com.zudon.app.data.backup.SettingsDto
import com.zudon.app.domain.model.Appearance
import com.zudon.app.domain.model.AppLook
import com.zudon.app.domain.model.PostVideoOptions
import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPreferencesDataStore by preferencesDataStore(name = "user_preferences")

private val LIFETIME_POWER_EARNED           = intPreferencesKey("lifetime_power_earned")
private val LAST_DISMISSED_UPDATE_VERSION   = stringPreferencesKey("last_dismissed_update_version")
private val USE_FEMALE_DOTS_FORMULA         = booleanPreferencesKey("use_female_dots_formula")
private val DEFAULT_REST_SECONDS            = intPreferencesKey("default_rest_seconds")
private val LAST_BACKUP_AT_MS               = longPreferencesKey("last_backup_at_ms")
private val STARTED_BACKUP_AT_MS            = longPreferencesKey("started_backup_at_ms")
private val ONBOARDING_COMPLETE             = booleanPreferencesKey("onboarding_complete")
private val REST_TIMER_SOUNDS_ENABLED       = booleanPreferencesKey("rest_timer_sounds_enabled")
private val REST_VIBRATION_ENABLED          = booleanPreferencesKey("rest_vibration_enabled")
private val DROP_SOUND_ENABLED              = booleanPreferencesKey("drop_sound_enabled")
private val OPENING_SOUND_ENABLED           = booleanPreferencesKey("opening_sound_enabled")
private val OWN_NUMBER_PAD                  = booleanPreferencesKey("own_number_pad")
private val REST_NOTIFICATION_ASKED         = booleanPreferencesKey("rest_notification_asked")
private val MEASURE_BODY_CARD_DONE           = booleanPreferencesKey("measure_body_card_done")
private val CLOSED_PROGRAM_RUN_ID            = longPreferencesKey("closed_program_run_id")
private val LAST_SHOWN_STAGE                 = stringPreferencesKey("last_shown_stage")
private val LAST_SHOWN_RANK                  = stringPreferencesKey("last_shown_rank")
private val BAR_PATH_TIPS_DISMISSED         = booleanPreferencesKey("bar_path_tips_dismissed")
private val BODY_FILM_TIPS_DISMISSED        = booleanPreferencesKey("body_film_tips_dismissed")
private val NUMBERS_MOVE_HINT_SEEN          = booleanPreferencesKey("numbers_move_hint_seen")
private val PICKED_BUILD                    = stringPreferencesKey("picked_build")
private val BIOMECHANICS_DISCLAIMER_SHOWN   = booleanPreferencesKey("biomechanics_disclaimer_shown")
private val CUSTOM_LIMB_RATIOS_JSON         = stringPreferencesKey("custom_limb_ratios_json")
private val PLATE_DIAMETER_CM               = doublePreferencesKey("plate_diameter_cm")
private val RECAP_NOTIFICATIONS = booleanPreferencesKey("recap_notifications")
private val RECAP_NOTIFIED_WEEK = longPreferencesKey("recap_notified_week_start")
private val RECAP_NOTIFIED_MONTH = longPreferencesKey("recap_notified_month_start")
private val OPENING_SEEN_WEEK = longPreferencesKey("opening_seen_week_start")
private val OPENING_SEEN_MONTH = longPreferencesKey("opening_seen_month_start")
private val MVT_OVERRIDES = stringPreferencesKey("mvt_overrides")
private val MVT_LEARN = stringPreferencesKey("mvt_learn")
private val VELOCITY_LOSS_TARGETS = stringPreferencesKey("velocity_loss_targets")
private val WARMUP_SETTINGS = stringPreferencesKey("warmup_settings")
private val PATH_COLOR_BY_SPEED              = booleanPreferencesKey("path_color_by_speed")
private val POST_WHOLE_CLIP = booleanPreferencesKey("post_whole_clip")
private val POST_SHOW_NUMBERS = booleanPreferencesKey("post_show_numbers")
private val POST_SHOW_LABEL = booleanPreferencesKey("post_show_label")
private val LIFTER_FACES_RIGHT              = booleanPreferencesKey("lifter_faces_right")
private val APP_LOOK = stringPreferencesKey("app_look")
private val MOVING_PANELS = booleanPreferencesKey("moving_panels")
private val SOUND_WORDS = booleanPreferencesKey("sound_words")

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val lifetimePowerEarned: Flow<Int> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[LIFETIME_POWER_EARNED] ?: 0 }

    val lastDismissedUpdateVersion: Flow<String> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[LAST_DISMISSED_UPDATE_VERSION] ?: "" }

    suspend fun addPowerEarned(amount: Int) {
        context.userPreferencesDataStore.edit { preferences ->
            val current = preferences[LIFETIME_POWER_EARNED] ?: 0
            preferences[LIFETIME_POWER_EARNED] = (current + amount).coerceAtLeast(0)
        }
    }

    suspend fun setLifetimePowerEarned(total: Int) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[LIFETIME_POWER_EARNED] = total
        }
    }

    suspend fun saveDismissedUpdateVersion(version: String) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[LAST_DISMISSED_UPDATE_VERSION] = version
        }
    }

    val useFemaleDotsFormula: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[USE_FEMALE_DOTS_FORMULA] ?: false }

    suspend fun setUseFemaleDotsFormula(useFemale: Boolean) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[USE_FEMALE_DOTS_FORMULA] = useFemale
        }
    }

    val defaultRestSeconds: Flow<Int> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[DEFAULT_REST_SECONDS] ?: 90 }

    suspend fun setDefaultRestSeconds(seconds: Int) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[DEFAULT_REST_SECONDS] = seconds.coerceIn(10, 600)
        }
    }

    /** Real diameter of the plate used as the bar-path scale reference (45 cm = 20/25 kg plates and bumpers). */
    val plateDiameterCm: Flow<Double> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[PLATE_DIAMETER_CM] ?: 45.0 }

    suspend fun setPlateDiameterCm(cm: Double) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[PLATE_DIAMETER_CM] = cm.coerceIn(10.0, 60.0)
        }
    }

    /** Bar-path results: which way the lifter faces in the video (drift → towards/away from the body). */
    val lifterFacesRight: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[LIFTER_FACES_RIGHT] ?: true }

    /** Bar-path overlay: colour the lift by bar speed (true) or one colour. */
    val pathColorBySpeed: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[PATH_COLOR_BY_SPEED] ?: true }

    /** "Save video": what goes into the video (everything on by default). */
    val postVideoOptions: Flow<PostVideoOptions> = context.userPreferencesDataStore.data.map {
        PostVideoOptions(it[POST_WHOLE_CLIP] ?: true, it[POST_SHOW_NUMBERS] ?: true, it[POST_SHOW_LABEL] ?: true)
    }

    suspend fun setPostVideoOptions(options: PostVideoOptions) {
        context.userPreferencesDataStore.edit {
            it[POST_WHOLE_CLIP] = options.wholeClip
            it[POST_SHOW_NUMBERS] = options.showNumbers
            it[POST_SHOW_LABEL] = options.showLabel
        }
    }

    /** Settings → Look: day, night or like the phone; moving panels and sound words are on by default. */
    val appearance: Flow<Appearance> = context.userPreferencesDataStore.data.map { prefs ->
        Appearance(
            look = AppLook.entries.firstOrNull { it.name == prefs[APP_LOOK] } ?: AppLook.PHONE,
            movingPanels = prefs[MOVING_PANELS] ?: true, soundWords = prefs[SOUND_WORDS] ?: true
        )
    }

    suspend fun setAppearance(appearance: Appearance) {
        context.userPreferencesDataStore.edit {
            it[APP_LOOK] = appearance.look.name
            it[MOVING_PANELS] = appearance.movingPanels
            it[SOUND_WORDS] = appearance.soundWords
        }
    }

    /** Target speed loss per exercise, "exerciseId:percent,…" (missing = default). */
    val velocityLossTargets: Flow<String> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[VELOCITY_LOSS_TARGETS] ?: "" }

    /** The remembered warm-up of each exercise as JSON; null = never saved. */
    val warmupSettings: Flow<String?> = context.userPreferencesDataStore.data.map { it[WARMUP_SETTINGS] }

    suspend fun setWarmupSettings(json: String) {
        context.userPreferencesDataStore.edit { it[WARMUP_SETTINGS] = json }
    }

    /** Edited MVTs "LIFT:value,…" and lifts with "Learn my MVT" on "LIFT,…". */
    val mvtOverrides: Flow<String> = context.userPreferencesDataStore.data.map { it[MVT_OVERRIDES] ?: "" }
    val mvtLearn: Flow<String> = context.userPreferencesDataStore.data.map { it[MVT_LEARN] ?: "" }

    /** Recap notifications on (default) / off, and the last recap periods already notified. */
    val recapNotifications: Flow<Boolean> = context.userPreferencesDataStore.data.map { it[RECAP_NOTIFICATIONS] ?: true }
    val recapNotifiedWeekStart: Flow<Long> = context.userPreferencesDataStore.data.map { it[RECAP_NOTIFIED_WEEK] ?: 0L }
    val recapNotifiedMonthStart: Flow<Long> = context.userPreferencesDataStore.data.map { it[RECAP_NOTIFIED_MONTH] ?: 0L }

    suspend fun setRecapNotifications(on: Boolean) {
        context.userPreferencesDataStore.edit { it[RECAP_NOTIFICATIONS] = on }
    }

    suspend fun setRecapNotified(weekStart: Long?, monthStart: Long?) {
        context.userPreferencesDataStore.edit { prefs ->
            weekStart?.let { prefs[RECAP_NOTIFIED_WEEK] = it }
            monthStart?.let { prefs[RECAP_NOTIFIED_MONTH] = it }
        }
    }

    /** Start of the newest week and month whose opening was seen; 0 = none yet. */
    val openingSeenWeekStart: Flow<Long> = context.userPreferencesDataStore.data.map { it[OPENING_SEEN_WEEK] ?: 0L }
    val openingSeenMonthStart: Flow<Long> = context.userPreferencesDataStore.data.map { it[OPENING_SEEN_MONTH] ?: 0L }

    /** Never goes back to an older one. */
    suspend fun setOpeningSeen(weekStart: Long?, monthStart: Long?) {
        context.userPreferencesDataStore.edit { prefs ->
            weekStart?.let { prefs[OPENING_SEEN_WEEK] = maxOf(it, prefs[OPENING_SEEN_WEEK] ?: 0L) }
            monthStart?.let { prefs[OPENING_SEEN_MONTH] = maxOf(it, prefs[OPENING_SEEN_MONTH] ?: 0L) }
        }
    }

    suspend fun setMvtOverrides(encoded: String) {
        context.userPreferencesDataStore.edit { it[MVT_OVERRIDES] = encoded }
    }

    suspend fun setMvtLearn(encoded: String) {
        context.userPreferencesDataStore.edit { it[MVT_LEARN] = encoded }
    }

    suspend fun setVelocityLossTargets(encoded: String) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[VELOCITY_LOSS_TARGETS] = encoded
        }
    }

    suspend fun setPathColorBySpeed(bySpeed: Boolean) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[PATH_COLOR_BY_SPEED] = bySpeed
        }
    }

    suspend fun setLifterFacesRight(facesRight: Boolean) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[LIFTER_FACES_RIGHT] = facesRight
        }
    }

    /** The time inside the last backup this install uploaded or restored; 0 = none. */
    val lastBackupAtMs: Flow<Long> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[LAST_BACKUP_AT_MS] ?: 0L }

    suspend fun setLastBackupAtMs(atMs: Long) {
        context.userPreferencesDataStore.edit { preferences -> preferences[LAST_BACKUP_AT_MS] = atMs }
    }

    /** The time inside the backup that was uploaded last, also when it isn't known whether it arrived. */
    val startedBackupAtMs: Flow<Long> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[STARTED_BACKUP_AT_MS] ?: 0L }

    suspend fun setStartedBackupAtMs(atMs: Long) {
        context.userPreferencesDataStore.edit { preferences -> preferences[STARTED_BACKUP_AT_MS] = atMs }
    }

    val onboardingComplete: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[ONBOARDING_COMPLETE] ?: false }

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETE] = complete
        }
    }

    val restTimerSoundsEnabled: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[REST_TIMER_SOUNDS_ENABLED] ?: true }

    suspend fun setRestTimerSoundsEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[REST_TIMER_SOUNDS_ENABLED] = enabled
        }
    }

    val restVibrationEnabled: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[REST_VIBRATION_ENABLED] ?: true }

    suspend fun setRestVibrationEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { preferences -> preferences[REST_VIBRATION_ENABLED] = enabled }
    }

    val dropSoundEnabled: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[DROP_SOUND_ENABLED] ?: true }

    /** Page sounds and the falling bar in the opening of a recap. */
    val openingSoundEnabled: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[OPENING_SOUND_ENABLED] ?: true }

    suspend fun setOpeningSoundEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { preferences -> preferences[OPENING_SOUND_ENABLED] = enabled }
    }

    suspend fun setDropSoundEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { preferences -> preferences[DROP_SOUND_ENABLED] = enabled }
    }

    /** kg and reps are typed with the app's own number pad; false = the phone's keyboard. */
    val hasOwnNumberPad: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[OWN_NUMBER_PAD] ?: true }

    suspend fun setOwnNumberPad(isOwn: Boolean) {
        context.userPreferencesDataStore.edit { preferences -> preferences[OWN_NUMBER_PAD] = isOwn }
    }

    /** The app asked once whether it may show the rest on the lock screen. */
    val restNotificationAsked: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[REST_NOTIFICATION_ASKED] ?: false }

    suspend fun setRestNotificationAsked() {
        context.userPreferencesDataStore.edit { preferences -> preferences[REST_NOTIFICATION_ASKED] = true }
    }

    /** The "measure your body" card on the session summary was used or closed. */
    val measureBodyCardDone: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[MEASURE_BODY_CARD_DONE] ?: false }

    suspend fun setMeasureBodyCardDone() {
        context.userPreferencesDataStore.edit { preferences -> preferences[MEASURE_BODY_CARD_DONE] = true }
    }

    val closedProgramRunId: Flow<Long?> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[CLOSED_PROGRAM_RUN_ID] }

    suspend fun setClosedProgramRunId(runId: Long) {
        context.userPreferencesDataStore.edit { preferences -> preferences[CLOSED_PROGRAM_RUN_ID] = runId }
    }

    /** Name of the last stage whose drawing was shown; null = never stored. */
    val lastShownStage: Flow<String?> = context.userPreferencesDataStore.data.map { it[LAST_SHOWN_STAGE] }

    suspend fun setLastShownStage(name: String) {
        context.userPreferencesDataStore.edit { it[LAST_SHOWN_STAGE] = name }
    }

    /** The key of the highest rank that counts as shown; null = never stored. */
    val lastShownRank: Flow<String?> = context.userPreferencesDataStore.data.map { it[LAST_SHOWN_RANK] }

    suspend fun setLastShownRank(key: String) {
        context.userPreferencesDataStore.edit { it[LAST_SHOWN_RANK] = key }
    }

    val barPathTipsDismissed: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[BAR_PATH_TIPS_DISMISSED] ?: false }

    suspend fun setBarPathTipsDismissed(dismissed: Boolean) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[BAR_PATH_TIPS_DISMISSED] = dismissed
        }
    }

    val bodyFilmTipsDismissed: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[BODY_FILM_TIPS_DISMISSED] ?: false }

    suspend fun setBodyFilmTipsDismissed(dismissed: Boolean) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[BODY_FILM_TIPS_DISMISSED] = dismissed
        }
    }

    val numbersMoveHintSeen: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[NUMBERS_MOVE_HINT_SEEN] ?: false }

    suspend fun setNumbersMoveHintSeen() {
        context.userPreferencesDataStore.edit { preferences -> preferences[NUMBERS_MOVE_HINT_SEEN] = true }
    }

    /** The body type the user picked, as the enum's name; null = none yet. "selected_archetype" of versions up to
     * v0.157.1 isn't read any more: there nobody could tell a pick from the default. */
    val selectedArchetypeName: Flow<String?> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[PICKED_BUILD] }

    suspend fun setSelectedArchetypeName(name: String) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[PICKED_BUILD] = name
        }
    }

    val biomechanicsDisclaimerShown: Flow<Boolean> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[BIOMECHANICS_DISCLAIMER_SHOWN] ?: false }

    suspend fun setBiomechanicsDisclaimerShown(shown: Boolean) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[BIOMECHANICS_DISCLAIMER_SHOWN] = shown
        }
    }

    /** Raw JSON text (or null if the user has never saved custom proportions) — encode/decode
     * into a real LimbRatios happens in UserRepositoryImpl, keeping this file domain-free. */
    val customLimbRatiosJson: Flow<String?> = context.userPreferencesDataStore.data
        .map { preferences -> preferences[CUSTOM_LIMB_RATIOS_JSON] }

    suspend fun setCustomLimbRatiosJson(json: String) {
        context.userPreferencesDataStore.edit { preferences ->
            preferences[CUSTOM_LIMB_RATIOS_JSON] = json
        }
    }

    /** The settings that go into the backup, with the default where the user never changed one. */
    suspend fun settingsForBackup(): SettingsDto {
        val prefs = context.userPreferencesDataStore.data.first()
        return SettingsDto(
            restTimerSoundsEnabled = prefs[REST_TIMER_SOUNDS_ENABLED] ?: true,
            restVibrationEnabled = prefs[REST_VIBRATION_ENABLED] ?: true,
            dropSoundEnabled = prefs[DROP_SOUND_ENABLED] ?: true,
            openingSoundEnabled = prefs[OPENING_SOUND_ENABLED] ?: true,
            ownNumberPad = prefs[OWN_NUMBER_PAD] ?: true,
            plateDiameterCm = plateDiameterCm.first(),
            pickedBuild = prefs[PICKED_BUILD],
            customLimbRatiosJson = prefs[CUSTOM_LIMB_RATIOS_JSON],
            recapNotifications = prefs[RECAP_NOTIFICATIONS] ?: true,
            mvtOverrides = prefs[MVT_OVERRIDES] ?: "",
            mvtLearn = prefs[MVT_LEARN] ?: "",
            velocityLossTargets = prefs[VELOCITY_LOSS_TARGETS] ?: "",
            pathColorBySpeed = prefs[PATH_COLOR_BY_SPEED] ?: true,
            postWholeClip = prefs[POST_WHOLE_CLIP] ?: true,
            postShowNumbers = prefs[POST_SHOW_NUMBERS] ?: true,
            postShowLabel = prefs[POST_SHOW_LABEL] ?: true,
            lifterFacesRight = prefs[LIFTER_FACES_RIGHT] ?: true,
            look = prefs[APP_LOOK] ?: AppLook.PHONE.name,
            movingPanels = prefs[MOVING_PANELS] ?: true,
            soundWords = prefs[SOUND_WORDS] ?: true,
            closedProgramRunId = prefs[CLOSED_PROGRAM_RUN_ID]
        )
    }

    /** All at once. A value that isn't in the backup stays as it is on the phone. */
    suspend fun restoreSettings(settings: SettingsDto) {
        context.userPreferencesDataStore.edit { prefs ->
            fun <T> put(key: Preferences.Key<T>, value: T?) { if (value != null) prefs[key] = value }
            put(REST_TIMER_SOUNDS_ENABLED, settings.restTimerSoundsEnabled)
            put(REST_VIBRATION_ENABLED, settings.restVibrationEnabled)
            put(DROP_SOUND_ENABLED, settings.dropSoundEnabled)
            put(OPENING_SOUND_ENABLED, settings.openingSoundEnabled)
            put(OWN_NUMBER_PAD, settings.ownNumberPad)
            put(PLATE_DIAMETER_CM, settings.plateDiameterCm?.coerceIn(10.0, 60.0))
            put(PICKED_BUILD, settings.pickedBuild)
            put(CUSTOM_LIMB_RATIOS_JSON, settings.customLimbRatiosJson)
            put(RECAP_NOTIFICATIONS, settings.recapNotifications)
            put(MVT_OVERRIDES, settings.mvtOverrides)
            put(MVT_LEARN, settings.mvtLearn)
            put(VELOCITY_LOSS_TARGETS, settings.velocityLossTargets)
            put(PATH_COLOR_BY_SPEED, settings.pathColorBySpeed)
            put(POST_WHOLE_CLIP, settings.postWholeClip)
            put(POST_SHOW_NUMBERS, settings.postShowNumbers)
            put(POST_SHOW_LABEL, settings.postShowLabel)
            put(LIFTER_FACES_RIGHT, settings.lifterFacesRight)
            put(APP_LOOK, settings.look)
            put(MOVING_PANELS, settings.movingPanels)
            put(SOUND_WORDS, settings.soundWords)
            put(CLOSED_PROGRAM_RUN_ID, settings.closedProgramRunId)
        }
    }
}
