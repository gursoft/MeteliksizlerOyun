package com.meteliksizler.oyun.json

import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * org.json (Android) ile aynı davranan küçük, çok platformlu JSON sınıfları.
 * Uygulama kodu Android sürümündeki gibi JSONObject / JSONArray kullanmaya devam eder.
 */
class JSONException(message: String) : Exception(message)

private object JsonNullValue {
    override fun equals(other: Any?): Boolean = other == null || other === this
    override fun hashCode(): Int = 0
    override fun toString(): String = "null"
}

class JSONObject() {
    internal val map: LinkedHashMap<String, Any?> = LinkedHashMap()

    constructor(text: String) : this() {
        val element = try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw JSONException(e.message ?: "Geçersiz JSON")
        }
        val obj = element as? JsonObject ?: throw JSONException("JSON nesnesi bekleniyordu")
        obj.forEach { (k, v) -> map[k] = fromElement(v) }
    }

    constructor(source: Map<*, *>) : this() {
        source.forEach { (k, v) -> if (k != null && v != null) map[k.toString()] = wrap(v) }
    }

    fun put(key: String, value: Any?): JSONObject {
        if (value == null) map.remove(key) else map[key] = wrap(value)
        return this
    }

    fun opt(key: String): Any? = map[key]
    fun has(key: String): Boolean = map.containsKey(key)
    fun isNull(key: String): Boolean = map[key].let { it == null || it === NULL }
    fun length(): Int = map.size
    fun keys(): Iterator<String> = map.keys.toList().iterator()
    fun names(): JSONArray? = if (map.isEmpty()) null else JSONArray(map.keys.toList())
    fun remove(key: String): Any? = map.remove(key)

    fun optBoolean(key: String, fallback: Boolean = false): Boolean = toBoolean(map[key]) ?: fallback
    fun optInt(key: String, fallback: Int = 0): Int = toNumber(map[key])?.toInt() ?: fallback
    fun optLong(key: String, fallback: Long = 0L): Long = toNumber(map[key])?.toLong() ?: fallback
    fun optDouble(key: String, fallback: Double = Double.NaN): Double = toNumber(map[key])?.toDouble() ?: fallback
    fun optString(key: String, fallback: String = ""): String {
        val v = map[key]
        return if (v == null || v === NULL) fallback else stringOf(v)
    }
    fun optJSONObject(key: String): JSONObject? = map[key] as? JSONObject
    fun optJSONArray(key: String): JSONArray? = map[key] as? JSONArray

    fun get(key: String): Any = map[key] ?: throw JSONException("JSONObject[\"$key\"] bulunamadı")
    fun getString(key: String): String = get(key).let { if (it is String) it else throw JSONException("JSONObject[\"$key\"] metin değil") }
    fun getInt(key: String): Int = toNumber(get(key))?.toInt() ?: throw JSONException("JSONObject[\"$key\"] sayı değil")
    fun getLong(key: String): Long = toNumber(get(key))?.toLong() ?: throw JSONException("JSONObject[\"$key\"] sayı değil")
    fun getDouble(key: String): Double = toNumber(get(key))?.toDouble() ?: throw JSONException("JSONObject[\"$key\"] sayı değil")
    fun getBoolean(key: String): Boolean = toBoolean(get(key)) ?: throw JSONException("JSONObject[\"$key\"] mantıksal değil")
    fun getJSONObject(key: String): JSONObject = get(key) as? JSONObject ?: throw JSONException("JSONObject[\"$key\"] nesne değil")
    fun getJSONArray(key: String): JSONArray = get(key) as? JSONArray ?: throw JSONException("JSONObject[\"$key\"] dizi değil")

    override fun toString(): String = StringBuilder().also { writeValue(it, this) }.toString()

    override fun equals(other: Any?): Boolean = other is JSONObject && other.map == map
    override fun hashCode(): Int = map.hashCode()

    companion object {
        /**
         * org.json'daki JSONObject.NULL karşılığı.
         * Objective-C'de NULL bir makro olduğu için iOS başlığında farklı adla dışa aktarılır.
         */
        @OptIn(ExperimentalObjCName::class)
        @ObjCName("jsonNull")
        val NULL: Any = JsonNullValue
    }
}

class JSONArray() {
    internal val list: ArrayList<Any?> = ArrayList()

