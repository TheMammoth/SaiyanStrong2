package com.zudon.app.presentation.components

import com.zudon.app.domain.model.Rank
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelViewTest {
    private class Box(val width: Float, val height: Float, val room: Float)

    private val boxes = listOf(
        Box(1080f, 300f, 36f), Box(300f, 1080f, 36f), Box(1000f, 1000f, 0f), Box(204f, 168f, 0f), Box(420f, 396f, 36f), Box(6f, 6f, 1f), Box(1f, 40f, 0f)
    )

    /** Left, top, right and bottom of what [view] has to show, in the box. */
    private fun seen(view: LevelView, box: Box): List<Float> {
        val place = view.place(box.width, box.height, box.room)
        val unit = place.size / 256
        return listOf(
            place.left + (128 + view.left) * unit, place.top + (250 + view.top) * unit,
            place.left + (128 + view.right) * unit, place.top + (250 + view.bottom) * unit
        )
    }

    @Test
    fun `what a view shows is completely inside every box`() = LevelView.entries.forEach { view ->
        boxes.forEach { box ->
            val (left, top, right, bottom) = seen(view, box)
            val slack = 0.01f + box.width.coerceAtLeast(box.height) / 10_000
            assertTrue("$view ${box.width} x ${box.height}", left >= box.room - slack && top >= box.room - slack)
            assertTrue("$view ${box.width} x ${box.height}", right <= box.width - box.room + slack && bottom <= box.height - box.room + slack)
        }
    }

    @Test
    fun `it is as big as fits, in the middle`() = LevelView.entries.forEach { view ->
        boxes.forEach { box ->
            val (left, top, right, bottom) = seen(view, box)
            val slack = 0.01f + box.width.coerceAtLeast(box.height) / 10_000
            val isFull = right - left >= box.width - 2 * box.room - slack || bottom - top >= box.height - 2 * box.room - slack
            assertTrue("$view ${box.width} x ${box.height}", isFull)
            assertEquals(box.width / 2, (left + right) / 2, slack)
        }
    }

    @Test
    fun `whole stands at the bottom, close and the bar start at the top`() {
        val tall = Box(300f, 1080f, 36f)
        assertEquals(1080f - 36f, seen(LevelView.WHOLE, tall)[3], 0.1f)
        assertEquals(36f, seen(LevelView.CLOSE, tall)[1], 0.1f)
        assertEquals(36f, seen(LevelView.BAR, tall)[1], 0.1f)
    }

    @Test
    fun `every rank has its files and there are no others`() {
        val named = Rank.all.flatMap { rank -> listOf(true, false).map { levelFile(rank, it) } }.toSet()
        val files = File("src/main/assets/levels").listFiles().orEmpty().map { "levels/${it.name}" }.toSet()
        assertEquals(files, named)
    }

    @Test
    fun `every rank II and III has its plate, inside the picture of the bar and further out than the one before`() = Rank.all.forEach { rank ->
        val plate = plateOf(rank)
        assertEquals(rank.key, rank.number > 1, plate != null)
        if (plate == null) return@forEach
        assertTrue(rank.key, plate.x + plate.halfWidth <= LevelView.BAR.right)
        assertTrue(rank.key, plate.y - plate.halfHeight >= LevelView.BAR.top && plate.y + plate.halfHeight <= LevelView.BAR.bottom)
        if (rank.number == 3) assertTrue(rank.key, plate.x > plateOf(rank.stage.ranks[1])!!.x)
    }

    @Test
    fun `only the first three levels have a day and a night picture`() = Rank.all.forEach { rank ->
        assertEquals(rank.key, rank.stage.ordinal < 3, levelFile(rank, isNight = true) != levelFile(rank, isNight = false))
    }

    @Test
    fun `a picture is loaded as small as possible but never smaller than drawn`() {
        assertEquals(1, levelSampleSize(3000f))
        assertEquals(1, levelSampleSize(769f))
        assertEquals(2, levelSampleSize(768f))
        assertEquals(8, levelSampleSize(100f))
        assertTrue(levelSampleSize(0f) >= 1)
    }
}
