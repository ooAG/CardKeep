package app.cardkeep.domain

import app.cardkeep.data.CardFee
import app.cardkeep.data.Milestone
import app.cardkeep.data.MilestonePeriod
import app.cardkeep.data.Txn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MilestonesTest {
    private val today = LocalDate.of(2026, 12, 3)
    private val fee = CardFee(1, feePaise = 2_500_00, waiverPaise = 3_00_000_00, yearStartMonth = 3, yearStartDay = 14)

    @Test fun cardYear() {
        val w = Milestones.cardYear(fee, today)!!
        assertEquals(LocalDate.of(2026, 3, 14), w.start)
        assertEquals(LocalDate.of(2027, 3, 14), w.end)
        assertEquals(LocalDate.of(2025, 3, 14), Milestones.cardYear(fee, LocalDate.of(2026, 3, 13))!!.start)
    }

    @Test fun quarterAndMonth() {
        val q = Milestone(cardId = 1, name = "Q", targetPaise = 1, period = MilestonePeriod.QUARTER, startEpochDay = 0)
        assertEquals(Window(LocalDate.of(2026, 10, 1), LocalDate.of(2027, 1, 1)), Milestones.window(q, null, today))
        val m = q.copy(period = MilestonePeriod.MONTH)
        assertEquals(Window(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)), Milestones.window(m, null, today))
    }

    @Test fun progressAndPace() {
        val w = Milestones.cardYear(fee, today)!!
        val buys = listOf(LocalDate.of(2026, 2, 1) to 50_000_00L, LocalDate.of(2026, 5, 1) to 1_00_000_00L, LocalDate.of(2026, 9, 1) to 62_400_00L)
        val p = Milestones.progress(3_00_000_00, w, buys, emptyList(), today)
        assertEquals(1_62_400_00, p.spentPaise)
        assertEquals(1_37_600_00, p.left)
        assertFalse(p.onTrack) // 54% spent, ~72% of the year gone
        assertNull(p.reachedOn)
        val done = Milestones.progress(1_50_000_00, w, buys, emptyList(), today)
        assertEquals(LocalDate.of(2026, 9, 1), done.reachedOn)
        assertTrue(done.onTrack)
    }

    @Test fun feeLine() {
        fun t(m: String, credit: Boolean = false) = Txn(cardId = 1, statementId = 1, epochDay = LocalDate.of(2026, 3, 14).toEpochDay(), merchant = m, amountPaise = 2_500_00, isCredit = credit, categoryId = null, dedupeKey = m)
        assertEquals(2_500_00L, Milestones.feeCharged(1, listOf(t("ANNUAL FEE"), t("IGST ON ANNUAL FEE")))?.amountPaise)
        assertNull(Milestones.feeCharged(1, listOf(t("ANNUAL FEE REVERSAL", credit = true), t("GST ON MEMBERSHIP FEE"))))
        assertEquals(2_950_00L, Milestones.withGst(2_500_00))
    }
}
