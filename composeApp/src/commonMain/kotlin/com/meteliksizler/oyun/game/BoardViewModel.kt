package com.meteliksizler.oyun.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.mapObjects
import com.meteliksizler.oyun.data.optIntOrNull
import com.meteliksizler.oyun.data.optLongOrNull
import com.meteliksizler.oyun.data.optStr
import com.meteliksizler.oyun.data.optStrOrNull
import com.meteliksizler.oyun.data.toIntList
import com.meteliksizler.oyun.net.Socket
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.meteliksizler.oyun.json.JSONArray
import com.meteliksizler.oyun.json.JSONObject
import com.meteliksizler.oyun.platform.currentTimeMillis

/** Kart / tahta oyunlarında her oyuncunun ortak bilgisi. */
data class BoardPlayer(
    val id: Int,
    val username: String,
    val seatNo: Int,
    val isBot: Boolean,
    val points: Double,
    val raw: JSONObject,
    val avatarUrl: String? = null,
) {
    val pointsText: String get() = if (points % 1.0 == 0.0) points.toLong().toString() else com.meteliksizler.oyun.platform.formatOneDecimal(points)
}

/** table_state içindeki oyundan bağımsız alanlar. */
data class BoardCommon(
    val gameType: String,
    val phase: String,
    val currentSeat: Int,
    val hostUserId: Int,
    val roundNo: Int,
    val matchRoundNo: Int,
    val roundLimit: Int,
    val turnStage: String?,
    val turnDeadline: Long?,
    val canManageBots: Boolean,
    val botSlotsRemaining: Int,
    val awayUserIds: List<Int>,
    val players: List<BoardPlayer>,
    val meId: Int,
    val meSeat: Int,
    val me: JSONObject,
    val winner: JSONObject?,
) {
    val requiredPlayers: Int get() = if (gameType == "batak") 4 else 2
    val isActivePhase: Boolean get() = phase == "playing" || phase == "bidding" || phase == "choose_trump"
    val myTurn: Boolean get() = isActivePhase && currentSeat == meSeat
    val isHost: Boolean get() = hostUserId == meId
    fun player(seat: Int): BoardPlayer? = players.firstOrNull { it.seatNo == seat }
    fun playerById(id: Int): BoardPlayer? = players.firstOrNull { it.id == id }
    val opponent: BoardPlayer? get() = players.firstOrNull { it.id != meId }

    companion object {
        fun parse(o: JSONObject, absolute: (String?) -> String? = { it }): BoardCommon {
            val me = o.optJSONObject("me") ?: JSONObject()
            return BoardCommon(
                gameType = o.optStr("gameType"),
                phase = o.optStr("phase", "waiting"),
                currentSeat = o.optInt("currentSeat"),
                hostUserId = o.optInt("hostUserId"),
                roundNo = o.optInt("roundNo"),
                matchRoundNo = o.optInt("matchRoundNo"),
                roundLimit = o.optInt("roundLimit", 1),
                turnStage = o.optStrOrNull("turnStage"),
                turnDeadline = o.optLongOrNull("turnDeadline")?.takeIf { it > 0 },
                canManageBots = o.optBoolean("canManageBots"),
                botSlotsRemaining = o.optInt("botSlotsRemaining"),
                awayUserIds = o.optJSONArray("awayUserIds").toIntList(),
                players = o.optJSONArray("players").mapObjects { p ->
                    BoardPlayer(
                        id = p.optInt("id"),
                        username = p.optStr("username", "Oyuncu"),
                        seatNo = p.optInt("seatNo"),
                        isBot = p.optBoolean("isBot"),
                        points = p.optDouble("points", 0.0).let { if (it.isNaN()) 0.0 else it },
                        raw = p,
                        avatarUrl = absolute(p.optStrOrNull("avatarUrl") ?: p.optStrOrNull("avatar")),
                    )
                },
                meId = me.optInt("id"),
                meSeat = me.optInt("seatNo", 1),
                me = me,
                winner = o.optJSONObject("winner"),
            )
        }
    }
}

/** 8 Top Bilardo vuruş animasyonu: her karede [numara, x, y, cebe girdi, cep]. */
class PoolAnimation(
    val frames: List<Pair<Long, List<DoubleArray>>>,
    val durationMs: Long,
    val playbackRate: Double,
    val startedAt: Long = currentTimeMillis(),
)

