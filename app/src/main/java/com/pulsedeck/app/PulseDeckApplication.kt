package com.pulsedeck.app

import android.app.Application
import com.pulsedeck.app.wear.WearSync
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class PulseDeckApplication : Application() {

    @Inject lateinit var wearSync: WearSync

    override fun onCreate() {
        super.onCreate()
        wearSync.start()
    }
}
