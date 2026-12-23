package `in`.onekosh.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavHostController

// ------------------------------------------------------------------ scaffolding
@Composable
fun ScreenList(state: LazyListState = rememberLazyListState(), tab: String? = null, name: String = tab ?: "screen", content: LazyListScope.() -> Unit) {
    // tapping the bar's tab while already on this screen scrolls back to the top
    val seen = remember { Nav.reselect }
    LaunchedEffect(Nav.reselect) { if (tab != null && Nav.reselect != seen && Nav.reselectTab == tab) state.animateScrollToItem(0) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(Modifier.fillMaxSize().testTag("screen_$name"), state = state, contentPadding = PaddingValues(top = top, bottom = bottom + 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

fun LazyListScope.pad(key: String, content: @Composable () -> Unit) = item(key) {
    Box(Modifier.padding(PAD).animateItem()) { content() }
}

/** Draws from the in-memory state at once; shows a friendly error with the server address if it can't load. */
@Composable
fun WithState(content: @Composable (AppState) -> Unit) {
    LaunchedEffect(Unit) { Store.refresh() }
    val st = Store.state
    Crossfade(st != null, animationSpec = tween(220), label = "state") { ready ->
        if (ready && st != null) content(st) else if (Store.error != null) ServerError() else Loading()
    }
}

@Composable
fun Loading() = Box(Modifier.fillMaxSize().padding(top = 160.dp), contentAlignment = Alignment.TopCenter) {
    Text("Loading your kosh…", style = T_small)
}

@Composable
fun ServerError() {
    var addr by remember { mutableStateOf(Api.base) }
    Column(Modifier.fillMaxSize().padding(18.dp).padding(top = 30.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PCard(color = K.warn) {
            Text("Can't reach the OneKosh server", style = T_title)
            Text(Store.error ?: "", style = T_small)
        }
        PCard {
            Text("Server address (the laptop's Wi-Fi IPv4 from ipconfig)", style = T_kick)
            Field(addr, { addr = it }, "http://192.168.1.5:8000")
            Btn("Save and retry", Modifier.fillMaxWidth(), iconName = "payments") {
                if (!Api.validAddress(addr)) Store.toast("That doesn't look like a server address, e.g. http://192.168.1.5:8000")
                else { Api.base = addr; Store.error = null; Store.changed() }
            }
        }
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, placeholder: String, minLines: Int = 1, number: Boolean = false, onDone: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(value, onChange, Modifier.fillMaxWidth().clip(shape).background(K.card).border(1.5.dp, K.line, shape).padding(14.dp),
        textStyle = T_body.copy(fontSize = 14.sp), cursorBrush = SolidColor(K.ink), minLines = minLines, singleLine = minLines == 1,
        keyboardOptions = KeyboardOptions(imeAction = if (onDone != null) ImeAction.Search else ImeAction.Default, keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
        keyboardActions = KeyboardActions(onSearch = { onDone?.invoke() }),
        decorationBox = { inner -> Box { if (value.isEmpty()) Text(placeholder, style = T_body.copy(color = K.muted, fontSize = 14.sp)); inner() } })
}

// ------------------------------------------------------------------ shared rows
@Composable
fun QuestionCard(q: Question) {
    OCard {
        Text(if (q.kind == "item") "Please confirm: what did you buy?" else "Please confirm: does this repeat every month?", style = T_kick)
        Text(q.title, style = T_title)
        Text(q.body, style = T_small)
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.options.forEach { o ->
                Btn(o.label, small = true, ghost = o.v in setOf("none", "no", "other")) {
                    Store.answer(q.id, o.v, if (o.v in setOf("none", "no")) "Got it, ignored." else "Saved. OneKosh will track it.")
                }
            }
        }
    }
}

@Composable
fun AlertRow(a: Alert, nav: NavHostController) {
    val urgent = a.severity == "urgent"
    val bar = when (a.severity) { "urgent" -> K.red2; "info" -> K.green; else -> K.gold }
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(if (urgent) K.warn else K.card).border(1.dp, if (urgent) K.red2 else K.line, shape)
        .press {
            when (a.kind) {
                "item" -> nav.open(if (a.code == "W3") "claim/${a.ref}" else "item/${a.ref}"); "coupon" -> nav.open("coupons")
                "recurring", "trial", "service" -> nav.goTab("payments"); "msg" -> a.ref?.let { Store.sheet = Sheet.Message(it) }
            }
        }.height(IntrinsicSize.Min).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(bar))
        Column(Modifier.weight(1f)) {
            Text(a.title, style = T_title.copy(fontSize = 14.sp))
            Text(a.body, style = T_small)
        }
    }
}

@Composable
fun PayRow(r: Recurring, showKind: Boolean = true) {
    val nd = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(Store.today), java.time.LocalDate.parse(r.nextDate))
    Row2(r.merchant,
        (if (r.every == "year") "Yearly · " else "") + (if (nd == 0L) "today" else dShort(r.nextDate)) +
            (if (r.isBill) " · bill" else if (r.isEmi) " · EMI" else "") + (if (r.priceRise != null) " · price up" else ""),
        lead = { IconBubble(SERVICE_ICON[r.service] ?: "payments", r.merchant) },
        trail = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(inr(r.amount), style = T_title.copy(fontSize = 14.sp))
                if (showKind) Pill(if (r.kind == "confirmed") "Confirmed" else "Inferred", if (r.kind == "confirmed") "green" else "gold")
            }
        })
}

@Composable
fun MsgRow(m: Msg) {
    Row2(m.subject ?: m.merchant ?: (TYPE_LABEL[m.type] ?: m.type),
        "${TYPE_LABEL[m.type] ?: m.type} · ${m.source.uppercase()} · ${dShort(m.ts)}" + (m.amount?.let { " · " + inr(it) } ?: ""),
        lead = { IconBubble(if (m.source == "email") "box" else if (m.source == "notif") "phone" else "tag", "gold", 38.dp) },
        trail = { Pill(langOf(m.text)) }, onClick = { Store.sheet = Sheet.Message(m.id) })
}

// ------------------------------------------------------------------ Home
@Composable
fun HomeScreen(nav: NavHostController) {
    var q by rememberSaveable { mutableStateOf("") }
    fun search(text: String) { if (text.isNotBlank()) nav.open("search/" + android.net.Uri.encode(text.trim())) }
    ScreenList(tab = "home") {
        item("hero") {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val w = maxWidth; val h = w * (1599f / 1170f)
                Image(Art.painter(R.drawable.hero_home), "A family and a repair technician among household appliances, in folk-art style",
                    Modifier.fillMaxWidth().height(h), contentScale = ContentScale.FillWidth)
                // each painting leaves its own empty places for the title, the search bar and the date
                val dark = Theme.dark
                Column(Modifier.padding(start = w * .09f, top = h * (if (dark) .085f else .011f)).width(w * .82f).height(h * (if (dark) .19f else .135f)),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("OneKosh", style = TextStyle(fontFamily = Serif, fontSize = fixedSp(if (dark) 42f else 38f), color = K.heroTitle))
                    Text("✦ Buy · Track · Repair ✦", style = TextStyle(fontFamily = Serif, fontSize = fixedSp(if (dark) 15f else 14f), color = K.heroTag))
                }
                // the search bar: solid and raised so it reads as the main way in, sitting in the painting's frame
                Row(Modifier.padding(start = w * .1f, top = h * (if (dark) .885f else .855f)).width(w * .8f).height(56.dp)
                    .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = K.red, spotColor = K.red)
                    .clip(RoundedCornerShape(28.dp)).background(K.field).border(2.dp, K.searchLine, RoundedCornerShape(28.dp))
                    .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Ic("search", 22.dp, K.accent, 2.4f)
                    BasicTextField(q, { q = it }, Modifier.weight(1f).semantics { contentDescription = "Search OneKosh in any language" }, singleLine = true,
                        textStyle = T_body.copy(fontSize = 14.5.sp), cursorBrush = SolidColor(K.ink),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search(q) }),
                        decorationBox = { inner -> Box { if (q.isEmpty()) Text("Ask in any language…", style = T_body.copy(color = K.muted, fontSize = 14.5.sp), maxLines = 1); inner() } })
                    Box(Modifier.size(44.dp).clip(CircleShape).background(K.red).border(1.5.dp, K.gold, CircleShape).press { search(q) }
                        .semantics { contentDescription = "Search" }, contentAlignment = Alignment.Center) {
                        Ic("arrow", 20.dp, K.cream, 2.8f)
                    }
                }
                DateChip(Modifier.align(Alignment.TopEnd).padding(top = if (dark) 14.dp else h * .155f, end = w * .035f)) { Store.sheet = Sheet.Date }
            }
        }
        item("chips") {
            LazyRow(contentPadding = PAD, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Mere laptop ki warranty?", "அடுத்த மாத கட்டணங்கள்", "khana order coupon", "माझे बिल कधी आहे?", "મારું વીજળી બિલ")) { c -> Chip(c) { search(c) } }
            }
        }
        item("p2") { Text("Ask in any of 22 Indian languages · powered by Param 2", Modifier.fillMaxWidth().padding(PAD), style = T_small, textAlign = TextAlign.Center) }
        item("body") { WithState { st -> HomeBody(st, nav) } }
    }
}

