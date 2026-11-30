package com.meteliksizler.oyun.radio

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.meteliksizler.oyun.data.RadioChannel

/**
 * Arayüz ile [RadioService] arasındaki köprü. Durum Compose'tan izlenebilir;
 * ekran değişse de (oyun masasına geçse de) radyo çalmaya devam eder.
 */
@OptIn(UnstableApi::class)
class RadioController(private val context: Context) {
    private val prefs = context.getSharedPreferences("meteliksizler_radio", Context.MODE_PRIVATE)
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val pending = mutableListOf<(MediaController) -> Unit>()

    var channels by mutableStateOf<List<RadioChannel>>(emptyList())
        private set
    var currentId by mutableStateOf(prefs.getInt("channel", 0))
        private set
    var playing by mutableStateOf(false)
        private set
    var buffering by mutableStateOf(false)
        private set
    var status by mutableStateOf("Bir kanal seçip oynat düğmesine dokunun.")
        private set
    var volume by mutableFloatStateOf(prefs.getFloat("volume", 0.8f).coerceIn(0f, 1f))
        private set

    val current: RadioChannel? get() = channels.firstOrNull { it.id == currentId } ?: channels.firstOrNull()

    fun updateChannels(list: List<RadioChannel>) {
        channels = list
        RadioService.allowedUrls = list.flatMap { listOfNotNull(it.url, it.proxyUrl, it.backupUrl) }.toSet()
        if (list.none { it.id == currentId }) currentId = list.firstOrNull()?.id ?: 0
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playing = isPlaying
            if (isPlaying) status = "Canlı yayın çalıyor."
        }

        override fun onPlaybackStateChanged(state: Int) {
            buffering = state == Player.STATE_BUFFERING
            when (state) {
                Player.STATE_BUFFERING -> status = "Yayına bağlanılıyor…"
                Player.STATE_IDLE -> if (!playing) status = "Radyo durduruldu."
                Player.STATE_ENDED -> status = "Yayın sona erdi."
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            status = "Yayın açılamadı, diğer kaynak deneniyor…"
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        controller?.let { block(it); return }
        pending += block
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, RadioService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull()
            if (c == null) {
                future = null
                pending.clear()
                status = "Radyo başlatılamadı."
                return@addListener
            }
            controller = c
            c.addListener(listener)
            c.volume = volume
            playing = c.isPlaying
            if (c.isPlaying) c.currentMediaItem?.mediaId?.toIntOrNull()?.let { currentId = it }
            pending.toList().forEach { it(c) }
            pending.clear()
        }, ContextCompat.getMainExecutor(context))
    }

    /** Çalan durumu öğrenmek için (uygulama yeniden açılınca). */
    fun attach() = withController { }

    fun play(channel: RadioChannel? = current) {
        channel ?: return
        currentId = channel.id
        prefs.edit().putInt("channel", channel.id).apply()
        status = "Yayına bağlanılıyor…"
        val extras = Bundle().apply {
            putString(RadioService.KEY_URL, channel.url)
            putString(RadioService.KEY_PROXY, channel.proxyUrl)
            channel.backupUrl?.let { putString(RadioService.KEY_BACKUP, it) }
            putBoolean(RadioService.KEY_HLS, channel.hls)
            putInt(RadioService.KEY_ATTEMPT, 0)
        }
        val item = MediaItem.Builder()
            .setMediaId(channel.id.toString())
            .setMediaMetadata(MediaMetadata.Builder().setTitle(channel.name).setArtist("Meteliksizler Radyo").setIsPlayable(true).build())
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(android.net.Uri.parse(channel.url)).setExtras(extras).build())
            .build()
        withController { c ->
            c.setMediaItem(item)
            c.prepare()
            c.play()
        }
    }

    fun stop() {
        controller?.let {
            it.stop()
            it.clearMediaItems()
        }
        playing = false
        status = "Radyo durduruldu."
    }

    fun toggle() = if (playing || buffering) stop() else play()

    fun changeVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        controller?.volume = volume
        prefs.edit().putFloat("volume", volume).apply()
    }

    /** Çıkışta: yayını durdur, izinli adresleri temizle. */
    fun shutdown() {
        stop()
        RadioService.allowedUrls = emptySet()
        channels = emptyList()
        controller?.release()
        controller = null
        future = null
    }
}
