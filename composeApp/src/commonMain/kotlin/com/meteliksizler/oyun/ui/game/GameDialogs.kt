package com.meteliksizler.oyun.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.meteliksizler.oyun.data.GameState
import com.meteliksizler.oyun.data.GiftItem
import com.meteliksizler.oyun.data.PlayerView
import com.meteliksizler.oyun.data.ScoreRow
import com.meteliksizler.oyun.data.SideDecision
import com.meteliksizler.oyun.data.Tile
import com.meteliksizler.oyun.game.BaseTableViewModel
import com.meteliksizler.oyun.game.GameViewModel
import com.meteliksizler.oyun.ui.components.CoinBadge
import com.meteliksizler.oyun.ui.components.GhostButton
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.TileFace
import com.meteliksizler.oyun.ui.components.formatCoin
import com.meteliksizler.oyun.ui.theme.Brand
import kotlin.math.ceil

private val dialogColor = Brand.Surface

@Composable
fun TileActionDialog(vm: GameViewModel, state: GameState, tile: Tile, onDismiss: () -> Unit) {
    val loose = vm.isLoose(tile.id)
    val canLayoff = state.me.opened && vm.canOpen() && state.me.layoffRemainingThisTurn > 0 && state.tableMelds.any { it.type != "pair" }
    val pairOnly = state.me.pairOnly
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogColor,
        title = null,
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TileFace(tile, 54.dp, okey = state.okey)
                Spacer(Modifier.height(12.dp))
                Text(
                    if (state.isClassic) "Taşı atabilir ya da kalan 14 taş per veya 7 çift oluyorsa bu taşla bitirebilirsiniz."
                    else if (loose) {
                        if (state.me.opened) "Taşı atabilir, yeni grup açabilir, pere işleyebilir ya da el uygunsa bitirebilirsiniz."
                        else "Taşı atabilir, ıstakadaki per/çiftleri açabilir ya da el uygunsa bitirebilirsiniz."
                    } else "Bu taş dizili bir grubun parçası. Açma veya bitirme için atacağınız taşı grubundan ayırıp boşta bırakın.",
                    color = Brand.Cream, fontSize = 14.sp, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                if (vm.canShowIndicator101(tile)) {
                    GoldButton("Gösterge Yap", onClick = { onDismiss(); vm.showIndicator101(tile) }, modifier = Modifier.fillMaxWidth(), height = 46.dp)
                    Text(
                        "Gösterdiğiniz taş bu el çiftlerde joker olur: herhangi bir taşın yanına koyarak çift yapabilirsiniz.",
                        color = Brand.Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
                    )
                }
                if (vm.canDiscard()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("At", onClick = { onDismiss(); vm.discard(tile.id) }, modifier = Modifier.weight(1f), height = 46.dp, color = Brand.Danger)
                    if (loose && !state.isClassic) {
                        GhostButton(
                            if (state.me.opened) (if (pairOnly) "Çift Aç" else "Yeni Grup") else if (pairOnly) "Çift Aç" else "Aç",
                            onClick = { onDismiss(); vm.open() },
                            modifier = Modifier.weight(1f), height = 46.dp, color = Brand.Success,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (vm.canDiscard()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canLayoff) {
                        GhostButton("İşle", onClick = {
                            onDismiss()
                            vm.toggleSelect(tile.id)
                            vm.toast("Taş seçildi. Masadaki uygun pere dokunun (en fazla ${state.me.layoffRemainingThisTurn} taş).")
                        }, modifier = Modifier.weight(1f), height = 46.dp, color = Brand.Info)
                    }
                    if (loose || state.isClassic) {
                        GoldButton("Bitir", onClick = { onDismiss(); vm.finish(tile.id) }, modifier = Modifier.weight(1f), height = 46.dp)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç", color = Brand.Muted) } },
    )
}

@Composable
fun SideTakeConfirmDialog(opened: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogColor,
        title = { Text("Yandan taşı al?", fontWeight = FontWeight.ExtraBold) },
        text = {
            Text(
                if (opened)
                    "Aldığınız taşı bu sırada masadaki uygun bir pere işlemeniz gerekir. Rakip daha önce çifte gideceğini bildirdiyse taşı alamazsınız."
                else
                    "Bu tur per veya çift açabilirsiniz. Açmadan taş atarsanız bu el boyunca çifte gidiyor sayılırsınız; çift açamadan el biterse 202 ceza yazılır. Rakip çifte gittiyse sizden de çift onayı istenir.",
                color = Brand.Cream,
            )
        },
        confirmButton = { GoldButton("Al", onClick = onConfirm, height = 42.dp) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Alma", color = Brand.Muted) } },
    )
}

@Composable
fun SideDecisionDialog(decision: SideDecision, now: Long, onAnswer: (Boolean) -> Unit) {
    val left = ((decision.expiresAt - now) / 1000.0).coerceAtLeast(0.0)
    var sent by remember(decision.requestId) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = dialogColor,
        title = { Text(decision.title, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                Text(decision.message, color = Brand.Cream)
                Spacer(Modifier.height(8.dp))
                Text("Yanıt süresi: ${ceil(left).toInt()} sn", color = Brand.GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        },
        confirmButton = { GoldButton(decision.approveLabel, onClick = { sent = true; onAnswer(true) }, enabled = !sent, height = 42.dp) },
        dismissButton = { TextButton(enabled = !sent, onClick = { sent = true; onAnswer(false) }) { Text(decision.rejectLabel, color = Brand.Cream) } },
    )
}

@Composable
fun ScoreDialog(state: GameState, onDismiss: () -> Unit) {
    val winner = state.winner ?: return
    val labels = buildList {
        if (winner.okeyDiscard) add("okeyle")
        if (winner.mode == "pairs") add("çiftten")
        if (winner.eldenFinish) add("elden")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogColor,
        title = {
            Column {
                Text("El sonu ceza hesabı", fontWeight = FontWeight.ExtraBold)
                Text(
                    when (winner.mode) {
                        "draw" -> "Deste bitti"
                        "all_pairs_cancelled" -> winner.message.ifBlank { "Dört oyuncu da çift açtığı için el iptal edildi." }
                        else -> "${winner.username ?: "Oyuncu"} bitti · katsayı x${winner.multiplier}" + if (labels.isNotEmpty()) " · ${labels.joinToString(", ")}" else ""
                    },
                    color = Brand.Muted, fontSize = 13.sp,
                )
            }
        },
        text = {
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                winner.scores.forEach { ScoreRowCard(it, winner.userId, winner.multiplier) }
                if (winner.matchEnded && winner.matchWinner != null) {
                    Text("🏆 Maç birincisi: ${winner.matchWinner.username} (${winner.matchWinner.points} ceza)", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = { GoldButton("Tamam", onClick = onDismiss, height = 42.dp) },
    )
}

@Composable
private fun ScoreRowCard(score: ScoreRow, winnerId: Int?, multiplier: Int) {
    val isWinner = score.userId == winnerId
    val delta = score.teamDelta ?: score.delta
    val parts = buildList {
        when {
            isWinner -> add("Bitiş: -101 × ${score.finishMultiplier} = ${score.delta}")
            score.partnerProtected -> add("Eşi bitirdi: ceza 0")
            score.opened == false -> add("El açmadı: 202")
            score.handValue != null -> add("Elde kalan: ${score.handValue}")
        }
        if (!isWinner && score.pairPenaltyMultiplier > 1) add("Çift: ×2")
        if (!isWinner && score.okeyCount > 0) add("Okey: ${score.okeyCount}×101")
        if (!isWinner && score.finishMultiplier > 1) add("Katsayı ×${score.finishMultiplier}")
        if (score.roundPenalty > 0) add("Anlık ceza +${score.roundPenalty}")
        if (isEmpty()) add("Değişim: ${score.delta}")
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isWinner) Brand.Gold.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.2f))
            .border(1.dp, if (isWinner) Brand.Gold else Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(score.username + if (isWinner) " · Kazanan" else "", color = Brand.Cream, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "${if (delta > 0) "+" else ""}$delta",
                color = if (delta <= 0) Brand.Success else Brand.Danger,
                fontWeight = FontWeight.Black, fontSize = 16.sp,
            )
        }
        Text(parts.joinToString(" · "), color = Brand.Muted, fontSize = 12.sp)
        score.total?.let { Text("Yeni toplam: $it", color = Brand.Cream.copy(alpha = 0.8f), fontSize = 12.sp) }
    }
}

@Composable
fun ReplayDialog(state: GameState, isHost: Boolean, onStay: () -> Unit, onLeave: () -> Unit) {
    val mw = state.winner?.matchWinner
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = dialogColor,
        title = { Text("Tüm eller tamamlandı", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                Text(if (mw != null) "🏆 Maç birincisi: ${mw.username} · ${mw.points} ceza" else "${state.roundLimit} el tamamlandı.", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Tekrar oynamak ister misiniz?", color = Brand.Cream)
                Text(
                    if (isHost) "Masada kalırsanız yeni maçı siz başlatabilirsiniz." else "Masada kalırsanız masa sahibinin yeni maçı başlatmasını beklersiniz.",
                    color = Brand.Muted, fontSize = 13.sp,
                )
            }
        },
        confirmButton = { GoldButton("Masada kal", onClick = onStay, height = 42.dp) },
        dismissButton = { TextButton(onClick = onLeave) { Text("Masadan çık", color = Brand.Danger) } },
    )
}

@Composable
fun LeaveDialog(playing: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogColor,
        title = { Text("Masadan çıkılsın mı?", fontWeight = FontWeight.ExtraBold) },
        text = {
            Text(
                if (playing) "Oyun devam ediyor. Masa açık kaldığı sürece geri döndüğünüzde aynı koltuk ve puanla devam edebilirsiniz."
                else "Lobiye dönülecek.",
                color = Brand.Cream,
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Çık", color = Brand.Danger, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Masada kal") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiftDialog(vm: BaseTableViewModel, targetId: Int, targetName: String, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf<GiftItem?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogColor,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$targetName için ikram", fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                CoinBadge(vm.wallet)
            }
        },
        text = {
            if (vm.giftItems.isEmpty()) {
                Text("Aktif ikram ürünü bulunmuyor.", color = Brand.Muted)
            } else {
                Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        vm.giftItems.forEach { item ->
                            val isSel = selected?.id == item.id
                            val affordable = vm.wallet >= item.price
                            Column(
                                Modifier
                                    .width(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel) Brand.Gold.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.2f))
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) Brand.Gold else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                    .clickable(enabled = affordable) { selected = item }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(item.icon, fontSize = 28.sp)
                                Text(item.name, color = if (affordable) Brand.Cream else Brand.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                                Text("${formatCoin(item.price)} 🪙", color = Brand.GoldLight, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            GoldButton(
                "Gönder",
                enabled = selected != null && !busy,
                loading = busy,
                height = 42.dp,
                onClick = { selected?.let { item -> busy = true; vm.sendGift(targetId, item, failed = { busy = false }) { busy = false; onDismiss() } } },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

private val reportReasons = listOf(
    "harassment" to "Hakaret / taciz",
    "spam" to "Spam",
    "cheating" to "Hile şüphesi",
    "inappropriate" to "Uygunsuz içerik",
    "threat" to "Tehdit",
    "other" to "Diğer",
)

@Composable
fun ReportDialog(targetName: String, onSubmit: (String, String) -> Unit, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf("harassment") }
    var details by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogColor,
        title = { Text("$targetName kullanıcısını şikâyet et", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                reportReasons.forEach { (key, label) ->
                    Row(Modifier.fillMaxWidth().clickable { reason = key }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == key, onClick = { reason = key }, colors = RadioButtonDefaults.colors(selectedColor = Brand.Gold))
                        Text(label, color = Brand.Cream)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(500) },
                    label = { Text("Açıklama") },
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Gold, cursorColor = Brand.Gold, focusedLabelColor = Brand.Gold),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSubmit(reason, details) }) { Text("Gönder", color = Brand.Danger, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSheet(vm: BaseTableViewModel, onDismiss: () -> Unit) {
    val app = com.meteliksizler.oyun.LocalApp.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(vm.chat.size) { if (vm.chat.isNotEmpty()) listState.animateScrollToItem(vm.chat.size - 1) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Brand.Surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp)) {
            Text("Masa sohbeti", color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                // Engellenen oyuncuların yazıları anında gizlenir.
                items(vm.chat.filter { it.system || it.userId !in app.blockedIds }) { m ->
                    val mine = m.userId == vm.myUserIdValue
                    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        m.system -> Brand.Gold.copy(alpha = 0.14f)
                                        mine -> Brand.Felt
                                        else -> Brand.Surface3
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            if (!mine) Text(m.username, color = Brand.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(m.message, color = Brand.Cream, fontSize = 14.sp)
                        }
                    }
                }
            }
            if (vm.chat.isEmpty()) Text("Henüz mesaj yok. İlk mesajı sen yaz.", color = Brand.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(300) },
                    placeholder = { Text("Mesaj yazın") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { vm.sendChat(text); text = "" }),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Gold, cursorColor = Brand.Gold),
                )
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = { vm.sendChat(text); text = "" }, enabled = text.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "Gönder", tint = if (text.isNotBlank()) Brand.Gold else Brand.Muted, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}


/**
 * Masadaki oyunculara yiyecek-içecek ısmarlama düğmesi (🎁). Dokununca kime ısmarlanacağı seçilir,
 * ardından ürün listesi (GiftDialog) açılır. Kendiniz ve botlar listede yer almaz.
 */
@Composable
fun GiftPickerButton(
    players: List<Pair<Int, String>>,
    myUserId: Int,
    onPick: (Int, String) -> Unit,
    compact: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    val others = players.filter { it.first != myUserId && it.first > 0 }
    Box {
        if (compact) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .border(1.dp, Brand.Gold.copy(alpha = 0.35f), androidx.compose.foundation.shape.CircleShape)
                    .clickable { if (others.size == 1) onPick(others[0].first, others[0].second) else open = true },
                contentAlignment = Alignment.Center,
            ) { Text("🎁", fontSize = 16.sp) }
        } else {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.35f))
                    .border(1.dp, Brand.Gold.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .clickable { if (others.size == 1) onPick(others[0].first, others[0].second) else open = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) { Text("🎁 Ismarla", color = Brand.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (others.isEmpty()) {
                androidx.compose.material3.DropdownMenuItem(text = { Text("Masada ısmarlanacak oyuncu yok") }, onClick = { open = false }, enabled = false)
            }
            others.forEach { (id, name) ->
                androidx.compose.material3.DropdownMenuItem(text = { Text("🎁  $name") }, onClick = { open = false; onPick(id, name) })
            }
        }
    }
}


/** Masaya girişte: masa sahibinin mi, kendi ekipmanının mı kullanılacağı (web'deki onay penceresi). */
@Composable
fun EquipmentChoiceDialog(vm: BaseTableViewModel) {
    if (!vm.askEquipmentChoice) return
    AlertDialog(
        onDismissRequest = { vm.chooseEquipment(false) },
        containerColor = dialogColor,
        title = { Text("Ekipman seçimi", fontWeight = FontWeight.ExtraBold) },
        text = { Text("Masa sahibinin seçtiği tahta, taş, ıstaka veya kart desenini mi, yoksa kendi satın aldığınız deseni mi kullanmak istersiniz? Sonradan üst çubuktaki 🏠/🎨 düğmesiyle değiştirebilirsiniz.", color = Brand.Cream) },
        confirmButton = { GoldButton("Kendi desenim", onClick = { vm.chooseEquipment(true) }, height = 42.dp) },
        dismissButton = { TextButton(onClick = { vm.chooseEquipment(false) }) { Text("Masa sahibininki", color = Brand.Muted) } },
    )
}
