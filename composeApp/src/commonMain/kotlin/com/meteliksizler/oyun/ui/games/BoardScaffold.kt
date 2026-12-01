package com.meteliksizler.oyun.ui.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.game.BoardCommon
import com.meteliksizler.oyun.game.BoardPlayer
import com.meteliksizler.oyun.game.BoardViewModel
import com.meteliksizler.oyun.ui.components.Avatar
import com.meteliksizler.oyun.ui.components.CoinBadge
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.game.ChatSheet
import com.meteliksizler.oyun.ui.game.ConnectionBanner
import com.meteliksizler.oyun.platform.GameFullscreenEffect
import com.meteliksizler.oyun.ui.game.GiftBurstView
import com.meteliksizler.oyun.ui.game.GiftDialog
import com.meteliksizler.oyun.ui.game.LeaveDialog
import com.meteliksizler.oyun.ui.game.ReportDialog
import com.meteliksizler.oyun.ui.game.RoundIcon
import com.meteliksizler.oyun.ui.game.ToastStack
import com.meteliksizler.oyun.ui.theme.Brand
import kotlinx.coroutines.delay
import kotlin.math.ceil
import com.meteliksizler.oyun.LocalApp
import com.meteliksizler.oyun.platform.currentTimeMillis
import com.meteliksizler.oyun.platform.PlatformBackHandler

fun gameTitle(code: String): String = when (code) {
    "okey101" -> "101 Okey"
    "classic" -> "Klasik Okey"
    "pisti" -> "Pişti"
    "pool8" -> "8 Top Bilardo"
    "chess" -> "Satranç"
    "tavla" -> "Tavla"
    "batak" -> "İhaleli Batak"
    "mangala" -> "Mangala"
    else -> "Oyun"
}

/**
 * Kart ve tahta oyunları için ortak masa: üst çubuk (çıkış, başlık, tur, coin, sohbet),
 * oyuncu çipleri, bekleme/başlatma paneli, sonuç ve tekrar oyna diyalogları.
 * [content] oyunun kendi alanını çizer; [extraInfo] başlık altına ek satır yazar.
 */
