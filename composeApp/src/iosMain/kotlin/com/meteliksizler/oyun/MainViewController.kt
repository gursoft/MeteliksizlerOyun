package com.meteliksizler.oyun

import androidx.compose.ui.window.ComposeUIViewController
import com.meteliksizler.oyun.data.Session
import com.meteliksizler.oyun.platform.UserDefaultsStore
import com.meteliksizler.oyun.radio.IosRadio
import platform.Foundation.NSUUID
import platform.UIKit.UIDevice
import platform.UIKit.UIViewController

/** Uygulama durumu: iOS'ta tek örnek. */
private val iosApp: MetelikApp by lazy {
    val store = UserDefaultsStore("meteliksizler_session")
    val session = Session(store) {
        // identifierForVendor uygulama silinince değişebilir; ilk değeri saklayalım.
        store.getString("device_id") ?: (UIDevice.currentDevice.identifierForVendor?.UUIDString ?: NSUUID().UUIDString)
            .also { store.putString("device_id", it) }
    }
    MetelikApp(session) { app -> IosRadio(app) }
}

/**
 * Swift tarafındaki RootViewController bunu alt denetleyici olarak taşır
 * (yatay yön kilidi ve durum çubuğu Swift'te, OrientationControl'e bakarak yönetilir).
 */
fun MainViewController(): UIViewController = ComposeUIViewController { App(iosApp) }
