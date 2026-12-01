package com.meteliksizler.oyun.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.ApiException
import com.meteliksizler.oyun.data.AuthPayload
import com.meteliksizler.oyun.data.ChatMessage
import com.meteliksizler.oyun.data.EquipStyle
import com.meteliksizler.oyun.data.TableEquipment
import com.meteliksizler.oyun.data.GiftItem
import com.meteliksizler.oyun.data.optStr
import com.meteliksizler.oyun.net.Ack
import com.meteliksizler.oyun.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.meteliksizler.oyun.json.JSONArray
import com.meteliksizler.oyun.json.JSONObject
import com.meteliksizler.oyun.platform.currentTimeMillis

enum class ConnState { Connecting, Connected, Reconnecting, Failed }

data class ToastMsg(val id: Long, val text: String, val error: Boolean)

data class GiftBurst(val id: Long, val receiverUserId: Int, val icon: String, val text: String)

/**
 * Bütün oyun masalarında ortak olan Socket.IO bağlantısı: masaya katılma,
 * sohbet, ikram, bot, şikâyet, çıkış ve bildirimler. Oyuna özel durum
 * [onTableState] ile alt sınıfa verilir.
 */
abstract class BaseTableViewModel(protected val app: MetelikApp, val tableId: Int) : ViewModel() {
    protected val api = app.api

    var connState by mutableStateOf(ConnState.Connecting)
        private set
    var connText by mutableStateOf("Sunucuya bağlanılıyor…")
        private set

    val chat = mutableStateListOf<ChatMessage>()
    var unread by mutableIntStateOf(0)
        private set
    var chatOpen = false
        set(value) { field = value; if (value) unread = 0 }

    val toasts = mutableStateListOf<ToastMsg>()
    var giftBurst by mutableStateOf<GiftBurst?>(null)
        private set
    var giftItems by mutableStateOf<List<GiftItem>>(emptyList())
        private set
    var wallet by mutableIntStateOf(app.auth?.user?.walletBalance ?: 0)
        protected set

    var exitMessage by mutableStateOf<String?>(null)
        protected set
    var logoutMessage by mutableStateOf<String?>(null)
        protected set

    var showScore by mutableStateOf(false)
    var showReplay by mutableStateOf(false)

    var turnPulse by mutableIntStateOf(0)
        protected set

    /** Market ekipmanları: varsayılan olarak masa kurucusununki, izin varsa oyuncunun kendisininki. */
    var equipment by mutableStateOf<TableEquipment?>(null)
        private set
    var useOwnEquipment by mutableStateOf(false)
        private set

    fun equipStyle(type: String): EquipStyle {
        val eq = equipment ?: return EquipStyle.default(type)
        if (useOwnEquipment && eq.canChoose) eq.own[type]?.let { return it }
        return eq.host[type] ?: EquipStyle.default(type)
    }

    /** Kendi satın aldığı ekipman ile masa sahibininki farklıysa girişte bir kez sorulur (web ile aynı). */
    var askEquipmentChoice by mutableStateOf(false)

    fun chooseEquipment(own: Boolean) {
        askEquipmentChoice = false
        if (equipment?.canChoose != true) return
        useOwnEquipment = own
        app.session.setUseOwnEquipment(tableId, myUserId, own)
    }

    fun toggleOwnEquipment() {
        if (equipment?.canChoose != true) return
        useOwnEquipment = !useOwnEquipment
        app.session.setUseOwnEquipment(tableId, myUserId, useOwnEquipment)
    }

    private suspend fun loadEquipment() {
        repeat(2) { attempt ->
            try {
                val eq = api.tableEquipment(tableId)
                equipment = eq
                useOwnEquipment = eq.canChoose && app.session.useOwnEquipment(tableId, myUserId)
                askEquipmentChoice = eq.canChoose && !app.session.hasEquipmentChoice(tableId, myUserId)
                return
            } catch (e: ApiException) {
                if (attempt == 0) delay(3000)
            }
        }
    }

    protected var socket: Socket? = null
    protected var myUserId: Int = app.auth?.user?.id ?: 0
    private var tokenRefreshes = 0
    private var toastSeq = 0L

    val myUserIdValue: Int get() = myUserId

    /** game_notice mesajları bildirim olarak gösterilsin mi? (101'de web gibi gizli) */
    protected open val showGameNotices: Boolean = true

    private var begun = false

    /** Alt sınıf init bloğunun sonunda çağırır (alanlar hazır olduktan sonra). */
    protected fun begin() {
        if (begun) return
        begun = true
        viewModelScope.launch { start() }
    }

    /** Sunucudan gelen table_state (ana iş parçacığında çağrılır). */
    protected abstract fun onTableState(json: JSONObject)

