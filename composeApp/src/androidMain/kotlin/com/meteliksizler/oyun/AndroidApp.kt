package com.meteliksizler.oyun

import android.annotation.SuppressLint
import android.app.Application
import android.provider.Settings
import com.meteliksizler.oyun.data.Session
import com.meteliksizler.oyun.platform.SharedPrefsStore
import com.meteliksizler.oyun.radio.RadioController

class AndroidApp : Application() {
    lateinit var app: MetelikApp
        private set

    @SuppressLint("HardwareIds")
    override fun onCreate() {
        super.onCreate()
        val session = Session(SharedPrefsStore(this, "meteliksizler_session")) {
            Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        }
        app = MetelikApp(session) { RadioController(this) }
    }
}
