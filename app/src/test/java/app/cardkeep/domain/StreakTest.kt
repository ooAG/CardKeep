package app.cardkeep.domain

import app.cardkeep.data.Payment
import app.cardkeep.data.Statement
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakTest {
    private val today = LocalDate.of(2026, 12, 3)
    private fun day(m: Int, d: Int) = LocalDate.of(2026, m, d).toEpochDay()
    private fun bill(due: Long, total: Long = 10_000_00) = Statement(
        cardId = 1, statementEpochDay = due - 20, periodStartEpochDay = null, dueEpochDay = due, totalDuePaise = total,
        minDuePaise = null, openingPaise = null, debitsPaise = 0, creditsPaise = 0, status = "ok",
        sourceMsgId = "", fileHash = "$due", parser = "", rawText = "",
    )
    private fun paid(due: Long, on: Long) = Payment(cardId = 1, dueEpochDay = due, paidOnEpochDay = on, amountPaise = 10_000_00)

    @Test fun countsOnTimeRunFromNewest() {
        val bills = listOf(bill(day(8, 5)), bill(day(9, 5)), bill(day(10, 5)), bill(day(11, 5)), bill(day(12, 20)))
        val pays = listOf(paid(day(8, 5), day(8, 9)), paid(day(9, 5), day(9, 1)), paid(day(10, 5), day(10, 5)), paid(day(11, 5), day(11, 2)))
        // Dec bill not due yet; Nov, Oct, Sep on time; Aug late.
        assertEquals(3, Streak.onTime(1, bills, pays, today))
    }

    @Test fun unpaidBreaksAndNothingDueIsSkipped() {
        val bills = listOf(bill(day(10, 5)), bill(day(11, 5), total = 0))
        assertEquals(0, Streak.onTime(1, bills, emptyList(), today))
        assertEquals(1, Streak.onTime(1, bills, listOf(paid(day(10, 5), day(10, 4))), today))
    }
}