@Composable
fun HomeBody(st: AppState, nav: NavHostController) {
    Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HomeHeader(st, nav)
        // 1. questions: one clear card, one button
        if (st.questions.isNotEmpty()) {
            OCard(onClick = { nav.open("review") }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(K.red), contentAlignment = Alignment.Center) {
                        Text("${st.questions.size}", style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = K.cream))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("${st.questions.size} question${if (st.questions.size > 1) "s" else ""} for you", style = T_title.copy(fontSize = 16.sp))
                        Text("One tap each. Helps OneKosh keep track for you.", style = T_small)
                    }
                }
                Btn("Answer now", Modifier.fillMaxWidth().padding(top = 6.dp)) { nav.open("review") }
            }
        }
        // 2. what do you want to do? big labelled buttons
        Ornament("What do you want to do?")
        val tasks = listOf(
            listOf("claims", "shield", "Claim a warranty", "Get help from the shop"),
            listOf("repairq/_", "wrench", "Fix a problem", "Simple steps to try"),
            listOf("assets", "box", "My things", "Bills and warranties"),
            listOf("payments", "payments", "Payments", "Bills, EMIs, subscriptions"),
            listOf("coupons", "gift", "Coupons", "Gift cards and offers"),
            listOf("automations", "gear", "Reminders", "Alerts and your rules"),
        )
        tasks.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (route, ic, label, sub) ->
                    OCard(Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {}, onClick = { if (route in TABS) nav.goTab(route) else nav.open(route) }) {
                        Ic(ic, 34.dp, K.accent, 1.7f)
                        Spacer(Modifier.height(4.dp))
                        Text(label, style = T_title.copy(fontSize = 15.sp), maxLines = 2)
                        Text(sub, style = T_small, maxLines = 2)
                    }
                }
            }
        }
        // 3. today: the most important few, in plain words
        if (st.alerts.isNotEmpty()) {
            Ornament("Today")
            st.alerts.take(3).forEach { key(it.code + it.title) { AlertRow(it, nav) } }
            if (st.alerts.size > 3) Btn("See all ${st.alerts.size} reminders", Modifier.fillMaxWidth(), ghost = true) { nav.open("automations") }
        }
        // 4. money going out this week
        OCard(onClick = { nav.goTab("payments") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Due this week", style = T_title.copy(fontSize = 16.sp), modifier = Modifier.weight(1f))
                Text(inr(st.thisWeekTotal), style = T_title.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold))
            }
            if (st.thisWeek.isEmpty()) Text("Nothing due in the next 7 days.", style = T_small)
            st.thisWeek.forEach { key(it.id) { Box(Modifier.offset(x = (-14).dp)) { PayRow(it, showKind = false) } } }
        }
        KolamDivider()
        Text("Only masked text reaches Param 2. Nothing is shared without your consent.", Modifier.fillMaxWidth(), style = T_small, textAlign = TextAlign.Center)
    }
}

