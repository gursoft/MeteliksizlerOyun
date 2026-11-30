package com.meteliksizler.oyun.ui.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.GameState
import com.meteliksizler.oyun.data.PlayerView
import com.meteliksizler.oyun.data.TableMeld
import com.meteliksizler.oyun.data.Tile
import com.meteliksizler.oyun.game.BaseTableViewModel
import com.meteliksizler.oyun.game.ConnState
import com.meteliksizler.oyun.game.GameViewModel
import com.meteliksizler.oyun.game.Play101
import com.meteliksizler.oyun.ui.components.Avatar
import com.meteliksizler.oyun.ui.components.CoinBadge
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.TILE_RATIO
import com.meteliksizler.oyun.ui.components.TileBack
import com.meteliksizler.oyun.ui.components.TileFace
import com.meteliksizler.oyun.ui.components.accentColor
import com.meteliksizler.oyun.ui.components.equipSurface
import com.meteliksizler.oyun.ui.components.TileSlot
import com.meteliksizler.oyun.ui.theme.Brand
import kotlinx.coroutines.delay
import kotlin.math.ceil

/** Koltuk konumu: 0 = ben (alt), 1 = sağ, 2 = karşı (üst), 3 = sol. */
private const val POS_RIGHT = 1
private const val POS_TOP = 2
private const val POS_LEFT = 3

