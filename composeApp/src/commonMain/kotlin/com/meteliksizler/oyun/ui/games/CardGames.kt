package com.meteliksizler.oyun.ui.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.data.EquipStyle
import com.meteliksizler.oyun.data.mapObjects
import com.meteliksizler.oyun.data.optStr
import com.meteliksizler.oyun.data.toIntList
import com.meteliksizler.oyun.game.BoardCommon
import com.meteliksizler.oyun.game.BoardViewModel
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.accentColor
import com.meteliksizler.oyun.ui.components.drawCardBack
import com.meteliksizler.oyun.ui.components.equipSurface
import com.meteliksizler.oyun.ui.components.primaryColor
import com.meteliksizler.oyun.ui.components.secondaryColor
import com.meteliksizler.oyun.ui.theme.Brand
import com.meteliksizler.oyun.json.JSONObject

const val CARD_RATIO = 1.42f

data class PlayingCard(val id: Int, val suit: String, val label: String) {
    val red: Boolean get() = suit == "hearts" || suit == "diamonds"
    val symbol: String get() = suitSymbol(suit)

    companion object {
        fun parse(o: JSONObject?): PlayingCard? {
            if (o == null || !o.has("id")) return null
            val label = o.optStr("label").ifBlank {
                when (val r = o.optStr("rank")) { "11" -> "J"; "12" -> "Q"; "13" -> "K"; "14" -> "A"; else -> r }
            }
            return PlayingCard(o.optInt("id"), o.optStr("suit"), label)
        }
    }
}

fun suitSymbol(suit: String) = when (suit) { "clubs" -> "♣"; "diamonds" -> "♦"; "hearts" -> "♥"; "spades" -> "♠"; else -> "?" }
fun suitName(suit: String) = when (suit) { "clubs" -> "Sinek"; "diamonds" -> "Karo"; "hearts" -> "Kupa"; "spades" -> "Maça"; else -> suit }
/** Kart görünümü: BoardScaffold oyuna göre (pisti_card / batak_card) sağlar. */
val LocalCardStyle = androidx.compose.runtime.compositionLocalOf { EquipStyle.default("pisti_card") }

private val CardRed = Color(0xFFC62828)
private val CardBlack = Color(0xFF1B1B1B)

