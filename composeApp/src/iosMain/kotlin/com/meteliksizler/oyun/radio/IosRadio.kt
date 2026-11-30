package com.meteliksizler.oyun.radio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.meteliksizler.oyun.MetelikApp
import com.meteliksizler.oyun.data.RadioChannel
import com.meteliksizler.oyun.platform.AppConfig
import com.meteliksizler.oyun.platform.UserDefaultsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.currentItem
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.volume
import platform.Foundation.NSURL
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyIsLiveStream
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess

/**
 * iOS: AVPlayer ile canlı radyo. Arka planda çalar (Info.plist: UIBackgroundModes=audio),
 * kilit ekranında başlık ve oynat/durdur düğmeleri görünür.
 *
 * Oturum anahtarı (Bearer) yalnız meteliksizler.com/api/radio_stream.php isteklerine eklenir,
 * üçüncü taraf radyo sunucularına asla gönderilmez.
 */
class IosRadio(private val app: MetelikApp) : Radio {
    private val prefs = UserDefaultsStore("meteliksizler_radio")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: AVPlayer? = null
    private var monitor: Job? = null
    private var allowedUrls: Set<String> = emptySet()
    private var commandsReady = false

    /** Sıra: doğrudan adres → sunucu vekili → yedek yayın */
    private var sources: List<String> = emptyList()
    private var attempt = 0

    override var channels by mutableStateOf<List<RadioChannel>>(emptyList())
        private set
    override var currentId by mutableStateOf(prefs.getInt("channel", 0))
        private set
    override var playing by mutableStateOf(false)
        private set
    override var buffering by mutableStateOf(false)
        private set
    override var status by mutableStateOf("Bir kanal seçip oynat düğmesine dokunun.")
        private set
    override var volume by mutableFloatStateOf(prefs.getFloat("volume", 0.8f).coerceIn(0f, 1f))
        private set

    override fun updateChannels(list: List<RadioChannel>) {
        channels = list
        allowedUrls = list.flatMap { listOfNotNull(it.url, it.proxyUrl, it.backupUrl) }.toSet()
        if (list.none { it.id == currentId }) currentId = list.firstOrNull()?.id ?: 0
    }

    override fun attach() {
        playing = player?.timeControlStatus == AVPlayerTimeControlStatusPlaying
    }

    override fun play(channel: RadioChannel?) {
        channel ?: return
        currentId = channel.id
        prefs.putInt("channel", channel.id)
        status = "Yayına bağlanılıyor…"
        sources = listOfNotNull(channel.url, channel.proxyUrl, channel.backupUrl).distinct().filter { it in allowedUrls }
        attempt = 0
        if (sources.isEmpty()) {
            status = "Yayın açılamadı."
            return
        }
        activateAudioSession()
        setupRemoteCommands()
        startSource(sources[0])
        updateNowPlaying(channel.name)
    }

    private fun activateAudioSession() {
        val session = AVAudioSession.sharedInstance()
        runCatching<Unit> {
            session.setCategory(AVAudioSessionCategoryPlayback, error = null)
            session.setActive(true, error = null)
        }
    }

    private fun startSource(url: String) {
        val nsUrl = NSURL.URLWithString(url) ?: run { tryNextSource(); return }
        val token = app.session.token
        val ownHost = NSURL.URLWithString(AppConfig.BASE_URL)?.host
        val headers: Map<Any?, Any?> =
            if (nsUrl.scheme == "https" && nsUrl.host == ownHost && nsUrl.path == "/api/radio_stream.php" && !token.isNullOrBlank())
                mapOf("Authorization" to "Bearer $token")
            else emptyMap()
        val asset = AVURLAsset(uRL = nsUrl, options = if (headers.isEmpty()) null else mapOf<Any?, Any?>("AVURLAssetHTTPHeaderFieldsKey" to headers))
        val item = AVPlayerItem(asset = asset)
        val p = player ?: AVPlayer().also { player = it }
        p.replaceCurrentItemWithPlayerItem(item)
        p.volume = volume
        p.play()
        buffering = true
        startMonitor()
    }

    private fun tryNextSource() {
        attempt++
        val next = sources.getOrNull(attempt)
        if (next == null) {
            stop()
            status = "Yayın açılamadı. Daha sonra tekrar deneyin."
            return
        }
        status = "Yayın açılamadı, diğer kaynak deneniyor…"
        startSource(next)
    }

    /** AVPlayer durumunu yarım saniyede bir okur (KVO yerine basit yoklama). */
    private fun startMonitor() {
        monitor?.cancel()
        monitor = scope.launch {
            var waitingSince = 0
            while (isActive) {
                delay(500)
                val p = player ?: break
                val item = p.currentItem
                if (item == null) {
                    playing = false
                    buffering = false
                    break
                }
                if (item.status == AVPlayerItemStatusFailed) {
                    playing = false
                    tryNextSource()
                    break
                }
                when (p.timeControlStatus) {
                    AVPlayerTimeControlStatusPlaying -> {
                        waitingSince = 0
                        if (!playing) status = "Canlı yayın çalıyor."
                        playing = true
                        buffering = false
                    }
                    AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate -> {
                        buffering = true
                        status = "Yayına bağlanılıyor…"
                        waitingSince++
                        // 25 sn ses gelmezse sıradaki kaynağa geç.
                        if (!playing && waitingSince > 50) {
                            tryNextSource()
                            break
                        }
                    }
                    else -> {
                        playing = false
                        buffering = false
                    }
                }
            }
        }
    }

    override fun stop() {
        monitor?.cancel()
        monitor = null
        player?.pause()
        player?.replaceCurrentItemWithPlayerItem(null)
        playing = false
        buffering = false
        status = "Radyo durduruldu."
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
    }

    override fun changeVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        player?.volume = volume
        prefs.putFloat("volume", volume)
    }

    override fun shutdown() {
        stop()
        allowedUrls = emptySet()
        channels = emptyList()
        player = null
    }

    private fun updateNowPlaying(title: String) {
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = mapOf<Any?, Any?>(
            MPMediaItemPropertyTitle to title,
            MPMediaItemPropertyArtist to "Meteliksizler Radyo",
            MPNowPlayingInfoPropertyIsLiveStream to true,
        )
    }

    private fun setupRemoteCommands() {
        if (commandsReady) return
        commandsReady = true
        val center = MPRemoteCommandCenter.sharedCommandCenter()
        center.playCommand.addTargetWithHandler { _ ->
            scope.launch { if (!playing && !buffering) play(current) }
            MPRemoteCommandHandlerStatusSuccess
        }
        center.pauseCommand.addTargetWithHandler { _ ->
            scope.launch { stop() }
            MPRemoteCommandHandlerStatusSuccess
        }
        center.stopCommand.addTargetWithHandler { _ ->
            scope.launch { stop() }
            MPRemoteCommandHandlerStatusSuccess
        }
        center.togglePlayPauseCommand.addTargetWithHandler { _ ->
            scope.launch { toggle() }
            MPRemoteCommandHandlerStatusSuccess
        }
    }
}
