package `in`.onekosh.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Talks to the OneKosh backend on the laptop. The Param 2 key never leaves the backend. */
object Api {
    private const val DEFAULT = "http://192.168.1.5:8000"
    private lateinit var prefs: android.content.SharedPreferences

    fun init(ctx: Context) { appCtx = ctx.applicationContext; prefs = ctx.getSharedPreferences("onekosh", Context.MODE_PRIVATE); Offline.init(ctx) }
    /** Standalone: answer from the saved results on the phone; only brand-new text goes to the laptop. */
    var standalone: Boolean
        get() = prefs.getBoolean("standalone", true)
        set(v) { prefs.edit().putBoolean("standalone", v).apply() }
    var base: String
        get() = prefs.getString("server", DEFAULT)!!.trimEnd('/')
        set(v) { prefs.edit().putString("server", v.trim().trimEnd('/')).apply() }
    var name: String
        get() = Secure.dec(prefs.getString("name", "")) ?: ""
        set(v) { prefs.edit().putString("name", Secure.enc(v.trim())).apply() }
    var lang: String
        get() = prefs.getString("second_lang", "hi")!!
        set(v) { prefs.edit().putString("second_lang", v).apply() }
    var textScale: Float
        get() = prefs.getFloat("text_scale", 1.0f)
        set(v) { prefs.edit().putFloat("text_scale", v).apply() }
    /** "light", "dark" or "system" (follow the phone). */
    var theme: String
        get() = prefs.getString("theme", "system")!!
        set(v) { prefs.edit().putString("theme", v).apply() }
    /** The key that pairs this phone with the OneKosh server, so other devices on the Wi-Fi can't use it. */
    private val token: String by lazy { runCatching { appCtx.assets.open("pairing.txt").bufferedReader().use { it.readText().trim() } }.getOrDefault("") }
    private lateinit var appCtx: Context
    fun validAddress(s: String) = Regex("""^https?://[A-Za-z0-9.\-]+(:\d{1,5})?/?$""").matches(s.trim())
    var askedName: Boolean
        get() = prefs.getBoolean("asked_name", false)
        set(v) { prefs.edit().putBoolean("asked_name", v).apply() }
    var today: String
        get() = prefs.getString("today", "2026-12-17")!!
        set(v) { prefs.edit().putString("today", v).apply() }

    class ApiError(msg: String) : Exception(msg)

    suspend fun get(path: String): String = call("GET", path, null)
    suspend fun post(path: String, body: JSONObject): String = call("POST", path, body.toString())
    suspend fun delete(path: String): String = call("DELETE", path, null)

    private suspend fun call(method: String, path: String, body: String?): String = withContext(Dispatchers.IO) {
        if (standalone) {
            Offline.handle(method, path, body)?.let { return@withContext it }
            try {
                return@withContext http(method, path, body, connect = 3000)
            } catch (e: ApiError) {
                if (e.message?.startsWith("Can't reach") == true)
                    throw ApiError("New text needs Param 2, which runs on the laptop server, and it isn't reachable. Everything else works offline. Try one of the prepared examples below.")
                throw e
            }
        }
        http(method, path, body, connect = 6000)
    }

    private fun http(method: String, path: String, body: String?, connect: Int): String {
        val c = (URL(base + path).openConnection() as HttpURLConnection)
        try {
            c.requestMethod = method
            if (token.isNotEmpty()) c.setRequestProperty("X-OneKosh-Token", token)
            c.useCaches = false
            c.connectTimeout = connect
            c.readTimeout = if (method == "GET") 15000 else 45000
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(text).optString("detail") }.getOrNull()
                throw ApiError(if (!detail.isNullOrBlank()) detail else "Server error $code")
            }
            return text
        } catch (e: ApiError) {
            throw e
        } catch (e: Exception) {
            throw ApiError("Can't reach the OneKosh server at $base. Is the phone on the same Wi-Fi as the laptop, and is the server running?")
        } finally {
            c.disconnect()
        }
    }

    fun q(s: String): String = URLEncoder.encode(s, "UTF-8")
}

