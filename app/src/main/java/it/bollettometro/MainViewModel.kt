package it.bollettometro

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import it.bollettometro.data.*
import it.bollettometro.domain.BillType
import it.bollettometro.domain.Calc
import it.bollettometro.domain.Format
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.math.BigDecimal
import java.time.LocalDate

sealed interface Screen : Serializable {
    data object Home : Screen
    data object NewBill : Screen
    data object Photo : Screen
    data object BillData : Screen
    data object Readings : Screen
    /** billId null = la bolletta che si sta inserendo. */
    data class Summary(val billId: Long?) : Screen
    data object History : Screen
    data class Detail(val billId: Long) : Screen
    data object Calendar : Screen
    data object Apartments : Screen
    data object ApartmentEdit : Screen
    /** pickFor: appartamento per cui scegliere il contatto; 0 = quello in modifica. */
    data class Contacts(val pickFor: Long? = null) : Screen
    data object ContactEdit : Screen
    data object Surprise : Screen
}

data class BillDraft(
    val type: BillType? = null,
    val from: String = "",
    val to: String = "",
    val consumption: String = "",
    val total: String = "",
    /** Acconti tolti da un conguaglio dell'acqua, IVA esclusa e senza il meno. */
    val advances: String = "",
    val adjusted: Boolean = false,
    val readings: HashMap<Long, String> = HashMap(),
    val initial: HashMap<Long, String> = HashMap(),
) : Serializable {
    /** null finché mancano i dati per calcolarlo. */
    val price: BigDecimal?
        get() {
            val total = Format.parseNumber(total) ?: return null
            val used = Format.parseNumber(consumption) ?: return null
            val back = when {
                type != BillType.ACQUA -> BigDecimal.ZERO
                advances.isBlank() -> if (adjusted) return null else BigDecimal.ZERO
                else -> Format.parseNumber(advances) ?: return null
            }
            return Calc.unitPrice(total, used, back)
        }
}

data class ApartmentDraft(
    val id: Long = 0,
    val name: String = "",
    val light: Boolean = true,
    val water: Boolean = true,
    val contactId: Long? = null,
) : Serializable

data class ContactDraft(
    val id: Long = 0,
    val name: String = "",
    val phone: String = "",
    val apartmentId: Long? = null,
    /** Se valorizzato, salvando si torna a chi ha chiesto il contatto. */
    val pickFor: Long? = null,
) : Serializable

data class AppData(
    val apartments: List<Apartment> = emptyList(),
    val contacts: List<Contact> = emptyList(),
    val bills: List<BillWithShares> = emptyList(),
)

@OptIn(SavedStateHandleSaveableApi::class)
class MainViewModel(app: Application, saved: SavedStateHandle) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).dao()

    val data = combine(dao.apartments(), dao.contacts(), dao.bills(), ::AppData)
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppData())

    var stack by saved.saveable(key = "stack") { mutableStateOf(listOf<Screen>(Screen.Home)) }
        private set
    var bill by saved.saveable(key = "bill") { mutableStateOf(BillDraft()) }
    var apartment by saved.saveable(key = "apartment") { mutableStateOf(ApartmentDraft()) }
    var contact by saved.saveable(key = "contact") { mutableStateOf(ContactDraft()) }

    val screen get() = stack.last()

    fun go(s: Screen) { if (screen != s) stack = ArrayList(stack + s) }
    fun back() { if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) }
    fun tab(s: Screen) { stack = if (s == Screen.Home) listOf(s) else arrayListOf(Screen.Home, s) }

    fun newBill() {
        bill = BillDraft()
        go(Screen.NewBill)
    }

    fun editApartment(a: Apartment?) {
        apartment = if (a == null) ApartmentDraft()
        else ApartmentDraft(a.id, a.name, a.hasLight, a.hasWater, a.contactId)
        go(Screen.ApartmentEdit)
    }

    fun saveApartment() {
        val d = apartment
        back()
        viewModelScope.launch {
            dao.saveApartment(Apartment(d.id, d.name.trim(), d.light, d.water, d.contactId))
        }
    }

    fun archiveApartment() {
        val id = apartment.id
        back()
        if (id != 0L) viewModelScope.launch { dao.archive(id) }
    }

    fun editContact(c: Contact?, pickFor: Long? = null) {
        val linked = data.value.apartments.firstOrNull { c != null && it.contactId == c.id }?.id
        contact = if (c == null) ContactDraft(apartmentId = pickFor?.takeIf { it != 0L }, pickFor = pickFor)
        else ContactDraft(c.id, c.name, c.phone, linked)
        go(Screen.ContactEdit)
    }

    fun saveContact() {
        val d = contact
        val c = Contact(d.id, d.name.trim(), d.phone.trim())
        back()
        when (d.pickFor) {
            null -> viewModelScope.launch { dao.saveContact(c, d.apartmentId) }
            0L -> {
                // Aggiunto mentre si modifica un appartamento: il legame si salva con l'appartamento.
                back()
                viewModelScope.launch { apartment = apartment.copy(contactId = dao.upsertContact(c)) }
            }
            else -> {
                back()
                viewModelScope.launch { dao.saveContact(c, d.apartmentId) }
            }
        }
    }

    fun deleteContact() {
        val d = contact
        back()
        if (d.id != 0L) {
            if (apartment.contactId == d.id) apartment = apartment.copy(contactId = null)
            viewModelScope.launch { dao.deleteContact(Contact(d.id, d.name, d.phone)) }
        }
    }

    fun pickContact(c: Contact, apartmentId: Long) {
        back()
        if (apartmentId == 0L) apartment = apartment.copy(contactId = c.id)
        else viewModelScope.launch { dao.saveContact(c, apartmentId) }
    }

    /** Ultima lettura salvata, null al primo inserimento. */
    fun lastReading(apartmentId: Long, type: BillType): BigDecimal? = data.value.bills.lastReading(apartmentId, type)

    fun metered(type: BillType) = data.value.apartments.filter { it.has(type) }

    /** La bolletta in inserimento, completa di quote; null se manca qualcosa. */
    fun draftBill(): BillWithShares? {
        val d = bill
        val type = d.type ?: return null
        val from = Format.parseDate(d.from) ?: return null
        val to = Format.parseDate(d.to) ?: return null
        val price = d.price ?: return null
        val consumption = Format.parseNumber(d.consumption) ?: return null
        val total = Format.parseNumber(d.total) ?: return null
        val shares = metered(type).map { a ->
            val previous = lastReading(a.id, type) ?: Format.parseNumber(d.initial[a.id] ?: "") ?: return null
            val current = Format.parseNumber(d.readings[a.id] ?: "") ?: return null
            val used = Calc.consumption(previous, current) ?: return null
            Share(
                apartmentId = a.id, apartmentName = a.name,
                previousReading = previous.toPlainString(), currentReading = current.toPlainString(),
                consumption = used.toPlainString(), amount = Calc.share(used, price).toPlainString(),
            )
        }
        return BillWithShares(
            Bill(
                type = type, fromDay = from.toEpochDay(), toDay = to.toEpochDay(),
                insertedDay = LocalDate.now().toEpochDay(), consumption = consumption.toPlainString(),
                total = total.toPlainString(), unitPrice = price.toPlainString(),
            ),
            shares,
        )
    }

    fun saveBill() {
        val b = draftBill() ?: return
        stack = listOf(Screen.Home)
        bill = BillDraft()
        viewModelScope.launch {
            dao.saveBill(b.bill, b.shares)
            ReminderWorker.schedule(getApplication(), b.bill.type, LocalDate.ofEpochDay(b.bill.insertedDay))
        }
    }
}
