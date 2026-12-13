package com.ihab.money.data

import android.content.Context
import androidx.room.Room
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.ihab.money.domain.NoteCodec
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Single source of truth. Everything is stored ON THE PHONE (Room + SharedPreferences);
 * the Google Sheet is a mirror that is kept in sync in the background.
 */
object Repo {
    private lateinit var db: AppDb
    private lateinit var ctx: Context
    private val gson = Gson()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _tx = MutableStateFlow<List<Tx>>(emptyList()); val tx: StateFlow<List<Tx>> = _tx
    private val _s = MutableStateFlow(Settings()); val settings: StateFlow<Settings> = _s
    val pending = MutableStateFlow(0)
    /** "ok" | "wait" | "err" | "off" | "busy" */
    val syncState = MutableStateFlow("off")
    val syncMsg = MutableStateFlow<String?>(null)
    val ready = MutableStateFlow(false)

    fun init(c: Context) {
        if (::db.isInitialized) return
        ctx = c.applicationContext
        db = Room.databaseBuilder(ctx, AppDb::class.java, "felousy.db").build()
        val p = ctx.getSharedPreferences("felousy", 0)
        _s.value = p.getString("settings", null)?.let { runCatching { gson.fromJson(it, Settings::class.java) }.getOrNull() } ?: Settings()
        scope.launch { _tx.value = db.dao().all(); pending.value = db.dao().opCount(); ready.value = true; syncLabel() }
    }

    /* ---------------- settings ---------------- */
    fun update(push: Map<String, Any>? = null, f: (Settings) -> Settings) {
        _s.value = f(_s.value)
        ctx.getSharedPreferences("felousy", 0).edit().putString("settings", gson.toJson(_s.value)).apply()
        push?.forEach { (k, v) -> enqueue(setting(k, v)) }
    }
    fun setBudget(b: Map<String, Double>) { update { it.copy(budget = b) }; enqueueDebounced("budget") { JsonObject().apply { addProperty("action", "setBudget"); add("budget", gson.toJsonTree(b)) } } }
    fun setItems(l: List<Item>) { update { it.copy(items = l) }; enqueueDebounced("items") { setting("items", gson.toJson(l)) } }
    fun setEgypt(e: Egypt) { update { it.copy(egypt = e) }; syncFamilyBudget(); enqueueDebounced("egypt") { setting("egypt", gson.toJson(e)) } }
    fun setGoals(l: List<Goal>) { update { it.copy(goals = l) }; enqueueDebounced("goals") { setting("goals", gson.toJson(l)) } }
    fun setFunds(l: List<Fund>) { update { it.copy(funds = l) }; enqueueDebounced("funds") { setting("funds", gson.toJson(l)) } }
    fun setRate(r: Double, auto: Boolean, date: String = _s.value.rateDate) { update { it.copy(rate = r, rateAuto = auto, rateDate = date) }; syncFamilyBudget(); enqueueDebounced("rate") { setting("rate", r) } }
    fun setStart(d: Int) { update { it.copy(start = d) }; enqueueDebounced("start") { setting("start", d) } }
    fun setTheme(t: String) { update { it.copy(theme = t) }; enqueueDebounced("theme") { setting("theme", t) } }

    fun syncFamilyBudget() { val s = _s.value; val t = s.egypt.list.sumOf { it.bd }
        if (t > 0 && s.rate > 0) { val v = Math.round(t / s.rate).toDouble(); if (s.budget["family"] != v) setBudget(s.budget + ("family" to v)) } }

    private fun setting(k: String, v: Any) = JsonObject().apply { addProperty("action", "setSetting"); addProperty("key", k)
        when (v) { is Number -> addProperty("value", v); is Boolean -> addProperty("value", v); else -> addProperty("value", v.toString()) } }

