package com.saiyanstrong.domain

import com.saiyanstrong.domain.util.BodyField
import com.saiyanstrong.domain.util.BodyMeasurementValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BodyMeasurementValidatorTest {
    @Test fun `comma and dot both parse`() {
        assertEquals(82.5, BodyMeasurementValidator.parse("82,5")!!, 1e-9)
        assertEquals(82.5, BodyMeasurementValidator.parse(" 82.5 ")!!, 1e-9)
        assertNull(BodyMeasurementValidator.parse("abc"))
    }

    @Test fun `range check`() {
        assertNotNull(BodyMeasurementValidator.validate(BodyField.HEIGHT, "100", emptyMap()))
        assertNull(BodyMeasurementValidator.validate(BodyField.HEIGHT, "180", emptyMap()))
        assertNotNull(BodyMeasurementValidator.validate(BodyField.FOREARM, "45", emptyMap()))
    }

    @Test fun `required vs optional blank`() {
        assertNotNull(BodyMeasurementValidator.validate(BodyField.HEIGHT, "", emptyMap()))
        assertNull(BodyMeasurementValidator.validate(BodyField.UPPER_ARM, "", emptyMap()))
    }

    @Test fun `knuckle below shoulder below height`() {
        val values = mapOf(BodyField.HEIGHT to 180.0, BodyField.SHOULDER_HEIGHT to 148.0)
        assertNull(BodyMeasurementValidator.validate(BodyField.KNUCKLE_HEIGHT, "79", values))
        assertEquals(
            "Shoulder height should be lower than your height.",
            BodyMeasurementValidator.validate(BodyField.SHOULDER_HEIGHT, "185", mapOf(BodyField.HEIGHT to 180.0))
        )
        assertNotNull(BodyMeasurementValidator.validate(BodyField.SHOULDER_HEIGHT, "105", mapOf(BodyField.KNUCKLE_HEIGHT to 106.0)))
    }

    @Test fun `shoulder must fit the height, hip must be above the knee`() {
        val at183 = mapOf(BodyField.HEIGHT to 183.0)
        assertNotNull(BodyMeasurementValidator.validate(BodyField.SHOULDER_HEIGHT, "178", at183))
        assertNull(BodyMeasurementValidator.validate(BodyField.SHOULDER_HEIGHT, "150", at183))
        assertNotNull(BodyMeasurementValidator.validate(BodyField.HIP_HEIGHT, "66", mapOf(BodyField.KNEE_HEIGHT to 50.0)))
        assertNull(BodyMeasurementValidator.validate(BodyField.HIP_HEIGHT, "95", mapOf(BodyField.KNEE_HEIGHT to 50.0)))
    }
}
