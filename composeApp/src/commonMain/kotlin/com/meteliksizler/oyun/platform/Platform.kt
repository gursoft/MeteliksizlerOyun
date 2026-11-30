package com.meteliksizler.oyun.platform

import androidx.compose.runtime.Composable

/** Android'deki BuildConfig yerine ortak ayarlar. */
object AppConfig {
    /** Web sitesi ve Node.js köprüsü bu adresten kullanılır. */
    const val BASE_URL = "https://meteliksizler.com"
    const val VERSION_NAME = "1.0.0"
}

/** "Android" veya "iOS" (User-Agent için). */
expect val platformName: String

expect fun currentTimeMillis(): Long

/** Basit anahtar-değer deposu (Android: SharedPreferences, iOS: NSUserDefaults). */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
    fun getInt(key: String, fallback: Int): Int
    fun putInt(key: String, value: Int)
    fun getFloat(key: String, fallback: Float): Float
    fun putFloat(key: String, value: Float)
    fun getBoolean(key: String, fallback: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun remove(key: String)
}

/** Geri tuşu / geri hareketi. iOS'ta sistem geri tuşu olmadığı için etkisizdir. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Oyun masası: yatay ekran, ekran açık kalsın, sistem çubukları gizli. */
@Composable
expect fun GameFullscreenEffect()

/**
 * Galeriden resim seçtirir; resim en fazla 1024 px'e küçültülüp JPEG olarak döner
 * (EXIF/konum bilgisi sunucuya gitmez). Seçim iptal edilirse [onPicked] çağrılmaz;
 * resim okunamazsa null ile çağrılır. Dönen fonksiyon seçiciyi açar.
 */
@Composable
expect fun rememberAvatarPicker(onPicked: (ByteArray?) -> Unit): () -> Unit

/** Radyo bildirimi için gereken izni ister (yalnız Android 13+). */
@Composable
expect fun rememberNotificationPermissionRequest(): () -> Unit

/** URL bileşeni olarak kodlar (Uri.encode karşılığı). */
fun urlEncode(value: String): String {
    val sb = StringBuilder()
    for (b in value.encodeToByteArray()) {
        val c = (b.toInt() and 0xFF)
        val ch = c.toChar()
        if (ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.' || ch == '~' || ch == '!' || ch == '*' || ch == '\'' || ch == '(' || ch == ')') {
            sb.append(ch)
        } else {
            sb.append('%')
            sb.append("0123456789ABCDEF"[c shr 4])
            sb.append("0123456789ABCDEF"[c and 0x0F])
        }
    }
    return sb.toString()
}

/** "1234567" -> "1.234.567" (tr-TR tam sayı biçimi). */
fun formatThousands(value: Long): String {
    val neg = value < 0
    val digits = (if (neg) -value else value).toString()
    val sb = StringBuilder()
    digits.forEachIndexed { i, c ->
        if (i > 0 && (digits.length - i) % 3 == 0) sb.append('.')
        sb.append(c)
    }
    return if (neg) "-$sb" else sb.toString()
}

/** "%.1f" karşılığı (nokta ayraçlı). */
fun formatOneDecimal(value: Double): String {
    val scaled = kotlin.math.round(value * 10).toLong()
    val neg = scaled < 0
    val abs = if (neg) -scaled else scaled
    return (if (neg) "-" else "") + (abs / 10).toString() + "." + (abs % 10).toString()
}
