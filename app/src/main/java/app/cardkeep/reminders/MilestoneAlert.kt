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
import app.cardkeep.domain.Dates
import app.cardkeep.domain.Milestones
import app.cardkeep.domain.Money
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Milestone nudges after a spend is logged, each at most once per window: 75% of the way, a month left
 * on the fee waiver while still short, and reached.
 */
object MilestoneAlert {
    private const val PREFS = "milestone_alerts"

    suspend fun check(context: Context, app: CardsApp, card: Card) {
        val dao = app.db.milestones()
        val fee = dao.fees().firstOrNull { it.cardId == card.id }
        val milestones = dao.milestones().filter { it.cardId == card.id }
        if ((fee == null || fee.lifetimeFree || fee.waiverPaise == null) && milestones.isEmpty()) return
        val statements = app.repo.ledger.statements.first()
        val purchases = Milestones.purchases(card.id, app.repo.ledger.allTxns(), app.repo.spendLog.spends.first(), statements)
        val today = LocalDate.now()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun once(key: String): Boolean = !prefs.getBoolean(key, false).also { if (!it) prefs.edit().putBoolean(key, true).apply() }

        val waiver = fee?.waiverPaise?.takeIf { !fee.lifetimeFree && it > 0 }
        val year = fee?.let { Milestones.cardYear(it, today) }
        if (waiver != null && year?.end != null) {
            val p = Milestones.progress(waiver, year, purchases, statements, today)
            val end = Dates.short(year.end)
            val feeText = fee.feePaise?.let { " the ${Money.inr(it)} fee" } ?: " the fee"
            val key = "${card.id}:fee:${year.start}"
            when {
                p.reached -> if (once("$key:done")) show(context, card, 1, "${card.nickname}: annual fee waived", "You've spent ${Money.inr(p.spentPaise)} this card year.")
                ChronoUnit.DAYS.between(today, year.end) <= 31 -> if (once("$key:month"))
                    show(context, card, 2, "${card.nickname}: a month left for the fee waiver", "Spend ${Money.inr(p.left)} more by $end to skip$feeText.")
                p.share >= 0.75f -> if (once("$key:75"))
                    show(context, card, 3, "${card.nickname}: 75% to the fee waiver", "${Money.inr(p.left)} more by $end skips$feeText.")
            }
        }

        for (m in milestones) {
            val w = Milestones.window(m, fee, today)
            val p = Milestones.progress(m.targetPaise, w, purchases, statements, today)
            val key = "${card.id}:m${m.id}:${w.start}"
            when {
                p.reached -> if (once("$key:done")) show(
                    context, card, 10 + m.id.toInt(), "${card.nickname}: ${m.name} reached",
                    m.reward.takeIf { it.isNotBlank() }?.let { "$it unlocked." } ?: "You've spent ${Money.inr(p.spentPaise)}.",
                )
                p.share >= 0.75f && w.end != null -> if (once("$key:75")) show(
                    context, card, 10 + m.id.toInt(), "${card.nickname}: 75% to ${m.name}",
                    "${Money.inr(p.left)} more by ${Dates.short(w.end.minusDays(1))}.",
                )
            }
        }
    }

    private fun show(context: Context, card: Card, slot: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 4,
            Intent(context, MainActivity::class.java)
                .setData(Uri.parse("cards://card/${card.id}"))
                .putExtra(Notifications.EXTRA_OPEN_CARD, card.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, Notifications.CHANNEL_SPENDS)
            .setSmallIcon(R.drawable.ic_stat_card)
            .setColor(card.color.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(500_000 + (card.id % 1000).toInt() * 100 + slot % 100, n)
    }
}
