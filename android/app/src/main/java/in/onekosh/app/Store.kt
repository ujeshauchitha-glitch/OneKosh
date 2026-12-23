package `in`.onekosh.app

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Bottom sheets the app can show on top of any screen. */
sealed class Sheet {
    data class Message(val id: String) : Sheet()
    data class Code(val couponId: String) : Sheet()
    data class Consent(val itemId: String, val party: String) : Sheet()
    data object Date : Sheet()
    data object Profile : Sheet()
    data object Help : Sheet()
}

/**
 * App-wide state. The whole dashboard comes from one /api/state call per demo date and is kept in memory,
 * so switching tabs is instant: screens draw from memory and refresh quietly in the background.
 */
object Store {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val cache = HashMap<String, AppState>()
    lateinit var app: Context

    var state by mutableStateOf<AppState?>(null)
    var error by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
    var today by mutableStateOf("2026-12-17")
    var sheet by mutableStateOf<Sheet?>(null)
    var name by mutableStateOf("")
    var textScale by mutableStateOf(1.0f)
    var lang by mutableStateOf("hi")
    /** A sheet can ask the app to open a screen once it closes. */
    var navTo by mutableStateOf<String?>(null)

    fun init(ctx: Context) {
        app = ctx.applicationContext; Api.init(app); today = Api.today; name = Api.name; textScale = Api.textScale; lang = Api.lang; Lock.init(); Theme.init(ctx)
        scope.launch { Art.load(Theme.dark); Art.keepOnly(Theme.dark) }
        refresh()
    }

    fun refresh(force: Boolean = false) {
        val day = today
        if (!force) cache[day]?.let { state = it; error = null; return }  // already in memory: nothing to do
        if (loading && !force) return
        loading = true
        scope.launch {
            try {
                val s = parseState(Api.get("/api/state?today=$day"))
                cache[day] = s
                if (day == today) { state = s; error = null }
            } catch (e: Exception) {
                error = e.message
            } finally { loading = false }
        }
    }

    fun setDay(day: String) {
        today = day; Api.today = day
        cache[day]?.let { state = it }
        refresh(force = true)
    }

    /** After the user changes something, drop cached days and reload. */
    fun changed() { cache.clear(); refresh(force = true) }

    fun answer(key: String, value: Any, toast: String? = null) = scope.launch {
        runCatching { Api.post("/api/answer", JSONObject().put("key", key).put("value", value)) }
            .onSuccess { toast?.let(::toast); changed() }
            .onFailure { toast(it.message ?: "Failed") }
    }

    fun launch(block: suspend () -> Unit) = scope.launch {
        try { block() } catch (e: Exception) { toast(e.message ?: "Something went wrong") }
    }

    fun toast(msg: String) = Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
}
