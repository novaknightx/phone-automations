package com.example.phoneautomations.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.scheduler.AlarmScheduler
import com.example.phoneautomations.scheduler.GeofenceScheduler
import com.example.phoneautomations.scheduler.WifiWorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Reschedules only enabled TIME rules, LOCATION geofences, and Wi-Fi jobs once after reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                db.ruleDao().getEnabledTimeRules().forEach { entity ->
                    AlarmScheduler.scheduleRule(context, RuleCodec.fromEntity(entity))
                }
                db.ruleDao().getEnabledLocationRules().forEach { entity ->
                    GeofenceScheduler.registerRule(context, RuleCodec.fromEntity(entity))
                }
                db.ruleDao().getEnabledByTrigger(TriggerType.WIFI_CONNECTED.name).forEach { entity ->
                    WifiWorkScheduler.scheduleRule(context, RuleCodec.fromEntity(entity))
                }
            } finally {
                pending.finish()
            }
        }
    }
}
