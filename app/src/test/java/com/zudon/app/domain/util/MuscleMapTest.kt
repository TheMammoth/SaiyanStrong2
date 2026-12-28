package com.zudon.app.domain.util

import androidx.compose.ui.graphics.vector.PathParser
import com.zudon.app.domain.model.Muscle
import com.zudon.app.domain.model.MuscleMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real file. */
class MuscleMapTest {
    private val text = File("src/main/assets/muscle_map.json").readText()
    private val map = Json { ignoreUnknownKeys = true }.decodeFromString<MuscleMap>(text)
    private val sides = listOf(map.front, map.back)

    @Test fun `each man is 100 by 200`() = assertEquals(100f to 200f, map.width to map.height)

    @Test fun `every path can be parsed`() = sides.flatMap { it.muscles.values + it.body }.forEach {
        assertTrue(it, PathParser().parsePathString(it).toNodes().isNotEmpty())
    }

    @Test fun `every muscle is on the front or on the back`() = assertEquals(Muscle.entries.toSet(), sides.flatMap { it.muscles.keys }.toSet())

    @Test fun `there is no unknown name`() = listOf("front", "back").forEach { side ->
        val names = Json.parseToJsonElement(text).jsonObject.getValue(side).jsonObject.getValue("muscles").jsonObject.keys
        assertEquals(emptySet<String>(), names - Muscle.entries.map { it.name }.toSet())
    }
}
