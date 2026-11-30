package com.meteliksizler.oyun.data

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings

/** Oturum anahtarı ve ıstaka dizilimlerini cihazda saklar. */
class Session(private val context: Context) {
    private val prefs = context.getSharedPreferences("meteliksizler_session", Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString("token", null)
        set(value) { prefs.edit().putString("token", value).apply() }

    var lastEmail: String
        get() = prefs.getString("last_email", "") ?: ""
        set(value) { prefs.edit().putString("last_email", value).apply() }

    @SuppressLint("HardwareIds")
    fun deviceId(): String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    fun clear() {
        prefs.edit().remove("token").apply()
    }

    /** Web'deki localStorage dizilimi gibi: masa + kullanıcı başına 28 yuva. */
    fun loadRack(tableId: Int, userId: Int): List<Int?>? {
        val raw = prefs.getString("rack_${tableId}_$userId", null) ?: return null
        val parts = raw.split(',')
        if (parts.size != RACK_SLOTS) return null
        return parts.map { it.toIntOrNull() }
    }

    fun saveRack(tableId: Int, userId: Int, layout: List<Int?>) {
        prefs.edit().putString("rack_${tableId}_$userId", layout.joinToString(",") { it?.toString() ?: "" }).apply()
    }

    /** Masada kendi market ekipmanımı mı kullanayım? (web'deki seçim gibi, masa başına) */
    fun useOwnEquipment(tableId: Int, userId: Int): Boolean = prefs.getBoolean("equip_own_${tableId}_$userId", false)

    fun setUseOwnEquipment(tableId: Int, userId: Int, value: Boolean) {
        prefs.edit().putBoolean("equip_own_${tableId}_$userId", value).apply()
    }

    companion object {
        const val RACK_COLUMNS = 14
        const val RACK_SLOTS = 28
    }
}
