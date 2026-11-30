package com.meteliksizler.oyun.net

import com.meteliksizler.oyun.json.JSONArray
import com.meteliksizler.oyun.json.JSONObject
import com.meteliksizler.oyun.json.parseJsonValue
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.concurrent.Volatile
import kotlin.random.Random

/** Sunucu onayı (Socket.IO "ack") geri çağrısı. */
fun interface Ack {
    fun call(vararg args: Any?)
}

/**
 * Socket.IO v4 istemcisi, yalnız Engine.IO uzun-yoklama (HTTP polling) taşıması ile.
 * PHP köprüsü (api/mobile/socket/) WebSocket desteklemediği için Android sürümü de
 * yalnız polling kullanıyordu. API, io.socket Java istemcisine benzer tutuldu.
 *
 * Olay dinleyicileri arka plan iş parçacığında çağrılır (Java istemcisindeki gibi).
 */
class Socket(
    private val http: HttpClient,
    baseUrl: String,
    path: String,
    private val auth: Map<String, Any?>,
    private val userAgent: String,
    private val reconnectionDelay: Long = 800,
    private val reconnectionDelayMax: Long = 5000,
    private val connectTimeout: Long = 20000,
) {
    companion object {
        const val EVENT_CONNECT = "connect"
        const val EVENT_DISCONNECT = "disconnect"
        const val EVENT_CONNECT_ERROR = "connect_error"
        private const val SEPARATOR = '\u001e'
    }

    /** Java istemcisindeki gibi: adresin yalnız şema+sunucu kısmı, yol [path] seçeneğinden gelir. */
    private val endpoint: String = run {
        val schemeEnd = baseUrl.indexOf("://")
        val hostEnd = if (schemeEnd < 0) -1 else baseUrl.indexOf('/', schemeEnd + 3)
        val origin = if (hostEnd < 0) baseUrl.trimEnd('/') else baseUrl.substring(0, hostEnd)
        origin + "/" + path.trim('/').let { if (it.isEmpty()) "" else "$it/" }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    @Volatile
    private var listeners: Map<String, List<(Array<out Any?>) -> Unit>> = emptyMap()

    @Volatile
    private var isConnected = false

    @Volatile
    private var closedByUser = false

    private var sid: String? = null
    private var sessionJob: Job? = null
    private var outgoing = Channel<String>(Channel.UNLIMITED)
    private val acks = HashMap<Int, Ack>()
    private var nextAckId = 0
    private var attempts = 0

    fun connected(): Boolean = isConnected

    fun on(event: String, listener: (Array<out Any?>) -> Unit): Socket {
        val current = listeners[event].orEmpty()
        listeners = listeners + (event to (current + listener))
        return this
    }

    fun off(): Socket {
        listeners = emptyMap()
        return this
    }

    fun connect(): Socket {
        closedByUser = false
        scope.launch { if (sessionJob?.isActive != true) startSession() }
        return this
    }

    fun disconnect(): Socket {
        closedByUser = true
        val wasConnected = isConnected
        isConnected = false
        val currentSid = sid
        if (currentSid != null) {
            // Sunucuya kibarca haber ver ("41" = ad alanından çık, "1" = oturumu kapat), sonucu bekleme.
            CoroutineScope(Dispatchers.Default).launch {
                runCatching { postPayload(currentSid, "41$SEPARATOR" + "1") }
            }
        }
        sessionJob?.cancel()
        scope.launch {
            sid = null
            acks.clear()
            if (wasConnected) fire(EVENT_DISCONNECT, "io client disconnect")
            scope.cancel()
        }
        return this
    }

    /** emit("olay", veri1, veri2, ..., Ack { ... }) — son argüman Ack ise sunucu onayı beklenir. */
    fun emit(event: String, vararg args: Any?): Socket {
        val ack = args.lastOrNull() as? Ack
        val data = if (ack != null) args.dropLast(1) else args.toList()
        scope.launch {
            val arr = JSONArray().put(event)
            data.forEach { arr.put(it) }
            val idText = if (ack != null) {
                val id = nextAckId++
                acks[id] = ack
                id.toString()
            } else ""
            outgoing.trySend("42$idText$arr")
        }
        return this
    }

    // ------------------------------------------------------------------ iç işleyiş

    private fun fire(event: String, vararg args: Any?) {
        listeners[event]?.forEach { l ->
            try {
                l(args)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Dinleyici hatası bağlantıyı düşürmesin.
            }
        }
    }

    private fun url(sid: String?): String {
        val t = Random.nextLong().toULong().toString(36)
        return endpoint + "?EIO=4&transport=polling&t=$t" + (if (sid != null) "&sid=$sid" else "")
    }

    private suspend fun getPayload(sid: String?): String {
        val r = http.get(url(sid)) {
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Accept, "*/*")
        }
        val text = r.bodyAsText()
        if (!r.status.isSuccess()) throw SocketTransportException("xhr poll error (${r.status.value})", text)
        return text
    }

    private suspend fun postPayload(sid: String, body: String) {
        val r = http.post(url(sid)) {
            header(HttpHeaders.UserAgent, userAgent)
            contentType(ContentType.Text.Plain)
            setBody(body)
        }
        val text = r.bodyAsText()
        if (!r.status.isSuccess()) throw SocketTransportException("xhr post error (${r.status.value})", text)
    }

    private fun startSession() {
        sessionJob = scope.launch {
            while (isActive && !closedByUser) {
                val reason = runSession()
                if (closedByUser || !isActive) break
                if (reason == SessionEnd.ServerDisconnect || reason == SessionEnd.ConnectRefused) break
                // Yeniden bağlanma: 800 ms'den başlayıp 5 sn'ye kadar artan, rastgele saçılımlı bekleme.
                val base = (reconnectionDelay * (1L shl attempts.coerceAtMost(6))).coerceAtMost(reconnectionDelayMax)
                val jitter = (base * 0.5 * (Random.nextDouble() * 2 - 1)).toLong()
                attempts++
                delay((base + jitter).coerceIn(reconnectionDelay / 2, reconnectionDelayMax))
            }
        }
    }

    private enum class SessionEnd { TransportClosed, ServerDisconnect, ConnectRefused }

    private suspend fun runSession(): SessionEnd {
        // 1) Engine.IO el sıkışması + Socket.IO ad alanına bağlanma (en fazla connectTimeout ms)
        val handshake: Pair<String, Long> = try {
            withTimeout(connectTimeout) {
                val open = parsePackets(getPayload(null)).firstOrNull { it.startsWith("0") }
                    ?: throw SocketTransportException("Geçersiz el sıkışma yanıtı", null)
                val info = JSONObject(open.substring(1))
                val newSid = info.optString("sid").ifBlank { throw SocketTransportException("Oturum kimliği yok", null) }
                val pingInterval = info.optLong("pingInterval", 25000)
                val pingTimeout = info.optLong("pingTimeout", 20000)
                newSid to (pingInterval + pingTimeout)
            }
        } catch (e: CancellationException) {
            if (closedByUser) throw e
            fire(EVENT_CONNECT_ERROR, SocketTransportException("timeout", null))
            return SessionEnd.TransportClosed
        } catch (e: Throwable) {
            fire(EVENT_CONNECT_ERROR, e)
            return SessionEnd.TransportClosed
        }

        val (newSid, maxSilence) = handshake
        sid = newSid
        outgoing.close()
        outgoing = Channel(Channel.UNLIMITED)
        val queue = outgoing

        val authJson = JSONObject(auth)
        try {
            postPayload(newSid, "40$authJson")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            fire(EVENT_CONNECT_ERROR, e)
            return SessionEnd.TransportClosed
        }

        // 2) Yazıcı: kuyruğa giren paketleri tek tek POST eder (aynı anda tek istek).
        val writer = scope.launch {
            for (first in queue) {
                val batch = StringBuilder(first)
                while (true) {
                    val next = queue.tryReceive().getOrNull() ?: break
                    batch.append(SEPARATOR).append(next)
                }
                try {
                    postPayload(newSid, batch.toString())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // Okuyucu bağlantı kopmasını fark edip yeniden bağlanacak.
                }
            }
        }

        // 3) Okuyucu: uzun-yoklama döngüsü
        var end = SessionEnd.TransportClosed
        var connectDeadlineOk = false
        val connectWatch = scope.launch {
            delay(connectTimeout)
            if (!connectDeadlineOk && !isConnected) {
                fire(EVENT_CONNECT_ERROR, SocketTransportException("timeout", null))
            }
        }
        try {
            loop@ while (scope.isActive && !closedByUser) {
                val payload = try {
                    withTimeout(maxSilence + 10_000) { getPayload(newSid) }
                } catch (e: CancellationException) {
                    if (closedByUser || !scope.isActive) throw e
                    break@loop // ping zaman aşımı
                } catch (e: Throwable) {
                    break@loop
                }
                for (packet in parsePackets(payload)) {
                    if (packet.isEmpty()) continue
                    when (packet[0]) {
                        '1' -> break@loop
                        '2' -> queue.trySend("3" + packet.substring(1))
                        '4' -> {
                            val r = handleSocketPacket(packet.substring(1))
                            if (r == PacketResult.Connected) connectDeadlineOk = true
                            if (r == PacketResult.ServerDisconnect) { end = SessionEnd.ServerDisconnect; break@loop }
                            if (r == PacketResult.ConnectError) { end = SessionEnd.ConnectRefused; break@loop }
                        }
                        else -> Unit // '6' noop, '3' pong
                    }
                }
            }
        } finally {
            connectWatch.cancel()
            writer.cancel()
            queue.close()
        }

        val wasConnected = isConnected
        isConnected = false
        sid = null
        if (wasConnected && !closedByUser) {
            // Bekleyen onaylar artık gelmeyecek; uygulamadaki zaman aşımı devreye girer.
            acks.clear()
            fire(EVENT_DISCONNECT, if (end == SessionEnd.ServerDisconnect) "io server disconnect" else "transport close")
        }
        return end
    }

    private enum class PacketResult { None, Connected, ServerDisconnect, ConnectError }

    private fun handleSocketPacket(raw: String): PacketResult {
        if (raw.isEmpty()) return PacketResult.None
        val type = raw[0]
        var i = 1
        // İsteğe bağlı ad alanı ("/oda,")
        if (i < raw.length && raw[i] == '/') {
            val comma = raw.indexOf(',', i)
            i = if (comma < 0) raw.length else comma + 1
        }
        val idStart = i
        while (i < raw.length && raw[i].isDigit()) i++
        val id = if (i > idStart) raw.substring(idStart, i).toIntOrNull() else null
        val dataText = raw.substring(i)
        val data: Any? = if (dataText.isBlank()) null else runCatching { parseJsonValue(dataText) }.getOrNull()

        return when (type) {
            '0' -> {
                attempts = 0
                isConnected = true
                fire(EVENT_CONNECT)
                PacketResult.Connected
            }
            '1' -> PacketResult.ServerDisconnect
            '2' -> {
                val arr = data as? JSONArray ?: return PacketResult.None
                val name = arr.optString(0)
                if (name.isNotEmpty()) {
                    val args = Array(arr.length() - 1) { arr.opt(it + 1) }
                    if (id != null) {
                        // Sunucu onay isterse boş onay gönder.
                        outgoing.trySend("43$id[]")
                    }
                    fire(name, *args)
                }
                PacketResult.None
            }
            '3' -> {
                val ack = id?.let { acks.remove(it) } ?: return PacketResult.None
                val arr = data as? JSONArray ?: JSONArray()
                val args = Array(arr.length()) { arr.opt(it) }
                try { ack.call(*args) } catch (e: Throwable) { if (e is CancellationException) throw e }
                PacketResult.None
            }
            '4' -> {
                val err = data as? JSONObject ?: JSONObject().put("message", data?.toString() ?: "Bağlantı reddedildi")
                fire(EVENT_CONNECT_ERROR, err)
                PacketResult.ConnectError
            }
            else -> PacketResult.None
        }
    }

    private fun parsePackets(payload: String): List<String> = payload.split(SEPARATOR).filter { it.isNotEmpty() }
}

class SocketTransportException(message: String, val body: String?) : Exception(message)
