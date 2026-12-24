package `in`.onekosh.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

val TABS = listOf("home", "assets", "add", "payments", "vault")

class MainActivity : androidx.fragment.app.FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        paintSystemBars()
        setContent { OneKoshTheme { App() } }
    }

    override fun onStart() { super.onStart(); Lock.onShown() }
    override fun onStop() { super.onStop(); Lock.onHidden() }
}

/** Clock, battery and navigation icons that stay readable on the current theme, and a matching colour behind the app. */
private fun ComponentActivity.paintSystemBars() {
    val paper = K.paper.toArgb()
    enableEdgeToEdge(statusBarStyle = if (Theme.dark) SystemBarStyle.dark(paper) else SystemBarStyle.light(paper, paper),
        navigationBarStyle = SystemBarStyle.dark(K.bar.toArgb()))
    window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(paper))
}

@Composable
fun App() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val ease = FastOutSlowInEasing
    fun isTab(r: String?) = r?.substringBefore("/") in TABS && r?.contains("{") != true

    val activity = LocalContext.current as androidx.fragment.app.FragmentActivity
    // block screenshots and hide the app in Recents when asked, and always while a coupon code is on screen
    val secure = Lock.hideScreens || Store.sheet is Sheet.Code
    LaunchedEffect(secure) {
        if (secure) activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        else activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }
    LaunchedEffect(Theme.dark) { activity.paintSystemBars() }
    val base = androidx.compose.ui.platform.LocalDensity.current
    CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density, base.fontScale.coerceIn(0.85f, 1.1f) * Store.textScale)) {
    Box(Modifier.fillMaxSize().background(K.paper).semantics { testTagsAsResourceId = true }) {
        NavHost(
            nav, startDestination = "home",
            modifier = Modifier.fillMaxSize(),
            // Tabs cross-fade with a hint of scale; detail screens slide in over the list and back out.
            enterTransition = {
                if (isTab(initialState.destination.route) && isTab(targetState.destination.route))
                    fadeIn(tween(240, 70)) + scaleIn(tween(240, 70, ease), initialScale = .985f)
                else slideInHorizontally(tween(320, easing = ease)) { it } + fadeIn(tween(200))
            },
            exitTransition = {
                if (isTab(initialState.destination.route) && isTab(targetState.destination.route)) fadeOut(tween(110))
                else slideOutHorizontally(tween(320, easing = ease)) { -it / 4 } + fadeOut(tween(260))
            },
            popEnterTransition = {
                if (isTab(initialState.destination.route) && isTab(targetState.destination.route)) fadeIn(tween(240, 70))
                else slideInHorizontally(tween(320, easing = ease)) { -it / 4 } + fadeIn(tween(260))
            },
            popExitTransition = {
                if (isTab(initialState.destination.route) && isTab(targetState.destination.route)) fadeOut(tween(110))
                else slideOutHorizontally(tween(300, easing = ease)) { it } + fadeOut(tween(220))
            },
        ) {
            composable("home") { HomeScreen(nav) }
            composable("assets") { AssetsScreen(nav) }
            composable("item/{id}") { ItemScreen(nav, it.arguments?.getString("id") ?: "") }
            composable("claim/{id}") { ClaimScreen(nav, it.arguments?.getString("id") ?: "") }
            composable("payments") { PaymentsScreen(nav, scrollToCoupons = false) }
            composable("coupons") { PaymentsScreen(nav, scrollToCoupons = true) }
            composable("vault") { VaultScreen(nav) }
            composable("search/{q}") { SearchScreen(nav, (it.arguments?.getString("q") ?: "").let { q -> if (q == "_") "" else q }) }
            composable("review") { ReviewScreen(nav) }
            composable("claims") { ClaimsScreen(nav) }
            composable("repair/{id}") { RepairScreen(nav, it.arguments?.getString("id") ?: "", "") }
            composable("repairq/{p}") { RepairScreen(nav, "", (it.arguments?.getString("p") ?: "").let { p -> if (p == "_") "" else p }) }
            composable("automations") { AutomationsScreen(nav) }
            composable("add") { AddScreen(nav) }
            composable("additem/{cat}/{name}") { AddItemScreen(nav, it.arguments?.getString("cat") ?: "", (it.arguments?.getString("name") ?: "").let { n -> if (n == "_") "" else n }) }
            composable("scan") { ScanScreen(nav) }
            composable("addscan/{cat}") { AddItemScreen(nav, it.arguments?.getString("cat") ?: "", "", Scan.bill) }
            composable("privacy") { PrivacyScreen(nav) }
        }
        // content scrolls under the status bar; this soft paper fade keeps the clock and icons readable
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Box(Modifier.fillMaxWidth().height(top + 18.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(
            0f to K.paper, (top / (top + 18.dp)) * .85f to K.paper.copy(alpha = .96f), 1f to K.paper.copy(alpha = 0f))))
        LaunchedEffect(Unit) {
            if (Api.name.isBlank() && !Api.askedName) { kotlinx.coroutines.delay(700); Store.sheet = Sheet.Profile }
        }
        LaunchedEffect(Store.navTo) { Store.navTo?.let { Store.navTo = null; nav.open(it) } }
        // the bar follows the tab whose screen is under you; system Back to a tab's main screen updates it
        LaunchedEffect(route) { if (route in TABS) Nav.active = route!! }
        BottomBar(Nav.active, Modifier.align(Alignment.BottomCenter)) { nav.goTab(it) }
        Sheets()
        if (Lock.locked) LockScreen(activity)
    }
    }
}

