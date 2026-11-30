package com.meteliksizler.oyun

import androidx.compose.ui.window.ComposeUIViewController
import com.meteliksizler.oyun.data.Session
import com.meteliksizler.oyun.platform.OrientationControl
import com.meteliksizler.oyun.platform.UserDefaultsStore
import com.meteliksizler.oyun.radio.IosRadio
import platform.Foundation.NSUUID
import platform.UIKit.UIDevice
import platform.UIKit.UIInterfaceOrientationMask
import platform.UIKit.UIStatusBarStyle
import platform.UIKit.UIStatusBarStyleLightContent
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
 * Compose ekranını taşıyan kök denetleyici: oyun masasında yatay yön kilidi
 * ve durum çubuğunu gizleme için gerekli.
 */
class RootViewController : UIViewController(nibName = null, bundle = null) {
    private val compose = ComposeUIViewController { App(iosApp) }

    override fun viewDidLoad() {
        super.viewDidLoad()
        addChildViewController(compose)
        compose.view.setFrame(view.bounds)
        compose.view.autoresizingMask = platform.UIKit.UIViewAutoresizingFlexibleWidth or platform.UIKit.UIViewAutoresizingFlexibleHeight
        view.addSubview(compose.view)
        compose.didMoveToParentViewController(this)
        OrientationControl.root = this
    }

    override fun supportedInterfaceOrientations(): UIInterfaceOrientationMask = OrientationControl.mask

    override fun shouldAutorotate(): Boolean = true

    override fun prefersStatusBarHidden(): Boolean = OrientationControl.statusBarHidden

    override fun preferredStatusBarStyle(): UIStatusBarStyle = UIStatusBarStyleLightContent

    override fun prefersHomeIndicatorAutoHidden(): Boolean = OrientationControl.statusBarHidden
}

/** Swift tarafından çağrılır. */
fun MainViewController(): UIViewController = RootViewController()
