package app.cardkeep.domain

import app.cardkeep.data.Payment
import app.cardkeep.data.Statement
import java.time.LocalDate

object Streak {
    /**
     * Bills paid on time in a row, newest first: each statement whose due date has passed and that had
     * something to pay counts if a payment for it was made on or before the due date. A bill paid late or
     * not at all ends the run. Bills not yet due, and statements with nothing to pay, are skipped.
     */
    fun onTime(cardId: Long, statements: List<Statement>, payments: List<Payment>, today: LocalDate = LocalDate.now()): Int {
        val paid = payments.filter { it.cardId == cardId }.groupBy { it.dueEpochDay }
        val bills = statements
            .filter { it.cardId == cardId && it.dueEpochDay != null && it.dueEpochDay < today.toEpochDay() && (it.totalDuePaise ?: 1) > 0 }
            .sortedByDescending { it.dueEpochDay }
            .distinctBy { it.dueEpochDay }
        var n = 0
        for (b in bills) {
            val due = b.dueEpochDay!!
            if (paid[due].orEmpty().any { it.paidOnEpochDay <= due }) n++ else break
        }
        return n
    }
}
