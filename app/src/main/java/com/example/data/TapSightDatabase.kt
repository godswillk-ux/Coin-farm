package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TargetEntity::class, TapLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TapSightDatabase : RoomDatabase() {
    abstract fun dao(): TapSightDao

    companion object {
        @Volatile
        private var INSTANCE: TapSightDatabase? = null

        fun getInstance(context: Context): TapSightDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TapSightDatabase::class.java,
                    "tapsight_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