@Composable
fun GameScreen(tableId: Int, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as MetelikApp
    val vm: GameViewModel = viewModel(key = "game-$tableId") { GameViewModel(app, tableId) }
    GameFullscreenEffect()

    var exited by remember { mutableStateOf(false) }
    val exit: (String?) -> Unit = { msg -> if (!exited) { exited = true; onExit(msg) } }
    val drag = remember { DragState() }
    val haptic = LocalHapticFeedback.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmLeave by remember { mutableStateOf(false) }
    var actionTileId by remember { mutableStateOf<Int?>(null) }
    var sideConfirmSlot by remember { mutableStateOf<Int?>(null) }
    var showSideConfirm by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }
    var giftTarget by remember { mutableStateOf<PlayerView?>(null) }
    var reportTarget by remember { mutableStateOf<PlayerView?>(null) }

    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    LaunchedEffect(vm.turnPulse) { if (vm.turnPulse > 0) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    LaunchedEffect(vm.exitMessage) { vm.exitMessage?.let { exit(it) } }
    LaunchedEffect(vm.logoutMessage) { vm.logoutMessage?.let { app.logout(); onLogout(it) } }
    BackHandler { confirmLeave = true }

    val state = vm.state

    fun takeSide(slot: Int?) {
        if (!vm.canTakeDiscard()) return
        if (vm.needsSideConfirm()) { sideConfirmSlot = slot; showSideConfirm = true } else vm.takeDiscard(slot)
    }

    fun onTileTap(tileId: Int) {
        when {
            vm.selected.isNotEmpty() -> vm.toggleSelect(tileId)
            vm.canDiscard() -> actionTileId = tileId
            vm.canDrawDeck() -> vm.toast("Önce desteden veya yandan taş alın.")
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brand.feltBrush)
            .onGloballyPositioned { drag.rootOrigin = it.positionInRoot() },
    ) {
        val w = maxWidth
        val h = maxHeight
        val sideButtons = 70.dp
        val tileW: Dp = min((w - sideButtons - 40.dp) / Play101.COLUMNS - 2.dp, (h * 0.40f) / 2f / TILE_RATIO)
        val smallW: Dp = (tileW * 0.82f).coerceAtMost(48.dp)
        val miniW: Dp = (tileW * 0.46f).coerceIn(16.dp, 26.dp)

        FeltPattern()

        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 8.dp, vertical = 6.dp)) {
            // ---------------- Üst bölüm: rakipler, orta alan, perler ----------------
            Row(Modifier.fillMaxWidth().weight(1f)) {
                // Sol sütun
                Column(Modifier.width(132.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RoundIcon(onClick = { confirmLeave = true }) { Icon(Icons.Rounded.Close, "Masadan çık", tint = Brand.Cream) }
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("#$tableId · ${if (state?.isClassic == true) "Klasik" else "101"}", color = Brand.Cream, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            Text(
                                state?.let { "El ${maxOf(it.matchRoundNo, 0)}/${it.roundLimit} · ${if (it.teamMode == "paired") "Eşli" else "Tekli"}" } ?: "Bağlanıyor",
                                color = Brand.GoldLight, fontSize = 11.sp, maxLines = 1,
                            )
                        }
                    }
                    SeatCard(vm, state, POS_LEFT, now, onGift = { giftTarget = it }, onReport = { reportTarget = it })
                    state?.let { s -> vm.playerAt(POS_LEFT)?.discardTop?.let { t -> MiniDiscard(t, smallW * 0.8f, s) } }
                }

                // Orta sütun
                Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 6.dp)) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.widthIn(max = 220.dp)) { SeatCard(vm, state, POS_TOP, now, compact = true, onGift = { giftTarget = it }, onReport = { reportTarget = it }) }
                            state?.let { s -> vm.playerAt(POS_TOP)?.discardTop?.let { t -> Spacer(Modifier.width(6.dp)); MiniDiscard(t, smallW * 0.7f, s) } }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        CenterPile(vm, state, drag, smallW, onTakeSide = { slot -> takeSide(slot) })
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            if (state == null || state.phase == "waiting" || (state.phase == "game_end" && state.tableMelds.isEmpty())) {
                                WaitingPanel(vm, state)
                            } else if (state.isClassic) {
                                ClassicInfoPanel(vm, state)
                            } else {
                                MeldArea(vm, state, drag, miniW)
                            }
                        }
                    }
                }

                // Sağ sütun
                Column(Modifier.width(132.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoinBadge(vm.wallet)
                        Spacer(Modifier.width(6.dp))
                        BadgedBox(badge = { if (vm.unread > 0) Badge(containerColor = Brand.Danger) { Text(if (vm.unread > 99) "99+" else vm.unread.toString()) } }) {
                            RoundIcon(onClick = { chatOpen = true; vm.chatOpen = true }) { Icon(Icons.AutoMirrored.Rounded.Chat, "Sohbet", tint = Brand.Cream) }
                        }
                    }
                    SeatCard(vm, state, POS_RIGHT, now, onGift = { giftTarget = it }, onReport = { reportTarget = it })
                    MyDiscardZone(vm, state, drag, smallW)
                }
            }

            // ---------------- Durum satırı ----------------
            StatusLine(vm, state, now)

            // ---------------- Istaka ----------------
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SideButtons(vm, state, Modifier.width(sideButtons))
                Spacer(Modifier.width(6.dp))
                Rack(vm, state, drag, tileW, onTap = ::onTileTap)
            }
        }

        // ---------------- Katmanlar ----------------
        ConnectionBanner(vm, Modifier.align(Alignment.TopCenter))
        ToastStack(vm, Modifier.align(Alignment.TopCenter).padding(top = 44.dp))
        GiftBurstView(vm, Modifier.align(Alignment.Center))
        DragOverlay(drag, state, tileW, smallW)
    }

    // ---------------- Diyaloglar ----------------
    state?.let { s ->
        actionTileId?.let { id ->
            val tile = vm.tile(id)
            if (tile == null) actionTileId = null
            else TileActionDialog(
                vm = vm, state = s, tile = tile,
                onDismiss = { actionTileId = null },
            )
        }
        s.me.sideDiscardDecision?.takeIf { it.role != "waiting" }?.let { decision ->
            SideDecisionDialog(decision, now, onAnswer = { vm.respondSideDecision(it) })
        }
        if (showSideConfirm) {
            SideTakeConfirmDialog(
                opened = s.me.opened,
                onConfirm = { showSideConfirm = false; vm.takeDiscard(sideConfirmSlot); sideConfirmSlot = null },
                onDismiss = { showSideConfirm = false; sideConfirmSlot = null },
            )
        }
        if (vm.showScore) ScoreDialog(s, onDismiss = { vm.showScore = false })
        if (vm.showReplay && !vm.showScore) {
            ReplayDialog(
                s, isHost = s.hostUserId == vm.myUserIdValue,
                onStay = { vm.showReplay = false },
                onLeave = { vm.showReplay = false; vm.leave { exit(null) } },
            )
        }
    }
    giftTarget?.let { target ->
        GiftDialog(vm, target.id, target.username, onDismiss = { giftTarget = null })
    }
    reportTarget?.let { target ->
        ReportDialog(target.username, onSubmit = { reason, details -> vm.report(target.id, reason, details) { reportTarget = null } }, onDismiss = { reportTarget = null })
    }
    if (chatOpen) {
        ChatSheet(vm, onDismiss = { chatOpen = false; vm.chatOpen = false })
    }
    if (confirmLeave) {
        LeaveDialog(
            playing = state?.phase == "playing",
            onConfirm = { confirmLeave = false; vm.leave { exit(null) } },
            onDismiss = { confirmLeave = false },
        )
    }
}

