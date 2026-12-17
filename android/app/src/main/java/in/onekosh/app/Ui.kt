package `in`.onekosh.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ------------------------------------------------------------------ palette
object K {
    val paper = Color(0xFFFBEACB); val card = Color(0xFFFFF8EA); val ink = Color(0xFF2A211C); val muted = Color(0xFF6B5E52)
    val red = Color(0xFF8E2A2B); val red2 = Color(0xFFB4453A); val maroon = Color(0xFF7A150B); val gold = Color(0xFFE2A43A)
    val gold2 = Color(0xFFA87B2D); val line = Color(0xFFE3BE84); val green = Color(0xFF2F5D50); val indigo = Color(0xFF24386B)
    val cream = Color(0xFFFFF8EA); val navText = Color(0xFFF6E3BC); val navOn = Color(0xFFF6C84E)
}
val Serif = FontFamily(Font(R.font.tiro_devanagari))

@Composable
fun OneKoshTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = K.red, onPrimary = K.cream, background = K.paper, surface = K.card, onSurface = K.ink,
            secondary = K.gold, surfaceVariant = K.card, outline = K.line),
        content = content,
    )
}

// ------------------------------------------------------------------ formatting
private val inrFmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).apply { maximumFractionDigits = 0 }
fun inr(x: Double?): String = if (x == null) "" else "₹" + inrFmt.format(Math.round(x))
fun dShort(iso: String?): String = iso?.let { runCatching { LocalDate.parse(it.take(10)).format(DateTimeFormatter.ofPattern("d MMM")) }.getOrNull() } ?: ""
fun dLong(iso: String?): String = iso?.let { runCatching { LocalDate.parse(it.take(10)).format(DateTimeFormatter.ofPattern("d MMM yyyy")) }.getOrNull() } ?: ""
fun langOf(t: String): String = when {
    t.any { it in '஀'..'௿' } -> "தமிழ்"
    t.any { it in '઀'..'૿' } -> "ગુજરાતી"
    t.any { it in 'ऀ'..'ॿ' } -> if (Regex("ळ|आहे|तुम|झाले|देय|मधून").containsMatchIn(t)) "मराठी" else "हिन्दी"
    else -> "EN"
}
val TYPE_LABEL = mapOf("purchase" to "Purchase", "subscription" to "Subscription", "emi" to "EMI", "bill" to "Bill", "refund" to "Refund",
    "autopay_failed" to "Autopay failed", "trial_started" to "Free trial", "renewal_notice" to "Renewal", "warranty_registered" to "Warranty",
    "order_shipped" to "Delivery", "coupon" to "Coupon", "giftcard_used" to "Gift card", "other" to "Other")

// ------------------------------------------------------------------ icons
private val iconCache = HashMap<String, ImageVector>()
fun icon(name: String, stroke: Float = 1.8f): ImageVector = iconCache.getOrPut("$name/$stroke") {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    (IconPaths.all[name] ?: IconPaths.all.getValue("box")).forEach { (d, fill) ->
        b.addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            fill = if (fill) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black), strokeLineWidth = stroke, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }
    b.build()
}

@Composable
fun Ic(name: String, size: Dp = 20.dp, tint: Color = K.ink, stroke: Float = 1.8f, modifier: Modifier = Modifier) {
    Image(rememberVectorPainter(icon(name, stroke)), null, modifier.size(size),
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint))
}
val CAT_ICON = mapOf("washing_machine" to "washer", "laptop" to "laptop", "refrigerator" to "fridge", "smartphone" to "phone", "television" to "tv",
    "car" to "car", "ceiling_fan" to "fan", "water_purifier" to "drop", "air_conditioner" to "ac", "kettle" to "flame", "pressure_cooker" to "flame",
    "electric_iron" to "bolt", "mixer_grinder" to "bolt", "scooter" to "car")
val SERVICE_ICON = mapOf("internet" to "wifi", "electricity" to "bolt", "music" to "music", "video" to "play", "mobile" to "phone", "gas" to "flame",
    "loan" to "car", "insurance" to "shield", "cloud" to "cloud")
private val TINTS = listOf(Color(0xFFE4E8F2) to Color(0xFF24386B), Color(0xFFF5E6C8) to Color(0xFF7A5418),
    Color(0xFFDDE8E2) to Color(0xFF2F5D50), Color(0xFFF4DEDA) to Color(0xFF8E2A2B))
fun tint(s: String) = TINTS[s.sumOf { it.code } % TINTS.size]

