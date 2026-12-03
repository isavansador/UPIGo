package com.upigo.app.data.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Singleton
class AutoSyncObserver @Inject constructor(
    private val networkMonitor: NetworkMonitor,
    private val syncCoordinator: SyncCoordinator,
    @param:ApplicationScope private val appScope: CoroutineScope
) {
    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        if (networkMonitor is ConnectivityManagerNetworkMonitor) {
            networkMonitor.ensureRegistered()
        }
        appScope.launch {
            var previousOnline = networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { currentOnline ->
                if (!previousOnline && currentOnline) {
                    syncCoordinator.scheduleSync()
                }
                previousOnline = currentOnline
            }
        }
    }
}
