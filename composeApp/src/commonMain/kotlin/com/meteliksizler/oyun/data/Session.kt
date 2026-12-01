package com.meteliksizler.oyun.data

import com.meteliksizler.oyun.platform.KeyValueStore

/** Oturum anahtarı ve ıstaka dizilimlerini cihazda saklar. */
class Session(private val prefs: KeyValueStore, private val deviceIdProvider: () -> String) {

    var token: String?
        get() = prefs.getString("token")
        set(value) { prefs.putString("token", value) }

    var lastEmail: String
        get() = prefs.getString("last_email") ?: ""
        set(value) { prefs.putString("last_email", value) }

    /** Gösterilen son toplu bildirim (aynısı tekrar açılmasın). */
    var lastBroadcastId: Int
        get() = prefs.getInt("last_broadcast_id", 0)
        set(value) { prefs.putInt("last_broadcast_id", value) }

    fun deviceId(): String = deviceIdProvider()

    fun clear() {
        prefs.remove("token")
    }

    /** Web'deki localStorage dizilimi gibi: masa + kullanıcı başına 28 yuva. */
    fun loadRack(tableId: Int, userId: Int): List<Int?>? {
        val raw = prefs.getString("rack_${tableId}_$userId") ?: return null
        val parts = raw.split(',')
        if (parts.size != RACK_SLOTS) return null
        return parts.map { it.toIntOrNull() }
    }

    fun saveRack(tableId: Int, userId: Int, layout: List<Int?>) {
        prefs.putString("rack_${tableId}_$userId", layout.joinToString(",") { it?.toString() ?: "" })
    }

    /** Masada kendi market ekipmanımı mı kullanayım? (web'deki seçim gibi, masa başına) */
    fun useOwnEquipment(tableId: Int, userId: Int): Boolean = prefs.getBoolean("equip_own_${tableId}_$userId", false)

    /** Bu masa için ekipman tercihi daha önce yapıldı mı? (Yapılmadıysa web'deki gibi sorulur.) */
    fun hasEquipmentChoice(tableId: Int, userId: Int): Boolean = prefs.getString("equip_choice_${tableId}_$userId") != null

    fun setUseOwnEquipment(tableId: Int, userId: Int, value: Boolean) {
        prefs.putString("equip_choice_${tableId}_$userId", if (value) "own" else "host")
        prefs.putBoolean("equip_own_${tableId}_$userId", value)
    }

    companion object {
        const val RACK_COLUMNS = 14
        const val RACK_SLOTS = 28
    }
}
