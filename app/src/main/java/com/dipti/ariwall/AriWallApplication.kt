package com.dipti.ariwall

import android.app.Application
import com.dipti.ariwall.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class AriWallApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.userPreferencesRepository.settingsFlow
                .map { it.dohEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    container.toggleableDns.setDohEnabled(enabled)
                }
        }
    }
}
