package com.meteliksizler.oyun.ui.social

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meteliksizler.oyun.LocalApp
import com.meteliksizler.oyun.ads.RewardedAds
import com.meteliksizler.oyun.data.AdStatus
import com.meteliksizler.oyun.data.ApiException
import com.meteliksizler.oyun.platform.platformName
import com.meteliksizler.oyun.platform.showToast
import com.meteliksizler.oyun.ui.components.CardBox
import com.meteliksizler.oyun.ui.components.GoldButton
import com.meteliksizler.oyun.ui.components.formatCoin
import com.meteliksizler.oyun.ui.theme.Brand
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * "Reklam izle, Coin kazan" kartı. Reklam bitince Coin'i sunucu Google'ın doğrulamasıyla yükler;
 * kart birkaç saniye bekleyip sonucu sorar ve [onBalance] ile yeni bakiyeyi bildirir.
 */
@Composable
fun WatchAdCard(onBalance: (Int) -> Unit, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<AdStatus?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        status = try { app.api.adsStatus() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }
    val st = status ?: return
    if (!st.enabled || st.coinsPerReward <= 0 || RewardedAds.presenter == null) return

    fun watch() {
        val presenter = RewardedAds.presenter ?: return
        busy = true
        scope.launch {
            try {
                val (nonce, userId, s) = app.api.adsStart(if (platformName == "iOS") "ios" else "android")
                val unit = if (platformName == "iOS") s.unitIos else s.unitAndroid
                presenter.show(unit, userId, nonce) { rewarded, error ->
                    scope.launch {
                        try {
                            if (!rewarded) {
                                showToast(error ?: "Reklam sonuna kadar izlenmedi.", long = true)
                                return@launch
                            }
                            // Google'ın bildirimi genelde birkaç saniye içinde gelir.
                            repeat(10) {
                                delay(1500)
                                val (state, coins, balance) = app.api.adsCheck(nonce)
                                when (state) {
                                    "credited" -> { onBalance(balance); showToast("+${formatCoin(coins)} Coin kazandınız!", long = true); return@launch }
                                    "rejected" -> { showToast("Bugünkü reklam hakkınız doldu.", long = true); return@launch }
                                }
                            }
                            showToast("Ödülünüz birkaç dakika içinde hesabınıza eklenecek.", long = true)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            showToast("Ödül durumu alınamadı. Bakiyeniz kısa süre içinde güncellenir.", long = true)
                        } finally {
                            status = try { app.api.adsStatus() } catch (e: CancellationException) { throw e } catch (e: Exception) { status }
                            busy = false
                        }
                    }
                }
            } catch (e: ApiException) {
                if (e.status == 401) { app.logout(); app.sessionExpired = true }
                showToast(e.message ?: "Reklam başlatılamadı.", long = true)
                busy = false
            }
        }
    }

    CardBox(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🎬 Reklam izle, Coin kazan", color = Brand.Cream, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        st.remainingToday <= 0 -> "Bugünkü hakkınız doldu."
                        st.waitSeconds > 0 -> "Yeni reklam için ${st.waitSeconds} sn bekleyin."
                        else -> "Her reklam ${formatCoin(st.coinsPerReward)} Coin · bugün ${st.remainingToday} hak"
                    },
                    color = Brand.Muted, fontSize = 12.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            GoldButton("İzle", enabled = st.available && !busy, loading = busy, onClick = { watch() }, height = 40.dp)
        }
    }
}
