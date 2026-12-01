package com.meteliksizler.oyun.platform

import kotlinx.cinterop.useContents
import platform.Foundation.NSProcessInfo
import platform.Foundation.setValue
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationMask
import platform.UIKit.UIInterfaceOrientationMaskLandscape
import platform.UIKit.UIInterfaceOrientationMaskPortrait
import platform.UIKit.UIInterfaceOrientationPortrait
import platform.UIKit.UIViewController
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneGeometryPreferencesIOS
import platform.UIKit.setNeedsUpdateOfSupportedInterfaceOrientations

/**
 * Oyun masasında yatay ekran ve gizli durum çubuğu.
 * Swift'teki kök denetleyici (RootViewController) [landscapeLocked] ve [statusBarHidden]
 * değerlerini okur ve kendini [root] olarak kaydeder.
 */
object OrientationControl {
    var landscapeLocked: Boolean = false
        private set
    var statusBarHidden: Boolean = false
        private set

    var root: UIViewController? = null

    fun enterLandscape() {
        landscapeLocked = true
        statusBarHidden = true
        apply(UIInterfaceOrientationMaskLandscape, UIInterfaceOrientationLandscapeRight)
    }

    fun exitLandscape() {
        landscapeLocked = false
        statusBarHidden = false
        apply(UIInterfaceOrientationMaskPortrait, UIInterfaceOrientationPortrait)
    }

    private fun apply(preferred: UIInterfaceOrientationMask, legacy: Long) {
        val vc = root
        vc?.setNeedsStatusBarAppearanceUpdate()
        // SwiftUI barındırıcısı (pencerenin kök denetleyicisi) da yön tercihini yeniden sorsun.
        val windowRoot = vc?.view?.window?.rootViewController
        val major = NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion }
        if (major >= 16) {
            vc?.setNeedsUpdateOfSupportedInterfaceOrientations()
            windowRoot?.setNeedsUpdateOfSupportedInterfaceOrientations()
            val scene = vc?.view?.window?.windowScene
                ?: UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
            scene?.requestGeometryUpdateWithPreferences(UIWindowSceneGeometryPreferencesIOS(interfaceOrientations = preferred), errorHandler = null)
        } else {
            UIDevice.currentDevice.setValue(legacy, forKey = "orientation")
        }
    }
}