// ------------------------------------------------------------------ Assets
@Composable
fun AssetsScreen(nav: NavHostController) {
    var filter by rememberSaveable { mutableStateOf("all") }
    ScreenList(tab = "assets") {
        item("hero") { TabHero(R.drawable.hero_assets, tr("my_things"), "My things") { Store.sheet = Sheet.Date } }
        item("body") {
            WithState { st ->
                val items = st.items.filter {
                    when (filter) { "soon" -> it.daysLeft in 0..30; "active" -> it.daysLeft > 30; "expired" -> it.daysLeft < 0; else -> true }
                }
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.padding(PAD)) {
                        val total = st.items.sumOf { it.price ?: 0.0 }
                        Stat3("${st.items.size}" to "things found", "${st.items.count { it.daysLeft >= 0 }}" to "in warranty",
                            (if (total >= 100000) "₹%.1fL".format(total / 100000) else inr(total)) to "tracked value")
                    }
                    LazyRow(contentPadding = PAD, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val f = listOf("all" to "All ${st.items.size}", "soon" to "Ending soon ${st.items.count { it.daysLeft in 0..30 }}",
                            "active" to "Active ${st.items.count { it.daysLeft > 30 }}", "expired" to "Expired ${st.items.count { it.daysLeft < 0 }}")
                        items(f) { (k, l) -> Chip(l, filter == k) { filter = k } }
                    }
                    Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        st.questions.filter { it.kind == "item" }.forEach { key(it.id) { QuestionCard(it) } }
                        items.forEach { key(it.id) { ItemCard(it) { nav.open("item/${it.id}") } } }
                        if (items.isEmpty()) Text("Nothing here.", style = T_small)
                        Btn("Add something by hand", Modifier.fillMaxWidth(), ghost = true, iconName = "plus") { nav.goTab("add") }
                    }
                }
            }
        }
    }
}

