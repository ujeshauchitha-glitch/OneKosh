package `in`.onekosh.app

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** A background and the text or icon colour that sits on it. */
typealias Duo = Pair<Color, Color>

/** Every colour in the app. A new theme is one more of these, plus its paintings in [Art]. */
class Palette(
    // surfaces
    val paper: Color, val card: Color, val field: Color, val inset: Color, val line: Color, val innerLine: Color,
    // text
    val ink: Color, val muted: Color, val small: Color, val kick: Color,
    /** Headings, links and line icons drawn straight on paper or a card. */
    val accent: Color,
    // fills and trims
    /** Filled buttons and badges; [cream] sits on it. */
    val red: Color, val cream: Color,
    /** Ornate borders and ornaments. Never behind text. */
    val red2: Color, val searchLine: Color,
    val gold: Color, val gold2: Color, val kolam: Color, val green: Color, val indigo: Color,
    // painted headers
    val heroTitle: Color, val heroTag: Color, val chip: Color, val chipIcon: Color, val chipText: Color,
    // bottom bar
    val bar: Color, val navText: Color, val navOn: Color,
    // highlighted boxes
    val warn: Color, val soon: Color, val soonLine: Color, val soonText: Color, val soonUrgent: Color,
    val claimOk: Duo, val claimSoon: Duo, val claimEnded: Duo,
    // small labels
    val pillRed: Duo, val pillGold: Duo, val pillGreen: Duo, val pillIndigo: Duo, val pillGrey: Duo,
    val bubbles: List<Duo>,
    // "where it goes" chart
    val chartLoans: Color, val chartUtilities: Color, val chartInsurance: Color, val chartSubs: Color,
) {
    val body = TextStyle(fontSize = 14.sp, color = ink, lineHeight = 20.sp)
    val smallText = TextStyle(fontSize = 12.5.sp, color = small, lineHeight = 17.5.sp)
    val title = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ink, lineHeight = 20.5.sp)
    val kicker = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = kick)
    val h2 = TextStyle(fontFamily = Serif, fontSize = 20.sp, color = accent, lineHeight = 25.sp)
}

/** Cream paper and temple red: the original look. */
val LightPalette = Palette(
    paper = Color(0xFFFBEACB), card = Color(0xFFFFF8EA), field = Color(0xFFFFFDF6), inset = Color(0x99FFFFFF),
    line = Color(0xFFE3BE84), innerLine = Color(0xFFE3BE84),
    ink = Color(0xFF2A211C), muted = Color(0xFF6B5E52), small = Color(0xFF5E5146), kick = Color(0xFF9A2E1E), accent = Color(0xFF8E2A2B),
    red = Color(0xFF8E2A2B), cream = Color(0xFFFFF8EA), red2 = Color(0xFFB4453A), searchLine = Color(0xFF8E2A2B),
    gold = Color(0xFFE2A43A), gold2 = Color(0xFFA87B2D), kolam = Color(0xFFC9A866), green = Color(0xFF2F5D50), indigo = Color(0xFF24386B),
    heroTitle = Color(0xFF8E2A2B), heroTag = Color(0xFF8E2A2B), chip = Color(0xF0FFF8EA), chipIcon = Color(0xFF8E2A2B), chipText = Color(0xFF8E2A2B),
    bar = Color(0xFF7A150B), navText = Color(0xFFF6E3BC), navOn = Color(0xFFF6C84E),
    warn = Color(0xFFFFF1EA), soon = Color(0xFFFBF2DF), soonLine = Color(0xFFE9D6A9), soonText = Color(0xFF7A5418), soonUrgent = Color(0xFFB23A25),
    claimOk = Color(0xFFE6F0EA) to Color(0xFF2F5D50), claimSoon = Color(0xFFFFF1EA) to Color(0xFFB23A25), claimEnded = Color(0xFFF3E7E4) to Color(0xFF8E2A1E),
    pillRed = Color(0xFFF6DCD5) to Color(0xFF8E2A1E), pillGold = Color(0xFFF5E6C8) to Color(0xFF5E4012), pillGreen = Color(0xFFDDE8E2) to Color(0xFF1F4036),
    pillIndigo = Color(0xFFE4E8F2) to Color(0xFF1C2C55), pillGrey = Color(0xFFECE6DA) to Color(0xFF5A4E44),
    bubbles = listOf(Color(0xFFE4E8F2) to Color(0xFF24386B), Color(0xFFF5E6C8) to Color(0xFF7A5418),
        Color(0xFFDDE8E2) to Color(0xFF2F5D50), Color(0xFFF4DEDA) to Color(0xFF8E2A2B)),
    chartLoans = Color(0xFF24386B), chartUtilities = Color(0xFF2F5D50), chartInsurance = Color(0xFFA87B2D), chartSubs = Color(0xFFB93A26),
)

