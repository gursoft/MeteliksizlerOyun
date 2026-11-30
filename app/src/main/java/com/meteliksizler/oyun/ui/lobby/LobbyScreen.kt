package com.meteliksizler.oyun.ui.lobby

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.ApiException
import com.meteliksizler.oyun.data.Lobby
import com.meteliksizler.oyun.data.LobbyData
import com.meteliksizler.oyun.data.SeatInfo
import com.meteliksizler.oyun.data.TableSummary
import com.meteliksizler.oyun.ui.components.Avatar
import com.meteliksizler.oyun.ui.components.BrandBackground
import com.meteliksizler.oyun.ui.components.CoinBadge
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.Pill
import com.meteliksizler.oyun.ui.theme.Brand
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbyScreen(game: String, onBack: () -> Unit, onEnterTable: (Int, String) -> Unit, onLogout: () -> Unit, initialSalonId: Int = 0) {
    val app = LocalContext.current.applicationContext as MetelikApp
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<LobbyData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedLobbyId by remember { mutableIntStateOf(initialSalonId) }
    var showCreate by remember { mutableStateOf(false) }
    var passwordFor by remember { mutableStateOf<Pair<TableSummary, Int>?>(null) }
    var joining by remember { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(false) }

    suspend fun load() {
        try {
            val fresh = app.api.lobby(game)
            data = fresh
            error = null
            if (fresh.lobbies.none { it.id == selectedLobbyId }) selectedLobbyId = fresh.lobbies.firstOrNull()?.id ?: 0
        } catch (e: ApiException) {
            if (e.status == 401) { app.logout(); onLogout(); return }
            error = e.message
        } finally {
            loading = false
        }
    }

    fun join(table: TableSummary, seatNo: Int, password: String = "") {
        if (joining) return
        if (table.passwordProtected && !table.myMember && password.isEmpty()) { passwordFor = table to seatNo; return }
        joining = true
        scope.launch {
            try {
                val joined = app.api.joinTable(table.id, seatNo, password)
                onEnterTable(joined.tableId, joined.gameType.ifBlank { game })
            } catch (e: ApiException) {
                error = e.message
                load()
            } finally { joining = false }
        }
    }

    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    LaunchedEffect(resumed) {
        while (resumed) {
            load()
            delay(8000)
        }
    }

    val lobbies = data?.lobbies.orEmpty()
    val tables = data?.tables.orEmpty().filter { selectedLobbyId == 0 || it.lobbyId == selectedLobbyId }
        .sortedWith(compareByDescending<TableSummary> { it.myMember }.thenBy { if (it.state == "open") 0 else 1 }.thenByDescending { it.playerCount })
    val user = app.auth?.user

    BrandBackground {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", tint = Brand.Cream) }
                Column(Modifier.weight(1f)) {
                    Text("${com.meteliksizler.oyun.ui.games.gameTitle(game)} Salonları", color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    Text("Web ve mobil oyuncular aynı masalarda", color = Brand.Muted, fontSize = 12.sp)
                }
                CoinBadge(user?.walletBalance ?: 0, Modifier.padding(end = 10.dp))
            }

            if (lobbies.isNotEmpty()) {
                val index = lobbies.indexOfFirst { it.id == selectedLobbyId }.coerceAtLeast(0)
                ScrollableTabRow(
                    selectedTabIndex = index,
                    edgePadding = 12.dp,
                    containerColor = Color.Transparent,
                    contentColor = Brand.Gold,
                    divider = {},
                    indicator = { positions ->
                        if (index < positions.size) TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(positions[index]), color = Brand.Gold)
                    },
                ) {
                    lobbies.forEach { lobby ->
                        Tab(
                            selected = lobby.id == selectedLobbyId,
                            onClick = { selectedLobbyId = lobby.id },
                            text = { LobbyTabLabel(lobby, lobby.id == selectedLobbyId) },
                        )
                    }
                }
            }

            error?.let {
                Text(
                    it,
                    color = Color(0xFFFFC9C5),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .background(Brand.Danger.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        .clickable { error = null }
                        .padding(10.dp),
                )
            }

            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { refreshing = true; scope.launch { load(); refreshing = false } },
                modifier = Modifier.weight(1f),
            ) {
                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Gold) }
                    tables.isEmpty() -> EmptyTables(game, Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { showCreate = true }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(330.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        lobbies.firstOrNull { it.id == selectedLobbyId }?.takeIf { it.description.isNotBlank() || it.minScore > 0 }?.let { lobby ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    listOfNotNull(lobby.description.takeIf { it.isNotBlank() }, if (lobby.minScore > 0) "Min. puan: ${lobby.minScore}" else null).joinToString(" · "),
                                    color = Brand.Muted,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                        items(tables, key = { it.id }) { table ->
                            TableCard(table, game, joining, onSeat = { seat -> join(table, seat) }, onEnter = { join(table, 0) })
                        }
                    }
                }
            }
        }

        if (user?.canCreateTable != false) {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text("Masa Aç", fontWeight = FontWeight.ExtraBold) },
                containerColor = Brand.Gold,
                contentColor = Color(0xFF2A1A00),
                modifier = Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(18.dp),
            )
        }
        if (joining) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Brand.Gold)
            }
        }
    }

    if (showCreate) {
        CreateTableDialog(
            lobbies = lobbies,
            initialLobbyId = selectedLobbyId,
            username = user?.username ?: "Oyuncu",
            onDismiss = { showCreate = false },
            game = game,
            onCreate = { lobbyId, name, rounds, startPts, seconds, paired, password, bots, spectators, chat, setBusy, setError ->
                scope.launch {
                    setBusy(true)
                    try {
                        val created = app.api.createTable(game, lobbyId, name, rounds, startPts, seconds, paired, password, bots, spectators, chat)
                        showCreate = false
                        onEnterTable(created.tableId, created.gameType.ifBlank { game })
                    } catch (e: ApiException) {
                        setError(e.message ?: "Masa oluşturulamadı.")
                    } finally { setBusy(false) }
                }
            },
        )
    }

    passwordFor?.let { (table, seat) ->
        var pwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passwordFor = null },
            icon = { Icon(Icons.Rounded.Lock, null, tint = Brand.Gold) },
            title = { Text("Şifreli masa") },
            text = {
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Masa şifresi") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = fieldColors(),
                )
            },
            confirmButton = { TextButton(enabled = pwd.isNotBlank(), onClick = { passwordFor = null; join(table, seat, pwd) }) { Text("Katıl", color = Brand.Gold) } },
            dismissButton = { TextButton(onClick = { passwordFor = null }) { Text("Vazgeç") } },
            containerColor = Brand.Surface,
        )
    }
}

