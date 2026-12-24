package `in`.onekosh.app

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** One word the text reader found, how sure it was (0–100) and where it stood. */
data class Word(val text: String, val conf: Float, val left: Int, val top: Int, val right: Int, val bottom: Int)

/** Words on one line. [cells] splits it where a wide gap shows a new column. */
class TextLine(val words: List<Word>) {
    val left = words.minOf { it.left }; val right = words.maxOf { it.right }
    val top = words.minOf { it.top }; val bottom = words.maxOf { it.bottom }
    val conf = words.map { it.conf }.average().toFloat()
    val height = words.map { it.bottom - it.top }.sorted()[words.size / 2]
    /** Urdu runs from right to left. */
    private val rtl = words.sumOf { w -> w.text.count { it in '\u0600'..'\u06ff' } } > words.sumOf { w -> w.text.count { it.isLetter() } } / 2
    val text = words.sortedBy { if (rtl) -it.right else it.left }.joinToString(" ") { it.text }
    fun cells(): List<TextLine> {
        val out = ArrayList<MutableList<Word>>()
        words.sortedBy { it.left }.forEach { w ->
            val last = out.lastOrNull()?.last()
            if (last == null || w.left - last.right > max(height, 8) * 1.3f) out += mutableListOf(w) else out.last() += w
        }
        return out.map { TextLine(it) }.let { if (rtl) it.reversed() else it }
    }
}

/** One pass of the text reader. [digits] marks the English-only pass, which reads numbers best. */
class Reading(val lines: List<TextLine>, val digits: Boolean)

/** What a bill or warranty card says. Anything not found is null; anything in [unsure] should be checked first. */
data class Bill(
    val name: String?, val brand: String?, val bought: LocalDate?, val price: Double?, val shop: String?, val months: Int?,
    val serial: String?, val categories: List<String>, val unsure: Set<String>, val text: String,
) { val empty get() = name == null && bought == null && price == null && shop == null && months == null && serial == null }

/**
 * Turns the words on a bill into a purchase: what, when, how much, where and for how long it is covered.
 * Ordinary rules, no model. Works on plain text, so it is tested on a laptop.
 */