// ------------------------------------------------------------------ press feedback: a quick spring scale, used on every tappable card
@Composable
fun Modifier.press(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = 900f), label = "press")
    return this.graphicsLayer { scaleX = s; scaleY = s }.clickable(src, LocalIndication.current, onClick = onClick)
}

/** Press feedback with no ripple box: a small spring scale only (used on the bottom bar). */
@Composable
fun Modifier.softPress(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.55f, stiffness = 1000f), label = "soft")
    return this.graphicsLayer { scaleX = s; scaleY = s }.clickable(src, indication = null, onClick = onClick)
}

// ------------------------------------------------------------------ building blocks
val T_body = TextStyle(fontSize = 14.sp, color = K.ink, lineHeight = 20.sp)
val T_small = TextStyle(fontSize = 12.5.sp, color = Color(0xFF5E5146), lineHeight = 17.5.sp)
val T_title = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = K.ink, lineHeight = 20.5.sp)
val T_kick = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF9A2E1E))
val T_h2 = TextStyle(fontFamily = Serif, fontSize = 20.sp, color = K.red, lineHeight = 25.sp)

/** The ornate card: red border, inner gold line, corner dots. */
@Composable
fun OCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.press(onClick) else Modifier)
            .clip(shape)
            .background(K.card)
            .border(1.5.dp, K.red2, shape)
            .padding(3.dp)
            .border(1.dp, K.line, RoundedCornerShape(13.dp))
    ) {
        Canvas(Modifier.matchParentSize()) {
            val r = 2.5.dp.toPx(); val o = 5.dp.toPx()
            listOf(o to o, size.width - o to o, o to size.height - o, size.width - o to size.height - o)
                .forEach { (x, y) -> drawCircle(K.red2, r, androidx.compose.ui.geometry.Offset(x, y)) }
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

@Composable
fun PCard(modifier: Modifier = Modifier, color: Color = K.card, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.press(onClick) else Modifier).clip(shape).background(color)
            .then(if (color == K.card) Modifier.border(1.dp, K.line, shape) else Modifier).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp), content = content,
    )
}

@Composable
fun Pill(text: String, kind: String = "grey") {
    val (bg, fg) = when (kind) {
        "red" -> Color(0xFFF6DCD5) to Color(0xFF8E2A1E); "gold" -> Color(0xFFF5E6C8) to Color(0xFF5E4012)
        "green" -> Color(0xFFDDE8E2) to Color(0xFF1F4036); "indigo" -> Color(0xFFE4E8F2) to Color(0xFF1C2C55)
        else -> Color(0xFFECE6DA) to Color(0xFF5A4E44)
    }
    Text(text, Modifier.clip(RoundedCornerShape(12.dp)).background(bg).padding(horizontal = 10.dp, vertical = 3.dp),
        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg), maxLines = 1)
}

@Composable
fun DaysPill(d: Int) = when {
    d < 0 -> Pill("Expired")
    d <= 7 -> Pill("$d day${if (d == 1) "" else "s"} left", "red")
    d <= 30 -> Pill("$d days left", "gold")
    else -> Pill("Active", "green")
}

@Composable
fun Btn(text: String, modifier: Modifier = Modifier, ghost: Boolean = false, gold: Boolean = false, small: Boolean = false,
        enabled: Boolean = true, iconName: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(if (small) 11.dp else 13.dp)
    val bg = when { ghost -> Color.Transparent; gold -> Color(0xFFF2C46B); else -> K.red }
    val fg = if (ghost || gold) K.ink else K.cream
    Row(
        modifier.heightIn(min = if (small) 40.dp else 48.dp).clip(shape).background(if (enabled) bg else bg.copy(alpha = .5f))
            .then(if (ghost) Modifier.border(1.dp, K.line, shape) else Modifier)
            .then(if (enabled) Modifier.press(onClick) else Modifier).padding(horizontal = if (small) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (iconName != null) Ic(iconName, 16.dp, fg, 2f)
        Text(text, style = TextStyle(fontSize = if (small) 13.5.sp else 15.sp, fontWeight = if (ghost) FontWeight.Medium else FontWeight.SemiBold, color = fg), maxLines = 1)
    }
}

@Composable
fun Chip(text: String, on: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(17.dp)
    Text(text, Modifier.heightIn(min = 40.dp).clip(shape).background(if (on) K.red else K.card).border(1.dp, if (on) K.red else K.line, shape)
        .press(onClick).padding(horizontal = 13.dp, vertical = 9.dp).wrapContentHeight(Alignment.CenterVertically),
        style = TextStyle(fontSize = 13.5.sp, color = if (on) K.cream else K.ink), maxLines = 1)
}

@Composable
fun Ornament(title: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).height(1.5.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, K.red2))))
        Text("✦", color = K.red2, fontSize = 13.sp)
        Text(title, style = T_h2, maxLines = 1)
        Text("✦", color = K.red2, fontSize = 13.sp)
        Box(Modifier.weight(1f).height(1.5.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(K.red2, Color.Transparent))))
    }
}