@Composable
private fun LobbyTabLabel(lobby: Lobby, selected: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(lobby.name, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (selected) Brand.Gold else Brand.Cream)
        Text("${lobby.openCount} açık · ${lobby.tableCount} masa", fontSize = 11.sp, color = Brand.Muted)
    }
}

@Composable
private fun EmptyTables(game: String, modifier: Modifier, onCreate: () -> Unit) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Spacer(Modifier.height(40.dp))
        Text(gameIcon(game), fontSize = 54.sp)
        Spacer(Modifier.height(12.dp))
        Text("Bu salonda henüz masa yok", color = Brand.Cream, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(6.dp))
        Text("İlk masayı sen aç, rakipler web ve mobilden katılsın.", color = Brand.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        GoldButton("Masa Aç", onClick = onCreate, height = 46.dp)
    }
}

@Composable
private fun TableCard(table: TableSummary, game: String, busy: Boolean, onSeat: (Int) -> Unit, onEnter: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val open = table.state == "open"
    val full = table.playerCount >= table.maxPlayers
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Brand.Surface2, Brand.Surface)))
            .border(1.dp, if (table.myMember) Brand.Gold else Brand.Line, shape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Masa sahibinin özel simgesi yoksa oyunun simgesi gösterilir.
            val icon = table.icon.takeIf { it.isNotBlank() && it != "🎲" } ?: gameIcon(table.gameType.ifBlank { game })
            Text(icon, fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(table.name, color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (table.passwordProtected) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.Lock, "Şifreli", tint = Brand.Gold, modifier = Modifier.size(15.dp))
                    }
                }
                Text(table.displayNumber, color = Brand.Muted, fontSize = 12.sp)
            }
            when {
                table.myMember -> Pill("Masandasın", color = Brand.Gold)
                open -> Pill("Açık ${table.playerCount}/${table.maxPlayers}", color = Brand.Success)
                else -> Pill("Oynanıyor", color = Brand.Info)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            table.seats.forEach { seat ->
                SeatBubble(seat, enabled = open && !busy && seat.userId == null && !table.myMember) { onSeat(seat.seatNo) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${table.roundLimit} el · ${if (table.teamMode == "paired") "Eşli" else if (table.maxPlayers == 2) "2 kişilik" else "Tekli"} · ${table.turnSeconds} sn" +
                    if (table.spectatorCount > 0) " · 👁 ${table.spectatorCount}" else "",
                color = Brand.Muted,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
            when {
                table.myMember -> GoldButton("Masaya Dön", onClick = onEnter, height = 38.dp, enabled = !busy)
                open && !full -> GoldButton("Otur", onClick = onEnter, height = 38.dp, enabled = !busy)
            }
        }
    }
}

fun gameIcon(code: String): String = when (code) {
    "okey101", "classic" -> "🀄"
    "pisti" -> "🃏"
    "batak" -> "♠️"
    "pool8" -> "🎱"
    "chess" -> "♟️"
    "tavla" -> "🎲"
    "mangala" -> "🪨"
    else -> "🎮"
}

