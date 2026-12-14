package com.example.phoneautomations

import com.example.phoneautomations.data.ActionType
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.RuleAction
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.TriggerConfig
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.scheduler.GeofenceValidator
import com.example.phoneautomations.sos.SosMessageBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2LogicTest {

    @Test
    fun geofenceRadiusAndCoordinates_enforcesLimitsAndDirection() {
        assertEquals(100, GeofenceValidator.clampRadius(20))
        assertEquals(1000, GeofenceValidator.clampRadius(2500))
        assertEquals(350, GeofenceValidator.clampRadius(350))

        assertTrue(GeofenceValidator.isValidCoordinates(12.9716, 77.5946))
        assertFalse(GeofenceValidator.isValidCoordinates(95.0, 77.5))
        assertFalse(GeofenceValidator.isValidCoordinates(12.0, -200.0))

        assertEquals(TriggerType.LOCATION_ENTER.name, GeofenceValidator.transitionLabel(true))
        assertEquals(TriggerType.LOCATION_EXIT.name, GeofenceValidator.transitionLabel(false))
        assertTrue(GeofenceValidator.isLocationTrigger(TriggerType.LOCATION_ENTER))
        assertTrue(GeofenceValidator.isLocationTrigger(TriggerType.LOCATION_EXIT))
        assertFalse(GeofenceValidator.isLocationTrigger(TriggerType.TIME))
    }

    @Test
    fun sosMessage_includesLocationOnlyWhenAvailable() {
        val withLoc = SosMessageBuilder.buildMessage("Need help at home", 12.97, 77.59)
        assertTrue(withLoc.contains("Need help at home"))
        assertTrue(withLoc.contains("https://maps.google.com/?q=12.97,77.59"))

        val withoutLoc = SosMessageBuilder.buildMessage("Need help at home", null, null)
        assertEquals("Need help at home", withoutLoc)
        assertFalse(withoutLoc.contains("maps.google.com"))
    }

    @Test
    fun sosTimeout_expiresAtSixtySeconds() {
        val start = 1_000_000L
        assertTrue(SosMessageBuilder.isConfirmationActive(start, start + 59_999L))
        assertFalse(SosMessageBuilder.isConfirmationActive(start, start + 60_000L))
        assertFalse(SosMessageBuilder.isConfirmationActive(start, start + 75_000L))
        assertFalse(SosMessageBuilder.isConfirmationActive(start, start - 10L))
    }

    @Test
    fun sosContacts_capsAtFiveAndRoundTripsLocationAndSosRule() {
        val raw = listOf(" 111 ", "222", "333", "444", "555", "666", "222")
        val cleaned = SosMessageBuilder.sanitizeContacts(raw)
        assertEquals(listOf("111", "222", "333", "444", "555"), cleaned)

        val rule = AutomationRule(
            id = 7L,
            name = "Leave Office Safety",
            enabled = true,
            triggerType = TriggerType.LOCATION_EXIT,
            triggerConfig = TriggerConfig(
                placeName = "Office",
                latitude = 12.9716,
                longitude = 77.5946,
                radiusMeters = 2500, // should clamp to 1000
            ),
            actions = listOf(
                RuleAction(
                    type = ActionType.SOS_MESSAGE,
                    sosContacts = listOf("+911234567890"),
                    sosMessage = "Heading home",
                    ownNumber = "+919876543210",
                ),
                RuleAction(type = ActionType.OPEN_DIALER, dialNumber = "112"),
            ),
            createdAt = 1_700_000_000_000L,
        )
        val restored = RuleCodec.fromEntity(RuleCodec.toEntity(rule))
        assertEquals(TriggerType.LOCATION_EXIT, restored.triggerType)
        assertEquals("Office", restored.triggerConfig.placeName)
        assertEquals(1000, restored.triggerConfig.radiusMeters)
        assertEquals(listOf("+911234567890"), restored.actions[0].sosContacts)
        assertEquals("112", restored.actions[1].dialNumber)
    }
}
