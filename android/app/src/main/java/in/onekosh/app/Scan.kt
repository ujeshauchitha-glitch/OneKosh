package `in`.onekosh.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as Argb
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.time.LocalDate

/**
 * Tesseract (Apache 2.0) on the phone. Its language files ship inside the app, so nothing is downloaded or uploaded.
 * Tesseract can only open real files, so the few that are needed are copied out of the app once.
 */
class PhoneReader(private val ctx: Context) : TextReader, AutoCloseable {
    private val home = File(ctx.noBackupFilesDir, "ocr")
    private val open = HashMap<String, TessBaseAPI>()

    private fun unpack(file: String) {
        val to = File(home, "tessdata/$file.traineddata")
        if (to.exists()) return
        to.parentFile!!.mkdirs()
        val part = File(to.path + ".part")                 // so a copy that was cut short is never mistaken for a whole one
        ctx.assets.open("tessdata/$file.traineddata").use { i -> part.outputStream().use { i.copyTo(it) } }
        if (!part.renameTo(to)) throw IOException("Could not unpack $file")
    }

    override fun read(img: Gray, langs: String, mode: Int): List<TextLine> {
        val api = open.getOrPut(langs) {
            langs.split("+").forEach(::unpack)
            TessBaseAPI().also {
                if (!it.init(home.path, langs, TessBaseAPI.OEM_LSTM_ONLY)) { it.recycle(); throw IOException("Could not open $langs") }
                it.setVariable("user_defined_dpi", "300")
            }
        }
        api.setPageSegMode(mode)
        api.setImage(img.px, img.w, img.h, 1, img.w)
        api.utF8Text                                       // this is what makes it read
        val out = ArrayList<MutableList<Word>>()
        val it = api.resultIterator ?: return emptyList()
        try {
            it.begin()
            do {
                val s = it.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD)?.trim() ?: continue
                if (out.isEmpty() || it.isAtBeginningOf(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)) out += ArrayList<Word>()
                val (l, t, r, b) = it.getBoundingBox(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                if (s.isNotEmpty()) out.last() += Word(s, it.confidence(TessBaseAPI.PageIteratorLevel.RIL_WORD), l, t, r, b)
            } while (it.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
        } finally { it.delete() }
        return out.filter { w -> w.isNotEmpty() }.map { w -> TextLine(w) }
    }

    override fun close() { open.values.forEach { it.recycle() }; open.clear() }
}

/** The bill being scanned. It lives in memory only: the picture is let go as soon as you leave, and the camera's file is deleted. */
object Scan {
    var bill by mutableStateOf<Bill?>(null)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var lang by mutableStateOf("")
    private var pages: List<Gray> = emptyList()
    private var run = 0

    fun start(uri: Uri, pdf: Boolean) = go { pages = withContext(Dispatchers.IO) { if (pdf) BillFile.pdf(Store.app, uri) else listOf(BillFile.photo(Store.app, uri)) } }
    /** Reads the same picture again, after a change of language or a quarter turn. */
    fun again(turn: Boolean = false) = go { if (turn) pages = withContext(Dispatchers.Default) { pages.map(BillImage::quarterTurn) } }

    private fun go(prepare: suspend () -> Unit) {
        val me = ++run
        busy = true; error = null; bill = null
        val language = lang.ifBlank { Store.lang }; val today = LocalDate.parse(Store.today)
        Store.launch {
            try {
                prepare()
                val mine = pages
                val b = withContext(Dispatchers.Default) { PhoneReader(Store.app).use { BillScan.scan(mine, language, today, it) } }
                if (me == run) bill = b
            } catch (e: OutOfMemoryError) {
                if (me == run) error = "That picture is too big for this phone. Try a smaller photo."
            } catch (e: Exception) {
                android.util.Log.w("OneKosh", "Scan failed: ${e.javaClass.simpleName}")      // never the text of the bill
                if (me == run) error = "That file couldn't be opened. Try taking a new photo."
            } finally { BillFile.camera(Store.app).delete(); if (me == run) busy = false }
        }
    }

    fun clear() { run++; bill = null; busy = false; error = null; pages = emptyList() }
}

/** Opens photos and PDFs as greyscale pages. */
object BillFile {
    const val MAX_PAGES = 3
    fun camera(ctx: Context) = File(File(ctx.cacheDir, "scan").apply { mkdirs() }, "bill.jpg")

    fun photo(ctx: Context, uri: Uri): Gray {
        val cr = ctx.contentResolver
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, size) }
        if (size.outWidth <= 0) throw IOException("Not a picture")
        var step = 1
        while (maxOf(size.outWidth, size.outHeight) / (step * 2) >= BillImage.LONG_SIDE) step *= 2
        val bmp = cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = step }) } ?: throw IOException("Not a picture")
        val turns = when (runCatching { cr.openInputStream(uri)!!.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) } }.getOrDefault(1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 1; ExifInterface.ORIENTATION_ROTATE_180 -> 2; ExifInterface.ORIENTATION_ROTATE_270 -> 3; else -> 0
        }
        var g = gray(bmp); bmp.recycle()
        repeat(turns) { g = BillImage.quarterTurn(g) }
        return g
    }

    fun pdf(ctx: Context, uri: Uri): List<Gray> {
        val fd: ParcelFileDescriptor = ctx.contentResolver.openFileDescriptor(uri, "r") ?: throw IOException("No file")
        return fd.use { PdfRenderer(it).use { doc ->
            List(minOf(doc.pageCount, MAX_PAGES)) { i -> doc.openPage(i).use { p ->
                val k = BillImage.LONG_SIDE / maxOf(p.width, p.height).toFloat()
                val bmp = Bitmap.createBitmap((p.width * k).toInt().coerceAtLeast(1), (p.height * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Argb.WHITE); p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                gray(bmp).also { bmp.recycle() }
            } }
        } }
    }

    private fun gray(b: Bitmap): Gray {
        val g = Gray(b.width, b.height); val row = IntArray(b.width)
        for (y in 0 until b.height) {
            b.getPixels(row, 0, b.width, 0, y, b.width, 1)
            for (x in row.indices) { val c = row[x]; g[x, y] = ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 151 + (c and 255) * 28) shr 8 }
        }
        return g
    }
}

