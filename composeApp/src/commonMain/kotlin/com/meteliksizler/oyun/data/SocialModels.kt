package com.meteliksizler.oyun.data

import com.meteliksizler.oyun.json.JSONObject

/** Durumlar: web sitesindeki "Çevrimiçi / Meşgul / Dışarıda / Gizli" ile aynı. */
enum class Presence(val code: String, val label: String) {
    Online("online", "Çevrimiçi"),
    Busy("busy", "Meşgul"),
    Away("away", "Dışarıda"),
    Invisible("invisible", "Gizli"),
    Offline("offline", "Çevrimdışı");

    companion object {
        fun of(code: String?): Presence = entries.firstOrNull { it.code == code } ?: Offline
        val selectable = listOf(Online, Busy, Away, Invisible)
    }
}

data class Counters(val unreadNotifications: Int, val unreadMessages: Int) {
    companion object {
        fun parse(o: JSONObject?) = Counters(o?.optInt("unreadNotifications") ?: 0, o?.optInt("unreadMessages") ?: 0)
    }
}

data class UserCard(
    val id: Int,
    val username: String,
    val avatarUrl: String?,
    val nickColor: String,
    val role: String,
    val presence: Presence,
    val friendshipId: Int = 0,
    val score: Int = 0,
    val wins: Int = 0,
) {
    companion object {
        fun parse(o: JSONObject) = UserCard(
            id = o.optInt("id"),
            username = o.optStr("username", "Oyuncu"),
            avatarUrl = o.optStrOrNull("avatarUrl")?.takeIf { it.startsWith("https://") },
            nickColor = o.optStr("nickColor", "#f4d37a"),
            role = o.optStr("role", "player"),
            presence = Presence.of(o.optStr("presence", "offline")),
            friendshipId = o.optInt("friendshipId"),
            score = o.optInt("score"),
            wins = o.optInt("wins"),
        )
    }
}

data class SalonInfo(
    val id: Int,
    val name: String,
    val description: String,
    val activeTables: Int,
    val playerCount: Int,
    val maxUsers: Int,
    val generalChat: Boolean,
    val radio: String?,
)

data class SalonGroup(val code: String, val title: String, val salons: List<SalonInfo>)

data class MyTable(
    val id: Int,
    val name: String,
    val gameType: String,
    val gameTitle: String,
    val state: String,
    val lobbyName: String,
    val displayNumber: String,
    val icon: String,
    val seatNo: Int,
    val points: Double,
    val playerCount: Int,
    val maxPlayers: Int,
    val roundLimit: Int,
)

data class FriendsData(
    val enabled: Boolean,
    val incoming: List<UserCard>,
    val outgoing: List<UserCard>,
    val friends: List<UserCard>,
    val blocked: List<UserCard>,
)

data class Contact(val user: UserCard, val lastMessage: String, val lastMessageAt: String, val unread: Int)

data class PrivateMessage(val id: Int, val mine: Boolean, val message: String, val read: Boolean, val createdAt: String)

data class Thread(val user: UserCard, val canMessage: Boolean, val messages: List<PrivateMessage>)

data class NotificationTarget(val screen: String, val id: Int)

data class NotificationItem(
    val id: Int,
    val type: String,
    val title: String,
    val message: String,
    val read: Boolean,
    val createdAt: String,
    val target: NotificationTarget?,
)

data class GameStat(val title: String, val played: Int, val wins: Int, val losses: Int, val draws: Int, val abandoned: Int) {
    val winRate: Int get() = if (played > 0) (wins * 100 / played) else 0

    companion object {
        fun parse(o: JSONObject) = GameStat(o.optStr("title"), o.optInt("played"), o.optInt("wins"), o.optInt("losses"), o.optInt("draws"), o.optInt("abandoned"))
    }
}

data class PublicProfile(
    val card: UserCard,
    val isOwn: Boolean,
    val isBot: Boolean,
    val isGuest: Boolean,
    val rankName: String?,
    val rankColor: String?,
    val private: Boolean,
    val fullName: String,
    val location: String,
    val bio: String,
    val score: Int,
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val gamesPlayed: Int,
    val friendState: String,
    val friendshipId: Int,
    val blockedByMe: Boolean,
    val blockedMe: Boolean,
    val canMessage: Boolean,
    val canFriend: Boolean,
    val stats: List<GameStat>,
)

data class WalletTx(val direction: String, val amount: Int, val balanceAfter: Int, val description: String, val createdAt: String)

