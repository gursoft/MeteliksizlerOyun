package com.meteliksizler.oyun.ui.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.data.EquipStyle
import com.meteliksizler.oyun.data.mapObjects
import com.meteliksizler.oyun.data.optStr
import com.meteliksizler.oyun.data.toIntList
import com.meteliksizler.oyun.game.BoardViewModel
import com.meteliksizler.oyun.game.PoolAnimation
import com.meteliksizler.oyun.ui.components.GhostButton
import com.meteliksizler.oyun.ui.components.accentColor
import com.meteliksizler.oyun.ui.components.drawChecker
import com.meteliksizler.oyun.ui.components.drawCue
import com.meteliksizler.oyun.ui.components.drawPattern
import com.meteliksizler.oyun.ui.components.equipSurface
import com.meteliksizler.oyun.ui.components.primaryColor
import com.meteliksizler.oyun.ui.components.secondaryColor
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.theme.Brand
import com.meteliksizler.oyun.json.JSONObject
import kotlin.math.hypot
import com.meteliksizler.oyun.platform.currentTimeMillis

// ============================================================================ SATRANÇ

private const val FILES = "abcdefgh"
private val pieceGlyph = mapOf("k" to "♚", "q" to "♛", "r" to "♜", "b" to "♝", "n" to "♞", "p" to "♟")
private val pieceName = mapOf("q" to "Vezir", "r" to "Kale", "b" to "Fil", "n" to "At")

