package com.example.phoneautomations.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val enabled: Boolean,
    val triggerType: String,
    val triggerSettingsJson: String,
    val actionsJson: String,
    val createdAt: Long,
)

@Entity(tableName = "run_logs")
data class RunLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleName: String,
    val timestamp: Long,
    val triggerFired: String,
    val result: String,
)
