package `in`.onekosh.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

/** The rules that turn words into a purchase, on typed text. "|" marks a wide gap between columns. */
class BillReaderTest {
    private val today = LocalDate.of(2026, 12, 17)
    private fun lines(text: String, conf: Float = 95f) = text.trimIndent().lines().mapIndexedNotNull { i, l ->
        var x = 0
        val w = l.split("|").flatMap { cell -> x += 200; cell.trim().split(" ").filter { it.isNotEmpty() }.map { t -> Word(t, conf, x, i * 60, x + t.length * 12, i * 60 + 24).also { x += t.length * 12 + 10 } } }
        if (w.isEmpty()) null else TextLine(w)
    }
    private fun read(text: String, latin: Boolean = true) = BillReader.read(listOf(Reading(lines(text), false)), today, latin)

    @Test fun `takes the final total, not the subtotal, tax or change`() =
        assertEquals(2499.0, read("Kettle | 2,200.00\nSub Total | 2,200.00\nCGST 9% | 149.50\nTotal | Rs 2,499.00\nCash | 3,000.00").price!!, .0)

    @Test fun `a rupee sign misread as a digit is taken off again`() {
        assertEquals(28500.0, read("Godrej fridge | 228,500.00\nTotal | 228,500.00").price!!, .0)          // 2,28,500 would be the Indian way to write it
        assertEquals(1850.0, read("Prestige cooker | 21,850.00\nTotal | 81,850.00").price!!, .0)           // two readings of the same sign
        assertEquals(38900.0, read("Sony TV | %38,900.00\nTOTAL | %38,900.00").price!!, .0)
    }

    @Test fun `a real large amount is left alone`() {
        assertEquals(110670.0, read("Honda Activa scooter | 92,450.00\nGrand Total | ₹1,10,670.00").price!!, .0)
        assertEquals(24990.0, read("LG washing machine | Rs. 24,990.00\nTotal | Rs. 24,990.00").price!!, .0)
    }

    @Test fun `an unlikely price is marked for checking`() = assertTrue("price" in read("Prestige cooker\nTotal | Rs 95,000.00").unsure)

    @Test fun `reads dates the ways bills write them`() {
        for (d in listOf("14/03/2026", "14-03-26", "14.03.2026", "14-Mar-26", "14 March 2026", "March 14, 2026", "2026-03-14", "१४/०३/२०२६"))
            assertEquals(d, LocalDate.of(2026, 3, 14), read("Invoice Date: $d").bought)
    }

    @Test fun `ignores due dates and impossible dates`() {
        assertEquals(LocalDate.of(2026, 3, 14), read("Due Date: 30/03/2026\nDate: 14/03/2026").bought)
        assertNull(read("Date: 45/19/2026").bought)
    }

    @Test fun `a date still to come is marked for checking`() = assertTrue("date" in read("Date: 25/12/2026").unsure)

    @Test fun `passes that disagree about the date are marked for checking`() {
        val b = BillReader.read(listOf(Reading(lines("दिनांक: 7/2/2026"), false), Reading(lines("xx: 17/12/2026"), true)), today, latin = false)
        assertEquals(LocalDate.of(2026, 12, 17), b.bought); assertTrue("date" in b.unsure)
    }

    @Test fun `the warranty is for the product, not one part of it`() {
        assertEquals(12, read("Warranty: compressor 10 years, product 1 year").months)
        assertEquals(24, read("This fan is guaranteed for 24 months. Motor: 5 years").months)
        assertEquals(120, read("Guarantee: ten years").months)
        assertEquals(12, read("વોરંટી: 1 વર્ષ, કોમ્પ્રેસર 10 વર્ષ", latin = false).months)
        assertNull(read("In business for 25 years and still growing strong today").months)
    }

    @Test fun `a serial number is told apart from the Sr No column`() {
        assertEquals("603PNKR412", read("Serial No: 603PNKR412").serial)
        assertNull(read("Sr. No. | Description | Qty\n1 | Kettle | 1").serial)
    }

    @Test fun `phone numbers and pin codes are not prices`() = assertNull(read("Mobile World\nPune 411030\nPh: 9800000012").price)

    @Test fun `a blank page gives an empty bill`() { assertTrue(BillReader.read(emptyList(), today, true).empty); assertTrue(read("~ . -").empty) }
}
