package `in`.onekosh.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

private val SHOPS = listOf("Amazon", "Flipkart", "Croma", "Reliance Digital", "Local shop")
private val WARRANTY = listOf(0 to "None", 6 to "6 months", 12 to "1 year", 24 to "2 years", 36 to "3 years", 60 to "5 years")

/** Adding something by hand: asks what it is, when and where it was bought, the price and the warranty. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddItemScreen(nav: NavHostController, catId: String, typed: String) {
    val cats = rememberReq<JSONArray>()
    LaunchedEffect(Unit) { cats.run { JSONArray(Api.get("/api/categories")) } }
    val cat = cats.data?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.find { it.getString("id") == catId } }
    val typical = cat?.optInt("warranty_months", 12) ?: 12
    val today = LocalDate.parse(Store.today)

    var name by rememberSaveable { mutableStateOf(typed) }
    var brand by rememberSaveable { mutableStateOf("") }
    var bought by rememberSaveable { mutableStateOf(Store.today) }
    var price by rememberSaveable { mutableStateOf("") }
    var shop by rememberSaveable { mutableStateOf("") }
    var months by rememberSaveable(typical) { mutableIntStateOf(typical) }
    var serial by rememberSaveable { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val b = LocalDate.parse(bought)
    val ends = b.plusMonths(months.toLong())
    val left = ChronoUnit.DAYS.between(today, ends)
    val priceOk = price.isBlank() || price.replace(",", "").toDoubleOrNull()?.let { it > 0 } == true

    ScreenList(name = "additem") {
        item("hero") { TabHero(R.drawable.hero_add, tr("add"), "Add", onBack = { nav.popBackStack() }) { Store.sheet = Sheet.Date } }
        item("body") {
            Column(Modifier.padding(PAD), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OCard {
                    Text("Adding", style = T_kick)
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBubble(CAT_ICON[catId] ?: "box", catId)
                        Column {
                            Text(cat?.getString("name") ?: "Something", style = T_title)
                            Text(I18n.cat(catId, cat?.optString("hi") ?: ""), style = T_small)
                        }
                    }
                    Text("Fill in what you know. Only the date is needed; everything else can be added later.", style = T_small)
                }

                PCard {
                    Text("1 · What is it?", style = T_kick)
                    Field(name, { name = it.take(80) }, "e.g. Prestige 5 litre cooker")
                    Field(brand, { brand = it.take(40) }, "Brand (optional), e.g. Prestige")
                }

                PCard {
                    Text("2 · When did you buy it?", style = T_kick)
                    Text(dLong(bought), style = T_title)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Today", bought == Store.today) { bought = Store.today }
                        Chip("Yesterday", bought == today.minusDays(1).toString()) { bought = today.minusDays(1).toString() }
                        Chip("Pick a date", bought != Store.today && bought != today.minusDays(1).toString()) { picking = true }
                    }
                }

                PCard {
                    Text("3 · Price and shop", style = T_kick)
                    Field(price, { v -> price = v.filter { it.isDigit() || it == '.' || it == ',' }.take(10) }, "Price paid in ₹ (optional)", number = true)
                    if (!priceOk) Text("Please type the price as a number, e.g. 2499.", style = T_small.copy(color = K.accent))
                    Field(shop, { shop = it.take(60) }, "Where did you buy it? (optional)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SHOPS.forEach { s -> Chip(s, shop == s) { shop = if (shop == s) "" else s } }
                    }
                }

                PCard {
                    Text("4 · Warranty", style = T_kick)
                    Text("Usually ${months(typical)} for this kind of thing. Check the warranty card or bill and change it if needed.", style = T_small)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (WARRANTY + if (WARRANTY.none { it.first == typical }) listOf(typical to months(typical)) else emptyList())
                            .sortedBy { it.first }.forEach { (m, l) -> Chip(l, months == m) { months = m } }
                    }
                    Text(
                        when {
                            months == 0 -> "No warranty. OneKosh will still keep the bill and care reminders."
                            left >= 0 -> "Warranty ends ${dLong(ends.toString())} · $left days left"
                            else -> "Warranty ended on ${dLong(ends.toString())}"
                        }, style = T_title.copy(color = if (months > 0 && left in 0..30) K.accent else K.ink),
                    )
                    Field(serial, { serial = it.take(40) }, "Serial number (optional, on the sticker)")
                }

                Btn(if (saving) "Saving…" else "Save", Modifier.fillMaxWidth(), enabled = !saving && cat != null && priceOk) {
                    saving = true
                    Store.launch {
                        try {
                            Api.post("/api/manual", JSONObject()
                                .put("name", name.trim().ifBlank { cat!!.getString("name") }).put("category", catId).put("bought", bought)
                                .put("price", price.replace(",", "").toDoubleOrNull() ?: JSONObject.NULL)
                                .put("store", shop.trim().ifBlank { "Added by you" }).put("brand", if (brand.isBlank()) JSONObject.NULL else brand.trim())
                                .put("warranty_months", months).put("serial", serial.trim()).put("score", 1.0))
                            Store.toast(if (months > 0) "Added. Warranty tracked until ${dLong(ends.toString())}." else "Added to My things.")
                            Store.changed(); nav.goTab("assets")
                        } finally { saving = false }
                    }
                }
                cats.err?.let { Text(it, style = T_small) }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (picking) {
        val ds = rememberDatePickerState(
            initialSelectedDateMillis = b.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
                override fun isSelectableYear(year: Int) = year <= today.year
            })
        val colors = DatePickerDefaults.colors(containerColor = K.card, selectedDayContainerColor = K.red, todayDateBorderColor = K.accent,
            todayContentColor = K.accent, selectedYearContainerColor = K.red)
        DatePickerDialog(onDismissRequest = { picking = false }, colors = colors,
            confirmButton = {
                TextButton({
                    ds.selectedDateMillis?.let { bought = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    picking = false
                }) { Text("OK", style = T_title.copy(color = K.accent)) }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel", style = T_body.copy(color = K.muted)) } }) {
            DatePicker(ds, colors = colors)
        }
    }
}

private fun months(m: Int) = when {
    m == 0 -> "no warranty"; m % 12 == 0 -> if (m == 12) "1 year" else "${m / 12} years"; else -> "$m months"
}

/** Every kind of thing, for when Param 2 can't be asked (offline) or the user knows exactly what it is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryPicker(onPick: (String) -> Unit) {
    val cats = rememberReq<JSONArray>()
    LaunchedEffect(Unit) { cats.run { JSONArray(Api.get("/api/categories")) } }
    cats.data?.let { a ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (0 until a.length()).map { a.getJSONObject(it) }.forEach { c -> Chip(c.getString("name")) { onPick(c.getString("id")) } }
        }
    }
    cats.err?.let { Text(it, style = T_small) }
}
