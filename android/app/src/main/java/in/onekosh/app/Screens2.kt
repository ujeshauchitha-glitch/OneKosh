package `in`.onekosh.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import org.json.JSONArray
import org.json.JSONObject

private fun JSONArray.objs() = List(length()) { getJSONObject(it) }

/** Runs a request, keeping its result, loading flag and error together. */
class Req<T> { var data by mutableStateOf<T?>(null); var busy by mutableStateOf(false); var err by mutableStateOf<String?>(null) }

@Composable
fun <T> rememberReq() = remember { Req<T>() }

fun <T> Req<T>.run(block: suspend () -> T) {
    busy = true; err = null
    Store.launch {
        try { data = block() } catch (e: Exception) { err = e.message } finally { busy = false }
    }
}

/** Prepared examples that work offline (their Param 2 answers are saved in the app). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Examples(kind: String, onPick: (String) -> Unit) {
    val ex = remember(kind) { Offline.examples(kind).take(10) }
    if (ex.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Works offline:", style = T_small)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { ex.forEach { e -> Chip(e) { onPick(e) } } }
    }
}

// ------------------------------------------------------------------ Vault
@Composable
fun VaultScreen(nav: NavHostController) {
    var type by rememberSaveable { mutableStateOf("") }
    var q by rememberSaveable { mutableStateOf("") }
    val r = rememberReq<JSONObject>()
    LaunchedEffect(type, Store.today, Store.state) { r.run { JSONObject(Api.get("/api/messages?today=${Store.today}" + if (type.isNotEmpty()) "&type=$type" else "")) } }
    ScreenList(tab = "vault") {
        item("hero") { TabHero(R.drawable.hero_vault, tr("documents"), "Documents") { Store.sheet = Sheet.Date } }
        item("search") {
            Row(Modifier.padding(PAD), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Field(q, { q = it }, "Search everything · खोजें · தேடு") { if (q.isNotBlank()) nav.open("search/" + android.net.Uri.encode(q)) } }
                Btn("", iconName = "search") { if (q.isNotBlank()) nav.open("search/" + android.net.Uri.encode(q)) }
            }
        }
        val d = r.data
        if (d == null) item("load") { if (r.err != null) ServerError() else Loading() }
        else {
            val types = d.getJSONObject("types")
            item("chips") {
                LazyRow(contentPadding = PAD, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Chip("All", type == "") { type = "" } }
                    items(types.keys().asSequence().sortedByDescending { types.getInt(it) }.toList()) { k -> Chip("${TYPE_LABEL[k] ?: k} ${types.getInt(k)}", type == k) { type = k } }
                }
            }
            d.getJSONArray("duplicates").objs().forEach { dup ->
                pad("dup" + dup.getString("id")) {
                    PCard(color = K.indigo) {
                        Text("Possible duplicate", style = T_kick.copy(color = K.sun))
                        Text("The same invoice is saved twice", style = T_title.copy(color = K.cream))
                        Text("${dup.getString("evidence")} · similarity ${dup.getDouble("score")}", style = T_small.copy(color = K.cream.copy(alpha = .85f)))
                        Btn("See the copy", small = true, gold = true) { Store.sheet = Sheet.Message(dup.getString("id")) }
                    }
                }
            }
            val rows = d.getJSONArray("rows").objs().map(::parseMsg)
            pad("list$type") { ListBox { rows.take(80).forEachIndexed { i, m -> if (i > 0) Dashed(); key(m.id) { MsgRow(m) } } } }
            pad("dropped") {
                val dr = d.getJSONArray("dropped").objs().groupingBy { it.getString("reason") }.eachCount()
                PCard { Text("Kept on your phone, never processed: ${dr.values.sum()} messages (" +
                    dr.entries.joinToString { (k, v) -> "$v ${if (k == "otp") "OTPs" else "personal chats"}" } + ").", style = T_small) }
            }
        }
    }
}

// ------------------------------------------------------------------ Search
@Composable
fun SearchScreen(nav: NavHostController, query: String) {
    var q by rememberSaveable { mutableStateOf(query) }
    var asked by rememberSaveable { mutableStateOf(query) }
    val r = rememberReq<JSONObject>()
    LaunchedEffect(asked) { if (asked.isNotBlank()) r.run { JSONObject(Api.get("/api/search?q=${Api.q(asked)}&today=${Store.today}")) } }
    ScreenList(name = "search") {
        item("hero") { TabHero(R.drawable.hero_vault, tr("search"), "Search", onBack = { nav.popBackStack() }, search = false) { Store.sheet = Sheet.Date } }
        item("box") {
            Row(Modifier.padding(PAD), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Field(q, { q = it }, "Warranty, bills, coupons… any language") { asked = q } }
                Btn("", iconName = "search") { asked = q }
            }
        }
        if (asked.isBlank()) item("empty") {
            Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Search your things, payments, coupons and messages. Ask the way you talk, in any Indian language.", style = T_small)
                Examples("search") { q = it; asked = it }
            }
        }
        item("res") {
            AnimatedContent(Triple(r.data, r.busy, r.err), transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 12 }) togetherWith fadeOut(tween(120)) }, label = "res") { (d, busy, err) ->
                Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when {
                        busy -> Text("Asking Param 2…", style = T_small)
                        err != null -> { PCard(color = K.warn) { Text(err, style = T_body) }; Examples("search") { q = it; asked = it } }
                        d != null -> SearchResults(d, nav)
                    }
                }
            }
        }
    }
}

@Composable
fun SearchResults(d: JSONObject, nav: NavHostController) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (d.getString("time") != "none") Pill(d.getString("time").replace("_", " "), "indigo")
        Text("Matched by meaning, by Param 2", style = T_small)
    }
    val s = d.optJSONObject("structured")
    when (s?.optString("type")) {
        "payments" -> OCard {
            val rows = s.getJSONArray("rows").objs().map(::parseRecurring)
            Text("${rows.size} payments ${s.getString("window").replace("_", " ")}", style = T_kick)
            Text(inr(s.getDouble("total")), style = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, color = K.ink))
            rows.forEach { Box(Modifier.offset(x = (-14).dp)) { PayRow(it, false) } }
        }
        "warranty" -> s.optJSONObject("item")?.let { o ->
            val it = parseItem(o)
            OCard(onClick = { nav.open("item/${it.id}") }) {
                Text(it.categoryName, style = T_kick); Text(it.name, style = T_title.copy(fontSize = 15.sp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Warranty ends ${dLong(it.warrantyEnds)}", style = T_body); DaysPill(it.daysLeft)
                }
            }
        }
        "coupons" -> OCard {
            val rows = s.getJSONArray("rows").objs().map(::parseCoupon)
            Text("You have ${rows.size} active coupons and gift cards", style = T_kick)
            rows.take(4).forEach { c -> Row { Text(c.merchant, style = T_body, modifier = Modifier.weight(1f)); Text(inr(c.balance), style = T_title.copy(fontSize = 14.sp)) } }
            Btn("Open coupons", small = true, ghost = true) { nav.open("coupons") }
        }
        "repair" -> Btn("Open the repair helper", Modifier.fillMaxWidth(), iconName = "wrench") { nav.open("repairq/" + android.net.Uri.encode(d.getString("q"))) }
    }
    if (!d.getBoolean("confident")) PCard { Text("No confident match. Try asking differently.", style = T_small) }
    ListBox {
        d.getJSONArray("results").objs().forEachIndexed { i, x ->
            if (i > 0) Dashed()
            val o = x.getJSONObject("obj"); val kind = x.getString("kind"); val score = x.getDouble("score")
            val meta = (if (i == 0) "Best match · " else "") + when (kind) { "item" -> "Your thing"; "recurring" -> "Payment"; "coupon" -> "Coupon"; else -> "Message" }
            when (kind) {
                "item" -> Row2("${o.getString("category_name")} · ${o.getString("name")}", "Warranty till ${dLong(o.getString("warranty_ends"))}\n$meta") { nav.open("item/${o.getString("id")}") }
                "recurring" -> Row2("${o.getString("merchant")} · ${inr(o.getDouble("amount"))}", "Next ${dShort(o.getString("next_date"))}\n$meta") { nav.goTab("payments") }
                "coupon" -> Row2("${o.getString("merchant")} ${o.getString("kind").replace("_", " ")} · ${inr(o.optDouble("balance"))}", "Till ${dShort(o.optString("valid_till"))}\n$meta") { nav.open("coupons") }
                else -> Row2(o.optString("subject").ifBlank { o.optString("merchant").ifBlank { TYPE_LABEL[o.getString("type")] ?: "" } },
                    (x.optString("answer_line").takeIf { it.isNotBlank() }?.let { "“$it”\n" } ?: "") + meta + " · " + langOf(o.optString("text"))) { Store.sheet = Sheet.Message(o.getString("id")) }
            }
        }
    }
}

// ------------------------------------------------------------------ Repair
@Composable
fun RepairScreen(nav: NavHostController, itemId: String, preset: String) {
    val ctx = LocalContext.current
    var picked by rememberSaveable { mutableStateOf(itemId) }
    val item = Store.state?.items?.find { it.id == picked }
    var p by rememberSaveable { mutableStateOf(preset.trim()) }
    val r = rememberReq<JSONObject>()
    fun go() { if (p.isNotBlank()) r.run { JSONObject(Api.post("/api/repair", JSONObject().put("problem", p).put("item_id", if (picked.isBlank()) JSONObject.NULL else picked).put("today", Store.today))) } }
    LaunchedEffect(Unit) { if (p.isNotBlank()) go() }
    ScreenList(name = "repair") {
        item("hero") { TabHero(R.drawable.hero_assets, tr("repair"), "Repair", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
        if (itemId.isBlank()) pad("pick") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Which item?", style = T_kick)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Not sure", picked.isBlank()) { picked = "" }
                    Store.state?.items?.forEach { i -> Chip(i.categoryName, picked == i.id) { picked = i.id } }
                }
            }
        }
        pad("form") {
            OCard {
                Text(item?.let { "What's wrong with your ${it.categoryName.lowercase()}?" } ?: "Describe the problem, in any language", style = T_kick)
                Field(p, { p = it }, "mixer chalte chalte band ho jata hai · fridge thanda nahi kar raha", minLines = 3)
                Btn(if (r.busy) "Asking Param 2…" else "Find the fix", Modifier.fillMaxWidth(), enabled = !r.busy) { go() }
            }
        }
        r.err?.let { e -> pad("err") { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { PCard(color = K.warn) { Text(e, style = T_body) }; Examples("repair") { p = it; go() } } } }
        r.data?.let { d ->
            d.getJSONArray("sections").objs().forEachIndexed { i, s ->
                pad("sec$i") {
                    val inner: @Composable ColumnScope.() -> Unit = {
                        Text("${if (i == 0) "Most likely fix" else "Also possible"} · ${s.getString("category").replace("_", " ")} manual · similarity ${s.getDouble("score")}", style = T_kick)
                        Text(s.getString("title"), style = T_title); Text(s.getString("text"), style = T_body)
                    }
                    if (i == 0) OCard(content = inner) else PCard(content = inner)
                }
            }
            d.optJSONObject("item")?.let { it ->
                val inW = d.getBoolean("in_warranty")
                pad("centres") {
                    PCard {
                        Text(if (inW) "Under warranty: use the brand's service" else "Out of warranty: a trusted multi-brand shop", style = T_kick)
                        Text("${it.getString("name")} · warranty ${if (inW) "until" else "ended"} ${dLong(it.getString("warranty_ends"))}", style = T_small)
                        d.getJSONArray("centres").objs().forEach { c -> Text("${c.getString("name")}\n${c.getString("city")} · ${c.getString("phone")}", style = T_body, modifier = Modifier.padding(top = 6.dp)) }
                    }
                }
                pad("complaint") {
                    PCard {
                        Text("Ready-to-send complaint", style = T_kick)
                        Text(d.getString("complaint"), style = T_body)
                        Btn("Copy", small = true) { copy(ctx, d.getString("complaint")) }
                    }
                }
            }
            pad("note") { Text("Sample service centres for the demo. General advice only: unplug before checking anything.", style = T_small) }
        }
    }
}

// ------------------------------------------------------------------ Automations
@Composable
fun AutomationsScreen(nav: NavHostController) {
    val autos = rememberReq<JSONArray>()
    val rules = rememberReq<JSONArray>()
    val parsed = rememberReq<JSONObject>()
    var sentence by rememberSaveable { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Store.today, tick) {
        autos.run { JSONObject(Api.get("/api/automations?today=${Store.today}")).getJSONArray("rows") }
        rules.run { JSONArray(Api.get("/api/rules")) }
    }
    ScreenList(name = "automations") {
        item("hero") { TabHero(R.drawable.hero_payments, tr("reminders"), "Reminders", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
        pad("intro") { OCard { Text("Reminds and prepares. Never pays or cancels.", style = T_kick); Text("Change the date with the calendar chip to watch automations fire.", style = T_small) } }
        Store.state?.let { st ->
            if (st.alerts.isNotEmpty()) {
                pad("firing") { Text("Firing on ${dLong(Store.today)} (${st.alerts.size})", style = T_h2) }
                st.alerts.forEach { a -> pad("a" + a.code + a.title) { AlertRow(a, nav) } }
            }
        }
        pad("rule") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Ornament("Write your own rule")
                PCard {
                    Text("In any language, e.g. \"500 se upar wale subscription ka price badhe to batao\"", style = T_small)
                    Field(sentence, { sentence = it }, "Remind me a week before any warranty over ₹10,000 ends")
                    Btn(if (parsed.busy) "Asking Param 2…" else "Make the rule", Modifier.fillMaxWidth(), enabled = !parsed.busy && sentence.isNotBlank()) {
                        parsed.run { JSONObject(Api.post("/api/rules/parse", JSONObject().put("sentence", sentence))) }
                    }
                    parsed.err?.let { Text(it, style = T_small); Examples("rules") { ex -> sentence = ex; parsed.run { JSONObject(Api.post("/api/rules/parse", JSONObject().put("sentence", ex))) } } }
                    parsed.data?.let { p ->
                        PCard(color = K.indigo) {
                            Text("Here's the rule I made · match ${p.getDouble("score")}", style = T_kick.copy(color = K.sun))
                            Text(p.getString("label"), style = T_title.copy(color = K.cream))
                            if (!p.getBoolean("confident")) Text("Not sure about this one. Check it before saving.", style = T_small.copy(color = K.cream))
                            Btn("Confirm", small = true, gold = true) {
                                Store.launch {
                                    Api.post("/api/rules", JSONObject().put("sentence", p.getString("sentence")).put("template", p.getString("template")).put("params", p.getJSONObject("params")))
                                    parsed.data = null; sentence = ""; tick++; Store.toast("Rule saved"); Store.changed()
                                }
                            }
                        }
                    }
                }
                rules.data?.objs()?.forEach { r ->
                    PCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(r.getString("label"), style = T_title.copy(fontSize = 14.sp)); Text("“${r.getString("sentence")}”", style = T_small) }
                            Btn("Remove", small = true, ghost = true) { Store.launch { Api.delete("/api/rules/${r.getInt("id")}"); tick++; Store.changed() } }
                        }
                    }
                }
            }
        }
        autos.data?.let { a ->
            val rows = a.objs()
            listOf("warranty" to "Warranties", "payments" to "Subscriptions and autopays", "emi" to "EMIs", "coupons" to "Coupons and gift cards").forEach { (g, label) ->
                pad("g$g") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(label, style = T_h2)
                        ListBox {
                            rows.filter { it.getString("group") == g }.forEachIndexed { i, r ->
                                if (i > 0) Dashed()
                                var on by remember(r.getString("code"), r.getBoolean("on")) { mutableStateOf(r.getBoolean("on")) }
                                Row2(r.getString("name"), if (r.getInt("fired") > 0) "${r.getInt("fired")} result${if (r.getInt("fired") > 1) "s" else ""}" else "Nothing right now",
                                    lead = { Pill(r.getString("code"), "indigo") },
                                    trail = {
                                        Switch(on, { v -> on = v; Store.launch { Api.post("/api/automations", JSONObject().put("code", r.getString("code")).put("on", v)); Store.changed() } },
                                            colors = SwitchDefaults.colors(checkedTrackColor = K.green, checkedThumbColor = Color.White))
                                    })
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Add
@Composable
fun AddScreen(nav: NavHostController) {
    var paste by rememberSaveable { mutableStateOf("") }
    var words by rememberSaveable { mutableStateOf("") }
    val pr = rememberReq<JSONObject>()
    val sr = rememberReq<JSONArray>()
    ScreenList(tab = "add") {
        item("hero") { TabHero(R.drawable.hero_add, tr("add"), "Add") { Store.sheet = Sheet.Date } }
        item("body") {
            WithState { st ->
                Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OCard {
                        Text("Automatic · nothing to type", style = T_kick)
                        Text("${st.kept} messages understood · ${st.itemCount} things · ${st.recurringCount} payments", style = T_title)
                        Text("Demo feed for the fictional Kulkarni family. The same pipeline reads real SMS and email with your permission.", style = T_small)
                    }
                    ListBox {
                        listOf("sms" to "Bank and UPI SMS", "notif" to "Payment app notifications", "email" to "Order and invoice emails").forEachIndexed { i, (k, l) ->
                            if (i > 0) Dashed()
                            var on by remember(st.sources[k]) { mutableStateOf(st.sources[k] ?: true) }
                            Row2(l, "${st.bySource[k] ?: 0} messages read", trail = {
                                Switch(on, { v ->
                                    on = v
                                    Store.launch {
                                        val src = JSONObject(st.sources.mapValues { it.value }).put(k, v)
                                        Api.post("/api/sources", src); Store.changed()
                                    }
                                }, colors = SwitchDefaults.colors(checkedTrackColor = K.green, checkedThumbColor = Color.White))
                            })
                        }
                    }
                    PCard {
                        Text("Have a paper bill or a PDF?", style = T_kick)
                        Text("OneKosh reads bills, invoices and warranty cards in nine languages and fills in the form. You check it before it's saved.", style = T_small)
                        Btn("Scan a bill", Modifier.fillMaxWidth()) { Scan.clear(); nav.open("scan") }
                    }
                    Ornament("Try it live")
                    PCard {
                        Text("Paste any SMS or email, in any language", style = T_kick)
                        Field(paste, { paste = it }, "e.g. आपके खाते XX4821 से 17-12-26 को SHARMA ELECTRONICS पर ₹2,999 डेबिट हुए", minLines = 3)
                        Btn(if (pr.busy) "Reading…" else "Read it with Param 2", Modifier.fillMaxWidth(), enabled = !pr.busy && paste.isNotBlank()) {
                            pr.run { JSONObject(Api.post("/api/paste", JSONObject().put("text", paste).put("today", Store.today))).also { Store.changed() } }
                        }
                        pr.err?.let { Text(it, style = T_small) }
                        pr.data?.let { d ->
                            if (!d.isNull("dropped")) PCard { Text("Kept on the phone and not processed: ${if (d.getString("dropped") == "otp") "looks like an OTP" else "not from a registered business sender"}.", style = T_small) }
                            else d.optJSONObject("message")?.let { m ->
                                PCard(color = K.indigo) {
                                    Text("Param 2 read it as", style = T_kick.copy(color = K.sun))
                                    Text("${TYPE_LABEL[m.getString("type")]} · ${inr(m.optDouble("amount"))} · ${m.optString("merchant")}", style = T_title.copy(color = K.cream))
                                    Text("similarity ${m.getDouble("type_score")} · masked: ${m.getString("text").take(120)}", style = T_small.copy(color = K.cream.copy(alpha = .85f)))
                                }
                                d.getJSONArray("questions").objs().map(::parseQuestion).forEach { QuestionCard(it) }
                            }
                        }
                    }
                    PCard {
                        Text("Or add something by hand", style = T_kick)
                        Text("Type two words in any language. Next you'll be asked the date, price, shop and warranty.", style = T_small)
                        Field(words, { words = it }, "prestige cooker · पंखा · மிக்ஸி")
                        Btn(if (sr.busy) "Asking Param 2…" else "Find the category", Modifier.fillMaxWidth(), ghost = true, enabled = !sr.busy && words.isNotBlank()) {
                            sr.run { JSONArray(Api.get("/api/suggest?text=${Api.q(words)}")) }
                        }
                        sr.err?.let { Text(it, style = T_small); Examples("suggest") { ex -> words = ex; sr.run { JSONArray(Api.get("/api/suggest?text=${Api.q(ex)}")) } } }
                        sr.data?.let { a ->
                            Text("Param 2 thinks it's one of these:", style = T_small)
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                a.objs().forEachIndexed { i, c ->
                                    Btn("${c.getString("name")} · ${c.getString("hi")} ${Math.round(c.getDouble("score") * 100)}%", small = true, ghost = i > 0) {
                                        nav.open("additem/${c.getString("id")}/${android.net.Uri.encode(words.trim().ifBlank { "_" })}")
                                    }
                                }
                            }
                            Text("Not right? Pick it from the list below.", style = T_small)
                        }
                        var showAll by rememberSaveable { mutableStateOf(false) }
                        Btn(if (showAll) "Hide the list" else "Or pick from the list", Modifier.fillMaxWidth(), ghost = true, small = true) { showAll = !showAll }
                        if (showAll) CategoryPicker { id -> nav.open("additem/$id/${android.net.Uri.encode(words.trim().ifBlank { "_" })}") }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Privacy, settings, evaluation
@Composable
fun PrivacyScreen(nav: NavHostController) {
    val p = rememberReq<JSONObject>()
    val c = rememberReq<JSONArray>()
    val e = rememberReq<JSONObject>()
    var addr by remember { mutableStateOf(Api.base) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        p.run { JSONObject(Api.get("/api/privacy")) }; c.run { JSONArray(Api.get("/api/consents")) }; e.run { JSONObject(Api.get("/api/eval")) }
    }
    ScreenList(name = "privacy") {
        item("hero") { TabHero(R.drawable.hero_vault, tr("privacy"), "Privacy", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
        pad("about") {
            OCard {
                Text("Understands your messages: ${p.data?.optString("model") ?: "param2-embedding"}", style = T_kick)
                Text("Messages are filtered on the phone first (OTPs and personal chats never leave it). Balances, account numbers, PAN, Aadhaar, phone numbers, emails and coupon codes are masked. Only that masked text becomes Param 2 embeddings.", style = T_small)
                Text("Reads your bills: Tesseract, on this phone", Modifier.padding(top = 6.dp), style = T_kick)
                Text("Photos and PDFs of bills are read inside the app. They are not sent anywhere, and OneKosh doesn't keep them.", style = T_small)
            }
        }
        pad("security") {
            val ctx = LocalContext.current
            PCard {
                Text("Security", style = T_kick)
                var lock by remember { mutableStateOf(Lock.enabled) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Lock the app", style = T_title.copy(fontSize = 14.5.sp))
                        Text("Ask for ${Lock.method(ctx)} when OneKosh opens. Face unlock is never used.", style = T_small)
                    }
                    Switch(lock, { v ->
                        if (v && !Lock.available(ctx)) Store.toast("Set a screen lock on your phone first.")
                        else { lock = v; Lock.enabled = v }
                    }, colors = SwitchDefaults.colors(checkedTrackColor = K.green, checkedThumbColor = Color.White))
                }
                Dashed0()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hide from screenshots", style = T_title.copy(fontSize = 14.5.sp))
                        Text("Blocks screenshots and hides OneKosh in your recent apps. Coupon codes are always hidden.", style = T_small)
                    }
                    Switch(Lock.hideScreens, { Lock.setHide(it) }, colors = SwitchDefaults.colors(checkedTrackColor = K.green, checkedThumbColor = Color.White))
                }
                Dashed0()
                Text("Your answers, claims, phone number and address are encrypted on this phone with a key only this phone holds. Nothing is backed up to the cloud.", style = T_small)
            }
        }
        pad("settings") {
            PCard {
                var sa by remember { mutableStateOf(Api.standalone) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Standalone", style = T_title.copy(fontSize = 14.sp))
                        Text("Runs on the phone from saved Param 2 results. Only brand-new typed text uses the laptop.", style = T_small)
                    }
                    Switch(sa, { v -> sa = v; Api.standalone = v; Store.changed() }, colors = SwitchDefaults.colors(checkedTrackColor = K.green, checkedThumbColor = Color.White))
                }
                Spacer(Modifier.height(6.dp))
                Text("Server address (laptop's Wi-Fi IPv4)", style = T_kick)
                Field(addr, { addr = it }, "http://192.168.1.5:8000")
                Btn("Save", small = true) {
                    if (!Api.validAddress(addr)) Store.toast("That doesn't look like a server address, e.g. http://192.168.1.5:8000")
                    else { Api.base = addr; Store.changed(); tick++; Store.toast("Saved") }
                }
            }
        }
        pad("consents") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Consents", style = T_h2)
                val list = c.data?.objs().orEmpty()
                if (list.isEmpty()) Text("You haven't shared anything with a manufacturer.", style = T_small)
                else ListBox {
                    list.forEachIndexed { i, x ->
                        if (i > 0) Dashed()
                        Row2(x.getString("party"), "${x.getString("purpose")} · ${x.getJSONArray("fields").join(", ").replace("\"", "")}" + if (!x.isNull("withdrawn_at")) " · withdrawn" else "",
                            trail = { if (x.isNull("withdrawn_at")) Btn("Withdraw", small = true, ghost = true) { Store.launch { Api.post("/api/consents/${x.getInt("id")}/withdraw", JSONObject()); tick++; Store.changed() } } })
                    }
                }
            }
        }
        pad("sent") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("What left your phone", style = T_h2)
                val log = p.data?.optJSONArray("sent_log")?.objs().orEmpty()
                if (log.isEmpty()) Text("Nothing new since the cache was built.", style = T_small)
                else ListBox { log.take(20).forEachIndexed { i, l -> if (i > 0) Dashed(); Row2("${l.getString("purpose")} · ${l.getInt("n")} text${if (l.getInt("n") > 1) "s" else ""}", l.getString("sample")) } }
            }
        }
        pad("eval") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How well it works", style = T_h2)
                val d = e.data
                if (d == null || !d.optBoolean("ready")) Text("Run python -m eval.run_eval on the server first.", style = T_small)
                else {
                    Text(d.optString("note"), style = T_small)
                    ListBox {
                        d.getJSONArray("rows").objs().forEachIndexed { i, r ->
                            if (i > 0) Dashed()
                            Row2(r.getString("job"), "${r.getString("metric")} · n=${r.get("n")}", trail = {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(r.get("param2").toString(), style = T_title.copy(fontSize = 14.sp))
                                    if (!r.isNull("bm25")) Text("keyword: ${r.get("bm25")}", style = T_small)
                                }
                            })
                        }
                    }
                }
            }
        }
        pad("wipe") {
            Btn("Delete everything I added", Modifier.fillMaxWidth()) {
                Store.launch {
                    Api.post("/api/delete_everything", JSONObject()); Claims.clear(); Claims.phone = ""; Claims.address = ""
                    Api.name = ""; Store.name = ""; Store.toast("Deleted from this phone"); Store.changed(); tick++
                }
            }
        }
    }
}
