package com.meteliksizler.oyun.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.data.EquipStyle
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Market ekipmanı renkleri (web'deki CSS değişkenleriyle aynı mantık). */
val EquipStyle.primaryColor: Color get() = hexColor(primary, Color(0xFFA86817))
val EquipStyle.secondaryColor: Color get() = hexColor(secondary, Color(0xFF3C2118))
val EquipStyle.accentColor: Color get() = hexColor(accent, Color(0xFFD79A43))

/**
 * Ekipmanın zeminini (ana → ikincil renk geçişi) ve desenini çizer.
 * Desenler web sitesindekiyle aynı adları kullanır: classic, wood, carbon, neon, royal, ocean, night, gold.
 */
fun Modifier.equipSurface(style: EquipStyle, shape: Shape = RectangleShape, strength: Float = 1f): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    val base = Brush.linearGradient(
        listOf(lerp(style.primaryColor, Color.White, 0.08f), style.primaryColor, lerp(style.primaryColor, style.secondaryColor, 0.65f)),
        start = Offset.Zero, end = Offset(size.width * 0.35f, size.height),
    )
    onDrawBehind {
        clipPath(path) {
            drawRect(base)
            drawPattern(style, strength)
        }
    }
}

/** Desen katmanı. Ana tuval boyutunu doldurur; çağıran kırpar. */
fun DrawScope.drawPattern(style: EquipStyle, strength: Float = 1f) {
    val w = size.width
    val h = size.height
    val accent = style.accentColor
    val dark = style.secondaryColor
    val unit = min(w, h).coerceAtLeast(1f)
    when (style.pattern) {
        "wood" -> {
            val lines = 9
            for (i in 0 until lines) {
                val y0 = h * (i + 0.5f) / lines
                val p = Path()
                p.moveTo(0f, y0)
                var x = 0f
                val amp = h / lines * 0.28f
                while (x <= w) {
                    p.lineTo(x, y0 + amp * sin((x / w * 2.4f * PI + i * 1.3f).toFloat()))
                    x += w / 40f
                }
                drawPath(p, dark.copy(alpha = 0.22f * strength), style = Stroke(width = unit * 0.018f + 0.6f))
            }
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f * strength), Color.Transparent, Color.Black.copy(alpha = 0.18f * strength))))
        }
        "carbon" -> {
            val cell = (unit / 7f).coerceAtLeast(4f)
            var y = 0f
            var row = 0
            while (y < h) {
                var x = if (row % 2 == 0) 0f else cell / 2f
                while (x < w) {
                    drawRoundRect(Color.White.copy(alpha = 0.07f * strength), Offset(x, y), Size(cell * 0.45f, cell * 0.9f), CornerRadius(cell * 0.2f))
                    drawRoundRect(Color.Black.copy(alpha = 0.22f * strength), Offset(x + cell * 0.5f, y), Size(cell * 0.45f, cell * 0.9f), CornerRadius(cell * 0.2f))
                    x += cell
                }
                y += cell
                row++
            }
        }
        "neon" -> {
            drawRect(Brush.radialGradient(listOf(accent.copy(alpha = 0.35f * strength), Color.Transparent), center = Offset(w * 0.5f, h * 0.5f), radius = maxOf(w, h) * 0.7f))
            val inset = unit * 0.06f
            drawRoundRect(accent.copy(alpha = 0.9f * strength), Offset(inset, inset), Size(w - inset * 2, h - inset * 2), CornerRadius(unit * 0.08f), style = Stroke(unit * 0.025f + 1f))
            drawRoundRect(accent.copy(alpha = 0.25f * strength), Offset(inset, inset), Size(w - inset * 2, h - inset * 2), CornerRadius(unit * 0.08f), style = Stroke(unit * 0.07f + 3f))
        }
        "royal" -> {
            val step = unit * 0.35f
            var x = -h
            while (x < w + h) {
                drawLine(accent.copy(alpha = 0.18f * strength), Offset(x, 0f), Offset(x + h, h), strokeWidth = unit * 0.05f)
                x += step
            }
            drawRect(accent.copy(alpha = 0.85f * strength), style = Stroke(unit * 0.04f + 1f))
        }
        "ocean" -> {
            val rows = 6
            for (i in 0..rows) {
                val y0 = h * i / rows
                val p = Path()
                p.moveTo(0f, y0)
                var x = 0f
                while (x <= w) {
                    p.lineTo(x, y0 + h / rows * 0.25f * sin((x / unit * 2.5f * PI + i).toFloat()))
                    x += w / 40f
                }
                drawPath(p, accent.copy(alpha = 0.22f * strength), style = Stroke(unit * 0.02f + 0.8f, cap = StrokeCap.Round))
            }
        }
        "night" -> {
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f * strength), Color.Transparent)))
            var seed = 7
            repeat(28) {
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val sx = (seed % 1000) / 1000f * w
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val sy = (seed % 1000) / 1000f * h
                drawCircle(accent.copy(alpha = 0.55f * strength), radius = unit * 0.012f + 0.8f, center = Offset(sx, sy))
            }
        }
        "gold" -> {
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.32f * strength), Color.Transparent),
                    start = Offset(w * 0.15f, 0f), end = Offset(w * 0.6f, h),
                ),
            )
            drawRect(accent.copy(alpha = 0.9f * strength), style = Stroke(unit * 0.035f + 1f))
        }
        else -> drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f * strength), Color.Transparent, Color.Black.copy(alpha = 0.15f * strength))))
    }
}

