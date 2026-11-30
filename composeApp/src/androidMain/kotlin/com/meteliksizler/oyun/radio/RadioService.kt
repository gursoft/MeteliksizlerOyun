package com.meteliksizler.oyun.radio

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.meteliksizler.oyun.platform.AppConfig
import com.meteliksizler.oyun.AndroidApp

/**
 * Arka planda çalan canlı radyo (bildirimden durdurulabilir).
 *
 * Güvenlik:
 *  - Yalnız uygulamanın sunucudan aldığı kanal adresleri çalınır ([allowedUrls]).
 *  - Yalnız HTTPS; şifresiz yayınlar sunucudaki radio_stream.php vekili üzerinden gelir.
 *  - Oturum anahtarı (Bearer) yalnız meteliksizler.com/api/radio_stream.php isteklerine eklenir,
 *    üçüncü taraf radyo sunucularına asla gönderilmez.
 */
@UnstableApi
class RadioService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val app = (application as AndroidApp).app
        val ownHost = Uri.parse(AppConfig.BASE_URL).host.orEmpty()

        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("MeteliksizlerOyun/${AppConfig.VERSION_NAME} (Android)")
            .setAllowCrossProtocolRedirects(false)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        val withAuth = ResolvingDataSource.Factory(http) { spec ->
            val u = spec.uri
            val token = app.session.token
            if (u.scheme == "https" && u.host == ownHost && u.path == "/api/radio_stream.php" && !token.isNullOrBlank()) {
                spec.withAdditionalHeaders(mapOf("Authorization" to "Bearer $token"))
            } else spec
        }
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, withAuth)))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // Sıra: doğrudan adres → sunucu vekili → yedek yayın
                val item = player.currentMediaItem ?: return
                val extras = item.requestMetadata.extras ?: return
                val tried = extras.getInt(KEY_ATTEMPT, 0)
                val ordered = listOfNotNull(extras.getString(KEY_URL), extras.getString(KEY_PROXY), extras.getString(KEY_BACKUP)).distinct()
                val next = ordered.getOrNull(tried + 1) ?: return
                if (!isAllowed(next)) return
                val newExtras = Bundle(extras).apply { putInt(KEY_ATTEMPT, tried + 1) }
                player.setMediaItem(buildPlayable(item, next, newExtras))
                player.prepare()
                player.play()
            }
        })

        session = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> {
                    val resolved = mediaItems.mapNotNull { item ->
                        val uri = item.requestMetadata.mediaUri?.toString() ?: return@mapNotNull null
                        if (!isAllowed(uri)) return@mapNotNull null
                        buildPlayable(item, uri, item.requestMetadata.extras ?: Bundle())
                    }.toMutableList()
                    return Futures.immediateFuture(resolved)
                }
            })
            .build()
    }

    private fun buildPlayable(item: MediaItem, uri: String, extras: Bundle): MediaItem =
        item.buildUpon()
            .setUri(uri)
            .setMimeType(if (extras.getBoolean(KEY_HLS)) MimeTypes.APPLICATION_M3U8 else null)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(uri)).setExtras(extras).build())
            .build()

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Uygulama kapatılınca (son görevden kaydırılınca) çalmıyorsa servisi bitir. */
    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        const val KEY_URL = "url"
        const val KEY_PROXY = "proxy"
        const val KEY_BACKUP = "backup"
        const val KEY_HLS = "hls"
        const val KEY_ATTEMPT = "attempt"

        /** Sunucudan gelen kanal adresleri; başka bir adres çalınmaz. */
        @Volatile
        var allowedUrls: Set<String> = emptySet()

        fun isAllowed(url: String): Boolean = url.startsWith("https://") && url in allowedUrls
    }
}
