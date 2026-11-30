package com.meteliksizler.oyun.data

import com.meteliksizler.oyun.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String, val status: Int) : Exception(message)

/** PHP "api/mobile" klasöründeki uç noktalar için istemci. */
class Api(private val session: Session) {
    val baseUrl: String = BuildConfig.BASE_URL.trimEnd('/')

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Engine.IO uzun-yoklama isteği PHP köprüsünde 55 sn bekleyebilir. */
    val socketHttp: OkHttpClient = http.newBuilder()
        .readTimeout(75, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    fun absoluteUrl(path: String?): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        if (path.startsWith("data:")) return null
        return "$baseUrl/${path.trimStart('/')}"
    }

    private suspend fun call(path: String, body: JSONObject? = null, auth: Boolean = true, multipart: okhttp3.RequestBody? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url("$baseUrl/$path")
                .header("Accept", "application/json")
                .header("User-Agent", "MeteliksizlerAndroid/${BuildConfig.VERSION_NAME}")
            if (auth) session.token?.let {
                builder.header("Authorization", "Bearer $it")
                builder.header("X-Mobile-Token", it)
            }
            when {
                multipart != null -> builder.post(multipart)
                body != null -> builder.post(body.toString().toRequestBody(jsonType))
                else -> builder.get()
            }

            val response = try {
                http.newCall(builder.build()).execute()
            } catch (e: IOException) {
                throw ApiException("Sunucuya ulaşılamadı. İnternet bağlantınızı kontrol edin.", 0)
            }
            response.use { r ->
                val text = r.body?.string().orEmpty()
                val json = try {
                    JSONObject(text)
                } catch (e: Exception) {
                    throw ApiException("Sunucu beklenmeyen bir yanıt verdi (${r.code}).", r.code)
                }
                if (!json.optBoolean("ok")) throw ApiException(json.optStr("error", "İşlem tamamlanamadı."), r.code)
                json
            }
        }

    private fun storeAuth(json: JSONObject): AuthPayload {
        val payload = AuthPayload.parse(json)
        if (payload.token.isNotBlank()) session.token = payload.token
        return payload
    }

    suspend fun login(email: String, password: String): AuthPayload {
        val json = call(
            "api/mobile/login.php",
            JSONObject().put("email", email).put("password", password).put("device_id", session.deviceId()),
            auth = false,
        )
        session.lastEmail = email
        return storeAuth(json)
    }

    suspend fun register(username: String, email: String, password: String, confirm: String): AuthPayload {
        val json = call(
            "api/mobile/register.php",
            JSONObject()
                .put("username", username)
                .put("email", email)
                .put("password", password)
                .put("confirm_password", confirm)
                .put("device_id", session.deviceId()),
            auth = false,
        )
        session.lastEmail = email
        return storeAuth(json)
    }

    /** Oturumu doğrular ve 2 saatlik taze socket anahtarı üretir. */
    suspend fun bootstrap(): AuthPayload = storeAuth(call("api/mobile/bootstrap.php"))

    suspend fun lobby(game: String): LobbyData {
        val json = call("api/mobile/lobby.php?game=$game")
        val lobbies = json.optJSONArray("lobbies").mapObjects {
            Lobby(
                id = it.optInt("id"),
                name = it.optStr("name"),
                description = it.optStr("description"),
                minScore = it.optInt("minScore"),
                maxUsers = it.optInt("maxUsers"),
                tableCount = it.optInt("tableCount"),
                openCount = it.optInt("openCount"),
            )
        }
        val tables = json.optJSONArray("tables").mapObjects { t ->
            TableSummary(
                id = t.optInt("id"),
                lobbyId = t.optInt("lobbyId"),
                lobbyName = t.optStr("lobbyName"),
                name = t.optStr("name"),
                displayNumber = t.optStr("displayNumber"),
                icon = t.optStr("icon", "🎲"),
                gameType = t.optStr("gameType"),
                state = t.optStr("state"),
                maxPlayers = t.optInt("maxPlayers", 4),
                playerCount = t.optInt("playerCount"),
                spectatorCount = t.optInt("spectatorCount"),
                passwordProtected = t.optBoolean("passwordProtected"),
                myMember = t.optBoolean("myMember"),
                minScore = t.optInt("minScore"),
                turnSeconds = t.optInt("turnSeconds", 45),
                roundLimit = t.optInt("roundLimit", 5),
                teamMode = t.optStr("teamMode", "solo"),
                seats = t.optJSONArray("seats").mapObjects { s ->
                    SeatInfo(
                        seatNo = s.optInt("seatNo"),
                        userId = s.optIntOrNull("userId"),
                        username = s.optStrOrNull("username"),
                        avatarUrl = absoluteUrl(s.optStrOrNull("avatarUrl")),
                        isBot = s.optBoolean("isBot"),
                    )
                },
            )
        }
        return LobbyData(lobbies, tables)
    }

