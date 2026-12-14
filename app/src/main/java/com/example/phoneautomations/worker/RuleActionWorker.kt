package com.example.phoneautomations.worker

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.phoneautomations.data.ActionType
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.RingerModeOption
import com.example.phoneautomations.data.RuleAction
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.data.RunLogEntity
import com.example.phoneautomations.permissions.PermissionHelper
import com.example.phoneautomations.receiver.SosActionReceiver
import com.example.phoneautomations.scheduler.ConditionEvaluator
import com.example.phoneautomations.sos.PendingSosRequest
import com.example.phoneautomations.sos.SosConfirmationStore
import com.example.phoneautomations.sos.SosMessageBuilder
import kotlinx.coroutines.delay
import java.util.UUID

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
        val now = System.currentTimeMillis()

        // Evaluate "Only if" conditions for automatic triggers (manual runs always execute)
        if (triggerLabel != "Manual run" && !ConditionEvaluator.shouldRun(rule.condition, now)) {
            db.runLogDao().insert(
                RunLogEntity(
                    ruleName = rule.name,
                    timestamp = now,
                    triggerFired = triggerLabel,
                    result = "Skipped (condition not met)",
                )
            )
            db.runLogDao().pruneOldLogs()
            return Result.success()
        }

        val errors = mutableListOf<String>()
        for (action in rule.actions) {
            try {
                executeAction(applicationContext, action, rule.name, triggerLabel == "Manual run")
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

    private suspend fun executeAction(
        context: Context,
        action: RuleAction,
        defaultTitle: String,
        isManualRun: Boolean,
    ) {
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
            ActionType.RINGER_MODE -> {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                if (action.ringerMode == RingerModeOption.SILENT && !PermissionHelper.hasDndAccess(context)) {
                    throw IllegalStateException("Do Not Disturb access required for Silent mode")
                }
                am.ringerMode = when (action.ringerMode) {
                    RingerModeOption.RING -> AudioManager.RINGER_MODE_NORMAL
                    RingerModeOption.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                    RingerModeOption.SILENT -> AudioManager.RINGER_MODE_SILENT
                }
            }
            ActionType.FLASHLIGHT -> {
                val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val cameraId = cm.cameraIdList.firstOrNull { id ->
                    val chars = cm.getCameraCharacteristics(id)
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } ?: throw IllegalStateException("No flashlight available on this device")
                cm.setTorchMode(cameraId, action.flashlightOn)
            }
            ActionType.WAIT -> {
                val secs = action.waitSeconds.coerceIn(1, 30)
                delay(secs * 1000L)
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
                launchIntentOrNotify(context, intent, defaultTitle, "Tap to open web address", isManualRun)
            }
            ActionType.SOS_MESSAGE -> {
                val contacts = SosMessageBuilder.sanitizeContacts(action.sosContacts)
                if (contacts.isEmpty()) {
                    throw IllegalStateException("No SOS contacts configured")
                }
                postSosConfirmation(
                    context = context,
                    ruleName = defaultTitle,
                    userText = action.sosMessage,
                    recipients = contacts,
                )
            }
            ActionType.OPEN_DIALER -> {
                val number = action.dialNumber.trim().ifEmpty { "112" }
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchIntentOrNotify(context, intent, defaultTitle, "Tap to open dialer ($number)", isManualRun)
            }
            ActionType.SET_BRIGHTNESS -> {
                if (!PermissionHelper.hasWriteSettingsPermission(context)) {
                    throw IllegalStateException("Modify system settings permission required for brightness")
                }
                val level = ((action.brightness.coerceIn(0, 100) / 100.0) * 255).toInt().coerceIn(0, 255)
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    level,
                )
            }
            ActionType.COPY_CLIPBOARD -> {
                val text = action.clipboardText
                Handler(Looper.getMainLooper()).post {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Automation", text))
                }
            }
            ActionType.OPEN_APP -> {
                val pkg = action.appPackage.trim()
                if (pkg.isEmpty()) throw IllegalArgumentException("App package name is empty")
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                    ?: throw IllegalStateException("App not found: $pkg")
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                launchIntentOrNotify(context, launch, defaultTitle, "Tap to open $pkg", isManualRun)
            }
            ActionType.SPEAK_TEXT -> {
                val text = action.speakText.trim()
                if (text.isEmpty()) throw IllegalArgumentException("Text to speak is empty")
                Handler(Looper.getMainLooper()).post {
                    var tts: TextToSpeech? = null
                    tts = TextToSpeech(context.applicationContext) { status ->
                        if (status == TextToSpeech.SUCCESS) {
                            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {}
                                override fun onDone(utteranceId: String?) {
                                    tts?.stop()
                                    tts?.shutdown()
                                }
                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    tts?.stop()
                                    tts?.shutdown()
                                }
                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    tts?.stop()
                                    tts?.shutdown()
                                }
                            })
                            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pa_tts")
                        } else {
                            tts?.shutdown()
                        }
                    }
                }
            }
            ActionType.VIBRATE -> {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                    vm.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(300L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(300L)
                }
            }
            ActionType.PLAY_SOUND -> {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(context, uri)?.play()
            }
            ActionType.EMAIL_DRAFT -> {
                val to = action.emailTo.trim()
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:${Uri.encode(to)}")
                    putExtra(Intent.EXTRA_SUBJECT, action.emailSubject)
                    putExtra(Intent.EXTRA_TEXT, action.emailBody)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchIntentOrNotify(context, intent, defaultTitle, "Tap to compose email draft", isManualRun)
            }
        }
    }

    private fun launchIntentOrNotify(
        context: Context,
        intent: Intent,
        title: String,
        fallbackText: String,
        isManualRun: Boolean,
    ) {
        if (isManualRun) {
            context.startActivity(intent)
            return
        }
        // On Android 10+, background activity launches are restricted; show a tap-to-open notification.
        if (!PermissionHelper.hasNotificationPermission(context)) {
            context.startActivity(intent)
            return
        }
        ensureChannel(context, CHANNEL_ID, "Rule Notifications", NotificationManager.IMPORTANCE_DEFAULT)
        val notifId = (System.currentTimeMillis() and 0x7fffffff).toInt()
        val pending = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(fallbackText)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        nm.notify(notifId, notification)
    }

    private fun showNotification(context: Context, title: String, message: String) {
        if (!PermissionHelper.hasNotificationPermission(context)) {
            throw IllegalStateException("Notification permission not granted")
        }
        ensureChannel(context, CHANNEL_ID, "Rule Notifications", NotificationManager.IMPORTANCE_DEFAULT)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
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
        const val SOS_CHANNEL_ID = "phone_automations_sos"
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

        /** Safety: NEVER sends SMS automatically. Always asks via notification with 60s timeout. */
        fun postSosConfirmation(
            context: Context,
            ruleName: String,
            userText: String,
            recipients: List<String>,
        ) {
            if (!PermissionHelper.hasNotificationPermission(context)) {
                throw IllegalStateException("Notification permission required to confirm SOS")
            }
            val loc = readLastKnownLocation(context)
            val body = SosMessageBuilder.buildMessage(userText, loc?.first, loc?.second)
            val reqId = UUID.randomUUID().toString()
            val notifId = (System.currentTimeMillis() and 0x7fffffff).toInt()
            val req = PendingSosRequest(
                id = reqId,
                ruleName = ruleName,
                message = body,
                recipients = recipients,
                createdAtMillis = System.currentTimeMillis(),
                notificationId = notifId,
            )
            SosConfirmationStore.save(context, req)

            val sendIntent = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                Intent(context, SosActionReceiver::class.java).apply {
                    action = SosActionReceiver.ACTION_SEND
                    putExtra(SosActionReceiver.EXTRA_REQ_ID, reqId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val cancelIntent = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                Intent(context, SosActionReceiver::class.java).apply {
                    action = SosActionReceiver.ACTION_CANCEL
                    putExtra(SosActionReceiver.EXTRA_REQ_ID, reqId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            ensureChannel(context, SOS_CHANNEL_ID, "SOS Confirmation", NotificationManager.IMPORTANCE_HIGH)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notification = NotificationCompat.Builder(context, SOS_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("Send SOS message?")
                .setContentText("Tap Send within 60 seconds to text ${recipients.size} contact(s).")
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setTimeoutAfter(SosMessageBuilder.CONFIRMATION_TIMEOUT_MS)
                .setAutoCancel(true)
                .addAction(0, "Send", sendIntent)
                .addAction(0, "Cancel", cancelIntent)
                .build()
            nm.notify(notifId, notification)
        }

        @SuppressLint("MissingPermission")
        private fun readLastKnownLocation(context: Context): Pair<Double, Double>? {
            if (!PermissionHelper.hasForegroundLocation(context)) return null
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            )
            val samples = providers.mapNotNull { provider ->
                try {
                    lm.getLastKnownLocation(provider)?.let { loc ->
                        Triple(loc.latitude, loc.longitude, loc.time)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            return SosMessageBuilder.pickFreshestLocation(samples)
        }

        private fun ensureChannel(context: Context, id: String, name: String, importance: Int) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.createNotificationChannel(NotificationChannel(id, name, importance))
            }
        }
    }
}