@Composable
fun ChessScreen(vm: BoardViewModel, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    var selected by remember { mutableStateOf<String?>(null) }
    var promotionChoice by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmResign by remember { mutableStateOf(false) }

    BoardScaffold(
        vm, onExit, onLogout,
        background = Brush.verticalGradient(listOf(Color(0xFF1D2B26), Color(0xFF0B1410))),
        playerExtra = { p, _ -> if (p.raw.optStr("color") == "w") "Beyaz" else "Siyah" },
    ) { c, _ ->
        val raw = vm.raw ?: return@BoardScaffold
        val chess = raw.optJSONObject("chess") ?: JSONObject()
        val board = chess.optJSONObject("board") ?: JSONObject()
        val myColor = raw.optJSONObject("me")?.optStr("color", "w") ?: "w"
        val legal = chess.optJSONObject("legalMovesByFrom") ?: JSONObject()
        val last = chess.optJSONObject("lastMove")
        val myTurn = c.phase == "playing" && chess.optStr("turn", "w") == myColor && !vm.busy
        val targets: Map<String, List<String>> = selected?.let { from ->
            legal.optJSONArray(from).mapObjects { it.optStr("to") to it.optStr("promotion") }.groupBy({ it.first }, { it.second })
        } ?: emptyMap()

        fun move(from: String, to: String, promotion: String?) {
            selected = null
            val payload = JSONObject().put("from", from).put("to", to)
            if (!promotion.isNullOrBlank()) payload.put("promotion", promotion)
            vm.play("move_chess", payload)
        }

        // Market: satranç tahtası (açık/koyu kare + çerçeve) ve taşlar (beyaz/siyah + kontur)
        val boardStyle = vm.equipStyle("chess_board")
        val pieceStyle = vm.equipStyle("chess_piece")
        val lightSq = boardStyle.primaryColor
        val darkSq = boardStyle.secondaryColor
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.fillMaxHeight().weight(1f), contentAlignment = Alignment.Center) {
                val side = min(maxWidth, maxHeight)
                val cell = (side - 8.dp) / 8
                Column(
                    Modifier.size(side).clip(RoundedCornerShape(10.dp)).background(boardStyle.accentColor)
                        .border(2.dp, lerp(boardStyle.accentColor, Color.Black, 0.3f), RoundedCornerShape(10.dp)).padding(4.dp),
                ) {
                    for (row in 0 until 8) {
                        Row {
                            for (col in 0 until 8) {
                                val file = if (myColor == "w") col else 7 - col
                                val rank = if (myColor == "w") 8 - row else row + 1
                                val sq = "${FILES[file]}$rank"
                                val piece = board.optJSONObject(sq)
                                val dark = (file + rank) % 2 == 0
                                val isSel = selected == sq
                                val isTarget = sq in targets
                                val isLast = last != null && (last.optStr("from") == sq || last.optStr("to") == sq)
                                Box(
                                    Modifier
                                        .size(cell)
                                        .background(
                                            when {
                                                isSel -> Color(0xFFE2B84A)
                                                isLast -> lerp(if (dark) darkSq else lightSq, Color(0xFFE8D84A), 0.45f)
                                                dark -> darkSq
                                                else -> lightSq
                                            }
                                        )
                                        .drawBehind { drawPattern(boardStyle, 0.45f) }
                                        .clickable(enabled = myTurn) {
                                            when {
                                                isTarget -> {
                                                    val promos = targets[sq].orEmpty().filter { it.isNotBlank() }
                                                    if (promos.size > 1) promotionChoice = selected!! to sq
                                                    else move(selected!!, sq, promos.firstOrNull())
                                                }
                                                legal.has(sq) -> selected = if (selected == sq) null else sq
                                                else -> selected = null
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (piece != null) {
                                        val white = piece.optStr("color") == "w"
                                        Text(
                                            (pieceGlyph[piece.optStr("type")] ?: "?") + "︎",
                                            fontSize = (cell.value * 0.72f).sp,
                                            color = if (white) pieceStyle.primaryColor else pieceStyle.secondaryColor,
                                            style = androidx.compose.ui.text.TextStyle(
                                                shadow = androidx.compose.ui.graphics.Shadow(
                                                    color = pieceStyle.accentColor.copy(alpha = 0.9f),
                                                    blurRadius = 3f,
                                                ),
                                            ),
                                        )
                                    }
                                    if (isTarget) {
                                        Box(
                                            Modifier
                                                .size(if (piece != null) cell * 0.92f else cell * 0.28f)
                                                .clip(CircleShape)
                                                .then(
                                                    if (piece != null) Modifier.border(3.dp, Brand.Gold.copy(alpha = 0.85f), CircleShape)
                                                    else Modifier.background(Brand.Gold.copy(alpha = 0.75f))
                                                ),
                                        )
                                    }
                                    if (col == 0) Text("$rank", fontSize = 8.sp, color = if (dark) lightSq else darkSq, modifier = Modifier.align(Alignment.TopStart).padding(2.dp))
                                    if (row == 7) Text("${FILES[file]}", fontSize = 8.sp, color = if (dark) lightSq else darkSq, modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.width(200.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TurnBanner(
                    when {
                        c.phase != "playing" -> "Oyun tamamlandı"
                        myTurn -> if (chess.optBoolean("check")) "ŞAH! Sıra sizde" else "Sıra sizde"
                        else -> "Rakip düşünüyor"
                    },
                    myTurn,
                )
                Text("Siz: ${if (myColor == "w") "Beyaz" else "Siyah"} · Hamle ${chess.optInt("moveNo", 1)}", color = Brand.Muted, fontSize = 12.sp)
                val captured = chess.optJSONObject("captured")
                listOf("w", "b").forEach { color ->
                    val list = captured?.optJSONArray(color).mapObjects { it.optStr("type") }
                    if (list.isNotEmpty()) {
                        Text(
                            "${if (color == "w") "Beyaz" else "Siyah"} aldı: " + list.joinToString(" ") { (pieceGlyph[it] ?: "") + "︎" },
                            color = Brand.Cream, fontSize = 13.sp, textAlign = TextAlign.Center,
                        )
                    }
                }
                if (c.phase == "playing") GhostButton("Pes et", onClick = { confirmResign = true }, color = Brand.Danger, height = 40.dp)
            }
        }

        promotionChoice?.let { (from, to) ->
            AlertDialog(
                onDismissRequest = { promotionChoice = null },
                containerColor = Brand.Surface,
                title = { Text("Piyon terfisi") },
                text = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("q", "r", "b", "n").forEach { p ->
                            Column(
                                Modifier.clip(RoundedCornerShape(12.dp)).background(Brand.Surface2).clickable { promotionChoice = null; move(from, to, p) }.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text((pieceGlyph[p] ?: "") + "︎", fontSize = 30.sp, color = Brand.Cream)
                                Text(pieceName[p] ?: p, fontSize = 11.sp, color = Brand.Muted)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { promotionChoice = null }) { Text("Vazgeç") } },
            )
        }
        if (confirmResign) {
            AlertDialog(
                onDismissRequest = { confirmResign = false },
                containerColor = Brand.Surface,
                title = { Text("Pes etmek istiyor musunuz?") },
                text = { Text("Bu oyunu rakibiniz kazanır.") },
                confirmButton = { TextButton(onClick = { confirmResign = false; vm.play("resign_chess") }) { Text("Pes et", color = Brand.Danger) } },
                dismissButton = { TextButton(onClick = { confirmResign = false }) { Text("Vazgeç") } },
            )
        }
    }
}

// ============================================================================ TAVLA

@Composable
fun TavlaScreen(vm: BoardViewModel, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    var source by remember { mutableStateOf<String?>(null) }
    var confirmResign by remember { mutableStateOf(false) }

    BoardScaffold(
        vm, onExit, onLogout,
        background = Brush.verticalGradient(listOf(Color(0xFF2A1C12), Color(0xFF120B06))),
        playerExtra = { p, _ -> "${if (p.raw.optStr("color") == "w") "Beyaz" else "Siyah"} · pip ${p.raw.optInt("pip")} · toplanan ${p.raw.optInt("off")}" },
    ) { c, _ ->
        val raw = vm.raw ?: return@BoardScaffold
        val g = raw.optJSONObject("backgammon") ?: JSONObject()
        val myColor = raw.optJSONObject("me")?.optStr("color", "w") ?: "w"
        val points = g.optJSONArray("points").mapObjects { it.optStr("owner") to it.optInt("count") }
        val bar = g.optJSONObject("bar") ?: JSONObject()
        val off = g.optJSONObject("off") ?: JSONObject()
        val legal = g.optJSONArray("legalMoves").mapObjects { m ->
            Triple(m.opt("from").toString(), m.opt("to").toString(), m.optInt("die"))
        }
        val rolled = g.optBoolean("rolled")
        val myTurn = c.phase == "playing" && c.myTurn && !vm.busy
        val targets = legal.filter { it.first == source }.map { it.second }.toSet()
        val sources = legal.map { it.first }.toSet()
        val dice = g.optJSONArray("dice").toIntList()
        val remaining = g.optJSONArray("remainingDice").toIntList()

        val top = if (myColor == "b") (0..11).toList() else (12..23).toList()
        val bottom = if (myColor == "b") (23 downTo 12).toList() else (11 downTo 0).toList()

        fun tap(key: String) {
            if (!myTurn || !rolled) return
            when {
                source != null && key in targets -> {
                    val from = source!!
                    source = null
                    val payload = JSONObject()
                    payload.put("from", from.toIntOrNull() ?: from)
                    payload.put("to", key.toIntOrNull() ?: key)
                    vm.play("move_tavla", payload)
                }
                key in sources -> source = if (source == key) null else key
                else -> source = null
            }
        }

        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                val boardW = min(maxWidth, maxHeight * 1.45f)
                val pw = (boardW - 40.dp) / 13
                val ph = (boardW / 1.45f - 16.dp) / 2
                // Market: tavla tahtası (zemin / koyu üçgen / açık üçgen) ve pullar (açık / koyu / halka)
                val boardStyle = vm.equipStyle("backgammon_board")
                val checkerStyle = vm.equipStyle("backgammon_checker")
                Column(
                    Modifier
                        .size(boardW, boardW / 1.45f)
                        .clip(RoundedCornerShape(12.dp))
                        .equipSurface(boardStyle, RoundedCornerShape(12.dp), 0.7f)
                        .border(3.dp, lerp(boardStyle.secondaryColor, Color.Black, 0.35f), RoundedCornerShape(12.dp))
                        .padding(8.dp),
                ) {
                    TavlaRow(top, points, true, pw, ph, source, targets, sources, myTurn && rolled, bar, myColor, boardStyle, checkerStyle, ::tap)
                    TavlaRow(bottom, points, false, pw, ph, source, targets, sources, myTurn && rolled, bar, myColor, boardStyle, checkerStyle, ::tap)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.width(190.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TurnBanner(
                    when {
                        c.phase != "playing" -> "Oyun tamamlandı"
                        myTurn && !rolled -> "Sıra sizde: zar atın"
                        myTurn && legal.isEmpty() -> "Oynanacak hamle yok"
                        myTurn -> "Pul seçin, sonra hedefe dokunun"
                        else -> "Rakip oynuyor"
                    },
                    myTurn,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dice.forEachIndexed { i, d -> Die(d, used = remaining.size <= i && dice.size == 2 && remaining.isNotEmpty()) }
                }
                if (myTurn && !rolled) GoldButton("🎲 Zar at", onClick = { vm.play("roll_tavla") }, height = 44.dp)
                val canBearOff = source != null && "off" in targets
                GhostButton(
                    "Topla (${off.optInt(myColor)}/15)",
                    onClick = { tap("off") },
                    enabled = canBearOff,
                    height = 40.dp,
                    color = Brand.Success,
                )
                Text("Kırık: siz ${bar.optInt(myColor)} · rakip ${bar.optInt(if (myColor == "w") "b" else "w")}", color = Brand.Muted, fontSize = 12.sp)
                if (c.phase == "playing") GhostButton("Pes et", onClick = { confirmResign = true }, color = Brand.Danger, height = 38.dp)
            }
        }

        if (confirmResign) {
            AlertDialog(
                onDismissRequest = { confirmResign = false },
                containerColor = Brand.Surface,
                title = { Text("Pes etmek istiyor musunuz?") },
                text = { Text("Bu oyunu rakibiniz kazanır.") },
                confirmButton = { TextButton(onClick = { confirmResign = false; vm.play("resign_tavla") }) { Text("Pes et", color = Brand.Danger) } },
                dismissButton = { TextButton(onClick = { confirmResign = false }) { Text("Vazgeç") } },
            )
        }
    }
}

@Composable
private fun TavlaRow(
    indexes: List<Int>,
    points: List<Pair<String, Int>>,
    isTop: Boolean,
    pw: Dp,
    ph: Dp,
    source: String?,
    targets: Set<String>,
    sources: Set<String>,
    interactive: Boolean,
    bar: JSONObject,
    myColor: String,
    boardStyle: EquipStyle,
    checkerStyle: EquipStyle,
    onTap: (String) -> Unit,
) {
    Row(Modifier.height(ph), verticalAlignment = if (isTop) Alignment.Top else Alignment.Bottom) {
        indexes.forEachIndexed { i, idx ->
            if (i == 6) {
                // Orta çubuk (kırık pullar)
                val barColor = if (isTop) (if (myColor == "w") "b" else "w") else myColor
                val count = bar.optInt(barColor)
                val key = "bar"
                Box(
                    Modifier
                        .size(pw, ph)
                        .background(lerp(boardStyle.secondaryColor, Color.Black, 0.35f))
                        .then(if (!isTop && interactive && key in sources) Modifier.clickable { onTap(key) } else Modifier),
                    contentAlignment = if (isTop) Alignment.TopCenter else Alignment.BottomCenter,
                ) {
                    if (count > 0) Checker(barColor, pw * 0.85f, count, highlight = !isTop && source == key, style = checkerStyle)
                }
            }
            val (owner, count) = points.getOrElse(idx) { "" to 0 }
            val key = idx.toString()
            val isTarget = key in targets
            val isSource = key in sources
            Box(
                Modifier
                    .size(pw, ph)
                    .clickable(enabled = interactive && (isTarget || isSource)) { onTap(key) },
                contentAlignment = if (isTop) Alignment.TopCenter else Alignment.BottomCenter,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val path = Path().apply {
                        if (isTop) { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height * 0.9f) }
                        else { moveTo(0f, size.height); lineTo(size.width, size.height); lineTo(size.width / 2, size.height * 0.1f) }
                        close()
                    }
                    drawPath(path, if ((idx % 2) == 0) boardStyle.accentColor else boardStyle.secondaryColor)
                    if (isTarget) drawPath(path, Brand.Gold.copy(alpha = 0.55f))
                }
                if (count > 0 && owner.isNotBlank()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val visible = minOf(count, 5)
                        repeat(visible) { n ->
                            val label = if (n == visible - 1 && count > 5) count else 0
                            Checker(owner, pw * 0.85f, label, highlight = source == key && n == visible - 1, style = checkerStyle)
                        }
                    }
                }
                Text(
                    "${idx + 1}", fontSize = 7.sp, color = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.align(if (isTop) Alignment.BottomCenter else Alignment.TopCenter),
                )
            }
        }
    }
}

@Composable
private fun Checker(color: String, size: Dp, label: Int, highlight: Boolean, style: EquipStyle) {
    val fill = if (color == "w") style.primaryColor else style.secondaryColor
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { drawChecker(fill, style.accentColor, center, this.size.minDimension / 2 * 0.94f) }
        if (highlight) Box(Modifier.fillMaxSize().border(3.dp, Brand.Gold, CircleShape))
        if (label > 1) Text("$label", fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Black, color = if (fill.luminance() > 0.5f) Color.Black else Color.White)
    }
}

@Composable
private fun Die(value: Int, used: Boolean) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(if (used) Color(0xFF8C8C8C) else Color.White).border(1.dp, Color.Black.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) { Text("$value", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color(0xFF1A1A1A)) }
}

// ============================================================================ 8 TOP BİLARDO

private const val POOL_W = 1000f
private const val POOL_H = 500f
private const val BALL_R = 13f

private data class PoolBall(val number: Int, val x: Float, val y: Float, val pocketed: Boolean)

private fun ballColor(n: Int): Color = when (n) {
    0 -> Color.White
    1, 9 -> Color(0xFFF5D320); 2, 10 -> Color(0xFF2764C7); 3, 11 -> Color(0xFFD93931)
    4, 12 -> Color(0xFF7A3CA0); 5, 13 -> Color(0xFFEF7D20); 6, 14 -> Color(0xFF2F964E)
    7, 15 -> Color(0xFF7F1E24); 8 -> Color(0xFF111111)
    else -> Color.Gray
}

@Composable
fun Pool8Screen(vm: BoardViewModel, onExit: (String?) -> Unit, onLogout: (String) -> Unit) {
    var aim by remember { mutableStateOf(Offset(1f, 0f)) }
    var power by remember { mutableFloatStateOf(0.55f) }
    var calledBall by remember { mutableIntStateOf(0) }
    var calledPocket by remember { mutableIntStateOf(-1) }
    var frameNow by remember { mutableLongStateOf(currentTimeMillis()) }

    BoardScaffold(
        vm, onExit, onLogout,
        background = Brush.verticalGradient(listOf(Color(0xFF14261E), Color(0xFF07110C))),
        playerExtra = { p, _ ->
            val g = p.raw.optStr("group")
            listOfNotNull(
                when (g) { "solids" -> "Düz (${p.raw.optInt("remaining")})"; "stripes" -> "Çizgili (${p.raw.optInt("remaining")})"; else -> null },
                p.raw.optInt("foulCount").takeIf { it > 0 }?.let { "faul $it" },
            ).joinToString(" · ").ifBlank { null }
        },
        avatarBadge = { p ->
            val g = p.raw.optStr("group")
            val remaining = p.raw.optInt("remaining", -1)
            when {
                g.isBlank() -> Unit
                remaining == 0 -> PoolGroupBadge(8)
                g == "stripes" -> PoolGroupBadge(11)
                g == "solids" -> PoolGroupBadge(3)
            }
        },
    ) { c, _ ->
        val raw = vm.raw ?: return@BoardScaffold
        val pool = raw.optJSONObject("pool") ?: JSONObject()
        val me = raw.optJSONObject("me") ?: JSONObject()
        val myGroup = me.optStr("group")
        val ballInHand = me.optBoolean("ballInHand")
        val breakShot = pool.optBoolean("breakShot")
        val anim = vm.poolAnimation
        val myTurn = c.phase == "playing" && c.myTurn && !vm.busy && anim == null

        LaunchedEffect(anim) {
            if (anim == null) return@LaunchedEffect
            while (true) {
                withFrameMillis { frameNow = currentTimeMillis() }
                val elapsed = (frameNow - anim.startedAt) * anim.playbackRate
                if (elapsed >= anim.durationMs + 120) { vm.finishPoolAnimation(anim); break }
            }
        }

        val stateBalls = pool.optJSONArray("balls").mapObjects {
            PoolBall(it.optInt("number"), it.optDouble("x").toFloat(), it.optDouble("y").toFloat(), it.optBoolean("pocketed"))
        }
        val balls = if (anim != null) animatedBalls(anim, frameNow) else stateBalls
        val cue = balls.firstOrNull { it.number == 0 && !it.pocketed }
        val cueStyle = vm.equipStyle("pool_cue")
        val myRemaining = c.players.firstOrNull { it.id == c.meId }?.raw?.optInt("remaining", -1) ?: -1
        val pockets = pool.optJSONArray("pockets").mapObjects { Triple(it.optInt("id"), it.optDouble("x").toFloat(), it.optDouble("y").toFloat()) }

        fun legalTarget(n: Int): Boolean = when {
            n == 0 -> false
            myGroup.isBlank() -> n != 8
            myRemaining == 0 -> n == 8
            myGroup == "solids" -> n in 1..7
            myGroup == "stripes" -> n in 9..15
            else -> n != 8
        }

        // Elle seçim yoksa nişan çizgisine göre hedef top ve cep otomatik belirlenir.
        val autoCall: Pair<Int, Int>? = run {
            if (cue == null || breakShot) return@run null
            val len = hypot(aim.x, aim.y).takeIf { it > 0.01f } ?: return@run null
            val dx = aim.x / len
            val dy = aim.y / len
            val candidates = stateBalls.filter { !it.pocketed && legalTarget(it.number) }
            val manual = candidates.firstOrNull { it.number == calledBall }
            val target = manual ?: candidates
                .mapNotNull { b ->
                    val vx = b.x - cue.x
                    val vy = b.y - cue.y
                    val along = vx * dx + vy * dy
                    if (along <= 0f) null else Triple(b, along, kotlin.math.abs(vx * dy - vy * dx))
                }
                .let { list -> list.filter { it.third < BALL_R * 2.4f }.minByOrNull { it.second } ?: list.minByOrNull { it.third / it.second } }
                ?.first ?: return@run null
            val tx = target.x - cue.x
            val ty = target.y - cue.y
            val tl = hypot(tx, ty).takeIf { it > 0.01f } ?: 1f
            val pocket = pockets.firstOrNull { it.first == calledPocket }?.first ?: pockets.maxByOrNull { (_, px, py) ->
                val ux = px - target.x
                val uy = py - target.y
                val ul = hypot(ux, uy).takeIf { it > 0.01f } ?: 1f
                (ux * tx + uy * ty) / (ul * tl)
            }?.first ?: return@run null
            target.number to pocket
        }

        val latestBalls by androidx.compose.runtime.rememberUpdatedState(stateBalls)
        val latestPockets by androidx.compose.runtime.rememberUpdatedState(pockets)
        val latestCue by androidx.compose.runtime.rememberUpdatedState(cue)
        val latestMyTurn by androidx.compose.runtime.rememberUpdatedState(myTurn)
        val latestBallInHand by androidx.compose.runtime.rememberUpdatedState(ballInHand)

        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                val tableW = min(maxWidth, maxHeight * 2.1f)
                Box(
                    Modifier
                        .width(tableW)
                        .aspectRatio(2.1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF6B3A17), Color(0xFF3E200B))))
                        .padding(tableW * 0.025f),
                ) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { pos ->
                                    val sx = size.width / POOL_W
                                    val sy = size.height / POOL_H
                                    val tx = pos.x / sx
                                    val ty = pos.y / sy
                                    if (!latestMyTurn) return@detectTapGestures
                                    if (latestBallInHand) {
                                        vm.play("place_pool8_cue", JSONObject().put("x", tx.toDouble()).put("y", ty.toDouble()))
                                        return@detectTapGestures
                                    }
                                    latestPockets.firstOrNull { hypot(it.second - tx, it.third - ty) < 45f }?.let { calledPocket = it.first; return@detectTapGestures }
                                    latestBalls.firstOrNull { !it.pocketed && it.number != 0 && hypot(it.x - tx, it.y - ty) < BALL_R * 2.6f }?.let {
                                        calledBall = if (calledBall == it.number) 0 else it.number
                                        return@detectTapGestures
                                    }
                                    latestCue?.let { aim = Offset(tx - it.x, ty - it.y) }
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    val cb = latestCue
                                    if (!latestMyTurn || latestBallInHand || cb == null) return@detectDragGestures
                                    change.consume()
                                    val sx = size.width / POOL_W
                                    val sy = size.height / POOL_H
                                    aim = Offset(change.position.x / sx - cb.x, change.position.y / sy - cb.y)
                                }
                            },
                    ) {
                        val sx = size.width / POOL_W
                        val sy = size.height / POOL_H
                        drawRect(Brush.radialGradient(listOf(Color(0xFF1F8A55), Color(0xFF0E5A36)), center = center, radius = size.width * 0.7f))
                        pockets.forEach { (id, px, py) ->
                            drawCircle(Color.Black, radius = 27f * sx, center = Offset(px * sx, py * sy))
                            if (id == calledPocket) drawCircle(Brand.Gold, radius = 30f * sx, center = Offset(px * sx, py * sy), style = Stroke(width = 3f))
                            else if (myTurn && !breakShot && id == autoCall?.second) drawCircle(Color.White.copy(alpha = 0.6f), radius = 30f * sx, center = Offset(px * sx, py * sy), style = Stroke(width = 2f))
                        }
                        // Nişan çizgisi
                        if (myTurn && !ballInHand && cue != null && anim == null) {
                            val len = hypot(aim.x, aim.y).takeIf { it > 0.01f } ?: 1f
                            val dx = aim.x / len
                            val dy = aim.y / len
                            val start = Offset(cue.x * sx, cue.y * sy)
                            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                            val hit = poolRayHit(cue.x, cue.y, dx, dy, balls)
                            if (hit == null) {
                                drawLine(Color.White.copy(alpha = 0.75f), start, Offset((cue.x + dx * 900f) * sx, (cue.y + dy * 900f) * sy), strokeWidth = 2f, pathEffect = dash)
                            } else {
                                // Beyaz topun çarpacağı yer (hayalet top)
                                drawLine(Color.White.copy(alpha = 0.75f), start, Offset(hit.x * sx, hit.y * sy), strokeWidth = 2f, pathEffect = dash)
                                drawCircle(Color.White.copy(alpha = 0.7f), BALL_R * sx, Offset(hit.x * sx, hit.y * sy), style = Stroke(width = 1.6f))
                                // Hedef top: temas noktasından merkezine doğru gider
                                val nx0 = hit.ball.x - hit.x
                                val ny0 = hit.ball.y - hit.y
                                val nl = hypot(nx0, ny0).takeIf { it > 0.001f } ?: 1f
                                val nx = nx0 / nl
                                val ny = ny0 / nl
                                val along = dx * nx + dy * ny
                                val objLen = 120f + 200f * along.coerceAtLeast(0f)
                                drawLine(
                                    Color(0xFFFFE857), Offset(hit.ball.x * sx, hit.ball.y * sy),
                                    Offset((hit.ball.x + nx * objLen) * sx, (hit.ball.y + ny * objLen) * sy),
                                    strokeWidth = 2.6f, pathEffect = dash,
                                )
                                // Beyaz top teğet yönünde sapar
                                val tx = dx - along * nx
                                val ty = dy - along * ny
                                val tl = hypot(tx, ty)
                                if (tl > 0.04f) {
                                    val cueLen = 140f * tl
                                    drawLine(
                                        Color(0xD969DEFF), Offset(hit.x * sx, hit.y * sy),
                                        Offset((hit.x + tx / tl * cueLen) * sx, (hit.y + ty / tl * cueLen) * sy),
                                        strokeWidth = 2f, pathEffect = dash,
                                    )
                                }
                            }
                            val back = 40f + 140f * power
                            // Market'ten alınan bilardo ıstakası
                            val tipGap = 18f + back
                            drawCue(
                                cueStyle,
                                tip = Offset((cue.x - dx * tipGap) * sx, (cue.y - dy * tipGap) * sy),
                                butt = Offset((cue.x - dx * (tipGap + 430f)) * sx, (cue.y - dy * (tipGap + 430f)) * sy),
                                thickness = 9f * sx,
                            )
                        }
                        balls.filter { !it.pocketed }.forEach { b ->
                            val center = Offset(b.x * sx, b.y * sy)
                            val r = BALL_R * sx
                            if (b.number in 9..15) {
                                drawCircle(Color.White, r, center)
                                drawRect(ballColor(b.number), topLeft = Offset(center.x - r, center.y - r * 0.5f), size = androidx.compose.ui.geometry.Size(r * 2, r))
                            } else drawCircle(ballColor(b.number), r, center)
                            drawCircle(Color.White.copy(alpha = 0.35f), r * 0.35f, Offset(center.x - r * 0.35f, center.y - r * 0.35f))
                            if (b.number == calledBall) drawCircle(Brand.Gold, r * 1.35f, center, style = Stroke(width = 3f))
                            else if (myTurn && b.number == autoCall?.first) drawCircle(Color.White.copy(alpha = 0.7f), r * 1.35f, center, style = Stroke(width = 2f))
                        }
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.width(180.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TurnBanner(
                    when {
                        anim != null -> "Vuruş oynatılıyor…"
                        c.phase != "playing" -> "Set tamamlandı"
                        !c.myTurn -> "Rakip nişan alıyor"
                        ballInHand -> "Beyaz topu yerleştirmek için masaya dokunun"
                        breakShot -> "Açılış vuruşu: nişan alıp vurun"
                        else -> "Nişan alın ve VUR'a basın"
                    },
                    c.myTurn && anim == null,
                )
                Text(
                    "Grubunuz: " + when (myGroup) { "solids" -> "Düz (1-7)"; "stripes" -> "Çizgili (9-15)"; else -> "Masa açık" },
                    color = Brand.Cream, fontSize = 12.sp,
                )
                if (!breakShot) {
                    val ballText = when {
                        calledBall > 0 -> "$calledBall nolu top"
                        autoCall != null -> "${autoCall.first} (otomatik)"
                        else -> "nişan alın"
                    }
                    val pocketText = when {
                        calledPocket >= 0 -> "${calledPocket + 1}"
                        autoCall != null -> "${autoCall.second + 1} (otomatik)"
                        else -> "-"
                    }
                    Text("Hedef: $ballText · Cep: $pocketText", color = if (autoCall != null) Brand.Success else Brand.GoldLight, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                Text("Güç: ${(power * 100).toInt()}%", color = Brand.Muted, fontSize = 12.sp)
                Slider(
                    value = power, onValueChange = { power = it }, valueRange = 0.08f..1f,
                    colors = SliderDefaults.colors(thumbColor = Brand.Gold, activeTrackColor = Brand.Gold),
                    modifier = Modifier.fillMaxWidth(),
                )
                GoldButton(
                    "VUR",
                    enabled = myTurn && !ballInHand && cue != null && (breakShot || autoCall != null),
                    height = 46.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val len = hypot(aim.x, aim.y).takeIf { it > 0.01f } ?: 1f
                        val payload = JSONObject()
                            .put("directionX", (aim.x / len).toDouble())
                            .put("directionY", (aim.y / len).toDouble())
                            .put("power", power.toDouble())
                        if (!breakShot) autoCall?.let { (ball, pocket) -> payload.put("calledBallId", ball).put("calledPocket", pocket) }
                        vm.play("shoot_pool8", payload) { calledBall = 0; calledPocket = -1 }
                    },
                )
                Text("Nişan için masada sürükleyin. Hedef ve cep otomatik seçilir; değiştirmek için topa veya cebe dokunun.", color = Brand.Muted, fontSize = 10.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

private fun animatedBalls(anim: PoolAnimation, now: Long): List<PoolBall> {
    val elapsed = (now - anim.startedAt) * anim.playbackRate
    val frames = anim.frames
    var i = 0
    while (i < frames.size - 2 && frames[i + 1].first <= elapsed) i++
    val a = frames[i]
    val b = frames[minOf(i + 1, frames.size - 1)]
    val span = maxOf(1L, b.first - a.first).toDouble()
    val ratio = ((elapsed - a.first) / span).coerceIn(0.0, 1.0)
    return a.second.mapIndexed { idx, t ->
        val n = b.second.getOrElse(idx) { t }
        PoolBall(
            number = t[0].toInt(),
            x = (t[1] + (n[1] - t[1]) * ratio).toFloat(),
            y = (t[2] + (n[2] - t[2]) * ratio).toFloat(),
            pocketed = t[3] > 0.5 && n[3] > 0.5,
        )
    }
}


/** Beyaz topun nişan doğrultusunda ilk çarpacağı top ve temas anındaki beyaz top merkezi. */
private data class PoolHit(val ball: PoolBall, val x: Float, val y: Float)

private fun poolRayHit(cx: Float, cy: Float, dx: Float, dy: Float, balls: List<PoolBall>): PoolHit? {
    var best: PoolHit? = null
    var bestT = Float.MAX_VALUE
    val reach = BALL_R * 2f
    for (b in balls) {
        if (b.pocketed || b.number == 0) continue
        val rx = b.x - cx
        val ry = b.y - cy
        val t = rx * dx + ry * dy
        if (t <= 0f) continue
        val px = cx + dx * t - b.x
        val py = cy + dy * t - b.y
        val d2 = px * px + py * py
        if (d2 > reach * reach) continue
        val hitT = t - kotlin.math.sqrt(reach * reach - d2)
        if (hitT > 0f && hitT < bestT) {
            bestT = hitT
            best = PoolHit(b, cx + dx * hitT, cy + dy * hitT)
        }
    }
    return best
}


/** Avatar altındaki grup rozeti: düz (1-7) / parçalı (9-15) top ya da sıra 8'e geldiyse siyah 8. */
@Composable
private fun PoolGroupBadge(number: Int) {
    androidx.compose.foundation.Canvas(Modifier.size(15.dp)) {
        val r = size.minDimension / 2f
        val c = center
        when {
            number == 8 -> drawCircle(Color(0xFF111111), r, c)
            number >= 9 -> {
                drawCircle(Color.White, r, c)
                clipPath(androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }) {
                    drawRect(ballColor(number), topLeft = Offset(c.x - r, c.y - r * 0.5f), size = androidx.compose.ui.geometry.Size(r * 2, r))
                }
            }
            else -> drawCircle(ballColor(number), r, c)
        }
        drawCircle(Color.White.copy(alpha = 0.9f), r * 0.38f, c)
        drawCircle(Color(0xFF0D1A13), r, c, style = Stroke(width = 1.6f))
    }
}
