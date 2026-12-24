package com.fable.audio.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PresetEntity::class,
        RecentPresetEntity::class,
        PresetHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class FableDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
}