@Composable
fun KolamDivider() {
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val w = 28.dp.toPx(); val h = size.height; var x = 0f
        val p = androidx.compose.ui.graphics.Path()
        while (x < size.width) {
            p.moveTo(x, h / 2); p.cubicTo(x + w / 8, 0f, x + 3 * w / 8, 0f, x + w / 2, h / 2); p.cubicTo(x + 5 * w / 8, h, x + 7 * w / 8, h, x + w, h / 2)
            p.moveTo(x, h / 2); p.cubicTo(x + w / 8, h, x + 3 * w / 8, h, x + w / 2, h / 2); p.cubicTo(x + 5 * w / 8, 0f, x + 7 * w / 8, 0f, x + w, h / 2)
            drawCircle(K.gold2, 1.3.dp.toPx(), androidx.compose.ui.geometry.Offset(x + w / 4, h / 2))
            drawCircle(K.gold2, 1.3.dp.toPx(), androidx.compose.ui.geometry.Offset(x + 3 * w / 4, h / 2))
            x += w
        }
        drawPath(p, Color(0xFFC9A866), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    }
}

@Composable
fun IconBubble(name: String, key: String, size: Dp = 40.dp) {
    val (bg, fg) = tint(key)
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Ic(name, size / 2, fg) }
}

@Composable
fun Row2(title: String, sub: String?, lead: (@Composable () -> Unit)? = null, trail: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        lead?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = T_title.copy(fontSize = 14.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!sub.isNullOrBlank()) Text(sub, style = T_small, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        trail?.invoke()
    }
}

@Composable
fun ListBox(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(K.card).border(1.dp, K.line, shape), content = content)
}

@Composable
fun Dashed() = Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(K.line.copy(alpha = .6f)))

/** The painted header for each tab: painting + title in the painting's empty band. */
@Composable
fun TabHero(res: Int, hindi: String, title: String, onBack: (() -> Unit)? = null, search: Boolean = true, onDate: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth
        val h = w * (780f / 1170f)
        Image(Art.painter(res), null, Modifier.fillMaxWidth().height(h), contentScale = ContentScale.FillWidth)
        Row(Modifier.padding(start = w * .09f, top = h * .031f).width(w * .82f).height(h * .123f),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (hindi.isNotBlank()) {
                Text("$hindi ", style = T_h2.copy(fontSize = fixedSp(21f)), maxLines = 1)
                Text("✦ ", color = K.gold2, fontSize = fixedSp(14.5f))
            }
            Text(title, style = T_h2.copy(fontSize = fixedSp(21f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onBack != null) Box(Modifier.padding(10.dp).size(36.dp).clip(CircleShape).background(K.card.copy(alpha = .94f))
            .border(1.dp, K.line, CircleShape).press(onBack), contentAlignment = Alignment.Center) { Ic("back", 18.dp) }
        if (search) Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(36.dp).clip(CircleShape).background(K.red)
            .border(1.5.dp, K.gold, CircleShape).press { Store.navTo = "search/_" }
            .semantics { contentDescription = "Search" }, contentAlignment = Alignment.Center) { Ic("search", 18.dp, K.cream, 2.4f) }
        DateChip(Modifier.align(Alignment.TopEnd).padding(top = 54.dp, end = 10.dp), onDate)
    }
}

@Composable
fun DateChip(modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.height(30.dp).clip(RoundedCornerShape(15.dp)).background(K.card.copy(alpha = .94f)).border(1.dp, K.gold, RoundedCornerShape(15.dp))
        .press(onClick).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Ic("cal", 14.dp, K.red, 2f)
        Text(dShort(Api.today), style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = K.red))
    }
}

@Composable
fun Stat3(vararg cells: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        cells.forEach { (big, small) ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(K.card).border(1.dp, K.line, RoundedCornerShape(14.dp)).padding(vertical = 12.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(big, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.ink), maxLines = 1)
                Text(small, style = T_small, maxLines = 1)
            }
        }
    }
}

val PAD = PaddingValues(horizontal = 18.dp)

/** Text that must fit a space drawn in a painting keeps its size whatever text size the user picks. */
@Composable
fun fixedSp(v: Float) = with(androidx.compose.ui.platform.LocalDensity.current) { v.dp.toSp() }
fun BorderStroke1() = BorderStroke(1.dp, K.line)
