package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.LiftStyleRepository
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.TrainingCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.ZoneId
import javax.inject.Inject

/** All training data as CSV: file name → its text. */
class ExportTrainingDataUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository,
    private val barPathRepository: BarPathRepository,
    private val programRepository: ProgramRepository,
    private val liftStyleRepository: LiftStyleRepository,
    private val getWorkContextUseCase: GetWorkContextUseCase
) {
    suspend fun execute(): Map<String, String> = withContext(Dispatchers.Default) {
        val sessions = sessionRepository.getAllSessions().first()
        val stylesById = liftStyleRepository.getAll().first().values.flatten().associateBy { it.id }
        val csv = TrainingCsv(ZoneId.systemDefault())
        mapOf(
            "sets.csv" to csv.sets(sessions, stylesById, getWorkContextUseCase.execute().first()),
            "bodyweight.csv" to csv.bodyweight(userRepository.getBodyWeightLogs().first()),
            "video_reps.csv" to csv.videoReps(barPathRepository.getSavedVideoReps(), sessions),
            "programs.csv" to csv.programs(programRepository.getPrograms().first(), sessions)
        )
    }
}
