package app.cardkeep.domain

import app.cardkeep.ingest.Categorizer
import java.time.LocalDate
import kotlin.math.abs

/** A charge as seen on a statement or in a logged spend. */
data class Charge(val epochDay: Long, val merchant: String, val amountPaise: Long)

/** A repeating charge: who, roughly how much, how often, and when the next one should land. */
data class Subscription(val name: String, val amountPaise: Long, val everyDays: Int, val next: LocalDate) {
    val monthly get() = everyDays < 60
}

object Subscriptions {
    /**
     * Repeating charges among [charges] (one card's purchases). The same merchant, at a near-monthly gap
     * (26-35 days, at least 3 times) or a yearly one (350-380 days, at least twice), for amounts within
     * 15% of their middle value. One that's missed its next date by more than half a period has stopped
     * and isn't listed. The same purchase from a statement and an alert counts once.
     */
    fun find(charges: List<Charge>, today: LocalDate = LocalDate.now()): List<Subscription> =
        charges.filter { it.amountPaise > 0 }
            .groupBy { Categorizer.merchantKey(it.merchant) }
            .mapNotNull { (_, list) -> repeating(dedupe(list.sortedBy { it.epochDay }), today) }
            .sortedBy { it.next }

    /** Within 3 days and the same amount: one charge seen twice. */
    private fun dedupe(sorted: List<Charge>): List<Charge> {
        val out = mutableListOf<Charge>()
        for (c in sorted) {
            val last = out.lastOrNull()
            if (last != null && c.epochDay - last.epochDay <= 3 && abs(c.amountPaise - last.amountPaise) <= last.amountPaise / 50) continue
            out += c
        }
        return out
    }

    private fun repeating(list: List<Charge>, today: LocalDate): Subscription? {
        if (list.size < 2) return null
        val gaps = list.zipWithNext { a, b -> (b.epochDay - a.epochDay).toInt() }
        val recent = gaps.takeLast(3)
        val every = when {
            list.size >= 3 && recent.size >= 2 && recent.all { it in 26..35 } -> recent.sorted()[recent.size / 2]
            recent.last() in 350..380 -> recent.last()
            else -> return null
        }
        val amounts = list.takeLast(recent.size + 1).map { it.amountPaise }.sorted()
        val middle = amounts[amounts.size / 2]
        if (amounts.any { abs(it - middle) > middle * 15 / 100 }) return null
        val last = list.last()
        // Billed on a date of the month (or year), so the next one falls on the same date, not N days on.
        val lastDay = LocalDate.ofEpochDay(last.epochDay)
        val next = if (every < 60) lastDay.plusMonths(1) else lastDay.plusYears(1)
        if (today.toEpochDay() - next.toEpochDay() > every / 2) return null
        return Subscription(display(last.merchant), last.amountPaise, every, next)
    }

    /** "NETFLIX.COM MUMBAI IN" -> "Netflix": the merchant key, in title case. */
    private fun display(merchant: String) =
        Categorizer.merchantKey(merchant).split(' ').joinToString(" ") { w -> w.replaceFirstChar(Char::uppercase) }
}
