package com.carrycheck.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LibraryItemEntity::class,
        BagEntity::class,
        OutingEntity::class,
        OutingItemEntity::class,
        SafetyCheckEntity::class,
        TemplateEntity::class,
        TemplateItemEntity::class,
        SafetyPresetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CarryCheckDatabase : RoomDatabase() {
    abstract fun dao(): CarryCheckDao

    companion object {
        @Volatile
        private var INSTANCE: CarryCheckDatabase? = null

        fun getInstance(context: Context): CarryCheckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CarryCheckDatabase::class.java,
                    "carrycheck.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
