package it.bollettometro

import it.bollettometro.data.*
import it.bollettometro.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class DomainTest {
    private fun n(s: String) = BigDecimal(s)

    @Test fun esempioDelMock() {
        val a = Calc.share(Calc.consumption(n("1240"), n("1362"))!!, n("0.22"))
        val b = Calc.share(Calc.consumption(n("873"), n("951"))!!, n("0.22"))
        assertEquals(n("26.84"), a)
        assertEquals(n("17.16"), b)
        assertEquals(n("136.00"), Calc.mainHouse(n("180.00"), listOf(a, b)))
    }

    @Test fun arrotondaMetaPerEccesso() {
        assertEquals(n("0.13"), Calc.share(n("1"), n("0.125")))
        assertEquals(n("1.01"), Calc.share(n("1"), n("1.005")))
    }

    @Test fun letturaMinoreRifiutata() {
        assertNull(Calc.consumption(n("10"), n("9.999")))
        assertEquals(0, Calc.consumption(n("10"), n("10"))!!.signum())
    }

    @Test fun quoteSopraIlTotale() {
        assertTrue(Calc.mainHouse(n("10"), listOf(n("8"), n("3"))).signum() < 0)
    }

    @Test fun numeriItaliani() {
        assertEquals(n("1240.5"), Format.parseNumber("1.240,5"))
        assertEquals(n("0.22"), Format.parseNumber("0.22"))
        assertNull(Format.parseNumber("abc"))
        assertNull(Format.parseNumber("-3"))
        assertEquals("1.180,00 €", Format.money(n("1180")))
        assertEquals("1240", Format.number(n("1240")))
        assertEquals("0,22", Format.price(n("0.22")))
    }

    @Test fun date() {
        assertEquals("01/10/2026", Format.maskDate("01102026"))
        assertNull(Format.parseDate("31/02/2026"))
        assertEquals("ott – nov 2026", Format.monthRange(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 30), true))
        assertEquals(LocalDate.of(2027, 1, 8), Calc.dueDate(LocalDate.of(2026, 10, 8), BillType.ACQUA))
    }

    @Test fun messaggioWhatsapp() {
        assertEquals(
            "Ciao! Bolletta luce dal 01/10 al 30/11/2026.\nConsumo: 122 kWh x 0,22 = 26,84 €",
            Format.whatsappText(
                BillType.LUCE, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 30), n("122"), n("0.22"), n("26.84")
            ),
        )
        assertEquals("393331234567", Format.waNumber("333 123 4567"))
        assertEquals("393331234567", Format.waNumber("+39 333 1234567"))
        assertEquals("393331234567", Format.waNumber("0039 3331234567"))
    }

    private fun line(text: String, left: Int, top: Int) = OcrLine(text, left, top, left + text.length * 10, top + 24)

    // Stessa impaginazione delle bollette vere, con numeri inventati e nessun dato personale.
    @Test fun fotoLuce() {
        val page = listOf(
            line("Periodo AGO. 2026- SET. 2026 - spesa per l'energia", 130, 500),
            line("Consumo del periodo", 800, 580),
            line("Quanto pago per questa bolletta?", 150, 600),
            line("250 kwWh", 780, 640),
            line("150,00 €", 150, 670),
            line("Consumo annuo (dal 01.12.2025 al 30.09.2026)", 800, 750),
            line("1.900 kWh", 1300, 830),
        )
        assertEquals(
            BillParser.Result("01/08/2026", "30/09/2026", "250", "150,00"),
            BillParser.parse(listOf(page), BillType.LUCE),
        )
    }

    @Test fun fotoAcquaConConguaglio() {
        val page = listOf(
            line("€ 550,00", 420, 576),
            line("IMPORTO DA PAGARE", 110, 582),
            line("Periodo dal 05/08/2025 al 20/11/2026 - Conguaglio e Acconto", 760, 790),
            line("-1.500,00", 1220, 975),
            line("Acconti precedenti e rettifiche", 765, 982),
            line("0,00", 1245, 997),
            line("Iva vendite 10%", 770, 1103),
            line("Il consumo dal 05.08.25 al 20.11,26 è di 500 metri cubi", 47, 1620),
        )
        assertEquals(
            BillParser.Result("05/08/2025", "20/11/2026", "500", "550,00", advances = "1500,00", adjusted = true),
            BillParser.parse(listOf(page), BillType.ACQUA),
        )
        // Acconti non leggibili: il prezzo resta da scrivere a mano.
        val unread = BillParser.parse(listOf(page.filterNot { it.text == "-1.500,00" || it.text == "0,00" }), BillType.ACQUA)
        assertEquals("" to true, unread.advances to unread.adjusted)
    }

    @Test fun fotoIlleggibile() {
        assertEquals(BillParser.Result(), BillParser.parse(listOf(listOf(line("niente", 0, 0))), BillType.ACQUA))
    }

    @Test fun siRipartedallUltimaLetturaInserita() {
        fun bill(id: Long, toDay: Long, reading: String) = BillWithShares(
            Bill(id, BillType.ACQUA, 0, toDay, 0, "0", "0", "0"),
            listOf(Share(0, id, 7, "A", "0", reading, "0", "0")),
        )
        // La seconda inserita ha un periodo più vecchio: vale comunque la sua lettura.
        val bills = listOf(bill(1, 200, "500"), bill(2, 100, "530"))
        assertEquals(n("530"), bills.lastReading(7, BillType.ACQUA))
        assertNull(bills.lastReading(7, BillType.LUCE))
    }

    @Test fun prezzoCalcolato() {
        assertEquals(n("0.600"), Calc.unitPrice(n("150"), n("250")))
        assertEquals(n("4.400"), Calc.unitPrice(n("550"), n("500"), n("1500")))
        assertNull(Calc.unitPrice(n("150"), n("0")))
        // Conguaglio senza acconti scritti: niente prezzo sbagliato.
        val draft = BillDraft(type = BillType.ACQUA, total = "550", consumption = "500", adjusted = true)
        assertNull(draft.price)
        assertEquals(n("4.400"), draft.copy(advances = "1.500,00").price)
    }

    @Test fun scherzo() {
        assertEquals("fede", Joke.key("  Fede! "))
        assertEquals("fede", Joke.key("Federico"))
        assertNull(Joke.key("nessuno"))
    }
}
