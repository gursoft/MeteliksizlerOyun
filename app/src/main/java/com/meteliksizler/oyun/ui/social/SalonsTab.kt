package com.meteliksizler.oyun.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.ui.components.CardBox
import com.meteliksizler.oyun.ui.components.LoaderContent
import com.meteliksizler.oyun.ui.components.Pill
import com.meteliksizler.oyun.ui.components.rememberLoader
import com.meteliksizler.oyun.ui.home.MOBILE_GAMES
import com.meteliksizler.oyun.ui.home.gameEmoji
import com.meteliksizler.oyun.ui.theme.Brand
import androidx.compose.ui.platform.LocalContext
import com.meteliksizler.oyun.MetelikApp

/** Oyun salonları (salons.php). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SalonsTab(onOpen: (game: String, salonId: Int) -> Unit) {
    val app = LocalContext.current.applicationContext as MetelikApp
    val loader = rememberLoader { app.api.salons() }
    PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = { loader.reload() }, modifier = Modifier.fillMaxSize()) {
        LoaderContent(loader, empty = { it.isEmpty() }, emptyText = "Aktif salon bulunamadı.") { groups ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("Oyun salonları", color = Brand.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp) }
                item { Text("Her oyunun aktif salonları, masa ve oyuncu sayıları.", color = Brand.Muted, fontSize = 13.sp) }
                groups.forEach { group ->
                    item(key = "h-${group.code}") {
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${gameEmoji(group.code)}  ${group.title}", color = Brand.GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                            if (group.code !in MOBILE_GAMES) Pill("Web", color = Brand.Muted)
                        }
                    }
                    items(group.salons, key = { "s-${it.id}" }) { salon ->
                        CardBox(onClick = if (group.code in MOBILE_GAMES) ({ onOpen(group.code, salon.id) }) else null) {
                            Text(salon.name, color = Brand.Cream, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            if (salon.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(salon.description, color = Brand.Muted, fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Pill("${salon.activeTables} masa", color = Brand.Cream)
                                Pill("${salon.playerCount} oyuncu", color = Brand.Success)
                                Pill("Limit ${salon.maxUsers}", color = Brand.Muted)
                                if (salon.generalChat) Pill("💬 Genel sohbet", color = Brand.Info)
                                salon.radio?.let { Pill("📻 $it", color = Brand.Gold) }
                            }
                        }
                    }
                }
            }
        }
    }
}
