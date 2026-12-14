package com.example.phoneautomations.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.worker.RuleActionWorker
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GeofenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return

        val transition = event.geofenceTransition
        val expectedType = when (transition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> TriggerType.LOCATION_ENTER
            Geofence.GEOFENCE_TRANSITION_EXIT -> TriggerType.LOCATION_EXIT
            else -> return
        }
        val triggeredIds = event.triggeringGeofences?.mapNotNull {
            it.requestId.removePrefix("rule_").toLongOrNull()
        } ?: emptyList()
        if (triggeredIds.isEmpty()) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                triggeredIds.forEach { ruleId ->
                    val entity = db.ruleDao().getById(ruleId) ?: return@forEach
                    if (entity.enabled && entity.triggerType == expectedType.name) {
                        RuleActionWorker.enqueue(context, entity.id, expectedType.label)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_GEOFENCE_EVENT = "com.example.phoneautomations.ACTION_GEOFENCE_EVENT"
        const val EXTRA_RULE_ID = "extra_rule_id"
    }
}
