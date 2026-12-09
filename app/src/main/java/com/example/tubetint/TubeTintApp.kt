package com.example.tubetint

import android.app.Application

class TubeTintApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Sfx.init()
        Sfx.initWow(this)
        AdManager.init(this)
    }
}
