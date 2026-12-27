package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.ZudonStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatePowerLevelUseCaseTest {
    private val useCase = CalculatePowerLevelUseCase()

    @Test
    fun `one below, exactly at and above every limit`() {
        ZudonStage.entries.zipWithNext().forEach { (before, stage) ->
            assertEquals(before, useCase.getPowerLevel(stage.threshold - 1).stage)
            assertEquals(stage, useCase.getPowerLevel(stage.threshold).stage)
            assertEquals(0f, useCase.getPowerLevel(stage.threshold).progressToNext.takeIf { stage != ZudonStage.COSMIC } ?: 0f, 0f)
            assertEquals(stage, useCase.getPowerLevel(stage.threshold + 1).stage)
        }
    }

    @Test
    fun `the first level starts at nothing and the last one has no next`() {
        assertEquals(ZudonStage.HUMAN, useCase.getPowerLevel(0).stage)
        assertEquals(ZudonStage.HUMAN, useCase.getPowerLevel(1).stage)
        assertEquals(1f, useCase.getPowerLevel(ZudonStage.COSMIC.threshold).progressToNext, 0f)
    }

    @Test
    fun `eight levels, each higher than the one before`() {
        assertEquals(8, ZudonStage.entries.size)
        assertTrue(ZudonStage.entries.zipWithNext().all { (before, next) -> before.threshold < next.threshold })
    }
}
