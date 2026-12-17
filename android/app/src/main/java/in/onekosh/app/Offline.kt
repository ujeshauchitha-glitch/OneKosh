package `in`.onekosh.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Standalone mode. The app ships with saved results (assets/bundle.json) that the real pipeline
 * (Param 2 + plain code) produced for every demo day, plus prepared searches, repairs, rules and item
 * suggestions. Offline, the app answers the same API calls from that bundle, and keeps the user's own
 * taps (answers, coupons used, rules, switches, consents, items added) on the phone.
 * Brand-new typed text still needs Param 2, so those calls go to the laptop server when it's reachable.
 */
object Offline {
    private lateinit var ctx: Context
    private var b: JSONObject? = null
    private val lock = Any()

    fun init(c: Context) { ctx = c.applicationContext }

    private fun bundle(): JSONObject = synchronized(lock) {
        b ?: JSONObject(ctx.assets.open("bundle.json").bufferedReader().use { it.readText() }).also { b = it }
    }

    fun norm(s: String) = s.lowercase().trim().trimEnd('?', '.', '!', '।').split(Regex("\\s+")).joinToString(" ")
    fun examples(kind: String): List<String> = runCatching { bundle().getJSONObject(kind).keys().asSequence().toList() }.getOrDefault(emptyList())

    // ------------------------------------------------------------------ what the user did, kept on the phone
    private val prefs get() = ctx.getSharedPreferences("onekosh_local", Context.MODE_PRIVATE)
    private fun local(): JSONObject = JSONObject(Secure.dec(prefs.getString("local", null)) ?: "{}").apply {
        for (k in listOf("answers", "autos")) if (!has(k)) put(k, JSONObject())
        for (k in listOf("rules", "consents", "manual")) if (!has(k)) put(k, JSONArray())
    }
    private fun save(l: JSONObject) = prefs.edit().putString("local", Secure.enc(l.toString())).apply()
    private fun nextId(l: JSONObject): Int { val n = l.optInt("next", 1); l.put("next", n + 1); return n }