// ------------------------------------------------------------------ models
data class Opt(val v: String, val label: String)
data class Question(val id: String, val kind: String, val confidence: Double, val title: String, val body: String, val options: List<Opt>)
data class Alert(val code: String, val severity: String, val title: String, val body: String, val ref: String?, val kind: String?)
data class Care(val task: String, val nextDue: String)
data class Item(
    val id: String, val name: String, val category: String, val categoryName: String, val categoryHi: String, val brand: String?,
    val price: Double?, val bought: String, val store: String, val warrantyMonths: Int, val warrantyTypical: Boolean,
    val warrantyEnds: String, val daysLeft: Int, val returnBy: String?, val care: List<Care>, val sources: List<String>, val confidence: Double,
    val serial: String = "",
)
data class PriceRise(val from: Double, val to: Double)
data class Recurring(
    val id: String, val merchant: String, val amount: Double, val monthly: Double, val every: String, val nextDate: String,
    val service: String?, val kind: String, val isEmi: Boolean, val isBill: Boolean, val priceRise: PriceRise?,
)
data class Emi(val name: String, val lender: String, val emi: Double, val paid: Int, val tenure: Int, val nextDate: String,
               val interestPaid: Double, val interestLeft: Double, val rate: Double, val principal: Double)
data class NoCost(val price: Double, val months: Int, val instalment: Double, val fee: Double, val extra: Double, val pct: Double)
data class Coupon(val id: String, val kind: String, val merchant: String, val value: Double, val balance: Double, val validTill: String?,
                  val daysLeft: Int?, val minOrder: Double?, val hasCode: Boolean, val status: String)
data class Trial(val id: String, val merchant: String, val amount: Double, val ends: String, val daysLeft: Int)
data class Dup(val id: String, val of: String, val score: Double, val evidence: String)
data class Msg(val id: String, val ts: String, val source: String, val sender: String, val subject: String?, val text: String,
               val type: String, val typeScore: Double, val merchant: String?, val amount: Double?)
data class AppState(
    val today: String, val alerts: List<Alert>, val questions: List<Question>, val items: List<Item>, val recurring: List<Recurring>,
    val emis: List<Emi>, val noCost: List<NoCost>, val coupons: List<Coupon>, val trials: List<Trial>, val duplicates: List<Dup>,
    val monthly: Double, val yearly: Double, val thisWeekTotal: Double, val couponValue: Double, val couponCount: Int,
    val kept: Int, val itemCount: Int, val recurringCount: Int, val bySource: Map<String, Int>, val dropped: Map<String, Int>,
    val thisWeek: List<Recurring>, val recent: List<Msg>, val sources: Map<String, Boolean>,
)

// ------------------------------------------------------------------ parsing
private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else List(length()) { getJSONObject(it) }
private fun JSONArray?.strs(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }
private fun JSONObject.str(k: String): String? = if (isNull(k) || !has(k)) null else getString(k)
private fun JSONObject.dbl(k: String): Double? = if (isNull(k) || !has(k)) null else getDouble(k)
private fun JSONObject.intMap(k: String): Map<String, Int> = optJSONObject(k)?.let { o -> o.keys().asSequence().associateWith { o.getInt(it) } } ?: emptyMap()

fun parseQuestion(o: JSONObject) = Question(o.getString("id"), o.getString("kind"), o.optDouble("confidence", 0.0), o.getString("title"),
    o.optString("body"), o.getJSONArray("options").objs().map { Opt(it.getString("v"), it.getString("label")) })
