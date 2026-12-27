package it.bollettometro.data

import android.content.Context
import androidx.room.*
import it.bollettometro.domain.BillType
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

@Entity
data class Contact(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val phone: String)

@Entity(
    foreignKeys = [ForeignKey(Contact::class, ["id"], ["contactId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("contactId", unique = true)],
)
data class Apartment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val hasLight: Boolean,
    val hasWater: Boolean,
    val contactId: Long? = null,
    val archived: Boolean = false,
) {
    fun has(type: BillType) = if (type == BillType.LUCE) hasLight else hasWater
}

/** Le date sono giorni dall'epoch, i numeri decimali sono testo per restare esatti. */
@Entity
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: BillType,
    val fromDay: Long,
    val toDay: Long,
    val insertedDay: Long,
    val consumption: String,
    val total: String,
    val unitPrice: String,
)

/** Fotografia dei valori del momento: nessun legame vivo con l'appartamento. */
@Entity(
    foreignKeys = [ForeignKey(Bill::class, ["id"], ["billId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("billId")],
)
data class Share(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long = 0,
    val apartmentId: Long,
    val apartmentName: String,
    val previousReading: String,
    val currentReading: String,
    val consumption: String,
    val amount: String,
)

data class BillWithShares(
    @Embedded val bill: Bill,
    @Relation(parentColumn = "id", entityColumn = "billId") val shares: List<Share>,
)

/**
 * La lettura da cui ripartire: quella dell'ultima bolletta *inserita*, anche se il suo periodo è più vecchio.
 * Così ciò che un appartamento ha già pagato (per esempio con gli acconti) non viene addebitato di nuovo.
 */
fun List<BillWithShares>.lastReading(apartmentId: Long, type: BillType): BigDecimal? =
    filter { it.bill.type == type }.sortedByDescending { it.bill.id }
        .firstNotNullOfOrNull { b -> b.shares.firstOrNull { it.apartmentId == apartmentId } }
        ?.let { BigDecimal(it.currentReading) }

@Dao
abstract class AppDao {
    @Query("SELECT * FROM Contact ORDER BY name COLLATE NOCASE")
    abstract fun contacts(): Flow<List<Contact>>

    @Query("SELECT * FROM Apartment WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    abstract fun apartments(): Flow<List<Apartment>>

    @Transaction
    @Query("SELECT * FROM Bill ORDER BY toDay DESC, id DESC")
    abstract fun bills(): Flow<List<BillWithShares>>

    @Upsert abstract suspend fun upsertContact(c: Contact): Long
    @Delete abstract suspend fun deleteContact(c: Contact)
    @Upsert abstract suspend fun upsertApartment(a: Apartment): Long
    @Insert abstract suspend fun insertBill(b: Bill): Long
    @Insert abstract suspend fun insertShares(s: List<Share>)

    @Query("UPDATE Apartment SET contactId = NULL WHERE contactId = :contactId")
    abstract suspend fun unlinkContact(contactId: Long)

    @Query("UPDATE Apartment SET contactId = :contactId WHERE id = :apartmentId")
    abstract suspend fun setContact(apartmentId: Long, contactId: Long?)

    @Query("UPDATE Apartment SET archived = 1, contactId = NULL WHERE id = :id")
    abstract suspend fun archive(id: Long)

    /** Un contatto sta al massimo in un appartamento. */
    @Transaction
    open suspend fun saveApartment(a: Apartment) {
        a.contactId?.let { unlinkContact(it) }
        upsertApartment(a)
    }

    @Transaction
    open suspend fun saveContact(c: Contact, apartmentId: Long?) {
        val inserted = upsertContact(c)
        val id = if (c.id == 0L) inserted else c.id
        unlinkContact(id)
        apartmentId?.let { setContact(it, id) }
    }

    @Transaction
    open suspend fun saveBill(b: Bill, shares: List<Share>) {
        val id = insertBill(b)
        insertShares(shares.map { it.copy(billId = id) })
    }
}

/** Per cambiare lo schema: alzare la versione e aggiungere una migrazione. Mai cancellare i dati. */
@Database(entities = [Contact::class, Apartment::class, Bill::class, Share::class], version = 1)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "bollettometro.db")
                .build().also { instance = it }
        }
    }
}
