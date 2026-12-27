package it.bollettometro.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import it.bollettometro.AppData
import it.bollettometro.MainViewModel
import it.bollettometro.Screen
import it.bollettometro.data.BillWithShares
import it.bollettometro.data.Share
import it.bollettometro.domain.BillType
import it.bollettometro.domain.Calc
import it.bollettometro.domain.Format
import java.math.BigDecimal

@Composable
fun NewBillScreen(vm: MainViewModel, data: AppData) {
    var missingType by remember { mutableStateOf(false) }
    fun open(screen: Screen) {
        if (vm.bill.type == null) missingType = true else vm.go(screen)
    }
    Page(
        "Come la inseriamo?", overline = "Nuova bolletta",
        bottom = { TextLink("Torna indietro", vm::back) },
    ) {
        Text("Che bolletta è?", style = style(19, 900, Ink))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BillType.entries.forEach { type ->
                FilterPill(type.label, vm.bill.type == type, {
                    vm.bill = vm.bill.copy(type = type)
                    missingType = false
                }, Modifier.weight(1f))
            }
        }
        if (missingType) ErrorText("Prima scegli: luce o acqua?")
        PillButton("Fai una foto", { open(Screen.Photo) }, height = 76.dp, icon = Icons.Camera)
        PillButton("Scrivo a mano", { open(Screen.BillData) }, filled = false, height = 76.dp, icon = Icons.Pencil)
        Column(
            Modifier.padding(top = 8.dp).card().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Prima di iniziare, prendi", style = style(22, 900, Ink))
            listOf("La bolletta, tutte le pagine", "Carta e penna per i contatori", "Gli occhiali")
                .forEachIndexed { i, text ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(36.dp).background(PeachBg, CircleShape), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", style = style(19, 900, OrangeDark))
                        }
                        Text(text, style = style(19, 700, Ink))
                    }
                }
        }
        data.bills.maxByOrNull { it.bill.id }?.let { b ->
            SectionTitle("L’ultima che hai inserito")
            ItemCard(
                { TypeBadge(b.bill.type) }, b.bill.type.label, Format.monthRange(b.from, b.to, true),
                end = Format.money(BigDecimal(b.bill.total)),
            )
        }
    }
}

/** Campo data che mette le barre da solo. */
@Composable
private fun DateField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = style(19, 900, Ink))
        androidx.compose.foundation.text.BasicTextField(
            field,
            {
                val masked = Format.maskDate(it.text)
                field = if (masked == it.text) it else TextFieldValue(masked, TextRange(masked.length))
                onChange(masked)
            },
            Modifier.semantics { contentDescription = label },
            singleLine = true,
            textStyle = style(22, 900, Ink),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 58.dp)
                        .background(Color.White, RoundedCornerShape(18.dp))
                        .border(2.dp, FieldBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (field.text.isEmpty()) Text("gg/mm/aaaa", style = style(18, 500, FieldBorder), maxLines = 1)
                    inner()
                }
            },
        )
    }
}

@Composable
fun BillDataScreen(vm: MainViewModel) {
    val d = vm.bill
    val type = d.type ?: return
    var error by remember { mutableStateOf<String?>(null) }

    fun next() {
        val from = Format.parseDate(d.from)
        val to = Format.parseDate(d.to)
        error = when {
            from == null -> "Controlla la data “Dal”."
            to == null -> "Controlla la data “Al”."
            to < from -> "La data “Al” viene prima della data “Dal”."
            (Format.parseNumber(d.consumption)?.signum() ?: 0) <= 0 -> "Scrivi i ${type.unit} di tutta la bolletta."
            Format.parseNumber(d.total) == null -> "Scrivi il totale da pagare."
            d.price == null -> "È un conguaglio: scrivi gli acconti già tolti."
            else -> null
        }
        if (error == null) vm.go(Screen.Readings)
    }

    Page(
        "Controlla i dati", overline = "Passo 1 di 3 · ${type.label}",
        bottom = {
            error?.let { ErrorText(it) }
            PillButton("Avanti", ::next, height = 72.dp)
            TextLink("Torna indietro", vm::back)
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateField("Dal", d.from, { vm.bill = vm.bill.copy(from = it) }, Modifier.weight(1f))
            DateField("Al", d.to, { vm.bill = vm.bill.copy(to = it) }, Modifier.weight(1f))
        }
        Field(
            d.consumption, { vm.bill = vm.bill.copy(consumption = it) },
            label = "${type.unit} di tutta la bolletta", keyboard = KeyboardType.Decimal,
        )
        Field(
            d.total, { vm.bill = vm.bill.copy(total = it) },
            label = "Totale da pagare (€)", keyboard = KeyboardType.Decimal,
        )
        if (type == BillType.ACQUA) {
            Field(
                d.advances, { vm.bill = vm.bill.copy(advances = it) },
                label = "Acconti già tolti (€)", keyboard = KeyboardType.Decimal,
                hint = "Solo nei conguagli: la riga “Acconti precedenti”, senza il meno",
            )
        }
        // Il prezzo non si scrive: lo calcola l'app.
        d.price?.let { price ->
            Column(
                Modifier.card().padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("1 ${type.unit} costa", style = style(19, 900, Ink))
                Text("${Format.price(price)} €", style = style(30, 900, Ink))
                Text(
                    if (type == BillType.ACQUA && (Format.parseNumber(d.advances)?.signum() ?: 0) > 0)
                        "Calcolato: spesa prima degli acconti, divisa per i ${type.unit}"
                    else "Calcolato: totale diviso i ${type.unit}",
                    style = style(15, 500, Muted),
                )
            }
        }
    }
}

