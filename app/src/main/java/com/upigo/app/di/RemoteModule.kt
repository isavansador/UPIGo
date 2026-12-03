package com.upigo.app.di

import com.upigo.app.data.remote.CloudConfigProvider
import com.upigo.app.data.remote.FirebaseAuthDataSource
import com.upigo.app.data.remote.FirebaseClientProvider
import com.upigo.app.data.remote.FirebaseStorageMediaDataSource
import com.upigo.app.data.remote.FirestoreSyncDataSource
import com.upigo.app.data.remote.RemoteAuthDataSource
import com.upigo.app.data.remote.RemoteMediaDataSource
import com.upigo.app.data.remote.RemoteSyncDataSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RemoteModule {

    @Binds
    @Singleton
    abstract fun bindCloudConfigProvider(
        impl: FirebaseClientProvider
    ): CloudConfigProvider

    @Binds
    @Singleton
    abstract fun bindRemoteAuthDataSource(
        impl: FirebaseAuthDataSource
    ): RemoteAuthDataSource

    @Binds
    @Singleton
    abstract fun bindRemoteSyncDataSource(
        impl: FirestoreSyncDataSource
    ): RemoteSyncDataSource

    @Binds
    @Singleton
    abstract fun bindRemoteMediaDataSource(
        impl: FirebaseStorageMediaDataSource
    ): RemoteMediaDataSource
}
