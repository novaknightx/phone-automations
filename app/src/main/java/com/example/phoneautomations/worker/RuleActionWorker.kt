package com.example.phoneautomations.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.phoneautomations.data.ActionType
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.RuleAction
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.RunLogEntity
import com.example.phoneautomations.permissions.PermissionHelper

/** Executes a rule's actions in a short one-time WorkManager job and prunes logs to 100 entries. */
class RuleActionWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ruleId = inputData.getLong(KEY_RULE_ID, -1L)
        val triggerLabel = inputData.getString(KEY_TRIGGER_LABEL) ?: "Manual run"
        if (ruleId <= 0L) return Result.failure()

        val db = AppDatabase.get(applicationContext)
        val entity = db.ruleDao().getById(ruleId) ?: return Result.failure()
        val rule = RuleCodec.fromEntity(entity)

        val errors = mutableListOf<String>()
        for (action in rule.actions) {
            try {
                executeAction(applicationContext, action, rule.name)
            } catch (e: Exception) {
                errors.add("${action.type.label}: ${e.message ?: "failed"}")
            }
        }

        val outcome = if (errors.isEmpty()) "Success" else errors.joinToString(" | ")
        db.runLogDao().insert(
            RunLogEntity(
                ruleName = rule.name,
                timestamp = System.currentTimeMillis(),
                triggerFired = triggerLabel,
                result = outcome,
            )
        )
        db.runLogDao().pruneOldLogs()
        return Result.success()
    }

    private fun executeAction(context: Context, action: RuleAction, defaultTitle: String) {
        when (action.type) {
            ActionType.NOTIFICATION -> showNotification(
                context,
                action.title.ifBlank { defaultTitle },
                action.message.ifBlank { "Rule ran successfully." },
            )
            ActionType.MEDIA_VOLUME -> {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val target = ((action.volume.coerceIn(0, 100) / 100.0) * max).toInt().coerceIn(0, max)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
            ActionType.DND -> {
                if (!PermissionHelper.hasDndAccess(context)) {
                    throw IllegalStateException("Do Not Disturb access not granted")
                }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.setInterruptionFilter(
                    if (action.dndEnabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    else NotificationManager.INTERRUPTION_FILTER_ALL
                )
            }
            ActionType.OPEN_URL -> {
                val raw = action.url.trim()
                val uri = Uri.parse(raw)
                val scheme = uri.scheme?.lowercase()
                if (scheme != "http" && scheme != "https") {
                    throw IllegalArgumentException("Only http and https addresses are allowed")
                }
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    private fun showNotification(context: Context, title: String, message: String) {
        if (!PermissionHelper.hasNotificationPermission(context)) {
            throw IllegalStateException("Notification permission not granted")
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Rule Notifications",
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            nm.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() and 0x7fffffff).toInt(), notification)
    }

    companion object {
        const val CHANNEL_ID = "phone_automations_rules"
        const val KEY_RULE_ID = "rule_id"
        const val KEY_TRIGGER_LABEL = "trigger_label"

        fun enqueue(context: Context, ruleId: Long, triggerLabel: String) {
            val data = Data.Builder()
                .putLong(KEY_RULE_ID, ruleId)
                .putString(KEY_TRIGGER_LABEL, triggerLabel)
                .build()
            val req = OneTimeWorkRequestBuilder<RuleActionWorker>()
                .setInputData(data)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueue(req)
        }
    }
}
