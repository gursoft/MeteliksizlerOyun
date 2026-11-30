package com.meteliksizler.oyun

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.meteliksizler.oyun.data.Api
import com.meteliksizler.oyun.data.AuthPayload
import com.meteliksizler.oyun.data.Counters
import com.meteliksizler.oyun.data.Presence
import com.meteliksizler.oyun.data.Session

class MetelikApp : Application() {
    lateinit var session: Session
        private set
    lateinit var api: Api
        private set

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
    val radio by lazy { com.meteliksizler.oyun.radio.RadioController(this) }

    override fun onCreate() {
        super.onCreate()
        session = Session(this)
        api = Api(session)
    }

    fun logout() {
        runCatching { radio.shutdown() }
        session.clear()
        auth = null
        counters = Counters(0, 0)
    }
}
