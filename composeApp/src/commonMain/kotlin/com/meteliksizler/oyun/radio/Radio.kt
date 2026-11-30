package com.meteliksizler.oyun.radio

import com.meteliksizler.oyun.data.RadioChannel

/**
 * Canlı radyo. Durum Compose'tan izlenebilir; ekran değişse de (oyun masasına geçse de)
 * radyo çalmaya devam eder. Android: Media3 servisi, iOS: AVPlayer.
 */
interface Radio {
    val channels: List<RadioChannel>
    val currentId: Int
    val playing: Boolean
    val buffering: Boolean
    val status: String
    val volume: Float

    val current: RadioChannel? get() = channels.firstOrNull { it.id == currentId } ?: channels.firstOrNull()

    fun updateChannels(list: List<RadioChannel>)

    /** Çalan durumu öğrenmek için (uygulama yeniden açılınca). */
    fun attach()

    fun play(channel: RadioChannel? = current)

    fun stop()

    fun toggle() = if (playing || buffering) stop() else play()

    fun changeVolume(v: Float)

    /** Çıkışta: yayını durdur, izinli adresleri temizle. */
    fun shutdown()
}
