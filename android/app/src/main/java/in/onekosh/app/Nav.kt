package `in`.onekosh.app

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Navigation rules, kept deliberately simple:
 *  - The back stack is always  home → [one tab] → [detail screens…].
 *  - Home always clears everything back to Home.
 *  - Another tab opens fresh on top of Home, so Back from a tab goes Home, and Back from Home exits.
 *  - Tapping the tab you're in returns to its main screen, or scrolls it to the top if you're already there.
 *  - Detail screens push on top of the current tab; the bar keeps showing the tab you came from.
 *  - A tap that arrives while a screen is still animating in is ignored, so nothing opens twice.
 */
object Nav {
    var active by mutableStateOf("home")
    var reselect by mutableIntStateOf(0)
    var reselectTab = ""
}

private fun NavHostController.ready() = currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) != false

/** Opens a detail screen on top of the current one. */
fun NavHostController.open(route: String) {
    if (!ready()) return
    navigate(route) { launchSingleTop = true }
}

/** Bottom-bar and "go to tab" behaviour. */
fun NavHostController.goTab(tab: String) {
    val here = currentBackStackEntry?.destination?.route
    if (tab == Nav.active) {
        if (here == tab) { Nav.reselectTab = tab; Nav.reselect++ }       // already there: scroll to top
        else if (!popBackStack(tab, inclusive = false)) navigate(tab) { popUpTo("home"); launchSingleTop = true }
        return
    }
    Nav.active = tab
    if (tab == "home") {
        popBackStack("home", inclusive = false)
    } else {
        navigate(tab) { popUpTo("home"); launchSingleTop = true }
    }
}

/** The paintings, decoded once in the background at start-up so screens never decode them mid-transition. */
object Art {
    /** Where a tab's title sits in its painting. All values are fractions: the ratio of the width, the rest of the height. */
    class Layout(val ratio: Float, val titleTop: Float, val titleHeight: Float)

    private val cache = ConcurrentHashMap<Int, ImageBitmap>()
    /** Every light painting and its dark twin. Screens always name the light one. */
    private val twins = mapOf(
        R.drawable.hero_home to R.drawable.hero_home_dark, R.drawable.hero_assets to R.drawable.hero_assets_dark,
        R.drawable.hero_payments to R.drawable.hero_payments_dark, R.drawable.hero_vault to R.drawable.hero_vault_dark,
        R.drawable.hero_add to R.drawable.hero_add_dark, R.drawable.nav_bar to R.drawable.nav_bar_dark)
    private val seeThrough = setOf(R.drawable.nav_bar, R.drawable.nav_bar_dark)
    private val banner = Layout(780f / 1170f, .031f, .123f)
    private val tallBanner = Layout(834f / 1170f, .025f, .115f)
    private val darkLayouts = mapOf(R.drawable.hero_assets to tallBanner, R.drawable.hero_payments to tallBanner)

    private fun paintings(dark: Boolean): Collection<Int> = if (dark) twins.values else twins.keys
    private fun themed(res: Int) = if (Theme.dark) twins[res] ?: res else res
    fun layout(res: Int): Layout = (if (Theme.dark) darkLayouts[res] else null) ?: banner

    /** Decodes one theme's paintings, each scaled to exactly the screen width, so drawing them costs no resampling. */
    suspend fun load(dark: Boolean) = withContext(Dispatchers.Default) {
        val resources = Store.app.resources
        val w = minOf(resources.displayMetrics.widthPixels, 1170)
        paintings(dark).forEach { res ->
            if (cache.containsKey(res)) return@forEach
            val opts = BitmapFactory.Options().apply {
                // the paintings are opaque: 16-bit colour halves memory and GPU bandwidth; the bar needs transparency
                inPreferredConfig = if (res in seeThrough) android.graphics.Bitmap.Config.ARGB_8888 else android.graphics.Bitmap.Config.RGB_565
            }
            val src = BitmapFactory.decodeResource(resources, res, opts) ?: return@forEach
            val out = if (src.width > w) android.graphics.Bitmap.createScaledBitmap(src, w, src.height * w / src.width, true).also { if (it != src) src.recycle() } else src
            out.prepareToDraw()
            cache[res] = out.asImageBitmap()
        }
    }

    /** Lets go of the other theme's paintings, so only one set is ever kept in memory. */
    fun keepOnly(dark: Boolean) { paintings(!dark).forEach { cache.remove(it) } }

    @Composable
    fun painter(res: Int): Painter {
        val shown = themed(res)
        val bmp = cache[shown]
        return if (bmp != null) remember(bmp) { BitmapPainter(bmp) } else painterResource(shown)
    }
}