// ------------------------------------------------------------------ painted bottom bar
@Composable
fun BottomBar(active: String, modifier: Modifier, go: (String) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val w = maxWidth
        val artH = w * (200f / 1170f)          // the painted strip: lotus vines + gold medallion
        val bandTop = artH * .64f              // where the plain maroon starts
        val rowTop = bandTop + 4.dp
        val rowH = 54.dp
        Box(Modifier.padding(top = bandTop).fillMaxWidth().background(K.bar).navigationBarsPadding().height(rowTop - bandTop + rowH + 8.dp))
        Image(Art.painter(R.drawable.nav_bar), null, Modifier.fillMaxWidth().height(if (Theme.dark) w * (228f / 1170f) else artH), contentScale = ContentScale.FillBounds)
        // one row, one baseline: every tab is an icon over a label; Add's icon is the medallion above
        Row(Modifier.padding(top = rowTop).fillMaxWidth().height(rowH), verticalAlignment = Alignment.CenterVertically) {
            listOf("home" to "Home", "assets" to "My things", "add" to "Add", "payments" to "Payments", "vault" to "Documents").forEach { (k, label) ->
                val on = active == k
                val c by animateColorAsState(if (on) K.navOn else K.navText, tween(180), label = "tab")
                Column(Modifier.weight(1f).fillMaxHeight().softPress { go(k) }
                    .semantics(mergeDescendants = true) { role = Role.Tab; selected = on; contentDescription = if (on) "$label, selected" else label },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (k == "add") Spacer(Modifier.height(26.dp)) else Ic(k, 26.dp, c, if (on) 2.1f else 1.8f)
                    Spacer(Modifier.height(3.dp))
                    Text(label, style = TextStyle(fontSize = fixedSp(13f), fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = c), maxLines = 1)
                }
            }
        }
        // the + sits inside the painted gold medallion and glows on Add
        val glow by animateFloatAsState(if (active == "add") 1f else 0f, tween(250), label = "glow")
        Box(Modifier.align(Alignment.TopCenter).padding(top = artH * .55f - 23.dp).size(46.dp)
            .shadow((12 * glow).dp, CircleShape, ambientColor = K.gold, spotColor = K.gold)
            .clip(CircleShape).border((2 * glow).dp, K.navOn.copy(alpha = glow), CircleShape).softPress { go("add") },
            contentAlignment = Alignment.Center) { Ic("plus", 26.dp, Color(0xFFFBEACB), 2.6f) }
    }
}

fun copy(ctx: Context, text: String, sensitive: Boolean = false) {
    Secure.copy(ctx, text, sensitive)
    Store.toast(if (sensitive) "Copied. It will be cleared from the clipboard in a minute." else "Copied")
}