@Composable
fun ItemCard(it: Item, onClick: () -> Unit) {
    PCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBubble(CAT_ICON[it.category] ?: "box", it.category, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(androidx.compose.ui.text.buildAnnotatedString {
                    withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold, color = K.ink, fontSize = 15.sp)) { append(it.categoryName) }
                    withStyle(androidx.compose.ui.text.SpanStyle(color = K.muted, fontSize = 12.5.sp)) { append(I18n.cat(it.category, it.categoryHi).let { c -> if (c.isBlank()) "" else "  $c" }) }
                }, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(it.name + (it.price?.let { p -> " · " + inr(p) } ?: ""), style = T_small, maxLines = 1)
            }
            DaysPill(it.daysLeft)
        }
        if (it.daysLeft in 0..30) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).background(K.soon)
                .border(1.dp, K.soonLine, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${it.daysLeft}", style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (it.daysLeft <= 7) K.soonUrgent else K.soonText))
                Text("days left to claim · claim pack ready", style = T_body.copy(fontSize = 13.sp))
            }
        }
        if (it.returnBy != null && it.returnBy >= Store.today) Box(Modifier.padding(top = 4.dp)) { Pill("Return by ${dShort(it.returnBy)}", "red") }
        val claimStep = remember(Claims.version) { Claims.step(it.id) }
        if (claimStep > 0) Box(Modifier.padding(top = 4.dp)) { Pill("Claim: ${Claims.STEPS[claimStep]}", "indigo") }
        Spacer(Modifier.height(4.dp)); Dashed0()
        Row { Text("Bought ${dLong(it.bought)} · ${it.store}", style = T_small, modifier = Modifier.weight(1f), maxLines = 1)
            Text(when { it.sources.isEmpty() -> "Added by you"; it.warrantyTypical -> "typical warranty"; else -> "${it.sources.size} source${if (it.sources.size > 1) "s" else ""}" }, style = T_small) }
    }
}

@Composable
fun Dashed0() = Box(Modifier.fillMaxWidth().height(1.dp).background(K.line.copy(alpha = .6f)))