    suspend fun createTable(
        gameType: String,
        lobbyId: Int,
        name: String,
        roundLimit: Int,
        startingPoints: Int,
        turnSeconds: Int,
        paired: Boolean,
        password: String,
        fillBots: Boolean,
        spectatorAllowed: Boolean,
        chatEnabled: Boolean,
    ): JoinPayload {
        val json = call(
            "api/mobile/create_table.php",
            JSONObject()
                .put("game_type", gameType)
                .put("lobby_id", lobbyId)
                .put("name", name)
                .put("round_limit", roundLimit)
                .put("starting_points", startingPoints)
                .put("turn_seconds", turnSeconds)
                .put("team_mode", if (paired) "paired" else "solo")
                .put("table_password", password)
                .put("fill_bots", fillBots)
                .put("spectator_allowed", spectatorAllowed)
                .put("spectator_chat_allowed", spectatorAllowed)
                .put("chat_enabled", chatEnabled),
        )
        return JoinPayload(json.optInt("tableId"), json.optStr("gameType"), json.optInt("seatNo"))
    }

    suspend fun joinTable(tableId: Int, seatNo: Int, password: String): JoinPayload {
        val json = call(
            "api/mobile/join_table.php",
            JSONObject().put("table_id", tableId).put("seat_no", seatNo).put("table_password", password),
        )
        return JoinPayload(json.optInt("tableId"), json.optStr("gameType"), json.optInt("seatNo"))
    }

    suspend fun gifts(): Pair<Int, List<GiftItem>> {
        val json = call("api/mobile/gifts.php")
        val items = json.optJSONArray("items").mapObjects {
            GiftItem(it.optInt("id"), it.optStr("name"), it.optStr("icon", "🎁"), it.optInt("price"), it.optStr("category"))
        }
        return json.optInt("walletBalance") to items
    }

    // ------------------------------------------------------------------ sosyal / profil

    private fun counters(json: JSONObject) = Counters.parse(json.optJSONObject("counters"))

    suspend fun salons(): List<SalonGroup> = call("api/mobile/salons.php").optJSONArray("groups").mapObjects { g ->
        SalonGroup(g.optStr("code"), g.optStr("title"), g.optJSONArray("salons").mapObjects { l ->
            SalonInfo(l.optInt("id"), l.optStr("name"), l.optStr("description"), l.optInt("activeTables"), l.optInt("playerCount"),
                l.optInt("maxUsers"), l.optBoolean("generalChat"), l.optStrOrNull("radio"))
        })
    }

    suspend fun myTables(): List<MyTable> = call("api/mobile/my_tables.php").optJSONArray("tables").mapObjects { t ->
        MyTable(t.optInt("id"), t.optStr("name"), t.optStr("gameType"), t.optStr("gameTitle"), t.optStr("state"), t.optStr("lobbyName"),
            t.optStr("displayNumber"), t.optStr("icon"), t.optInt("seatNo"), t.optDouble("points", 0.0), t.optInt("playerCount"),
            t.optInt("maxPlayers"), t.optInt("roundLimit"))
    }

    suspend fun friends(): FriendsData {
        val j = call("api/mobile/friends.php")
        fun list(k: String) = j.optJSONArray(k).mapObjects { UserCard.parse(it) }
        return FriendsData(j.optBoolean("enabled", true), list("incoming"), list("outgoing"), list("friends"), list("blocked"))
    }

    /** action: friend_request, friend_accept, friend_reject, friend_remove, block, unblock, private_message */
    suspend fun social(action: String, targetUserId: Int, friendshipId: Int = 0, message: String? = null): String {
        val body = JSONObject().put("action", action).put("target_user_id", targetUserId)
        if (friendshipId > 0) body.put("friendship_id", friendshipId)
        if (message != null) body.put("message", message)
        return call("api/mobile/social.php", body).optStr("message")
    }

