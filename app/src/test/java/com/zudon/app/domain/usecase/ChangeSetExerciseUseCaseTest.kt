package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.LoggedSet
import com.zudon.app.domain.model.MeasuredRom
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.StyleRole
import com.zudon.app.domain.model.WorkoutTemplate
import com.zudon.app.domain.model.VideoAnalysisSummary
import com.zudon.app.domain.model.WorkoutSession
import com.zudon.app.domain.repository.TransactionRunner
import com.zudon.app.domain.util.SetPlace
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

/** A moved set gets the style a new set of the new exercise would get. */
class ChangeSetExerciseUseCaseTest {
    private val bench = Exercise(3, "Bench Press (Barbell)", ExerciseCategory.PUSH, emptyList(), emptyList(), "", "")
    private val single = SetLog(id = 1, setNumber = 1, weightKg = 100.0, reps = 1, timestampMs = 1, styleId = 31)
    private val five = SetLog(id = 2, setNumber = 2, weightKg = 80.0, reps = 5, timestampMs = 2, styleId = 32)
    private val styles = mapOf(
        3 to listOf(LiftStyle(31, 3, "Competition", StyleRole.COMPETITION), LiftStyle(32, 3, "Gym", StyleRole.GYM)),
        52 to listOf(LiftStyle(521, 52, "Normal", StyleRole.GYM, gripWidthCm = 50.0), LiftStyle(523, 52, "Wide", gripWidthCm = 65.0))
    )
    private var moved: Pair<Any?, Any?>? = null

    /** Anything that isn't in [answers] fails. */
    private inline fun <reified T> fake(answers: Map<String, (List<Any?>) -> Any?> = emptyMap()): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, arguments ->
            (answers[method.name] ?: error("${method.name} was not expected"))(arguments.orEmpty().toList())
        } as T

    private fun useCase(styles: Map<Int, List<LiftStyle>>): ChangeSetExerciseUseCase {
        val session = WorkoutSession(7, 0, 0, listOf(ExerciseLog(1, bench, listOf(single, five), 0)), 500.0, 0)
        val sessions = fake<com.zudon.app.domain.repository.SessionRepository>(
            mapOf(
                "getLoggedSet" to { _ -> LoggedSet(7, 3, single, SetPlace(listOf(SetType.WORK, SetType.WORK), 0)) },
                "getSessionById" to { _ -> flowOf(session) },
                "moveSets" to { arguments -> moved = arguments[1] to arguments[2] }
            )
        )
        val liftStyles = fake<com.zudon.app.domain.repository.LiftStyleRepository>(mapOf("getAll" to { _ -> flowOf(styles) }))
        val romBook = GetRomBookUseCase(
            fake(mapOf("getAll" to { _ -> emptyMap<Int, Any>() })),
            fake(mapOf("getTapeRoms" to { _ -> flowOf(emptyList<MeasuredRom>()) }, "getVideoRoms" to { _ -> flowOf(emptyList<MeasuredRom>()) })),
            fake(mapOf("getLatest" to { _ -> flowOf(null) })), liftStyles
        )
        return ChangeSetExerciseUseCase(
            sessions, fake(mapOf("getAnalysisSummariesForSets" to { _ -> flowOf(emptyMap<Long, VideoAnalysisSummary>()) })), liftStyles,
            fake(mapOf("getAllTemplates" to { _ -> flowOf(emptyList<WorkoutTemplate>()) })), fake(), CheckSetPrUseCase(sessions, fake()), romBook,
            fake(mapOf("scheduleAutoBackup" to { _ -> Unit })),
            object : TransactionRunner { override suspend fun <T> run(block: suspend () -> T): T = block() }
        )
    }

    @Test
    fun `bench sets moved to dips get Normal, the single too`() = runBlocking {
        val changed = useCase(styles).execute(setLogId = 1, exerciseId = 52, allSets = true) { null }
        assertEquals(mapOf(1L to 521L, 2L to 521L) to 52, moved)
        assertEquals(2, changed!!.movedSets)
    }

    @Test
    fun `without Normal they get no style`() = runBlocking {
        val removed = styles + (52 to styles.getValue(52).map { it.copy(archived = it.role == StyleRole.GYM) })
        useCase(removed).execute(setLogId = 1, exerciseId = 52, allSets = false) { null }
        assertEquals(mapOf(1L to null) to 52, moved)
    }
}
