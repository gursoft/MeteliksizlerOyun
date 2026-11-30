package com.meteliksizler.oyun.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSUserDefaults
import platform.Foundation.timeIntervalSince1970
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.posix.memcpy

actual val platformName: String = "iOS"

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

/** NSUserDefaults üzerinde, ön ekle ayrılmış anahtar-değer deposu. */
class UserDefaultsStore(private val prefix: String) : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    private fun k(key: String) = "$prefix.$key"
    private fun has(key: String) = defaults.objectForKey(k(key)) != null

    override fun getString(key: String): String? = defaults.stringForKey(k(key))
    override fun putString(key: String, value: String?) {
        if (value == null) defaults.removeObjectForKey(k(key)) else defaults.setObject(value, k(key))
    }
    override fun getInt(key: String, fallback: Int): Int = if (has(key)) defaults.integerForKey(k(key)).toInt() else fallback
    override fun putInt(key: String, value: Int) = defaults.setInteger(value.toLong(), k(key))
    override fun getFloat(key: String, fallback: Float): Float = if (has(key)) defaults.floatForKey(k(key)) else fallback
    override fun putFloat(key: String, value: Float) = defaults.setFloat(value, k(key))
    override fun getBoolean(key: String, fallback: Boolean): Boolean = if (has(key)) defaults.boolForKey(k(key)) else fallback
    override fun putBoolean(key: String, value: Boolean) = defaults.setBool(value, k(key))
    override fun remove(key: String) = defaults.removeObjectForKey(k(key))
}

/** iOS'ta donanım geri tuşu yok; ekranlardaki geri düğmeleri kullanılır. */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
}

@Composable
actual fun GameFullscreenEffect() {
    DisposableEffect(Unit) {
        UIApplication.sharedApplication.idleTimerDisabled = true
        OrientationControl.enterLandscape()
        onDispose {
            UIApplication.sharedApplication.idleTimerDisabled = false
            OrientationControl.exitLandscape()
        }
    }
}

@Composable
actual fun rememberNotificationPermissionRequest(): () -> Unit = remember { {} }

// ------------------------------------------------------------------ profil resmi seçici

internal fun topViewController(): UIViewController? {
    var vc = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (vc?.presentedViewController != null) vc = vc.presentedViewController
    return vc
}

private class AvatarPickerDelegate(private val onPicked: (ByteArray?) -> Unit) : NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val result = didFinishPicking.firstOrNull() as? PHPickerResult
        if (result == null) {
            ActivePicker.delegate = null
            return
        }
        result.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { data, _ ->
            val bytes = data?.let { runCatching { prepareAvatar(it) }.getOrNull() }
            CoroutineScope(Dispatchers.Main).launch {
                onPicked(bytes)
                ActivePicker.delegate = null
            }
        }
    }
}

/** Delegeyi seçici açıkken canlı tutar (UIKit zayıf referans tutar). */
private object ActivePicker {
    var delegate: AvatarPickerDelegate? = null
}

@Composable
actual fun rememberAvatarPicker(onPicked: (ByteArray?) -> Unit): () -> Unit {
    return remember(onPicked) {
        {
            val config = PHPickerConfiguration()
            config.filter = PHPickerFilter.imagesFilter
            config.selectionLimit = 1
            val picker = PHPickerViewController(configuration = config)
            val delegate = AvatarPickerDelegate(onPicked)
            ActivePicker.delegate = delegate
            picker.delegate = delegate
            topViewController()?.presentViewController(picker, animated = true, completion = null)
        }
    }
}

/**
 * Seçilen resmi en fazla 1024 px'e küçültüp JPEG olarak yeniden kodlar.
 * Böylece konum (GPS) dahil EXIF bilgileri sunucuya gitmez ve dosya 2 MB sınırının altında kalır.
 */
private fun prepareAvatar(data: NSData): ByteArray? {
    val image = UIImage.imageWithData(data) ?: return null
    val (w, h) = image.size.useContents { width to height }
    if (w < 64 || h < 64) return null
    val scale = minOf(1.0, 1024.0 / maxOf(w, h))
    val tw = (w * scale).coerceAtLeast(64.0)
    val th = (h * scale).coerceAtLeast(64.0)
    val format = UIGraphicsImageRendererFormat.defaultFormat()
    format.scale = 1.0
    format.opaque = true
    val renderer = UIGraphicsImageRenderer(size = CGSizeMake(tw, th), format = format)
    val resized = renderer.imageWithActions { _ -> image.drawInRect(CGRectMake(0.0, 0.0, tw, th)) }
    var quality = 0.88
    var jpeg: NSData? = UIImageJPEGRepresentation(resized, quality)
    while (jpeg != null && jpeg.length.toLong() > 1_900_000 && quality > 0.4) {
        quality -= 0.1
        jpeg = UIImageJPEGRepresentation(resized, quality)
    }
    return jpeg?.toByteArray()
}

internal fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    val out = ByteArray(size)
    out.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return out
}