@Composable
fun CardFace(card: PlayingCard, width: Dp, modifier: Modifier = Modifier, enabled: Boolean = true, highlight: Boolean = false, style: EquipStyle = LocalCardStyle.current) {
    val density = LocalDensity.current
    val corner = width * 0.09f
    val color = if (card.red) CardRed else CardBlack
    Box(
        modifier
            .size(width, width * CARD_RATIO)
            .alpha(if (enabled) 1f else 0.55f)
            .shadow(if (highlight) 8.dp else 3.dp, RoundedCornerShape(corner))
            .clip(RoundedCornerShape(corner))
            .background(Brush.verticalGradient(listOf(style.primaryColor, lerp(style.primaryColor, Color(0xFFE9E1CC), 0.35f))))
            .border(if (highlight) 2.5.dp else 1.dp, if (highlight) Brand.Gold else lerp(style.accentColor, Color(0xFFD5CBB2), 0.4f), RoundedCornerShape(corner)),
    ) {
        val small = with(density) { (width * 0.24f).toSp() }
        Column(Modifier.align(Alignment.TopStart).padding(start = width * 0.07f, top = width * 0.04f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(card.label, color = color, fontWeight = FontWeight.Black, fontSize = small, lineHeight = small)
            Text(card.symbol, color = color, fontSize = small, lineHeight = small)
        }
        Text(
            card.symbol,
            color = color,
            fontSize = with(density) { (width * 0.5f).toSp() },
            modifier = Modifier.align(Alignment.Center).offset(y = width * 0.08f),
        )
    }
}

@Composable
fun CardBack(width: Dp, modifier: Modifier = Modifier, label: String? = null, style: EquipStyle = LocalCardStyle.current) {
    val corner = width * 0.09f
    Box(
        modifier
            .size(width, width * CARD_RATIO)
            .shadow(3.dp, RoundedCornerShape(corner))
            .clip(RoundedCornerShape(corner))
            .drawBehind { drawCardBack(style) },
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) Text(
            label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp,
            modifier = Modifier.background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** Eldeki kartlar: dar ekranda üst üste biner. */
@Composable
fun HandRow(cards: List<PlayingCard>, maxCardW: Dp, legal: (PlayingCard) -> Boolean, onPlay: (PlayingCard) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val n = cards.size.coerceAtLeast(1)
        val cardW = min(maxCardW, maxWidth / 4)
        val step = if (cardW * n <= maxWidth) cardW + 4.dp else (maxWidth - cardW) / (n - 1).coerceAtLeast(1)
        val total = step * (n - 1) + cardW
        Box(Modifier.width(total).height(cardW * CARD_RATIO + 12.dp)) {
            cards.forEachIndexed { i, card ->
                val ok = legal(card)
                CardFace(
                    card, cardW,
                    enabled = ok,
                    highlight = ok,
                    modifier = Modifier
                        .offset(x = step * i, y = if (ok) 0.dp else 12.dp)
                        .clickable(enabled = ok) { onPlay(card) },
                )
            }
        }
    }
}

// ============================================================================ PİŞTİ

@Composable
fun PistiScreen(vm: BoardViewModel, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalCardStyle provides vm.equipStyle("pisti_card")) { PistiScreenBody(vm, onExit, onLogout) }
}

@Composable
private fun PistiScreenBody(vm: BoardViewModel, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    BoardScaffold(
        vm, onExit, onLogout,
        extraInfo = { "Hedef ${vm.raw?.optInt("targetScore", 101) ?: 101}" },
        playerExtra = { p, _ -> "${p.raw.optInt("capturedCount")} kart · ${p.raw.optInt("pistiCount")} pişti" },
    ) { c, _ ->
        val raw = vm.raw ?: return@BoardScaffold
        val hand = raw.optJSONObject("me")?.optJSONArray("hand").mapObjects { PlayingCard.parse(it) }.filterNotNull()
        val top = PlayingCard.parse(raw.optJSONObject("centerTop"))
        val count = raw.optInt("centerCount")
        val opponent = c.opponent
        val myTurn = c.phase == "playing" && c.myTurn && !vm.busy
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val cardW = min(maxHeight * 0.30f / CARD_RATIO * 1f, 92.dp)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                // Rakip eli
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(opponent?.raw?.optInt("handCount") ?: 0) { CardBack(cardW * 0.6f) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CardBack(cardW * 0.8f, label = raw.optInt("deckCount").toString())
                        Text("Deste", color = Brand.Muted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(28.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            if (count > 1) CardBack(cardW, Modifier.offset(x = (-6).dp, y = (-4).dp))
                            if (top != null) CardFace(top, cardW) else Box(Modifier.size(cardW, cardW * CARD_RATIO).clip(RoundedCornerShape(8.dp)).border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp)))
                        }
                        Text("Yerde $count kart", color = Brand.Muted, fontSize = 11.sp)
                    }
                }
                TurnBanner(
                    when {
                        c.phase != "playing" -> "El tamamlandı"
                        c.myTurn -> "Sıra sizde: bir kart oynayın"
                        else -> "Sıra: ${c.player(c.currentSeat)?.username ?: "-"}"
                    },
                    c.myTurn,
                )
                HandRow(hand, cardW, legal = { myTurn }) { card -> vm.play("play_pisti_card", JSONObject().put("cardId", card.id)) }
            }
        }
    }
}

// ============================================================================ BATAK

private fun relPos(seat: Int, mySeat: Int) = (seat - mySeat + 4) % 4

@Composable
fun BatakScreen(vm: BoardViewModel, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalCardStyle provides vm.equipStyle("batak_card")) { BatakScreenBody(vm, onExit, onLogout) }
}

