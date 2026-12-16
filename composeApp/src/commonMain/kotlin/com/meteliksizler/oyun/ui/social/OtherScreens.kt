package com.meteliksizler.oyun.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.EquipmentItem
import com.meteliksizler.oyun.data.NotificationTarget
import com.meteliksizler.oyun.data.equipmentTypeLabel
import com.meteliksizler.oyun.ui.components.AvatarWithPresence
import com.meteliksizler.oyun.ui.components.CardBox
import com.meteliksizler.oyun.ui.components.CoinBadge
import com.meteliksizler.oyun.ui.components.EquipmentPreview
import com.meteliksizler.oyun.ui.components.GhostButton
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.LoaderContent
import com.meteliksizler.oyun.ui.components.Pill
import com.meteliksizler.oyun.ui.components.ScreenScaffold
import com.meteliksizler.oyun.ui.components.formatCoin
import com.meteliksizler.oyun.ui.components.hexColor
import com.meteliksizler.oyun.ui.components.rememberLoader
import com.meteliksizler.oyun.ui.components.runAction
import com.meteliksizler.oyun.ui.components.shortDate
import com.meteliksizler.oyun.ui.home.gameEmoji
import com.meteliksizler.oyun.ui.theme.Brand
import com.meteliksizler.oyun.LocalApp
import com.meteliksizler.oyun.platform.showToast

