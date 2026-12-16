package com.meteliksizler.oyun.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.ApiException
import com.meteliksizler.oyun.data.PrivateMessage
import com.meteliksizler.oyun.data.UserCard
import com.meteliksizler.oyun.ui.components.AvatarWithPresence
import com.meteliksizler.oyun.ui.components.CardBox
import com.meteliksizler.oyun.ui.components.CenteredMessage
import com.meteliksizler.oyun.ui.components.LoaderContent
import com.meteliksizler.oyun.ui.components.ScreenScaffold
import com.meteliksizler.oyun.ui.components.hexColor
import com.meteliksizler.oyun.ui.components.rememberLoader
import com.meteliksizler.oyun.ui.components.shortDate
import com.meteliksizler.oyun.ui.theme.Brand
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.meteliksizler.oyun.LocalApp
import com.meteliksizler.oyun.platform.showToast

/** Özel mesaj konuşmaları (messages.php). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesTab(onOpenChat: (Int) -> Unit) {
    val app = LocalApp.current
    val loader = rememberLoader { app.api.contacts() }
    LifecycleResumeEffect(Unit) {
        loader.reload(silent = true)
        onPauseOrDispose { }
    }
    PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
        LoaderContent(loader, empty = { it.isEmpty() }, emptyText = "Henüz mesajın yok. Bir oyuncunun profilinden mesaj gönderebilirsin.") { contacts ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("Mesajlar", color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp) }
                items(contacts.filter { it.user.id !in app.blockedIds }, key = { it.user.id }) { c ->
                    CardBox(onClick = { onOpenChat(c.user.id) }, highlight = c.unread > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvatarWithPresence(c.user.username, c.user.avatarUrl, 46.dp, c.user.presence)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.user.username, color = hexColor(c.user.nickColor, Brand.Cream), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(shortDate(c.lastMessageAt), color = Brand.Muted, fontSize = 11.sp)
                                }
                                Text(c.lastMessage, color = if (c.unread > 0) Brand.Cream else Brand.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (c.unread > 0) {
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.clip(RoundedCornerShape(50)).background(Brand.Gold).padding(horizontal = 7.dp, vertical = 2.dp)) {
                                    Text("${c.unread}", color = androidx.compose.ui.graphics.Color(0xFF2A1A00), fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Tek kişiyle konuşma. Yeni mesajlar 5 sn'de bir çekilir. Gelen mesaja uzun basınca şikâyet edilir. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(userId: Int, onBack: () -> Unit, onOpenUser: (Int) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var other by remember { mutableStateOf<UserCard?>(null) }
    var canMessage by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<PrivateMessage>() }
    var error by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(false) }
    // Şikâyet: null = kapalı, 0 = oyuncunun kendisi, >0 = belirli bir özel mesaj.
    var reportMessageId by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()

    suspend fun refresh() {
        try {
            val after = messages.lastOrNull()?.id ?: 0
            val t = app.api.thread(userId, after)
            other = t.user
            canMessage = t.canMessage
            val known = messages.map { it.id }.toSet()
            t.messages.filter { it.id !in known }.forEach { messages.add(it) }
            error = null
        } catch (e: ApiException) {
            if (e.status == 401) { app.logout(); app.sessionExpired = true }
            if (messages.isEmpty()) error = e.message
        }
    }

    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    LaunchedEffect(resumed) {
        while (resumed) { refresh(); delay(5000) }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }

    fun send() {
        val msg = text.trim()
        if (msg.isEmpty() || sending) return
        sending = true
        scope.launch {
            try {
                app.api.social("private_message", userId, message = msg.take(500))
                text = ""
                refresh()
            } catch (e: ApiException) {
                showToast(e.message, long = true)
            } finally { sending = false }
        }
    }

    ScreenScaffold(
        title = other?.username ?: "Mesajlar",
        subtitle = other?.presence?.label,
        onBack = onBack,
        actions = {
            other?.let { u ->
                TextButton(onClick = { reportMessageId = 0 }) { Text("Şikâyet et", color = Brand.Danger, fontSize = 13.sp) }
                Box(Modifier.padding(end = 10.dp).clickable { onOpenUser(u.id) }) {
                    AvatarWithPresence(u.username, u.avatarUrl, 36.dp, u.presence)
                }
            }
        },
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    error != null && messages.isEmpty() -> CenteredMessage(error ?: "")
                    messages.isEmpty() -> CenteredMessage("Henüz mesaj yok. İlk mesajı sen yaz.")
                    else -> LazyColumn(state = listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(if (userId in app.blockedIds) messages.filter { it.mine } else messages, key = { it.id }) { m ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                                Column(
                                    Modifier
                                        .widthIn(max = 300.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .combinedClickable(onClick = {}, onLongClick = { if (!m.mine) reportMessageId = m.id })
                                        .background(if (m.mine) Brand.Felt else Brand.Surface3)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(m.message, color = Brand.Cream, fontSize = 14.sp)
                                    Text(shortDate(m.createdAt) + if (m.mine && m.read) " · okundu" else "", color = Brand.Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.End))
                                }
                            }
                        }
                    }
                }
            }
            if (messages.any { !it.mine }) Text(
                "Uygunsuz bir mesajı bildirmek için mesaja basılı tutun.",
                color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp),
            )
            if (canMessage) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(500) },
                        placeholder = { Text("Mesaj yazın") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Gold, cursorColor = Brand.Gold),
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = { send() }, enabled = text.isNotBlank() && !sending) {
                        Icon(Icons.AutoMirrored.Rounded.Send, "Gönder", tint = if (text.isNotBlank()) Brand.Gold else Brand.Muted, modifier = Modifier.size(26.dp))
                    }
                }
            } else if (other != null) {
                Text(
                    "Bu kullanıcıya mesaj gönderilemiyor (engel, site oyuncusu veya kapalı mesajlaşma).",
                    color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(14.dp),
                )
            }
        }
    }

    reportMessageId?.let { mid ->
        com.meteliksizler.oyun.ui.game.ReportDialog(
            targetName = other?.username ?: "Oyuncu",
            onSubmit = { reason, details ->
                reportMessageId = null
                scope.launch {
                    try { showToast(app.api.reportUser(userId, reason, details, mid), long = true) }
                    catch (e: ApiException) { showToast(e.message, long = true) }
                }
            },
            onDismiss = { reportMessageId = null },
        )
    }
}