fun parseAlert(o: JSONObject) = Alert(o.getString("code"), o.getString("severity"), o.getString("title"), o.optString("body"), o.str("ref"), o.str("kind"))
fun parseItem(o: JSONObject) = Item(
    o.getString("id"), o.getString("name"), o.getString("category"), o.getString("category_name"), o.getString("category_hi"), o.str("brand"),
    o.dbl("price"), o.getString("bought"), o.getString("store"), o.getInt("warranty_months"), o.getBoolean("warranty_typical"),
    o.getString("warranty_ends"), o.getInt("days_left"), o.str("return_by"),
    o.optJSONArray("care").objs().map { Care(it.getString("task"), it.getString("next_due")) }, o.optJSONArray("sources").strs(), o.optDouble("confidence", 0.0), o.optString("serial"))
fun parseRecurring(o: JSONObject) = Recurring(
    o.getString("id"), o.getString("merchant"), o.getDouble("amount"), o.getDouble("monthly"), o.getString("every"), o.getString("next_date"),
    o.str("service"), o.getString("kind"), o.optBoolean("is_emi"), o.optBoolean("is_bill"),
    o.optJSONObject("price_rise")?.let { PriceRise(it.getDouble("from"), it.getDouble("to")) })
fun parseMsg(o: JSONObject) = Msg(o.getString("id"), o.getString("ts"), o.getString("source"), o.getString("sender"), o.str("subject"),
    o.optString("text"), o.getString("type"), o.optDouble("type_score", 0.0), o.str("merchant"), o.dbl("amount"))
fun parseCoupon(o: JSONObject) = Coupon(o.getString("id"), o.getString("kind"), o.getString("merchant"), o.optDouble("value", 0.0),
    o.optDouble("balance", 0.0), o.str("valid_till"), if (o.isNull("days_left")) null else o.getInt("days_left"), o.dbl("min_order"),
    o.optBoolean("has_code"), o.getString("status"))

fun parseState(text: String): AppState {
    val o = JSONObject(text)
    val t = o.getJSONObject("totals")
    val c = o.getJSONObject("counts")
    return AppState(
        today = o.getString("today"),
        alerts = o.getJSONArray("alerts").objs().map(::parseAlert),
        questions = o.getJSONArray("questions").objs().map(::parseQuestion),
        items = o.getJSONArray("items").objs().map(::parseItem),
        recurring = o.getJSONArray("recurring").objs().map(::parseRecurring),
        emis = o.getJSONArray("emis").objs().map {
            Emi(it.getString("name"), it.getString("lender"), it.getDouble("emi"), it.optInt("paid"), it.optInt("tenure"), it.getString("next_date"),
                it.optDouble("interest_paid", 0.0), it.optDouble("interest_left", 0.0), it.optDouble("rate", 0.0), it.optDouble("principal", 0.0))
        },
        noCost = o.getJSONArray("no_cost_emi").objs().map {
            NoCost(it.getDouble("price"), it.getInt("months"), it.getDouble("instalment"), it.getDouble("fee"), it.getDouble("extra"), it.getDouble("pct"))
        },
        coupons = o.getJSONArray("coupons").objs().map(::parseCoupon),
        trials = o.getJSONArray("trials").objs().map { Trial(it.getString("id"), it.getString("merchant"), it.optDouble("amount", 0.0), it.getString("ends"), it.getInt("days_left")) },
        duplicates = o.getJSONArray("duplicates").objs().map { Dup(it.getString("id"), it.getString("of"), it.getDouble("score"), it.getString("evidence")) },
        monthly = t.getDouble("monthly"), yearly = t.getDouble("yearly"), thisWeekTotal = t.getDouble("this_week"),
        couponValue = t.getDouble("coupon_value"), couponCount = t.getInt("coupon_count"),
        kept = c.getInt("kept"), itemCount = c.getInt("items"), recurringCount = c.getInt("recurring"),
        bySource = c.intMap("by_source"), dropped = c.intMap("dropped"),
        thisWeek = o.getJSONArray("this_week").objs().map(::parseRecurring),
        recent = o.getJSONArray("recent").objs().map(::parseMsg),
        sources = o.optJSONObject("sources")?.let { s -> s.keys().asSequence().associateWith { s.getBoolean(it) } } ?: emptyMap(),
    )
}