// ------------------------------------------------------------------ the screen
/** Take or choose a picture of a bill, see what was read, then check it on the ordinary add form. Nothing is saved from here. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) Scan.start(Uri.fromFile(BillFile.camera(ctx)), pdf = false) }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> Scan.start(u, pdf = false) } }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { u -> Scan.start(u, pdf = true) } }
    fun open(what: () -> Unit) = try { what() } catch (e: ActivityNotFoundException) { Store.toast("This phone has no app for that.") }
    val lang = Scan.lang.ifBlank { Store.lang }
    val bill = Scan.bill

    ScreenList(name = "scan") {
        item("hero") { TabHero(R.drawable.hero_add, tr("add"), "Scan a bill", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
        item("body") {
            Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!Scan.busy && bill != null && !bill.empty) Found(nav, bill)
                if (Scan.busy) OCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = K.accent, strokeWidth = 3.dp)
                        Column { Text("Reading your bill…", style = T_title); Text("It is read a few times to be sure, so this can take a little while.", style = T_small) }
                    }
                }
                if (!Scan.busy && (Scan.error != null || bill?.empty == true)) OCard {
                    Text("Couldn't read that one", style = T_title)
                    Text(Scan.error ?: "Try again in brighter light, with the whole page flat and filling the picture. If the page was sideways, turn it below.", style = T_small)
                }
                if (!Scan.busy) PCard {
                    Text(if (bill == null) "Bill, invoice or warranty card" else "Scan another", style = T_kick)
                    if (bill == null) Text("Lay it flat in good light and fit the whole page in the picture.", style = T_small)
                    Btn("Take a photo", Modifier.fillMaxWidth()) { open { camera.launch(FileProvider.getUriForFile(ctx, ctx.packageName + ".scan", BillFile.camera(ctx))) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Choose a photo", Modifier.weight(1f), ghost = true, small = true) { open { photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
                        Btn("Choose a PDF", Modifier.weight(1f), ghost = true, small = true) { open { pdf.launch(arrayOf("application/pdf")) } }
                    }
                    Text("Read on this phone. The picture isn't sent anywhere, and OneKosh doesn't keep it.", style = T_small)
                }
                if (!Scan.busy) PCard {
                    Text("Language on the bill", style = T_kick)
                    Text("Bills in English are recognised whichever you pick.", style = T_small)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        I18n.LANGS.forEach { (code, label) -> Chip(if (code == "en") "English" else label, lang == code) { if (lang != code) { Scan.lang = code; if (bill != null) Scan.again() } } }
                    }
                    if (bill != null) Btn("The page was sideways: turn it", Modifier.fillMaxWidth(), ghost = true, small = true) { Scan.again(turn = true) }
                }
                if (!Scan.busy && bill != null && bill.text.isNotBlank()) {
                    var all by rememberSaveable { mutableStateOf(false) }
                    Btn(if (all) "Hide the text" else "See all the text it read", Modifier.fillMaxWidth(), ghost = true, small = true) { all = !all }
                    if (all) PCard { SelectionContainer { Text(bill.text, style = T_body) } }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Found(nav: NavHostController, b: Bill) {
    val cats = rememberReq<JSONArray>()
    LaunchedEffect(Unit) { cats.run { JSONArray(Api.get("/api/categories")) } }
    val names = cats.data?.let { a -> (0 until a.length()).associate { a.getJSONObject(it).let { c -> c.getString("id") to c.getString("name") } } }.orEmpty()
    var cat by rememberSaveable(b) { mutableStateOf(b.categories.firstOrNull() ?: "") }
    var others by rememberSaveable(b) { mutableStateOf(b.categories.isEmpty()) }
    OCard {
        Text("Found on your bill", style = T_kick)
        listOf(
            Triple("Item", b.name, "name"), Triple("Brand", b.brand, "brand"), Triple("Bought on", b.bought?.let { dLong(it.toString()) }, "date"),
            Triple("Paid", b.price?.let { inr(it) }, "price"), Triple("Shop", b.shop, "shop"), Triple("Warranty", b.months?.let { warrantyText(it) }, "months"),
            Triple("Serial number", b.serial, "serial"),
        ).forEach { (label, value, key) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, Modifier.width(96.dp), style = T_small)
                Text(value ?: "Not found", Modifier.weight(1f), style = if (value == null) T_small else T_title.copy(fontSize = 14.sp))
                if (value != null && key in b.unsure) Pill("Check", "gold")
            }
        }
    }
    PCard {
        Text("What kind of thing is it?", style = T_kick)
        if (b.categories.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            b.categories.forEach { id -> Chip(names[id] ?: id.replace('_', ' '), cat == id) { cat = id } }
            Chip("Something else", others) { others = !others }
        } else Text("The bill doesn't say clearly. Pick one to carry on.", style = T_small)
        if (others) CategoryPicker { id -> cat = id; nav.open("addscan/$id") }
    }
    if (cat.isNotEmpty()) Btn("Check and save", Modifier.fillMaxWidth()) { nav.open("addscan/$cat") }
}
