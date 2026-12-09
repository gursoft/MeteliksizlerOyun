package com.meteliksizler.oyun.data

import com.meteliksizler.oyun.json.JSONArray
import com.meteliksizler.oyun.json.JSONObject

// ---------- JSON yardımcıları ----------

fun JSONObject.optIntOrNull(key: String): Int? =
    if (has(key) && !isNull(key)) optInt(key) else null

fun JSONObject.optLongOrNull(key: String): Long? =
    if (has(key) && !isNull(key)) optLong(key) else null

fun JSONObject.optStr(key: String, default: String = ""): String =
    if (has(key) && !isNull(key)) optString(key, default) else default

fun JSONObject.optStrOrNull(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

inline fun <T> JSONArray?.mapObjects(block: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    val out = ArrayList<T>(length())
    for (i in 0 until length()) {
        val item = optJSONObject(i) ?: continue
        out.add(block(item))
    }
    return out
}

fun JSONArray?.toIntList(): List<Int> {
    if (this == null) return emptyList()
    val out = ArrayList<Int>(length())
    for (i in 0 until length()) out.add(optInt(i))
    return out
}

// ---------- Hesap / lobi ----------

data class UserInfo(
    val id: Int,
    val username: String,
    val role: String,
    val score: Int,
    val walletBalance: Int,
    val canCreateTable: Boolean,
    val avatarUrl: String? = null,
    val avatarStatus: String = "none",
    val presence: String = "online",
    val nickColor: String = "#f4d37a",
    val isGuest: Boolean = false,
) {
    companion object {
        fun parse(o: JSONObject) = UserInfo(
            id = o.optInt("id"),
            username = o.optStr("username"),
            role = o.optStr("role", "player"),
            score = o.optInt("score"),
            walletBalance = o.optInt("walletBalance"),
            canCreateTable = o.optBoolean("canCreateTable", true),
            avatarUrl = o.optStrOrNull("avatarUrl")?.takeIf { it.startsWith("https://") },
            avatarStatus = o.optStr("avatarStatus", "none"),
            presence = o.optStr("presence", "online"),
            nickColor = o.optStr("nickColor", "#f4d37a"),
            isGuest = o.optBoolean("isGuest"),
        )
    }
}

data class GameInfo(
    val code: String,
    val title: String,
    val description: String,
    val meta: String,
    val rule: String,
)

data class AuthPayload(
    val token: String,
    val socketToken: String,
    val nodeUrl: String,
    val socketPath: String,
    val user: UserInfo,
    val games: List<GameInfo>,
    val counters: Counters = Counters(0, 0),
) {
    companion object {
        fun parse(o: JSONObject) = AuthPayload(
            token = o.optStr("token"),
            socketToken = o.optStr("socketToken"),
            nodeUrl = o.optStr("nodeUrl"),
            socketPath = o.optStr("socketPath", "/api/mobile/socket/"),
            user = UserInfo.parse(o.optJSONObject("user") ?: JSONObject()),
            games = o.optJSONArray("games").mapObjects {
                GameInfo(it.optStr("code"), it.optStr("title"), it.optStr("description"), it.optStr("meta"), it.optStr("rule"))
            },
            counters = Counters.parse(o.optJSONObject("counters")),
        )
    }
}

data class Lobby(
    val id: Int,
    val name: String,
    val description: String,
    val minScore: Int,
    val maxUsers: Int,
    val tableCount: Int,
    val openCount: Int,
)

data class SeatInfo(
    val seatNo: Int,
    val userId: Int?,
    val username: String?,
    val avatarUrl: String?,
    val isBot: Boolean,
)

data class TableSummary(
    val id: Int,
    val lobbyId: Int,
    val lobbyName: String,
    val name: String,
    val displayNumber: String,
    val icon: String,
    val gameType: String,
    val state: String,
    val maxPlayers: Int,
    val playerCount: Int,
    val spectatorCount: Int,
    val passwordProtected: Boolean,
    val myMember: Boolean,
    val minScore: Int,
    val turnSeconds: Int,
    val roundLimit: Int,
    val teamMode: String,
    val seats: List<SeatInfo>,
)

data class LobbyData(val lobbies: List<Lobby>, val tables: List<TableSummary>)

data class JoinPayload(
    val tableId: Int,
    val gameType: String,
    val seatNo: Int,
)

data class GiftItem(
    val id: Int,
    val name: String,
    val icon: String,
    val price: Int,
    val category: String,
)

// ---------- Oyun durumu (Node.js table_state) ----------

data class Tile(
    val id: Int,
    val color: String,
    val value: Int,
    val isFalseOkey: Boolean,
) {
    companion object {
        fun parse(o: JSONObject?): Tile? {
            if (o == null || !o.has("id")) return null
            return Tile(
                id = o.optInt("id"),
                color = o.optStr("color", "none"),
                value = o.optInt("value"),
                isFalseOkey = o.optBoolean("isFalseOkey", false),
            )
        }
    }
}

/**
 * Okey taşı. [pairJokerIds]: 101'de göstergeyi gösteren oyuncunun gösterdiği taş;
 * yalnız çift doğrulamasında joker sayılır (perlerde normal taştır).
 */
data class OkeyRef(val color: String, val value: Int, val pairJokerIds: Set<Int> = emptySet()) {
    companion object {
        fun parse(o: JSONObject?): OkeyRef? =
            if (o == null || !o.has("color")) null else OkeyRef(o.optStr("color"), o.optInt("value"))
    }
}

data class TableMeld(
    val id: Int,
    val ownerUserId: Int,
    val ownerUsername: String,
    val type: String,
    val tiles: List<Tile>,
    val score: Int,
)

data class PlayerView(
    val id: Int,
    val username: String,
    val seatNo: Int,
    val isBot: Boolean,
    val points: Int,
    val teamNo: Int?,
    val handCount: Int,
    val opened: Boolean,
    val openMode: String?,
    val openingScore: Int,
    val openingPairCount: Int,
    val roundPenalty: Int,
    val discardTop: Tile?,
    val avatarUrl: String?,
    val presenceStatus: String,
)

data class SideDecision(
    val requestId: String,
    val role: String,
    val title: String,
    val message: String,
    val approveLabel: String,
    val rejectLabel: String,
    val expiresAt: Long,
)

data class MeView(
    val id: Int,
    val seatNo: Int,
    val points: Int,
    val hand: List<Tile>,
    val opened: Boolean,
    val openMode: String?,
    val openingScore: Int,
    val mustUseDiscardTileId: Int?,
    val pairOnly: Boolean,
    val sideDiscardOpenOrPair: Boolean,
    val drawnThisTurn: Boolean,
    val sideDiscardDecision: SideDecision?,
    val sideDiscardPending: Boolean,
    val layoffRemainingThisTurn: Int,
    val roundPenalty: Int,
    val shownIndicator: Boolean,
    /** 101: bu el gösterilen gösterge taşı (çiftlerde joker). */
    val shownIndicatorTileId: Int? = null,
)

data class ScoreRow(
    val userId: Int,
    val username: String,
    val isWinner: Boolean,
    val partnerProtected: Boolean,
    val opened: Boolean?,
    val handValue: Int?,
    val pairPenaltyMultiplier: Int,
    val okeyCount: Int,
    val okeyPenalty: Int,
    val finishMultiplier: Int,
    val roundPenalty: Int,
    val delta: Int,
    val teamDelta: Int?,
    val total: Int?,
    val totalBefore: Int?,
)

data class MatchWinner(val username: String, val points: Int)

data class Winner(
    val userId: Int?,
    val username: String?,
    val mode: String,
    val okeyDiscard: Boolean,
    val eldenFinish: Boolean,
    val multiplier: Int,
    val scores: List<ScoreRow>,
    val matchEnded: Boolean,
    val matchWinner: MatchWinner?,
    val message: String,
    val teamUsernames: List<String>,
)

data class GameState(
    val tableId: Int,
    val gameType: String,
    val phase: String,
    val roundNo: Int,
    val matchRoundNo: Int,
    val roundLimit: Int,
    val teamMode: String,
    val hostUserId: Int,
    val currentSeat: Int,
    val turnStage: String?,
    val turnCounter: Int,
    val turnDeadline: Long?,
    val deckCount: Int,
    val indicator: Tile?,
    val okey: OkeyRef?,
    val lastDiscard: Tile?,
    val lastDiscardBySeat: Int?,
    val tableMelds: List<TableMeld>,
    val openingMinimumPoints: Int,
    val openingMinimumPairs: Int,
    val partnerSeat: Int?,
    val players: List<PlayerView>,
    val me: MeView,
    val canManageBots: Boolean,
    val botSlotsRemaining: Int,
    val awayUserIds: List<Int>,
    val winner: Winner?,
    val indicatorClaimOpen: Boolean,
) {
    val isClassic: Boolean get() = gameType == "classic"

    companion object {
        fun parse(o: JSONObject, absolute: (String?) -> String?): GameState {
            val meJson = o.optJSONObject("me") ?: JSONObject()
            val decisionJson = meJson.optJSONObject("sideDiscardDecision")
            val me = MeView(
                id = meJson.optInt("id"),
                seatNo = meJson.optInt("seatNo", 1),
                points = meJson.optInt("points"),
                hand = meJson.optJSONArray("hand").mapObjects { Tile.parse(it) }.filterNotNull(),
                opened = meJson.optBoolean("opened"),
                openMode = meJson.optStrOrNull("openMode"),
                openingScore = meJson.optInt("openingScore"),
                mustUseDiscardTileId = meJson.optIntOrNull("mustUseDiscardTileId")?.takeIf { it > 0 },
                pairOnly = meJson.optBoolean("pairOnly"),
                sideDiscardOpenOrPair = meJson.optBoolean("sideDiscardOpenOrPair"),
                drawnThisTurn = meJson.optBoolean("drawnThisTurn"),
                sideDiscardDecision = decisionJson?.let {
                    SideDecision(
                        requestId = it.optStr("requestId"),
                        role = it.optStr("role"),
                        title = it.optStr("title", "Yandan taş alma onayı"),
                        message = it.optStr("message"),
                        approveLabel = it.optStr("approveLabel", "Onaylıyorum"),
                        rejectLabel = it.optStr("rejectLabel", "Onaylamıyorum"),
                        expiresAt = it.optLong("expiresAt"),
                    )
                },
                sideDiscardPending = meJson.optBoolean("sideDiscardPending"),
                layoffRemainingThisTurn = meJson.optInt("layoffRemainingThisTurn", 2),
                roundPenalty = meJson.optInt("roundPenalty"),
                shownIndicator = meJson.optBoolean("shownIndicator"),
                shownIndicatorTileId = meJson.optIntOrNull("shownIndicatorTileId")?.takeIf { it > 0 },
            )
            val winnerJson = o.optJSONObject("winner")
            val winner = winnerJson?.let { w ->
                Winner(
                    userId = w.optIntOrNull("userId"),
                    username = w.optStrOrNull("username"),
                    mode = w.optStr("mode"),
                    okeyDiscard = w.optBoolean("okeyDiscard"),
                    eldenFinish = w.optBoolean("eldenFinish"),
                    multiplier = w.optInt("multiplier", 1),
                    scores = w.optJSONArray("scores").mapObjects { s ->
                        ScoreRow(
                            userId = s.optInt("userId"),
                            username = s.optStr("username", "Oyuncu"),
                            isWinner = s.optBoolean("isWinner"),
                            partnerProtected = s.optBoolean("partnerProtected"),
                            opened = if (s.has("opened") && !s.isNull("opened")) s.optBoolean("opened") else null,
                            handValue = s.optIntOrNull("handValue"),
                            pairPenaltyMultiplier = s.optInt("pairPenaltyMultiplier", 1),
                            okeyCount = s.optInt("okeyCount"),
                            okeyPenalty = s.optInt("okeyPenalty"),
                            finishMultiplier = s.optInt("finishMultiplier", 1),
                            roundPenalty = s.optInt("roundPenalty"),
                            delta = s.optInt("delta"),
                            teamDelta = s.optIntOrNull("teamDelta"),
                            total = s.optIntOrNull("total"),
                            totalBefore = s.optIntOrNull("totalBefore"),
                        )
                    },
                    matchEnded = w.optBoolean("matchEnded"),
                    matchWinner = w.optJSONObject("matchWinner")?.let { m -> MatchWinner(m.optStr("username"), m.optInt("points")) },
                    message = w.optStr("message"),
                    teamUsernames = w.optJSONArray("teamUsernames")?.let { arr -> (0 until arr.length()).map { arr.optString(it) } } ?: emptyList(),
                )
            }
            return GameState(
                tableId = o.optInt("tableId"),
                gameType = o.optStr("gameType", "okey101"),
                phase = o.optStr("phase", "waiting"),
                roundNo = o.optInt("roundNo"),
                matchRoundNo = o.optInt("matchRoundNo"),
                roundLimit = o.optInt("roundLimit", 5),
                teamMode = o.optStr("teamMode", "solo"),
                hostUserId = o.optInt("hostUserId"),
                currentSeat = o.optInt("currentSeat"),
                turnStage = o.optStrOrNull("turnStage"),
                turnCounter = o.optInt("turnCounter"),
                turnDeadline = o.optLongOrNull("turnDeadline")?.takeIf { it > 0 },
                deckCount = o.optInt("deckCount"),
                indicator = Tile.parse(o.optJSONObject("indicator")),
                okey = OkeyRef.parse(o.optJSONObject("okey"))
                    ?.let { ok -> me.shownIndicatorTileId?.let { ok.copy(pairJokerIds = setOf(it)) } ?: ok },
                lastDiscard = Tile.parse(o.optJSONObject("lastDiscard")),
                lastDiscardBySeat = o.optIntOrNull("lastDiscardBySeat"),
                tableMelds = o.optJSONArray("tableMelds").mapObjects { m ->
                    TableMeld(
                        id = m.optInt("id"),
                        ownerUserId = m.optInt("ownerUserId"),
                        ownerUsername = m.optStr("ownerUsername"),
                        type = m.optStr("type", "run"),
                        tiles = m.optJSONArray("tiles").mapObjects { Tile.parse(it) }.filterNotNull(),
                        score = m.optInt("score"),
                    )
                },
                openingMinimumPoints = maxOf(101, o.optInt("openingMinimumPoints", 101)),
                openingMinimumPairs = maxOf(5, o.optInt("openingMinimumPairs", 5)),
                partnerSeat = o.optIntOrNull("partnerSeat"),
                players = o.optJSONArray("players").mapObjects { p ->
                    PlayerView(
                        id = p.optInt("id"),
                        username = p.optStr("username", "Oyuncu"),
                        seatNo = p.optInt("seatNo"),
                        isBot = p.optBoolean("isBot"),
                        points = p.optInt("points"),
                        teamNo = p.optIntOrNull("teamNo"),
                        handCount = p.optInt("handCount"),
                        opened = p.optBoolean("opened"),
                        openMode = p.optStrOrNull("openMode"),
                        openingScore = p.optInt("openingScore"),
                        openingPairCount = p.optInt("openingPairCount"),
                        roundPenalty = p.optInt("roundPenalty"),
                        discardTop = Tile.parse(p.optJSONObject("discardTop")),
                        avatarUrl = absolute(p.optStrOrNull("avatarUrl") ?: p.optStrOrNull("avatar")),
                        presenceStatus = p.optStr("presenceStatus", "online"),
                    )
                },
                me = me,
                canManageBots = o.optBoolean("canManageBots"),
                botSlotsRemaining = o.optInt("botSlotsRemaining"),
                awayUserIds = o.optJSONArray("awayUserIds").toIntList(),
                winner = winner,
                indicatorClaimOpen = o.optBoolean("indicatorClaimOpen"),
            )
        }
    }
}

data class ChatMessage(
    val id: Int,
    val userId: Int,
    val username: String,
    val message: String,
    val system: Boolean = false,
) {
    companion object {
        fun parse(o: JSONObject) = ChatMessage(
            id = o.optInt("id"),
            userId = o.optInt("userId"),
            username = o.optStr("username", "Oyuncu"),
            message = o.optStr("message"),
        )
    }
}

/** Ödüllü reklam ayarları ve kullanıcının bugünkü hakkı (api/mobile/ads.php). */
data class AdStatus(
    val enabled: Boolean,
    val available: Boolean,
    val coinsPerReward: Int,
    val remainingToday: Int,
    val waitSeconds: Int,
    val unitIos: String,
    val unitAndroid: String,
) {
    companion object {
        fun parse(o: JSONObject?): AdStatus = AdStatus(
            enabled = o?.optBoolean("enabled") ?: false,
            available = o?.optBoolean("available") ?: false,
            coinsPerReward = o?.optInt("coins_per_reward") ?: 0,
            remainingToday = o?.optInt("remaining_today") ?: 0,
            waitSeconds = o?.optInt("wait_seconds") ?: 0,
            unitIos = o?.optStr("unit_ios") ?: "",
            unitAndroid = o?.optStr("unit_android") ?: "",
        )
    }
}
