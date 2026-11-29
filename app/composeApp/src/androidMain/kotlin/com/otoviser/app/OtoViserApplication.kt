package com.otoviser.app

import android.app.Application
import com.otoviser.app.core.push.FirebasePushTokens
import com.otoviser.app.core.push.OtoViserMessagingService

class OtoViserApplication : Application() {

    val container: AppContainer by lazy { AppContainer(AndroidSessionStorage(this), pushTokens = FirebasePushTokens) }

    override fun onCreate() {
        super.onCreate()
        OtoViserMessagingService.createChannel(this)
    }
}
