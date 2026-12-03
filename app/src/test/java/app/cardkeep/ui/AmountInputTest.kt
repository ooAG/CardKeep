package app.cardkeep.ui

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class AmountInputTest {
    private fun shown(s: String) = IndianGrouping.filter(AnnotatedString(s)).text.text

    @Test fun clean() {
        assertEquals("125000", cleanAmount("1,25,000"))
        assertEquals("12.56", cleanAmount("12.5.6")) // a second point is ignored
        assertEquals("12.34", cleanAmount("12.345"))
        assertEquals("0.5", cleanAmount(".5"))
        assertEquals("7", cleanAmount("007"))
        assertEquals("", cleanAmount("abc"))
    }

    @Test fun grouping() {
        assertEquals("999", shown("999"))
        assertEquals("1,000", shown("1000"))
        assertEquals("1,00,000", shown("100000"))
        assertEquals("12,34,567.5", shown("1234567.5"))
        assertEquals("1,00,00,000", shown("10000000"))
    }

    @Test fun cursor() {
        val t = IndianGrouping.filter(AnnotatedString("100000"))
        assertEquals(8, t.offsetMapping.originalToTransformed(6))
        assertEquals(2, t.offsetMapping.originalToTransformed(1)) // "1," then the cursor
        assertEquals(1, t.offsetMapping.transformedToOriginal(2))
        assertEquals(6, t.offsetMapping.transformedToOriginal(8))
    }
}