@Composable
private fun BatakScreenBody(vm: BoardViewModel, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    BoardScaffold(
        vm, onExit, onLogout,
        extraInfo = { _ ->
            val b = vm.raw?.optJSONObject("batak")
            listOfNotNull(
                b?.optStr("trump")?.takeIf { it.isNotBlank() }?.let { "Koz ${suitSymbol(it)} ${suitName(it)}" },
                b?.optInt("highestBid")?.takeIf { it > 0 }?.let { "İhale $it" },
            ).joinToString(" · ").ifBlank { null }
        },
        playerExtra = { p, c ->
            val b = vm.raw?.optJSONObject("batak")
            val bid = b?.optJSONObject("bidsByUser")?.opt(p.id.toString())
            val tricks = b?.optJSONObject("tricksByUser")?.optInt(p.id.toString()) ?: 0
            val passed = p.raw.optBoolean("passed")
            listOfNotNull(
                if (c.phase == "bidding" && passed) "pas" else bid?.takeIf { it != JSONObject.NULL }?.let { "teklif $it" },
                if (c.phase == "playing" || c.phase == "round_end") "$tricks el" else null,
                if (p.raw.optBoolean("isBidder")) "★" else null,
            ).joinToString(" · ").ifBlank { null }
        },
    ) { c, _ ->
        val raw = vm.raw ?: return@BoardScaffold
        val b = raw.optJSONObject("batak") ?: JSONObject()
        val hand = raw.optJSONObject("me")?.optJSONArray("hand").mapObjects { PlayingCard.parse(it) }.filterNotNull()
        val legal = b.optJSONArray("legalCardIds").toIntList().toSet()
        val trickArr = b.optJSONArray("trick")
        val shown = if (trickArr != null && trickArr.length() > 0) trickArr else b.optJSONObject("lastCompletedTrick")?.optJSONArray("cards")
        val trick = shown.mapObjects { it.optInt("seatNo") to PlayingCard.parse(it.optJSONObject("card")) }
        val highestBid = b.optInt("highestBid")
        val iAmBidder = b.optInt("highestBidderUserId") == c.meId

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val cardW = min(maxHeight * 0.24f / CARD_RATIO * 1.4f, 70.dp)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                // Masa ortası: 4 yönlü el
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    val tw = cardW * 0.85f
                    Box(Modifier.size(tw * 4.2f, tw * CARD_RATIO * 2.4f)) {
                        trick.forEach { (seat, card) ->
                            if (card == null) return@forEach
                            val align = when (relPos(seat, c.meSeat)) {
                                0 -> Alignment.BottomCenter
                                1 -> Alignment.CenterEnd
                                2 -> Alignment.TopCenter
                                else -> Alignment.CenterStart
                            }
                            CardFace(card, tw, Modifier.align(align))
                        }
                    }
                    // Diğer oyuncuların kart sayıları
                    listOf(1, 2, 3).forEach { pos ->
                        val seat = ((c.meSeat - 1 + pos) % 4) + 1
                        val p = c.player(seat) ?: return@forEach
                        val align = when (pos) { 1 -> Alignment.CenterEnd; 2 -> Alignment.TopCenter; else -> Alignment.CenterStart }
                        Column(Modifier.align(align).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            CardBack(cardW * 0.45f, label = p.raw.optInt("handCount").toString())
                            Text(p.username, color = if (c.currentSeat == seat && c.isActivePhase) Brand.GoldLight else Brand.Muted, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
                // İhale / koz / sıra
                when {
                    c.phase == "bidding" && c.myTurn -> BidBar(highestBid, vm.busy,
                        onBid = { vm.play("bid_batak", JSONObject().put("bid", it)) },
                        onPass = { vm.play("bid_batak", JSONObject().put("pass", true)) })
                    c.phase == "choose_trump" && iAmBidder -> TrumpBar(vm.busy) { vm.play("choose_batak_trump", JSONObject().put("suit", it)) }
                    else -> TurnBanner(
                        when (c.phase) {
                            "bidding" -> "İhale: ${c.player(c.currentSeat)?.username ?: "-"} düşünüyor" + if (highestBid > 0) " · en yüksek $highestBid" else ""
                            "choose_trump" -> "İhaleci kozu seçiyor"
                            "playing" -> if (c.myTurn) "Sıra sizde: parlayan kartlardan birini oynayın" else "Sıra: ${c.player(c.currentSeat)?.username ?: "-"}"
                            else -> "El tamamlandı"
                        },
                        c.myTurn,
                    )
                }
                Spacer(Modifier.height(4.dp))
                HandRow(hand, cardW, legal = { c.phase == "playing" && c.myTurn && !vm.busy && it.id in legal }) { card ->
                    vm.play("play_batak_card", JSONObject().put("cardId", card.id))
                }
            }
        }
    }
}

@Composable
private fun BidBar(highestBid: Int, busy: Boolean, onBid: (Int) -> Unit, onPass: () -> Unit) {
    val minBid = maxOf(5, highestBid + 1)
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.4f)).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Teklif:", color = Brand.GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        (minBid..13).forEach { v ->
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Brand.goldBrush).clickable(enabled = !busy) { onBid(v) },
                contentAlignment = Alignment.Center,
            ) { Text("$v", color = Color(0xFF2A1A00), fontWeight = FontWeight.Black) }
        }
        GoldButton("Pas", onClick = onPass, enabled = !busy, height = 34.dp)
    }
}

@Composable
private fun TrumpBar(busy: Boolean, onChoose: (String) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.4f)).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Kozu seçin:", color = Brand.GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        listOf("spades", "hearts", "diamonds", "clubs").forEach { suit ->
            val red = suit == "hearts" || suit == "diamonds"
            Box(
                Modifier.size(52.dp, 40.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).clickable(enabled = !busy) { onChoose(suit) },
                contentAlignment = Alignment.Center,
            ) { Text("${suitSymbol(suit)} ${suitName(suit)}", color = if (red) CardRed else CardBlack, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
        }
    }
}

// ============================================================================ MANGALA

