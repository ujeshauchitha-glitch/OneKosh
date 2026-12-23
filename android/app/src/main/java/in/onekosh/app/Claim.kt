package `in`.onekosh.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Claims, serial numbers and contact details are kept on the phone only. */
object Claims {
    private val prefs get() = Store.app.getSharedPreferences("onekosh_claims", Context.MODE_PRIVATE)
    private fun all() = JSONObject(Secure.dec(prefs.getString("claims", null)) ?: "{}")
    fun get(itemId: String): JSONObject = all().optJSONObject(itemId) ?: JSONObject()
    fun put(itemId: String, c: JSONObject) { val a = all().put(itemId, c); prefs.edit().putString("claims", Secure.enc(a.toString())).apply(); version++ }
    fun clear() { prefs.edit().clear().apply(); version++ }
    var version by mutableIntStateOf(0)
    var phone: String
        get() = Secure.dec(prefs.getString("phone", "")) ?: ""
        set(v) { prefs.edit().putString("phone", Secure.enc(v)).apply() }
    var address: String
        get() = Secure.dec(prefs.getString("address", "")) ?: ""
        set(v) { prefs.edit().putString("address", Secure.enc(v)).apply() }
    val STEPS = listOf("Claim pack ready", "Sent to seller or brand", "Complaint number received", "Technician visit or drop-off", "Resolved")
    fun step(itemId: String) = get(itemId).optInt("step", 0)
}

private val ORDER_NO = Regex("""(?i)(order\s*(?:id|no\.?|number|#)|invoice\s*(?:no\.?|number|#)|bill\s*(?:no\.?|number)|बिल\s*नं\.?|બિલ\s*નં\.?)\s*[:#\-]?\s*([A-Z0-9][A-Z0-9\-/]{3,})""")

