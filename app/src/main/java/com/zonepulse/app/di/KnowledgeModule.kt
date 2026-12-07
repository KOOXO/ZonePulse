package com.zonepulse.app.di

import com.zonepulse.app.data.knowledge.KnowledgeRepository
import com.zonepulse.app.data.knowledge.RoomKnowledgeRepository
import com.zonepulse.app.data.map.AssetMapGeometryRepository
import com.zonepulse.app.data.map.MapGeometryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class KnowledgeModule {
    @Binds
    @Singleton
    abstract fun bindKnowledgeRepository(impl: RoomKnowledgeRepository): KnowledgeRepository

    @Binds
    @Singleton
    abstract fun bindMapGeometryRepository(impl: AssetMapGeometryRepository): MapGeometryRepository
}
