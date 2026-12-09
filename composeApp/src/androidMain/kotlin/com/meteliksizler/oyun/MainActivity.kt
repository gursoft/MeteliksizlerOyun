package com.meteliksizler.oyun

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.meteliksizler.oyun.ads.AndroidRewardedAds
import com.meteliksizler.oyun.ui.theme.Brand

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Brand.Bg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Brand.Bg.toArgb()),
        )
        super.onCreate(savedInstanceState)
        val app = (application as AndroidApp).app
        AndroidRewardedAds.attach(this)
        setContent { App(app) }
    }
}
