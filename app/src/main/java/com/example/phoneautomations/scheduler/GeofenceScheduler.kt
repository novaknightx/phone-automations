package com.example.phoneautomations.scheduler

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.RunLogEntity
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.permissions.PermissionHelper
import com.example.phoneautomations.receiver.GeofenceReceiver
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Registers/removes battery-efficient Google Play Services Geofences for location rules. */
object GeofenceScheduler {

    @SuppressLint("MissingPermission")
    fun registerRule(context: Context, rule: AutomationRule): Boolean {
        if (!rule.enabled || !GeofenceValidator.isLocationTrigger(rule.triggerType) || rule.id <= 0L) {
            removeRule(context, rule.id)
            return false
        }
        if (!PermissionHelper.hasForegroundLocation(context) || !PermissionHelper.hasBackgroundLocation(context)) {
            return false
        }
        val cfg = rule.triggerConfig
        if (!GeofenceValidator.isValidCoordinates(cfg.latitude, cfg.longitude)) {
            return false
        }
        val radius = GeofenceValidator.clampRadius(cfg.radiusMeters).toFloat()
        val transition = if (rule.triggerType == TriggerType.LOCATION_ENTER) {
            Geofence.GEOFENCE_TRANSITION_ENTER
        } else {
            Geofence.GEOFENCE_TRANSITION_EXIT
        }
        val geofence = Geofence.Builder()
            .setRequestId("rule_${rule.id}")
            .setCircularRegion(cfg.latitude, cfg.longitude, radius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(transition)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(0)
            .addGeofence(geofence)
            .build()

        val appCtx = context.applicationContext
        return try {
            val client = LocationServices.getGeofencingClient(appCtx)
            client.addGeofences(request, pendingIntentFor(appCtx, rule.id))
                .addOnFailureListener { e ->
                    logGeofenceError(appCtx, rule.name, e.message ?: "Geofence registration failed")
                }
            true
        } catch (e: Exception) {
            logGeofenceError(appCtx, rule.name, e.message ?: "Location services unavailable")
            false
        }
    }

    fun removeRule(context: Context, ruleId: Long) {
        if (ruleId <= 0L) return
        try {
            val client = LocationServices.getGeofencingClient(context.applicationContext)
            client.removeGeofences(listOf("rule_$ruleId"))
        } catch (_: Exception) {
            // Play Services unavailable or disabled; nothing to remove
        }
    }

    private fun logGeofenceError(context: Context, ruleName: String, message: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                db.runLogDao().insert(
                    RunLogEntity(
                        ruleName = ruleName,
                        timestamp = System.currentTimeMillis(),
                        triggerFired = "Geofence setup",
                        result = "Error: $message",
                    )
                )
                db.runLogDao().pruneOldLogs()
            } catch (_: Exception) {
                // Best-effort diagnostic logging only
            }
        }
    }

    private fun pendingIntentFor(context: Context, ruleId: Long): PendingIntent {
        val intent = Intent(context, GeofenceReceiver::class.java).apply {
            action = GeofenceReceiver.ACTION_GEOFENCE_EVENT
            putExtra(GeofenceReceiver.EXTRA_RULE_ID, ruleId)
        }
        return PendingIntent.getBroadcast(
            context,
            (100_000L + ruleId).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
    }
}