    constructor(text: String) : this() {
        val element = try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw JSONException(e.message ?: "Geçersiz JSON")
        }
        val arr = element as? JsonArray ?: throw JSONException("JSON dizisi bekleniyordu")
        arr.forEach { list.add(fromElement(it)) }
    }

    constructor(source: Collection<*>) : this() {
        source.forEach { list.add(wrap(it)) }
    }

    fun put(value: Any?): JSONArray {
        list.add(wrap(value))
        return this
    }

    fun put(index: Int, value: Any?): JSONArray {
        while (list.size <= index) list.add(JSONObject.NULL)
        list[index] = wrap(value)
        return this
    }

    fun length(): Int = list.size
    fun opt(index: Int): Any? = list.getOrNull(index)
    fun isNull(index: Int): Boolean = opt(index).let { it == null || it === JSONObject.NULL }
    fun remove(index: Int): Any? = if (index in list.indices) list.removeAt(index) else null

    fun optBoolean(index: Int, fallback: Boolean = false): Boolean = toBoolean(opt(index)) ?: fallback
    fun optInt(index: Int, fallback: Int = 0): Int = toNumber(opt(index))?.toInt() ?: fallback
    fun optLong(index: Int, fallback: Long = 0L): Long = toNumber(opt(index))?.toLong() ?: fallback
    fun optDouble(index: Int, fallback: Double = Double.NaN): Double = toNumber(opt(index))?.toDouble() ?: fallback
    fun optString(index: Int, fallback: String = ""): String {
        val v = opt(index)
        return if (v == null || v === JSONObject.NULL) fallback else stringOf(v)
    }
    fun optJSONObject(index: Int): JSONObject? = opt(index) as? JSONObject
    fun optJSONArray(index: Int): JSONArray? = opt(index) as? JSONArray

    fun get(index: Int): Any = opt(index) ?: throw JSONException("JSONArray[$index] bulunamadı")
    fun getString(index: Int): String = get(index).let { if (it is String) it else throw JSONException("JSONArray[$index] metin değil") }
    fun getInt(index: Int): Int = toNumber(get(index))?.toInt() ?: throw JSONException("JSONArray[$index] sayı değil")
    fun getJSONObject(index: Int): JSONObject = get(index) as? JSONObject ?: throw JSONException("JSONArray[$index] nesne değil")
    fun getJSONArray(index: Int): JSONArray = get(index) as? JSONArray ?: throw JSONException("JSONArray[$index] dizi değil")

    override fun toString(): String = StringBuilder().also { writeValue(it, this) }.toString()

    override fun equals(other: Any?): Boolean = other is JSONArray && other.list == list
    override fun hashCode(): Int = list.hashCode()
}

// ------------------------------------------------------------------ yardımcılar

/** Ham JSON metnini nesne, dizi veya basit değere çevirir (Socket.IO olayları için). */
fun parseJsonValue(text: String): Any? = fromElement(Json.parseToJsonElement(text))

internal fun fromElement(e: JsonElement): Any? = when (e) {
    is JsonNull -> JSONObject.NULL
    is JsonObject -> JSONObject().also { o -> e.forEach { (k, v) -> o.map[k] = fromElement(v) } }
    is JsonArray -> JSONArray().also { a -> e.forEach { a.list.add(fromElement(it)) } }
    is JsonPrimitive -> when {
        e.isString -> e.content
        e.content == "true" -> true
        e.content == "false" -> false
        else -> parseNumber(e.content)
    }
}

private fun parseNumber(s: String): Any {
    val isDecimal = s.contains('.') || s.contains('e') || s.contains('E')
    if (!isDecimal) {
        s.toIntOrNull()?.let { return it }
        s.toLongOrNull()?.let { return it }
    }
    return s.toDoubleOrNull() ?: s
}

internal fun wrap(v: Any?): Any? = when (v) {
    null -> JSONObject.NULL
    is JSONObject, is JSONArray, is String, is Boolean, is Int, is Long, is Double -> v
    is Float -> v.toDouble()
    is Short -> v.toInt()
    is Byte -> v.toInt()
    is Number -> v.toDouble()
    is Char -> v.toString()
    is Map<*, *> -> JSONObject(v)
    is Collection<*> -> JSONArray(v)
    is Array<*> -> JSONArray(v.toList())
    is IntArray -> JSONArray(v.toList())
    is LongArray -> JSONArray(v.toList())
    is DoubleArray -> JSONArray(v.toList())
    is BooleanArray -> JSONArray(v.toList())
    is Enum<*> -> v.name
    else -> if (v === JSONObject.NULL) v else v.toString()
}

private fun toNumber(v: Any?): Number? = when (v) {
    is Number -> v
    is String -> v.trim().let { s -> s.toLongOrNull() ?: s.toDoubleOrNull() }
    is Boolean -> null
    else -> null
}

private fun toBoolean(v: Any?): Boolean? = when (v) {
    is Boolean -> v
    is String -> when (v.lowercase()) { "true" -> true; "false" -> false; else -> null }
    else -> null
}

private fun stringOf(v: Any): String = when (v) {
    is Double -> numberText(v)
    else -> v.toString()
}

private fun numberText(d: Double): String {
    if (d.isNaN() || d.isInfinite()) return "null"
    if (d == kotlin.math.floor(d) && kotlin.math.abs(d) < 1e15) return d.toLong().toString()
    return d.toString()
}

private fun writeValue(sb: StringBuilder, v: Any?) {
    when (v) {
        null -> sb.append("null")
        is JSONObject -> {
            sb.append('{')
            var first = true
            for ((k, value) in v.map) {
                if (!first) sb.append(',')
                first = false
                writeString(sb, k)
                sb.append(':')
                writeValue(sb, value)
            }
            sb.append('}')
        }
        is JSONArray -> {
            sb.append('[')
            v.list.forEachIndexed { i, value ->
                if (i > 0) sb.append(',')
                writeValue(sb, value)
            }
            sb.append(']')
        }
        is String -> writeString(sb, v)
        is Boolean -> sb.append(v.toString())
        is Double -> sb.append(numberText(v))
        is Float -> sb.append(numberText(v.toDouble()))
        is Number -> sb.append(v.toString())
        else -> if (v === JSONObject.NULL) sb.append("null") else writeString(sb, v.toString())
    }
}

private fun writeString(sb: StringBuilder, s: String) {
    sb.append('"')
    for (c in s) {
        when (c) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            '\b' -> sb.append("\\b")
            '\u000C' -> sb.append("\\f")
            else -> if (c < ' ' || c == ' ' || c == ' ') {
                sb.append("\\u")
                sb.append(c.code.toString(16).padStart(4, '0'))
            } else sb.append(c)
        }
    }
    sb.append('"')
}
