package com.example.phoneautomations.data

import com.example.phoneautomations.scheduler.GeofenceValidator
import org.json.JSONArray
import org.json.JSONObject

/** Pure-Kotlin JSON codec (zero extra libraries) for RuleEntity <-> AutomationRule round trips. */
object RuleCodec {

    fun encodeTriggerConfig(config: TriggerConfig, condition: RuleCondition = RuleCondition()): String {
        val obj = JSONObject()
        obj.put("hour", config.hour.coerceIn(0, 23))
        obj.put("minute", config.minute.coerceIn(0, 59))
        obj.put("repeatMode", config.repeatMode.name)
        val days = JSONArray()
        config.weekdays.sorted().forEach { days.put(it) }
        obj.put("weekdays", days)
        obj.put("placeName", config.placeName)
        obj.put("latitude", config.latitude)
        obj.put("longitude", config.longitude)
        obj.put("radiusMeters", GeofenceValidator.clampRadius(config.radiusMeters))

        // Embedded condition keeps Room schema at version 1 (zero migration risk for existing rules)
        val condObj = JSONObject()
        condObj.put("useTimeWindow", condition.useTimeWindow)
        condObj.put("startHour", condition.startHour.coerceIn(0, 23))
        condObj.put("startMinute", condition.startMinute.coerceIn(0, 59))
        condObj.put("endHour", condition.endHour.coerceIn(0, 23))
        condObj.put("endMinute", condition.endMinute.coerceIn(0, 59))
        val cDays = JSONArray()
        condition.weekdays.sorted().forEach { cDays.put(it) }
        condObj.put("weekdays", cDays)
        obj.put("condition", condObj)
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
                placeName = obj.optString("placeName", ""),
                latitude = obj.optDouble("latitude", 0.0),
                longitude = obj.optDouble("longitude", 0.0),
                radiusMeters = GeofenceValidator.clampRadius(obj.optInt("radiusMeters", 200)),
            )
        } catch (_: Exception) {
            TriggerConfig()
        }
    }

    fun decodeCondition(json: String): RuleCondition {
        return try {
            val obj = JSONObject(json)
            val condObj = obj.optJSONObject("condition") ?: return RuleCondition()
            val days = mutableSetOf<Int>()
            val arr = condObj.optJSONArray("weekdays")
            if (arr != null) {
                for (i in 0 until arr.length()) days.add(arr.getInt(i))
            }
            RuleCondition(
                useTimeWindow = condObj.optBoolean("useTimeWindow", false),
                startHour = condObj.optInt("startHour", 22).coerceIn(0, 23),
                startMinute = condObj.optInt("startMinute", 0).coerceIn(0, 59),
                endHour = condObj.optInt("endHour", 7).coerceIn(0, 23),
                endMinute = condObj.optInt("endMinute", 0).coerceIn(0, 59),
                weekdays = days,
            )
        } catch (_: Exception) {
            RuleCondition()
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
            obj.put("ringerMode", a.ringerMode.name)
            obj.put("flashlightOn", a.flashlightOn)
            obj.put("waitSeconds", a.waitSeconds.coerceIn(1, 30))
            obj.put("url", a.url)
            val contacts = JSONArray()
            a.sosContacts.map { it.trim() }.filter { it.isNotEmpty() }.take(5).forEach { contacts.put(it) }
            obj.put("sosContacts", contacts)
            obj.put("sosMessage", a.sosMessage)
            obj.put("ownNumber", a.ownNumber.trim())
            obj.put("dialNumber", a.dialNumber.trim())
            obj.put("brightness", a.brightness.coerceIn(0, 100))
            obj.put("clipboardText", a.clipboardText)
            obj.put("appPackage", a.appPackage.trim())
            obj.put("speakText", a.speakText)
            obj.put("emailTo", a.emailTo.trim())
            obj.put("emailSubject", a.emailSubject)
            obj.put("emailBody", a.emailBody)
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
                    val ringerName = obj.optString("ringerMode", RingerModeOption.VIBRATE.name)
                    val ringer = RingerModeOption.entries.firstOrNull { it.name == ringerName } ?: RingerModeOption.VIBRATE
                    val contacts = mutableListOf<String>()
                    val cArr = obj.optJSONArray("sosContacts")
                    if (cArr != null) {
                        for (j in 0 until minOf(cArr.length(), 5)) {
                            val num = cArr.optString(j, "").trim()
                            if (num.isNotEmpty()) contacts.add(num)
                        }
                    }
                    add(
                        RuleAction(
                            type = type,
                            title = obj.optString("title", ""),
                            message = obj.optString("message", ""),
                            volume = obj.optInt("volume", 50).coerceIn(0, 100),
                            dndEnabled = obj.optBoolean("dndEnabled", true),
                            ringerMode = ringer,
                            flashlightOn = obj.optBoolean("flashlightOn", true),
                            waitSeconds = obj.optInt("waitSeconds", 5).coerceIn(1, 30),
                            url = obj.optString("url", ""),
                            sosContacts = contacts,
                            sosMessage = obj.optString("sosMessage", "I need help. Please check on me."),
                            ownNumber = obj.optString("ownNumber", ""),
                            dialNumber = obj.optString("dialNumber", "112"),
                            brightness = obj.optInt("brightness", 50).coerceIn(0, 100),
                            clipboardText = obj.optString("clipboardText", ""),
                            appPackage = obj.optString("appPackage", ""),
                            speakText = obj.optString("speakText", ""),
                            emailTo = obj.optString("emailTo", ""),
                            emailSubject = obj.optString("emailSubject", ""),
                            emailBody = obj.optString("emailBody", ""),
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
        triggerSettingsJson = encodeTriggerConfig(rule.triggerConfig, rule.condition),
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
            condition = decodeCondition(entity.triggerSettingsJson),
            actions = decodeActions(entity.actionsJson),
            createdAt = entity.createdAt,
        )
    }
}
