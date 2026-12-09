package com.meteliksizler.oyun.ui.social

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.ApiException
import com.meteliksizler.oyun.data.GameStat
import com.meteliksizler.oyun.data.MyProfile
import com.meteliksizler.oyun.data.Presence
import com.meteliksizler.oyun.ui.components.AvatarWithPresence
import com.meteliksizler.oyun.ui.components.CardBox
import com.meteliksizler.oyun.ui.components.GhostButton
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.LoaderContent
import com.meteliksizler.oyun.ui.components.Pill
import com.meteliksizler.oyun.ui.components.PresencePicker
import com.meteliksizler.oyun.ui.components.formatCoin
import com.meteliksizler.oyun.ui.components.hexColor
import com.meteliksizler.oyun.ui.components.rememberLoader
import com.meteliksizler.oyun.ui.components.runAction
import com.meteliksizler.oyun.ui.components.shortDate
import com.meteliksizler.oyun.ui.theme.Brand
import kotlinx.coroutines.launch
import com.meteliksizler.oyun.json.JSONObject
import com.meteliksizler.oyun.LocalApp
import com.meteliksizler.oyun.platform.rememberAvatarPicker
import com.meteliksizler.oyun.platform.showToast

/** Profilim (profile.php): resim, bilgiler, durum, şifre, cüzdan, istatistik. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileTab(onOpenMarket: () -> Unit, onLogout: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val loader = rememberLoader { app.api.myProfile() }
    var editing by remember { mutableStateOf(false) }
    var changingPassword by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }

    fun toast(msg: String) = showToast(msg, long = true)

    val picker = rememberAvatarPicker { bytes ->
        if (bytes == null) { toast("Resim okunamadı. JPG, PNG veya WEBP seçin."); return@rememberAvatarPicker }
        uploading = true
        scope.launch {
            try {
                toast(app.api.uploadAvatar(bytes))
                loader.reload(silent = true)
            } catch (e: ApiException) {
                if (e.status == 401) { app.logout(); app.sessionExpired = true }
                toast(e.message ?: "Yüklenemedi.")
            } finally { uploading = false }
        }
    }

    PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
        LoaderContent(loader) { p ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    CardBox {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.clickable(enabled = p.avatarUploadEnabled && !uploading && !p.user.isGuest) {
                                picker()
                            }) {
                                AvatarWithPresence(p.user.username, p.user.avatarUrl, 84.dp, app.presence)
                                if (uploading) CircularProgressIndicator(Modifier.size(84.dp), color = Brand.Gold, strokeWidth = 3.dp)
                                else if (p.avatarUploadEnabled && !p.user.isGuest) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).size(26.dp).clip(CircleShape).background(Brand.Gold).border(2.dp, Brand.Bg, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) { Text("📷", fontSize = 12.sp) }
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.user.username, color = hexColor(p.user.nickColor, Brand.Cream), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                                Text(p.email, color = Brand.Muted, fontSize = 12.sp)
                                Spacer(Modifier.height(6.dp))
                                PresencePicker(app.presence, onSelect = { status ->
                                    val previous = app.presence
                                    app.presence = status
                                    runAction(app, scope, { m, err -> if (err) { app.presence = previous; toast(m) } }) {
                                        val (s, c, _) = app.api.presence(status)
                                        app.presence = s; app.counters = c
                                        null
                                    }
                                })
                            }
                        }
                        if (p.pendingAvatar) {
                            Spacer(Modifier.height(10.dp))
                            Pill("Yeni resminiz yönetici onayı bekliyor", color = Brand.Gold)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GoldButton("Profili düzenle", onClick = { editing = true }, height = 40.dp, modifier = Modifier.weight(1f))
                            if (!p.user.isGuest) GhostButton("Şifre", onClick = { changingPassword = true }, height = 40.dp)
                        }
                    }
                }
                item {
                    CardBox {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Oyun parası", color = Brand.Muted, fontSize = 12.sp)
                                Text("${formatCoin(p.balance)} Coin", color = Brand.Success, fontWeight = FontWeight.Black, fontSize = 24.sp)
                                Text("Kazanılan ${formatCoin(p.totalEarned)} · Harcanan ${formatCoin(p.totalSpent)}", color = Brand.Muted, fontSize = 11.sp)
                            }
                            GhostButton("Market", onClick = onOpenMarket, height = 40.dp, color = Brand.Success)
                        }
                    }
                }
                item {
                    CardBox {
                        Text("Bilgiler", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        InfoLine("Ad", p.fullName)
                        InfoLine("Konum", listOf(p.city, p.country).filter { it.isNotBlank() }.joinToString(", "))
                        InfoLine("Doğum tarihi", p.birthDate)
                        InfoLine("Hakkımda", p.bio)
                        InfoLine("Profil", if (p.profilePrivate) "Gizli (ayrıntılar yalnız size görünür)" else "Herkese açık")
                        InfoLine("Oyun", "${p.gamesPlayed} oyun · ${p.wins} galibiyet · ⭐ ${p.user.score}")
                    }
                }
                if (p.stats.isNotEmpty()) item { StatsCard(p.stats) }
                if (p.transactions.isNotEmpty()) item {
                    CardBox {
                        Text("Son işlemler", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
                        p.transactions.forEach { t ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.description.ifBlank { "İşlem" }, color = Brand.Cream, fontSize = 13.sp)
                                    Text(shortDate(t.createdAt), color = Brand.Muted, fontSize = 11.sp)
                                }
                                Text(
                                    (if (t.direction == "credit") "+" else "-") + formatCoin(t.amount),
                                    color = if (t.direction == "credit") Brand.Success else Brand.Danger, fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                item { WatchAdCard(onBalance = { loader.reload(silent = true) }) }
                item { GhostButton("Çıkış yap", onClick = { app.logout(); onLogout() }, color = Brand.Danger, modifier = Modifier.fillMaxWidth(), height = 44.dp) }
                item {
                    TextButton(onClick = { deletingAccount = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Hesabımı sil", color = Brand.Muted, fontSize = 13.sp)
                    }
                }
            }

            if (editing) EditProfileDialog(p, onDismiss = { editing = false }) { fields, done ->
                runAction(app, scope, { m, err -> toast(m); if (!err) { editing = false; loader.reload(silent = true) }; done() }) {
                    val (msg, auth) = app.api.saveProfile(fields)
                    app.auth = auth
                    msg
                }
            }
            if (deletingAccount) DeleteAccountDialog(isGuest = p.user.isGuest, onDismiss = { deletingAccount = false }) { password, confirm, done ->
                runAction(app, scope, { m, err ->
                    toast(m)
                    done()
                    if (!err) { deletingAccount = false; app.logout(); onLogout() }
                }) {
                    app.api.deleteAccount(password, confirm)
                    "Hesabınız silindi."
                }
            }
            if (changingPassword) PasswordDialog(onDismiss = { changingPassword = false }) { cur, new, confirm, done ->
                runAction(app, scope, { m, err -> toast(m); if (!err) changingPassword = false; done() }) {
                    val (msg, auth) = app.api.changePassword(cur, new, confirm)
                    app.auth = auth
                    msg
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = Brand.Muted, fontSize = 13.sp, modifier = Modifier.width(110.dp))
        Text(value.ifBlank { "—" }, color = Brand.Cream, fontSize = 13.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun StatsCard(stats: List<GameStat>) {
    CardBox {
        Text("Oyun istatistikleri", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("Oyun", "Oyn.", "G", "M", "B", "%").forEachIndexed { i, h ->
                Text(h, color = Brand.Muted, fontSize = 11.sp, modifier = if (i == 0) Modifier.weight(1f) else Modifier.width(38.dp), textAlign = if (i == 0) TextAlign.Start else TextAlign.End)
            }
        }
        stats.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(s.title, color = Brand.Cream, fontSize = 13.sp, modifier = Modifier.weight(1f))
                listOf(s.played, s.wins, s.losses, s.draws, s.winRate).forEach { v ->
                    Text("$v", color = Brand.Cream, fontSize = 13.sp, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun field(label: String, value: String, onChange: (String) -> Unit, maxLength: Int, singleLine: Boolean = true, keyboard: KeyboardType = KeyboardType.Text, password: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(maxLength)) },
        label = { Text(label) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Gold, focusedLabelColor = Brand.Gold, cursorColor = Brand.Gold),
    )
}

private val nickColors = listOf("#f4d37a", "#ffffff", "#7fd8ff", "#7dffa0", "#ff9f7a", "#ff7ab8", "#c9a2ff", "#ffd84d")

@Composable
private fun EditProfileDialog(p: MyProfile, onDismiss: () -> Unit, onSave: (JSONObject, () -> Unit) -> Unit) {
    var username by remember { mutableStateOf(p.user.username) }
    var fullName by remember { mutableStateOf(p.fullName) }
    var country by remember { mutableStateOf(p.country) }
    var city by remember { mutableStateOf(p.city) }
    var birth by remember { mutableStateOf(p.birthDate) }
    var bio by remember { mutableStateOf(p.bio) }
    var priv by remember { mutableStateOf(p.profilePrivate) }
    var color by remember { mutableStateOf(p.user.nickColor) }
    var saving by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = Brand.Surface,
        title = { Text("Profili düzenle", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                field("Kullanıcı adı", username, { username = it }, 30)
                field("Ad soyad", fullName, { fullName = it }, 120)
                field("Şehir", city, { city = it }, 80)
                field("Ülke", country, { country = it }, 80)
                field("Doğum tarihi (YYYY-AA-GG)", birth, { birth = it.filter { c -> c.isDigit() || c == '-' } }, 10, keyboard = KeyboardType.Number)
                field("Hakkımda", bio, { bio = it }, 500, singleLine = false)
                if (p.nickColorEditable) {
                    Text("Takma ad rengi", color = Brand.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        nickColors.forEach { c ->
                            Box(
                                Modifier.size(28.dp).clip(CircleShape).background(hexColor(c))
                                    .border(if (color.equals(c, true)) 3.dp else 1.dp, if (color.equals(c, true)) Color.White else Color.Black.copy(alpha = 0.3f), CircleShape)
                                    .clickable { color = c },
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp).clickable { priv = !priv }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Gizli profil", color = Brand.Cream)
                        Text("Ad, konum ve açıklama yalnız size görünür.", color = Brand.Muted, fontSize = 11.sp)
                    }
                    Switch(checked = priv, onCheckedChange = { priv = it }, colors = SwitchDefaults.colors(checkedTrackColor = Brand.Gold))
                }
                Text("E-posta adresinizi güvenlik nedeniyle web sitesinden değiştirebilirsiniz.", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            GoldButton("Kaydet", loading = saving, height = 42.dp, enabled = username.trim().length >= 3, onClick = {
                saving = true
                onSave(
                    JSONObject()
                        .put("username", username.trim())
                        .put("full_name", fullName.trim())
                        .put("country", country.trim())
                        .put("city", city.trim())
                        .put("birth_date", birth.trim())
                        .put("bio", bio.trim())
                        .put("profile_private", priv)
                        .put("nick_color", color)
                        .put("presence_status", (p.user.presence.takeIf { it in Presence.selectable.map { s -> s.code } } ?: "online")),
                ) { saving = false }
            })
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit, onSave: (String, String, String, () -> Unit) -> Unit) {
    var cur by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = Brand.Surface,
        title = { Text("Şifre değiştir", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                field("Mevcut şifre", cur, { cur = it }, 200, keyboard = KeyboardType.Password, password = true)
                field("Yeni şifre (en az 8)", new, { new = it }, 200, keyboard = KeyboardType.Password, password = true)
                field("Yeni şifre tekrar", confirm, { confirm = it }, 200, keyboard = KeyboardType.Password, password = true)
                Text("Şifre değişince diğer cihazlardaki oturumlar kapanır.", color = Brand.Muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            GoldButton("Değiştir", loading = saving, height = 42.dp, enabled = cur.isNotEmpty() && new.length >= 8 && new == confirm, onClick = {
                saving = true
                onSave(cur, new, confirm) { saving = false }
            })
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Vazgeç") } },
    )
}


@Composable
private fun DeleteAccountDialog(isGuest: Boolean, onDismiss: () -> Unit, onDelete: (String, String, () -> Unit) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    val ready = password.isNotEmpty() || confirm.trim().uppercase() in setOf("SİL", "SIL")
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        containerColor = Brand.Surface,
        title = { Text("Hesabımı sil", fontWeight = FontWeight.ExtraBold, color = Brand.Danger) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Hesabınız kalıcı olarak kapatılır. Kullanıcı adınız, e-postanız, profil bilgileriniz ve avatarınız silinir; " +
                        "Coin bakiyeniz ve satın aldığınız ürünler geri alınamaz. Bu işlem geri alınamaz.",
                    color = Brand.Cream, fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                if (!isGuest) field("Mevcut şifre", password, { password = it }, 200, keyboard = KeyboardType.Password, password = true)
                field("Şifreniz yoksa onay için SİL yazın", confirm, { confirm = it }, 10)
            }
        },
        confirmButton = {
            TextButton(enabled = ready && !deleting, onClick = {
                deleting = true
                onDelete(password, confirm.trim()) { deleting = false }
            }) { Text(if (deleting) "Siliniyor…" else "Kalıcı olarak sil", color = Brand.Danger, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(enabled = !deleting, onClick = onDismiss) { Text("Vazgeç") } },
    )
}
