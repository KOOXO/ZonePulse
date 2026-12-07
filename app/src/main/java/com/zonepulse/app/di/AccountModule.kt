package com.zonepulse.app.di

import com.zonepulse.app.data.account.OperatorAccountRepository
import com.zonepulse.app.data.account.SupabaseOperatorAccountRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AccountModule {
    @Binds
    @Singleton
    abstract fun bindOperatorAccountRepository(
        implementation: SupabaseOperatorAccountRepository,
    ): OperatorAccountRepository
}