/** Kart arkası (pişti / batak). */
@Composable
fun EquipCardBack(style: EquipStyle, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) { drawCardBack(style) }
        content()
    }
}

fun DrawScope.drawCardBack(style: EquipStyle) {
    val r = CornerRadius(size.minDimension * 0.12f)
    drawRoundRect(style.primaryColor, cornerRadius = r)
    val inset = size.minDimension * 0.08f
    val inner = Size(size.width - inset * 2, size.height - inset * 2)
    drawRoundRect(Brush.linearGradient(listOf(style.secondaryColor, lerp(style.secondaryColor, Color.Black, 0.25f))), Offset(inset, inset), inner, CornerRadius(r.x * 0.7f))
    val step = size.minDimension * 0.16f
    clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(inset, inset, inset + inner.width, inset + inner.height, CornerRadius(r.x * 0.7f))) }) {
        var x = -size.height
        while (x < size.width) {
            drawLine(style.accentColor.copy(alpha = 0.35f), Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 1.2f)
            drawLine(style.accentColor.copy(alpha = 0.35f), Offset(x + size.height, 0f), Offset(x, size.height), strokeWidth = 1.2f)
            x += step
        }
        drawPattern(style, 0.6f)
    }
    drawRoundRect(style.accentColor.copy(alpha = 0.7f), Offset(inset, inset), inner, CornerRadius(r.x * 0.7f), style = Stroke(1.5f))
}

/** Bilardo ıstakası: (start → end) doğrultusunda çizilir; uç "start" tarafıdır. */
fun DrawScope.drawCue(style: EquipStyle, tip: Offset, butt: Offset, thickness: Float) {
    val dx = butt.x - tip.x
    val dy = butt.y - tip.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    if (len < 1f) return
    val angle = Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()).toFloat()
    rotate(angle, pivot = tip) {
        val top = tip.y - thickness / 2
        // Uç (beyaz + mavi tebeşir)
        drawRect(Color(0xFF3A7BD5), Offset(tip.x, top + thickness * 0.15f), Size(thickness * 0.5f, thickness * 0.7f))
        drawRect(Color(0xFFF5F0E6), Offset(tip.x + thickness * 0.5f, top + thickness * 0.1f), Size(thickness * 1.2f, thickness * 0.8f))
        // Gövde: ana renk → ikincil renk (dipte kalınlaşır)
        val shaftStart = tip.x + thickness * 1.7f
        val shaftLen = len - thickness * 1.7f
        val p = Path().apply {
            moveTo(shaftStart, top + thickness * 0.1f)
            lineTo(shaftStart + shaftLen, top - thickness * 0.25f)
            lineTo(shaftStart + shaftLen, top + thickness * 1.25f)
            lineTo(shaftStart, top + thickness * 0.9f)
            close()
        }
        drawPath(p, Brush.horizontalGradient(listOf(style.primaryColor, style.primaryColor, style.secondaryColor), startX = shaftStart, endX = shaftStart + shaftLen))
        clipPath(p) {
            // Desen yalnız ıstakanın arka yarısında (web'deki gibi)
            val half = shaftStart + shaftLen * 0.55f
            drawRect(style.accentColor, Offset(half, top - thickness), Size(thickness * 0.5f, thickness * 3))
            translateBy(half + thickness * 0.5f, top - thickness * 0.3f, shaftLen * 0.45f, thickness * 1.6f) { drawPattern(style, 0.9f) }
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.3f)), startY = top - thickness * 0.25f, endY = top + thickness * 1.25f))
        }
        drawRect(Color(0xFF111111), Offset(shaftStart + shaftLen - thickness * 0.6f, top - thickness * 0.3f), Size(thickness * 0.6f, thickness * 1.6f))
    }
}