// ------------------------------------------------------------------ Item
@Composable
fun ItemScreen(nav: NavHostController, id: String) {
    ScreenList(name = "item") {
        item("hero") { TabHero(R.drawable.hero_assets, tr("my_things"), "My things", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
        item("body") {
            WithState { st ->
                val it = st.items.find { x -> x.id == id }
                if (it == null) { Text("Item not found.", Modifier.padding(PAD)); return@WithState }
                var consents by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
                LaunchedEffect(id, st) { Store.launch { val a = org.json.JSONArray(Api.get("/api/consents")); consents = List(a.length()) { i -> a.getJSONObject(i) } } }
                val given = consents.firstOrNull { c -> c.getString("item_id") == id && c.isNull("withdrawn_at") }
                Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(it.categoryName + I18n.cat(it.category, it.categoryHi).let { c -> if (c.isBlank()) "" else " · $c" }, style = T_kick); Text(it.name, style = T_title.copy(fontSize = 16.sp)) }
                            DaysPill(it.daysLeft)
                        }
                        Text("Bought ${dLong(it.bought)} at ${it.store}" + (it.price?.let { p -> " for " + inr(p) } ?: ""), style = T_small)
                        Text("Warranty: ${it.warrantyMonths} months, until ${dLong(it.warrantyEnds)}", style = T_body, modifier = Modifier.padding(top = 6.dp))
                        Pill(when { it.warrantyTypical -> "typical, check your card"; it.sources.isEmpty() -> "as you entered"; else -> "from your invoice" }, if (it.warrantyTypical) "gold" else "green")
                        it.returnBy?.let { r -> Text("Return window: until ${dLong(r)}", style = T_body) }
                        it.care.forEach { c -> Text("🔧 ${c.task} · next ${dShort(c.nextDue)}", style = T_small) }
                    }
                    val claimStep = remember(Claims.version) { Claims.step(it.id) }
                    Btn(if (it.daysLeft >= 0) "Claim warranty" else "Get a repair quote", Modifier.fillMaxWidth(), iconName = "shield") { nav.open("claim/${it.id}") }
                    if (claimStep > 0) Pill("Claim: ${Claims.STEPS[claimStep]}", "indigo")
                    Btn("Fix a problem", Modifier.fillMaxWidth(), ghost = true, iconName = "wrench") { nav.open("repair/${it.id}") }
                    PCard {
                        Text("Claim pack", style = T_kick)
                        Text("Everything you need for a warranty claim, found automatically:", style = T_small)
                        it.sources.forEach { s -> Btn("Source message $s", small = true, ghost = true) { Store.sheet = Sheet.Message(s) } }
                        Text(if (it.serial.isNotBlank()) "Serial number: ${it.serial}" else "Serial number: add from the sticker", style = T_small)
                    }
                    PCard {
                        Text("Register with the brand", style = T_kick)
                        if (given != null) {
                            Text("Shared with ${given.getString("party")}: ${given.getJSONArray("fields").join(", ").replace("\"", "")}", style = T_small)
                            Btn("Withdraw", small = true, ghost = true) {
                                Store.launch { Api.post("/api/consents/${given.getInt("id")}/withdraw", org.json.JSONObject()); Store.toast("Consent withdrawn"); Store.changed() }
                            }
                        } else {
                            Text("Share this purchase with ${it.brand ?: "the manufacturer"} so the warranty is on their records. You choose what goes.", style = T_small)
                            Btn("Review and share", small = true, ghost = true) { Store.sheet = Sheet.Consent(it.id, it.brand ?: it.store) }
                        }
                    }
                    PCard {
                        Text("Why OneKosh thinks this", style = T_kick)
                        Text(if (it.sources.isEmpty()) "You added this yourself. The warranty end date is plain arithmetic from the purchase date and warranty length you entered."
                             else "Param 2 matched the item text to ${it.categoryName} with similarity ${"%.2f".format(it.confidence)}. Dates come from the source lines; the end date is plain arithmetic.", style = T_small)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Payments (+ coupons)
@Composable
fun PaymentsScreen(nav: NavHostController, scrollToCoupons: Boolean) {
    val list = rememberLazyListState()
    LaunchedEffect(scrollToCoupons, Store.state != null) {
        if (scrollToCoupons && Store.state != null) { kotlinx.coroutines.delay(250); list.animateScrollToItem(2) }
    }
    ScreenList(list, tab = if (scrollToCoupons) null else "payments", name = if (scrollToCoupons) "coupons" else "payments") {
        item("hero") { TabHero(R.drawable.hero_payments, tr("payments"), "Payments", onBack = if (scrollToCoupons) ({ nav.popBackStack() }) else null) { Store.sheet = Sheet.Date } }
        item("body") { WithState { st -> PaymentsBody(st, nav) } }
        item("coupons") { Store.state?.let { st -> CouponsBlock(st) } }
    }
}

@Composable
fun PaymentsBody(st: AppState, nav: NavHostController) {
    Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Every month", style = T_small)
                    Text(inr(st.monthly), style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = K.ink))
                    Text("across ${st.recurring.size} recurring payments · ${inr(st.yearly)} a year", style = T_small)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("${inr(st.thisWeekTotal)} this week", "red")
                    val n = st.questions.count { it.kind == "recurring" }
                    if (n > 0) Pill("$n new found", "gold")
                }
            }
        }
        st.questions.filter { it.kind == "recurring" }.forEach { key(it.id) { QuestionCard(it) } }
        st.alerts.filter { it.code in setOf("S3", "S4", "S5", "S6", "S7") }.forEach { key(it.code + it.title) { AlertRow(it, nav) } }
        // where it goes
        val group = { r: Recurring -> when { r.isEmi -> "Loans and EMIs"; r.service == "insurance" -> "Insurance"
            r.isBill || r.service in setOf("electricity", "gas", "internet", "mobile") -> "Utilities"; else -> "Subscriptions" } }
        val colors = mapOf("Loans and EMIs" to K.chartLoans, "Utilities" to K.chartUtilities, "Insurance" to K.chartInsurance, "Subscriptions" to K.chartSubs)
        val sums = st.recurring.groupBy(group).mapValues { (_, v) -> v.sumOf { it.monthly } }
        PCard {
            Text("Where it goes", style = T_h2)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(12.dp).clip(RoundedCornerShape(6.dp)), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                colors.keys.filter { (sums[it] ?: 0.0) > 0 }.forEach { k -> Box(Modifier.weight((sums[k]!! / st.monthly).toFloat().coerceAtLeast(.02f)).fillMaxHeight().background(colors[k]!!)) }
            }
            colors.keys.filter { (sums[it] ?: 0.0) > 0 }.forEach { k ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(colors[k]!!)); Spacer(Modifier.width(8.dp))
                    Text(k, style = T_body, modifier = Modifier.weight(1f))
                    Text("${Math.round(sums[k]!! / st.monthly * 100)}%  ", style = T_small)
                    Text(inr(sums[k]), style = T_title.copy(fontSize = 14.sp))
                }
            }
        }
        KolamDivider()
        Text("Coming up", style = T_h2)
        ListBox { st.recurring.forEachIndexed { i, r -> if (i > 0) Dashed(); key(r.id) { PayRow(r) } } }
        val trials = st.trials.filter { it.daysLeft >= 0 }
        if (trials.isNotEmpty()) {
            Text("Free trials", style = T_h2)
            ListBox { trials.forEach { t -> Row2(t.merchant, "Trial ends ${dShort(t.ends)} · then ${inr(t.amount)}/month", lead = { IconBubble("music", "red") }, trail = { Pill("${t.daysLeft} days", "red") }) } }
        }
        st.emis.forEach { e ->
            PCard {
                Text("EMI · ${e.lender}", style = T_kick); Text(e.name, style = T_title)
                Spacer(Modifier.height(6.dp))
                Stat3(inr(e.emi) to "next ${dShort(e.nextDate)}", "${e.paid}/${e.tenure}" to "EMIs paid", inr(e.interestLeft) to "interest left")
                Text("Interest paid so far ${inr(e.interestPaid)} at ${e.rate}% on ${inr(e.principal)}.", style = T_small)
            }
        }
        st.noCost.forEach { n ->
            PCard(color = K.indigo) {
                Text("\"No-cost\" EMI check", style = T_kick.copy(color = K.sun))
                Text("Your phone's no-cost EMI costs ${inr(n.extra)} more", style = T_title.copy(color = K.cream))
                Text("${n.months} × ${inr(n.instalment)} + ${inr(n.fee)} fee = ${inr(n.months * n.instalment + n.fee)}, for a ${inr(n.price)} price (${n.pct}% extra).",
                    style = T_small.copy(color = K.cream.copy(alpha = .85f)))
            }
        }
        Btn("Reminders and your own rules", Modifier.fillMaxWidth(), ghost = true, iconName = "gear") { nav.open("automations") }
    }
}

