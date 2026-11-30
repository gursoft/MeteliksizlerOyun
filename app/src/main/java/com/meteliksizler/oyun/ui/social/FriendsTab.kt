package com.meteliksizler.oyun.ui.social

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.UserCard
import com.meteliksizler.oyun.ui.components.AvatarWithPresence
import com.meteliksizler.oyun.ui.components.CardBox
import com.meteliksizler.oyun.ui.components.CenteredMessage
import com.meteliksizler.oyun.ui.components.LoaderContent
import com.meteliksizler.oyun.ui.components.hexColor
import com.meteliksizler.oyun.ui.components.rememberLoader
import com.meteliksizler.oyun.ui.components.runAction
import com.meteliksizler.oyun.ui.theme.Brand

/** Arkadaşlar (friends.php): istekler, arkadaşlar, engellenenler. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsTab(onOpenUser: (Int) -> Unit, onOpenChat: (Int) -> Unit) {
    val app = LocalContext.current.applicationContext as MetelikApp
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loader = rememberLoader { app.api.friends() }

    fun act(action: String, user: UserCard) {
        runAction(app, scope, { msg, _ -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }) {
            val m = app.api.social(action, user.id, user.friendshipId)
            loader.reload(silent = true)
            m
        }
    }

    PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
        LoaderContent(loader) { data ->
            if (!data.enabled) { CenteredMessage("Arkadaşlık sistemi şu anda kapalı."); return@LoaderContent }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("Arkadaşlar", color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp) }
                if (data.incoming.isNotEmpty()) {
                    item { SectionLabel("Gelen istekler (${data.incoming.size})") }
                    items(data.incoming, key = { "in-${it.id}" }) { u ->
                        PersonRow(u, onClick = { onOpenUser(u.id) }) {
                            TextButton(onClick = { act("friend_accept", u) }) { Text("Kabul", color = Brand.Success, fontWeight = FontWeight.Bold) }
                            TextButton(onClick = { act("friend_reject", u) }) { Text("Reddet", color = Brand.Danger) }
                        }
                    }
                }
                item { SectionLabel("Arkadaşlarım (${data.friends.size})") }
                if (data.friends.isEmpty()) item { Text("Henüz arkadaşın yok. Bir oyuncunun profilinden istek gönderebilirsin.", color = Brand.Muted, fontSize = 13.sp) }
                items(data.friends, key = { "f-${it.id}" }) { u ->
                    PersonRow(u, subtitle = "${u.presence.label} · ⭐ ${u.score}", onClick = { onOpenUser(u.id) }) {
                        TextButton(onClick = { onOpenChat(u.id) }) { Text("Mesaj", color = Brand.Gold, fontWeight = FontWeight.Bold) }
                    }
                }
                if (data.outgoing.isNotEmpty()) {
                    item { SectionLabel("Gönderilen istekler") }
                    items(data.outgoing, key = { "out-${it.id}" }) { u ->
                        PersonRow(u, subtitle = "Yanıt bekleniyor", onClick = { onOpenUser(u.id) }) {
                            TextButton(onClick = { act("friend_remove", u) }) { Text("İptal", color = Brand.Muted) }
                        }
                    }
                }
                if (data.blocked.isNotEmpty()) {
                    item { SectionLabel("Engellenenler") }
                    items(data.blocked, key = { "b-${it.id}" }) { u ->
                        PersonRow(u, subtitle = "Engelli", showPresence = false) {
                            TextButton(onClick = { act("unblock", u) }) { Text("Engeli kaldır", color = Brand.Gold) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(text, color = Brand.GoldLight, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
}

@Composable
fun PersonRow(
    user: UserCard,
    subtitle: String? = null,
    showPresence: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    CardBox(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarWithPresence(user.username, user.avatarUrl, 44.dp, if (showPresence) user.presence else null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(user.username, color = hexColor(user.nickColor, Brand.Cream), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle ?: user.presence.label, color = Brand.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing()
        }
    }
}