/** Belirli bir dikdörtgene taşınmış ve boyutu değiştirilmiş alt çizim (desen için). */
fun DrawScope.translateBy(left: Float, top: Float, width: Float, height: Float, block: DrawScope.() -> Unit) {
    val ctx = drawContext
    val saved = ctx.size
    ctx.canvas.save()
    try {
        ctx.transform.clipRect(left, top, left + width, top + height)
        ctx.transform.translate(left, top)
        ctx.size = Size(width, height)
        block()
    } finally {
        ctx.size = saved
        ctx.canvas.restore()
    }
}

/** Market önizlemesi: türe göre küçük bir çizim. */
@Composable
fun EquipmentPreview(type: String, style: EquipStyle, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier) { drawPreview(type, style, measurer) }
}

private fun DrawScope.drawPreview(type: String, style: EquipStyle, measurer: TextMeasurer) {
    val w = size.width
    val h = size.height
    drawRoundRect(Color(0xFF0E1A14), cornerRadius = CornerRadius(14f))
    when (type) {
        "okey_rack" -> {
            val rackTop = h * 0.45f
            translateBy(w * 0.06f, rackTop, w * 0.88f, h * 0.38f) {
                drawRoundRect(style.primaryColor, cornerRadius = CornerRadius(10f))
                drawPattern(style)
            }
            val tileW = w * 0.12f
            listOf(Color(0xFFD32F2F), Color(0xFF1565C0), Color(0xFF212121), Color(0xFFF9A825), Color(0xFFD32F2F)).forEachIndexed { i, c ->
                val x = w * 0.12f + i * (tileW + w * 0.04f)
                drawRoundRect(Color(0xFFFFF8E8), Offset(x, h * 0.18f), Size(tileW, h * 0.34f), CornerRadius(6f))
                drawText(measurer, "${i + 3}", Offset(x + tileW * 0.22f, h * 0.2f), TextStyle(color = c, fontSize = 13.sp))
            }
        }
        "pool_cue" -> {
            drawRect(Color(0xFF0F5132), Offset(0f, 0f), Size(w, h))
            drawCue(style, Offset(w * 0.06f, h * 0.55f), Offset(w * 0.96f, h * 0.42f), h * 0.12f)
            drawCircle(Color.White, h * 0.08f, Offset(w * 0.04f, h * 0.56f))
        }
        "chess_board" -> {
            val n = 4
            val cell = min(w, h) * 0.8f / n
            val left = (w - cell * n) / 2
            val top = (h - cell * n) / 2
            translateBy(left - 4, top - 4, cell * n + 8, cell * n + 8) { drawRect(style.accentColor) }
            for (r in 0 until n) for (c in 0 until n) {
                drawRect(if ((r + c) % 2 == 0) style.primaryColor else style.secondaryColor, Offset(left + c * cell, top + r * cell), Size(cell, cell))
            }
            translateBy(left, top, cell * n, cell * n) { drawPattern(style, 0.5f) }
        }
        "chess_piece" -> {
            drawText(measurer, "♚", Offset(w * 0.18f, h * 0.12f), TextStyle(color = style.primaryColor, fontSize = 40.sp, shadow = androidx.compose.ui.graphics.Shadow(style.accentColor, blurRadius = 4f)))
            drawText(measurer, "♛", Offset(w * 0.55f, h * 0.12f), TextStyle(color = style.secondaryColor, fontSize = 40.sp, shadow = androidx.compose.ui.graphics.Shadow(style.accentColor, blurRadius = 4f)))
        }
        "backgammon_board" -> {
            translateBy(w * 0.05f, h * 0.08f, w * 0.9f, h * 0.84f) {
                drawRect(style.primaryColor)
                drawPattern(style, 0.6f)
            }
            val tri = w * 0.9f / 6
            for (i in 0 until 6) {
                val x = w * 0.05f + i * tri
                val color = if (i % 2 == 0) style.secondaryColor else style.accentColor
                drawPath(Path().apply { moveTo(x, h * 0.08f); lineTo(x + tri, h * 0.08f); lineTo(x + tri / 2, h * 0.45f); close() }, color)
                drawPath(Path().apply { moveTo(x, h * 0.92f); lineTo(x + tri, h * 0.92f); lineTo(x + tri / 2, h * 0.55f); close() }, if (i % 2 == 0) style.accentColor else style.secondaryColor)
            }
        }
        "backgammon_checker" -> {
            val r = min(w, h) * 0.22f
            drawChecker(style.primaryColor, style.accentColor, Offset(w * 0.33f, h * 0.5f), r)
            drawChecker(style.secondaryColor, style.accentColor, Offset(w * 0.67f, h * 0.5f), r)
        }
        "pisti_card", "batak_card" -> {
            val cw = h * 0.58f
            translateBy(w / 2 - cw * 0.95f, h * 0.1f, cw, h * 0.8f) { drawCardBack(style) }
            translateBy(w / 2 + cw * 0.05f, h * 0.1f, cw, h * 0.8f) {
                drawRoundRect(style.primaryColor, cornerRadius = CornerRadius(size.minDimension * 0.12f))
                drawRoundRect(style.accentColor, cornerRadius = CornerRadius(size.minDimension * 0.12f), style = Stroke(2f))
                drawText(measurer, "A♠", Offset(size.width * 0.16f, size.height * 0.08f), TextStyle(color = Color(0xFF1B1B1B), fontSize = 14.sp))
            }
        }
        "mangala_board" -> {
            translateBy(w * 0.04f, h * 0.15f, w * 0.92f, h * 0.7f) {
                drawRoundRect(style.primaryColor, cornerRadius = CornerRadius(size.height * 0.3f))
                drawPattern(style, 0.7f)
            }
            for (row in 0..1) for (i in 0 until 4) {
                val cx = w * 0.26f + i * w * 0.16f
                val cy = h * (0.36f + row * 0.28f)
                drawCircle(style.secondaryColor, h * 0.1f, Offset(cx, cy))
                drawCircle(style.accentColor, h * 0.025f, Offset(cx - 3, cy - 2))
                drawCircle(style.accentColor, h * 0.025f, Offset(cx + 4, cy + 3))
            }
        }
        else -> translateBy(0f, 0f, w, h) { drawRect(style.primaryColor); drawPattern(style) }
    }
}

