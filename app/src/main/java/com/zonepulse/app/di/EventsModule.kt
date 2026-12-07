package com.zonepulse.app.di

import com.zonepulse.app.events.DefaultSeasonEventRepository
import com.zonepulse.app.events.SeasonEventRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object EventsModule {
    @Provides
    @Singleton
    fun provideSeasonEventRepository(): SeasonEventRepository = DefaultSeasonEventRepository()
}
