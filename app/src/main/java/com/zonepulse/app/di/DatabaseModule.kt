package com.zonepulse.app.di

import android.content.Context
import androidx.room.Room
import com.zonepulse.app.data.GameCatalogDao
import com.zonepulse.app.data.ZonePulseDatabase
import com.zonepulse.app.data.knowledge.KnowledgeDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ZonePulseDatabase =
        Room.databaseBuilder(context, ZonePulseDatabase::class.java, "zonepulse.db")
            .build()

    @Provides
    fun provideCatalogDao(database: ZonePulseDatabase): GameCatalogDao = database.catalogDao()

    @Provides
    fun provideKnowledgeDao(database: ZonePulseDatabase): KnowledgeDao = database.knowledgeDao()
}
