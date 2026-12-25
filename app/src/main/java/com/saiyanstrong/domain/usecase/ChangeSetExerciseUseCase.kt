package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.repository.BackupRepository
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.LiftStyleRepository
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.TemplateRepository
import com.saiyanstrong.domain.repository.TransactionRunner
import com.saiyanstrong.domain.util.LoadProgression
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.domain.util.PrKind
import com.saiyanstrong.domain.util.RomBook
import com.saiyanstrong.domain.util.RomCheck
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** A saved video worked out again from its track, before its ROM is compared with what's usual for an exercise. */
data class MeasuredVideo(val confidence: MeasurementConfidence, val romsCm: List<Double>)

/** [extraKgIn] = the template or program day that probably added kg to the old exercise because of these sets. */
data class ChangedExercise(val movedSets: Int, val prKind: PrKind?, val extraKgIn: String? = null)

/**
 * A finished set and its video were saved for the wrong exercise. Records, charts, ROM and best HP are worked out from the
 * sets and videos, so they follow. Power Level doesn't change: it only uses kg, reps and set type.
 */
class ChangeSetExerciseUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val barPathRepository: BarPathRepository,
    private val liftStyleRepository: LiftStyleRepository,
    private val templateRepository: TemplateRepository,
    private val programRepository: ProgramRepository,
    private val checkSetPrUseCase: CheckSetPrUseCase,
    private val getRomBookUseCase: GetRomBookUseCase,
    private val backupRepository: BackupRepository,
    private val transactionRunner: TransactionRunner,
) {
    /** How many sets of the same exercise its workout has, the set itself included. */
    suspend fun countSameExercise(setLogId: Long): Int = find(setLogId)?.sameExercise?.size ?: 0

    /**
     * Moves the set, or with [allSets] every set of its exercise in that workout, with their videos: all of it, or nothing.
     * [measure] = analysis id → its numbers; null = no track any more, its confidence stays. Null = the set is gone.
     */
    suspend fun execute(setLogId: Long, exerciseId: Int, allSets: Boolean, measure: suspend (Long) -> MeasuredVideo?): ChangedExercise? {
        val found = find(setLogId) ?: return null
        val sets = if (allSets) found.sameExercise else found.sameExercise.filter { it.id == setLogId }
        val styles = liftStyleRepository.getAll().first()[exerciseId].orEmpty()
        val styleIds = sets.associate { it.id to LiftStyle.forReps(styles, it.reps)?.id }
        val videoIds = barPathRepository.getAnalysisSummariesForSets(sets.map { it.id }).first().mapValues { it.value.id }
        val extraKgIn = extraKgIn(found.session, found.exerciseId, found.sameExercise)
        // Before the transaction: this takes a moment per video.
        val measured = videoIds.values.associateWith { measure(it) }
        val prKind = transactionRunner.run {
            sessionRepository.moveSets(found.session.id, styleIds, exerciseId)
            val romBook = getRomBookUseCase.execute().first()
            val kinds = sets.filter { it.id in videoIds }.associate { set ->
                val videoId = videoIds.getValue(set.id)
                val kind = if (set.setType == SetType.WARMUP) null
                else checkSetPrUseCase.execute(exerciseId, set.weightKg, set.reps, setLogId = set.id)
                barPathRepository.updateChecks(videoId, kind != null, measured[videoId]?.checked(videoId, exerciseId, styleIds[set.id], romBook))
                set.id to kind
            }
            kinds[setLogId]
        }
        runCatching { backupRepository.scheduleAutoBackup() }
        return ChangedExercise(sets.size, prKind, extraKgIn)
    }

    /** An old gallery video that never got a set. */
    suspend fun executeWithoutSet(analysisId: Long, exerciseId: Int, measure: suspend (Long) -> MeasuredVideo?): ChangedExercise {
        val measured = measure(analysisId)
        transactionRunner.run {
            barPathRepository.changeExercise(analysisId, exerciseId)
            val confidence = measured?.checked(analysisId, exerciseId, styleId = null, getRomBookUseCase.execute().first())
            barPathRepository.updateChecks(analysisId, isPr = false, confidence = confidence)
        }
        runCatching { backupRepository.scheduleAutoBackup() }
        return ChangedExercise(movedSets = 0, prKind = null)
    }

    private class Found(val session: WorkoutSession, val exerciseId: Int, val sameExercise: List<SetLog>)

    private suspend fun find(setLogId: Long): Found? {
        val logged = sessionRepository.getLoggedSet(setLogId) ?: return null
        val session = sessionRepository.getSessionById(logged.sessionId).first() ?: return null
        return Found(session, logged.exerciseId, session.exerciseLogs.filter { it.exercise.id == logged.exerciseId }.flatMap { it.sets })
    }

    private suspend fun MeasuredVideo.checked(videoId: Long, exerciseId: Int, styleId: Long?, romBook: RomBook): MeasurementConfidence {
        val savedAtMs = barPathRepository.getVideoAnalysis(videoId)?.createdAtMs ?: Long.MAX_VALUE
        return RomCheck.judge(confidence, romsCm, romBook.usualRomCm(exerciseId, styleId, beforeMs = savedAtMs)).first
    }

    /**
     * "Add kg when all reps are done" isn't remembered per workout, and the plan's kg may have changed since. So this only looks
     * whether the rule is on and all planned reps were there.
     */
    private suspend fun extraKgIn(session: WorkoutSession, exerciseId: Int, sets: List<SetLog>): String? {
        val template = if (session.programDayId != null) {
            programRepository.getPrograms().first().flatMap { it.days }.firstOrNull { it.id == session.programDayId }?.template
        } else {
            templateRepository.getAllTemplates().first().firstOrNull { it.name == session.title }
        } ?: return null
        val withoutKg = template.exercises.filter { it.exerciseId == exerciseId }
            .map { exercise -> exercise.copy(sets = exercise.sets.map { it.copy(targetKg = null) }) }
        return template.name.takeIf { LoadProgression.earned(withoutKg, mapOf(exerciseId to sets)).isNotEmpty() }
    }
}