/* ───────────────────────────── Bildirimler (notifications.php) ───────────────────────────── */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(onBack: () -> Unit, onOpenTarget: (NotificationTarget) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val loader = rememberLoader {
        val (items, counters) = app.api.notifications()
        app.counters = counters
        items
    }
    ScreenScaffold(
        title = "Bildirimler",
        onBack = onBack,
        subtitle = if (app.counters.unreadNotifications > 0) "${app.counters.unreadNotifications} okunmamış" else "Tümü okundu",
        actions = {
            if (app.counters.unreadNotifications > 0) TextButton(onClick = {
                runAction(app, scope, { m, _ -> showToast(m) }) {
                    app.counters = app.api.markNotification(null)
                    loader.reload(silent = true)
                    null
                }
            }) { Text("Tümünü okundu yap", color = Brand.Gold, fontSize = 13.sp) }
        },
    ) {
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
            LoaderContent(loader, empty = { it.isEmpty() }, emptyText = "Henüz bildiriminiz yok.") { items ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items, key = { it.id }) { n ->
                        CardBox(highlight = !n.read, onClick = {
                            if (!n.read) runAction(app, scope, { _, _ -> }) {
                                app.counters = app.api.markNotification(n.id)
                                loader.reload(silent = true)
                                null
                            }
                            n.target?.let(onOpenTarget)
                        }) {
                            Row(verticalAlignment = Alignment.Top) {
                                Box(Modifier.padding(top = 5.dp).size(9.dp).clip(CircleShape).background(if (n.read) Brand.Muted.copy(alpha = 0.3f) else Brand.Gold))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(n.title.ifBlank { "Bildirim" }, color = Brand.Cream, fontWeight = if (n.read) FontWeight.Medium else FontWeight.Bold)
                                    if (n.message.isNotBlank()) Text(n.message, color = Brand.Muted, fontSize = 13.sp)
                                    Text(shortDate(n.createdAt), color = Brand.Muted.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ───────────────────────────── Oyuncu profili (user.php?id=) ───────────────────────────── */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(userId: Int, onBack: () -> Unit, onOpenChat: (Int) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val loader = rememberLoader(userId) { app.api.userProfile(userId) }
    var busy by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }

    fun act(action: String, friendshipId: Int = 0) {
        busy = true
        runAction(app, scope, { m, _ -> showToast(m); busy = false; loader.reload(silent = true) }) {
            when (action) {
                "block" -> app.blockUser(userId)
                "unblock" -> app.unblockUser(userId)
                else -> app.api.social(action, userId, friendshipId)
            }
        }
    }

    ScreenScaffold(title = loader.data?.card?.username ?: "Oyuncu", onBack = onBack, subtitle = loader.data?.rankName) {
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
            LoaderContent(loader) { p ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        CardBox {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                AvatarWithPresence(p.card.username, p.card.avatarUrl, 96.dp, p.card.presence)
                                Spacer(Modifier.height(10.dp))
                                Text(p.card.username, color = hexColor(p.card.nickColor, Brand.Cream), fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                                    Pill(p.card.presence.label, color = com.meteliksizler.oyun.ui.components.presenceColor(p.card.presence))
                                    p.rankName?.let { Pill(it, color = hexColor(p.rankColor, Brand.Gold)) }
                                    if (p.isBot) Pill("Bot", color = Brand.Muted)
                                    if (p.isGuest) Pill("Misafir", color = Brand.Muted)
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("⭐ ${p.score}  ·  ${p.gamesPlayed} oyun  ·  ${p.wins}G / ${p.losses}M / ${p.draws}B", color = Brand.Muted, fontSize = 13.sp)
                            }
                            if (!p.isOwn && !p.isBot) {
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (p.canMessage) GoldButton("Mesaj gönder", onClick = { onOpenChat(userId) }, height = 42.dp, modifier = Modifier.weight(1f))
                                    when (p.friendState) {
                                        "friends" -> GhostButton("Arkadaşlıktan çıkar", enabled = !busy, onClick = { act("friend_remove", p.friendshipId) }, height = 42.dp, color = Brand.Danger, modifier = Modifier.weight(1f))
                                        "outgoing" -> GhostButton("İstek gönderildi", enabled = false, onClick = {}, height = 42.dp, modifier = Modifier.weight(1f))
                                        "incoming" -> GoldButton("İsteği kabul et", enabled = !busy, onClick = { act("friend_accept", p.friendshipId) }, height = 42.dp, modifier = Modifier.weight(1f))
                                        else -> if (p.canFriend) GhostButton("Arkadaş ekle", enabled = !busy, onClick = { act("friend_request") }, height = 42.dp, modifier = Modifier.weight(1f))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (p.blockedByMe) GhostButton("Engeli kaldır", enabled = !busy, onClick = { act("unblock") }, height = 40.dp, color = Brand.Muted, modifier = Modifier.weight(1f))
                                    else GhostButton("Engelle", enabled = !busy, onClick = { confirmBlock = true }, height = 40.dp, color = Brand.Danger, modifier = Modifier.weight(1f))
                                    GhostButton("Şikâyet et", enabled = !busy, onClick = { reporting = true }, height = 40.dp, color = Brand.Danger, modifier = Modifier.weight(1f))
                                }
                                if (p.blockedMe) Text("Bu oyuncu sizinle iletişimi kapattı.", color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                    item {
                        CardBox {
                            Text("Hakkında", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            if (p.private && !p.isOwn) Text("🔒 Bu profil gizli.", color = Brand.Muted, fontSize = 13.sp)
                            else {
                                if (p.fullName.isNotBlank()) Text(p.fullName, color = Brand.Cream)
                                if (p.location.isNotBlank()) Text("📍 ${p.location}", color = Brand.Muted, fontSize = 13.sp)
                                Text(p.bio.ifBlank { "Henüz bir açıklama yazılmamış." }, color = Brand.Cream, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    if (p.stats.isNotEmpty()) item { StatsCard(p.stats) }
                }
            }
        }
    }

    if (reporting) com.meteliksizler.oyun.ui.game.ReportDialog(
        targetName = loader.data?.card?.username ?: "Oyuncu",
        onSubmit = { reason, details ->
            reporting = false
            busy = true
            runAction(app, scope, { m, _ -> showToast(m); busy = false }) { app.api.reportUser(userId, reason, details) }
        },
        onDismiss = { reporting = false },
    )

    if (confirmBlock) AlertDialog(
        onDismissRequest = { confirmBlock = false },
        containerColor = Brand.Surface,
        title = { Text("Oyuncuyu engelle") },
        text = { Text("Engellediğiniz oyuncunun mesajları ve masa sohbeti yazıları hemen gizlenir, size mesaj ve arkadaşlık isteği gönderemez. Varsa arkadaşlığınız kaldırılır ve durum yöneticilere bildirilir.") },
        confirmButton = { TextButton(onClick = { confirmBlock = false; act("block") }) { Text("Engelle", color = Brand.Danger) } },
        dismissButton = { TextButton(onClick = { confirmBlock = false }) { Text("Vazgeç") } },
    )
}

/* ───────────────────────────── Masalarım (tables.php) ───────────────────────────── */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyTablesScreen(onBack: () -> Unit, onOpenTable: (Int, String) -> Unit) {
    val app = LocalApp.current
    val loader = rememberLoader { app.api.myTables() }
    ScreenScaffold(title = "Masalarım", onBack = onBack, subtitle = "Oturduğunuz masalar") {
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
            LoaderContent(loader, empty = { it.isEmpty() }, emptyText = "Şu an oturduğunuz bir masa yok.") { tables ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tables, key = { it.id }) { t ->
                        CardBox(onClick = { onOpenTable(t.id, t.gameType) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(Brand.Gold.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                                    Text(gameEmoji(t.gameType), fontSize = 22.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${t.displayNumber.ifBlank { "#${t.id}" }} · ${t.name}", color = Brand.Cream, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${t.gameTitle} · ${t.lobbyName}", color = Brand.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${t.playerCount}/${t.maxPlayers} oyuncu · Koltuk ${t.seatNo}", color = Brand.Muted, fontSize = 12.sp)
                                }
                                Pill(tableStateLabel(t.state), color = if (t.state == "playing") Brand.Success else Brand.Gold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tableStateLabel(state: String) = when (state) {
    "waiting" -> "Bekliyor"
    "playing" -> "Oyunda"
    "finished" -> "Bitti"
    else -> state
}

/* ───────────────────────────── Market (market.php) ───────────────────────────── */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketScreen(onBack: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val loader = rememberLoader { app.api.market() }
    var filter by remember { mutableStateOf<String?>(null) }
    var buying by remember { mutableStateOf<EquipmentItem?>(null) }
    var busyId by remember { mutableStateOf(0) }

    fun act(action: String, item: EquipmentItem) {
        busyId = item.id
        runAction(app, scope, { m, _ -> showToast(m); busyId = 0 }) {
            val result = app.api.marketAction(action, item.id)
            loader.data = result
            busyId = 0
            if (action == "buy") "${item.name} satın alındı." else "${item.name} kullanılıyor."
        }
    }

    ScreenScaffold(title = "Market", onBack = onBack, subtitle = "Istakalar, taşlar, tahtalar ve kartlar", actions = {
        loader.data?.let { CoinBadge(it.first, Modifier.padding(end = 12.dp)) }
    }) {
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
            LoaderContent(loader, empty = { it.second.isEmpty() }, emptyText = "Markette şu an ürün yok.") { (balance, items) ->
                val types = items.map { it.type }.distinct()
                val shown = items.filter { filter == null || it.type == filter }
                Column {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Tümü") }, colors = chipColors())
                        types.forEach { t -> FilterChip(selected = filter == t, onClick = { filter = t }, label = { Text(equipmentTypeLabel(t)) }, colors = chipColors()) }
                    }
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item(key = "watch_ad") { WatchAdCard(onBalance = { b -> loader.data = loader.data?.copy(first = b) }) }
                        items(shown, key = { it.id }) { item ->
                            CardBox(highlight = item.equipped) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    EquipmentPreview(item.type, item.style, Modifier.size(width = 110.dp, height = 74.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Brand.Gold.copy(alpha = 0.25f), RoundedCornerShape(12.dp)))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, color = Brand.Cream, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(equipmentTypeLabel(item.type), color = Brand.GoldLight, fontSize = 12.sp)
                                        if (item.description.isNotBlank()) Text(item.description, color = Brand.Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (item.price > 0) "${formatCoin(item.price)} Coin" else "Ücretsiz", color = Brand.Success, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                    when {
                                        item.equipped -> Pill("✓ Kullanılıyor", color = Brand.Success)
                                        item.owned -> GhostButton("Kullan", enabled = busyId == 0, onClick = { act("equip", item) }, height = 38.dp)
                                        else -> GoldButton("Satın al", enabled = busyId == 0 && balance >= item.price, loading = busyId == item.id, onClick = { buying = item }, height = 38.dp)
                                    }
                                }
                            }
                        }
                        item {
                            Text(
                                "Masada kurucunun ekipmanı görünür. Siz de aynı türde ürün aldıysanız masada kendi ekipmanınızı seçebilirsiniz.",
                                color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    buying?.let { item ->
        AlertDialog(
            onDismissRequest = { buying = null },
            containerColor = Brand.Surface,
            title = { Text("Satın al") },
            text = { Text("${item.name} için ${formatCoin(item.price)} Coin ödenecek. Onaylıyor musunuz?") },
            confirmButton = { TextButton(onClick = { buying = null; act("buy", item) }) { Text("Satın al", color = Brand.Gold) } },
            dismissButton = { TextButton(onClick = { buying = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Brand.Gold.copy(alpha = 0.22f),
    selectedLabelColor = Brand.GoldLight,
    labelColor = Brand.Muted,
)