// ------------------------------------------------------------------ sheets
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheets() {
    val sheet = Store.sheet ?: return
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { Store.sheet = null }, sheetState = state, containerColor = K.paper,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (sheet) {
                is Sheet.Message -> MessageSheet(sheet.id)
                is Sheet.Code -> CodeSheet(sheet.couponId)
                is Sheet.Consent -> ConsentSheet(sheet.itemId, sheet.party)
                Sheet.Date -> DateSheet()
                Sheet.Profile -> ProfileSheet()
                Sheet.Help -> HelpSheet()
            }
        }
    }
}

@Composable
fun MessageSheet(id: String) {
    var m by remember { mutableStateOf<Msg?>(null) }
    LaunchedEffect(id) { Store.launch { m = parseMsg(JSONObject(Api.get("/api/message/$id?today=${Store.today}"))) } }
    val msg = m ?: return Text("Loading…", style = T_small)
    Text("${TYPE_LABEL[msg.type] ?: msg.type} · ${msg.source.uppercase()} · ${msg.sender.substringBefore("<").trim()} · ${dLong(msg.ts)}", style = T_kick)
    msg.subject?.let { Text(it, style = T_title.copy(fontSize = 16.sp)) }
    SelectionContainer {
        Text(msg.text, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(K.card).border(1.dp, K.line, RoundedCornerShape(12.dp)).padding(12.dp), style = T_body.copy(lineHeight = 21.sp))
    }
    Text("Shown as Param 2 saw it: masked. Message type ${msg.type}, similarity ${"%.2f".format(msg.typeScore)}.", style = T_small)
    Btn("Close", Modifier.fillMaxWidth()) { Store.sheet = null }
}

@Composable
fun CodeSheet(id: String) {
    val ctx = LocalContext.current
    var code by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(id) { Store.launch { code = JSONObject(Api.get("/api/coupon/$id/code")).getString("code") } }
    Text("Your code", style = T_kick)
    Text(code ?: "…", style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = K.ink, letterSpacing = 1.sp))
    Text("Stored encrypted. Param 2 only ever saw [CODE].", style = T_small)
    Btn("Copy", Modifier.fillMaxWidth(), enabled = code != null) { code?.let { copy(ctx, it, sensitive = true) } }
    Btn("Close", Modifier.fillMaxWidth(), ghost = true) { Store.sheet = null }
}

@Composable
fun ConsentSheet(itemId: String, party: String) {
    val fields = remember { mutableStateMapOf("Name" to true, "Phone number" to true, "Invoice" to true, "Address" to false, "Email" to false) }
    Text("Share with $party to register the warranty", style = T_title.copy(fontSize = 16.sp))
    Text("Purpose: register this purchase in $party's warranty system. Nothing else. You can withdraw any time.", style = T_small)
    fields.keys.toList().forEach { f ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(fields[f] == true, { if (f != "Invoice") fields[f] = it }, enabled = f != "Invoice",
                colors = CheckboxDefaults.colors(checkedColor = K.red))
            Text(f + when (f) { "Invoice" -> " (required)"; "Address", "Email" -> " (optional)"; else -> "" }, style = T_body)
        }
    }
    Btn("I agree, share these", Modifier.fillMaxWidth()) {
        Store.launch {
            Api.post("/api/consents", JSONObject().put("item_id", itemId).put("party", party)
                .put("fields", JSONArray(fields.filter { it.value }.keys.toList())).put("purpose", "Warranty registration"))
            Store.sheet = null; Store.toast("Shared. You can withdraw any time."); Store.changed()
        }
    }
    Btn("Not now", Modifier.fillMaxWidth(), ghost = true) { Store.sheet = null }
}

@Composable
fun DateSheet() {
    val start = LocalDate.of(2026, 12, 10)
    var days by remember { mutableFloatStateOf(ChronoUnit.DAYS.between(start, LocalDate.parse(Store.today)).toFloat()) }
    val d = start.plusDays(days.toLong())
    Text("Demo date", style = T_kick)
    Text(dLong(d.toString()), style = T_h2.copy(fontSize = 22.sp))
    Slider(days, { days = Math.round(it).toFloat() }, valueRange = 0f..52f, steps = 51,
        colors = SliderDefaults.colors(thumbColor = K.accent, activeTrackColor = K.accent, inactiveTrackColor = K.line))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("10 Dec 2026", style = T_small); Text("31 Jan 2027", style = T_small) }
    Text("Move \"today\" and watch automations fire: return windows, trials, price rises, failed autopays, renewals.", style = T_small)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Btn("Back to 17 Dec", Modifier.weight(1f), ghost = true) { Store.setDay("2026-12-17"); Store.sheet = null }
        Btn("Apply", Modifier.weight(1f)) { Store.setDay(d.toString()); Store.sheet = null }
    }
}


