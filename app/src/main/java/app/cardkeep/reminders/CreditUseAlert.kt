package app.cardkeep.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.cardkeep.CardsApp
import app.cardkeep.MainActivity
import app.cardkeep.R
import app.cardkeep.data.Card
import app.cardkeep.data.isCredit
import app.cardkeep.domain.Dates
import app.cardkeep.domain.Money
import app.cardkeep.ui.UnbilledPeriod
import app.cardkeep.ui.netSpent
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * A heads-up when a credit card's use passes 30% of its limit before its statement is made: the balance
 * on the statement is what credit bureaus see, so there's still time to pay some of it down. Once per
 * cycle per card.
 */
object CreditUseAlert {
    private const val SHARE = 0.30
    private const val PREFS = "credit_use_alerts"

    /** In use on [card]: an unpaid bill plus what's been spent since the last statement. */
    suspend fun inUse(app: CardsApp, card: Card): Pair<Long, UnbilledPeriod> {
        val statements = app.repo.ledger.statements.first().filter { it.cardId == card.id }
        val period = UnbilledPeriod.of(card, statements.maxOfOrNull { it.statementEpochDay })
        val spent = netSpent(app.repo.spendLog.spends.first().filter { it.cardId == card.id && it.epochDay > period.afterDay })
        val cw = app.repo.cardWithDue(card.id)
        val bill = if (cw != null && !(card.billingSet && cw.due.lastCyclePaid)) card.outstandingPaise else 0L
        return (bill + spent.coerceAtLeast(0)) to period
    }

    /** Checks [card] after a spend is logged; notifies the first time this cycle it's over the line. */
    suspend fun check(context: Context, app: CardsApp, card: Card) {
        if (!card.isCredit || card.limitPaise <= 0) return
        val (used, period) = inUse(app, card)
        if (used < card.limitPaise * SHARE) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = "${card.id}:${period.start.toEpochDay()}"
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()
        show(context, card, used, period.end)
    }

    private fun show(context: Context, card: Card, used: Long, statementOn: LocalDate?) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val pct = (used * 100 / card.limitPaise).toInt()
        val open = PendingIntent.getActivity(
            context, 3,
            Intent(context, MainActivity::class.java)
                .setData(Uri.parse("cards://card/${card.id}"))
                .putExtra(Notifications.EXTRA_OPEN_CARD, card.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // "Regalia Gold is at 34% of its limit" / "₹68,000 of ₹2,00,000. Paying some before 14 Dec keeps your statement lower."
        val text = "${Money.inr(used)} of ${Money.inr(card.limitPaise)}." +
            (statementOn?.let { " Paying some before ${Dates.short(it)} keeps your statement lower." } ?: "")
        val n = NotificationCompat.Builder(context, Notifications.CHANNEL_SPENDS)
            .setSmallIcon(R.drawable.ic_stat_card)
            .setColor(card.color.toInt())
            .setContentTitle("${card.nickname} is at $pct% of its limit")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify((card.id % 100_000).toInt() + 400_000, n)
    }
}
