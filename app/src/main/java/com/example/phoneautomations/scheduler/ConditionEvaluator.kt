package com.example.phoneautomations.scheduler

import com.example.phoneautomations.data.RuleCondition
import java.util.Calendar
import java.util.TimeZone

/** Pure JVM evaluator for Phase 3 "Only if" conditions (including overnight time windows). */
object ConditionEvaluator {

    fun shouldRun(
        condition: RuleCondition,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }

        if (condition.weekdays.isNotEmpty()) {
            val today = cal.get(Calendar.DAY_OF_WEEK)
            if (today !in condition.weekdays) return false
        }

        if (condition.useTimeWindow) {
            val currentMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val startMin = condition.startHour.coerceIn(0, 23) * 60 + condition.startMinute.coerceIn(0, 59)
            val endMin = condition.endHour.coerceIn(0, 23) * 60 + condition.endMinute.coerceIn(0, 59)

            val inside = if (startMin <= endMin) {
                currentMin in startMin..endMin
            } else {
                // Overnight window (e.g. 22:00 -> 07:00)
                currentMin >= startMin || currentMin <= endMin
            }
            if (!inside) return false
        }

        return true
    }
}
