package com.example.phoneautomations

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RulesUiControlsTest {

    private fun resolveSource(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from ${File(".").absolutePath}")
    }

    @Test
    fun rulesListAndEditor_containAllAddControls() {
        val mainActivity = resolveSource("src/main/java/com/example/phoneautomations/MainActivity.kt").readText()
        val screens = resolveSource("src/main/java/com/example/phoneautomations/ui/Screens.kt").readText()

        // Floating "+" button on Library (Rules) list (outside empty-list check)
        assertTrue(
            "MainActivity must render FloatingActionButton on Screen.LIBRARY",
            mainActivity.contains("floatingActionButton =") &&
                mainActivity.contains("FloatingActionButton(") &&
                mainActivity.contains("!showEditor && currentScreen == Screen.LIBRARY"),
        )

        // Add action buttons in Rule Editor
        assertTrue(
            "RuleEditorScreen must include '+ \${t.label}' add-action buttons",
            screens.contains("actions = actions + RuleAction(type = t)") &&
                screens.contains("Text(\"+ \${t.label}\")"),
        )

        // SOS Add contact and Pick from contacts controls
        assertTrue(
            "RuleEditorScreen must include SOS Add and Pick from contacts controls",
            screens.contains("Text(\"Add\")") && screens.contains("Text(\"Pick from contacts\")"),
        )
    }
}
