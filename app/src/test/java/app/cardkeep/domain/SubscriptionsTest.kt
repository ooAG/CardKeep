package app.cardkeep.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SubscriptionsTest {
    private val today = LocalDate.of(2026, 12, 3)
    private fun on(m: Int, d: Int, y: Int = 2026) = LocalDate.of(y, m, d).toEpochDay()

    @Test fun monthly() {
        val c = listOf(
            Charge(on(9, 12), "NETFLIX.COM MUMBAI IN", 649_00),
            Charge(on(10, 12), "NETFLIX.COM MUMBAI IN", 649_00),
            Charge(on(11, 12), "NETFLIX.COM MUMBAI IN", 649_00),
            Charge(on(11, 13), "Netflix.com", 649_00), // the same charge from an alert
            Charge(on(11, 20), "SWIGGY BANGALORE", 412_00),
            Charge(on(11, 28), "SWIGGY BANGALORE", 380_00),
        )
        val subs = Subscriptions.find(c, today)
        assertEquals(1, subs.size)
        assertEquals("Netflix", subs[0].name)
        assertEquals(LocalDate.of(2026, 12, 12), subs[0].next)
        assertTrue(subs[0].monthly)
    }

    @Test fun yearlyAndStopped() {
        val yearly = listOf(Charge(on(12, 20, 2025), "AMAZON PRIME", 1_499_00), Charge(on(12, 18, 2024), "AMAZON PRIME", 1_499_00))
        assertEquals(1, Subscriptions.find(yearly, today).size)
        // Last monthly charge in July: it's stopped.
        val stopped = listOf(Charge(on(5, 2), "SPOTIFY", 119_00), Charge(on(6, 2), "SPOTIFY", 119_00), Charge(on(7, 2), "SPOTIFY", 119_00))
        assertEquals(0, Subscriptions.find(stopped, today).size)
    }
}