    suspend fun contacts(): List<Contact> = call("api/mobile/messages.php").optJSONArray("contacts").mapObjects {
        Contact(UserCard.parse(it), it.optStr("lastMessage"), it.optStr("lastMessageAt"), it.optInt("unread"))
    }

    suspend fun thread(userId: Int, afterId: Int = 0): Thread {
        val j = call("api/mobile/messages.php?user_id=$userId&after_id=$afterId")
        return Thread(
            UserCard.parse(j.optJSONObject("user") ?: JSONObject()),
            j.optBoolean("canMessage"),
            j.optJSONArray("messages").mapObjects { PrivateMessage(it.optInt("id"), it.optBoolean("mine"), it.optStr("message"), it.optBoolean("read"), it.optStr("createdAt")) },
        )
    }

    suspend fun notifications(): Pair<List<NotificationItem>, Counters> {
        val j = call("api/mobile/notifications.php")
        val items = j.optJSONArray("notifications").mapObjects { n ->
            NotificationItem(
                n.optInt("id"), n.optStr("type"), n.optStr("title"), n.optStr("message"), n.optBoolean("read"), n.optStr("createdAt"),
                n.optJSONObject("target")?.let { NotificationTarget(it.optStr("screen"), it.optInt("id")) },
            )
        }
        return items to counters(j)
    }

    suspend fun markNotification(id: Int?): Counters {
        val body = if (id == null) JSONObject().put("action", "read_all") else JSONObject().put("action", "read").put("id", id)
        return counters(call("api/mobile/notifications.php", body))
    }

    /** status null ise yalnız sayaçları ve "görüldü" bilgisini günceller. */
    suspend fun presence(status: Presence? = null): Triple<Presence, Counters, List<UserCard>> {
        val j = if (status == null) call("api/mobile/presence.php") else call("api/mobile/presence.php", JSONObject().put("status", status.code))
        return Triple(Presence.of(j.optStr("status", "online")), counters(j), j.optJSONArray("onlineFriends").mapObjects { UserCard.parse(it) })
    }

    suspend fun userProfile(id: Int): PublicProfile {
        val p = call("api/mobile/user.php?id=$id").optJSONObject("profile") ?: JSONObject()
        return PublicProfile(
            card = UserCard.parse(p),
            isOwn = p.optBoolean("isOwn"), isBot = p.optBoolean("isBot"), isGuest = p.optBoolean("isGuest"),
            rankName = p.optStrOrNull("rankName"), rankColor = p.optStrOrNull("rankColor"),
            private = p.optBoolean("private"), fullName = p.optStr("fullName"), location = p.optStr("location"), bio = p.optStr("bio"),
            score = p.optInt("score"), wins = p.optInt("wins"), losses = p.optInt("losses"), draws = p.optInt("draws"), gamesPlayed = p.optInt("gamesPlayed"),
            friendState = p.optStr("friendState", "none"), friendshipId = p.optInt("friendshipId"),
            blockedByMe = p.optBoolean("blockedByMe"), blockedMe = p.optBoolean("blockedMe"),
            canMessage = p.optBoolean("canMessage"), canFriend = p.optBoolean("canFriend"),
            stats = p.optJSONArray("stats").mapObjects { GameStat.parse(it) },
        )
    }

    suspend fun myProfile(): MyProfile {
        val j = call("api/mobile/profile.php")
        val p = j.optJSONObject("profile") ?: JSONObject()
        val w = j.optJSONObject("wallet") ?: JSONObject()
        return MyProfile(
            user = UserInfo.parse(p),
            email = p.optStr("email"), fullName = p.optStr("fullName"), country = p.optStr("country"), city = p.optStr("city"),
            birthDate = p.optStr("birthDate"), bio = p.optStr("bio"), profilePrivate = p.optBoolean("profilePrivate"),
            wins = p.optInt("wins"), gamesPlayed = p.optInt("gamesPlayed"), pendingAvatar = p.optBoolean("pendingAvatar"),
            avatarUploadEnabled = p.optBoolean("avatarUploadEnabled", true), nickColorEditable = p.optBoolean("nickColorEditable", true),
            balance = w.optInt("balance"), totalEarned = w.optInt("totalEarned"), totalSpent = w.optInt("totalSpent"),
            transactions = j.optJSONArray("transactions").mapObjects { WalletTx(it.optStr("direction"), it.optInt("amount"), it.optInt("balanceAfter"), it.optStr("description"), it.optStr("createdAt")) },
            stats = j.optJSONArray("stats").mapObjects { GameStat.parse(it) },
        )
    }

