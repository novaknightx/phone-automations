package com.example.phoneautomations.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules ORDER BY createdAt DESC")
    suspend fun getAll(): List<RuleEntity>

    @Query("SELECT * FROM rules WHERE enabled = 1 AND triggerType = 'TIME'")
    suspend fun getEnabledTimeRules(): List<RuleEntity>

    @Query("SELECT * FROM rules WHERE enabled = 1 AND (triggerType = 'LOCATION_ENTER' OR triggerType = 'LOCATION_EXIT')")
    suspend fun getEnabledLocationRules(): List<RuleEntity>

    @Query("SELECT * FROM rules WHERE enabled = 1 AND triggerType = :triggerType")
    suspend fun getEnabledByTrigger(triggerType: String): List<RuleEntity>

    @Query("SELECT * FROM rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RuleEntity): Long

    @Query("UPDATE rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Delete
    suspend fun delete(rule: RuleEntity)
}

@Dao
interface RunLogDao {
    @Query("SELECT * FROM run_logs ORDER BY timestamp DESC LIMIT 100")
    suspend fun getRecent(): List<RunLogEntity>

    @Insert
    suspend fun insert(log: RunLogEntity)

    @Query(
        "DELETE FROM run_logs WHERE id NOT IN " +
            "(SELECT id FROM run_logs ORDER BY timestamp DESC LIMIT 100)"
    )
    suspend fun pruneOldLogs()
}
