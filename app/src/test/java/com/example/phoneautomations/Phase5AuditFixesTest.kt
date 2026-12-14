package com.example.phoneautomations

import com.example.phoneautomations.scheduler.GeofenceValidator
import com.example.phoneautomations.sos.SosMessageBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase5AuditFixesTest {

    @Test
    fun geofenceRejectsUnsetAndNaNCoordinates() {
        assertFalse(GeofenceValidator.isValidCoordinates(0.0, 0.0))
        assertFalse(GeofenceValidator.isValidCoordinates(Double.NaN, 78.4))
        assertFalse(GeofenceValidator.isValidCoordinates(17.3, Double.NaN))
        assertTrue(GeofenceValidator.isValidCoordinates(17.3850, 78.4867))
    }

    @Test
    fun sosPicksFreshestLocationByTimestamp() {
        assertNull(SosMessageBuilder.pickFreshestLocation(emptyList()))
        val picked = SosMessageBuilder.pickFreshestLocation(
            listOf(
                Triple(12.0, 77.0, 1_000L), // older GPS
                Triple(17.385, 78.486, 5_000L), // freshest network fix
                Triple(13.0, 80.0, 2_000L), // older passive fix
            )
        )
        assertEquals(17.385 to 78.486, picked)
    }
}
