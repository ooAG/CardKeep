package app.cardkeep.ui

import androidx.compose.runtime.compositionLocalOf
import app.cardkeep.data.Card
import app.cardkeep.data.Spend
import app.cardkeep.data.Statement
import app.cardkeep.data.isCredit
import app.cardkeep.ingest.TxnKind
import java.time.LocalDate

/**
 * What a card has spent in its current period: since the last statement closed (credit cards with a cycle),
 * or this calendar month (debit, prepaid, or no cycle set). [label] says which, for the card face.
 */
data class PeriodSpend(val period: UnbilledPeriod, val spentPaise: Long, val count: Int, val isCredit: Boolean) {
    val billed get() = isCredit && period.isCycle
    val label get() = if (billed) "Spent this cycle" else "Spent this month"
}

/** Every card's current-period spend, by card id. Set once near the top so the card face, home and detail agree. */
val LocalPeriodSpends = compositionLocalOf<Map<Long, PeriodSpend>> { emptyMap() }

/**
 * Current-period spend for each card that has any logged spends, or every card when [tracking] is on.
 * Cards with neither are left out, so nothing shows a meaningless ₹0.
 */
fun periodSpends(cards: List<Card>, spends: List<Spend>, statements: List<Statement>, tracking: Boolean, today: LocalDate = LocalDate.now()): Map<Long, PeriodSpend> {
    val byCard = spends.groupBy { it.cardId }
    val lastStatement = statements.groupBy { it.cardId }.mapValues { (_, s) -> s.maxOf { it.statementEpochDay } }
    return cards.filter { it.archivedAt == null && (tracking || byCard.containsKey(it.id)) }.associate { c ->
        val period = UnbilledPeriod.of(c, lastStatement[c.id], today)
        val inPeriod = byCard[c.id].orEmpty().filter { it.epochDay > period.afterDay }
        c.id to PeriodSpend(
            period,
            netSpent(inPeriod).coerceAtLeast(0),
            inPeriod.count { TxnKind.spendSign(it.kind, it.isCredit) > 0 },
            c.isCredit,
        )
    }
}
