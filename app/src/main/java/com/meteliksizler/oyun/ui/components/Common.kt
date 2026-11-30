package com.meteliksizler.oyun.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.ApiException
import com.meteliksizler.oyun.data.Presence
import com.meteliksizler.oyun.ui.theme.Brand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** "#rrggbb" -> Color; geçersizse yedek renk. */
fun hexColor(hex: String?, fallback: Color = Brand.Gold): Color {
    val h = hex?.trim()?.removePrefix("#") ?: return fallback
    if (h.length != 6 || !h.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return fallback
    return Color(0xFF000000 or h.toLong(16))
}

fun presenceColor(p: Presence): Color = when (p) {
    Presence.Online -> Color(0xFF3FBF83)
    Presence.Busy -> Color(0xFFE5534B)
    Presence.Away -> Color(0xFFF2B33D)
    Presence.Invisible -> Color(0xFF8A8F98)
    Presence.Offline -> Color(0xFF5C6670)
}

/** Avatar + köşede durum noktası. */
@Composable
fun AvatarWithPresence(name: String, url: String?, size: Dp, presence: Presence?, modifier: Modifier = Modifier, ring: Color = Brand.Gold.copy(alpha = 0.6f)) {
    Box(modifier.size(size)) {
        Avatar(name, url, size, ring = ring)
        if (presence != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.28f).coerceAtLeast(10f).dp)
                    .clip(CircleShape)
                    .background(presenceColor(presence))
                    .border(2.dp, Brand.Bg, CircleShape),
            )
        }
    }
}

/** Durum seçici (Çevrimiçi / Meşgul / Dışarıda / Gizli). */
@Composable
fun PresencePicker(current: Presence, onSelect: (Presence) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.3f))
                .border(1.dp, presenceColor(current).copy(alpha = 0.6f), RoundedCornerShape(50))
                .clickable { open = true }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(presenceColor(current)))
            Spacer(Modifier.width(6.dp))
            Text(current.label, color = Brand.Cream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("  ▾", color = Brand.Muted, fontSize = 11.sp)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Presence.selectable.forEach { p ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(presenceColor(p)))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(p.label, fontWeight = FontWeight.Bold)
                                Text(
                                    when (p) {
                                        Presence.Online -> "Herkes çevrimiçi görür"
                                        Presence.Busy -> "Rahatsız edilmek istemiyorum"
                                        Presence.Away -> "Kısa süreliğine uzaktayım"
                                        else -> "Başkalarına çevrimdışı görünürsün"
                                    },
                                    fontSize = 11.sp, color = Brand.Muted,
                                )
                            }
                        }
                    },
                    onClick = { open = false; onSelect(p) },
                )
            }
        }
    }
}

/** Basit uzak veri yükleyici: yükleniyor / hata / veri. 401'de oturumu sonlandırır. */
class Loader<T>(private val app: MetelikApp, private val scope: CoroutineScope, private val block: suspend () -> T) {
    var data by mutableStateOf<T?>(null)
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun reload(silent: Boolean = false) {
        scope.launch {
            if (!silent) loading = true
            try {
                data = block()
                error = null
            } catch (e: ApiException) {
                if (e.status == 401) { app.logout(); app.sessionExpired = true }
                error = e.message
            } finally {
                loading = false
            }
        }
    }
}

@Composable
fun <T> rememberLoader(vararg keys: Any?, block: suspend () -> T): Loader<T> {
    val app = LocalContext.current.applicationContext as MetelikApp
    val scope = rememberCoroutineScope()
    val loader = remember(*keys) { Loader(app, scope, block) }
    LaunchedEffect(loader) { loader.reload() }
    return loader
}

/** Uzak işlemi çalıştırır; hata/başarı mesajını geri bildirir. */
fun runAction(app: MetelikApp, scope: CoroutineScope, onMessage: (String, Boolean) -> Unit, block: suspend () -> String?) {
    scope.launch {
        try {
            block()?.takeIf { it.isNotBlank() }?.let { onMessage(it, false) }
        } catch (e: ApiException) {
            if (e.status == 401) { app.logout(); app.sessionExpired = true }
            onMessage(e.message ?: "İşlem tamamlanamadı.", true)
        }
    }
}

/** Geri düğmeli başlık + içerik. */
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    BrandBackground {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", tint = Brand.Cream) }
                else Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (subtitle != null) Text(subtitle, color = Brand.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                actions()
            }
            content()
        }
    }
}

@Composable
fun <T> LoaderContent(loader: Loader<T>, empty: (T) -> Boolean = { false }, emptyText: String = "Henüz kayıt yok.", content: @Composable (T) -> Unit) {
    val data = loader.data
    when {
        data == null && loader.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Gold) }
        data == null -> CenteredMessage(loader.error ?: "Yüklenemedi.", action = "Tekrar dene") { loader.reload() }
        empty(data) -> CenteredMessage(emptyText)
        else -> content(data)
    }
}

@Composable
fun CenteredMessage(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(text, color = Brand.Muted, textAlign = TextAlign.Center, fontSize = 14.sp)
        if (action != null) {
            Spacer(Modifier.height(14.dp))
            GhostButton(action, onClick = onAction, height = 42.dp)
        }
    }
}

/** Kart görünümlü satır kutusu. */
@Composable
fun CardBox(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Brand.Surface2, Brand.Surface)))
            .border(1.dp, if (highlight) Brand.Gold.copy(alpha = 0.7f) else Brand.Line, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        content = content,
    )
}

/** Sayı rozeti. */
@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier
            .offset(x = 6.dp, y = (-4).dp)
            .clip(RoundedCornerShape(50))
            .background(Brand.Danger)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) { Text(if (count > 99) "99+" else count.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
}

/** "2026-11-30 14:05:00" -> "30.11 14:05" */
fun shortDate(raw: String): String {
    val m = Regex("""(\d{4})-(\d{2})-(\d{2})[ T](\d{2}):(\d{2})""").find(raw) ?: return raw
    val (_, mo, d, h, mi) = m.destructured
    return "$d.$mo $h:$mi"
}
