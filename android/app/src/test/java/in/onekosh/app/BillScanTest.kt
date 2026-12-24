package `in`.onekosh.app

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Whole scans of made-up bills, printed and then made to look like phone photos (tilted, shadowed, slightly blurred).
 * Date, price, category, brand and warranty must be right on every one; shop names may differ by a letter in Indian scripts.
 */
class BillScanTest {
    private val dir = File(javaClass.getResource("/bills")!!.toURI())
    private fun scan(file: String, lang: String, change: (Gray) -> Gray = { it }) =
        BillScan.scan(listOf(change(LaptopReader.load(File(dir, "$file.jpg")))), lang, LocalDate.of(2026, 12, 24), LaptopReader.reader)

    @Test fun `reads every sample bill`() {
        val wrong = ArrayList<String>(); var shops = 0
        val rows = File(dir, "truth.tsv").readLines().drop(1).map { it.split("\t") }
        for (r in rows) {
            val b = scan(r[0], if (r[1] == "en") "hi" else r[1])          // English bills must work with the app in Hindi
            fun check(what: String, want: String, got: Any?) { if (want != (got?.toString() ?: "-")) wrong += "${r[0]} $what: wanted $want, got $got" }
            check("date", r[2], b.bought); check("price", r[3], b.price?.toLong()); check("category", r[5], b.categories.firstOrNull())
            check("brand", r[6], b.brand); check("warranty", r[7], b.months)
            if (BillReader.norm(r[4]) == BillReader.norm(b.shop ?: "")) shops++
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
        assertTrue("only $shops of ${rows.size} shop names", shops >= rows.size - 3)
    }

    @Test fun `a page turned the right way up again reads the same`() {
        val turned = scan("en_gst", "en") { g -> var t = g; repeat(4) { t = BillImage.quarterTurn(t) }; t }
        assertEquals(32490.0, turned.price!!, .0)
    }

    @Test fun `a picture with no text gives an empty bill`() =
        assertTrue(BillScan.scan(listOf(Gray(800, 600).also { it.px.fill(120) }), "hi", LocalDate.of(2026, 12, 24), LaptopReader.reader).empty)
}