/** The warranty claim: status, problem, the claim pack, where to go, and tracking. */
@Composable
fun ClaimScreen(nav: NavHostController, id: String) {
    val ctx = LocalContext.current
    val st = Store.state
    val item = st?.items?.find { it.id == id }
    val info = rememberReq<JSONObject>()
    val sources = rememberReq<List<Msg>>()
    LaunchedEffect(id) {
        info.run { JSONObject(Api.get("/api/claim_info")) }
        item?.let { i -> sources.run { i.sources.map { s -> parseMsg(JSONObject(Api.get("/api/message/$s?today=${Store.today}"))) } } }
    }
    val saved = remember(id, Claims.version) { Claims.get(id) }
    var problem by rememberSaveable { mutableStateOf(saved.optString("problem")) }
    var serial by rememberSaveable { mutableStateOf(saved.optString("serial").ifBlank { item?.serial ?: "" }) }
    var phone by rememberSaveable { mutableStateOf(Claims.phone) }
    var address by rememberSaveable { mutableStateOf(Claims.address) }
    var ticket by rememberSaveable { mutableStateOf(saved.optString("ticket")) }
    var counter by remember { mutableStateOf(false) }

    if (item == null) {
        ScreenList(name = "claim") {
            item("hero") { TabHero(R.drawable.hero_assets, tr("claim"), "Warranty claim", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
            pad("none") { Text("Item not found.", style = T_body) }
        }
        return
    }
    val today = LocalDate.parse(Store.today)
    val inWarranty = item.daysLeft >= 0
    val returnOpen = item.returnBy != null && !LocalDate.parse(item.returnBy).isBefore(today)
    val orderNo = sources.data?.firstNotNullOfOrNull { m -> ORDER_NO.find(m.text)?.groupValues?.get(2) }
    val proof = sources.data?.firstOrNull { it.source == "email" } ?: sources.data?.firstOrNull()
    val problems = info.data?.optJSONObject("problems")?.optJSONArray(item.category)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()
    val centres = info.data?.optJSONArray("centres")?.let { a -> List(a.length()) { a.getJSONObject(it) } }.orEmpty()
        .filter { c -> c.getJSONArray("cats").let { a -> (0 until a.length()).any { a.getString(it) == item.category } } &&
            c.getString("kind") == if (inWarranty) "authorised" else "multibrand" }

    fun save(extra: JSONObject.() -> Unit = {}) {
        Claims.phone = phone; Claims.address = address
        Claims.put(id, Claims.get(id).put("problem", problem).put("serial", serial).put("ticket", ticket).apply(extra))
    }
    val letter = claimText(item, problem, serial, orderNo, phone, address, proof, inWarranty)

    ScreenList(name = "claim") {
        item("hero") { TabHero(R.drawable.hero_assets, tr("claim"), "Warranty claim", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }

        // ---------------------------------------------------------- status
        pad("status") {
            val (bg, fg, title) = when {
                !inWarranty -> Triple(K.claimEnded.first, K.claimEnded.second, "Warranty ended on ${dLong(item.warrantyEnds)}")
                item.daysLeft <= 7 -> Triple(K.claimSoon.first, K.claimSoon.second, "Under warranty · only ${item.daysLeft} day${if (item.daysLeft == 1) "" else "s"} left")
                else -> Triple(K.claimOk.first, K.claimOk.second, "Under warranty until ${dLong(item.warrantyEnds)}")
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).border(1.5.dp, fg.copy(alpha = .5f), RoundedCornerShape(16.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.categoryName + " · " + item.name, style = T_kick.copy(color = fg))
                Text(title, style = T_title.copy(fontSize = 16.sp, color = fg))
                Text(if (item.warrantyTypical) "Warranty period is typical for this kind of product. Check the card that came in the box."
                     else "Warranty of ${item.warrantyMonths} months, ${if (item.sources.isEmpty()) "as you entered it" else "read from your invoice"}.", style = T_small)
                if (returnOpen) Text("You can still return it until ${dLong(item.returnBy)}. A return may be quicker than a repair.", style = T_small.copy(color = K.ink, fontWeight = FontWeight.SemiBold))
                if (!inWarranty) Text("You can still use the pack below to get a paid repair quote.", style = T_small)
            }
        }

        // ---------------------------------------------------------- 1. problem
        pad("p") {
            OCard {
                Text("1 · What's wrong?", style = T_kick)
                if (problems.isNotEmpty()) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        problems.forEach { p -> Chip(p, problem == p) { problem = p; save() } }
                    }
                }
                Field(problem, { problem = it }, "Or describe it in any language", minLines = 2)
                Text("Not sure? Try a quick fix first", Modifier.padding(top = 4.dp).press { nav.open("repair/${item.id}") }, style = T_small.copy(color = K.accent, fontWeight = FontWeight.SemiBold))
            }
        }

        // ---------------------------------------------------------- 2. details
        pad("d") {
            PCard {
                Text("2 · Details the seller asks for", style = T_kick)
                Text("Saved on this phone only.", style = T_small)
                Text("Serial number (on the sticker at the back or bottom)", style = T_small.copy(color = K.ink))
                Field(serial, { serial = it }, "Optional")
                Text("Your phone number", style = T_small.copy(color = K.ink))
                Field(phone, { phone = it }, "So they can call you back")
                Text("Address for a home visit", style = T_small.copy(color = K.ink))
                Field(address, { address = it }, "Optional", minLines = 2)
                Btn("Save details", small = true, ghost = true) { save(); Store.toast("Saved on this phone") }
            }
        }

        // ---------------------------------------------------------- 3. the pack
        pad("pack") {
            OCard {
                Text("3 · Your claim pack", style = T_kick)
                Text(letter, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(K.inset).padding(12.dp).animateContentSize(),
                    style = T_body.copy(fontSize = 13.5.sp, lineHeight = 19.sp))
                if (proof != null) Row2("Proof of purchase", "${proof.subject ?: TYPE_LABEL[proof.type]} · ${dLong(proof.ts)} · tap to view",
                    lead = { IconBubble("box", "gold", 36.dp) }) { Store.sheet = Sheet.Message(proof.id) }
                Spacer(Modifier.height(4.dp))
                Btn("Share with the seller or brand", Modifier.fillMaxWidth(), iconName = "arrow") {
                    save { if (optInt("step") < 1) put("step", 1) }
                    share(ctx, "Warranty claim: ${item.name}", letter)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn("Show at the counter", Modifier.weight(1f), ghost = true, small = true) { counter = true }
                    Btn("Copy", Modifier.weight(1f), ghost = true, small = true) { copy(ctx, letter) }
                }
            }
        }

        // ---------------------------------------------------------- 4. where
        pad("where") {
            PCard {
                Text("4 · Where to claim", style = T_kick)
                Row2(item.store, "Where you bought it · they can raise the claim for you", lead = { IconBubble("box", "green", 36.dp) })
                centres.forEach { c ->
                    Dashed0()
                    Row2(c.getString("name"), "${if (inWarranty) "Brand-authorised service" else "Multi-brand repair"} · ${c.getString("city")} · ${c.getString("phone")}",
                        lead = { IconBubble("wrench", "indigo", 36.dp) },
                        trail = { Btn("Call", small = true, gold = true) { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + c.getString("phone")))) } })
                }
                Text("Service centres shown are samples for the demo.", style = T_small)
            }
        }

        // ---------------------------------------------------------- 5. tracking
        pad("track") {
            val step = Claims.step(id)
            PCard {
                Text("5 · Track your claim", style = T_kick)
                Claims.STEPS.forEachIndexed { i, s ->
                    val done = i <= step
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).press { save { put("step", i) } }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(if (done) K.green else K.card).border(1.5.dp, if (done) K.green else K.line, CircleShape),
                            contentAlignment = Alignment.Center) { if (done) Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) else Text("${i + 1}", style = T_small) }
                        Text(s, style = if (i == step) T_title.copy(fontSize = 14.sp) else T_body.copy(color = if (done) K.ink else K.muted))
                    }
                }
                if (step >= 1) {
                    Text("Complaint or ticket number", style = T_small.copy(color = K.ink))
                    Field(ticket, { ticket = it }, "e.g. SR-2412-00981")
                    Btn("Save", small = true, ghost = true) { save { if (ticket.isNotBlank() && optInt("step") < 2) put("step", 2) }; Store.toast("Saved") }
                }
                Text("Tap a step to mark it.", style = T_small)
            }
        }
    }

    if (counter) CounterView(item, orderNo, serial, inWarranty, proof) { counter = false }
}