// =====================================================================================

@Composable
private fun FeltPattern() {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.06f), Color.Transparent), radius = 900f)),
    )
}

@Composable
fun RoundIcon(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Brand.Gold.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// ------------------------------------------------------------------ koltuk kartı

@Composable
private fun SeatCard(
    vm: GameViewModel,
    state: GameState?,
    position: Int,
    now: Long,
    compact: Boolean = false,
    onGift: (PlayerView) -> Unit,
    onReport: (PlayerView) -> Unit,
) {
    val seatNo = vm.seatForPosition(position)
    val player = vm.playerAt(position)
    val active = state?.phase == "playing" && state.currentSeat == seatNo && player != null
    val partner = state?.teamMode == "paired" && state.partnerSeat == seatNo
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(if (active) 10.dp else 2.dp, shape)
                .clip(shape)
                .background(if (active) Brush.linearGradient(listOf(Color(0xFF3B2A08), Color(0xFF1C2A14))) else Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.42f), Color.Black.copy(alpha = 0.28f))))
                .border(if (active) 2.dp else 1.dp, if (active) Brand.Gold else Color.White.copy(alpha = 0.08f), shape)
                .clickable(enabled = player != null || state?.canManageBots == true) { menu = true }
                .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (player == null) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.3f)).border(1.dp, Brand.Line, CircleShape), contentAlignment = Alignment.Center) {
                    Text("$seatNo", color = Brand.Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Boş koltuk", color = Brand.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    if (state?.canManageBots == true && state.botSlotsRemaining > 0) {
                        Text("+ Bot ekle", color = Brand.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { vm.addBot(seatNo) })
                    }
                }
            } else {
                val away = player.id in (state?.awayUserIds ?: emptyList())
                Box {
                    Avatar(player.username, player.avatarUrl, if (compact) 28.dp else 32.dp, ring = if (active) Brand.Gold else if (partner) Brand.Info else Brand.Gold.copy(alpha = 0.4f), isBot = player.isBot)
                    if (active && state?.turnDeadline != null) {
                        val left = ((state.turnDeadline - now) / 1000.0).coerceAtLeast(0.0)
                        Box(
                            Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(18.dp).clip(CircleShape).background(if (left <= 10) Brand.Danger else Brand.Gold),
                            contentAlignment = Alignment.Center,
                        ) { Text(ceil(left).toInt().toString(), color = Color(0xFF2A1A00), fontSize = 9.sp, fontWeight = FontWeight.Black) }
                    }
                }
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        player.username + if (partner) " · Eş" else "",
                        color = if (away) Brand.Muted else Brand.Cream,
                        fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${if (state?.isClassic == true) "Puan" else "Ceza"} ${player.points} · ${player.handCount} taş" + if (away) " · uzakta" else "",
                        color = Brand.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (state?.isClassic != true && (!compact || player.opened)) {
                        Text(
                            when {
                                !player.opened -> "Kapalı"
                                player.openMode == "pairs" -> "Açtı: ${player.openingPairCount} çift"
                                else -> "Açtı: ${player.openingScore} puan"
                            },
                            color = if (player.opened) Brand.Success else Brand.Muted.copy(alpha = 0.7f),
                            fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        )
                    }
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (player == null) {
                if (state?.canManageBots == true && state.botSlotsRemaining > 0) {
                    DropdownMenuItem(text = { Text("Bu koltuğa bot ekle") }, onClick = { menu = false; vm.addBot(seatNo) })
                }
            } else {
                if (!player.isBot && player.id != vm.myUserIdValue) {
                    DropdownMenuItem(text = { Text("🎁  İkram gönder") }, onClick = { menu = false; onGift(player) })
                    DropdownMenuItem(text = { Text("⚠️  Şikâyet et") }, onClick = { menu = false; onReport(player) })
                }
                if (player.isBot && state?.canManageBots == true) {
                    DropdownMenuItem(text = { Text("Botu masadan çıkar") }, onClick = { menu = false; vm.removeBot(seatNo) })
                }
                if (player.isBot && state?.canManageBots != true) {
                    DropdownMenuItem(text = { Text("${player.username} (bot)") }, onClick = { menu = false }, enabled = false)
                }
            }
        }
    }
}