@Composable
fun CouponsBlock(st: AppState) {
    val active = st.coupons.filter { it.status == "active" }
    val old = st.coupons.filter { it.status != "active" }
    var showOld by remember { mutableStateOf(false) }
    Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Ornament("Coupons & gift cards")
        OCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(inr(st.couponValue), style = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, color = K.ink))
                    Text("in ${st.couponCount} gift cards and coupons, found in your messages", style = T_small)
                }
                Ic("gift", 34.dp, K.accent, 1.5f)
            }
        }
        ListBox { active.forEachIndexed { i, c -> if (i > 0) Dashed(); key(c.id) { CouponRow(c) } } }
        if (old.isNotEmpty()) {
            Btn(if (showOld) "Hide expired and used" else "Expired or used (${old.size})", ghost = true, small = true) { showOld = !showOld }
            AnimatedVisibility(showOld, enter = fadeIn()) { ListBox { old.forEach { c -> CouponRow(c) } } }
        }
        Text("OneKosh only keeps track. It can't pay, cancel or change anything. Codes are stored encrypted; Param 2 only sees [CODE].", style = T_small)
    }
}

@Composable
fun CouponRow(c: Coupon) {
    val gift = c.kind == "gift_card"
    Row2("${inr(c.balance)} ${c.merchant}",
        c.kind.replace("_", " ") + (if (c.balance != c.value) " · was ${inr(c.value)}" else "") + (c.minOrder?.let { " · min ${inr(it)}" } ?: "") +
            " · " + (if (c.status == "active") "till ${dShort(c.validTill)}" else c.status),
        lead = { IconBubble(if (gift) "gift" else "tag", if (gift) "gold" else "green") },
        trail = {
            if (c.status == "active") Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if ((c.daysLeft ?: 99) <= 7) Pill("${c.daysLeft}d", "red")
                if (c.hasCode) Btn("Code", small = true, gold = true) { Store.sheet = Sheet.Code(c.id) }
                Btn("Used", small = true, ghost = true) { Store.answer("coupon:" + c.id.drop(1), "used", "Marked as used") }
            } else Pill(c.status)
        })
}


