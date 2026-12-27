package it.bollettometro.domain

import java.io.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

enum class BillType(val label: String, val unit: String, val months: Long) : Serializable {
    LUCE("Luce", "kWh", 2),
    ACQUA("Acqua", "m³", 3);

    /** "della luce", "dell’acqua" */
    val ofThe: String get() = if (this == LUCE) "della luce" else "dell’acqua"
}

object Calc {
    /** null se la lettura attuale è minore della precedente. */
    fun consumption(previous: BigDecimal, current: BigDecimal): BigDecimal? =
        (current - previous).takeIf { it.signum() >= 0 }

    /**
     * Spesa intera divisa per il consumo, con tre decimali. [advances] sono gli acconti (IVA esclusa)
     * che un conguaglio ha tolto dal totale: vanno rimessi, con l'IVA dell'acqua al 10%.
     */
    fun unitPrice(total: BigDecimal, consumption: BigDecimal, advances: BigDecimal = BigDecimal.ZERO): BigDecimal? =
        if (consumption.signum() <= 0) null
        else (total + advances * BigDecimal("1.10")).divide(consumption, 3, RoundingMode.HALF_UP)
            .takeIf { it.signum() > 0 }

    fun share(consumption: BigDecimal, unitPrice: BigDecimal): BigDecimal =
        consumption.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP)

    fun mainHouse(total: BigDecimal, shares: List<BigDecimal>): BigDecimal =
        total - shares.fold(BigDecimal.ZERO, BigDecimal::add)

    fun dueDate(inserted: LocalDate, type: BillType): LocalDate = inserted.plusMonths(type.months)
}

object Format {
    val locale: Locale = Locale.ITALY
    private val symbols = DecimalFormatSymbols(locale)
    private val input = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)

    private fun decimal(pattern: String, value: BigDecimal): String =
        DecimalFormat(pattern, symbols).apply { roundingMode = RoundingMode.HALF_UP }.format(value)

    fun money(v: BigDecimal) = decimal("#,##0.00", v) + " €"

    /** Letture e consumi: senza separatore delle migliaia, come sul contatore. */
    fun number(v: BigDecimal) = decimal("0.###", v)

    /** Prezzo unitario: almeno due decimali. */
    fun price(v: BigDecimal) = decimal("0.00####", v)

    fun parseNumber(text: String): BigDecimal? {
        var s = text.trim().replace(" ", "")
        if (s.contains(',')) s = s.replace(".", "").replace(',', '.')
        if (!s.matches(Regex("""\d{1,12}(\.\d{0,8})?"""))) return null
        return BigDecimal(s)
    }

    fun parseDate(text: String): LocalDate? = runCatching { LocalDate.parse(text.trim(), input) }.getOrNull()
    fun inputDate(d: LocalDate): String = d.format(input)

    /** Aggiunge le barre mentre si scrive: 01102026 -> 01/10/2026 */
    fun maskDate(text: String): String {
        val d = text.filter(Char::isDigit).take(8)
        return buildString {
            d.forEachIndexed { i, c ->
                if (i == 2 || i == 4) append('/')
                append(c)
            }
        }
    }

    private fun pattern(d: LocalDate, p: String) = d.format(DateTimeFormatter.ofPattern(p, locale))
    fun longDate(d: LocalDate) = pattern(d, "d MMMM uuuu")
    fun dayMonth(d: LocalDate) = pattern(d, "d MMMM")
    fun month(d: LocalDate) = pattern(d, "MMMM")
    fun monthTitle(d: LocalDate) = pattern(d, "MMMM uuuu").replaceFirstChar { it.uppercase(locale) }

    /** "ott – nov 2026" */
    fun monthRange(from: LocalDate, to: LocalDate, withYear: Boolean): String {
        val start = pattern(from, "MMM") + if (withYear && from.year != to.year) " ${from.year}" else ""
        return "$start – ${pattern(to, "MMM")}" + if (withYear) " ${to.year}" else ""
    }

    fun longRange(from: LocalDate, to: LocalDate): String =
        (if (from.year == to.year) dayMonth(from) else longDate(from)) + " – " + longDate(to)

    fun whatsappText(
        type: BillType, from: LocalDate, to: LocalDate,
        consumption: BigDecimal, unitPrice: BigDecimal, amount: BigDecimal,
    ): String {
        val start = pattern(from, if (from.year == to.year) "dd/MM" else "dd/MM/uuuu")
        return "Ciao! Bolletta ${type.label.lowercase()} dal $start al ${inputDate(to)}.\n" +
            "Consumo: ${number(consumption)} ${type.unit} x ${price(unitPrice)} = ${money(amount)}"
    }

    /** Numero per wa.me: solo cifre con prefisso internazionale. */
    fun waNumber(phone: String): String {
        val trimmed = phone.trim()
        var digits = trimmed.filter(Char::isDigit)
        when {
            trimmed.startsWith("+") -> Unit
            digits.startsWith("00") -> digits = digits.drop(2)
            digits.length in 9..10 -> digits = "39$digits"
        }
        return digits
    }
}

/** Risposte allo scherzo di Surpraissss. */
object Joke {
    const val QUESTION = "Chi è il tuo figlio preferito?"
    val wrong = listOf(
        "Sei sicura sicura? Non mentire a te stessa",
        "In realtà no… chi è?",
        "Non puoi scappare dalla verità",
        "Ritenta, mamma. Il cuore lo sa",
        "Mmh… risposta sospetta. Riprova",
        "Ti do un aiutino: inizia per F",
    )

    /** La parola che apre la foto, oppure null se la risposta è sbagliata. */
    fun key(answer: String): String? {
        val a = answer.lowercase().filter(Char::isLetter)
        return "fede".takeIf { a == "fede" || a == "federico" }
    }
}
