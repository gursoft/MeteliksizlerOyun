package com.meteliksizler.oyun.ui.home

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TableRestaurant
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.ApiException
import com.meteliksizler.oyun.data.GameInfo
import com.meteliksizler.oyun.data.Presence
import com.meteliksizler.oyun.data.Tile
import com.meteliksizler.oyun.ui.components.AvatarWithPresence
import com.meteliksizler.oyun.ui.components.BrandBackground
import com.meteliksizler.oyun.ui.components.BrandLogo
import com.meteliksizler.oyun.ui.components.CoinBadge
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.Pill
import com.meteliksizler.oyun.ui.components.PresencePicker
import com.meteliksizler.oyun.ui.components.TileFace
import com.meteliksizler.oyun.ui.components.hexColor
import com.meteliksizler.oyun.ui.components.runAction
import com.meteliksizler.oyun.ui.social.FriendsTab
import com.meteliksizler.oyun.ui.social.MessagesTab
import com.meteliksizler.oyun.ui.social.ProfileTab
import com.meteliksizler.oyun.ui.social.SalonsTab
import com.meteliksizler.oyun.ui.theme.Brand
import kotlinx.coroutines.delay

/** Mobilde native olarak oynanabilen oyunlar. */
val MOBILE_GAMES = setOf("okey101", "classic", "pisti", "pool8", "chess", "tavla", "batak", "mangala")

/** Ana sayfa yönlendirmeleri. */
class HomeNav(
    val openLobby: (game: String, salonId: Int) -> Unit,
    val openChat: (userId: Int) -> Unit,
    val openUser: (userId: Int) -> Unit,
    val openMarket: () -> Unit,
    val openNotifications: () -> Unit,
    val openMyTables: () -> Unit,
    val openRadio: () -> Unit,
    val logout: () -> Unit,
)

private enum class HomeTab(val label: String, val icon: ImageVector) {
    Games("Oyunlar", Icons.Rounded.SportsEsports),
    Salons("Salonlar", Icons.Rounded.MeetingRoom),
    Friends("Arkadaşlar", Icons.Rounded.Groups),
    Messages("Mesajlar", Icons.AutoMirrored.Rounded.Chat),
    Profile("Profil", Icons.Rounded.Person),
}

