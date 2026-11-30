package com.meteliksizler.oyun.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Brand {
    val Bg = Color(0xFF07130E)
    val Surface = Color(0xFF0F231A)
    val Surface2 = Color(0xFF163327)
    val Surface3 = Color(0xFF1E4334)
    val Line = Color(0x33F2B33D)
    val Felt = Color(0xFF0E6A43)
    val FeltDeep = Color(0xFF07432A)
    val Gold = Color(0xFFF2B33D)
    val GoldLight = Color(0xFFFFD77A)
    val GoldDeep = Color(0xFFC08118)
    val Cream = Color(0xFFF7EFD9)
    val Muted = Color(0xFF9FB3A7)
    val Danger = Color(0xFFE5534B)
    val Success = Color(0xFF3FBF83)
    val Info = Color(0xFF4FA3E0)
    val Ivory = Color(0xFFFFFAEC)
    val IvoryShade = Color(0xFFE9DDBE)
    val Wood = Color(0xFF8A5216)
    val WoodDark = Color(0xFF4A2A10)

    val TileRed = Color(0xFFC62828)
    val TileBlue = Color(0xFF1565C0)
    val TileBlack = Color(0xFF1F1F1F)
    val TileYellow = Color(0xFFD49400)

    val goldBrush = Brush.verticalGradient(listOf(GoldLight, Gold, GoldDeep))
    val feltBrush = Brush.radialGradient(listOf(Color(0xFF13804F), Felt, FeltDeep, Color(0xFF042819)))
    val screenBrush = Brush.verticalGradient(listOf(Color(0xFF0B2219), Bg, Color(0xFF050D09)))
    val woodBrush = Brush.verticalGradient(listOf(Color(0xFFB0732A), Wood, WoodDark))

    fun tileColor(color: String): Color = when (color) {
        "red" -> TileRed
        "blue" -> TileBlue
        "black" -> TileBlack
        "yellow" -> TileYellow
        else -> Felt
    }

    fun colorName(color: String): String = when (color) {
        "red" -> "Kırmızı"
        "blue" -> "Mavi"
        "black" -> "Siyah"
        "yellow" -> "Sarı"
        else -> color
    }
}

private val scheme = darkColorScheme(
    primary = Brand.Gold,
    onPrimary = Color(0xFF2A1A00),
    primaryContainer = Brand.GoldDeep,
    onPrimaryContainer = Color(0xFF1E1300),
    secondary = Brand.Success,
    onSecondary = Color.White,
    background = Brand.Bg,
    onBackground = Brand.Cream,
    surface = Brand.Surface,
    onSurface = Brand.Cream,
    surfaceVariant = Brand.Surface2,
    onSurfaceVariant = Brand.Muted,
    surfaceContainer = Brand.Surface,
    surfaceContainerHigh = Brand.Surface2,
    surfaceContainerHighest = Brand.Surface3,
    surfaceContainerLow = Brand.Surface,
    outline = Color(0xFF3B5C4D),
    outlineVariant = Color(0xFF26453A),
    error = Brand.Danger,
    onError = Color.White,
)

private val typography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Black, fontSize = 30.sp, letterSpacing = 0.2.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 0.3.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
)

@Composable
fun MetelikTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