@Composable
private fun SeatBubble(seat: SeatInfo, enabled: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(70.dp)) {
        if (seat.userId != null) {
            Avatar(seat.username ?: "?", seat.avatarUrl, 44.dp, isBot = seat.isBot)
        } else {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (enabled) Brand.Gold.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.2f))
                    .border(1.5.dp, if (enabled) Brand.Gold.copy(alpha = 0.7f) else Brand.Line, CircleShape)
                    .clickable(enabled = enabled, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) { Text("+", color = if (enabled) Brand.Gold else Brand.Muted, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            seat.username ?: if (enabled) "Otur" else "Boş",
            color = if (seat.userId != null) Brand.Cream else Brand.Muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Brand.Gold,
    unfocusedBorderColor = Color(0xFF35584A),
    focusedLabelColor = Brand.Gold,
    cursorColor = Brand.Gold,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateTableDialog(
    lobbies: List<Lobby>,
    initialLobbyId: Int,
    username: String,
    game: String,
    onDismiss: () -> Unit,
    onCreate: (lobbyId: Int, name: String, rounds: Int, startingPoints: Int, seconds: Int, paired: Boolean, password: String, bots: Boolean, spectators: Boolean, chat: Boolean, setBusy: (Boolean) -> Unit, setError: (String) -> Unit) -> Unit,
) {
    var lobbyId by remember { mutableIntStateOf(if (initialLobbyId > 0) initialLobbyId else lobbies.firstOrNull()?.id ?: 0) }
    var name by remember { mutableStateOf("$username masası".take(80)) }
    val roundOptions = when (game) {
        "okey101", "batak" -> listOf(3, 5, 7, 9, 11)
        "pool8", "chess", "tavla", "mangala" -> listOf(1, 3, 5, 7)
        else -> emptyList()
    }
    val pointOptions = when (game) {
        "classic" -> listOf(20, 50, 100)
        "pisti" -> listOf(51, 101, 151, 201)
        else -> emptyList()
    }
    val teamAllowed = game == "classic" || game == "okey101"
    var rounds by remember { mutableIntStateOf(if (5 in roundOptions) 5 else roundOptions.firstOrNull() ?: 5) }
    var startingPoints by remember { mutableIntStateOf(if (game == "pisti") 101 else pointOptions.firstOrNull() ?: 0) }
    var seconds by remember { mutableIntStateOf(45) }
    var paired by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var bots by remember { mutableStateOf(false) }
    var spectators by remember { mutableStateOf(true) }
    var chat by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Yeni ${com.meteliksizler.oyun.ui.games.gameTitle(game)} masası", fontWeight = FontWeight.ExtraBold) },
        containerColor = Brand.Surface,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                error?.let { Text(it, color = Brand.Danger, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }
                OutlinedTextField(name, { name = it.take(80) }, label = { Text("Masa adı") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors())
                Spacer(Modifier.height(12.dp))
                if (lobbies.size > 1) {
                    Label("Salon")
                    ChipRow(lobbies.map { it.id to it.name }, lobbyId) { lobbyId = it }
                }
                if (roundOptions.isNotEmpty()) {
                    Label(if (game in setOf("okey101", "batak")) "El sayısı" else "Set / oyun sayısı")
                    ChipRow(roundOptions.map { it to "$it" }, rounds) { rounds = it }
                }
                if (pointOptions.isNotEmpty()) {
                    Label(if (game == "pisti") "Bitiş puanı" else "Başlangıç puanı")
                    ChipRow(pointOptions.map { it to "$it" }, startingPoints) { startingPoints = it }
                }
                Label("Hamle süresi")
                ChipRow(listOf(30, 45, 60).map { it to "$it sn" }, seconds) { seconds = it }
                if (teamAllowed) {
                    Label("Oyun türü")
                    ChipRow(listOf(0 to "Tekli", 1 to "Eşli"), if (paired) 1 else 0) { paired = it == 1 }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    password, { password = it.take(40) },
                    label = { Text("Masa şifresi (isteğe bağlı)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(6.dp))
                SwitchRow("Boş koltukları botla doldur", bots) { bots = it }
                SwitchRow("Seyirciye izin ver", spectators) { spectators = it }
                SwitchRow("Masa sohbeti açık", chat) { chat = it }
            }
        },
        confirmButton = {
            GoldButton(
                "Masayı Aç",
                enabled = lobbyId > 0 && name.trim().length >= 3 && (password.isEmpty() || password.length >= 4),
                loading = busy,
                height = 44.dp,
                onClick = {
                    error = null
                    onCreate(lobbyId, name.trim(), rounds, startingPoints, seconds, paired && teamAllowed, password, bots, spectators, chat, { busy = it }, { error = it })
                },
            )
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun Label(text: String) {
    Text(text, color = Brand.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(options: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Brand.Gold,
                    selectedLabelColor = Color(0xFF2A1A00),
                    labelColor = Brand.Cream,
                ),
            )
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Brand.Cream, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF2A1A00), checkedTrackColor = Brand.Gold),
        )
    }
}
