package com.meteliksizler.oyun.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.GameState
import com.meteliksizler.oyun.data.PlayerView
import com.meteliksizler.oyun.data.Tile
import com.meteliksizler.oyun.data.optStr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.meteliksizler.oyun.json.JSONArray
import com.meteliksizler.oyun.json.JSONObject

/** 101 Okey ve Klasik Okey masası (ıstaka, deste, per, işleme). */
class GameViewModel(app: MetelikApp, tableId: Int) : BaseTableViewModel(app, tableId) {

    var state by mutableStateOf<GameState?>(null)
        private set
    val layout = mutableStateListOf<Int?>().apply { repeat(Play101.SLOTS) { add(null) } }
    val selected = mutableStateListOf<Int>()

    var incomingBusy by mutableStateOf(false)
        private set
    var discardBusy by mutableStateOf(false)
        private set

    private var lastScoreKey: String? = null
    private var lastReplayKey: String? = null
    private var lastTurnKey: String? = null

    var lastAutoMode: String? = null
        private set
    private var rackEdited = false
    private var pendingPlacement: Pair<Int, Set<Int>>? = null

    /** 101'de web gibi rutin bildirimler gösterilmez; klasikte gösterilir. */
    override val showGameNotices: Boolean get() = state?.isClassic == true

    val isClassic: Boolean get() = state?.isClassic == true

    init {
        begin()
    }

    override suspend fun onStarted() {
        app.session.loadRack(tableId, myUserId)?.let { saved -> saved.forEachIndexed { i, v -> layout[i] = v } }
    }

    override fun onTableState(json: JSONObject) {
        val parsed = runCatching { GameState.parse(json, api::absoluteUrl) }.getOrNull() ?: return
        applyState(parsed)
    }

    // ------------------------------------------------------------------ durum

    private fun applyState(next: GameState) {
        val previous = state
        val hand = next.me.hand

        var nextLayout: List<Int?> = layout.toList()
        pendingPlacement?.let { (slot, before) ->
            val incoming = hand.firstOrNull { it.id !in before }
            if (incoming != null) nextLayout = Play101.placeTile(nextLayout, incoming.id, slot)
            pendingPlacement = null
            incomingBusy = false
        }
        nextLayout = Play101.compactLayout(nextLayout, hand)
        setLayout(nextLayout, persist = true)

        val wasOpenOrPair = previous?.me?.sideDiscardOpenOrPair == true
        val enteredOpenOrPair = !wasOpenOrPair && next.me.sideDiscardOpenOrPair
        val enteredPairOnly = previous?.me?.pairOnly != true && next.me.pairOnly
        val autoDeclared = wasOpenOrPair && enteredPairOnly && !next.me.sideDiscardOpenOrPair

        state = next
        discardBusy = false

        val handIds = hand.map { it.id }.toSet()
        selected.removeAll { it !in handIds }

        if (!next.isClassic) {
            if (enteredOpenOrPair) toast("Yandan taşı aldınız. Bu tur per veya çift açabilirsiniz. Açmadan taş atarsanız çifte gidiyor sayılırsınız.")
            if (enteredPairOnly) {
                autoArrange("pairs", silent = true)
                toast(
                    if (autoDeclared) "Açmadan devam ettiğiniz için çifte gidiyor sayıldınız. Bu el boyunca yalnızca çift açıp çift bitebilirsiniz."
                    else "Çift modu etkin. Bu el boyunca yalnızca çift açıp çift bitebilirsiniz."
                )
            }
        }

        if (next.phase == "playing") showScore = false
        val scores = next.winner?.scores.orEmpty()
        if ((next.phase == "round_end" || next.phase == "game_end") && scores.isNotEmpty()) {
            val key = "${next.matchRoundNo}:${next.roundNo}:${next.phase}:${scores.joinToString { "${it.userId}/${it.delta}/${it.total}" }}"
            if (key != lastScoreKey) { lastScoreKey = key; showScore = true }
        }
        if (next.phase == "game_end") {
            val key = "${next.tableId}:${next.matchRoundNo}:${next.roundNo}"
            if (key != lastReplayKey) {
                lastReplayKey = key
                viewModelScope.launch {
                    delay(700)
                    while (showScore) delay(300)
                    showReplay = true
                }
            }
        } else showReplay = false

        if (isMyTurn()) {
            val key = "${next.roundNo}:${next.turnCounter}:${next.currentSeat}"
            if (key != lastTurnKey) { lastTurnKey = key; pulseTurn() }
        }
    }

    private fun setLayout(next: List<Int?>, persist: Boolean) {
        for (i in 0 until Play101.SLOTS) {
            val v = next.getOrNull(i)
            if (layout[i] != v) layout[i] = v
        }
        if (persist && myUserId > 0) app.session.saveRack(tableId, myUserId, layout.toList())
    }

    // ------------------------------------------------------------------ türetilmiş bilgiler

