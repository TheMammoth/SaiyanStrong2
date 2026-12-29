package com.zudon.app.data.repository

import com.zudon.app.data.local.dao.LiftStyleDao
import com.zudon.app.data.local.entity.LiftStyleEntity
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.StyledLift
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The first styles of every lift, and which one a new set gets. */
class LiftStyleDefaultsTest {

    /** Like the table: a row whose id is there already is left alone. */
    private class FakeDao : LiftStyleDao {
        val rows = sortedMapOf<Long, LiftStyleEntity>()
        override fun getAll() = flowOf(rows.values.toList())
        override suspend fun insert(style: LiftStyleEntity): Long = ((rows.keys.maxOrNull() ?: 0L) + 1).also { rows[it] = style.copy(id = it) }
        override suspend fun insertMissing(styles: List<LiftStyleEntity>) = styles.forEach { rows.putIfAbsent(it.id, it) }
        override suspend fun update(style: LiftStyleEntity) { rows[style.id] = style }
        override suspend fun archive(id: Long) { rows[id] = rows.getValue(id).copy(archived = true) }
        override suspend fun restoreForExercise(exerciseId: Int) =
            rows.values.filter { it.exerciseId == exerciseId }.forEach { rows[it.id] = it.copy(archived = false) }
        override suspend fun deleteAll() = rows.clear()
    }

    private val dao = FakeDao()
    private val repository = LiftStyleRepositoryImpl(dao)

    /** What every start of the app does. */
    private suspend fun start() = dao.insertMissing(LiftStyleEntity.DEFAULTS)
    private suspend fun newSet(lift: StyledLift, reps: Int) = LiftStyle.forReps(repository.getAll().first()[lift.exerciseId].orEmpty(), reps)?.name

    @Test
    fun `the widths of the spec, with fixed ids`() {
        val grips = LiftStyleEntity.DEFAULTS.filter { it.gripWidthCm != null }.associate { it.id to (it.name to it.gripWidthCm) }
        assertEquals(
            mapOf(
                721L to ("Normal" to 60.0), 722L to ("Narrow" to 35.0), 723L to ("Wide" to 85.0),
                731L to ("Normal" to 40.0), 732L to ("Narrow" to 25.0), 733L to ("Wide" to 60.0),
                521L to ("Normal" to 50.0), 523L to ("Wide" to 65.0), 681L to ("Normal" to 50.0), 683L to ("Wide" to 65.0)
            ),
            grips
        )
        assertEquals(listOf(11L, 12L, 21L, 22L, 31L, 32L, 401L), LiftStyleEntity.DEFAULTS.filter { it.gripWidthCm == null }.map { it.id })
        assertEquals(LiftStyleEntity.DEFAULTS.size, LiftStyleEntity.DEFAULTS.map { it.id }.toSet().size)
    }

    @Test
    fun `they are added once, a removed or renamed one stays as it is`() = runBlocking {
        start()
        dao.archive(722)
        repository.save(repository.getAll().first().getValue(72).first { it.id == 723L }.copy(name = "Rings", gripWidthCm = 90.0))
        val before = dao.rows.toMap()
        start()
        assertEquals(before, dao.rows.toMap())
        assertEquals("Rings", dao.rows.getValue(723L).name)
        assertEquals(true, dao.rows.getValue(722L).archived)
    }

    @Test
    fun `an own style of an older version keeps its id next to the new ones`() = runBlocking {
        dao.insertMissing(LiftStyleEntity.DEFAULTS.filter { it.exerciseId <= 3 })
        val own = dao.insert(LiftStyleEntity(exerciseId = 1, name = "High bar", role = "CUSTOM"))
        start()
        assertEquals("High bar", dao.rows.getValue(own).name)
        assertEquals(LiftStyleEntity.DEFAULTS.size + 1, dao.rows.size)
    }

    @Test
    fun `a new set gets Competition or Gym by its reps, a grip lift and the overhead press always Normal`() = runBlocking {
        start()
        StyledLift.entries.forEach { lift ->
            assertEquals("$lift", if (lift.startsWithNormal) "Normal" else "Competition", newSet(lift, reps = 1))
            assertEquals("$lift", if (lift.startsWithNormal) "Normal" else "Gym", newSet(lift, reps = 5))
        }
    }

    @Test
    fun `a removed style is never replaced by another one`() = runBlocking {
        start()
        LiftStyleEntity.DEFAULTS.filter { it.name == "Competition" || it.name == "Normal" }.forEach { dao.archive(it.id) }
        StyledLift.entries.forEach { lift ->
            assertNull("$lift", newSet(lift, reps = 1))
            assertEquals("$lift", if (lift.startsWithNormal) null else "Gym", newSet(lift, reps = 5))
        }
    }
}
