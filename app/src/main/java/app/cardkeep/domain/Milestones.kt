package app.cardkeep.domain

import app.cardkeep.data.CardFee
import app.cardkeep.data.Milestone
import app.cardkeep.data.MilestonePeriod
import app.cardkeep.data.Spend
import app.cardkeep.data.Statement
import app.cardkeep.data.Txn
import app.cardkeep.ingest.TxnKind
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit

/** A stretch of days, [start] inclusive to [end] exclusive (null: open-ended). */
data class Window(val start: LocalDate, val end: LocalDate?) {
    operator fun contains(d: LocalDate) = !d.isBefore(start) && (end == null || d.isBefore(end))
}

/** How a spend target stands in its current window. */
data class Progress(
    val spentPaise: Long,
    val targetPaise: Long,
    val window: Window,
    /** Share of the window gone by today (0 for open-ended). */
    val elapsed: Float,
    /** The day spending reached the target, if it has. */
    val reachedOn: LocalDate?,
    /** Statements found in the window so far, and how many there should be by now. */
    val statements: Int,
    val statementsDue: Int,
) {
    val share get() = if (targetPaise <= 0) 0f else (spentPaise.toFloat() / targetPaise).coerceIn(0f, 1f)
    val left get() = (targetPaise - spentPaise).coerceAtLeast(0)
    val reached get() = reachedOn != null
    /** At or ahead of where spending needs to be by today to finish on time. */
    val onTrack get() = reached || spentPaise >= targetPaise * elapsed
    val daysLeft get(): Long? = window.end?.let { ChronoUnit.DAYS.between(LocalDate.now(), it) }
}

/** The annual fee as found on a statement line. */
data class FeeCharge(val amountPaise: Long, val on: LocalDate)

object Milestones {
    /** The card year that contains [today], from the fee's anniversary. */
    fun cardYear(fee: CardFee, today: LocalDate = LocalDate.now()): Window? {
        val m = fee.yearStartMonth ?: return null
        val d = fee.yearStartDay ?: return null
        val md = MonthDay.of(m, d.coerceIn(1, java.time.YearMonth.of(2024, m).lengthOfMonth()))
        var start = md.atYear(today.year)
        if (start.isAfter(today)) start = md.atYear(today.year - 1)
        return Window(start, md.atYear(start.year + 1))
    }

    /** The window a milestone counts in today: this month, this quarter, the card year (or calendar year), or since it was set up. */
    fun window(m: Milestone, fee: CardFee?, today: LocalDate = LocalDate.now()): Window = when (m.period) {
        MilestonePeriod.MONTH -> today.withDayOfMonth(1).let { Window(it, it.plusMonths(1)) }
        MilestonePeriod.QUARTER -> LocalDate.of(today.year, (today.monthValue - 1) / 3 * 3 + 1, 1).let { Window(it, it.plusMonths(3)) }
        MilestonePeriod.YEAR -> fee?.let { cardYear(it, today) } ?: LocalDate.of(today.year, 1, 1).let { Window(it, it.plusYears(1)) }
        else -> Window(LocalDate.ofEpochDay(m.startEpochDay), null)
    }

    /**
     * Purchases on one card as (day, signed amount): statement lines up to the latest statement (spends
     * plus, refunds minus; fees, interest and payments left out), then logged spends after it, so nothing
     * counts twice.
     */
    fun purchases(cardId: Long, txns: List<Txn>, spends: List<Spend>, statements: List<Statement>): List<Pair<LocalDate, Long>> {
        val lastStatement = statements.filter { it.cardId == cardId }.maxOfOrNull { it.statementEpochDay } ?: Long.MIN_VALUE
        val fromStatements = txns.filter { it.cardId == cardId }.mapNotNull { t ->
            when (t.kind) {
                TxnKind.SPEND -> if (t.isCredit) -t.amountPaise else t.amountPaise
                TxnKind.REFUND -> -t.amountPaise
                else -> null
            }?.let { LocalDate.ofEpochDay(t.epochDay) to it }
        }
        val fromAlerts = spends.filter { it.cardId == cardId && it.currency == "INR" && it.epochDay > lastStatement && it.kind != TxnKind.FEE }
            .mapNotNull { s -> TxnKind.spendSign(s.kind, s.isCredit).takeIf { it != 0 }?.let { LocalDate.ofEpochDay(s.epochDay) to it * s.amountPaise } }
        return (fromStatements + fromAlerts).sortedBy { it.first }
    }

    /** Spending towards [targetPaise] within [w]. */
    fun progress(
        targetPaise: Long, w: Window, purchases: List<Pair<LocalDate, Long>>, statements: List<Statement>, today: LocalDate = LocalDate.now(),
    ): Progress {
        var total = 0L
        var reachedOn: LocalDate? = null
        for ((day, amount) in purchases) {
            if (day !in w) continue
            total += amount
            if (reachedOn == null && targetPaise > 0 && total >= targetPaise) reachedOn = day
        }
        val until = w.end?.let { minOf(it, today) } ?: today
        val elapsed = w.end?.let {
            (ChronoUnit.DAYS.between(w.start, today).toFloat() / ChronoUnit.DAYS.between(w.start, it).coerceAtLeast(1)).coerceIn(0f, 1f)
        } ?: 0f
        val due = ChronoUnit.MONTHS.between(w.start, until).toInt().coerceAtLeast(0)
        val have = statements.count { val d = LocalDate.ofEpochDay(it.statementEpochDay); !d.isBefore(w.start) && d.isBefore(until) }
        return Progress(total.coerceAtLeast(0), targetPaise, w, elapsed, reachedOn, have, due)
    }

    private val feeLine = Regex("(?i)\\b(annual|membership|renewal|joining)\\b.{0,12}\\bfee")
    private val notFee = Regex("(?i)reversal|waiv|refund|gst|igst|cgst|sgst|tax")

    /** The newest annual fee charged on one card's statements. */
    fun feeCharged(cardId: Long, txns: List<Txn>): FeeCharge? =
        txns.filter { it.cardId == cardId && !it.isCredit && feeLine.containsMatchIn(it.merchant) && !notFee.containsMatchIn(it.merchant) }
            .maxByOrNull { it.epochDay }?.let { FeeCharge(it.amountPaise, LocalDate.ofEpochDay(it.epochDay)) }

    /** GST on a fee: 18%, as banks add it. */
    fun withGst(feePaise: Long) = feePaise + feePaise * 18 / 100
}
