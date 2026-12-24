package com.fable.audio.di

import android.content.Context
import androidx.room.Room
import com.fable.audio.data.local.FableDatabase
import com.fable.audio.data.local.PresetDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FableDatabase {
        return Room.databaseBuilder(
            context,
            FableDatabase::class.java,
            "fable_audio.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun providePresetDao(db: FableDatabase): PresetDao = db.presetDao()
}
