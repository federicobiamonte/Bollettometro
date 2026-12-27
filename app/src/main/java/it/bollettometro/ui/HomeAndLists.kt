package it.bollettometro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.bollettometro.AppData
import it.bollettometro.MainViewModel
import it.bollettometro.Screen
import it.bollettometro.data.BillWithShares
import it.bollettometro.domain.BillType
import it.bollettometro.domain.Calc
import it.bollettometro.domain.Format
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

val BillWithShares.from: LocalDate get() = LocalDate.ofEpochDay(bill.fromDay)
val BillWithShares.to: LocalDate get() = LocalDate.ofEpochDay(bill.toDay)
val BillWithShares.inserted: LocalDate get() = LocalDate.ofEpochDay(bill.insertedDay)

/** La prossima bolletta attesa per ogni tipo, in ordine di data. */
fun AppData.dueDates(): List<Pair<BillType, LocalDate>> = BillType.entries.mapNotNull { type ->
    bills.filter { it.bill.type == type }.maxOfOrNull { it.bill.insertedDay }
        ?.let { type to Calc.dueDate(LocalDate.ofEpochDay(it), type) }
}.sortedBy { it.second }

@Composable
private fun BillCard(b: BillWithShares, subtitle: String, onClick: () -> Unit) = ItemCard(
    { TypeBadge(b.bill.type) }, b.bill.type.label, subtitle,
    end = Format.money(BigDecimal(b.bill.total)), onClick = onClick,
)

@Composable
fun HomeScreen(vm: MainViewModel, data: AppData) {
    Page(
        "Bollettometro", tab = Screen.Home, onTab = vm::tab,
        bottom = {
            PillButton(
                "Surpraissss", { vm.go(Screen.Surprise) },
                filled = false, height = 60.dp, icon = Icons.Heart,
            )
        },
    ) {
        data.dueDates().firstOrNull()?.let { (type, date) ->
            val year = if (date.year != LocalDate.now().year && date > LocalDate.now().plusMonths(6)) " ${date.year}" else ""
            Column(
                Modifier.card(ReminderBg).border(3.dp, ReminderBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Text("Da ricordare", style = style(17, 700, Ink))
                val text = if (date < LocalDate.now()) "Bolletta ${type.ofThe} da inserire"
                else "Bolletta ${type.ofThe} in arrivo a ${Format.month(date)}$year"
                Text(text, style = style(22, 900, Ink))
            }
        }
        PillButton("Nuova bolletta", vm::newBill, height = 104.dp, icon = Icons.Plus)
        if (data.bills.isNotEmpty()) {
            Spacer(Modifier.height(0.dp))
            SectionTitle("Le ultime")
            data.bills.take(2).forEach { b ->
                BillCard(b, Format.monthRange(b.from, b.to, true)) { vm.go(Screen.Detail(b.bill.id)) }
            }
        }
    }
}

@Composable
fun HistoryScreen(vm: MainViewModel, data: AppData) {
    var filter by rememberSaveable { mutableStateOf<BillType?>(null) }
    Page("Tutte le bollette", tab = Screen.History, onTab = vm::tab) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "Tutte", BillType.LUCE to "Luce", BillType.ACQUA to "Acqua").forEach { (type, label) ->
                FilterPill(label, filter == type, { filter = type }, Modifier.weight(1f))
            }
        }
        val shown = data.bills.filter { filter == null || it.bill.type == filter }
        if (shown.isEmpty()) Text("Non c’è ancora nessuna bolletta.", style = style(19, 700, Muted))
        shown.groupBy { it.to.year }.forEach { (year, bills) ->
            SectionTitle("$year", 20)
            bills.forEach { b ->
                BillCard(b, Format.monthRange(b.from, b.to, false)) { vm.go(Screen.Detail(b.bill.id)) }
            }
        }
    }
}