    /** Answers a call from the bundle, or returns null when it needs Param 2 on the server. */
    fun handle(method: String, path: String, body: String?): String? {
        val url = path.substringBefore("?")
        val qs = path.substringAfter("?", "").split("&").filter { it.contains("=") }
            .associate { it.substringBefore("=") to java.net.URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        val today = qs["today"] ?: Api.today
        val bodyJ = body?.let { JSONObject(it) }
        val l = local()
        return when {
            method == "GET" && url == "/api/state" -> state(today, l).toString()
            method == "GET" && url == "/api/messages" -> messages(today, qs["type"]).toString()
            method == "GET" && url.startsWith("/api/message/") -> bundle().getJSONObject("message").optJSONObject(url.substringAfterLast("/"))?.toString()
                ?: throw Api.ApiError("Message not found")
            method == "GET" && url.matches(Regex("/api/coupon/.+/code")) ->
                JSONObject().put("code", bundle().getJSONObject("codes").optString(url.split("/")[3]).ifEmpty { throw Api.ApiError("No code saved") }).toString()
            method == "GET" && url == "/api/search" -> bundle().getJSONObject("search").optJSONObject(norm(qs["q"] ?: ""))?.toString()
            method == "POST" && url == "/api/repair" -> bundle().getJSONObject("repair").optJSONObject(norm(bodyJ!!.getString("problem")))?.toString()
            method == "POST" && url == "/api/rules/parse" -> bundle().getJSONObject("rules").optJSONObject(norm(bodyJ!!.getString("sentence")))?.toString()
            method == "GET" && url == "/api/suggest" -> bundle().getJSONObject("suggest").optJSONArray(norm(qs["text"] ?: ""))?.toString()
            method == "POST" && url == "/api/paste" -> null
            method == "POST" && url == "/api/answer" -> { l.getJSONObject("answers").put(bodyJ!!.getString("key"), bodyJ.get("value")); save(l); ok() }
            method == "POST" && url == "/api/automations" -> { l.getJSONObject("autos").put(bodyJ!!.getString("code"), bodyJ.getBoolean("on")); save(l); ok() }
            method == "GET" && url == "/api/automations" -> automations(today, l).toString()
            method == "GET" && url == "/api/rules" -> rules(l).toString()
            method == "POST" && url == "/api/rules" -> { l.getJSONArray("rules").put(bodyJ!!.put("id", nextId(l))); save(l); ok() }
            method == "DELETE" && url.startsWith("/api/rules/") -> { val id = url.substringAfterLast("/").toInt(); l.put("rules", JSONArray(l.getJSONArray("rules").objs().filter { it.getInt("id") != id })); save(l); ok() }
            method == "GET" && url == "/api/consents" -> JSONArray(l.getJSONArray("consents").objs().reversed()).toString()
            method == "POST" && url == "/api/consents" -> { l.getJSONArray("consents").put(bodyJ!!.put("id", nextId(l)).put("given_at", System.currentTimeMillis() / 1000.0).put("withdrawn_at", JSONObject.NULL)); save(l); ok() }
            method == "POST" && url.matches(Regex("/api/consents/\\d+/withdraw")) -> {
                val id = url.split("/")[3].toInt(); l.getJSONArray("consents").objs().filter { it.getInt("id") == id }.forEach { it.put("withdrawn_at", System.currentTimeMillis() / 1000.0) }; save(l); ok()
            }
            method == "GET" && url == "/api/categories" -> bundle().getJSONArray("categories").toString()
            method == "POST" && url == "/api/manual" -> { l.getJSONArray("manual").put(bodyJ); save(l); ok() }
            method == "POST" && url == "/api/sources" -> throw Api.ApiError("Switching sources re-reads the messages, which needs the laptop server.")
            method == "GET" && url == "/api/claim_info" -> bundle().getJSONObject("claim_info").toString()
            method == "GET" && url == "/api/privacy" -> bundle().getJSONObject("privacy").toString()
            method == "GET" && url == "/api/eval" -> bundle().getJSONObject("eval").toString()
            method == "POST" && url == "/api/delete_everything" -> { prefs.edit().clear().apply(); ok() }
            method == "GET" && url == "/api/health" -> JSONObject().put("ok", true).put("offline", true).toString()
            else -> null
        }
    }

    private fun ok() = "{\"ok\":true}"
    private fun JSONArray.objs(): List<JSONObject> = List(length()) { getJSONObject(it) }

    // ------------------------------------------------------------------ state for a day, with the user's taps applied
    private fun state(today: String, l: JSONObject): JSONObject {
        val states = bundle().getJSONObject("states")
        val day = if (states.has(today)) today else bundle().getString("demo_today")
        val s = JSONObject(states.getJSONObject(day).toString())  // a copy
        val ans = l.getJSONObject("answers")
        val t = LocalDate.parse(day)
        val cats = bundle().getJSONArray("categories").objs().associateBy { it.getString("id") }
        val msgs = bundle().getJSONObject("message")

        s.put("questions", JSONArray(s.getJSONArray("questions").objs().filter { !ans.has(it.getString("id")) }))

        val items = s.getJSONArray("items").objs().toMutableList()
        fun addItem(id: String, name: String, cat: JSONObject, bought: String, price: Double?, store: String, sources: JSONArray,
                    givenMonths: Int? = null, brand: String? = null, serial: String = "") {
            val b = LocalDate.parse(bought)
            if (b.isAfter(t)) return
            val months = givenMonths ?: cat.getInt("warranty_months")
            val ends = b.plusMonths(months.toLong())
            val care = JSONArray()
            cat.getJSONArray("care").let { cs ->
                for (i in 0 until cs.length()) {
                    val c = cs.getJSONArray(i); var n = b.plusDays(c.getLong(1)); while (n.isBefore(t)) n = n.plusDays(c.getLong(1))
                    care.put(JSONObject().put("task", c.getString(0)).put("every_days", c.getInt(1)).put("next_due", n.toString()))
                }
            }
            items += JSONObject().put("id", id).put("name", name).put("category", cat.getString("id")).put("category_name", cat.getString("name"))
                .put("category_hi", cat.getString("hi")).put("brand", brand ?: JSONObject.NULL).put("price", price ?: JSONObject.NULL).put("bought", bought)
                .put("store", store).put("warranty_months", months).put("warranty_typical", givenMonths == null).put("serial", serial).put("warranty_ends", ends.toString())
                .put("days_left", ChronoUnit.DAYS.between(t, ends)).put("return_by", JSONObject.NULL).put("care", care)
                .put("sources", sources).put("confidence", 1.0).put("answered", true)
        }
        ans.keys().forEach { k ->
            val v = ans.opt(k)
            if (k.startsWith("item:") && v is String && v !in setOf("none", "other")) {
                val m = msgs.optJSONObject(k.removePrefix("item:")) ?: return@forEach
                cats[v]?.let { addItem("i_" + m.getString("id"), it.getString("name"), it, m.getString("ts").take(10), m.optDouble("amount"), m.optString("merchant"), JSONArray().put(m.getString("id"))) }
            }
        }
        l.getJSONArray("manual").objs().forEachIndexed { i, m ->
            cats[m.getString("category")]?.let { addItem("i_manual$i", m.getString("name"), it, m.optString("bought", day),
                if (m.isNull("price") || !m.has("price")) null else m.getDouble("price"), m.optString("store").ifBlank { "Added by you" }, JSONArray(),
                if (m.has("warranty_months")) m.getInt("warranty_months") else null,
                if (m.isNull("brand") || !m.has("brand")) null else m.getString("brand"), m.optString("serial")) }
        }
        items.sortBy { it.getString("warranty_ends") }
        s.put("items", JSONArray(items))

        val rec = s.getJSONArray("recurring").objs().filter { ans.optString("rec:" + it.getString("id")) != "no" }
        rec.forEach { if (ans.optString("rec:" + it.getString("id")) == "yes") it.put("kind", "confirmed") }
        s.put("recurring", JSONArray(rec))
        val monthly = rec.sumOf { it.getDouble("monthly") }

        val coupons = s.getJSONArray("coupons").objs()
        coupons.forEach { if (ans.optString("coupon:" + it.getString("id").drop(1)) == "used") it.put("status", "used") }
        val active = coupons.filter { it.getString("status") == "active" }
        s.getJSONObject("totals").put("monthly", Math.round(monthly)).put("yearly", Math.round(monthly * 12))
            .put("coupon_value", active.sumOf { it.optDouble("balance", 0.0) }).put("coupon_count", active.size)
        s.getJSONObject("counts").put("items", items.size).put("recurring", rec.size)

        val autos = l.getJSONObject("autos")
        val alerts = s.getJSONArray("alerts").objs().filter { autos.optBoolean(it.getString("code"), true) }.toMutableList()
        alerts += ruleAlerts(l, items, rec, active, s.getJSONArray("trials").objs(), t)
        val order = mapOf("urgent" to 0, "soon" to 1, "info" to 2)
        s.put("alerts", JSONArray(alerts.sortedBy { order[it.getString("severity")] ?: 2 }))
        return s
    }

    private fun ruleAlerts(l: JSONObject, items: List<JSONObject>, rec: List<JSONObject>, coupons: List<JSONObject>, trials: List<JSONObject>, t: LocalDate): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        fun a(title: String, sentence: String, ref: String, kind: String) =
            out.add(JSONObject().put("code", "U1").put("severity", "soon").put("title", "Your rule: $title").put("body", sentence).put("ref", ref).put("kind", kind))
        fun nd(r: JSONObject) = ChronoUnit.DAYS.between(t, LocalDate.parse(r.getString("next_date")))
        l.getJSONArray("rules").objs().forEach { r ->
            val p = r.optJSONObject("params") ?: JSONObject(); val days = p.optInt("days", 7); val amt = p.optDouble("amount", 0.0); val s = r.getString("sentence")
            when (r.getString("template")) {
                "warranty_before" -> items.filter { it.getInt("days_left") in 0..days && it.optDouble("price", 0.0) >= amt }
                    .forEach { a("${it.getString("category_name")} warranty ends in ${it.getInt("days_left")} days", s, it.getString("id"), "item") }
                "price_rise" -> rec.filter { !it.isNull("price_rise") && it.getDouble("amount") >= amt }.forEach { a("${it.getString("merchant")} price went up", s, it.getString("id"), "recurring") }
                "bill_before" -> rec.filter { it.optBoolean("is_bill") && nd(it) in 0..days }.forEach { a("${it.getString("merchant")} bill due in ${nd(it)} days", s, it.getString("id"), "recurring") }
                "emi_before" -> rec.filter { it.optBoolean("is_emi") && nd(it) in 0..days }.forEach { a("EMI due in ${nd(it)} days", s, it.getString("id"), "recurring") }
                "coupon_before" -> coupons.filter { !it.isNull("days_left") && it.getInt("days_left") in 0..days }
                    .forEach { a("${it.getString("merchant")} ${it.getString("kind").replace("_", " ")} expires in ${it.getInt("days_left")} days", s, it.getString("id"), "coupon") }
                "trial_before" -> trials.filter { it.getInt("days_left") in 0..days }.forEach { a("${it.getString("merchant")} trial ends in ${it.getInt("days_left")} days", s, it.getString("id"), "trial") }
            }
        }
        return out
    }

