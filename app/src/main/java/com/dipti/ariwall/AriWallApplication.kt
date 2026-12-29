package com.dipti.ariwall

import android.app.Application
import com.dipti.ariwall.di.AppContainer

class AriWallApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