@Composable
fun DetailScreen(vm: MainViewModel, data: AppData, billId: Long) {
    val b = data.bills.firstOrNull { it.bill.id == billId } ?: return
    val total = BigDecimal(b.bill.total)
    Page(
        "${b.bill.type.label} · ${Format.money(total)}",
        overline = Format.longRange(b.from, b.to), tab = Screen.History, onTab = vm::tab,
        bottom = {
            PillButton("Manda di nuovo", { vm.go(Screen.Summary(billId)) }, height = 72.dp)
            TextLink("Torna indietro", vm::back)
        },
    ) {
        Text(
            "Inserita il ${Format.longDate(b.inserted)}\n" +
                "${Format.number(BigDecimal(b.bill.consumption))} ${b.bill.type.unit} · " +
                "${Format.price(BigDecimal(b.bill.unitPrice))} € per ${b.bill.type.unit}",
            style = style(18, 500, Ink),
        )
        Column(
            Modifier.card().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            b.shares.forEach {
                DetailRow(
                    it.apartmentName,
                    "${Format.number(BigDecimal(it.previousReading))} → ${Format.number(BigDecimal(it.currentReading))}" +
                        " · ${Format.number(BigDecimal(it.consumption))} ${b.bill.type.unit}",
                    BigDecimal(it.amount),
                )
            }
            DetailRow("Casa principale", "tutto il resto", Calc.mainHouse(total, b.shares.map { BigDecimal(it.amount) }))
        }
    }
}

@Composable
private fun DetailRow(name: String, detail: String, amount: BigDecimal) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(name, style = style(20, 900, Ink))
            Text(detail, style = style(16, 500, Muted))
        }
        Text(Format.money(amount), style = style(22, 900, Ink))
    }
}

/** Tondo blu tratteggiato della scadenza. */
private fun Modifier.dashedRing(width: Float) = drawBehind {
    val stroke = width.dp.toPx()
    drawCircle(
        WaterFg, radius = (size.minDimension - stroke) / 2,
        style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 2, stroke * 1.4f))),
    )
}

@Composable
fun CalendarScreen(vm: MainViewModel, data: AppData) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.now().plusMonths(offset.toLong())
    val today = LocalDate.now()
    val inMonth = data.bills.filter { YearMonth.from(it.inserted) == month }
    val due = data.dueDates().filter { YearMonth.from(it.second) == month }

    Page("Calendario", tab = Screen.Calendar, onTab = vm::tab) {
        Column(
            Modifier.card().padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Arrow("‹", "Mese precedente") { offset-- }
                Text(
                    Format.monthTitle(month.atDay(1)), Modifier.weight(1f),
                    style = style(21, 900, Ink), textAlign = TextAlign.Center,
                )
                Arrow("›", "Mese successivo") { offset++ }
            }
            Row {
                listOf("Lu", "Ma", "Me", "Gi", "Ve", "Sa", "Do").forEach {
                    Text(it, Modifier.weight(1f), style = style(15, 900, Muted), textAlign = TextAlign.Center)
                }
            }
            val blanks = month.atDay(1).dayOfWeek.value - 1
            val cells = List(blanks) { 0 } + (1..month.lengthOfMonth()).toList()
            cells.chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (week + List(7 - week.size) { 0 }).forEach { day ->
                        Box(Modifier.weight(1f).height(42.dp), contentAlignment = Alignment.Center) {
                            if (day != 0) {
                                val date = month.atDay(day)
                                Day(
                                    day, inMonth.firstOrNull { it.inserted == date }, due.any { it.second == date },
                                ) { vm.go(Screen.Detail(it)) }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
            Legend("Bolletta inserita") { Box(Modifier.size(18.dp).background(Orange, CircleShape)) }
            Legend("Scadenza") { Box(Modifier.size(16.dp).dashedRing(2f)) }
        }
        inMonth.sortedBy { it.bill.insertedDay }.forEach { b ->
            BillCard(b, "inserita il ${Format.dayMonth(b.inserted)}") { vm.go(Screen.Detail(b.bill.id)) }
        }
        due.forEach { (type, date) ->
            ItemCard(
                { TypeBadge(type) }, Format.dayMonth(date), "Arriva la bolletta ${type.ofThe}",
                modifier = Modifier.semantics { contentDescription = if (date < today) "Scadenza passata" else "Scadenza" },
            )
        }
    }
}

@Composable
private fun Arrow(symbol: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).border(2.dp, Orange, CircleShape).clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(symbol, style = style(24, 900, Orange)) }
}

@Composable
private fun Day(day: Int, bill: BillWithShares?, due: Boolean, open: (Long) -> Unit) {
    Box(
        Modifier.size(42.dp)
            .then(if (bill != null) Modifier.clip(CircleShape).background(Orange).clickable { open(bill.bill.id) } else Modifier)
            .then(if (due) Modifier.dashedRing(3f) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text("$day", style = style(18, if (bill != null || due) 900 else 500, if (bill != null) Color.White else Ink))
    }
}

@Composable
private fun Legend(text: String, mark: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        mark()
        Text(text, style = style(16, 700, Ink))
    }
}
