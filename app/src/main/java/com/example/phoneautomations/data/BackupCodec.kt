package com.example.phoneautomations.data

import org.json.JSONArray
import org.json.JSONObject

/** Pure-Kotlin local JSON backup/restore codec with strict safety caps. */
object BackupCodec {
    const val MAX_RULES = 100
    const val MAX_ACTIONS_PER_RULE = 25

    fun exportRules(rules: List<AutomationRule>): String {
        val root = JSONObject()
        root.put("version", 1)
        val arr = JSONArray()
        rules.take(MAX_RULES).forEach { rule ->
            val entity = RuleCodec.toEntity(rule)
            val item = JSONObject()
            item.put("name", entity.name)
            item.put("enabled", entity.enabled)
            item.put("triggerType", entity.triggerType)
            item.put("triggerSettings", JSONObject(entity.triggerSettingsJson))
            item.put("actions", JSONArray(entity.actionsJson))
            item.put("createdAt", entity.createdAt)
            arr.put(item)
        }
        root.put("rules", arr)
        return root.toString(2)
    }

    fun importRules(jsonText: String): List<AutomationRule> {
        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("rules")
        return buildList {
            for (i in 0 until minOf(arr.length(), MAX_RULES)) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim().take(80)
                if (name.isEmpty()) continue
                val triggerTypeStr = obj.optString("triggerType", TriggerType.TIME.name)
                if (TriggerType.entries.none { it.name == triggerTypeStr }) continue
                val settingsJson = obj.optJSONObject("triggerSettings")?.toString() ?: "{}"
                val rawActionsArr = obj.optJSONArray("actions") ?: JSONArray()
                val entity = RuleEntity(
                    id = 0, // always insert fresh IDs on import
                    name = name,
                    enabled = obj.optBoolean("enabled", true),
                    triggerType = triggerTypeStr,
                    triggerSettingsJson = settingsJson,
                    actionsJson = rawActionsArr.toString(),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                )
                val decoded = RuleCodec.fromEntity(entity)
                val safeActions = decoded.actions.take(MAX_ACTIONS_PER_RULE).filter { a ->
                    if (a.type == ActionType.OPEN_URL) {
                        val u = a.url.trim().lowercase()
                        u.startsWith("http://") || u.startsWith("https://")
                    } else true
                }
                if (safeActions.isNotEmpty()) {
                    add(decoded.copy(actions = safeActions))
                }
            }
        }
    }
}