fun DrawScope.drawChecker(fill: Color, ring: Color, center: Offset, radius: Float) {
    drawCircle(Color.Black.copy(alpha = 0.35f), radius, center + Offset(radius * 0.08f, radius * 0.12f))
    drawCircle(Brush.radialGradient(listOf(lerp(fill, Color.White, 0.25f), fill, lerp(fill, Color.Black, 0.25f)), center = center - Offset(radius * 0.3f, radius * 0.3f), radius = radius * 1.4f), radius, center)
    drawCircle(ring, radius * 0.72f, center, style = Stroke(radius * 0.1f))
}

/**
 * Masada "kurucunun ekipmanı / benim ekipmanım" seçimi. Yalnız oyuncu aynı türde
 * farklı bir ürün satın aldıysa (sunucu canChoose=true derse) görünür.
 */
@Composable
fun EquipToggle(vm: com.meteliksizler.oyun.game.BaseTableViewModel) {
    if (vm.equipment?.canChoose != true) return
    val context = androidx.compose.ui.platform.LocalContext.current
    com.meteliksizler.oyun.ui.game.RoundIcon(onClick = {
        vm.toggleOwnEquipment()
        android.widget.Toast.makeText(
            context,
            if (vm.useOwnEquipment) "Kendi ekipmanınız kullanılıyor" else "Masa kurucusunun ekipmanı kullanılıyor",
            android.widget.Toast.LENGTH_SHORT,
        ).show()
    }) {
        androidx.compose.material3.Text(if (vm.useOwnEquipment) "🎨" else "🏠", fontSize = 16.sp)
    }
}

/** Oyun ekranlarında market ekipmanı stiline erişim (BoardScaffold sağlar). */
val LocalEquip = androidx.compose.runtime.compositionLocalOf<(String) -> EquipStyle> { { type -> EquipStyle.default(type) } }