    private fun messages(today: String, type: String?): JSONObject {
        val m = bundle().getJSONObject("messages")
        val upTo = today + "T99"
        val rows = m.getJSONArray("rows").objs().filter { it.getString("ts") <= upTo }
        val types = JSONObject(); rows.groupingBy { it.getString("type") }.eachCount().forEach { (k, v) -> types.put(k, v) }
        val states = bundle().getJSONObject("states")
        val dups = states.optJSONObject(today)?.getJSONArray("duplicates") ?: JSONArray()
        return JSONObject().put("rows", JSONArray(rows.filter { type.isNullOrEmpty() || it.getString("type") == type }.sortedByDescending { it.getString("ts") }))
            .put("types", types).put("duplicates", dups)
            .put("dropped", JSONArray(m.getJSONArray("dropped").objs().filter { it.getString("ts") <= upTo }))
    }

    private fun automations(today: String, l: JSONObject): JSONObject {
        val all = bundle().getJSONObject("automations")
        val rows = (all.optJSONArray(today) ?: all.getJSONArray(bundle().getString("demo_today"))).objs()
        val autos = l.getJSONObject("autos")
        rows.forEach { it.put("on", autos.optBoolean(it.getString("code"), it.getBoolean("on"))) }
        return JSONObject().put("rows", JSONArray(rows))
    }

    private fun rules(l: JSONObject): JSONArray {
        val parsed = bundle().getJSONObject("rules"); val tpl = bundle().getJSONObject("templates")
        return JSONArray(l.getJSONArray("rules").objs().map { r ->
            val label = parsed.optJSONObject(norm(r.getString("sentence")))?.optString("label")?.takeIf { it.isNotEmpty() }
                ?: tpl.optString(r.getString("template")).replace("{days}", r.optJSONObject("params")?.optString("days") ?: "").replace("{amount_txt}", "").replace("{amount}", "")
            JSONObject(r.toString()).put("label", label)
        })
    }
}
