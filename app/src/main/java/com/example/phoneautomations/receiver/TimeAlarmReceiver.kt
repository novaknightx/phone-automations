package com.example.phoneautomations.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.phoneautomations.data.AppDatabase
import com.example.phoneautomations.data.RepeatMode
import com.example.phoneautomations.data.RuleCodec
import com.example.phoneautomations.scheduler.AlarmScheduler
import com.example.phoneautomations.worker.RuleActionWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TimeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ruleId = intent.getLongExtra(EXTRA_RULE_ID, -1L)
        if (ruleId <= 0L) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                val entity = db.ruleDao().getById(ruleId) ?: return@launch
                if (!entity.enabled) return@launch
                val rule = RuleCodec.fromEntity(entity)

                RuleActionWorker.enqueue(context, rule.id, "Time of day")

                if (rule.triggerConfig.repeatMode == RepeatMode.ONCE) {
                    db.ruleDao().setEnabled(rule.id, false)
                    AlarmScheduler.cancelRule(context, rule.id)
                } else {
                    AlarmScheduler.scheduleRule(context, rule)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_RULE_ID = "extra_rule_id"
    }
}