@Composable
fun HomeHeader(st: AppState, nav: NavHostController) {
    val hour = java.time.LocalTime.now().hour
    val (gKey, gEn) = when { hour < 12 -> "greet_morning" to "Good morning"; hour < 17 -> "greet_afternoon" to "Good afternoon"; else -> "greet_evening" to "Good evening" }
    val hello = tr(gKey).let { if (it.isBlank()) gEn else "$it · $gEn" }
    val name = Store.name
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(hello, style = T_kick.copy(color = K.gold2, lineHeight = 18.sp))
                Text(if (name.isBlank()) "Your kosh" else name, style = TextStyle(fontFamily = Serif, fontSize = 24.sp, color = K.ink, lineHeight = 28.sp), maxLines = 1)
            }
            Box(Modifier.size(46.dp).clip(CircleShape).background(K.card).border(1.5.dp, K.line, CircleShape)
                .press { Store.sheet = Sheet.Help }.semantics { contentDescription = "How to use OneKosh" }, contentAlignment = Alignment.Center) {
                Text("?", style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = K.accent))
            }
            // profile: your name, privacy and settings
            Box(Modifier.size(46.dp).clip(CircleShape).background(K.red).border(2.dp, K.gold, CircleShape)
                .press { Store.sheet = Sheet.Profile }.semantics { contentDescription = "Profile and settings" }, contentAlignment = Alignment.Center) {
                if (name.isBlank()) Ic("lock", 20.dp, K.cream) else Text(name.trim().take(1).uppercase(), style = TextStyle(fontFamily = Serif, fontSize = 19.sp, color = K.cream))
            }
        }
        if (name.isBlank()) Text("Tell us your name", Modifier.press { Store.sheet = Sheet.Profile }, style = T_small.copy(color = K.accent, fontWeight = FontWeight.SemiBold))
        // the three numbers that matter, each a way in
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("${st.itemCount}", "things tracked", "assets"), Triple(inr(st.monthly), "every month", "payments"),
                Triple(inr(st.couponValue), "in coupons", "coupons")).forEach { (big, small, go) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(K.card).border(1.dp, K.line, RoundedCornerShape(14.dp))
                    .press { if (go in TABS) nav.goTab(go) else nav.open(go) }.padding(vertical = 10.dp, horizontal = 8.dp)) {
                    Text(big, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.ink), maxLines = 1)
                    Text(small, style = T_small, maxLines = 1)
                }
            }
        }
        Text("${st.kept} messages read for you · nothing typed", style = T_small)
    }
}


