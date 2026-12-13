package com.example.phoneautomations.data

import org.json.JSONArray
import org.json.JSONObject

/** Pure-Kotlin JSON codec (zero extra libraries) for RuleEntity <-> AutomationRule round trips. */
object RuleCodec {

    fun encodeTriggerConfig(config: TriggerConfig): String {
        val obj = JSONObject()
        obj.put("hour", config.hour.coerceIn(0, 23))
        obj.put("minute", config.minute.coerceIn(0, 59))
        obj.put("repeatMode", config.repeatMode.name)
        val days = JSONArray()
        config.weekdays.sorted().forEach { days.put(it) }
        obj.put("weekdays", days)
        return obj.toString()
    }

    fun decodeTriggerConfig(json: String): TriggerConfig {
        return try {
            val obj = JSONObject(json)
            val days = mutableSetOf<Int>()
            val arr = obj.optJSONArray("weekdays")
            if (arr != null) {
                for (i in 0 until arr.length()) days.add(arr.getInt(i))
            }
            val modeName = obj.optString("repeatMode", RepeatMode.DAILY.name)
            val mode = RepeatMode.entries.firstOrNull { it.name == modeName } ?: RepeatMode.DAILY
            TriggerConfig(
                hour = obj.optInt("hour", 9).coerceIn(0, 23),
                minute = obj.optInt("minute", 0).coerceIn(0, 59),
                repeatMode = mode,
                weekdays = days,
            )
        } catch (_: Exception) {
            TriggerConfig()
        }
    }

    fun encodeActions(actions: List<RuleAction>): String {
        val arr = JSONArray()
        actions.forEach { a ->
            val obj = JSONObject()
            obj.put("type", a.type.name)
            obj.put("title", a.title)
            obj.put("message", a.message)
            obj.put("volume", a.volume.coerceIn(0, 100))
            obj.put("dndEnabled", a.dndEnabled)
            obj.put("url", a.url)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeActions(json: String): List<RuleAction> {
        return try {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val typeName = obj.optString("type", ActionType.NOTIFICATION.name)
                    val type = ActionType.entries.firstOrNull { it.name == typeName } ?: continue
                    add(
                        RuleAction(
                            type = type,
                            title = obj.optString("title", ""),
                            message = obj.optString("message", ""),
                            volume = obj.optInt("volume", 50).coerceIn(0, 100),
                            dndEnabled = obj.optBoolean("dndEnabled", true),
                            url = obj.optString("url", ""),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun toEntity(rule: AutomationRule): RuleEntity = RuleEntity(
        id = rule.id,
        name = rule.name.trim(),
        enabled = rule.enabled,
        triggerType = rule.triggerType.name,
        triggerSettingsJson = encodeTriggerConfig(rule.triggerConfig),
        actionsJson = encodeActions(rule.actions),
        createdAt = rule.createdAt,
    )

    fun fromEntity(entity: RuleEntity): AutomationRule {
        val tType = TriggerType.entries.firstOrNull { it.name == entity.triggerType } ?: TriggerType.TIME
        return AutomationRule(
            id = entity.id,
            name = entity.name,
            enabled = entity.enabled,
            triggerType = tType,
            triggerConfig = decodeTriggerConfig(entity.triggerSettingsJson),
            actions = decodeActions(entity.actionsJson),
            createdAt = entity.createdAt,
        )
    }
}
