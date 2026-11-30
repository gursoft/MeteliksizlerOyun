package com.meteliksizler.oyun.platform

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private data class ToastEntry(val id: Long, val text: String, val long: Boolean)

/** Android Toast karşılığı: her iki platformda da uygulama içinde alt kısımda kısa mesaj. */
object AppToast {
    private var seq = 0L
    private var current by mutableStateOf<ToastEntry?>(null)

    fun show(text: String?, long: Boolean = false) {
        if (text.isNullOrBlank()) return
        current = ToastEntry(++seq, text, long)
    }

    @Composable
    fun Host() {
        val entry = current
        LaunchedEffect(entry?.id) {
            if (entry != null) {
                delay(if (entry.long) 3500 else 2000)
                if (current?.id == entry.id) current = null
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(visible = entry != null, enter = fadeIn(), exit = fadeOut()) {
                val shown = entry ?: return@AnimatedVisibility
                Box(
                    Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 72.dp, start = 24.dp, end = 24.dp)
                        .widthIn(max = 420.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xEE222222))
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                ) {
                    Text(shown.text, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

fun showToast(text: String?, long: Boolean = false) = AppToast.show(text, long)