data class MyProfile(
    val user: UserInfo,
    val email: String,
    val fullName: String,
    val country: String,
    val city: String,
    val birthDate: String,
    val bio: String,
    val profilePrivate: Boolean,
    val wins: Int,
    val gamesPlayed: Int,
    val pendingAvatar: Boolean,
    val avatarUploadEnabled: Boolean,
    val nickColorEditable: Boolean,
    val balance: Int,
    val totalEarned: Int,
    val totalSpent: Int,
    val transactions: List<WalletTx>,
    val stats: List<GameStat>,
)

data class EquipmentItem(
    val id: Int,
    val type: String,
    val name: String,
    val description: String,
    val price: Int,
    val style: EquipStyle,
    val owned: Boolean,
    val equipped: Boolean,
)

/** Market ekipmanının görünümü (renkler + desen). */
data class EquipStyle(
    val id: Int,
    val name: String,
    val primary: String,
    val secondary: String,
    val accent: String,
    val pattern: String,
) {
    companion object {
        fun parse(o: JSONObject?, fallback: EquipStyle): EquipStyle {
            if (o == null) return fallback
            return EquipStyle(
                id = o.optInt("id"),
                name = o.optStr("name", fallback.name),
                primary = o.optStr("primaryColor", fallback.primary),
                secondary = o.optStr("secondaryColor", fallback.secondary),
                accent = o.optStr("accentColor", fallback.accent),
                pattern = o.optStr("pattern", fallback.pattern),
            )
        }

        /** Web'deki equipment_defaults() ile aynı varsayılanlar. */
        val defaults: Map<String, EquipStyle> = mapOf(
            "pool_cue" to EquipStyle(0, "Klasik Akçaağaç", "#d8a15c", "#5b2b16", "#f2dfb1", "classic"),
            "okey_rack" to EquipStyle(0, "Klasik Ceviz", "#a86817", "#3c2118", "#d79a43", "wood"),
            "chess_board" to EquipStyle(0, "Klasik Ceviz Satranç Tahtası", "#c8a27f", "#845638", "#68412b", "wood"),
            "chess_piece" to EquipStyle(0, "Klasik Satranç Taşları", "#faf6ef", "#202126", "#69462f", "classic"),
            "backgammon_board" to EquipStyle(0, "Klasik Ceviz Tavla Tahtası", "#c48745", "#6b2f20", "#f0cf91", "wood"),
            "backgammon_checker" to EquipStyle(0, "Klasik Tavla Pulları", "#f4ead5", "#4b2118", "#d9a85c", "classic"),
            "pisti_card" to EquipStyle(0, "Klasik Pişti Kartları", "#ffffff", "#4d9bb3", "#30768c", "classic"),
            "batak_card" to EquipStyle(0, "Klasik Batak Kartları", "#ffffff", "#4d5b70", "#e8e8e5", "classic"),
            "mangala_board" to EquipStyle(0, "Klasik Ceviz Mangala Tahtası", "#9a4e20", "#4d210f", "#e3ad58", "wood"),
        )

        fun default(type: String): EquipStyle = defaults[type] ?: defaults.getValue("okey_rack")
    }
}

data class TableEquipment(
    val host: Map<String, EquipStyle>,
    val own: Map<String, EquipStyle>,
    val canChoose: Boolean,
)

fun equipmentTypeLabel(type: String): String = when (type) {
    "okey_rack" -> "Okey Istakası"
    "pool_cue" -> "Bilardo Istakası"
    "chess_board" -> "Satranç Tahtası"
    "chess_piece" -> "Satranç Taşları"
    "backgammon_board" -> "Tavla Tahtası"
    "backgammon_checker" -> "Tavla Pulları"
    "pisti_card" -> "Pişti Kartları"
    "batak_card" -> "Batak Kartları"
    "mangala_board" -> "Mangala Tahtası"
    else -> type
}

/** Canlı radyo kanalı (web'deki alt bilgi radyosu ile aynı). */
data class RadioChannel(
    val id: Int,
    val name: String,
    val url: String,
    val proxyUrl: String,
    val backupUrl: String?,
    val hls: Boolean,
    val requestEnabled: Boolean,
)

data class RadioInfo(
    val enabled: Boolean,
    val channels: List<RadioChannel>,
    val requestCost: Int,
    val walletBalance: Int,
    val canRequest: Boolean,
)
