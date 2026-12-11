package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationLogDao {
  @Query("SELECT * FROM notification_logs ORDER BY capturedAt DESC")
  fun observeAllLogs(): Flow<List<NotificationLogEntity>>

  @Query("SELECT * FROM notification_logs ORDER BY capturedAt DESC LIMIT :limit")
  fun observeRecentLogs(limit: Int): Flow<List<NotificationLogEntity>>

  @Query("SELECT deliveryStatus, COUNT(*) as count FROM notification_logs GROUP BY deliveryStatus")
  fun observeStatusCounts(): Flow<List<StatusCount>>

  @Query("SELECT DISTINCT packageName, appName FROM notification_logs ORDER BY appName ASC")
  fun observeObservedApps(): Flow<List<ObservedAppInfo>>

  @Query("SELECT * FROM notification_logs WHERE capturedAt >= :sinceMillis ORDER BY capturedAt ASC")
  fun observeLogsSince(sinceMillis: Long): Flow<List<NotificationLogEntity>>

  @Query("SELECT * FROM notification_logs WHERE deliveryStatus = :status ORDER BY capturedAt ASC LIMIT :limit")
  suspend fun getLogsByStatus(status: DeliveryStatus, limit: Int = 50): List<NotificationLogEntity>

  @Query("SELECT * FROM notification_logs WHERE id = :id LIMIT 1")
  suspend fun getLogById(id: Long): NotificationLogEntity?

  @Query("SELECT * FROM notification_logs WHERE id = :id LIMIT 1")
  fun observeLogById(id: Long): Flow<NotificationLogEntity?>

  @Query("SELECT * FROM notification_logs WHERE contentHash = :hash AND capturedAt >= :sinceMillis LIMIT 1")
  suspend fun findRecentByHash(hash: String, sinceMillis: Long): NotificationLogEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertLog(log: NotificationLogEntity): Long

  @Update
  suspend fun updateLog(log: NotificationLogEntity)

  @Query("UPDATE notification_logs SET deliveryStatus = 'PENDING', deliverySummary = 'Queued for retry' WHERE deliveryStatus IN ('FAILED', 'PARTIAL')")
  suspend fun requeueFailedAndPartial(): Int

  @Query("UPDATE notification_logs SET deliveryStatus = 'PENDING', deliverySummary = 'Queued for manual retry' WHERE id = :id")
  suspend fun requeueLog(id: Long)

  @Query("UPDATE notification_logs SET deliveryStatus = 'PENDING', deliverySummary = 'Queued for manual push' WHERE id IN (:ids)")
  suspend fun requeueLogsByIds(ids: List<Long>)

  @Query("UPDATE notification_logs SET deliveryStatus = 'PENDING', deliverySummary = 'Queued for push all'")
  suspend fun requeueAllLogs(): Int

  @Query("DELETE FROM notification_logs WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM notification_logs WHERE capturedAt < :cutoffMillis")
  suspend fun deleteOlderThan(cutoffMillis: Long): Int

  @Query("DELETE FROM notification_logs")
  suspend fun clearAll()
}

@Dao
interface ForwardingTargetDao {
  @Query("SELECT * FROM forwarding_targets ORDER BY createdAt DESC")
  fun observeAllTargets(): Flow<List<ForwardingTargetEntity>>

  @Query("SELECT * FROM forwarding_targets WHERE isEnabled = 1 ORDER BY createdAt ASC")
  suspend fun getEnabledTargets(): List<ForwardingTargetEntity>

  @Query("SELECT * FROM forwarding_targets WHERE id = :id LIMIT 1")
  suspend fun getTargetById(id: Long): ForwardingTargetEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTarget(target: ForwardingTargetEntity): Long

  @Update
  suspend fun updateTarget(target: ForwardingTargetEntity)

  @Query("UPDATE forwarding_targets SET isEnabled = :enabled WHERE id = :id")
  suspend fun setTargetEnabled(id: Long, enabled: Boolean)

  @Query("DELETE FROM forwarding_targets WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface DeliveryAttemptDao {
  @Query("SELECT * FROM delivery_attempts WHERE logId = :logId ORDER BY attemptedAt DESC")
  fun observeAttemptsForLog(logId: Long): Flow<List<DeliveryAttemptEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAttempt(attempt: DeliveryAttemptEntity): Long
}
