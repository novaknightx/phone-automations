package com.example.phoneautomations.scheduler

import com.example.phoneautomations.data.RepeatMode
import com.example.phoneautomations.data.TriggerConfig
import java.util.Calendar
import java.util.TimeZone

/** Pure scheduling helper (unit-tested on JVM with no Android dependencies). */
object NextRunCalculator {

    /**
     * Calculates the next epoch millisecond >= nowMillis+1 for a TIME trigger.
     * - ONCE / DAILY: later today if still ahead, otherwise tomorrow at the same hour:minute.
     * - WEEKDAYS: earliest matching weekday strictly in the future (or later today if today matches).
     *   If no weekdays are selected, falls back to daily behaviour.
     */
    fun computeNextRunMillis(
        config: TriggerConfig,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val hour = config.hour.coerceIn(0, 23)
        val minute = config.minute.coerceIn(0, 59)

        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (config.repeatMode == RepeatMode.WEEKDAYS && config.weekdays.isNotEmpty()) {
            for (offset in 0..7) {
                val probe = (candidate.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, offset)
                }
                val day = probe.get(Calendar.DAY_OF_WEEK)
                if (day in config.weekdays && probe.timeInMillis > nowMillis) {
                    return probe.timeInMillis
                }
            }
        }

        if (candidate.timeInMillis <= nowMillis) {
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        return candidate.timeInMillis
    }
}