    /** Kaydedip yeni oturum bilgisini döndürür (şifre değişince yeni anahtar gelir). */
    suspend fun saveProfile(fields: JSONObject): Pair<String, AuthPayload> {
        val j = call("api/mobile/profile.php", fields.put("action", "save_profile"))
        return j.optStr("message") to storeAuth(j)
    }

    suspend fun changePassword(current: String, new: String, confirm: String): Pair<String, AuthPayload> {
        val j = call(
            "api/mobile/profile.php",
            JSONObject().put("action", "change_password").put("current_password", current).put("new_password", new).put("confirm_password", confirm),
        )
        return j.optStr("message") to storeAuth(j)
    }

    suspend fun uploadAvatar(jpeg: ByteArray): String {
        val part = jpeg.toRequestBody("image/jpeg".toMediaType())
        val body = MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("avatar_file", "avatar.jpg", part).build()
        return call("api/mobile/avatar.php", multipart = body).optStr("message")
    }

    private fun parseEquipment(j: JSONObject): Pair<Int, List<EquipmentItem>> {
        val items = j.optJSONArray("equipment").mapObjects { e ->
            val type = e.optStr("equipmentType")
            EquipmentItem(
                id = e.optInt("id"), type = type, name = e.optStr("name"), description = e.optStr("description"), price = e.optInt("price"),
                style = EquipStyle(e.optInt("id"), e.optStr("name"), e.optStr("primaryColor"), e.optStr("secondaryColor"), e.optStr("accentColor"), e.optStr("pattern", "classic")),
                owned = e.optBoolean("owned"), equipped = e.optBoolean("equipped"),
            )
        }
        return j.optInt("walletBalance") to items
    }

    suspend fun market(): Pair<Int, List<EquipmentItem>> = parseEquipment(call("api/mobile/market.php"))

    /** action: buy veya equip */
    suspend fun marketAction(action: String, itemId: Int): Pair<Int, List<EquipmentItem>> =
        parseEquipment(call("api/mobile/market.php", JSONObject().put("action", action).put("equipment_item_id", itemId)))

    suspend fun tableEquipment(tableId: Int): TableEquipment {
        val j = call("api/mobile/table_equipment.php?table_id=$tableId")
        fun map(k: String): Map<String, EquipStyle> {
            val o = j.optJSONObject(k) ?: return emptyMap()
            return o.keys().asSequence().associateWith { type -> EquipStyle.parse(o.optJSONObject(type), EquipStyle.default(type)) }
        }
        return TableEquipment(map("host"), map("own"), j.optBoolean("canChoose"))
    }

    /** Yalnız HTTPS adreslerini kabul et (şifresiz yayınlar sunucu vekili üzerinden gelir). */
    private fun httpsOrNull(v: String?): String? = v?.trim()?.takeIf { it.startsWith("https://") }

    suspend fun radio(): RadioInfo {
        val j = call("api/mobile/radio.php")
        val channels = j.optJSONArray("channels").mapObjects { c ->
            val proxy = httpsOrNull(c.optStr("proxyUrl")) ?: return@mapObjects null
            RadioChannel(
                id = c.optInt("id"),
                name = c.optStr("name", "Radyo"),
                url = httpsOrNull(c.optStr("url")) ?: proxy,
                proxyUrl = proxy,
                backupUrl = httpsOrNull(c.optStrOrNull("backupUrl")),
                hls = c.optBoolean("hls"),
                requestEnabled = c.optBoolean("requestEnabled"),
            )
        }.filterNotNull()
        return RadioInfo(j.optBoolean("enabled") && channels.isNotEmpty(), channels, j.optInt("requestCost"), j.optInt("walletBalance"), j.optBoolean("canRequest"))
    }

    /** Şarkı isteği: (mesaj, yeni bakiye) */
    suspend fun radioRequest(channelId: Int, artist: String, title: String, note: String): Pair<String, Int> {
        val j = call(
            "api/mobile/radio.php",
            JSONObject().put("action", "request").put("channel_id", channelId).put("artist", artist).put("song_title", title).put("note", note),
        )
        return j.optStr("message", "İsteğiniz alındı.") to j.optInt("walletBalance")
    }
}
