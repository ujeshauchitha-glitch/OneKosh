package `in`.onekosh.app

import android.content.Context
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
    private val cache = ConcurrentHashMap<Int, ImageBitmap>()
    private val all = listOf(R.drawable.hero_home, R.drawable.hero_assets, R.drawable.hero_payments, R.drawable.hero_vault, R.drawable.hero_add, R.drawable.nav_bar)
    /** Decodes each painting once, scaled to exactly the screen width, so drawing it costs no resampling. */
    fun preload(ctx: Context) {
        val w = minOf(ctx.resources.displayMetrics.widthPixels, 1170)
        all.forEach { res ->
            if (cache.containsKey(res)) return@forEach
            val opts = BitmapFactory.Options().apply {
                // the paintings are opaque: 16-bit colour halves memory and GPU bandwidth; the bar needs transparency
                inPreferredConfig = if (res == R.drawable.nav_bar) android.graphics.Bitmap.Config.ARGB_8888 else android.graphics.Bitmap.Config.RGB_565
            }
            val src = BitmapFactory.decodeResource(ctx.resources, res, opts) ?: return@forEach
            val out = if (src.width > w) android.graphics.Bitmap.createScaledBitmap(src, w, src.height * w / src.width, true).also { if (it != src) src.recycle() } else src
            out.prepareToDraw()
            cache[res] = out.asImageBitmap()
        }
    }

    @Composable
    fun painter(res: Int): Painter {
        val bmp = cache[res]
        return if (bmp != null) remember(res) { BitmapPainter(bmp) } else painterResource(res)
    }
}