@Composable
fun HomeScreen(nav: HomeNav, initialTab: String? = null) {
    val app = LocalContext.current.applicationContext as MetelikApp
    var tab by rememberSaveable(initialTab) { mutableStateOf(HomeTab.entries.firstOrNull { it.name.equals(initialTab, ignoreCase = true) } ?: HomeTab.Games) }
    var resumed by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    // "Görüldü" sinyali + rozet sayaçları (web'deki presence.php ile aynı, 45 sn'de bir).
    LaunchedEffect(Unit) { app.radio.attach() }
    LaunchedEffect(resumed) {
        while (resumed) {
            try {
                val (status, counters, _) = app.api.presence()
                app.presence = status
                app.counters = counters
            } catch (e: ApiException) {
                if (e.status == 401) { app.logout(); app.sessionExpired = true }
            }
            delay(45_000)
        }
    }

    BrandBackground {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    HomeTab.Games -> GamesTab(nav)
                    HomeTab.Salons -> SalonsTab(onOpen = nav.openLobby)
                    HomeTab.Friends -> FriendsTab(onOpenUser = nav.openUser, onOpenChat = nav.openChat)
                    HomeTab.Messages -> MessagesTab(onOpenChat = nav.openChat)
                    HomeTab.Profile -> ProfileTab(onOpenMarket = nav.openMarket, onLogout = nav.logout)
                }
            }
            com.meteliksizler.oyun.ui.social.RadioMiniBar(onOpen = nav.openRadio)
            NavigationBar(containerColor = Brand.Surface, tonalElevation = 0.dp) {
                HomeTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = {
                            val count = when (t) {
                                HomeTab.Messages -> app.counters.unreadMessages
                                else -> 0
                            }
                            BadgedBox(badge = { if (count > 0) Badge(containerColor = Brand.Danger) { Text(if (count > 99) "99+" else "$count") } }) {
                                Icon(t.icon, t.label)
                            }
                        },
                        label = { Text(t.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF2A1A00),
                            indicatorColor = Brand.Gold,
                            selectedTextColor = Brand.Gold,
                            unselectedIconColor = Brand.Muted,
                            unselectedTextColor = Brand.Muted,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun GamesTab(nav: HomeNav) {
    val app = LocalContext.current.applicationContext as MetelikApp
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var auth by remember { mutableStateOf(app.auth) }
    var askLogout by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }

    LifecycleResumeEffect(Unit) {
        runAction(app, scope, { _, _ -> }) {
            val fresh = app.api.bootstrap()
            app.auth = fresh
            auth = fresh
            null
        }
        onPauseOrDispose { }
    }

    val user = auth?.user
    val games = auth?.games.orEmpty().ifEmpty { listOf(GameInfo("okey101", "101 Okey", "Heyecan dolu 101 Okey masaları.", "4 oyuncu", "101 veya 5 çift")) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 300.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandLogo(Modifier.weight(1f), compact = true)
                IconButton(onClick = nav.openRadio) { Icon(Icons.Rounded.Radio, "Canlı radyo", tint = if (app.radio.playing) Brand.Gold else Brand.Muted) }
                IconButton(onClick = nav.openMarket) { Icon(Icons.Rounded.Storefront, "Market", tint = Brand.Muted) }
                IconButton(onClick = nav.openNotifications) {
                    BadgedBox(badge = {
                        val n = app.counters.unreadNotifications
                        if (n > 0) Badge(containerColor = Brand.Danger) { Text(if (n > 99) "99+" else "$n") }
                    }) { Icon(Icons.Rounded.Notifications, "Bildirimler", tint = Brand.Muted) }
                }
                IconButton(onClick = { askLogout = true }) { Icon(Icons.AutoMirrored.Rounded.Logout, "Çıkış", tint = Brand.Muted) }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            WelcomeCard(
                username = user?.username ?: "Oyuncu",
                avatarUrl = user?.avatarUrl,
                nickColor = user?.nickColor,
                score = user?.score ?: 0,
                balance = user?.walletBalance ?: 0,
                presence = app.presence,
                onPresence = { p ->
                    val previous = app.presence
                    app.presence = p
                    runAction(app, scope, { msg, err ->
                        if (err) { app.presence = previous; Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                    }) {
                        val (status, counters, _) = app.api.presence(p)
                        app.presence = status
                        app.counters = counters
                        null
                    }
                },
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile("🪑", "Masalarım", Modifier.weight(1f), onClick = nav.openMyTables)
                QuickTile("🛒", "Market", Modifier.weight(1f), onClick = nav.openMarket)
                QuickTile("🔔", "Bildirimler", Modifier.weight(1f), badge = app.counters.unreadNotifications, onClick = nav.openNotifications)
                QuickTile("📻", "Radyo", Modifier.weight(1f), onClick = nav.openRadio)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("Oyunlar", color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, modifier = Modifier.padding(top = 4.dp))
        }
        val sorted = games.sortedByDescending { it.code in MOBILE_GAMES }
        items(sorted, key = { it.code }) { game ->
            val playable = game.code in MOBILE_GAMES
            GameCard(game, playable) {
                if (playable) nav.openLobby(game.code, 0)
                else info = "${game.title} şimdilik web sitesinde oynanabilir."
            }
        }
    }

    if (askLogout) {
        AlertDialog(
            onDismissRequest = { askLogout = false },
            title = { Text("Çıkış yapılsın mı?") },
            text = { Text("Bu cihazdaki oturumunuz kapatılacak.") },
            confirmButton = { TextButton(onClick = { askLogout = false; app.logout(); nav.logout() }) { Text("Çıkış yap", color = Brand.Danger) } },
            dismissButton = { TextButton(onClick = { askLogout = false }) { Text("Vazgeç") } },
            containerColor = Brand.Surface,
        )
    }
    info?.let { text ->
        AlertDialog(
            onDismissRequest = { info = null },
            title = { Text("Yakında mobilde") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { info = null }) { Text("Tamam") } },
            containerColor = Brand.Surface,
        )
    }
}

@Composable
private fun WelcomeCard(
    username: String,
    avatarUrl: String?,
    nickColor: String?,
    score: Int,
    balance: Int,
    presence: Presence,
    onPresence: (Presence) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Brand.Surface3, Brand.Surface)))
            .border(1.dp, Brand.Line, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarWithPresence(username, avatarUrl, 62.dp, presence)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Hoş geldin", color = Brand.Muted, fontSize = 13.sp)
            Text(username, color = hexColor(nickColor, Brand.Cream), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PresencePicker(presence, onPresence)
                Spacer(Modifier.width(6.dp))
                Pill("⭐ $score")
            }
        }
        CoinBadge(balance)
    }
}

@Composable
private fun QuickTile(emoji: String, label: String, modifier: Modifier, badge: Int = 0, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brand.Surface2)
            .border(1.dp, Brand.Line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Text(emoji, fontSize = 24.sp)
            if (badge > 0) {
                Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(RoundedCornerShape(50)).background(Brand.Danger))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Brand.Cream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GameCard(game: GameInfo, playable: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (playable) Brush.linearGradient(listOf(Color(0xFF13734A), Brand.FeltDeep, Color(0xFF062A1B)))
                else Brush.linearGradient(listOf(Brand.Surface2, Brand.Surface))
            )
            .border(1.dp, if (playable) Brand.Gold.copy(alpha = 0.55f) else Brand.Line, shape)
            .clickable(onClick = onClick)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp, 52.dp), contentAlignment = Alignment.Center) {
                if (game.code.startsWith("okey") || game.code == "classic") {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TileFace(Tile(1, "red", 10, false), 19.dp)
                        TileFace(Tile(2, "blue", 1, false), 19.dp)
                        TileFace(Tile(3, "black", 1, false), 19.dp)
                    }
                } else {
                    Text(gameEmoji(game.code), fontSize = 34.sp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(game.title, color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                if (game.meta.isNotBlank()) Text(game.meta, color = Brand.Muted, fontSize = 12.sp)
            }
            if (playable) Pill("Mobil", color = Brand.Success) else Pill("Web", color = Brand.Muted)
        }
        Spacer(Modifier.height(10.dp))
        Text(game.description, color = Brand.Cream.copy(alpha = 0.8f), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (playable) {
            Spacer(Modifier.height(14.dp))
            GoldButton("Masalara Git", onClick = onClick, modifier = Modifier.fillMaxWidth(), height = 46.dp)
        }
    }
}

fun gameEmoji(code: String) = when (code) {
    "pisti" -> "🃏"
    "pool8" -> "🎱"
    "chess" -> "♟️"
    "tavla" -> "🎲"
    "batak" -> "♠️"
    "mangala" -> "🪨"
    else -> "🀄"
}

