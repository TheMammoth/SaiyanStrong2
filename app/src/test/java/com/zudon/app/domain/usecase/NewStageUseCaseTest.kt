package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.StageStep
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which new level is shown, and that a replay on the page with all levels leaves that alone. */
class NewStageUseCaseTest {

    private var saved: ZudonStage? = ZudonStage.PEAK_HUMAN
    private var savedRank: Rank? = Rank.of(ZudonStage.PEAK_HUMAN.threshold)
    private var timesSaved = 0

    /** Only the functions about the last shown level and rank; anything else fails, so nothing else can be saved without notice. */
    private val users = fake<UserRepository> { name, arguments ->
        when (name) {
            "getLastShownStage" -> flowOf(saved)
            "setLastShownStage" -> {
                saved = arguments.first() as ZudonStage
                timesSaved++
            }
            "getLastShownRank" -> flowOf(savedRank)
            "setLastShownRank" -> {
                savedRank = arguments.first() as Rank
                timesSaved++
            }
            else -> error("$name was not expected")
        }
    }

    private fun useCase(power: Int) = NewStageUseCase(
        users,
        GetEvolutionStageUseCase(
            fake<SessionRepository> { name, _ -> if (name == "getTotalPowerEarned") flowOf(power) else error("$name was not expected") },
            CalculatePowerLevelUseCase()
        )
    )

    private inline fun <reified T> fake(crossinline answer: (name: String, arguments: List<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, arguments ->
            answer(method.name, arguments.orEmpty().toList())
        } as T

    @Test
    fun `a replay goes from the level before to the tapped one, and Human has none`() {
        val useCase = useCase(power = 0)
        assertNull(useCase.replayOf(ZudonStage.HUMAN))
        assertEquals(
            ZudonStage.entries.zipWithNext { before, stage -> StageStep(before, stage) },
            ZudonStage.entries.drop(1).map { useCase.replayOf(it) }
        )
    }

    @Test
    fun `a replay doesn't change the saved level, and the real new level still comes, once`() = runBlocking {
        val useCase = useCase(ZudonStage.SUPERHUMAN.threshold)
        ZudonStage.entries.forEach { useCase.replayOf(it) }
        assertEquals(ZudonStage.PEAK_HUMAN, saved)
        assertEquals(0, timesSaved)

        assertEquals(StageStep(ZudonStage.PEAK_HUMAN, ZudonStage.SUPERHUMAN), useCase.takeStep())
        assertEquals(ZudonStage.SUPERHUMAN, saved)
        useCase.replayOf(ZudonStage.COSMIC)
        assertNull(useCase.takeStep())
        assertEquals(2, timesSaved) // the level and its rank
    }

    @Test
    fun `a new rank is taken once, several at once only the highest`() = runBlocking {
        val useCase = useCase(ZudonStage.PEAK_HUMAN.ranks[2].threshold)
        assertNull(useCase.takeStep())
        assertEquals(ZudonStage.PEAK_HUMAN.ranks[2], useCase.takeRank())
        assertNull(useCase.takeRank())
        assertEquals(ZudonStage.PEAK_HUMAN.ranks[2], savedRank)
    }

    @Test
    fun `with a new level there is no panel, not before its page and not after it`() = runBlocking {
        val useCase = useCase(ZudonStage.SUPERHUMAN.ranks[1].threshold)
        assertNull(useCase.takeRank())
        assertEquals(StageStep(ZudonStage.PEAK_HUMAN, ZudonStage.SUPERHUMAN), useCase.takeStep())
        assertNull(useCase.takeRank())
        assertEquals(ZudonStage.SUPERHUMAN.ranks[1], savedRank)
    }

    @Test
    fun `the first start of this version shows nothing and remembers the rank`() = runBlocking {
        savedRank = null
        val useCase = useCase(ZudonStage.PEAK_HUMAN.ranks[1].threshold)
        useCase.startRemembering()
        assertEquals(ZudonStage.PEAK_HUMAN.ranks[1], savedRank)
        assertNull(useCase.takeRank())
    }

    @Test
    fun `a rank reached again after a deleted workout isn't news`() = runBlocking {
        savedRank = ZudonStage.PEAK_HUMAN.ranks[1]
        assertNull(useCase(ZudonStage.PEAK_HUMAN.threshold).takeRank())
        assertEquals(ZudonStage.PEAK_HUMAN.ranks[1], savedRank)
        assertNull(useCase(ZudonStage.PEAK_HUMAN.ranks[1].threshold).takeRank())
    }

    @Test
    fun `after a restore the rank of the backup counts as shown`() = runBlocking {
        val useCase = useCase(ZudonStage.PEAK_HUMAN.ranks[2].threshold)
        useCase.rememberCurrent()
        assertNull(useCase.takeRank())
        // Also a backup with less than before.
        useCase(ZudonStage.HUMAN.ranks[1].threshold).rememberCurrent()
        assertEquals(ZudonStage.HUMAN.ranks[1], savedRank)
    }
}