    /* ---------------- transactions ---------------- */
    fun uid() = "t" + java.lang.Long.toString(System.currentTimeMillis(), 36) + (1000..9999).random()
    fun nowIso(): String = LocalDateTime.now().toString().take(19)
    private fun wire(t: Tx): JsonObject = JsonObject().apply {
        addProperty("id", t.id); addProperty("date", t.date); addProperty("type", t.type); addProperty("amount", t.amount)
        addProperty("cur", t.cur); addProperty("cat", t.cat); addProperty("note", NoteCodec.encode(t)); addProperty("created", t.created)
    }
    fun saveTx(t: Tx, isNew: Boolean) {
        _tx.value = _tx.value.filter { it.id != t.id } + t
        scope.launch { db.dao().upsert(t); addOp(JsonObject().apply { addProperty("action", if (isNew) "save" else "update"); add("tx", wire(t)) }) }
    }
    fun deleteTx(id: String) {
        _tx.value = _tx.value.filter { it.id != id }
        scope.launch { db.dao().delete(id); addOp(JsonObject().apply { addProperty("action", "delete"); addProperty("id", id) }) }
    }
    suspend fun resetLocal() { db.dao().clear(); db.dao().clearOps(); _tx.value = emptyList(); pending.value = 0
        update { Settings(api = it.api, token = it.token, theme = it.theme, aiKey = it.aiKey) } }

    /* ---------------- sync queue ---------------- */
    private val debounced = HashMap<String, Job>()
    private fun enqueueDebounced(key: String, make: () -> JsonObject) { debounced[key]?.cancel(); debounced[key] = scope.launch { delay(1200); addOp(make()) } }
    private fun enqueue(o: JsonObject) { scope.launch { addOp(o) } }
    private suspend fun addOp(o: JsonObject) { db.dao().addOp(Op(json = o.toString())); pending.value = db.dao().opCount(); flush() }

    private val flushLock = kotlinx.coroutines.sync.Mutex()
    suspend fun flush(): Boolean {
        if (!flushLock.tryLock()) return false
        try {
            val s = _s.value; if (s.api.isBlank()) { syncLabel(); return true }
            syncState.value = "busy"
            while (true) { val op = db.dao().firstOp() ?: break; call(JsonParser.parseString(op.json).asJsonObject); db.dao().removeOp(op.seq); pending.value = db.dao().opCount() }
            syncLabel(); return true
        } catch (e: ServerError) { syncState.value = "err"; syncMsg.value = errMsg(e.message ?: ""); return false }
        catch (e: Exception) { syncState.value = "wait"; return false }
        finally { flushLock.unlock() }
    }
    fun syncLabel() { syncState.value = when { _s.value.api.isBlank() -> "off"; pending.value > 0 -> "wait"; else -> "ok" } }

