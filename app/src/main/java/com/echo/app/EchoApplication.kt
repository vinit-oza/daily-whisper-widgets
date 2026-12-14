package com.echo.app

import android.app.Application
import com.echo.app.alarm.Notifier

class EchoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifier.createStaticChannels(this)
    }
}

val android.content.Context.container: AppContainer
    get() = (applicationContext as EchoApplication).container
