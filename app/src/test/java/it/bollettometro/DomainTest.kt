package it.bollettometro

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

    @Test fun letturaDellaFoto() {
        val r = BillParser.parse(
            "Periodo dal 01/10/2026 al 30/11/2026\nConsumo del periodo 600 kWh\nTotale da pagare € 1.180,00",
            BillType.LUCE,
        )
        assertEquals(BillParser.Result("01/10/2026", "30/11/2026", "", "600", "1180,00"), r)
        assertEquals(BillParser.Result(), BillParser.parse("niente di utile", BillType.ACQUA))
    }

    @Test fun scherzo() {
        assertEquals("fede", Joke.key("  Fede! "))
        assertEquals("fede", Joke.key("Federico"))
        assertNull(Joke.key("nessuno"))
    }
}
