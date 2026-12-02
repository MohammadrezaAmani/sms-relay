package dev.messagerelay

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

object RelayStore {
    private fun prefs(c: Context) = c.getSharedPreferences("bank_relay", Context.MODE_PRIVATE)
    data class Settings(val endpoint: String, val allowHttp: Boolean, val autoStart: Boolean, val enabled: Boolean)
    data class Item(val id: String, val endpoint: String, val allowHttp: Boolean, val text: String, val timestamp: Long, val sender: String) {
        fun payload(kind: String = "transaction_sms") = JSONObject().put("id", id).put("type", kind)
            .put("text", text).put("timestamp_ms", timestamp).put("sender", sender)
        fun stored() = payload().put("endpoint", endpoint).put("allow_http", allowHttp)
        companion object {
            fun from(o: JSONObject) = Item(o.getString("id"), o.getString("endpoint"),
                o.getBoolean("allow_http"), o.getString("text"), o.getLong("timestamp_ms"), o.getString("sender"))
        }
    }
    fun settings(c: Context): Settings = prefs(c).let {
        Settings(it.getString("endpoint", "") ?: "", it.getBoolean("allow_http", false), it.getBoolean("auto_start", true), it.getBoolean("enabled", false))
    }
    @Synchronized fun save(c: Context, s: Settings): Boolean {
        val old = settings(c)
        require(count(c) == 0 || (old.endpoint == s.endpoint && old.allowHttp == s.allowHttp)) { "برای تغییر مقصد ابتدا صف ارسال را خالی کنید." }
        return prefs(c).edit().putString("endpoint", s.endpoint).putBoolean("allow_http", s.allowHttp)
            .putBoolean("auto_start", s.autoStart).putBoolean("enabled", s.enabled).commit()
    }
    fun pause(c: Context) = prefs(c).edit().putBoolean("enabled", false).commit()
    private fun queue(c: Context): MutableList<Item> {
        val a = JSONArray(prefs(c).getString("queue", "[]") ?: "[]")
        return (0 until a.length()).map { Item.from(a.getJSONObject(it)) }.toMutableList()
    }
    private fun write(c: Context, items: List<Item>) {
        val a = JSONArray(); items.forEach { a.put(it.stored()) }
        check(prefs(c).edit().putString("queue", a.toString()).commit()) { "ذخیره صف ناموفق بود." }
    }
    fun testItem(s: Settings) = Item(UUID.randomUUID().toString(), s.endpoint, s.allowHttp,
        "Message Relay test", System.currentTimeMillis(), "test")
    fun smsItem(s: Settings, text: String, sender: String, timestamp: Long): Item {
        require(TransactionFilter.accepts(text))
        val digest = MessageDigest.getInstance("SHA-256").digest("$sender\u0000$timestamp\u0000$text".toByteArray(Charsets.UTF_8))
        val id = digest.joinToString("") { "%02x".format(it.toInt() and 255) }
        return Item(id, s.endpoint, s.allowHttp, text, timestamp, sender)
    }
    @Synchronized fun add(c: Context, item: Item) {
        require(TransactionFilter.accepts(item.text))
        val q = queue(c); if (q.any { it.id == item.id }) return
        require(q.size < 1000) { "صف پر است." }; q.add(item); write(c, q)
    }
    @Synchronized fun first(c: Context): Item? = queue(c).firstOrNull()
    @Synchronized fun remove(c: Context, id: String) = write(c, queue(c).filterNot { it.id == id })
    @Synchronized fun clear(c: Context) = write(c, emptyList())
    @Synchronized fun count(c: Context) = queue(c).size
    fun status(c: Context): String = prefs(c).getString("status", "هنوز ارسالی انجام نشده است.") ?: ""
    fun status(c: Context, message: String) { prefs(c).edit().putString("status", message).apply() }
}
