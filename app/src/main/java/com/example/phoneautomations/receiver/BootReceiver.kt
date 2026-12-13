package com.example.phoneautomations.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.scheduler.AlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Reschedules only enabled TIME rules once after device reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                val enabledTimeRules = db.ruleDao().getEnabledTimeRules()
                enabledTimeRules.forEach { entity ->
                    AlarmScheduler.scheduleRule(context, RuleCodec.fromEntity(entity))
                }
            } finally {
                pending.finish()
            }
        }
    }
}
