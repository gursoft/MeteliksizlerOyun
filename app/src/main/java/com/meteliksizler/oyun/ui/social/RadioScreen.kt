package com.meteliksizler.oyun.ui.social

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.RadioChannel
import com.meteliksizler.oyun.ui.components.CardBox
import com.meteliksizler.oyun.ui.components.CoinBadge
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.LoaderContent
import com.meteliksizler.oyun.ui.components.Pill
import com.meteliksizler.oyun.ui.components.ScreenScaffold
import com.meteliksizler.oyun.ui.components.formatCoin
import com.meteliksizler.oyun.ui.components.rememberLoader
import com.meteliksizler.oyun.ui.components.runAction
import com.meteliksizler.oyun.ui.theme.Brand

/** Canlı radyo: kanal seçimi, oynat/durdur, ses, şarkı isteği. */
@Composable
fun RadioScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as MetelikApp
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val radio = app.radio
    val loader = rememberLoader {
        val info = app.api.radio()
        radio.updateChannels(info.channels)
        info
    }
    LaunchedEffect(Unit) { radio.attach() }

    // Android 13+: bildirimden durdurabilmek için izin (verilmese de radyo çalar).
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun play(channel: RadioChannel) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        radio.play(channel)
    }

    var balance by remember { mutableStateOf<Int?>(null) }

    ScreenScaffold(title = "Canlı Radyo", onBack = onBack, subtitle = radio.current?.name, actions = {
        (balance ?: loader.data?.walletBalance)?.let { CoinBadge(it, Modifier.padding(end = 12.dp)) }
    }) {
        LoaderContent(loader, empty = { !it.enabled }, emptyText = "Radyo şu an kapalı.") { info ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    CardBox(highlight = radio.playing) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(64.dp).clip(CircleShape).background(if (radio.playing) Brand.Gold else Brand.Gold.copy(alpha = 0.18f))
                                    .clickable { if (radio.playing || radio.buffering) radio.stop() else radio.current?.let { play(it) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    radio.buffering -> CircularProgressIndicator(Modifier.size(28.dp), color = if (radio.playing) Color(0xFF2A1A00) else Brand.Gold, strokeWidth = 3.dp)
                                    radio.playing -> Icon(Icons.Rounded.Stop, "Durdur", tint = Color(0xFF2A1A00), modifier = Modifier.size(34.dp))
                                    else -> Icon(Icons.Rounded.PlayArrow, "Oynat", tint = Brand.Gold, modifier = Modifier.size(38.dp))
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(radio.current?.name ?: "Kanal seçin", color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(radio.status, color = Brand.Muted, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Ses", tint = Brand.Muted, modifier = Modifier.size(20.dp))
                            Slider(
                                value = radio.volume,
                                onValueChange = { radio.changeVolume(it) },
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                                colors = SliderDefaults.colors(thumbColor = Brand.Gold, activeTrackColor = Brand.Gold),
                            )
                        }
                        Text("Uygulamada gezinirken ve oyun oynarken radyo çalmaya devam eder. Bildirimden durdurabilirsiniz.", color = Brand.Muted, fontSize = 11.sp)
                    }
                }
                item { SectionLabel("Kanallar") }
                items(info.channels, key = { it.id }) { ch ->
                    val selected = ch.id == radio.current?.id
                    CardBox(highlight = selected, onClick = { play(ch) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("📻", fontSize = 22.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ch.name, color = Brand.Cream, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (ch.hls) "HLS" else "Canlı yayın", color = Brand.Muted, fontSize = 12.sp)
                            }
                            if (selected && radio.playing) Icon(Icons.Rounded.Pause, null, tint = Brand.Gold)
                            else if (ch.requestEnabled) Pill("İstek", color = Brand.Success)
                        }
                    }
                }
                val reqChannel = radio.current?.takeIf { it.requestEnabled }
                if (reqChannel != null && info.canRequest) item {
                    RequestCard(reqChannel, info.requestCost) { artist, title, note, done ->
                        runAction(app, scope, { m, _ -> Toast.makeText(context, m, Toast.LENGTH_LONG).show(); done() }) {
                            val (msg, bal) = app.api.radioRequest(reqChannel.id, artist, title, note)
                            balance = bal
                            msg
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestCard(channel: RadioChannel, cost: Int, onSend: (String, String, String, () -> Unit) -> Unit) {
    var artist by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Gold, focusedLabelColor = Brand.Gold, cursorColor = Brand.Gold)
    CardBox {
        Text("Şarkı isteği · ${channel.name}", color = Brand.GoldLight, fontWeight = FontWeight.Bold)
        Text(
            if (cost > 0) "Her istek için ${formatCoin(cost)} Coin alınır." else "Şarkı isteği ücretsizdir.",
            color = if (cost > 0) Brand.Gold else Brand.Success, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        OutlinedTextField(artist, { artist = it.take(120) }, label = { Text("Sanatçı") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(title, { title = it.take(160) }, label = { Text("Şarkı *") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(note, { note = it.take(300) }, label = { Text("Not") }, maxLines = 3, colors = colors, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        GoldButton("İsteği gönder", enabled = title.isNotBlank(), loading = sending, height = 44.dp, modifier = Modifier.fillMaxWidth(), onClick = {
            sending = true
            onSend(artist.trim(), title.trim(), note.trim()) {
                sending = false
                title = ""; note = ""
            }
        })
        Text("Yeni istek için 2 dakika beklemelisiniz.", color = Brand.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Ana sayfada, radyo çalarken görünen küçük çubuk. */
@Composable
fun RadioMiniBar(onOpen: () -> Unit) {
    val app = LocalContext.current.applicationContext as MetelikApp
    val radio = app.radio
    if (!radio.playing && !radio.buffering) return
    Row(
        Modifier.fillMaxWidth().background(Brand.Surface).clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("📻", fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(radio.current?.name ?: "Radyo", color = Brand.Cream, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (radio.buffering) "Bağlanılıyor…" else "Canlı", color = Brand.Success, fontSize = 11.sp)
        }
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Brand.Gold.copy(alpha = 0.18f)).clickable { radio.stop() },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Stop, "Radyoyu durdur", tint = Brand.Gold) }
    }
}
