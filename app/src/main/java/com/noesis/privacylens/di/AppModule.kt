package com.noesis.privacylens.di

import android.content.Context
import androidx.room.Room
import com.noesis.privacylens.data.local.AuditDao
import com.noesis.privacylens.data.local.AuditDatabase
import com.noesis.privacylens.data.repository.AppInventoryRepositoryImpl
import com.noesis.privacylens.data.repository.DeviceInfoRepositoryImpl
import com.noesis.privacylens.data.repository.LocalAuditRepositoryImpl
import com.noesis.privacylens.data.repository.UsageAndNetworkRepositoryImpl
import com.noesis.privacylens.domain.repository.AppInventoryRepository
import com.noesis.privacylens.domain.repository.DeviceInfoRepository
import com.noesis.privacylens.domain.repository.LocalAuditRepository
import com.noesis.privacylens.domain.repository.UsageAndNetworkRepository
import dagger.Binds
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
    fun provideAuditDatabase(@ApplicationContext context: Context): AuditDatabase =
        Room.databaseBuilder(context, AuditDatabase::class.java, "noesis_privacy_audit.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideAuditDao(db: AuditDatabase): AuditDao = db.auditDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindDeviceInfoRepository(impl: DeviceInfoRepositoryImpl): DeviceInfoRepository

    @Binds
    @Singleton
    abstract fun bindAppInventoryRepository(impl: AppInventoryRepositoryImpl): AppInventoryRepository

    @Binds
    @Singleton
    abstract fun bindUsageAndNetworkRepository(impl: UsageAndNetworkRepositoryImpl): UsageAndNetworkRepository

    @Binds
    @Singleton
    abstract fun bindLocalAuditRepository(impl: LocalAuditRepositoryImpl): LocalAuditRepository
}
