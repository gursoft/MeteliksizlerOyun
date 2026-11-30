package com.meteliksizler.oyun.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.meteliksizler.oyun.data.OkeyRef
import com.meteliksizler.oyun.data.Tile
import com.meteliksizler.oyun.game.OkeyLogic
import com.meteliksizler.oyun.ui.theme.Brand
import com.meteliksizler.oyun.resources.Res
import com.meteliksizler.oyun.resources.logo_shield

const val TILE_RATIO = 1.38f

/** Fildişi okey taşı. */
@Composable
fun TileFace(
    tile: Tile,
    width: Dp,
    modifier: Modifier = Modifier,
    okey: OkeyRef? = null,
    selected: Boolean = false,
    dimmed: Boolean = false,
    mustUse: Boolean = false,
) {
    val height = width * TILE_RATIO
    val density = LocalDensity.current
    val corner = width * 0.14f
    val isOkey = OkeyLogic.isActualOkey(tile, okey)
    val borderColor = when {
        selected -> Brand.Gold
        mustUse -> Brand.Info
        else -> Color(0xFFCDBB8E)
    }
    Box(
        modifier = modifier
            .size(width, height)
            .alpha(if (dimmed) 0.35f else 1f)
            .shadow(if (selected) 6.dp else 2.dp, RoundedCornerShape(corner))
            .clip(RoundedCornerShape(corner))
            .background(Brush.verticalGradient(listOf(Color.White, Brand.Ivory, Brand.IvoryShade)))
            .border(if (selected || mustUse) 2.5.dp else 1.dp, borderColor, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        val numberSize = with(density) { (width * 0.50f).toSp() }
        val dotSize = with(density) { (width * 0.24f).toSp() }
        if (tile.isFalseOkey) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("★", color = Brand.FeltDeep, fontSize = numberSize, fontWeight = FontWeight.Black, lineHeight = numberSize)
                Text("SAHTE", color = Brand.FeltDeep, fontSize = with(density) { (width * 0.17f).toSp() }, fontWeight = FontWeight.Bold, lineHeight = dotSize)
            }
        } else {
            val c = Brand.tileColor(tile.color)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    tile.value.toString(),
                    color = c,
                    fontSize = numberSize,
                    fontWeight = FontWeight.Black,
                    lineHeight = numberSize,
                    maxLines = 1,
                )
                Text("●", color = c, fontSize = dotSize, lineHeight = dotSize)
            }
        }
        if (isOkey) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(width * 0.06f)
                    .size(width * 0.26f)
                    .clip(CircleShape)
                    .background(Brand.goldBrush),
                contentAlignment = Alignment.Center,
            ) {
                Text("O", fontSize = with(density) { (width * 0.16f).toSp() }, color = Color(0xFF3A2400), fontWeight = FontWeight.Black, lineHeight = with(density) { (width * 0.16f).toSp() })
            }
        }
    }
}

/** Kapalı taş / deste görünümü. */
@Composable
fun TileBack(width: Dp, modifier: Modifier = Modifier, label: String? = null) {
    val corner = width * 0.14f
    val density = LocalDensity.current
    Box(
        modifier = modifier
            .size(width, width * TILE_RATIO)
            .shadow(3.dp, RoundedCornerShape(corner))
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(Color(0xFF1B7A52), Brand.FeltDeep)))
            .border(1.5.dp, Brand.Gold.copy(alpha = 0.7f), RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .padding(width * 0.14f)
                .fillMaxSize()
                .border(1.dp, Brand.Gold.copy(alpha = 0.35f), RoundedCornerShape(corner * 0.7f)),
        )
        if (label != null) {
            Text(label, color = Brand.GoldLight, fontWeight = FontWeight.Black, fontSize = with(density) { (width * 0.34f).toSp() })
        }
    }
}

/** Boş taş yuvası (ıstaka, atma alanı). */
@Composable
fun TileSlot(width: Dp, modifier: Modifier = Modifier, highlight: Boolean = false, content: @Composable BoxScope.() -> Unit = {}) {
    val corner = width * 0.14f
    Box(
        modifier = modifier
            .size(width, width * TILE_RATIO)
            .clip(RoundedCornerShape(corner))
            .background(if (highlight) Brand.Gold.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.14f))
            .border(1.dp, if (highlight) Brand.Gold else Color.White.copy(alpha = 0.06f), RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun GoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 52.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp),
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(height)
            .shadow(if (enabled) 6.dp else 0.dp, shape)
            .clip(shape)
            .background(if (enabled) Brand.goldBrush else Brush.verticalGradient(listOf(Color(0xFF4B4B3F), Color(0xFF34342B))))
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color(0xFF2A1A00), strokeWidth = 2.5.dp)
        else Text(text, color = if (enabled) Color(0xFF2A1A00) else Color(0xFFAAA996), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1)
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    color: Color = Brand.Gold,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .border(1.5.dp, if (enabled) color else color.copy(alpha = 0.3f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) color else color.copy(alpha = 0.4f), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
    }
}

@Composable
fun BrandBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Brand.screenBrush)) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(320.dp)
                .background(Brush.radialGradient(listOf(Brand.Gold.copy(alpha = 0.10f), Color.Transparent))),
        )
        content()
    }
}

@Composable
fun BrandLogo(modifier: Modifier = Modifier, compact: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val h = if (compact) 38.dp else 60.dp
        androidx.compose.foundation.Image(
            painter = org.jetbrains.compose.resources.painterResource(Res.drawable.logo_shield),
            contentDescription = "Meteliksizler Oyun",
            modifier = Modifier.height(h),
            contentScale = ContentScale.Fit,
        )
        Spacer(Modifier.width(if (compact) 10.dp else 14.dp))
        Column {
            Text(
                "METELİKSİZLER",
                color = Brand.Gold,
                fontWeight = FontWeight.Black,
                fontSize = if (compact) 17.sp else 26.sp,
                letterSpacing = 1.sp,
            )
            Text(
                "OYUN",
                color = Brand.Cream.copy(alpha = 0.75f),
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 9.sp else 12.sp,
                letterSpacing = 3.sp,
            )
        }
    }
}

@Composable
fun Avatar(name: String, url: String?, size: Dp, modifier: Modifier = Modifier, ring: Color = Brand.Gold.copy(alpha = 0.6f), isBot: Boolean = false) {
    Box(modifier.size(size)) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Brand.Surface3, Brand.Surface)))
                .border(2.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val initials = name.trim().split(Regex("\\s+")).mapNotNull { it.firstOrNull()?.toString() }.joinToString("").take(2).uppercase()
            Text(
                initials.ifBlank { "?" },
                color = Brand.GoldLight,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
                textAlign = TextAlign.Center,
            )
            // Botların (site oyuncularının) da profil resmi varsa gösterilir.
            if (!url.isNullOrBlank()) {
                AsyncImage(model = url, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
            }
        }
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, color: Color = Brand.Gold, background: Color = color.copy(alpha = 0.14f)) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CoinBadge(amount: Int, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Brand.Gold.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🪙", fontSize = 13.sp)
        Spacer(Modifier.width(5.dp))
        Text(formatCoin(amount), color = Brand.GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
    }
}

fun formatCoin(amount: Int): String =
    com.meteliksizler.oyun.platform.formatThousands(amount.toLong())

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.titleMedium, color = Brand.Cream)
}
