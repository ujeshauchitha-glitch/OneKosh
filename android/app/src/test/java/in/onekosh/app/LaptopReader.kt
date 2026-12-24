package `in`.onekosh.app

import org.bytedeco.javacpp.IntPointer
import org.bytedeco.tesseract.TessBaseAPI
import org.bytedeco.tesseract.global.tesseract.OEM_LSTM_ONLY
import org.bytedeco.tesseract.global.tesseract.RIL_TEXTLINE
import org.bytedeco.tesseract.global.tesseract.RIL_WORD
import java.io.File
import javax.imageio.ImageIO

/** Runs the app's language files through Tesseract on a laptop. */
object LaptopReader {
    fun load(f: File): Gray {
        val im = ImageIO.read(f); val g = Gray(im.width, im.height)
        for (y in 0 until g.h) for (x in 0 until g.w) { val c = im.getRGB(x, y); g[x, y] = ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 151 + (c and 255) * 28) shr 8 }
        return g
    }

    val reader = TextReader { img, langs, mode ->
        val api = TessBaseAPI()
        try {
            check(api.Init(File("src/main/assets/tessdata").absolutePath, langs, OEM_LSTM_ONLY) == 0) { "Tesseract could not open $langs" }
            api.SetPageSegMode(mode)
            api.SetImage(img.px, img.w, img.h, 1, img.w)
            api.SetSourceResolution(300)
            api.Recognize(null)
            val out = ArrayList<MutableList<Word>>()
            val it = api.GetIterator()
            if (it != null) do {
                val t = it.GetUTF8Text(RIL_WORD) ?: continue
                val s = t.getString(Charsets.UTF_8).trim(); t.deallocate()
                if (it.IsAtBeginningOf(RIL_TEXTLINE) || out.isEmpty()) out += ArrayList<Word>()
                val (a, b, c, d) = List(4) { IntPointer(1L) }
                it.BoundingBox(RIL_WORD, a, b, c, d)
                if (s.isNotEmpty()) out.last() += Word(s, it.Confidence(RIL_WORD), a.get(), b.get(), c.get(), d.get())
            } while (it.Next(RIL_WORD))
            out.filter { it.isNotEmpty() }.map { TextLine(it) }
        } finally { api.End() }
    }
}
