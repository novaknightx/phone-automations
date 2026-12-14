package com.example.phoneautomations.scheduler

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.phoneautomations.data.AutomationRule
import com.example.phoneautomations.data.TriggerType
import com.example.phoneautomations.worker.RuleActionWorker

/** Uses OS-level WorkManager UNMETERED constraint for Wi-Fi rules (zero polling, zero service). */
object WifiWorkScheduler {

    fun scheduleRule(context: Context, rule: AutomationRule) {
        if (!rule.enabled || rule.triggerType != TriggerType.WIFI_CONNECTED || rule.id <= 0L) {
            cancelRule(context, rule.id)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .build()
        val data = Data.Builder()
            .putLong(RuleActionWorker.KEY_RULE_ID, rule.id)
            .putString(RuleActionWorker.KEY_TRIGGER_LABEL, TriggerType.WIFI_CONNECTED.label)
            .build()
        val req = OneTimeWorkRequestBuilder<RuleActionWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork("wifi_rule_${rule.id}", ExistingWorkPolicy.REPLACE, req)
    }

    fun cancelRule(context: Context, ruleId: Long) {
        if (ruleId <= 0L) return
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork("wifi_rule_$ruleId")
    }
}
