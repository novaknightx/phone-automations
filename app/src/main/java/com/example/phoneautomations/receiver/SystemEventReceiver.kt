package com.example.phoneautomations.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.worker.RuleActionWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Event-driven receiver for system triggers (zero polling, zero foreground service). */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val triggerType = when (intent.action) {
            Intent.ACTION_BATTERY_LOW -> TriggerType.BATTERY_LOW
            Intent.ACTION_BATTERY_OKAY -> TriggerType.BATTERY_OKAY
            Intent.ACTION_HEADSET_PLUG -> {
                if (intent.getIntExtra("state", -1) == 1) TriggerType.HEADSET_CONNECTED
                else return
            }
            Intent.ACTION_SCREEN_ON -> TriggerType.SCREEN_ON
            Intent.ACTION_SCREEN_OFF -> TriggerType.SCREEN_OFF
            Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                if (intent.getBooleanExtra("state", false)) TriggerType.AIRPLANE_ON
                else TriggerType.AIRPLANE_OFF
            }
            PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                if (pm.isPowerSaveMode) TriggerType.POWER_SAVER_ON
                else TriggerType.POWER_SAVER_OFF
            }
            else -> return
        }

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                db.ruleDao().getEnabledByTrigger(triggerType.name).forEach { entity ->
                    RuleActionWorker.enqueue(context, entity.id, triggerType.label)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