@Composable
fun MangalaScreen(vm: BoardViewModel, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    BoardScaffold(
        vm, onExit, onLogout,
        background = Brush.verticalGradient(listOf(Color(0xFF3A2414), Color(0xFF1C110A))),
        playerExtra = { p, _ -> "hazne ${p.raw.optInt("store")}" },
    ) { c, _ ->
        val raw = vm.raw ?: return@BoardScaffold
        val m = raw.optJSONObject("mangala") ?: JSONObject()
        val pits = m.optJSONObject("pits") ?: JSONObject()
        val stores = m.optJSONObject("stores") ?: JSONObject()
        val mySeat = c.meSeat
        val rival = if (mySeat == 1) 2 else 1
        val own = pits.optJSONArray(mySeat.toString()).toIntList().ifEmpty { List(6) { 4 } }
        val opp = pits.optJSONArray(rival.toString()).toIntList().ifEmpty { List(6) { 4 } }
        val legal = m.optJSONArray("legalPits").toIntList().toSet()
        val myTurn = c.phase == "playing" && c.myTurn && !vm.busy

        // Market: mangala tahtası (gövde / kuyular / taşlar)
        val ms = vm.equipStyle("mangala_board")
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val pit = min((maxWidth - 40.dp) / 8.6f, (maxHeight - 70.dp) / 2.4f)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(pit * 0.6f))
                        .equipSurface(ms, RoundedCornerShape(pit * 0.6f), 0.8f)
                        .border(2.dp, ms.accentColor.copy(alpha = 0.6f), RoundedCornerShape(pit * 0.6f))
                        .padding(pit * 0.15f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MangalaStore(stores.optInt(rival.toString()), pit, c.player(rival)?.username ?: "Rakip", ms)
                    Column(verticalArrangement = Arrangement.spacedBy(pit * 0.18f), modifier = Modifier.padding(horizontal = pit * 0.15f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(pit * 0.12f)) {
                            listOf(5, 4, 3, 2, 1, 0).forEach { i -> MangalaPit(opp.getOrElse(i) { 0 }, pit, false, ms) {} }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(pit * 0.12f)) {
                            (0..5).forEach { i ->
                                val ok = myTurn && i in legal
                                MangalaPit(own.getOrElse(i) { 0 }, pit, ok, ms) { vm.play("play_mangala_pit", JSONObject().put("pitIndex", i)) }
                            }
                        }
                    }
                    MangalaStore(stores.optInt(mySeat.toString()), pit, "Siz", ms)
                }
                Spacer(Modifier.height(10.dp))
                TurnBanner(
                    when {
                        c.phase != "playing" -> "Set tamamlandı"
                        c.myTurn -> "Sıra sizde: alttaki parlayan kuyulardan birini seçin"
                        else -> "Sıra: ${c.player(c.currentSeat)?.username ?: "-"}"
                    },
                    c.myTurn,
                )
            }
        }
    }
}

private val stoneColors = listOf(Color(0xFFE85D75), Color(0xFF4FA3E0), Color(0xFF3FBF83), Color(0xFFF2B33D), Color(0xFFB47AE8), Color(0xFFF0F0F0))

@Composable
private fun MangalaPit(count: Int, size: Dp, legal: Boolean, ms: EquipStyle, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(50))
            .background(Brush.radialGradient(listOf(lerp(ms.secondaryColor, Color.Black, 0.25f), ms.secondaryColor)))
            .border(if (legal) 3.dp else 1.dp, if (legal) Brand.Gold else Color.Black.copy(alpha = 0.3f), RoundedCornerShape(50))
            .clickable(enabled = legal, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        StoneCluster(count, size)
        Text(
            "$count",
            color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.22f).sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp),
        )
    }
}

@Composable
private fun MangalaStore(count: Int, pit: Dp, name: String, ms: EquipStyle) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(pit * 1.05f, pit * 2.2f)
                .clip(RoundedCornerShape(50))
                .background(Brush.verticalGradient(listOf(lerp(ms.secondaryColor, Color.Black, 0.25f), ms.secondaryColor)))
                .border(1.dp, Color.Black.copy(alpha = 0.3f), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            StoneCluster(minOf(count, 24), pit)
            Text("$count", color = Brand.GoldLight, fontWeight = FontWeight.Black, fontSize = (pit.value * 0.3f).sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
        }
        Text(name, color = Brand.Cream, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun StoneCluster(count: Int, size: Dp) {
    val stoneAccent = com.meteliksizler.oyun.ui.components.LocalEquip.current("mangala_board").accentColor
    val visible = minOf(count, 12)
    val stone = size * 0.17f
    Box(Modifier.size(size * 0.7f)) {
        for (i in 0 until visible) {
            val angle = i * 2.4
            val r = 0.12 + 0.05 * i
            val x = (kotlin.math.cos(angle) * r).toFloat()
            val y = (kotlin.math.sin(angle) * r).toFloat()
            Box(
                Modifier
                    .align(Alignment.Center)
                    .offset(x = size * x, y = size * y - size * 0.06f)
                    .size(stone)
                    .shadow(1.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(lerp(stoneAccent, stoneColors[i % stoneColors.size], 0.3f)),
            )
        }
    }
}