private fun claimText(i: Item, problem: String, serial: String, orderNo: String?, phone: String, address: String, proof: Msg?, inWarranty: Boolean): String {
    val name = Store.name.ifBlank { "[your name]" }
    return buildString {
        appendLine("Warranty claim: ${i.name}")
        appendLine()
        appendLine("Hello, I'd like to ${if (inWarranty) "claim warranty service" else "get a repair quote"} for my ${i.categoryName.lowercase()}.")
        appendLine()
        appendLine("• Product: ${i.name}")
        appendLine("• Bought on: ${dLong(i.bought)} from ${i.store}")
        i.price?.let { appendLine("• Price paid: ${inr(it)}") }
        orderNo?.let { appendLine("• Invoice / order no.: $it") }
        appendLine("• Serial no.: ${serial.ifBlank { "[from the sticker]" }}")
        appendLine("• Warranty: ${i.warrantyMonths} months, valid until ${dLong(i.warrantyEnds)}" + if (inWarranty) " (${i.daysLeft} days left)" else " (ended)")
        appendLine("• Problem: ${problem.ifBlank { "[describe the problem]" }}")
        if (proof != null) appendLine("• Proof of purchase: ${proof.subject ?: "invoice"} dated ${dLong(proof.ts)} (attached)")
        appendLine()
        appendLine(if (inWarranty) "Please register the complaint and arrange a technician visit, or tell me where to bring it." else "Please share the visit charge and an estimate.")
        appendLine()
        appendLine("Name: $name")
        appendLine("Phone: ${phone.ifBlank { "[your number]" }}")
        if (address.isNotBlank()) appendLine("Address: $address")
    }.trimEnd()
}

private fun share(ctx: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, subject); putExtra(Intent.EXTRA_TEXT, text) }
    ctx.startActivity(Intent.createChooser(send, "Send the claim pack"))
}

/** Large, plain proof screen to hold up at the shop counter: always dark text on white, whatever the theme. */
@Composable
private fun CounterView(i: Item, orderNo: String?, serial: String, inWarranty: Boolean, proof: Msg?, onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).systemBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (inWarranty) "UNDER WARRANTY" else "WARRANTY ENDED", Modifier.clip(RoundedCornerShape(10.dp))
                .background(if (inWarranty) LightPalette.green else Color(0xFF8E2A1E)).padding(horizontal = 14.dp, vertical = 8.dp),
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = 1.sp))
            Text(i.name, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = LightPalette.ink, lineHeight = 32.sp))
            listOf("Bought on" to dLong(i.bought), "From" to i.store, "Price" to inr(i.price), "Invoice / order no." to (orderNo ?: "—"),
                "Serial no." to serial.ifBlank { "—" }, "Warranty valid until" to dLong(i.warrantyEnds), "Owner" to Store.name.ifBlank { "—" })
                .forEach { (k, v) ->
                    Column { Text(k, style = TextStyle(fontSize = 14.sp, color = LightPalette.muted)); Text(v, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = LightPalette.ink)) }
                }
            proof?.let { Text("Proof: ${it.subject ?: "invoice"} · ${dLong(it.ts)}", style = TextStyle(fontSize = 14.5.sp, color = LightPalette.muted)) }
            Btn("Close", Modifier.fillMaxWidth()) { onClose() }
        }
    }
}
