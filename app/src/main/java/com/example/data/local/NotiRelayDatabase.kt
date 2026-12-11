package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class NotiRelayConverters {
  @TypeConverter
  fun fromDeliveryStatus(status: DeliveryStatus): String = status.name

  @TypeConverter
  fun toDeliveryStatus(value: String): DeliveryStatus =
    runCatching { DeliveryStatus.valueOf(value) }.getOrDefault(DeliveryStatus.PENDING)

  @TypeConverter
  fun fromTargetType(type: TargetType): String = type.name

  @TypeConverter
  fun toTargetType(value: String): TargetType =
    runCatching { TargetType.valueOf(value) }.getOrDefault(TargetType.WEBHOOK)
}

@Database(
  entities = [
    NotificationLogEntity::class,
    ForwardingTargetEntity::class,
    DeliveryAttemptEntity::class
  ],
  version = 1,
  exportSchema = false
)
@TypeConverters(NotiRelayConverters::class)
abstract class NotiRelayDatabase : RoomDatabase() {
  abstract fun notificationLogDao(): NotificationLogDao
  abstract fun forwardingTargetDao(): ForwardingTargetDao
  abstract fun deliveryAttemptDao(): DeliveryAttemptDao

  companion object {
    @Volatile
    private var INSTANCE: NotiRelayDatabase? = null

    fun getInstance(context: Context): NotiRelayDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          NotiRelayDatabase::class.java,
          "notirelay_db"
        ).build().also { INSTANCE = it }
      }
    }
  }
}