    fun isMyTurn(): Boolean {
        val s = state ?: return false
        return s.phase == "playing" && s.currentSeat == s.me.seatNo
    }

    fun canDrawDeck(): Boolean {
        val s = state ?: return false
        return isMyTurn() && s.turnStage == "draw" && s.deckCount > 0 && !incomingBusy && !s.me.sideDiscardPending
    }

    fun canTakeDiscard(): Boolean {
        val s = state ?: return false
        return isMyTurn() && s.turnStage == "draw" && s.lastDiscard != null && !incomingBusy && !s.me.sideDiscardPending
    }

    fun canDiscard(): Boolean {
        val s = state ?: return false
        return isMyTurn() && (s.turnStage == "discard" || s.me.drawnThisTurn) && s.me.hand.isNotEmpty() && !discardBusy
    }

    fun canOpen(): Boolean {
        val s = state ?: return false
        return !s.isClassic && isMyTurn() && s.turnStage == "discard"
    }

    fun canShowIndicator(): Boolean {
        val s = state ?: return false
        return s.isClassic && s.phase == "playing" && !s.me.shownIndicator && s.indicatorClaimOpen
    }

    fun minimums(): Play101.Minimums {
        val s = state ?: return Play101.Minimums(101, 5)
        return Play101.Minimums(maxOf(101, s.openingMinimumPoints), maxOf(5, s.openingMinimumPairs))
    }

    fun tile(id: Int): Tile? = state?.me?.hand?.firstOrNull { it.id == id }

    fun isLoose(tileId: Int): Boolean {
        val s = state ?: return true
        return Play101.isLooseTile(layout.toList(), s.me.hand, s.okey, tileId)
    }

    /** (dizili per puanı, per sayısı, çift sayısı) */
    fun rackSummary(): Triple<Int, Int, Int> {
        val s = state ?: return Triple(0, 0, 0)
        if (s.okey == null || s.me.hand.isEmpty()) return Triple(0, 0, 0)
        val per = Play101.analyzeRack(layout.toList(), s.me.hand, s.okey, "melds")
        val pairs = Play101.analyzeRack(layout.toList(), s.me.hand, s.okey, "pairs")
        return Triple(per.score, per.groups.size, pairs.pairCount)
    }

    fun seatForPosition(position: Int): Int {
        val mySeat = state?.me?.seatNo ?: 1
        return ((mySeat - 1 + position) % 4) + 1
    }

    fun playerAt(position: Int): PlayerView? {
        val seat = seatForPosition(position)
        return state?.players?.firstOrNull { it.seatNo == seat }
    }

    // ------------------------------------------------------------------ ıstaka

    fun moveTile(tileId: Int, targetSlot: Int) {
        setLayout(Play101.placeTile(layout.toList(), tileId, targetSlot), persist = true)
        rackEdited = true
    }

    fun autoArrange(mode: String, silent: Boolean = false) {
        val s = state ?: return
        var m = mode
        if (s.me.pairOnly && m != "pairs") {
            toast("Yandan taş aldığınız için bu el boyunca yalnızca çift dizebilirsiniz.", true)
            m = "pairs"
        }
        val hand = s.me.hand
        if (hand.isEmpty()) return
        val arrangement = if (m == "pairs") OkeyLogic.arrangePairs(hand, s.okey) else OkeyLogic.arrangePerHighestScore(hand, s.okey)
        setLayout(OkeyLogic.toLayout(arrangement, Play101.SLOTS, Play101.COLUMNS), persist = true)
        lastAutoMode = m
        rackEdited = false
        if (!silent) toast("${if (m == "pairs") "Çift" else "Per"} dizildi: ${arrangement.covered}/${hand.size} taş gruplarda.")
    }

    fun toggleSelect(tileId: Int) {
        if (tileId in selected) selected.remove(tileId)
        else {
            val limit = state?.me?.layoffRemainingThisTurn ?: 2
            if (selected.size >= maxOf(1, limit)) selected.removeAt(0)
            selected.add(tileId)
        }
    }

    fun clearSelection() = selected.clear()

    // ------------------------------------------------------------------ hamleler

    private fun defaultIncomingSlot(): Int {
        val empty = layout.indexOf(null)
        return if (empty >= 0) empty else Play101.SLOTS - 1
    }

    private fun requestIncoming(event: String, slot: Int?) {
        val s = state ?: return
        if (incomingBusy) return
        incomingBusy = true
        pendingPlacement = (slot ?: defaultIncomingSlot()) to s.me.hand.map { it.id }.toSet()
        action(event, onError = {
            pendingPlacement = null
            incomingBusy = false
        }) { response ->
            val status = response.optStr("sideDiscardStatus")
            if (status.isNotBlank() && status != "taken") {
                pendingPlacement = null
                incomingBusy = false
            }
        }
    }

