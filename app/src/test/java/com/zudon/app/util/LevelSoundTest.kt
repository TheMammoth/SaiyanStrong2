package com.zudon.app.util

import com.zudon.app.R
import com.zudon.app.domain.model.ZudonStage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelSoundTest {
    private val newLevels = ZudonStage.entries.drop(1)

    @Test
    fun `every new level has its own hit`() {
        val sounds = listOf(
            R.raw.level_hit_2, R.raw.level_hit_3, R.raw.level_hit_4, R.raw.level_hit_5, R.raw.level_hit_6, R.raw.level_hit_7, R.raw.level_hit_8
        )
        assertEquals(sounds, newLevels.map(::levelSound))
    }

    @Test
    fun `the hits can be read and get longer`() {
        val lengths = newLevels.map { wavSound(File("src/main/res/raw/level_hit_${it.ordinal + 1}.wav").readBytes()).durationMs }
        assertTrue(lengths.first() > 0)
        lengths.zipWithNext().forEach { (lower, higher) -> assertTrue(higher > lower) }
    }
}