// ------------------------------------------------------------------ Review: every question in one place
@Composable
fun ReviewScreen(nav: NavHostController) {
    ScreenList(name = "review") {
        item("hero") { TabHero(R.drawable.hero_add, tr("review"), "Review", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
        item("body") {
            WithState { st ->
                Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("OneKosh asks only when it isn't sure. One tap each.", style = T_small)
                    val items = st.questions.filter { it.kind == "item" }
                    val rec = st.questions.filter { it.kind != "item" }
                    if (st.questions.isEmpty()) OCard { Text("All caught up", style = T_title); Text("Nothing needs your OK right now.", style = T_small) }
                    if (items.isNotEmpty()) { Text("What did you buy?", style = T_h2); items.forEach { key(it.id) { QuestionCard(it) } } }
                    if (rec.isNotEmpty()) { Text("Does this repeat?", style = T_h2); rec.forEach { key(it.id) { QuestionCard(it) } } }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Claims: in progress, and start a new one
@Composable
fun ClaimsScreen(nav: NavHostController) {
    ScreenList(name = "claims") {
        item("hero") { TabHero(R.drawable.hero_assets, tr("claims"), "Claims", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
        item("body") {
            WithState { st ->
                val v = Claims.version
                val active = remember(st, v) { st.items.filter { Claims.step(it.id) in 1 until Claims.STEPS.lastIndex } }
                val done = remember(st, v) { st.items.filter { Claims.step(it.id) == Claims.STEPS.lastIndex } }
                val inW = st.items.filter { it.daysLeft >= 0 && it !in active }.sortedBy { it.daysLeft }
                val outW = st.items.filter { it.daysLeft < 0 && it !in active }
                Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (active.isNotEmpty()) {
                        Text("In progress", style = T_h2)
                        ListBox { active.forEachIndexed { i, it -> if (i > 0) Dashed()
                            Row2(it.categoryName + " · " + it.name, Claims.STEPS[Claims.step(it.id)], lead = { IconBubble(CAT_ICON[it.category] ?: "box", it.category) },
                                trail = { Ic("chev", 18.dp, K.muted) }) { nav.open("claim/${it.id}") } } }
                    }
                    Text("Start a claim", style = T_h2)
                    Text("Under warranty, ending soonest first.", style = T_small)
                    ListBox { inW.forEachIndexed { i, it -> if (i > 0) Dashed()
                        Row2(it.categoryName, it.name, lead = { IconBubble(CAT_ICON[it.category] ?: "box", it.category) }, trail = { DaysPill(it.daysLeft) }) { nav.open("claim/${it.id}") } } }
                    if (outW.isNotEmpty()) {
                        Text("Warranty ended", style = T_h2)
                        Text("You can still get a repair quote.", style = T_small)
                        ListBox { outW.forEachIndexed { i, it -> if (i > 0) Dashed()
                            Row2(it.categoryName, it.name, lead = { IconBubble(CAT_ICON[it.category] ?: "box", it.category) }, trail = { Pill("Expired") }) { nav.open("claim/${it.id}") } } }
                    }
                    if (done.isNotEmpty()) { Text("Resolved", style = T_h2); ListBox { done.forEach { Row2(it.categoryName, it.name, trail = { Pill("Resolved", "green") }) { nav.open("claim/${it.id}") } } } }
                }
            }
        }
    }
}