/** The courtyard at dusk: night navy, coral and lamp gold. */
val DarkPalette = Palette(
    paper = Color(0xFF141829), card = Color(0xFF1F2742), field = Color(0xFF141829), inset = Color(0xFF141829),
    line = Color(0xFF4B4768), innerLine = Color(0xFF33395A),
    ink = Color(0xFFF4E6CC), muted = Color(0xFFB8B2BC), small = Color(0xFFB8B2BC), kick = Color(0xFFF0958A), accent = Color(0xFFF0958A),
    red = Color(0xFFB23A2E), cream = Color(0xFFFFF3DF), red2 = Color(0xFFD44F41), searchLine = Color(0xFFD44F41),
    gold = Color(0xFFE3B565), gold2 = Color(0xFFE3B565), kolam = Color(0xFF6B5E4A), green = Color(0xFF2B7D74), indigo = Color(0xFF2F4360),
    heroTitle = Color(0xFFF4E6CC), heroTag = Color(0xFFE3B565), chip = Color(0xFF141829), chipIcon = Color(0xFFE3B565), chipText = Color(0xFFF4E6CC),
    bar = Color(0xFF0F1120), navText = Color(0xFFD9CDBB), navOn = Color(0xFFF6C84E),
    warn = Color(0xFF35202F), soon = Color(0xFF332C30), soonLine = Color(0xFF6B5638), soonText = Color(0xFFF2CF8E), soonUrgent = Color(0xFFFFB4A6),
    claimOk = Color(0xFF1E3A42) to Color(0xFFA9D8CF), claimSoon = Color(0xFF35202F) to Color(0xFFFFB4A6), claimEnded = Color(0xFF2B2338) to Color(0xFFFFC9BE),
    pillRed = Color(0xFF5A2230) to Color(0xFFFFC9BE), pillGold = Color(0xFF4A3823) to Color(0xFFF2CF8E), pillGreen = Color(0xFF2F4360) to Color(0xFFC3D3E6),
    pillIndigo = Color(0xFF3B2F5C) to Color(0xFFD9CCF5), pillGrey = Color(0xFF33395A) to Color(0xFFD5CFDA),
    bubbles = listOf(Color(0xFF2F4360) to Color(0xFFC3D3E6), Color(0xFF4A3823) to Color(0xFFF2CF8E),
        Color(0xFF1F4A4A) to Color(0xFFA9D8CF), Color(0xFF5A2230) to Color(0xFFFFC9BE)),
    chartLoans = Color(0xFF7890A9), chartUtilities = Color(0xFF4FA89D), chartInsurance = Color(0xFFE3B565), chartSubs = Color(0xFFD44F41),
)

/**
 * Which theme is showing. Colours are read through [K] as snapshot state, so changing the choice redraws every open screen.
 * The choice is "light", "dark" or "system" (follow the phone).
 */
object Theme {
    val CHOICES = listOf("light" to "Light", "dark" to "Dark", "system" to "Follow phone")
    var choice by mutableStateOf("system")
        private set
    private var phoneIsDark by mutableStateOf(false)
    val dark: Boolean get() = isDark(choice)
    val palette: Palette get() = if (dark) DarkPalette else LightPalette

    private fun isDark(c: String) = if (c == "system") phoneIsDark else c == "dark"

    /** Called each time the activity is created, which is also how Android reports the phone switching to dark or light. */
    fun init(activity: Context) {
        choice = Api.theme
        phoneIsDark = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    /** Decodes the new paintings first, so the switch happens in one frame. */
    fun choose(c: String) {
        Api.theme = c
        Store.launch {
            Art.load(isDark(c))
            // two quick taps: only the latest saved choice is applied
            if (Api.theme == c) { choice = c; Art.keepOnly(dark) }
        }
    }
}

/** The current theme's colours. */
object K {
    private val p get() = Theme.palette
    val paper get() = p.paper; val card get() = p.card; val field get() = p.field; val inset get() = p.inset
    val line get() = p.line; val innerLine get() = p.innerLine
    val ink get() = p.ink; val muted get() = p.muted; val accent get() = p.accent
    val red get() = p.red; val cream get() = p.cream; val red2 get() = p.red2; val searchLine get() = p.searchLine
    val gold get() = p.gold; val gold2 get() = p.gold2; val kolam get() = p.kolam; val green get() = p.green; val indigo get() = p.indigo
    val heroTitle get() = p.heroTitle; val heroTag get() = p.heroTag
    val chip get() = p.chip; val chipIcon get() = p.chipIcon; val chipText get() = p.chipText
    val bar get() = p.bar; val navText get() = p.navText; val navOn get() = p.navOn
    val warn get() = p.warn; val soon get() = p.soon; val soonLine get() = p.soonLine; val soonText get() = p.soonText; val soonUrgent get() = p.soonUrgent
    val claimOk get() = p.claimOk; val claimSoon get() = p.claimSoon; val claimEnded get() = p.claimEnded
    val pillRed get() = p.pillRed; val pillGold get() = p.pillGold; val pillGreen get() = p.pillGreen
    val pillIndigo get() = p.pillIndigo; val pillGrey get() = p.pillGrey; val bubbles get() = p.bubbles
    val chartLoans get() = p.chartLoans; val chartUtilities get() = p.chartUtilities
    val chartInsurance get() = p.chartInsurance; val chartSubs get() = p.chartSubs

    /** The same in every theme: a bright gold for small buttons and for labels on indigo, and dark text to sit on it. */
    val sun = Color(0xFFF2C46B); val onSun = Color(0xFF2A211C)
}

val T_body get() = Theme.palette.body
val T_small get() = Theme.palette.smallText
val T_title get() = Theme.palette.title
val T_kick get() = Theme.palette.kicker
val T_h2 get() = Theme.palette.h2

@Composable
fun OneKoshTheme(content: @Composable () -> Unit) {
    val scheme = if (Theme.dark)
        darkColorScheme(primary = K.red, onPrimary = K.cream, background = K.paper, onBackground = K.ink, surface = K.card, onSurface = K.ink,
            secondary = K.gold, surfaceVariant = K.card, onSurfaceVariant = K.muted, outline = K.muted, outlineVariant = K.line)
    else
        lightColorScheme(primary = K.red, onPrimary = K.cream, background = K.paper, surface = K.card, onSurface = K.ink,
            secondary = K.gold, surfaceVariant = K.card, outline = K.line)
    MaterialTheme(colorScheme = scheme) {
        // plain text and press ripples follow the theme too (they are black by default)
        CompositionLocalProvider(LocalContentColor provides K.ink, content = content)
    }
}
