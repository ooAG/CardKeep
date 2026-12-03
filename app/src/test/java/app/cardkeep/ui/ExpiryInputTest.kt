package app.cardkeep.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpiryInputTest {
    @Test fun monthFirstDigit() {
        assertEquals("03", expiryDigits("3"))
        assertEquals("039", expiryDigits("39"))
        assertEquals("1", expiryDigits("1"))
        assertEquals("0", expiryDigits("0"))
    }

    @Test fun secondDigit() {
        assertEquals("12", expiryDigits("12"))
        assertEquals("10", expiryDigits("10"))
        assertEquals("013", expiryDigits("13"))
        assertEquals("0", expiryDigits("00"))
    }

    @Test fun full() {
        assertEquals("0828", expiryDigits("0828"))
        assertEquals("1129", expiryDigits("11/29"))
        assertEquals("0829", expiryDigits("8291"))
    }
}