@Composable
fun BoardScaffold(
    vm: BoardViewModel,
    onExit: (String?) -> Unit,
    onLogout: (String) -> Unit,
    background: Brush = Brand.feltBrush,
    extraInfo: (BoardCommon) -> String? = { null },
    playerExtra: (BoardPlayer, BoardCommon) -> String? = { _, _ -> null },
    /** Avatarın altına çizilecek küçük rozet (ör. bilardoda düz/parçalı top). */
    avatarBadge: @Composable (BoardPlayer) -> Unit = {},
    content: @Composable BoxScope.(BoardCommon, Long) -> Unit,
) {
    val app = LocalApp.current
    GameFullscreenEffect()
    val haptic = LocalHapticFeedback.current
    var now by remember { mutableLongStateOf(currentTimeMillis()) }
    var confirmLeave by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }
    var giftTarget by remember { mutableStateOf<BoardPlayer?>(null) }
    var reportTarget by remember { mutableStateOf<BoardPlayer?>(null) }
    var exited by remember { mutableStateOf(false) }
    val exit: (String?) -> Unit = { msg -> if (!exited) { exited = true; onExit(msg) } }

    LaunchedEffect(Unit) { while (true) { now = currentTimeMillis(); delay(500) } }
    LaunchedEffect(vm.turnPulse) { if (vm.turnPulse > 0) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    LaunchedEffect(vm.exitMessage) { vm.exitMessage?.let { exit(it) } }
    LaunchedEffect(vm.logoutMessage) { vm.logoutMessage?.let { app.logout(); onLogout(it) } }
    PlatformBackHandler { confirmLeave = true }

    val c = vm.common

    androidx.compose.runtime.CompositionLocalProvider(com.meteliksizler.oyun.ui.components.LocalEquip provides vm::equipStyle) {
    Box(Modifier.fillMaxSize().background(background)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 8.dp, vertical = 6.dp)) {
            // Üst çubuk
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(onClick = { confirmLeave = true }) { Icon(Icons.Rounded.Close, "Masadan çık", tint = Brand.Cream) }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.widthIn(max = 200.dp)) {
                    Text(
                        "#${vm.tableId} · ${gameTitle(c?.gameType ?: "")}",
                        color = Brand.Cream, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        c?.let { listOfNotNull("El ${maxOf(it.matchRoundNo, it.roundNo, 0)}/${it.roundLimit}", extraInfo(it)).joinToString(" · ") } ?: vm.connText,
                        color = Brand.GoldLight, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    c?.let { common ->
                        val seats = (1..common.requiredPlayers).toList()
                        seats.forEach { seat ->
                            PlayerChip(vm, common, seat, now, playerExtra, avatarBadge, onGift = { giftTarget = it }, onReport = { reportTarget = it })
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                com.meteliksizler.oyun.ui.components.EquipToggle(vm)
                Spacer(Modifier.width(6.dp))
                com.meteliksizler.oyun.ui.game.GiftPickerButton(
                    players = c?.players.orEmpty().filter { !it.isBot }.map { it.id to it.username },
                    myUserId = c?.meId ?: 0,
                    onPick = { id, _ -> giftTarget = c?.players?.firstOrNull { it.id == id } },
                )
                Spacer(Modifier.width(6.dp))
                CoinBadge(vm.wallet)
                Spacer(Modifier.width(6.dp))
                BadgedBox(badge = { if (vm.unread > 0) Badge(containerColor = Brand.Danger) { Text(if (vm.unread > 99) "99+" else vm.unread.toString()) } }) {
                    RoundIcon(onClick = { chatOpen = true; vm.chatOpen = true }) { Icon(Icons.AutoMirrored.Rounded.Chat, "Sohbet", tint = Brand.Cream) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when {
                    c == null -> LoadingPanel(vm)
                    c.phase == "waiting" -> WaitingBoardPanel(vm, c)
                    else -> content(c, now)
                }
                if (c != null && c.phase == "game_end" && !vm.showReplay && !vm.showResult) {
                    if (c.isHost) {
                        GoldButton("Yeni maç başlat", onClick = { vm.start() }, height = 42.dp, enabled = c.players.size >= c.requiredPlayers, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
                    }
                }
            }
        }

        ConnectionBanner(vm, Modifier.align(Alignment.TopCenter))
        ToastStack(vm, Modifier.align(Alignment.TopCenter).padding(top = 50.dp))
        GiftBurstView(vm, Modifier.align(Alignment.Center))
    }
    }

    if (c != null && vm.showResult) {
        ResultDialog(vm, c, onDismiss = { vm.showResult = false })
    }
    if (c != null && vm.showReplay && !vm.showResult) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            containerColor = Brand.Surface,
            title = { Text("Maç tamamlandı", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column {
                    vm.matchWinnerText()?.let { Text("🏆 Maç birincisi: $it", color = Brand.GoldLight, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (c.isHost) "Masada kalırsanız yeni maçı siz başlatabilirsiniz." else "Masada kalırsanız masa sahibinin yeni maçı başlatmasını beklersiniz.",
                        color = Brand.Cream,
                    )
                }
            },
            confirmButton = { GoldButton("Masada kal", onClick = { vm.showReplay = false }, height = 42.dp) },
            dismissButton = { TextButton(onClick = { vm.showReplay = false; vm.leave { exit(null) } }) { Text("Masadan çık", color = Brand.Danger) } },
        )
    }
    giftTarget?.let { t -> GiftDialog(vm, t.id, t.username, onDismiss = { giftTarget = null }) }
    com.meteliksizler.oyun.ui.game.EquipmentChoiceDialog(vm)
    reportTarget?.let { t ->
        ReportDialog(t.username, onSubmit = { reason, details -> vm.report(t.id, reason, details) { reportTarget = null } }, onDismiss = { reportTarget = null })
    }
    if (chatOpen) ChatSheet(vm, onDismiss = { chatOpen = false; vm.chatOpen = false })
    if (confirmLeave) {
        LeaveDialog(
            playing = c?.isActivePhase == true,
            onConfirm = { confirmLeave = false; vm.leave { exit(null) } },
            onDismiss = { confirmLeave = false },
        )
    }
}

@Composable
private fun PlayerChip(
    vm: BoardViewModel,
    c: BoardCommon,
    seat: Int,
    now: Long,
    playerExtra: (BoardPlayer, BoardCommon) -> String?,
    avatarBadge: @Composable (BoardPlayer) -> Unit,
    onGift: (BoardPlayer) -> Unit,
    onReport: (BoardPlayer) -> Unit,
) {
    val p = c.player(seat)
    val active = p != null && c.isActivePhase && c.currentSeat == seat
    val mine = p?.id == c.meId
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Box {
        Row(
            Modifier
                .shadow(if (active) 8.dp else 0.dp, shape)
                .clip(shape)
                .background(if (active) Color(0xFF3B2A08) else Color.Black.copy(alpha = 0.35f))
                .border(if (active) 2.dp else 1.dp, if (active) Brand.Gold else if (mine) Brand.Info.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.08f), shape)
                .clickable(enabled = p != null || c.canManageBots) { menu = true }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (p == null) {
                Text("$seat · Boş", color = Brand.Muted, fontSize = 11.sp)
                if (c.canManageBots && c.botSlotsRemaining > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text("+ Bot", color = Brand.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { vm.addBot(seat) })
                }
            } else {
                Box {
                    Avatar(p.username, p.avatarUrl, 26.dp, ring = if (active) Brand.Gold else Brand.Gold.copy(alpha = 0.4f), isBot = p.isBot)
                    if (active && c.turnDeadline != null) {
                        val left = ((c.turnDeadline - now) / 1000.0).coerceAtLeast(0.0)
                        Box(
                            Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(16.dp).clip(CircleShape).background(if (left <= 10) Brand.Danger else Brand.Gold),
                            contentAlignment = Alignment.Center,
                        ) { Text(ceil(left).toInt().toString(), color = Color(0xFF2A1A00), fontSize = 8.sp, fontWeight = FontWeight.Black) }
                    }
                    Box(Modifier.align(Alignment.BottomStart).offset((-4).dp, 5.dp)) { avatarBadge(p) }
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        if (mine) "${p.username} (siz)" else p.username,
                        color = if (p.id in c.awayUserIds) Brand.Muted else Brand.Cream,
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 110.dp),
                    )
                    Text(
                        listOfNotNull("${p.pointsText} p", playerExtra(p, c)).joinToString(" · "),
                        color = Brand.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 130.dp),
                    )
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (p == null) {
                if (c.canManageBots && c.botSlotsRemaining > 0) DropdownMenuItem(text = { Text("Bu koltuğa bot ekle") }, onClick = { menu = false; vm.addBot(seat) })
            } else {
                if (!p.isBot && !mine) {
                    DropdownMenuItem(text = { Text("🎁  İkram gönder") }, onClick = { menu = false; onGift(p) })
                    DropdownMenuItem(text = { Text("⚠️  Şikâyet et") }, onClick = { menu = false; onReport(p) })
                }
                if (p.isBot && c.canManageBots) DropdownMenuItem(text = { Text("Botu masadan çıkar") }, onClick = { menu = false; vm.removeBot(seat) })
                if (mine || (p.isBot && !c.canManageBots)) DropdownMenuItem(text = { Text(p.username) }, onClick = { menu = false }, enabled = false)
            }
        }
    }
}

@Composable
private fun BoxScope.LoadingPanel(vm: BoardViewModel) {
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Brand.Gold)
        Spacer(Modifier.height(10.dp))
        Text(vm.connText, color = Brand.Cream, fontSize = 13.sp, textAlign = TextAlign.Center)
        if (vm.connState == com.meteliksizler.oyun.game.ConnState.Failed) {
            Spacer(Modifier.height(10.dp))
            GoldButton("Tekrar dene", onClick = { vm.retry() }, height = 40.dp)
        }
    }
}

