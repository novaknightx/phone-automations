package com.example.phoneautomations.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.receiver.TimeAlarmReceiver

object AlarmScheduler {

    fun scheduleRule(context: Context, rule: AutomationRule, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!rule.enabled || rule.triggerType != TriggerType.TIME || rule.id <= 0L) {
            cancelRule(context, rule.id)
            return false
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            return false
        }
        val nextMillis = NextRunCalculator.computeNextRunMillis(rule.triggerConfig, nowMillis)
        val pending = pendingIntentFor(context, rule.id)
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMillis, pending)
        return true
    }

    fun cancelRule(context: Context, ruleId: Long) {
        if (ruleId <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntentFor(context, ruleId))
    }

    private fun pendingIntentFor(context: Context, ruleId: Long): PendingIntent {
        val intent = Intent(context, TimeAlarmReceiver::class.java).apply {
            action = "com.example.phoneautomations.ACTION_TIME_TRIGGER"
            putExtra(TimeAlarmReceiver.EXTRA_RULE_ID, ruleId)
        }
        return PendingIntent.getBroadcast(
            context,
            ruleId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
