package com.meteliksizler.oyun

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.meteliksizler.oyun.data.Api
import com.meteliksizler.oyun.data.AuthPayload
import com.meteliksizler.oyun.data.Counters
import com.meteliksizler.oyun.data.Presence
import com.meteliksizler.oyun.data.Session
import com.meteliksizler.oyun.radio.Radio
import kotlin.concurrent.Volatile

/** Uygulama genelindeki durum (Android'de Application, iOS'ta tekil nesne tarafından tutulur). */
class MetelikApp(val session: Session, radioFactory: (MetelikApp) -> Radio) {
    val api: Api = Api(session)

    /** Son başarılı giriş/bootstrap yanıtı (kullanıcı, oyun listesi). */
    @Volatile
    var auth: AuthPayload? = null
        set(value) {
            field = value
            if (value != null) {
                counters = value.counters
                presence = Presence.of(value.user.presence)
            }
        }

    /** Okunmamış bildirim / mesaj sayıları (rozetler). */
    var counters by mutableStateOf(Counters(0, 0))

    /** Kullanıcının seçtiği durum: Çevrimiçi, Meşgul, Dışarıda, Gizli. */
    var presence by mutableStateOf(Presence.Online)

    /** Sunucu oturumu reddettiğinde (401) giriş ekranına dönmek için. */
    var sessionExpired by mutableStateOf(false)

    /** Canlı radyo (arka planda çalar). */
    val radio: Radio by lazy { radioFactory(this) }

    fun logout() {
        runCatching { radio.shutdown() }
        session.clear()
        auth = null
        counters = Counters(0, 0)
    }
}

/** Ekranlardan uygulama durumuna erişim (Android'deki applicationContext as MetelikApp yerine). */
val LocalApp = staticCompositionLocalOf<MetelikApp> { error("MetelikApp sağlanmadı") }