@Composable
private fun BoxScope.WaitingBoardPanel(vm: BoardViewModel, c: BoardCommon) {
    Column(
        Modifier
            .align(Alignment.Center)
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.3f))
            .border(1.dp, Brand.Line, RoundedCornerShape(20.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(gameTitle(c.gameType), color = Brand.GoldLight, fontWeight = FontWeight.Black, fontSize = 20.sp)
        Spacer(Modifier.height(4.dp))
        Text("Oyuncular bekleniyor · ${c.players.size}/${c.requiredPlayers}", color = Brand.Cream, fontSize = 14.sp)
        Spacer(Modifier.height(14.dp))
        if (c.isHost) {
            GoldButton("Oyunu Başlat", onClick = { vm.start() }, enabled = c.players.size >= c.requiredPlayers, height = 44.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                if (c.players.size >= c.requiredPlayers) "Tüm koltuklar dolu." else if (c.canManageBots) "Üstteki boş koltuğa dokunup bot ekleyebilirsiniz." else "Koltuklar dolunca başlatabilirsiniz.",
                color = Brand.Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
            )
        } else {
            Text("Masa sahibinin oyunu başlatması bekleniyor.", color = Brand.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ResultDialog(vm: BoardViewModel, c: BoardCommon, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Brand.Surface,
        title = { Text(if (c.phase == "game_end") "Maç sonucu" else "El sonucu", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.winnerText()?.let { Text(it, color = Brand.GoldLight, fontWeight = FontWeight.Bold) }
                c.players.sortedByDescending { it.points }.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.2f)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(p.username + if (p.id == c.meId) " (siz)" else "", color = Brand.Cream, modifier = Modifier.weight(1f))
                        Text("${p.pointsText} puan", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
                    }
                }
                vm.matchWinnerText()?.takeIf { c.winner?.optBoolean("matchEnded") == true }?.let {
                    Text("🏆 Maç birincisi: $it", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = { GoldButton("Tamam", onClick = onDismiss, height = 42.dp) },
    )
}

/** Masanın ortasındaki bilgi şeridi. */
@Composable
fun TurnBanner(text: String, myTurn: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        color = if (myTurn) Color(0xFF2A1A00) else Brand.Cream,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (myTurn) Brand.goldBrush else Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.35f))))
            .padding(horizontal = 14.dp, vertical = 5.dp),
    )
}
