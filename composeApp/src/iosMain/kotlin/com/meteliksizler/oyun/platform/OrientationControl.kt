package com.meteliksizler.oyun.platform

import platform.Foundation.NSProcessInfo
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationMask
import platform.UIKit.UIInterfaceOrientationMaskAllButUpsideDown
import platform.UIKit.UIInterfaceOrientationMaskLandscape
import platform.UIKit.UIInterfaceOrientationMaskPortrait
import platform.UIKit.UIInterfaceOrientationPortrait
import platform.UIKit.UIViewController
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneGeometryPreferencesIOS
import platform.Foundation.setValue
import kotlinx.cinterop.useContents

/**
 * Oyun masasında yatay ekran ve gizli durum çubuğu.
 * Kök görünüm denetleyicisi ([RootViewController]) desteklenen yönleri buradan okur.
 */
object OrientationControl {
    var mask: UIInterfaceOrientationMask = UIInterfaceOrientationMaskAllButUpsideDown
        private set
    var statusBarHidden: Boolean = false
        private set

    internal var root: UIViewController? = null

    fun enterLandscape() {
        mask = UIInterfaceOrientationMaskLandscape
        statusBarHidden = true
        apply(UIInterfaceOrientationMaskLandscape, UIInterfaceOrientationLandscapeRight)
    }

    fun exitLandscape() {
        mask = UIInterfaceOrientationMaskAllButUpsideDown
        statusBarHidden = false
        apply(UIInterfaceOrientationMaskPortrait, UIInterfaceOrientationPortrait)
    }

    private fun apply(preferred: UIInterfaceOrientationMask, legacy: Long) {
        val vc = root
        vc?.setNeedsStatusBarAppearanceUpdate()
        val major = NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion }
        if (major >= 16) {
            vc?.setNeedsUpdateOfSupportedInterfaceOrientations()
            val scene = vc?.view?.window?.windowScene
                ?: UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
            scene?.requestGeometryUpdateWithPreferences(UIWindowSceneGeometryPreferencesIOS(interfaceOrientations = preferred), errorHandler = null)
        } else {
            UIDevice.currentDevice.setValue(legacy, forKey = "orientation")
            UIViewController.attemptRotationToDeviceOrientation()
        }
    }
}
