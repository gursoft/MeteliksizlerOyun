package com.meteliksizler.oyun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeUIViewController
import com.meteliksizler.oyun.data.Session
import com.meteliksizler.oyun.platform.UserDefaultsStore
import com.meteliksizler.oyun.radio.IosRadio
import kotlin.experimental.ExperimentalNativeApi
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIDevice
import platform.UIKit.UIPasteboard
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

private const val CRASH_KEY = "meteliksizler.last_crash"

/**
 * Yakalanmamış Kotlin hatalarını çökmeden hemen önce kaydeder;
 * bir sonraki açılışta ekranda gösterilir (Mac/Xcode olmadan hata ayıklamak için).
 */
@OptIn(ExperimentalNativeApi::class)
private var previousHook: ReportUnhandledExceptionHook? = null

@OptIn(ExperimentalNativeApi::class)
private fun installCrashRecorder() {
    previousHook = setUnhandledExceptionHook { t ->
        runCatching {
            val text = buildString {
                append(t::class.qualifiedName ?: "Hata").append(": ").append(t.message ?: "").append("\n\n")
                append(t.stackTraceToString())
            }
            val defaults = NSUserDefaults.standardUserDefaults
            defaults.setObject(text.take(20_000), CRASH_KEY)
            defaults.synchronize()
        }
        previousHook?.invoke(t)
    }
}

private var crashRecorderInstalled = false

/**
 * Swift tarafındaki RootViewController bunu alt denetleyici olarak taşır
 * (yatay yön kilidi ve durum çubuğu Swift'te, OrientationControl'e bakarak yönetilir).
 */
fun MainViewController(): UIViewController {
    if (!crashRecorderInstalled) {
        crashRecorderInstalled = true
        installCrashRecorder()
    }
    val savedCrash = NSUserDefaults.standardUserDefaults.stringForKey(CRASH_KEY)
    // Info.plist ayarları doğru olsa bile denetim uygulamayı kapatmasın.
    return ComposeUIViewController(configure = { enforceStrictPlistSanityCheck = false }) {
        var crash by remember { mutableStateOf(savedCrash) }
        val shown = crash
        if (shown != null) {
            CrashReport(
                text = shown,
                onCopy = { UIPasteboard.generalPasteboard.string = shown },
                onContinue = {
                    NSUserDefaults.standardUserDefaults.removeObjectForKey(CRASH_KEY)
                    crash = null
                },
            )
        } else {
            App(iosApp)
        }
    }
}

@androidx.compose.runtime.Composable
private fun CrashReport(text: String, onCopy: () -> Unit, onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color(0xFF07130E)).safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Uygulama son açılışta çöktü", color = Color.White, fontSize = 20.sp)
        Text("Aşağıdaki hata metnini kopyalayıp geliştiriciye gönderin.", color = Color(0xFFB8C7BF), fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onCopy) { Text("Hatayı kopyala") }
            OutlinedButton(onClick = onContinue) { Text("Yine de devam et") }
        }
        SelectionContainer(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Text(text, color = Color(0xFFE6E6E6), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}