object BillReader {
    // ------------------------------------------------------------------ words to look for, in the app's nine languages
    private val DATE = words("date dated दिनांक दिनाक तारीख तिथि தேதி நாள் తేదీ తేది ದಿನಾಂಕ তারিখ তাং તારીખ તા تاریخ")
    private val NOT_BOUGHT = words("due expiry expires exp mfg manufactured manufacture delivery valid validity till printed print वैध देय")
    private val GRAND = listOf("grand total", "net payable", "amount payable", "total payable", "net amount", "bill amount", "invoice value", "invoice total", "total amount",
        "कुल राशि", "कुल योग", "कुल रकम", "एकूण रक्कम", "एकूण", "மொத்த தொகை", "மொத்தம்", "మొత్తం", "ಒಟ್ಟು ಮೊತ್ತ", "ಒಟ್ಟು", "সর্বমোট", "মোট", "કુલ રકમ", "કુલ", "کل رقم", "کل", "कुल")
    private val NOT_TOTAL = listOf("sub total", "subtotal", "total qty", "total quantity", "total items", "total tax", "taxable", "total discount", "total savings", "you saved", "total gst", "cgst", "sgst", "igst")
    private val WARRANTY = words("warranty waranty guarantee guaranteed guaranty वारंटी वारन्टी वॉरंटी वॉरन्टी गारंटी गॅरंटी உத்தரவாதம் வாரண்டி வாரன்டி వారంటీ వారంటి గ్యారంటీ ವಾರಂಟಿ ಖಾತರಿ ಗ್ಯಾರಂಟಿ ওয়ারেন্টি গ্যারান্টি વોરંટી વૉરંટી ગેરંટી وارنٹی گارنٹی")
    private val PART = words("compressor motor panel magnetron battery winding tank कंप्रेसर कॉम्प्रेसर मोटर கம்ப்ரசர் மோட்டார் కంప్రెసర్ మోటార్ ಕಂಪ್ರೆಸರ್ ಮೋಟಾರ್ কম্প্রেসর মোটর કોમ્પ્રેસર મોટર کمپریسر موٹر")
    private val YEAR = "years?|yrs?|वर्षे|वर्ष?|साल|ஆண்டுகள்|ஆண்டு|வருடங்கள்|வருடம்|సంవత్సరాలు|సంవత్సరం|ఏళ్లు|ವರ್ಷಗಳು|ವರ್ಷ|বছর?|વર?્?ષ?્?|سال"
    private val MONTH = "months?|mths?|महीने|महीना|महिने|माह|மாதங்கள்|மாதம்|నెలలు|నెల|ತಿಂಗಳು|মাস|મહિના|મહિને|ماہ|مہینے"
    private val NUMBER = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "ten" to 10, "twelve" to 12, "eighteen" to 18, "twenty four" to 24)
    private val SPAN = Regex("""(?<![\d.,])(\d{1,3}|${NUMBER.keys.sortedByDescending { it.length }.joinToString("|")})\s*(?:\(\s*\w+\s*\)\s*)?[-?.]?\s*($YEAR|$MONTH)""", RegexOption.IGNORE_CASE)
    private val SELLER = listOf("sold by", "seller", "dealer", "retailer", "purchased from", "विक्रेता")
    private val TITLES = words("tax invoice bill cash memo receipt original duplicate triplicate recipient copy supply estimate quotation welcome gstin gst phone ph mobile mob tel email customer care warranty card " +
        "retail credit counter helpline toll free चालान बिल पावती कर रसीद फोन பில் விலைப்பட்டியல் ரசீது బిల్లు రసీదు ಬಿಲ್ ರಸೀದಿ বিল রসিদ চালান બિલ રસીદ بل رسید")
    private val ADDRESS = words("road rd street marg nagar floor plot near opp dist district pin state maharashtra chowk रोड मार्ग நகர் சாலை రోడ్ రోడ్డు ರೋಡ್ ರಸ್ತೆ রোড રોડ روڈ")
    private val CHAINS = listOf("Reliance Digital", "Croma", "Vijay Sales", "Amazon", "Flipkart", "Poorvika", "Sangeetha Mobiles", "Bajaj Electronics", "Girias", "Vasanth & Co", "Lulu Hypermarket", "DMart", "Pepperfry", "IKEA", "Decathlon", "JioMart", "Tata CLiQ")

    private class Kind(val id: String, val low: Int, val high: Int, words: String) { val words = words.split("|") }
    /** The app's categories: usual prices in rupees, and names a bill may use besides the ones in [I18n]. */
    private val KINDS = listOf(
        Kind("refrigerator", 9000, 150000, "refrigerator|fridge|frost free|फ्रीज|फ्रिज|रेफ्रिजरेटर|ரெஃப்ரிஜரேட்டர்|రిఫ్రిజిరేటర్|ರೆಫ್ರಿಜರೇಟರ್|রেফ্রিজারেটর|રેફ્રિજરેટર|ریفریجریٹر"),
        Kind("washing_machine", 7000, 90000, "washing machine|washer|front load|top load|வாஷிங் மெஷின்|واشنگ مشین|ওয়াশিং মেশিন"),
        Kind("air_conditioner", 20000, 90000, "air conditioner|split ac|inverter ac|window ac|AC|एयर कंडीशनर|ఎయిర్ కండీషనర్"),
        Kind("television", 7000, 250000, "television|led tv|smart tv|google tv|oled|qled|bravia|TV|टेलीविजन"),
        Kind("smartphone", 5000, 200000, "smartphone|mobile phone|iphone|galaxy|redmi|realme|oneplus|vivo|oppo|मोबाइल फोन|மொபைல்"),
        Kind("laptop", 18000, 300000, "laptop|notebook|inspiron|macbook|thinkpad|ideapad|vivobook|chromebook"),
        Kind("mixer_grinder", 1200, 15000, "mixer grinder|mixer|mixie|juicer|मिक्सर ग्राइंडर|மிக்சி"),
        Kind("pressure_cooker", 600, 8000, "pressure cooker|cooker|प्रेशर कुकर"),
        Kind("electric_iron", 400, 8000, "steam iron|dry iron|electric iron|iron box|iron|इस्तरी|আয়রন"),
        Kind("ceiling_fan", 800, 15000, "ceiling fan|table fan|pedestal fan|exhaust fan|fan|सीलिंग फैन"),
        Kind("kettle", 400, 5000, "electric kettle|kettle"),
        Kind("water_purifier", 4000, 35000, "water purifier|aquaguard|ro uv|purifier|वॉटर प्यूरीफायर"),
        Kind("geyser", 2000, 25000, "geyser|water heater"),
        Kind("chimney", 5000, 50000, "kitchen chimney|chimney"),
        Kind("induction", 1000, 9000, "induction cooktop|induction"),
        Kind("microwave", 3500, 45000, "microwave|otg oven|otg"),
        Kind("led_bulb", 50, 2500, "led bulb|bulb|tube light|batten|led light"),
        Kind("extension_board", 100, 3000, "extension board|spike guard|power strip|extension cord"),
        Kind("trimmer", 500, 8000, "trimmer|shaver"),
        Kind("earphones", 200, 40000, "earphones|earphone|earbuds|headphones|headphone|headset|airdopes|neckband"),
        Kind("power_bank", 400, 6000, "power bank|powerbank"),
        Kind("router", 700, 20000, "router"),
        Kind("mattress", 3000, 80000, "mattress"),
        Kind("chair", 1000, 50000, "office chair|study chair|chair"),
        Kind("scooter", 40000, 250000, "scooter|activa|two wheeler|scooty"),
        Kind("car", 200000, 6000000, "hatchback|sedan|suv"),
        Kind("watch", 800, 100000, "smartwatch|smart watch|fitness band"),
        Kind("vacuum", 1500, 60000, "vacuum cleaner|vacuum"),
        Kind("cookware", 300, 15000, "cookware|kadhai|kadai|tawa|frying pan|dinner set"),
        Kind("luggage", 800, 40000, "suitcase|trolley bag|luggage|cabin bag"),
    )
    /** Spellings in Indian scripts go after the brand, comma separated. */
    private val BRANDS = """LG,एलजी|Samsung,सैमसंग,सॅमसंग,சாம்சங்,శాంసంగ్,ಸ್ಯಾಮ್ಸಂಗ್,স্যামসাং,સેમસંગ,سام سنگ|Whirlpool|Godrej,गोदरेज,கோத்ரேஜ்,గోద్రేజ్,ಗೋದ್ರೇಜ್,গোদরেজ,ગોદરેજ|Haier|Bosch|IFB|Voltas,वोल्टास,வோல்டாஸ்,వోల్టాస్,ವೋಲ್ಟಾಸ್,ভোল্টাস,વોલ્ટાસ|Daikin|Blue Star|Hitachi|Panasonic
        |Lloyd|Carrier|Sony,सोनी,சோனி,సోనీ,ಸೋನಿ,সনি,સોની|TCL|Mi|Xiaomi|Redmi|Realme|OnePlus|Vivo|Oppo|Motorola|Nokia|Apple|Dell|HP|Lenovo|Asus|Acer|Bajaj,बजाज,பஜாஜ்,బజాజ్,ಬಜಾಜ್,বাজাজ,બજાજ
        |Philips,फिलिप्स,பிலிப்ஸ்,ఫిలిప్స్,ಫಿಲಿಪ್ಸ್,ফিলিপস,ફિલિપ્સ|Prestige,प्रेस्टीज,பிரெஸ்டீஜ்,ప్రెస్టీజ్,ಪ್ರೆಸ್ಟೀಜ್,প্রেস্টিজ,પ્રેસ્ટિજ|Hawkins,हॉकिन्स|Butterfly,பட்டர்ஃபிளை|Preethi,பிரீத்தி,ప్రీతి|Pigeon|Usha,उषा,உஷா,ఉషా,ಉಷಾ,ঊষা,ઉષા|Havells,हैवेल्स,हॅवेल्स,ஹேவெல்ஸ்,హావెల్స్,ಹ್ಯಾವೆಲ್ಸ್,হ্যাভেলস,હેવેલ્સ
        |Crompton,क्रॉम्पटन,கிராம்ப்டன்|Orient,ओरिएंट|Atomberg|Kent,केंट|Aquaguard|Eureka Forbes|Pureit|AO Smith|Racold|V-Guard|Faber|Elica|Hindware|Glen|Morphy Richards|Kenstar|Syska|Wipro|Anchor|boAt|Noise|JBL|Zebronics|Ambrane|TP-Link|D-Link|Netgear
        |Sleepwell|Wakefit|Kurlon|Duroflex|Green Soul|Honda|Hero|TVS|Ather|Ola|Hyundai|Maruti Suzuki|Tata|Mahindra|Toyota|Kia|Titan|Fire-Boltt|Fastrack|Dyson|Milton|Borosil|Vinod|VIP|Safari|American Tourister|Skybags"""
        .split("|").map { it.trim().split(",") }

    private fun words(s: String) = s.split(" ").map { norm(it) }.toSet()

    // ------------------------------------------------------------------ text helpers
    private const val ZEROS = "०০૦௦౦೦۰٠"
    /** Same digits, no invisible joiners, lower case, so that "०९/०८" and "09/08" compare equal. */
    fun norm(s: String): String {
        val b = StringBuilder()
        for ((i, c) in s.withIndex()) {
            if (c in "\u200b\u200c\u200d\u200e\u200f\u2067\u2069") continue
            // the reader often writes a Kannada or Telugu zero for the round vowel sign inside a word
            if ((c == '೦' || c == '౦') && i > 0 && (s[i - 1].isLetter() || s[i - 1].category.code.startsWith("M"))) { b.append(if (c == '೦') 'ಂ' else 'ం'); continue }
            val z = ZEROS.lastOrNull { c in it..it + 9 }
            b.append(if (z != null) '0' + (c - z) else c.lowercaseChar())
        }
        return b.toString()
    }

    /** Letters and marks stay together; everything else separates words. */
    private fun split(s: String) = Regex("""[\p{L}\p{M}\d]+""").findAll(s).map { it.value }.toList()

    /** The same word allowing for a misread letter or two in longer words. Never fuzzy for short words or numbers. */
    private fun same(a: String, b: String): Boolean {
        if (a == b) return true
        val n = min(a.length, b.length)
        val room = if (n >= 9) 2 else if (n >= 5) 1 else return false
        if (abs(a.length - b.length) > room || a.any { it.isDigit() }) return false
        var row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val next = IntArray(b.length + 1); next[0] = i
            for (j in 1..b.length) next[j] = minOf(row[j] + 1, next[j - 1] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            row = next
        }
        return row[b.length] <= room
    }
    private fun List<String>.hasAny(set: Set<String>) = any { w -> w in set || set.any { same(w, it) } }
    /** Where a phrase starts among the words, or -1. */
    private fun List<String>.at(phrase: String): Int { val p = split(norm(phrase)); return if (p.isEmpty()) -1 else (0..size - p.size).firstOrNull { i -> p.indices.all { same(this[i + it], p[it]) } } ?: -1 }

    // ------------------------------------------------------------------ rows: the same strip of paper, as each pass read it
    private class Alt(val line: TextLine, val digits: Boolean) { val norm = norm(line.text); val words = split(norm); val trust = (line.conf / 100f) * if (digits) 1.6f else 1f
        /** Indian script read as English turns into random words, which mustn't be mistaken for a brand. */
        val legible = !digits || line.conf >= 60
    }
    /** How well a pass did on words: sure, complete, and not half in another alphabet, which is what misread Indian script looks like. */
    private fun fit(a: Alt, latin: Boolean): Float {
        val letters = a.line.text.filter { it.isLetter() }
        val own = if (letters.isEmpty()) .5f else letters.count { (it in 'A'..'Z' || it in 'a'..'z') == latin } / letters.length.toFloat()
        return a.line.words.filter { w -> w.text.count { it.isLetter() } >= 2 }.sumOf { it.conf.toDouble() }.toFloat().coerceAtLeast(1f) * own * own * (.3f + a.line.conf / 100f)
    }
    private class Row(val alts: List<Alt>, latin: Boolean) {
        val best = alts.maxBy { fit(it, latin) }
        fun any(test: (List<String>) -> Boolean) = alts.any { test(it.words) }
        val height get() = best.line.height
    }

    private fun rows(readings: List<Reading>, latin: Boolean): List<Row> {
        val strips = ArrayList<MutableList<Pair<TextLine, Int>>>()
        readings.forEachIndexed { r, rd ->
            for (l in rd.lines) {
                val mid = (l.top + l.bottom) / 2
                val s = strips.filter { s -> s.any { (o, _) -> mid in o.top..o.bottom && (o.top + o.bottom) / 2 in l.top..l.bottom } }
                    .minByOrNull { s -> abs((s[0].first.top + s[0].first.bottom) / 2 - mid) }
                if (s != null) s += l to r else strips += mutableListOf(l to r)
            }
        }
        return strips.sortedBy { s -> s.minOf { it.first.top } }.map { s ->
            Row(s.groupBy { it.second }.map { (r, ls) -> Alt(if (ls.size == 1) ls[0].first else TextLine(ls.flatMap { it.first.words }.sortedBy { it.left }), readings[r].digits) }, latin)
        }
    }

    // ------------------------------------------------------------------ reading
    fun read(readings: List<Reading>, today: LocalDate, latin: Boolean): Bill {
        val rows = rows(readings.map { r -> Reading(r.lines.filter { it.conf >= 25 || r.digits }, r.digits) }.filter { it.lines.isNotEmpty() }, latin)
        val text = rows.joinToString("\n") { it.best.line.cells().joinToString("   ") { c -> c.text } }
        if (rows.isEmpty()) return Bill(null, null, null, null, null, null, null, emptyList(), emptySet(), "")
        val unsure = HashSet<String>()
        val brandAt = brand(rows)
        val kinds = kinds(rows)
        val kind = kinds.firstOrNull()?.let { (id, _) -> KINDS.first { it.id == id } }
        val price = price(rows, kind)
        val date = date(rows, today)
        if (price?.second == true) unsure += "price"
        if (date?.second == true) unsure += "date"
        val months = months(rows)
        if (months?.second == true) unsure += "months"
        val serial = serial(rows)
        if (serial != null) unsure += "serial"                      // O and 0 look the same to any reader
        val brand = brandAt?.first
        val shop = shop(rows, brand)
        if (shop?.second == true) unsure += "shop"
        return Bill(name(rows, kinds.firstOrNull()?.second, brandAt), brand, date?.first, price?.first, shop?.first, months?.first, serial, kinds.map { it.first }, unsure, text)
    }

    // ------------------------------------------------------------------ date
    private val EN_MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val DMY = Regex("""(?<![\d/.\-])(\d{1,2})\s?[/.\-]\s?(\d{1,2})\s?[/.\-]\s?(\d{4}|\d{2})(?![\d/])""")
    private val YMD = Regex("""(?<!\d)(20\d{2})[/.\-](\d{1,2})[/.\-](\d{1,2})(?!\d)""")
    private val DMONY = Regex("""(?<!\d)(\d{1,2})(?:st|nd|rd|th)?[\s\-/.,]*(${EN_MONTHS.joinToString("|")})[a-z]*[\s\-/.,']*(\d{4}|\d{2})(?!\d)""")
    private val MONDY = Regex("""(${EN_MONTHS.joinToString("|")})[a-z]*[\s.]*(\d{1,2})(?:st|nd|rd|th)?[\s,]+(\d{4})(?!\d)""")

    private fun dates(s: String): List<Pair<IntRange, LocalDate>> {
        fun ok(r: IntRange, y: String, m: Int, d: String) = runCatching { r to LocalDate.of(if (y.length == 2) 2000 + y.toInt() else y.toInt(), m, d.toInt()) }.getOrNull()
        return DMY.findAll(s).mapNotNull { m -> m.groupValues.let { ok(m.range, it[3], it[2].toInt(), it[1]) } }.toList() +
            YMD.findAll(s).mapNotNull { m -> m.groupValues.let { ok(m.range, it[1], it[2].toInt(), it[3]) } } +
            DMONY.findAll(s).mapNotNull { m -> m.groupValues.let { ok(m.range, it[3], EN_MONTHS.indexOf(it[2]) + 1, it[1]) } } +
            MONDY.findAll(s).mapNotNull { m -> m.groupValues.let { ok(m.range, it[3], EN_MONTHS.indexOf(it[1]) + 1, it[2]) } }
    }

    /** The purchase date, and whether it needs checking. Passes vote; a date beside "date" counts for more, a due date for nothing. */
    private fun date(rows: List<Row>, today: LocalDate): Pair<LocalDate, Boolean>? {
        val votes = HashMap<LocalDate, Float>(); val byRow = HashMap<LocalDate, Int>(); val seen = HashMap<Int, MutableSet<LocalDate>>()
        rows.forEachIndexed { r, row ->
            val label = row.any { it.hasAny(DATE) }
            for (a in row.alts) {
                var from = 0
                for ((range, d) in dates(a.norm).sortedBy { it.first.first }) {
                    val before = split(a.norm.substring(min(from, range.first), range.first)); from = range.last + 1
                    if (d.year < 1995 || d.isAfter(today.plusYears(1)) || before.hasAny(NOT_BOUGHT)) continue
                    val near = before.takeLast(3)
                    val w = when { near.hasAny(DATE) && before.any { it in setOf("invoice", "bill", "purchase", "purchased") } -> 4f; near.hasAny(DATE) || label -> 3f; else -> 1f }
                    votes[d] = (votes[d] ?: 0f) + w * max(a.trust, .05f) * if (a.digits) 2f else 1f; byRow[d] = r; seen.getOrPut(r) { HashSet() } += d
                }
            }
        }
        val best = votes.filter { !it.key.isAfter(today) }.maxByOrNull { it.value } ?: votes.maxByOrNull { it.value } ?: return null
        val rival = votes.filter { it.key != best.key && byRow[it.key] == byRow[best.key] }.maxOfOrNull { it.value } ?: 0f
        return best.key to (best.key.isAfter(today) || rival > best.value * .4f || (seen[byRow[best.key]]?.size ?: 1) > 1 || best.value < .8f)
    }

    // ------------------------------------------------------------------ price
    private val MONEY = Regex("""(₹|rs\.?|inr|रु\.?|ரூ\.?|రూ\.?|ರೂ\.?|৳|રૂ\.?|[%&?$*«]|(?<![\p{L}\p{M}])[zxte%र]{1,2})?\s?(?<![\d.,/\-])(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+\.\d{2}|\d+)(?![\d%/]|-\d|,\d)""")
    private class Money(val mark: Boolean, val text: String, val trust: Float) {
        val value = text.replace(",", "").toDouble()
        val formal = ',' in text || '.' in text
        /** 128,500 is not how India groups digits (1,28,500), so the first digit is probably a misread ₹. */
        val odd = !mark && Regex("""\d{3},\d{3}(\.\d+)?""").matches(text)
        /** The same amount if its first digit was really the ₹ sign. */
        val cut = if (mark) null else text.drop(1).trimStart(',').takeIf { it.isNotEmpty() && it[0] in '1'..'9' && text[0] in "2378%" }?.replace(",", "")?.toDoubleOrNull()?.takeIf { it >= 50 }
    }

    private fun money(a: Alt): List<Money> {
        val busy = dates(a.norm).map { it.first }
        return MONEY.findAll(a.norm).filter { m -> busy.none { m.range.first in it } && m.groupValues[2].count { it.isDigit() } <= 9 }.map { Money(it.groupValues[1].isNotEmpty(), it.groupValues[2], a.trust) }.toList()
    }

    /** What was paid, and whether it needs checking. */
    private fun price(rows: List<Row>, kind: Kind?): Pair<Double, Boolean>? {
        val all = rows.map { r -> r.alts.map { money(it) } }
        val page = all.flatten().flatten()
        var bestScore = 0f; var from = -1
        rows.forEachIndexed { i, r ->
            if (r.any { w -> NOT_TOTAL.any { w.at(it) >= 0 } }) return@forEachIndexed
            val s = when { r.any { w -> GRAND.any { w.at(it) >= 0 } } -> 3f; r.any { w -> w.any { it == "total" || same(it, "total") } } -> 2f; else -> return@forEachIndexed }
            val at = listOf(i, i + 1).firstOrNull { k -> all.getOrNull(k)?.any { ms -> ms.any { it.value >= 10 && (it.formal || it.mark || k == i) } } == true } ?: return@forEachIndexed
            if (s >= bestScore) { bestScore = s; from = at }        // the last total on a bill is the final one
        }
        val picks = (if (from >= 0) all[from].mapNotNull { ms -> ms.lastOrNull { (it.formal || it.mark) && it.value >= 10 } ?: ms.lastOrNull { it.value >= 10 } }
            else rows.indices.filter { i -> rows[i].alts.none { dates(it.norm).isNotEmpty() } }.flatMap { all[it].flatten() }.filter { it.value >= 50 && (it.mark || it.formal) }.let { l -> val top = l.maxOfOrNull { it.cut ?: it.value } ?: return null; l.filter { (it.cut ?: it.value) == top } })
        if (picks.isEmpty()) return null
        // each pass votes for the amount as read, or for the amount without a first digit that was really ₹
        val votes = HashMap<Double, Float>(); var doubt = from < 0
        for (m in picks) {
            var asRead = if (m.mark) 3f else 1f; var without = 0f
            m.cut?.let { c ->
                if (m.odd) without += 2.5f
                if (page.any { o -> o.value == c }) without += if (page.any { it.mark && it.value == c }) 3f else 2f
                if (page.any { o -> o.value != m.value && o.cut == c && o.text.length == m.text.length }) without += 2.5f
                if (kind != null) { val a = m.value in kind.low.toDouble()..kind.high.toDouble(); val b = c in kind.low.toDouble()..kind.high.toDouble(); if (b && !a) without += 2f; if (a && !b) asRead += 2f }
                if (abs(asRead - without) < 1.6f) doubt = true
            }
            val v = if (without > asRead) m.cut!! else m.value
            votes[v] = (votes[v] ?: 0f) + max(asRead, without) * m.trust
        }
        val best = votes.maxBy { it.value }
        if (votes.any { it.key != best.key && it.value > best.value * .5f }) doubt = true
        if (kind != null && best.key !in kind.low * .5..kind.high * 1.5) doubt = true
        return best.key to doubt
    }

    // ------------------------------------------------------------------ warranty, serial number
    private fun months(rows: List<Row>): Pair<Int, Boolean>? {
        fun find(a: Alt): Int? = SPAN.findAll(a.norm).firstNotNullOfOrNull { m ->
            val n = m.groupValues[1].toIntOrNull() ?: NUMBER[m.groupValues[1]] ?: return@firstNotNullOfOrNull null
            val v = if (Regex(MONTH, RegexOption.IGNORE_CASE).matches(m.groupValues[2])) n else n * 12
            // "10 years on motor" is cover for a part, not for the whole thing
            val clause = split(a.norm.substring(a.norm.lastIndexOfAny(charArrayOf(',', ';', '.', ':', '|'), m.range.first) + 1, a.norm.indexOfAny(charArrayOf(',', ';', '.', '|'), m.range.last).let { if (it < 0) a.norm.length else it }))
            v.takeIf { it in 1..240 && !clause.hasAny(PART) }
        }
        rows.forEachIndexed { i, r ->
            if (!r.any { it.hasAny(WARRANTY) }) return@forEachIndexed
            for (near in listOfNotNull(r, rows.getOrNull(i + 1))) {
                val got = near.alts.mapNotNull { a -> find(a)?.let { it to a.trust } }.groupBy { it.first }.mapValues { (_, v) -> v.sumOf { it.second.toDouble() } }
                got.maxByOrNull { it.value }?.let { return it.key to (got.size > 1) }
            }
        }
        // the word itself may be misread: a short line that is only "something: 2 years" is almost always the warranty
        return rows.flatMap { it.alts }.filter { it.words.size <= 6 }.mapNotNull { a -> find(a)?.let { it to a.trust } }.groupBy { it.first }.maxByOrNull { (_, v) -> v.sumOf { it.second.toDouble() } }?.let { it.key to true }
    }

    private val SERIAL = Regex("""(?:\bserial\s*(?:no|number|num)?|\bs\s?/\s?n(?:o)?\b|\bsr\.?\s*no|\bimei\s*(?:no|number|1)?)\s*[.:#\-]*\s*([a-z0-9][a-z0-9\-/]{5,24})""")
    private fun serial(rows: List<Row>): String? = rows.firstNotNullOfOrNull { r ->
        r.alts.sortedByDescending { it.trust }.firstNotNullOfOrNull { a -> SERIAL.find(a.norm.replace(Regex("""(?<=[a-z0-9])[()|](?=[a-z0-9])"""), ""))?.groupValues?.get(1)?.takeIf { s -> s.count { it.isDigit() } >= 3 }?.uppercase()?.trimEnd('-', '/') }
    }

    // ------------------------------------------------------------------ what it is
    private class Hit(val row: Int, val alt: Alt, val word: Int)

    private fun brand(rows: List<Row>): Pair<String, Hit>? {
        var best: Pair<String, Hit>? = null; var top = 0f
        rows.forEachIndexed { i, r -> r.alts.filter { it.legible }.forEach { a -> BRANDS.forEach { names -> names.forEach { n ->
            val at = a.words.at(n)
            if (at >= 0 && (n.length > 3 || Regex("""(?<!\p{L})${Regex.escape(n)}(?!\p{L})""").containsMatchIn(a.line.text))) {
                val s = a.trust + (if (money(a).any { it.formal }) 1f else 0f) + (if (a.words.any { w -> KINDS.any { k -> w in k.words } }) 1f else 0f) - i * .01f - if (a.words.hasAny(ADDRESS)) 1f else 0f
                if (s > top) { top = s; best = names[0] to Hit(i, a, at) }
            }
        } } } }
        return best
    }

    /** Likely categories, best first, each with the row that suggested it. */
    private fun kinds(rows: List<Row>): List<Pair<String, Hit>> {
        val score = HashMap<String, Pair<Float, Hit>>()
        rows.forEachIndexed { i, r ->
            val item = r.alts.any { a -> money(a).any { it.formal } }
            r.alts.filter { it.legible }.forEach { a -> KINDS.forEach { k -> (k.words + I18n.names(k.id)).forEach { w ->
                val at = if (w == "AC" || w == "TV") a.line.text.split(Regex("""[^\p{L}]+""")).indexOf(w).let { if (it >= 0) a.words.indexOf(w.lowercase()) else -1 } else a.words.at(w)
                if (at >= 0) {
                    val s = (split(w).size * 1.5f + min(w.length, 12) * .15f + if (item) 1.5f else 0f) * max(a.trust, .3f) - i * .01f
                    if (s > (score[k.id]?.first ?: 0f)) score[k.id] = s to Hit(i, a, at)
                }
            } } }
        }
        return score.entries.sortedByDescending { it.value.first }.take(4).map { it.key to it.value.second }
    }

    /** The line that names the product, without its serial number, tax code, quantity and prices. */
    private fun name(rows: List<Row>, kind: Hit?, brand: Pair<String, Hit>?): String? {
        val hit = kind ?: brand?.second ?: return null
        fun tidy(l: TextLine): String {
            val cell = l.cells().maxByOrNull { c -> c.text.count { it.isLetter() } } ?: return ""
            return cell.text.replace(Regex("""(?i)^\s*(product|item|model|description|वस्तु|વસ્તુ|वस्तू)\s*[:\-]\s*"""), "")
                .replace(Regex("""^[^\p{L}\d]*(\d{1,2}[.)|]?\s+(?=\p{L}))?"""), "").replace(Regex("""(\s+\d+)?\s+[₹%\p{L}]{0,2}[\d,]+\.\d{2}.*$"""), "").replace(Regex("""\s+\d$|[^\p{L}\p{M}\d)]+$"""), "").trim()
        }
        val row = rows[hit.row]; val alt = if (hit.alt.digits && row.best.words.isNotEmpty() && kind == null) row.best else hit.alt
        var out = tidy(alt.line)
        val b = brand?.second
        if (b != null && b.row == hit.row - 1 && !same(brand.first.lowercase(), split(norm(out)).firstOrNull() ?: "")) out = tidy(rows[b.row].best.line) + " " + out    // a till slip wraps long names
        if (out.count { it.isLetter() } < 3) return brand?.first
        if (out == out.uppercase() && out.any { it in 'A'..'Z' }) out = out.split(" ").joinToString(" ") { w -> if (w.length > 3 && w.none { it.isDigit() }) w[0] + w.drop(1).lowercase() else w }
        return out.take(80)
    }

    // ------------------------------------------------------------------ shop
    private fun shop(rows: List<Row>, brand: String?): Pair<String, Boolean>? {
        fun ok(s: String): String? { val t = s.replace(Regex("""^[^\p{L}\d]+|[^\p{L}\p{M}\d.)]+$"""), "").trim().split(" ").let { w -> w.filterIndexed { i, x -> i == 0 || x != w[i - 1] } }.joinToString(" "); return t.takeIf { it.count { c -> c.isLetter() } >= 3 && norm(it) != brand?.lowercase() }?.take(60) }
        rows.forEachIndexed { i, r ->                                // "Sold by: …", or the name underneath it
            r.best.line.cells().forEach { c ->
                val w = split(norm(c.text)); val label = SELLER.firstOrNull { w.at(it) == 0 } ?: return@forEach
                ok(c.text.substringAfter(':', if (w.size > label.split(" ").size + 1) c.text.split(" ").drop(label.split(" ").size).joinToString(" ") else ""))?.let { return it to (c.conf < 75) }
                rows.getOrNull(i + 1)?.best?.line?.cells()?.minByOrNull { abs(it.left - c.left) }?.let { n -> ok(n.text)?.let { return it to (n.conf < 75) } }
            }
        }
        val end = rows.indexOfFirst { r -> r.alts.any { a -> dates(a.norm).isNotEmpty() || money(a).any { it.formal } } }.let { if (it <= 0) min(6, rows.size) else it }
        CHAINS.firstOrNull { c -> rows.take(end + 1).any { r -> r.any { it.at(c) >= 0 } } }?.let { return it to false }
        // the shop's own name is the biggest print at the top
        return rows.take(end).filter { r ->
            val w = r.best.words
            w.isNotEmpty() && w.count { it in TITLES || it.all { c -> c.isDigit() } } * 2 <= w.size && w.any { it.length >= 3 } && !w.hasAny(ADDRESS) && ':' !in r.best.norm && !Regex("""\d{6}""").containsMatchIn(r.best.norm)
        }.sortedByDescending { it.height }.firstNotNullOfOrNull { r -> r.best.line.cells().maxBy { it.height * 100 + it.text.length }.let { c -> ok(c.text)?.to(c.conf < 75) } }
    }
}

