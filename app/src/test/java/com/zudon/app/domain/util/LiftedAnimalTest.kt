package com.zudon.app.domain.util

import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LiftedAnimalTest {
    private fun workFor(animal: Animal, heightM: Double) = animal.weightKg * 9.81 * heightM / 1000
    private fun lifted(kilojoules: Double?, turn: Int = 0) = LiftedAnimal.of(kilojoules, isEstimated = false, turn = turn)

    @Test fun `height is work over weight`() {
        assertEquals(1.2317, LiftedAnimal.heightM(14.5, Animal.GIRAFFE), 0.0001)
    }

    @Test fun `an animal fits from half a metre to four metres`() {
        assertEquals(listOf(Animal.POLAR_BEAR, Animal.HORSE, Animal.GIRAFFE, Animal.RHINOCEROS), LiftedAnimal.fitting(14.5))
        assertTrue(Animal.GIRAFFE in LiftedAnimal.fitting(workFor(Animal.GIRAFFE, 0.5)))
        assertTrue(Animal.GIRAFFE !in LiftedAnimal.fitting(workFor(Animal.GIRAFFE, 0.49)))
        assertTrue(Animal.GIRAFFE in LiftedAnimal.fitting(workFor(Animal.GIRAFFE, 4.0)))
        assertTrue(Animal.GIRAFFE !in LiftedAnimal.fitting(workFor(Animal.GIRAFFE, 4.01)))
    }

    @Test fun `there is an animal for every work between the lightest and the heaviest`() {
        var kilojoules = workFor(Animal.POLAR_BEAR, 0.5)
        while (kilojoules < workFor(Animal.BLUE_WHALE, 4.0)) {
            assertTrue("$kilojoules kJ", LiftedAnimal.fitting(kilojoules).isNotEmpty())
            kilojoules *= 1.05
        }
    }

    @Test fun `workouts take turns, and the same one keeps its animal`() {
        val fitting = LiftedAnimal.fitting(14.5)
        assertEquals(fitting + fitting, (0 until 2 * fitting.size).map { lifted(14.5, it)!!.animal })
        assertNotEquals(lifted(14.5, 47)!!.animal, lifted(14.5, 48)!!.animal)
        assertEquals(lifted(14.5, 47), lifted(14.5, 47))
    }

    @Test fun `too little or unknown work shows nothing`() {
        assertNull(lifted(null))
        assertNull(lifted(0.0))
        assertNull(lifted(workFor(Animal.POLAR_BEAR, 0.49)))
    }

    @Test fun `more than fits is the blue whale with the real height`() {
        val lifted = lifted(workFor(Animal.BLUE_WHALE, 12.0), turn = 3)!!
        assertEquals(Animal.BLUE_WHALE, lifted.animal)
        assertEquals(12.0, lifted.heightM, 1e-6)
    }

    @Test fun `the next week or month is the next turn`() {
        val zone = ZoneId.of("Europe/Tirane")
        fun ms(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()
        fun turn(kind: RecapKind, start: LocalDate, end: LocalDate) = LiftedAnimal.turnOf(RecapPeriod(kind, ms(start), ms(end)), zone)
        val monday = LocalDate.of(2026, 12, 14)
        val week = turn(RecapKind.WEEK, monday, monday.plusWeeks(1))
        assertEquals(week + 1, turn(RecapKind.WEEK, monday.plusWeeks(1), monday.plusWeeks(2)))
        val december = LocalDate.of(2026, 12, 1)
        val month = turn(RecapKind.MONTH, december, december.plusMonths(1))
        assertEquals(month + 1, turn(RecapKind.MONTH, december.plusMonths(1), december.plusMonths(2)))
    }
}