@Composable
private fun MiniDiscard(tile: Tile, width: Dp, state: GameState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TileFace(tile, width, okey = state.okey)
    }
}

// ------------------------------------------------------------------ orta alan

@Composable
private fun CenterPile(vm: GameViewModel, state: GameState?, drag: DragState, tileW: Dp, onTakeSide: (Int?) -> Unit) {
    val canDraw = vm.canDrawDeck()
    val canTake = vm.canTakeDiscard()
    val canFinishDrop = vm.canDiscard() && drag.source is DragSource.Rack
    Column(
        Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.22f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            // Gösterge (bitirmek için taşı buraya bırakın)
            PileItem(label = "Gösterge", highlight = canFinishDrop && drag.hover == DropTarget.FinishZone) {
                Box(Modifier.onGloballyPositioned { drag.finishRect = drag.toLocal(it.boundsInRoot()) }) {
                    val ind = state?.indicator
                    if (ind != null) TileFace(ind, tileW, okey = null) else TileBack(tileW)
                    if (canFinishDrop) {
                        Box(Modifier.matchParentSizeCompat(tileW).border(2.dp, Brand.Gold, RoundedCornerShape(tileW * 0.14f)))
                    }
                }
            }
            // Kapalı deste
            PileItem(label = "Deste ${state?.deckCount ?: 0}", highlight = canDraw) {
                val dragging = drag.source == DragSource.Deck
                Box(
                    Modifier
                        .alpha(if (dragging) 0.5f else 1f)
                        .onGloballyPositioned { drag.deckRect = drag.toLocal(it.boundsInRoot()) }
                        .pointerInput(canDraw) {
                            if (!canDraw) return@pointerInput
                            detectDragGestures(
                                onDragStart = { o -> drag.start(DragSource.Deck, (drag.deckRect?.topLeft ?: Offset.Zero) + o) },
                                onDrag = { c, d -> c.consume(); drag.move(d) },
                                onDragEnd = { drag.end()?.let { (_, t) -> if (t is DropTarget.Slot) vm.drawDeck(t.index) } },
                                onDragCancel = { drag.cancel() },
                            )
                        }
                        .pointerInput(canDraw) { detectTapGestures(onTap = { if (canDraw) vm.drawDeck() }) },
                ) {
                    TileBack(tileW, label = (state?.deckCount ?: 0).toString())
                    if (canDraw) Box(Modifier.matchParentSizeCompat(tileW).border(2.dp, Brand.Gold, RoundedCornerShape(tileW * 0.14f)))
                }
            }
            // Yandan (son atılan)
            PileItem(label = "Yandan", highlight = canTake) {
                val last = state?.lastDiscard
                val dragging = drag.source == DragSource.Discard
                Box(
                    Modifier
                        .alpha(if (dragging) 0.5f else 1f)
                        .onGloballyPositioned { drag.sideRect = drag.toLocal(it.boundsInRoot()) }
                        .pointerInput(canTake) {
                            if (!canTake) return@pointerInput
                            detectDragGestures(
                                onDragStart = { o -> drag.start(DragSource.Discard, (drag.sideRect?.topLeft ?: Offset.Zero) + o) },
                                onDrag = { c, d -> c.consume(); drag.move(d) },
                                onDragEnd = { drag.end()?.let { (_, t) -> if (t is DropTarget.Slot) onTakeSide(t.index) } },
                                onDragCancel = { drag.cancel() },
                            )
                        }
                        .pointerInput(canTake) { detectTapGestures(onTap = { if (canTake) onTakeSide(null) }) },
                ) {
                    if (last != null) TileFace(last, tileW, okey = state?.okey) else TileSlot(tileW)
                    if (canTake) Box(Modifier.matchParentSizeCompat(tileW).border(2.dp, Brand.Gold, RoundedCornerShape(tileW * 0.14f)))
                }
            }
        }
        state?.okey?.let { ok ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Okey: ", color = Brand.Muted, fontSize = 11.sp)
                Text("${Brand.colorName(ok.color)} ${ok.value}", color = Brand.tileColor(ok.color).let { if (ok.color == "black") Brand.Cream else it }, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/** Taş boyutunda bir çerçeve (matchParentSize yalnız BoxScope içinde çalışır). */
private fun Modifier.matchParentSizeCompat(tileW: Dp): Modifier = this.size(tileW, tileW * TILE_RATIO)

@Composable
private fun PileItem(label: String, highlight: Boolean, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (highlight) Brand.GoldLight else Brand.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun MyDiscardZone(vm: GameViewModel, state: GameState?, drag: DragState, tileW: Dp) {
    val ready = vm.canDiscard()
    val hovering = drag.hover == DropTarget.DiscardZone
    val mine = state?.let { s -> s.players.firstOrNull { it.seatNo == s.me.seatNo }?.discardTop }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (hovering) Brand.Gold.copy(alpha = 0.35f) else if (ready) Brand.Gold.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.18f))
                .border(if (ready) 2.dp else 1.dp, if (ready) Brand.Gold else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .onGloballyPositioned { drag.discardRect = drag.toLocal(it.boundsInRoot()) }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (mine != null) TileFace(mine, tileW, okey = state?.okey, dimmed = ready)
            else TileSlot(tileW)
            if (ready) Text("AT ➜", color = Brand.GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
        }
        Text(if (ready) "Atmak için sürükle" else "Atılan", color = Brand.Muted, fontSize = 10.sp)
    }
}

@Composable
private fun WaitingPanel(vm: GameViewModel, state: GameState?) {
    Column(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.18f))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (state == null) {
            CircularProgressIndicator(color = Brand.Gold)
            Spacer(Modifier.height(10.dp))
            Text(vm.connText, color = Brand.Cream, textAlign = TextAlign.Center, fontSize = 13.sp)
            if (vm.connState == ConnState.Failed) {
                Spacer(Modifier.height(10.dp))
                GoldButton("Tekrar dene", onClick = { vm.retry() }, height = 40.dp)
            }
        } else {
            WaitingPanelBody(vm, state)
        }
    }
}