    fun drawDeck(slot: Int? = null) {
        if (!canDrawDeck()) return
        requestIncoming("draw_deck", slot)
    }

    /** 101'de yandan alma onay ister (çift açmış oyuncu hariç); klasikte istemez. */
    fun needsSideConfirm(): Boolean {
        val s = state ?: return false
        if (s.isClassic) return false
        return !(s.me.opened && s.me.openMode == "pairs")
    }

    fun takeDiscard(slot: Int? = null) {
        if (!canTakeDiscard()) return
        requestIncoming("take_discard", slot)
    }

    fun discard(tileId: Int) {
        if (!canDiscard()) { toast("Şu anda taş atamazsınız.", true); return }
        discardBusy = true
        selected.remove(tileId)
        action("discard_tile", JSONObject().put("tileId", tileId).put("finish", false), onError = { discardBusy = false })
    }

    fun finish(tileId: Int) {
        val s = state ?: return
        if (!canDiscard()) { toast("Şu anda oyunu bitiremezsiniz.", true); return }
        if (s.isClassic) {
            // Sunucu kalan 14 taşın per veya 7 çifte ayrılıp ayrılmadığını kendisi denetler.
            discardBusy = true
            action("discard_tile", JSONObject().put("tileId", tileId).put("finish", true), onError = { discardBusy = false })
            return
        }
        val plan = Play101.planFinish(tileId, layout.toList(), s.me.hand, s.okey, s.me.opened, s.me.openMode, s.me.pairOnly, minimums())
        if (!plan.valid) { toast(plan.reason, true); return }
        discardBusy = true
        action(
            "finish_101",
            JSONObject().put("tileId", tileId).put("mode", plan.mode).put("groups", groupsJson(plan.groups)),
            onError = { discardBusy = false },
        )
    }

    fun open() {
        val s = state ?: return
        if (!canOpen()) { toast("Açmak için önce taş almalısınız.", true); return }
        val plan = Play101.planOpen(
            layout.toList(), s.me.hand, s.okey, s.me.opened, s.me.openMode, s.me.pairOnly,
            lastAutoMode, rackEdited, minimums(),
        )
        if (!plan.ok) { toast(plan.error, true); return }
        val payload = JSONObject().put("groups", groupsJson(plan.groups))
        if (plan.event == "open_101") payload.put("mode", plan.mode)
        action(plan.event, payload) { rackEdited = false }
    }

    fun layoff(meldId: Int, tileIds: List<Int> = selected.toList()) {
        val s = state ?: return
        if (tileIds.isEmpty()) { toast("Önce ıstakadan işlenecek taşı seçin.", true); return }
        if (!s.me.opened) { toast("Masadaki perlere taş işlemek için önce elinizi açmalısınız.", true); return }
        if (!canOpen()) { toast("Taş işlemek için sıranızın taş atma aşamasında olması gerekir.", true); return }
        if (tileIds.size > s.me.layoffRemainingThisTurn) {
            toast(if (s.me.layoffRemainingThisTurn > 0) "Bu sırada yalnızca ${s.me.layoffRemainingThisTurn} taş daha işleyebilirsiniz." else "Bu sıradaki 2 taş işleme hakkınızı kullandınız.", true)
            return
        }
        val ids = JSONArray().apply { tileIds.forEach { put(it) } }
        action("layoff_101", JSONObject().put("meldId", meldId).put("tileIds", ids)) { selected.clear() }
    }

    fun showIndicator() {
        if (!canShowIndicator()) return
        action("show_indicator")
    }

    /**
     * 101: ilk elinde göstergenin aynısı (aynı renk ve sayı) elindeyse gösterebilir.
     * Çifte gitmek zorunlu değildir; gösterilen taş bu el yalnız çiftlerde joker olur.
     * Sunucu indicatorClaimOpen ile izin verir.
     */
    fun canShowIndicator101(tile: Tile): Boolean {
        val s = state ?: return false
        val ind = s.indicator ?: return false
        return !s.isClassic && s.phase == "playing" && isMyTurn() && s.indicatorClaimOpen &&
            !s.me.shownIndicator && !s.me.opened && !tile.isFalseOkey &&
            tile.color == ind.color && tile.value == ind.value
    }

    fun showIndicator101(tile: Tile) {
        if (!canShowIndicator101(tile)) return
        action("show_indicator", JSONObject().put("tileId", tile.id))
    }

    fun respondSideDecision(approve: Boolean) {
        val decision = state?.me?.sideDiscardDecision ?: return
        action("respond_side_discard_101", JSONObject().put("requestId", decision.requestId).put("approve", approve))
    }

    fun startGame() = startGame(state?.gameType ?: "okey101")

    private fun groupsJson(groups: List<List<Int>>): JSONArray = JSONArray().apply {
        groups.forEach { g -> put(JSONArray().apply { g.forEach { put(it) } }) }
    }
}