    /** Push queue, then mirror the sheet back to the phone (only when nothing is waiting). */
    suspend fun pull(): Boolean {
        if (_s.value.api.isBlank()) return false
        flush(); if (db.dao().opCount() > 0) return false
        return try {
            val j = call(JsonObject().apply { addProperty("action", "getAll") })
            val list = j.getAsJsonArray("tx")?.mapNotNull { e -> runCatching { val o = e.asJsonObject
                NoteCodec.decode(Tx(id = o.str("id"), type = o.str("type").ifBlank { "out" }, amount = o.get("amount")?.asDouble ?: 0.0, cur = o.str("cur").ifBlank { "SAR" },
                    cat = o.str("cat").ifBlank { "other" }, note = o.str("note"), date = o.str("date").take(10), created = o.str("created"))) }.getOrNull() }?.filter { it.id.isNotBlank() && it.date.length == 10 } ?: emptyList()
            db.dao().replaceAll(list); _tx.value = list
            val budget = j.getAsJsonObject("budget")?.entrySet()?.associate { it.key to it.value.asDouble }
            val st = j.getAsJsonObject("settings")
            update { s0 -> var s = s0
                if (!budget.isNullOrEmpty()) s = s.copy(budget = budget)
                st?.let { o ->
                    o.num("rate")?.takeIf { it > 0 }?.let { s = s.copy(rate = it) }; o.num("start")?.takeIf { it > 0 }?.let { s = s.copy(start = it.toInt()) }
                    o.raw("theme")?.let { s = s.copy(theme = it) }
                    o.raw("items")?.let { r -> runCatching { gson.fromJson(r, Array<Item>::class.java).toList() }.getOrNull()?.let { s = s.copy(items = it) } }
                    o.raw("egypt")?.let { r -> runCatching { gson.fromJson(r, Egypt::class.java) }.getOrNull()?.takeIf { it.subs != null }?.let { s = s.copy(egypt = it) } }
                    o.raw("goals")?.let { r -> runCatching { gson.fromJson(r, Array<Goal>::class.java).toList() }.getOrNull()?.let { s = s.copy(goals = it) } }
                    o.raw("funds")?.let { r -> runCatching { gson.fromJson(r, Array<Fund>::class.java).toList() }.getOrNull()?.let { s = s.copy(funds = it) } }
                }
                s.copy(lastSync = System.currentTimeMillis()) }
            syncLabel(); true
        } catch (e: ServerError) { syncState.value = "err"; syncMsg.value = errMsg(e.message ?: ""); false }
        catch (e: Exception) { syncState.value = "wait"; false }
    }
    private fun JsonObject.str(k: String) = get(k)?.takeIf { !it.isJsonNull }?.asString ?: ""
    private fun JsonObject.num(k: String) = get(k)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asDouble }.getOrNull() }
    private fun JsonObject.raw(k: String) = get(k)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }

    class ServerError(m: String) : Exception(m)
    fun errMsg(m: String) = when { m.contains("unknown action") -> "⚠️ كود الشيت لسه قديم — حدّثه وانشره إصدار جديد"; m.contains("token") -> "🔑 كلمة السر مش زي اللي في الكود"; else -> "⚠️ الشيت: $m" }

    /** Apps Script answers POST with a 302 to googleusercontent — follow it by hand with GET. */
    suspend fun call(body: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val s = _s.value; body.addProperty("token", s.token)
        var c = (URL(s.api).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; instanceFollowRedirects = false; connectTimeout = 15000; readTimeout = 30000
            setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        }
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        var hops = 0
        while (c.responseCode in 300..399 && hops++ < 5) { val loc = c.getHeaderField("Location"); c.disconnect()
            c = (URL(loc).openConnection() as HttpURLConnection).apply { instanceFollowRedirects = true; connectTimeout = 15000; readTimeout = 30000 } }
        val txt = c.inputStream.bufferedReader().use { it.readText() }; c.disconnect()
        val j = JsonParser.parseString(txt).asJsonObject
        if (j.get("ok")?.asBoolean != true) throw ServerError(j.get("error")?.asString ?: "error")
        j
    }

    /* ---------------- EGP rate (auto) ---------------- */
    suspend fun autoRate(force: Boolean = false) = withContext(Dispatchers.IO) {
        val s = _s.value; if (!s.rateAuto) return@withContext
        if (!force && s.rate > 0 && s.rateDate == LocalDate.now().toString()) return@withContext
        for (u in listOf("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/sar.json", "https://latest.currency-api.pages.dev/v1/currencies/sar.json")) {
            try {
                val txt = (URL(u).openConnection() as HttpURLConnection).run { connectTimeout = 10000; readTimeout = 10000; inputStream.bufferedReader().use { it.readText() } }
                val o = JsonParser.parseString(txt).asJsonObject; val r = o.getAsJsonObject("sar").get("egp").asDouble
                if (r > 1) { setRate(Math.round(r * 100) / 100.0, true, o.get("date")?.asString ?: LocalDate.now().toString()); break }
            } catch (_: Exception) { }
        }
    }
}