@Composable
private fun WaitingPanelBody(vm: GameViewModel, state: GameState) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val count = state.players.size
        val isHost = state.hostUserId == vm.myUserIdValue
        Text(if (state.phase == "game_end") "Maç tamamlandı" else "Oyuncular bekleniyor", color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        Text("$count/4 koltuk dolu", color = Brand.GoldLight, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        if (isHost) {
            GoldButton(
                if (state.phase == "game_end") "Yeni maç başlat" else "Oyunu Başlat",
                onClick = { vm.startGame() },
                enabled = count == 4,
                height = 42.dp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (count == 4) "Tüm koltuklar dolu." else if (state.canManageBots) "Boş koltuklara dokunup bot ekleyebilirsiniz." else "Dört koltuk dolunca başlatabilirsiniz.",
                color = Brand.Muted, fontSize = 11.sp, textAlign = TextAlign.Center,
            )
        } else {
            Text("Masa sahibinin oyunu başlatması bekleniyor.", color = Brand.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MeldArea(vm: GameViewModel, state: GameState, drag: DragState, miniW: Dp) {
    val selecting = vm.selected.isNotEmpty()
    val draggingTile = drag.source is DragSource.Rack
    val canLayoff = state.me.opened && vm.canOpen() && state.me.layoffRemainingThisTurn > 0
    val byOwner = state.tableMelds.groupBy { it.ownerUserId }
    val order = state.players.sortedBy { (it.seatNo - state.me.seatNo + 4) % 4 }.map { it.id }

    DisposableEffect(Unit) { onDispose { drag.meldRects.clear() } }

    Column(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.16f))
            .verticalScroll(rememberScrollState())
            .padding(6.dp),
    ) {
        if (state.tableMelds.isEmpty()) {
            Text(
                "Henüz açılan per yok. Açılış: en az ${vm.minimums().points} puan veya ${vm.minimums().pairs} çift.",
                color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(8.dp),
            )
        }
        val ids = state.tableMelds.map { it.id }.toSet()
        drag.meldRects.keys.retainAll(ids)
        for (ownerId in order + (byOwner.keys - order.toSet())) {
            val melds = byOwner[ownerId] ?: continue
            val owner = state.players.firstOrNull { it.id == ownerId }
            Text(
                "${owner?.username ?: melds.first().ownerUsername}${if (ownerId == vm.myUserIdValue) " (siz)" else ""} · ${melds.sumOf { it.score }}p",
                color = Brand.GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp, bottom = 2.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                melds.forEach { meld ->
                    MeldChip(
                        meld = meld, state = state, miniW = miniW,
                        droppable = canLayoff && meld.type != "pair" && (selecting || draggingTile),
                        hovered = drag.hover == DropTarget.Meld(meld.id),
                        onPositioned = { r -> drag.meldRects[meld.id] = r },
                        toLocal = drag::toLocal,
                        onClick = {
                            when {
                                selecting -> vm.layoff(meld.id)
                                canLayoff && meld.type != "pair" -> vm.toast("İşlemek için taşı bu pere sürükleyin ya da taşa dokunup “İşle” seçin.")
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MeldChip(
    meld: TableMeld,
    state: GameState,
    miniW: Dp,
    droppable: Boolean,
    hovered: Boolean,
    onPositioned: (androidx.compose.ui.geometry.Rect) -> Unit,
    toLocal: (androidx.compose.ui.geometry.Rect) -> androidx.compose.ui.geometry.Rect,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (hovered) Brand.Gold.copy(alpha = 0.35f) else if (droppable) Brand.Gold.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.25f))
            .border(if (droppable) 1.5.dp else 1.dp, if (droppable) Brand.Gold else Color.White.copy(alpha = 0.06f), shape)
            .onGloballyPositioned { onPositioned(toLocal(it.boundsInRoot())) }
            .clickable(onClick = onClick)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        meld.tiles.forEach { TileFace(it, miniW, okey = state.okey) }
    }
}

@Composable
private fun ClassicInfoPanel(vm: GameViewModel, state: GameState) {
    Column(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.16f))
            .padding(12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Klasik Okey", color = Brand.GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            "14 taşı per veya 7 çift olarak dizin, 15. taşı göstergenin üzerine bırakarak bitirin.",
            color = Brand.Cream, fontSize = 12.sp, textAlign = TextAlign.Center,
        )
        if (vm.canShowIndicator()) {
            Spacer(Modifier.height(10.dp))
            GoldButton("Göstergeyi Göster", onClick = { vm.showIndicator() }, height = 38.dp)
        }
        state.winner?.username?.let { name ->
            if (state.phase == "round_end" || state.phase == "game_end") {
                Spacer(Modifier.height(8.dp))
                Text("$name bitti", color = Brand.Success, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

// ------------------------------------------------------------------ durum satırı ve ıstaka

@Composable
private fun StatusLine(vm: GameViewModel, state: GameState?, now: Long) {
    val (perScore, perCount, pairCount) = vm.rackSummary()
    val minimums = vm.minimums()
    val info = when {
        state == null -> vm.connText
        state.phase == "waiting" -> "Oyuncular bekleniyor · ${state.players.size}/4"
        state.phase == "round_end" || state.phase == "game_end" -> when {
            state.winner?.mode == "draw" -> "Deste bitti; ceza hesaplandı"
            state.winner?.mode == "all_pairs_cancelled" -> "Herkes çift açtı; el iptal"
            state.winner?.username != null -> "${state.winner.username} bitti · x${state.winner.multiplier}"
            else -> if (state.phase == "game_end") "Maç tamamlandı" else "El tamamlandı"
        }
        vm.isMyTurn() && state.turnStage == "draw" && !state.me.drawnThisTurn -> "Sıra sizde: desteden veya yandan taş alın"
        vm.isMyTurn() && state.isClassic -> "Bir taşı ATma alanına sürükleyin; bitirmek için göstergeye bırakın"
        vm.isMyTurn() -> when {
            state.me.pairOnly -> "Çift modu: çift açın veya taş atın"
            state.me.mustUseDiscardTileId != null && state.me.opened -> "Yandan aldığınız taşı bir pere işleyin"
            state.me.opened -> "İşleyin, yeni grup açın veya taş atın"
            else -> "Açın veya bir taşı ATma alanına sürükleyin"
        }
        else -> "Sıra: ${state.players.firstOrNull { it.seatNo == state.currentSeat }?.username ?: "-"}"
    }
    val seconds = if (state != null && state.phase == "playing") state.turnDeadline?.let { ((it - now) / 1000.0).coerceAtLeast(0.0) } else null
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            info,
            color = if (vm.isMyTurn()) Brand.GoldLight else Brand.Cream,
            fontWeight = if (vm.isMyTurn()) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (seconds != null && vm.isMyTurn()) {
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (seconds <= 10) Brand.Danger else Brand.Gold).padding(horizontal = 8.dp, vertical = 1.dp),
            ) { Text("${ceil(seconds).toInt()} sn", color = Color(0xFF2A1A00), fontSize = 11.sp, fontWeight = FontWeight.Black) }
            Spacer(Modifier.width(8.dp))
        }
        if (state?.isClassic == true) {
            Text("Per $perScore ($perCount) · Çift $pairCount/7", color = if (pairCount >= 7) Brand.Success else Brand.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("  · Puanınız ${state.me.points}", color = Brand.Muted, fontSize = 11.sp, maxLines = 1)
        } else {
            val ready = perScore >= minimums.points || pairCount >= minimums.pairs
            Text(
                "Per $perScore ($perCount) · Çift $pairCount · Gerekli ${minimums.points}/${minimums.pairs}",
                color = if (ready && state?.me?.opened != true) Brand.Success else Brand.Muted,
                fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            )
            state?.let { Text("  · Cezanız ${it.me.points}", color = Brand.Muted, fontSize = 11.sp, maxLines = 1) }
        }
    }
}

@Composable
private fun SideButtons(vm: GameViewModel, state: GameState?, modifier: Modifier) {
    val pairOnly = state?.me?.pairOnly == true
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (vm.selected.isNotEmpty()) {
            RackButton("Seçim ${vm.selected.size}", accent = Brand.Info, enabled = true) { vm.clearSelection() }
            Text("Pere dokun", color = Brand.Muted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        } else {
            RackButton("Per", enabled = state != null && !pairOnly && (state.me.hand.isNotEmpty())) { vm.autoArrange("melds") }
            RackButton("Çift", enabled = state != null && state.me.hand.isNotEmpty()) { vm.autoArrange("pairs") }
        }
        if (state?.isClassic == true) {
            RackButton("Göster", gold = true, enabled = vm.canShowIndicator()) { vm.showIndicator() }
        } else {
            RackButton(
                when {
                    state?.me?.opened == true -> if (pairOnly) "Çift Aç" else "Yeni Grup"
                    pairOnly -> "Çift Aç"
                    else -> "Aç"
                },
                gold = true,
                enabled = vm.canOpen(),
            ) { vm.open() }
        }
        if (vm.equipment?.canChoose == true) {
            RackButton(if (vm.useOwnEquipment) "Istakam" else "Kurucu", accent = Brand.GoldLight, enabled = true) { vm.toggleOwnEquipment() }
        }
        if (state?.winner?.scores?.isNotEmpty() == true) {
            Box(
                Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.3f)).clickable { vm.showScore = true },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Leaderboard, null, tint = Brand.GoldLight, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ceza", color = Brand.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun RackButton(text: String, gold: Boolean = false, accent: Color = Brand.Cream, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(shape)
            .background(
                when {
                    gold && enabled -> Brand.goldBrush
                    enabled -> Brush.verticalGradient(listOf(Color(0xFF2C2A20), Color(0xFF17150F)))
                    else -> Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.3f), Color.Black.copy(alpha = 0.3f)))
                }
            )
            .border(1.dp, if (enabled) Brand.Gold.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.06f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = when {
                gold && enabled -> Color(0xFF2A1A00)
                enabled -> accent
                else -> Brand.Muted.copy(alpha = 0.5f)
            },
            fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1,
        )
    }
}

@Composable
private fun Rack(vm: GameViewModel, state: GameState?, drag: DragState, tileW: Dp, onTap: (Int) -> Unit) {
    val hand = state?.me?.hand.orEmpty()
    val byId = hand.associateBy { it.id }
    val gap = 2.dp
    // Market'ten alınan ıstaka (web'deki gibi masa kurucusununki veya seçilirse oyuncununki)
    val rackStyle = vm.equipStyle("okey_rack")
    Box(
        Modifier
            .shadow(8.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .equipSurface(rackStyle, RoundedCornerShape(14.dp))
            .border(1.5.dp, rackStyle.accentColor.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (col in 0 until Play101.COLUMNS) {
                        val slot = row * Play101.COLUMNS + col
                        val tileId = vm.layout.getOrNull(slot)
                        val tile = tileId?.let { byId[it] }
                        val hovered = drag.hover == DropTarget.Slot(slot)
                        TileSlot(
                            tileW,
                            modifier = Modifier.onGloballyPositioned { drag.slotRects[slot] = drag.toLocal(it.boundsInRoot()) },
                            highlight = hovered,
                        ) {
                            if (tile != null) {
                                val beingDragged = (drag.source as? DragSource.Rack)?.tileId == tile.id
                                TileFace(
                                    tile, tileW,
                                    okey = state?.okey,
                                    selected = tile.id in vm.selected,
                                    mustUse = state?.me?.mustUseDiscardTileId == tile.id,
                                    dimmed = beingDragged,
                                    modifier = Modifier
                                        .pointerInput(tile.id, slot) {
                                            detectDragGestures(
                                                onDragStart = { o -> drag.start(DragSource.Rack(tile.id, slot), (drag.slotRects[slot]?.topLeft ?: Offset.Zero) + o) },
                                                onDrag = { c, d -> c.consume(); drag.move(d) },
                                                onDragEnd = { drag.end()?.let { (s, t) -> dropRackTile(vm, s, t) } },
                                                onDragCancel = { drag.cancel() },
                                            )
                                        }
                                        .pointerInput(tile.id) { detectTapGestures(onTap = { onTap(tile.id) }) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun dropRackTile(vm: GameViewModel, source: DragSource, target: DropTarget?) {
    val tileId = (source as? DragSource.Rack)?.tileId ?: return
    when (target) {
        is DropTarget.Slot -> vm.moveTile(tileId, target.index)
        DropTarget.DiscardZone -> vm.discard(tileId)
        DropTarget.FinishZone -> vm.finish(tileId)
        is DropTarget.Meld -> vm.layoff(target.id, listOf(tileId))
        null -> Unit
    }
}

// ------------------------------------------------------------------ katmanlar

@Composable
private fun DragOverlay(drag: DragState, state: GameState?, tileW: Dp, smallW: Dp) {
    val src = drag.source ?: return
    val density = LocalDensity.current
    val width = tileW * 1.08f
    val tile: Tile? = when (src) {
        is DragSource.Rack -> state?.me?.hand?.firstOrNull { it.id == src.tileId }
        DragSource.Discard -> state?.lastDiscard
        DragSource.Deck -> null
    }
    val wPx = with(density) { width.toPx() }
    val hPx = wPx * TILE_RATIO
    Box(
        Modifier
            .zIndex(50f)
            .offset { IntOffset((drag.pointer.x - wPx / 2).toInt(), (drag.pointer.y - hPx * 0.75f).toInt()) }
            .shadow(14.dp, RoundedCornerShape(width * 0.14f)),
    ) {
        if (tile != null) TileFace(tile, width, okey = state?.okey) else TileBack(width)
    }
}

@Composable
fun ConnectionBanner(vm: BaseTableViewModel, modifier: Modifier) {
    AnimatedVisibility(
        visible = vm.connState != ConnState.Connected,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Row(
            Modifier
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(50))
                .background(if (vm.connState == ConnState.Failed) Brand.Danger else Color(0xFF6B4E0E))
                .clickable(enabled = vm.connState == ConnState.Failed) { vm.retry() }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (vm.connState != ConnState.Failed) {
                CircularProgressIndicator(Modifier.size(12.dp), color = Brand.GoldLight, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(vm.connText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ToastStack(vm: BaseTableViewModel, modifier: Modifier) {
    Column(modifier.widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        vm.toasts.forEach { t ->
            Text(
                t.text,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (t.error) Color(0xF0A1302A) else Color(0xEE14281F))
                    .border(1.dp, if (t.error) Brand.Danger else Brand.Gold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun GiftBurstView(vm: BaseTableViewModel, modifier: Modifier) {
    val burst = vm.giftBurst
    AnimatedVisibility(visible = burst != null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut(), modifier = modifier) {
        val b = burst ?: return@AnimatedVisibility
        Column(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.6f))
                .border(1.dp, Brand.Gold.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(b.icon, fontSize = 46.sp)
            Text(b.text, color = Brand.Cream, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

// ------------------------------------------------------------------ tam ekran / yatay

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun GameFullscreenEffect() {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val window = activity?.window
        val previous = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = previous
        }
    }
}