/** Anything that can find words in a picture. Page mode 4 expects one column of rows, 6 one block of text. */
fun interface TextReader { fun read(img: Gray, langs: String, mode: Int): List<TextLine> }

/** Picture in, bill out: the same steps on the phone and in the tests. */
object BillScan {
    /** The app's languages and the Tesseract files that read them. */
    val FILES = mapOf("hi" to "hin", "mr" to "mar", "ta" to "tam", "te" to "tel", "kn" to "kan", "bn" to "ben", "gu" to "guj", "ur" to "urd", "en" to "eng")

    /**
     * Reads each page more than once and lets the passes vote. An English pass comes first: if it makes sense of the page, a second
     * English pass with another layout is enough, whatever the app's language. If not, the chosen language's file reads the words
     * and the English pass still counts for the numbers, which it reads best.
     */
    fun scan(pages: List<Gray>, lang: String, today: LocalDate, reader: TextReader): Bill {
        val script = FILES[lang]?.takeIf { it != "eng" }
        val passes = ArrayList<Reading>()
        var down = 0; var english = 0
        for (p in pages) {
            val img = BillImage.clean(p)
            fun pass(file: String, mode: Int) = reader.read(img, file, mode).map { l -> if (down == 0) l else TextLine(l.words.map { it.copy(top = it.top + down, bottom = it.bottom + down) }) }
            val first = pass("eng", 6)
            val latin = script == null || isEnglish(first)
            passes += Reading(first, digits = !latin)
            if (latin) { english++; passes += Reading(pass("eng", 4), false) }
            else for (mode in intArrayOf(4, 6)) passes += Reading(pass(script, mode), false)
            // shop names are often set so large that the reader trips over them; at half size they are ordinary print
            if (down == 0) {
                val usual = passes.last().lines.map { it.height }.sorted().let { if (it.isEmpty()) 0 else it[it.size / 2] }
                val half = reader.read(BillImage.resize(BillImage.top(img, .4f), .5f), if (latin) "eng" else script, 6)
                    .map { l -> TextLine(l.words.map { Word(it.text, it.conf, it.left * 2, it.top * 2, it.right * 2, it.bottom * 2) }) }.filter { it.height > usual * 1.3f }
                passes += Reading(half, false)
            }
            down += img.h + 100
        }
        return BillReader.read(passes, today, latin = english * 2 >= pages.size)
    }

    /** Real English gives mostly confident words; another script read as English gives mostly doubtful scraps. */
    fun isEnglish(lines: List<TextLine>): Boolean {
        val w = lines.flatMap { it.words }.filter { x -> x.text.count { it.isLetter() } >= 3 }
        return w.size >= 4 && w.count { it.conf >= 70 } >= w.size * .6f
    }
}