@Composable
fun ReadingsScreen(vm: MainViewModel, data: AppData) {
    val d = vm.bill
    val type = d.type ?: return
    val apartments = data.apartments.filter { it.has(type) }
    var error by remember { mutableStateOf<String?>(null) }

    Page(
        "Leggi i contatori", overline = "Passo 2 di 3 · ${type.label}",
        bottom = {
            error?.let { ErrorText(it) }
            PillButton("Calcola", {
                if (vm.draftBill() != null) vm.go(Screen.Summary(null))
                else error = "Controlla le letture: ne manca una, o quella di oggi è più bassa della precedente."
            }, height = 72.dp)
            TextLink("Torna indietro", vm::back)
        },
    ) {
        Text(
            if (apartments.isEmpty()) "Nessun appartamento ha il contatore: paga tutto la casa principale."
            else "Scrivi il numero che vedi oggi.",
            style = style(19, 500, Ink),
        )
        apartments.forEach { a ->
            val last = vm.lastReading(a.id, type)
            val previous = last ?: Format.parseNumber(d.initial[a.id] ?: "")
            val current = Format.parseNumber(d.readings[a.id] ?: "")
            Column(
                Modifier.card().padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(a.name, style = style(23, 900, Ink))
                if (last != null) {
                    Text("L’altra volta era: ${Format.number(last)}", style = style(18, 500, Muted))
                } else {
                    Field(
                        d.initial[a.id] ?: "",
                        { v -> vm.bill = vm.bill.copy(initial = HashMap(vm.bill.initial).apply { put(a.id, v) }) },
                        label = "Lettura iniziale", keyboard = KeyboardType.Decimal,
                        hint = "La prima volta: il numero di quando ha pagato l’ultima volta",
                        description = "Lettura iniziale, ${a.name}",
                    )
                    Text("Lettura di oggi", style = style(19, 900, Ink))
                }
                Field(
                    d.readings[a.id] ?: "",
                    { v -> vm.bill = vm.bill.copy(readings = HashMap(vm.bill.readings).apply { put(a.id, v) }) },
                    keyboard = KeyboardType.Decimal, height = 66.dp, textSize = 32, strong = true,
                    description = "Lettura di oggi, ${a.name}",
                )
                if (previous != null && current != null) {
                    val used = Calc.consumption(previous, current)
                    if (used == null) ErrorText("È più bassa di quella precedente. Ricontrolla il contatore.")
                    else Text("Consumati ${Format.number(used)} ${type.unit}", style = style(18, 900, OrangeDark))
                }
            }
        }
    }
}

private fun sendLabel(name: String): String =
    if (name.firstOrNull()?.lowercaseChar() in listOf('a', 'e', 'i', 'o', 'u'))
        "Manda all’" + name.replaceFirstChar { it.lowercaseChar() }
    else "Manda a $name"

private fun openWhatsApp(context: Context, phone: String, text: String) {
    val uri = Uri.parse("https://wa.me/${Format.waNumber(phone)}?text=${Uri.encode(text)}")
    // Dritti nell'app (normale o Business); la pagina web solo se non c'è nessuna delle due.
    for (app in listOf("com.whatsapp", "com.whatsapp.w4b", null)) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(app))
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
    android.widget.Toast.makeText(context, "Non riesco ad aprire WhatsApp", android.widget.Toast.LENGTH_LONG).show()
}

@Composable
fun SummaryScreen(vm: MainViewModel, data: AppData, billId: Long?) {
    val context = LocalContext.current
    val b: BillWithShares = (if (billId == null) vm.draftBill() else data.bills.firstOrNull { it.bill.id == billId })
        ?: return
    val type = b.bill.type
    val rest = Calc.mainHouse(BigDecimal(b.bill.total), b.shares.map { BigDecimal(it.amount) })
    // Il permesso per i promemoria si chiede al primo salvataggio; si salva comunque.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.saveBill() }

    fun done() {
        if (billId != null) vm.tab(Screen.Home)
        else if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) vm.saveBill()
        else permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Page(
        "Chi paga quanto", overline = "Passo 3 di 3 · ${type.label}",
        bottom = { PillButton("Salva", ::done, height = 72.dp) },
    ) {
        if (rest.signum() < 0) {
            ErrorText(
                if (billId == null && vm.bill.adjusted)
                    "Le quote superano il totale. Con un conguaglio può succedere, perché gli acconti sono già tolti: controlla le letture."
                else "Attenzione: le quote superano il totale della bolletta. Controlla prezzo e letture."
            )
        }
        b.shares.forEach { share ->
            val contact = data.apartments.firstOrNull { it.id == share.apartmentId }?.contactId
                ?.let { id -> data.contacts.firstOrNull { it.id == id } }
            ShareCard(type, share) {
                if (contact == null) vm.go(Screen.Contacts(pickFor = share.apartmentId))
                else openWhatsApp(
                    context, contact.phone,
                    Format.whatsappText(
                        type, b.from, b.to, BigDecimal(share.consumption),
                        BigDecimal(b.bill.unitPrice), BigDecimal(share.amount),
                    ),
                )
            }
        }
        ItemCard({ Badge(Icons.Home) }, "Casa principale", "resta a te", end = Format.money(rest))
    }
}

@Composable
private fun ShareCard(type: BillType, share: Share, send: () -> Unit) {
    Column(
        Modifier.card().padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TypeBadge(type)
            Column(Modifier.weight(1f)) {
                Text(share.apartmentName, style = style(17, 900, Ink))
                Text("${Format.number(BigDecimal(share.consumption))} ${type.unit}", style = style(16, 500, Muted))
            }
            Text(Format.money(BigDecimal(share.amount)), style = style(24, 900, Ink), maxLines = 1)
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(CircleShape).background(WhatsApp)
                .clickable(role = Role.Button, onClick = send).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text(sendLabel(share.apartmentName), style = style(21, 900, Color.White)) }
    }
}
