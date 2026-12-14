package com.example.phoneautomations

import com.example.phoneautomations.data.ActionType
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.BackupCodec
import com.example.phoneautomations.data.RuleAction
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.TriggerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4LogicTest {

    @Test
    fun phase4TriggersAndActions_allPresentAndRoundTrip() {
        assertEquals(15, TriggerType.entries.size)
        assertEquals(16, ActionType.entries.size)

        val rule = AutomationRule(
            id = 123L,
            name = "Morning Routine",
            enabled = true,
            triggerType = TriggerType.AIRPLANE_OFF,
            actions = listOf(
                RuleAction(ActionType.SET_BRIGHTNESS, brightness = 150), // clamps to 100
                RuleAction(ActionType.COPY_CLIPBOARD, clipboardText = "Good morning"),
                RuleAction(ActionType.OPEN_APP, appPackage = "com.android.chrome"),
                RuleAction(ActionType.SPEAK_TEXT, speakText = "Welcome back"),
                RuleAction(ActionType.VIBRATE),
                RuleAction(ActionType.PLAY_SOUND),
                RuleAction(ActionType.EMAIL_DRAFT, emailTo = "me@example.com", emailSubject = "Hi", emailBody = "Draft"),
            ),
        )

        val restored = RuleCodec.fromEntity(RuleCodec.toEntity(rule))
        assertEquals(TriggerType.AIRPLANE_OFF, restored.triggerType)
        assertEquals(100, restored.actions[0].brightness)
        assertEquals("Good morning", restored.actions[1].clipboardText)
        assertEquals("com.android.chrome", restored.actions[2].appPackage)
        assertEquals("Welcome back", restored.actions[3].speakText)
        assertEquals("me@example.com", restored.actions[6].emailTo)

        val imported = BackupCodec.importRules(BackupCodec.exportRules(listOf(rule)))
        assertEquals(1, imported.size)
        assertTrue(imported[0].actions.size == 7)
    }
}