/** Pişti, Batak, Satranç, Tavla, Mangala ve 8 Top Bilardo masaları. */
class BoardViewModel(app: MetelikApp, tableId: Int) : BaseTableViewModel(app, tableId) {
    var raw by mutableStateOf<JSONObject?>(null)
        private set
    var common by mutableStateOf<BoardCommon?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var showResult by mutableStateOf(false)
    var poolAnimation by mutableStateOf<PoolAnimation?>(null)
        private set

    private var lastResultKey: String? = null
    private var lastReplayKey: String? = null
    private var lastTurnKey: String? = null

    init {
        begin()
    }

    override fun onTableState(json: JSONObject) {
        val c = runCatching { BoardCommon.parse(json, api::absoluteUrl) }.getOrNull() ?: return
        raw = json
        common = c
        busy = false

        if (c.phase == "playing" || c.phase == "bidding") showResult = false
        if ((c.phase == "round_end" || c.phase == "game_end") && c.winner != null) {
            val key = "${c.matchRoundNo}:${c.roundNo}:${c.phase}:${c.winner}"
            if (key != lastResultKey) { lastResultKey = key; showResult = true }
        }
        if (c.phase == "game_end") {
            val key = "${c.matchRoundNo}:${c.roundNo}"
            if (key != lastReplayKey) {
                lastReplayKey = key
                viewModelScope.launch {
                    delay(900)
                    while (showResult) delay(300)
                    showReplay = true
                }
            }
        } else showReplay = false

        if (c.myTurn) {
            val key = "${c.roundNo}:${c.phase}:${c.currentSeat}:${json.optInt("turnCounter")}:${c.turnStage}"
            if (key != lastTurnKey) { lastTurnKey = key; pulseTurn() }
        }
    }

    override fun registerExtraEvents(s: Socket) {
        s.on("pool8_shot_animation") { args ->
            val o = args.firstOrNull() as? JSONObject ?: return@on
            val framesJson = o.optJSONArray("frames") ?: return@on
            val frames = ArrayList<Pair<Long, List<DoubleArray>>>(framesJson.length())
            for (i in 0 until framesJson.length()) {
                val f = framesJson.optJSONObject(i) ?: continue
                val balls = f.optJSONArray("balls") ?: JSONArray()
                val list = ArrayList<DoubleArray>(balls.length())
                for (b in 0 until balls.length()) {
                    val t = balls.optJSONArray(b) ?: continue
                    list.add(doubleArrayOf(t.optDouble(0), t.optDouble(1), t.optDouble(2), if (t.optBoolean(3) || t.optInt(3) == 1) 1.0 else 0.0, t.optDouble(4, -1.0)))
                }
                frames.add(f.optLong("t") to list)
            }
            if (frames.size < 2) return@on
            val anim = PoolAnimation(frames, o.optLong("durationMs"), o.optDouble("playbackRate", 1.0).takeIf { it > 0 } ?: 1.0)
            main { poolAnimation = anim }
        }
    }

    fun finishPoolAnimation(anim: PoolAnimation) {
        if (poolAnimation === anim) poolAnimation = null
    }

    /** Oyun hamlesi: işlem sürerken tekrar gönderilmez. */
    fun play(event: String, payload: JSONObject = JSONObject(), onSuccess: (JSONObject) -> Unit = {}) {
        if (busy) return
        busy = true
        action(event, payload, onError = { busy = false }) { r ->
            busy = false
            onSuccess(r)
        }
    }

    fun start() = startGame(common?.gameType ?: "")

    fun winnerText(): String? {
        val w = common?.winner ?: return null
        val name = w.optStrOrNull("username")
        val reason = w.optStrOrNull("reason") ?: w.optStrOrNull("message")
        return listOfNotNull(name?.let { "$it kazandı" }, reason).joinToString(" · ").ifBlank { null }
    }

    fun matchWinnerText(): String? {
        val m = common?.winner?.optJSONObject("matchWinner") ?: return null
        val name = m.optStrOrNull("username") ?: return null
        return if (m.has("points")) "$name (${m.optStr("points")})" else name
    }

    @Suppress("unused")
    private fun intOrNull(o: JSONObject, k: String) = o.optIntOrNull(k)
}