    /** Diğer olaylar (ör. pool8_shot_animation). */
    protected open fun registerExtraEvents(s: Socket) {}

    protected open suspend fun onStarted() {}

    private suspend fun start() {
        try {
            val auth = api.bootstrap()
            app.auth = auth
            myUserId = auth.user.id
            wallet = auth.user.walletBalance
            onStarted()
            connect(auth)
            loadGifts()
            loadEquipment()
        } catch (e: ApiException) {
            if (e.status == 401 || e.status == 403) logoutMessage = e.message
            else { connState = ConnState.Failed; connText = e.message ?: "Bağlantı kurulamadı." }
        }
    }

    private fun connect(auth: AuthPayload) {
        socket?.let { it.off(); it.disconnect() }
        val base = auth.nodeUrl.ifBlank { api.baseUrl }.trimEnd('/')
        val path = auth.socketPath.ifBlank { "/api/mobile/socket/" }
        val s = Socket(
            http = api.socketHttp,
            baseUrl = base,
            path = path,
            auth = mapOf("token" to auth.socketToken),
            userAgent = api.userAgent,
            reconnectionDelay = 800,
            reconnectionDelayMax = 5000,
            connectTimeout = 20000,
        )
        socket = s
        s.on(Socket.EVENT_CONNECT) { main {
            connState = ConnState.Connected
            connText = "Bağlandı"
            tokenRefreshes = 0
            action("join_table")
        } }
        s.on(Socket.EVENT_DISCONNECT) { main {
            if (exitMessage == null) { connState = ConnState.Reconnecting; connText = "Bağlantı kesildi, yeniden bağlanılıyor…" }
        } }
        s.on(Socket.EVENT_CONNECT_ERROR) { args -> main {
            val msg = when (val a = args.firstOrNull()) {
                is JSONObject -> a.optStr("message", "Bağlantı hatası")
                is Throwable -> a.message ?: "Bağlantı hatası"
                else -> a?.toString() ?: "Bağlantı hatası"
            }
            connState = ConnState.Reconnecting
            connText = "Oyun sunucusuna bağlanılamadı: $msg"
            if ((msg.contains("süresi", true) || msg.contains("imza", true)) && tokenRefreshes < 3) {
                tokenRefreshes++
                refreshTokenAndReconnect()
            }
        } }
        s.on("table_state") { args -> (args.firstOrNull() as? JSONObject)?.let { json -> main { onTableState(json) } } }
        s.on("chat_history") { args -> main {
            val arr = args.firstOrNull() as? JSONArray
            chat.clear()
            if (arr != null) for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { chat.add(ChatMessage.parse(it)) }
        } }
        s.on("chat_message") { args -> (args.firstOrNull() as? JSONObject)?.let { json -> main {
            val m = ChatMessage.parse(json)
            chat.add(m)
            if (chat.size > 200) chat.removeAt(0)
            if (m.userId != myUserId && !chatOpen) unread++
        } } }
        s.on("gift_sent") { args -> (args.firstOrNull() as? JSONObject)?.let { g -> main { onGift(g) } } }
        s.on("game_notice") { args -> (args.firstOrNull() as? JSONObject)?.let { n -> main {
            if (showGameNotices) n.optStr("message").takeIf { it.isNotBlank() }?.let { toast(it) }
        } } }
        s.on("table_closed") { args -> main {
            val text = (args.firstOrNull() as? JSONObject)?.optStr("message", "Masa kapatıldı.") ?: "Masa kapatıldı."
            toast(text)
            viewModelScope.launch { delay(1400); exitMessage = text }
        } }
        s.on("account_restricted") { args -> main {
            val text = (args.firstOrNull() as? JSONObject)?.optStr("message", "Hesabınızın erişimi kısıtlandı.") ?: "Hesabınızın erişimi kısıtlandı."
            toast(text, true)
            viewModelScope.launch { delay(2000); logoutMessage = text }
        } }
        registerExtraEvents(s)
        s.connect()
    }

    private fun refreshTokenAndReconnect() {
        viewModelScope.launch {
            try {
                val auth = api.bootstrap()
                app.auth = auth
                connect(auth)
            } catch (e: ApiException) {
                if (e.status == 401 || e.status == 403) logoutMessage = e.message
            }
        }
    }

    fun retry() {
        connState = ConnState.Connecting
        connText = "Sunucuya bağlanılıyor…"
        viewModelScope.launch { start() }
    }

    private fun loadGifts() {
        viewModelScope.launch {
            runCatching { api.gifts() }.onSuccess { (balance, items) ->
                wallet = balance
                giftItems = items
            }
        }
    }

