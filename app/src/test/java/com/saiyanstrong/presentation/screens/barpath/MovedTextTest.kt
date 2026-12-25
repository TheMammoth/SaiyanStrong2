package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.usecase.ChangedExercise
import org.junit.Assert.assertEquals
import org.junit.Test

class MovedTextTest {

    @Test
    fun `says what moved and where`() {
        assertEquals("Moved to Bench Press (Barbell)", movedText(ChangedExercise(1, null), "Squat (Barbell)", "Bench Press (Barbell)"))
        assertEquals("4 sets moved to Bench Press (Barbell)", movedText(ChangedExercise(4, null), "Squat (Barbell)", "Bench Press (Barbell)"))
    }

    @Test
    fun `says where kg may have been added`() {
        assertEquals(
            "Moved to Bench. \"Legs\" may have added kg to Squat, check it there.",
            movedText(ChangedExercise(1, null, extraKgIn = "Legs"), "Squat", "Bench")
        )
    }
}
