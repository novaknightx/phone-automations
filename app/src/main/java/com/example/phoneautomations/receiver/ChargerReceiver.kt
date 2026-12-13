package com.example.phoneautomations.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.worker.RuleActionWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ChargerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val triggerType = when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> TriggerType.CHARGER_CONNECTED
            Intent.ACTION_POWER_DISCONNECTED -> TriggerType.CHARGER_DISCONNECTED
            else -> return
        }

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                val matching = db.ruleDao().getEnabledByTrigger(triggerType.name)
                matching.forEach { entity ->
                    RuleActionWorker.enqueue(context, entity.id, triggerType.label)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
