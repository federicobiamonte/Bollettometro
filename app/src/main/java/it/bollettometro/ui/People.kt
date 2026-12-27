package it.bollettometro.ui

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.bollettometro.AppData
import it.bollettometro.MainViewModel
import it.bollettometro.Screen
import it.bollettometro.domain.Format

@Composable
fun ApartmentsScreen(vm: MainViewModel, data: AppData) {
    Page("Appartamenti", tab = Screen.Apartments, onTab = vm::tab) {
        data.apartments.forEach { a ->
            val meters = when {
                a.hasLight && a.hasWater -> "Luce e acqua"
                a.hasLight -> "Luce"
                a.hasWater -> "Acqua"
                else -> "Nessun contatore"
            }
            val name = data.contacts.firstOrNull { it.id == a.contactId }?.name ?: "nessuno"
            ItemCard(
                { Badge(Icons.Door) }, a.name, "$meters\nContatto: $name",
                titleSize = 18, action = "Modifica",
            ) { vm.editApartment(a) }
        }
        PillButton("Aggiungi appartamento", { vm.editApartment(null) }, icon = Icons.Plus)
    }
}

@Composable
fun ApartmentScreen(vm: MainViewModel, data: AppData) {
    val d = vm.apartment
    var error by remember { mutableStateOf<String?>(null) }
    val contact = data.contacts.firstOrNull { it.id == d.contactId }
    Page(
        if (d.id == 0L) "Nuovo appartamento" else d.name,
        bottom = {
            error?.let { ErrorText(it) }
            PillButton("Salva", {
                if (d.name.isBlank()) error = "Scrivi il nome dell’appartamento." else vm.saveApartment()
            })
            if (d.id != 0L) TextLink("Togli questo appartamento", vm::archiveApartment, Delete, 19, 900)
            else TextLink("Torna indietro", vm::back)
        },
    ) {
        Field(d.name, { vm.apartment = vm.apartment.copy(name = it) }, label = "Nome dell’appartamento")
        Text("Ha il contatore di", style = style(19, 900, Ink))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Choice("Luce", d.light, { vm.apartment = vm.apartment.copy(light = !d.light) }, Modifier.weight(1f))
            Choice("Acqua", d.water, { vm.apartment = vm.apartment.copy(water = !d.water) }, Modifier.weight(1f))
        }
        Text("Le spese le mandiamo a", style = style(19, 900, Ink))
        ItemCard(
            { Badge(Icons.People) }, contact?.name ?: "Nessun contatto", contact?.phone ?: "Tocca per scegliere",
            titleSize = 18, action = if (contact == null) "Scegli" else "Cambia",
        ) { vm.go(Screen.Contacts(pickFor = 0L)) }
    }
}

/** pickFor: null = rubrica normale; altrimenti si sta scegliendo il contatto di un appartamento. */
@Composable
fun ContactsScreen(vm: MainViewModel, data: AppData, pickFor: Long?) {
    Page(
        if (pickFor == null) "Rubrica" else "Scegli il contatto",
        tab = if (pickFor == null) Screen.Contacts() else null, onTab = vm::tab,
        bottom = if (pickFor == null) null else ({ TextLink("Torna indietro", vm::back) }),
    ) {
        data.contacts.forEach { c ->
            val apartment = data.apartments.firstOrNull { it.contactId == c.id }?.name
            ItemCard(
                { Badge(Icons.People) }, c.name, c.phone + (apartment?.let { "\n$it" } ?: ""),
                titleSize = 18, action = if (pickFor == null) "Modifica" else "Scegli",
            ) { if (pickFor == null) vm.editContact(c) else vm.pickContact(c, pickFor) }
        }
        PillButton("Aggiungi contatto", { vm.editContact(null, pickFor) }, icon = Icons.Plus)
    }
}

@Composable
fun ContactScreen(vm: MainViewModel, data: AppData) {
    val d = vm.contact
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }

    // Il selettore di sistema concede l'accesso solo al numero scelto: nessun permesso rubrica.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            context.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
                if (it.moveToFirst()) {
                    vm.contact = vm.contact.copy(name = it.getString(0) ?: "", phone = it.getString(1) ?: "")
                }
            }
        }
    }

    Page(
        "Contatto",
        bottom = {
            error?.let { ErrorText(it) }
            PillButton("Salva", {
                error = when {
                    d.name.isBlank() -> "Scrivi il nome."
                    Format.waNumber(d.phone).length < 8 -> "Scrivi il numero WhatsApp."
                    else -> null
                }
                if (error == null) vm.saveContact()
            })
            if (d.id != 0L) TextLink("Elimina contatto", vm::deleteContact, Delete, 19, 900)
            else TextLink("Torna indietro", vm::back)
        },
    ) {
        PillButton(
            "Prendi dal telefono", { picker.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) },
            filled = false, height = 58.dp, icon = Icons.People,
        )
        Field(d.name, { vm.contact = vm.contact.copy(name = it) }, label = "Nome")
        Field(d.phone, { vm.contact = vm.contact.copy(phone = it) }, label = "Numero WhatsApp", keyboard = KeyboardType.Phone)
        // Scegliendo il contatto per un appartamento in modifica, il legame lo salva l'appartamento.
        if (d.pickFor != 0L) {
            Text("Appartamento collegato", style = style(19, 900, Ink))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (data.apartments.map { it.id to it.name } + (null to "Nessuno")).forEach { (id, name) ->
                    Choice(
                        name, d.apartmentId == id, { vm.contact = vm.contact.copy(apartmentId = id) },
                        Modifier.fillMaxWidth(), radio = true,
                    )
                }
            }
        }
    }
}
