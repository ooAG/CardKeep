package app.cardkeep.ui

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class InputFormatTest {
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

    private fun grouped(v: String, net: String?) = cardGroups(net).filter(AnnotatedString(v)).text.text

    @Test fun cardNumbers() {
        assertEquals("4111 1111 1111 1111", grouped("4111111111111111", "Visa"))
        assertEquals("3782 822463 10005", grouped("378282246310005", "Amex"))
        assertEquals("3782 82", grouped("378282", "Amex"))
        assertEquals(15, cardLength("Amex"))
    }

    @Test fun pan() {
        assertEquals("ABCDE1234F", cleanPan("abcde1234f"))
        assertEquals("ABCDE1234F", cleanPan("ABCDE 1234 F"))
        assertEquals("ABC", cleanPan("AB1C"))
        assertEquals("ABCDE12", cleanPan("ABCDE12X"))
    }

    @Test fun appPassword() {
        assertEquals("abcdefghijklmnop", cleanAppPassword("abcd efgh ijkl mnop"))
    }

    private fun typed(text: String, cursor: Int = text.length) =
        androidx.compose.ui.text.input.TextFieldValue(text, androidx.compose.ui.text.TextRange(cursor))

    @Test fun cursorFollowsGrowth() {
        // Typing 5 into an empty expiry: "05", cursor after the 5 (shown after the slash).
        val e = formatEdit(typed("5"), ::expiryDigits)
        assertEquals("05", e.text)
        assertEquals(2, e.selection.end)
        assertEquals(3, ExpirySlash.filter(AnnotatedString(e.text)).offsetMapping.originalToTransformed(e.selection.end))
        // "." on an empty amount: "0.", cursor after the point.
        val a = formatEdit(typed("."), ::cleanAmount)
        assertEquals("0.", a.text)
        assertEquals(2, a.selection.end)
        // Typing in the middle keeps the cursor there.
        val m = formatEdit(typed("1250", 2), ::cleanAmount)
        assertEquals(2, m.selection.end)
    }
}
