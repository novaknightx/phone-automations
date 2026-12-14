package com.example.phoneautomations.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.RunLogEntity
import com.example.phoneautomations.permissions.PermissionHelper
import com.example.phoneautomations.sos.SosConfirmationStore
import com.example.phoneautomations.sos.SosMessageBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Handles user tapping Send or Cancel on the SOS confirmation notification. */
class SosActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reqId = intent.getStringExtra(EXTRA_REQ_ID) ?: return
        val req = SosConfirmationStore.take(context, reqId) ?: return

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(req.notificationId)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                val now = System.currentTimeMillis()
                val outcome = when {
                    intent.action == ACTION_CANCEL -> "SOS cancelled by user — nothing sent"
                    !SosMessageBuilder.isConfirmationActive(req.createdAtMillis, now) ->
                        "SOS timed out (60s) — nothing sent"
                    intent.action == ACTION_SEND -> sendSmsBatch(context, req.recipients, req.message)
                    else -> "SOS ignored"
                }

                db.runLogDao().insert(
                    RunLogEntity(
                        ruleName = req.ruleName,
                        timestamp = now,
                        triggerFired = "SOS confirmation",
                        result = outcome,
                    )
                )
                db.runLogDao().pruneOldLogs()
            } finally {
                pending.finish()
            }
        }
    }

    private fun sendSmsBatch(context: Context, recipients: List<String>, message: String): String {
        if (!PermissionHelper.hasSmsPermission(context)) {
            return "SOS failed: SEND_SMS permission not granted"
        }
        val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        val results = mutableListOf<String>()
        for (number in recipients) {
            try {
                val parts = smsManager.divideMessage(message)
                smsManager.sendMultipartTextMessage(number, null, parts, null, null)
                results.add("$number: sent")
            } catch (e: Exception) {
                results.add("$number: failed (${e.message ?: "error"})")
            }
        }
        return if (results.isEmpty()) "SOS: no recipients configured"
        else "SOS sent -> ${results.joinToString("; ")}"
    }

    companion object {
        const val ACTION_SEND = "com.example.phoneautomations.ACTION_SOS_SEND"
        const val ACTION_CANCEL = "com.example.phoneautomations.ACTION_SOS_CANCEL"
        const val EXTRA_REQ_ID = "extra_sos_req_id"
    }
}
