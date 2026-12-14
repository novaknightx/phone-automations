package com.example.phoneautomations

import com.example.phoneautomations.data.ActionType
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.BackupCodec
import com.example.phoneautomations.data.RingerModeOption
import com.example.phoneautomations.data.RuleAction
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.RuleCondition
import com.example.phoneautomations.data.StarterTemplates
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.scheduler.ConditionEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class Phase3LogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun cal(year: Int, monthZero: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(utc).apply {
            set(year, monthZero, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun conditionEvaluator_handlesDaytimeAndOvernightWindows() {
        val daytime = RuleCondition(useTimeWindow = true, startHour = 9, startMinute = 0, endHour = 17, endMinute = 0)
        assertTrue(ConditionEvaluator.shouldRun(daytime, cal(2026, Calendar.JUNE, 10, 12, 0), utc))
        assertFalse(ConditionEvaluator.shouldRun(daytime, cal(2026, Calendar.JUNE, 10, 19, 30), utc))

        val overnight = RuleCondition(useTimeWindow = true, startHour = 22, startMinute = 0, endHour = 7, endMinute = 0)
        assertTrue(ConditionEvaluator.shouldRun(overnight, cal(2026, Calendar.JUNE, 10, 23, 15), utc))
        assertTrue(ConditionEvaluator.shouldRun(overnight, cal(2026, Calendar.JUNE, 11, 6, 45), utc))
        assertFalse(ConditionEvaluator.shouldRun(overnight, cal(2026, Calendar.JUNE, 10, 14, 0), utc))
    }

    @Test
    fun conditionEvaluator_respectsWeekdays() {
        // 2026-06-10 is a Wednesday
        val wedOnly = RuleCondition(weekdays = setOf(Calendar.WEDNESDAY))
        assertTrue(ConditionEvaluator.shouldRun(wedOnly, cal(2026, Calendar.JUNE, 10, 12, 0), utc))
        assertFalse(ConditionEvaluator.shouldRun(wedOnly, cal(2026, Calendar.JUNE, 11, 12, 0), utc))
    }

    @Test
    fun phase3ActionsAndCondition_roundTripThroughCodecAndBackup() {
        val original = AutomationRule(
            id = 99L,
            name = "Night Battery",
            enabled = true,
            triggerType = TriggerType.BATTERY_LOW,
            condition = RuleCondition(useTimeWindow = true, startHour = 22, endHour = 7),
            actions = listOf(
                RuleAction(ActionType.RINGER_MODE, ringerMode = RingerModeOption.VIBRATE),
                RuleAction(ActionType.FLASHLIGHT, flashlightOn = true),
                RuleAction(ActionType.WAIT, waitSeconds = 120), // clamps to 30
                RuleAction(ActionType.OPEN_URL, url = "javascript:alert(1)"), // dropped on backup import
            ),
        )

        val restored = RuleCodec.fromEntity(RuleCodec.toEntity(original))
        assertTrue(restored.condition.useTimeWindow)
        assertEquals(22, restored.condition.startHour)
        assertEquals(RingerModeOption.VIBRATE, restored.actions[0].ringerMode)
        assertTrue(restored.actions[1].flashlightOn)
        assertEquals(30, restored.actions[2].waitSeconds)

        val json = BackupCodec.exportRules(listOf(original))
        val imported = BackupCodec.importRules(json)
        assertEquals(1, imported.size)
        assertEquals(3, imported[0].actions.size) // unsafe javascript: URL filtered out
        assertEquals("Night Battery", imported[0].name)
    }

    @Test
    fun starterTemplates_areAllValidAndNonEmpty() {
        assertTrue(StarterTemplates.all.size >= 5)
        StarterTemplates.all.forEach { tpl ->
            val r = tpl.buildRule()
            assertTrue(r.name.isNotBlank())
            assertTrue(r.actions.isNotEmpty())
        }
    }
}