    override fun onCleared() {
        socket?.let { it.off(); it.disconnect() }
        socket = null
        super.onCleared()
    }

    protected fun main(block: () -> Unit) {
        viewModelScope.launch(Dispatchers.Main) { block() }
    }

    // ------------------------------------------------------------------ ortak hamleler

    fun action(
        event: String,
        payload: JSONObject = JSONObject(),
        onError: (String) -> Unit = {},
        onSuccess: (JSONObject) -> Unit = {},
    ) {
        val s = socket
        if (s == null || !s.connected()) {
            toast("Sunucu bağlantısı bekleniyor.", true)
            onError("offline")
            return
        }
        payload.put("tableId", tableId)
        var done = false
        val timeout = viewModelScope.launch {
            delay(20000)
            if (!done) { done = true; onError("timeout"); toast("Sunucu yanıt vermedi. Tekrar deneyin.", true) }
        }
        s.emit(event, payload, Ack { args ->
            val response = args.firstOrNull() as? JSONObject ?: JSONObject()
            main {
                if (done) return@main
                done = true
                timeout.cancel()
                if (response.optBoolean("ok")) {
                    onSuccess(response)
                    response.optStr("message").takeIf { it.isNotBlank() && event != "join_table" }?.let { toast(it) }
                } else {
                    val error = response.optStr("error", "İşlem yapılamadı.")
                    onError(error)
                    toast(error, true)
                }
            }
        })
    }

    open fun startGame(gameType: String) = action("start_game", JSONObject().put("gameType", gameType))

    fun addBot(seatNo: Int) = action("add_bot", JSONObject().put("seatNo", seatNo))

    fun removeBot(seatNo: Int) = action("remove_bot", JSONObject().put("seatNo", seatNo))

    fun sendChat(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        action("send_chat", JSONObject().put("message", clean.take(300)))
    }

    fun sendGift(targetUserId: Int, item: GiftItem, failed: () -> Unit = {}, done: () -> Unit) {
        if (wallet < item.price) { toast("Bakiyeniz yetersiz.", true); failed(); return }
        action("send_gift", JSONObject().put("targetUserId", targetUserId).put("itemId", item.id), onError = { failed() }) { r ->
            if (r.has("balance")) wallet = r.optInt("balance")
            done()
        }
    }

    fun report(targetUserId: Int, reason: String, details: String, done: () -> Unit) {
        action(
            "report_user",
            JSONObject().put("targetUserId", targetUserId).put("reason", reason).put("details", details.take(500)),
        ) { r ->
            if (r.optStr("message").isBlank()) toast("Şikâyetiniz iletildi.")
            done()
        }
    }

    fun leave(onDone: () -> Unit) {
        val s = socket
        if (s == null || !s.connected()) { onDone(); return }
        var finished = false
        val fallback = viewModelScope.launch { delay(6000); if (!finished) { finished = true; onDone() } }
        s.emit("leave_table", JSONObject().put("tableId", tableId), Ack { args ->
            main {
                if (finished) return@main
                finished = true
                fallback.cancel()
                val r = args.firstOrNull() as? JSONObject
                if (r != null && !r.optBoolean("ok")) toast(r.optStr("error", "Masadan çıkış tamamlanamadı."), true)
                onDone()
            }
        })
    }

    private fun onGift(g: JSONObject) {
        val sender = g.optInt("senderUserId")
        val receiver = g.optInt("receiverUserId")
        if (sender == myUserId && g.has("senderBalanceAfter")) wallet = g.optInt("senderBalanceAfter")
        val icon = g.optStr("itemIcon", "🎁")
        val text = if (receiver == myUserId)
            "${g.optStr("senderUsername")} size $icon ${g.optStr("itemName")} ısmarladı."
        else
            "${g.optStr("senderUsername")}, ${g.optStr("receiverUsername")} kullanıcısına ${g.optStr("itemName")} ısmarladı."
        val burst = GiftBurst(currentTimeMillis(), receiver, icon, text)
        giftBurst = burst
        chat.add(ChatMessage(0, 0, "İkram", "$icon $text", system = true))
        viewModelScope.launch { delay(2600); if (giftBurst?.id == burst.id) giftBurst = null }
    }

    fun toast(text: String, error: Boolean = false) {
        if (text.isBlank()) return
        val msg = ToastMsg(++toastSeq, text, error)
        toasts.add(msg)
        while (toasts.size > 3) toasts.removeAt(0)
        viewModelScope.launch {
            delay(if (error) 4200 else 3000)
            toasts.remove(msg)
        }
    }

    protected fun pulseTurn() { turnPulse++ }
}
