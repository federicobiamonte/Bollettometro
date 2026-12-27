package it.bollettometro.domain

import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.tan

/** Una riga letta dalla foto, con la sua posizione. */
data class OcrLine(
    val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int, val angle: Float = 0f,
)

/**
 * Cerca i dati nella prima pagina della bolletta (provato su Enel Energia e Acquedotto Pugliese).
 * Ciò che non è chiaro resta vuoto: si conferma sempre a mano.
 */
object BillParser {
    data class Result(
        val from: String = "", val to: String = "",
        val consumption: String = "", val total: String = "",
        /** Acconti che la bolletta toglie, IVA esclusa e senza il meno; vuoto se non letti. */
        val advances: String = "",
        /** È un conguaglio: per il prezzo servono gli acconti. */
        val adjusted: Boolean = false,
    )

    private const val DATE = """(\d{2})[./,-](\d{2})[./,-](\d{4})"""
    private const val AMOUNT = """-?\d{1,3}(?:\.\d{3})*,\d{2}(?!\d)"""
    private val months = listOf("gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic")

    private class Line(val text: String, val x: Int, val y: Double, val height: Int)

    /** Raddrizza il foglio, così etichetta e importo della stessa riga hanno la stessa altezza. */
    private fun straighten(page: List<OcrLine>): List<Line> {
        val angles = page.map { it.angle }.sorted()
        val slope = if (angles.isEmpty()) 0.0 else tan(Math.toRadians(angles[angles.size / 2].toDouble()))
        return page.map {
            val x = (it.left + it.right) / 2
            Line(it.text, x, (it.top + it.bottom) / 2 - x * slope, it.bottom - it.top)
        }.sortedBy { it.y }
    }

    private fun regex(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    /** L'importo scritto accanto all'etichetta, sulla stessa riga. */
    private fun amountBeside(lines: List<Line>, label: Regex): BigDecimal? {
        for (l in lines) {
            val found = label.find(l.text) ?: continue
            val same = regex(AMOUNT).find(l.text, found.range.last + 1)?.value
                ?: lines.filter { it !== l && it.x > l.x && abs(it.y - l.y) <= l.height * 0.7 }
                    .sortedBy { abs(it.y - l.y) }
                    .firstNotNullOfOrNull { regex(AMOUNT).find(it.text)?.value }
            if (same != null) return BigDecimal(same.replace(".", "").replace(',', '.'))
        }
        return null
    }

    private fun total(lines: List<Line>): BigDecimal? {
        amountBeside(lines, regex("""(importo|totale)\s+da\s+pagare|totale\s+(bolletta|fattura)"""))?.let { return it }
        // Enel: l'importo sta da solo sotto "Quanto pago per questa bolletta?"
        val question = lines.firstOrNull { it.text.contains("Quanto pago", true) } ?: return null
        return lines.filter { it.y > question.y }
            .firstNotNullOfOrNull { regex("""^\W*($AMOUNT)\s*€""").find(it.text) }
            ?.let { BigDecimal(it.groupValues[1].replace(".", "").replace(',', '.')) }
    }

    private fun consumption(lines: List<Line>, type: BillType): String? {
        if (type == BillType.ACQUA) {
            return lines.firstNotNullOfOrNull { regex("""\bdi\s+(\d+)\s*metri\s*cubi""").find(it.text) }?.groupValues?.get(1)
        }
        // Solo il consumo del periodo: quello annuo, più in basso, non conta.
        val title = lines.firstOrNull { it.text.contains("Consumo del periodo", true) } ?: return null
        return lines.filter { it.y > title.y }
            .firstNotNullOfOrNull { regex("""^\W*(\d+(?:,\d+)?)\s*k\s*w+\s*h\b""").find(it.text) }
            ?.groupValues?.get(1)
    }

    private fun period(lines: List<Line>): Pair<String, String>? {
        val month = """(${months.joinToString("|")})[a-z]*\.?\s*(\d{4})"""
        lines.firstNotNullOfOrNull { regex("""periodo\s+$month\s*[-–—]\s*$month""").find(it.text) }?.let {
            val (m1, y1, m2, y2) = it.destructured
            fun number(m: String) = months.indexOf(m.lowercase()) + 1
            val start = java.time.LocalDate.of(y1.toInt(), number(m1), 1)
            val end = java.time.YearMonth.of(y2.toInt(), number(m2)).atEndOfMonth()
            return Format.inputDate(start) to Format.inputDate(end)
        }
        val dates = lines.filterNot { it.text.contains("annuo", true) }
            .firstNotNullOfOrNull { regex("""dal\s*$DATE\s*al\s*$DATE""").find(it.text) }?.groupValues ?: return null
        return "${dates[1]}/${dates[2]}/${dates[3]}" to "${dates[4]}/${dates[5]}/${dates[6]}"
    }

    fun parse(pages: List<List<OcrLine>>, type: BillType): Result {
        val all = pages.map(::straighten)
        val total = all.firstNotNullOfOrNull { total(it) }
        val period = all.firstNotNullOfOrNull { period(it) }
        val advances = all.firstNotNullOfOrNull { amountBeside(it, regex("""acconti\s+precedenti""")) }
        val mentioned = all.flatten()
            .any { it.text.contains("conguaglio", true) || it.text.contains("acconti precedenti", true) }

        return Result(
            from = period?.first ?: "",
            to = period?.second ?: "",
            consumption = all.firstNotNullOfOrNull { consumption(it, type) } ?: "",
            total = total?.toPlainString()?.replace('.', ',') ?: "",
            advances = advances?.takeIf { it.signum() < 0 }?.negate()?.toPlainString()?.replace('.', ',') ?: "",
            adjusted = if (advances != null) advances.signum() != 0 else mentioned,
        )
    }
}
