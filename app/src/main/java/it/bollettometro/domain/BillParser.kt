package it.bollettometro.domain

/** Cerca i dati nel testo letto dalla foto. Ciò che non è chiaro resta vuoto: si conferma sempre a mano. */
object BillParser {
    data class Result(
        val from: String = "", val to: String = "", val price: String = "",
        val consumption: String = "", val total: String = "",
    )

    private const val DATE = """(\d{2})[./-](\d{2})[./-](\d{4})"""
    private const val MONEY = """(\d{1,3}(?:\.\d{3})*,\d{2}|\d+,\d{2})"""

    fun parse(text: String, type: BillType): Result {
        val flat = text.replace(Regex("""\s+"""), " ")
        val unit = if (type == BillType.LUCE) "kwh" else """(?:m³|m3|mc|smc)"""
        fun find(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE).find(flat)

        val period = find("""dal\s*$DATE\s*al\s*$DATE""")?.groupValues
        val total = find("""(?:totale\s+(?:da\s+pagare|bolletta|fattura)|importo\s+da\s+pagare)\D{0,30}?$MONEY""")
        val price = find("""(?:€|euro)\s*/\s*$unit\D{0,15}?(\d+,\d{2,6})""")
        val consumption = find("""consum[oi]\D{0,40}?(\d+(?:,\d+)?)\s*$unit\b""")

        return Result(
            from = period?.let { "${it[1]}/${it[2]}/${it[3]}" } ?: "",
            to = period?.let { "${it[4]}/${it[5]}/${it[6]}" } ?: "",
            price = price?.groupValues?.get(1) ?: "",
            consumption = consumption?.groupValues?.get(1) ?: "",
            total = total?.groupValues?.get(1)?.replace(".", "") ?: "",
        )
    }
}