@Composable
fun ProfileSheet() {
    var n by remember { mutableStateOf(Store.name) }
    Text("What should we call you?", style = T_h2.copy(fontSize = 21.sp))
    Text("Your name stays on this phone. It's only used to greet you.", style = T_small)
    Field(n, { n = it }, "Your name")
    Btn("Save", Modifier.fillMaxWidth(), enabled = n.isNotBlank()) {
        Api.name = n; Api.askedName = true; Store.name = n.trim(); Store.sheet = null
    }
    Btn(if (Store.name.isBlank()) "Skip for now" else "Close", Modifier.fillMaxWidth(), ghost = true) { Api.askedName = true; Store.sheet = null }
    Dashed0()
    Text("Second language on screen", style = T_kick)
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        I18n.LANGS.forEach { (code, label) -> Chip(label, Store.lang == code) { Store.lang = code; Api.lang = code } }
    }
    Text("Search understands every Indian language whatever you choose here.", style = T_small)
    Text("Appearance", style = T_kick)
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Theme.CHOICES.forEach { (code, label) -> Chip(label, Theme.choice == code) { Theme.choose(code) } }
    }
    Text("Text size", style = T_kick)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1.0f to "Normal", 1.1f to "Large", 1.2f to "Extra large").forEach { (v, l) ->
            Btn(l, Modifier.weight(1f), small = true, ghost = Store.textScale != v) { Store.textScale = v; Api.textScale = v }
        }
    }
    Btn("How to use OneKosh", Modifier.fillMaxWidth(), ghost = true, iconName = "chev") { Store.sheet = Sheet.Help }
    Btn("Privacy, security and settings", Modifier.fillMaxWidth(), ghost = true, iconName = "lock") { Api.askedName = true; Store.sheet = null; Store.navTo = "privacy" }
}

@Composable
fun HelpSheet() {
    Text("How to use OneKosh", style = T_h2.copy(fontSize = 21.sp))
    listOf(
        "1" to "OneKosh reads your bank SMS, payment alerts and order emails, and fills in your things and payments by itself. You don't type anything.",
        "2" to "Home shows what needs attention today. If OneKosh asks a question, one tap answers it.",
        "3" to "Paid in cash, or have an old bill? Tap Add, then Scan a bill. OneKosh reads the photo and fills in the form for you to check.",
        "4" to "To find anything, type in the big search bar, in Hindi, English or any Indian language.",
        "5" to "Something broken? Tap Claim a warranty or Fix a problem. OneKosh prepares everything to show the shop.",
        "6" to "The bar at the bottom always brings you back: tap Home to start again.",
    ).forEach { (n, t) ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(K.red), contentAlignment = Alignment.Center) { Text(n, color = K.cream, fontWeight = FontWeight.Bold, fontSize = 14.5.sp) }
            Text(t, style = T_body, modifier = Modifier.weight(1f))
        }
    }
    Btn("Got it", Modifier.fillMaxWidth()) { Store.sheet = null }
}

/** Full-screen lock shown when app lock is on. */
@Composable
fun LockScreen(activity: androidx.fragment.app.FragmentActivity) {
    LaunchedEffect(Unit) { Lock.prompt(activity) }
    Column(Modifier.fillMaxSize().background(K.paper).systemBarsPadding().padding(32.dp)
        .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(K.red).border(3.dp, K.gold, CircleShape), contentAlignment = Alignment.Center) { Ic("lock", 40.dp, K.cream) }
        Text("OneKosh is locked", style = T_h2.copy(fontSize = 22.sp))
        Text("Your things, payments and documents are protected.", style = T_body, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Btn("Unlock", Modifier.fillMaxWidth()) { Lock.prompt(activity) }
    }
}
