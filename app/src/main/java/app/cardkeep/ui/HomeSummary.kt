package app.cardkeep.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cardkeep.data.isCredit
import app.cardkeep.domain.CardWithDue
import app.cardkeep.domain.Dates
import app.cardkeep.domain.Money
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** A credit card with a bill out that isn't paid yet. */
internal val CardWithDue.openBill: Boolean
    get() = card.isCredit && card.outstandingPaise > 0 && !(card.billingSet && due.lastCyclePaid)

/**
 * Cards due on one date. [billed]: open bills, amounts are what's owed. Otherwise next bills (all paid),
 * amounts are what's been spent towards them so far, or null when spends aren't tracked.
 */
private class DueGroup(val date: LocalDate, val days: Long, val cards: List<Pair<CardWithDue, Long?>>, val billed: Boolean) {
    val total: Long? = if (cards.any { it.second == null }) null else cards.sumOf { it.second ?: 0L }
}

/**
 * Home's hero. Bills open: what's to pay. All paid: what isn't billed yet (or just "All paid" when
 * spends aren't tracked). Under it, one pill per due date; tapping one lists its cards. Then the credit
 * limit in use, split by card. Only the pill row scrolls, and only sideways, so the page's vertical
 * scroll that spreads the card stack is untouched.
 */
@Composable
internal fun HomeSummary(credit: List<CardWithDue>, onOpen: (Long) -> Unit, onSpends: () -> Unit) {
    val spends = LocalPeriodSpends.current
    val open = credit.filter { it.openBill }
    val billed = open.isNotEmpty()
    val groups = (if (billed) open else credit)
        .filter { it.card.billingSet }
        .groupBy { it.due.dueDate }
        .map { (date, cs) ->
            val rows = cs.map { cw -> cw to if (billed) cw.card.outstandingPaise else spends[cw.card.id]?.spentPaise }
            DueGroup(date, cs.first().due.daysLeft, rows.sortedByDescending { it.second ?: 0L }, billed)
        }
        .sortedBy { it.date }
    val unbilled = credit.mapNotNull { spends[it.card.id] }.filter { it.billed }
    val unbilledPaise = unbilled.sumOf { it.spentPaise }
    var openDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val picked = groups.firstOrNull { it.date.toEpochDay() == openDay }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Panel(Modifier.padding(horizontal = Gutter), padded = false) {
        // Read as one: "To pay, ₹53,462, ₹16,072 not billed yet" (the View spends button stays its own stop).
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp).semantics(mergeDescendants = true) { heading() }) {
            when {
                billed -> {
                    Text("To pay", style = MaterialTheme.typography.labelLarge, color = muted)
                    Text(Money.inr(open.sumOf { it.card.outstandingPaise }), style = MaterialTheme.typography.displaySmall.tabular)
                    if (unbilledPaise > 0) Text(
                        "${Money.inr(unbilledPaise)} not billed yet", style = MaterialTheme.typography.bodyMedium, color = muted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                unbilled.isNotEmpty() -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Not billed yet", style = MaterialTheme.typography.labelLarge, color = muted, modifier = Modifier.weight(1f))
                        AllPaidPill()
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Money.inr(unbilledPaise), style = MaterialTheme.typography.displaySmall.tabular, modifier = Modifier.weight(1f))
                        TextButton(onClick = onSpends, contentPadding = PaddingValues(start = 8.dp, end = 0.dp)) {
                            Text("View spends")
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
                        }
                    }
                }
                // Paid up and nothing known about spends since: say so, no made-up zero.
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("All paid", style = MaterialTheme.typography.displaySmall)
                    Icon(Icons.Filled.Check, null, tint = Good, modifier = Modifier.padding(start = 10.dp).size(32.dp))
                }
            }
        }
        if (groups.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(groups, key = { it.date.toEpochDay() }) { g ->
                    DatePill(g, g === picked) { openDay = if (g === picked) null else g.date.toEpochDay() }
                }
            }
            AnimatedVisibility(picked != null) {
                // Keeps the last date while it animates closed.
                val g = picked ?: return@AnimatedVisibility
                DueCards(g, onOpen)
            }
        }
        CreditUsed(credit, spends)
    }
}

@Composable
private fun AllPaidPill() {
    Surface(color = Good.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Check, null, tint = Good, modifier = Modifier.size(16.dp))
            Text("All paid", style = MaterialTheme.typography.labelLarge, color = Good, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

/** Red within a week (or overdue), amber within two, grey after. */
@Composable
private fun urgency(days: Long): Color = when {
    days <= 7 -> Danger
    days <= 14 -> Amber
    else -> MaterialTheme.colorScheme.outline
}

/** One due date: an urgency dot, the date, the amount. Filled when picked. */
@Composable
private fun DatePill(g: DueGroup, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) scheme.primary else scheme.surfaceContainerHighest, label = "pill")
    val ink = if (selected) scheme.onPrimary else scheme.onSurface
    val dot = when {
        selected -> scheme.onPrimary
        g.billed -> urgency(g.days)
        else -> scheme.outline
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = "${Dates.weekday(g.date)}, ${Dates.relative(g.days)}, ${g.cards.size} card${if (g.cards.size == 1) "" else "s"}" +
                    (g.total?.let { ", ${Money.inr(it)}" } ?: "")
            }
            .padding(start = 12.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Text(
            if (g.days < 0) "Overdue" else Dates.short(g.date),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            color = if (g.days < 0 && !selected) Danger else ink, modifier = Modifier.padding(start = 8.dp),
        )
        g.total?.takeIf { it > 0 }?.let {
            Text(
                pillInr(it), style = MaterialTheme.typography.labelLarge.tabular,
                color = if (selected) scheme.onPrimary.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** The cards due on the picked date. */
@Composable
private fun DueCards(g: DueGroup, onOpen: (Long) -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).padding(top = 10.dp).fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(vertical = 6.dp),
    ) {
        Text(
            "${Dates.weekday(g.date)} · ${Dates.relative(g.days)}", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 2.dp),
        )
        g.cards.forEach { (cw, amount) ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(cw.card.id) }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BankBadge(cw.card.issuer, size = 28.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(cw.card.nickname, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("•• ${cw.card.last4}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (amount != null) Column(horizontalAlignment = Alignment.End) {
                    Text(Money.inr(amount), style = MaterialTheme.typography.bodyLarge.tabular)
                    if (!g.billed) Text("so far", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * The combined credit limit in use, one segment per card (open bill plus spends since). Tapping the bar
 * lists every card's share below it, since thin segments are too small to pick out one by one. The
 * percentage turns amber past 30% (the usual line for a credit score) and red past 75%.
 */
@Composable
private fun CreditUsed(credit: List<CardWithDue>, spends: Map<Long, PeriodSpend>) {
    val limit = credit.sumOf { it.card.limitPaise }
    if (limit <= 0) {
        Spacer(Modifier.height(18.dp))
        return
    }
    val segments = credit.mapNotNull { cw ->
        val used = (if (cw.openBill) cw.card.outstandingPaise else 0L) + (spends[cw.card.id]?.takeIf { it.billed }?.spentPaise ?: 0L)
        if (used > 0) cw to used else null
    }.sortedByDescending { it.second }
    // Nothing owed and no spends known: an empty bar would claim 0% when it's really unknown.
    if (segments.isEmpty()) {
        Spacer(Modifier.height(18.dp))
        return
    }
    val share = (segments.sumOf { it.second }.toFloat() / limit).coerceIn(0f, 1f)
    var open by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val tones = listOf(1f, 0.72f, 0.52f, 0.38f, 0.28f)
    fun tone(i: Int) = scheme.primary.copy(alpha = tones[minOf(i, tones.lastIndex)])

    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Hide cards" else "Show cards") { open = !open }
            .semantics { stateDescription = if (open) "Showing each card" else "Tap for each card" }
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Credit used", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(
                "${(share * 100).roundToInt()}% of ${shortInr(limit)}", style = MaterialTheme.typography.labelLarge.tabular,
                color = when {
                    share > 0.75f -> Danger
                    share > 0.30f -> Amber
                    else -> scheme.onSurfaceVariant
                },
            )
        }
        BoxWithConstraints(Modifier.padding(top = 10.dp).fillMaxWidth()) {
            val full = maxWidth
            Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(scheme.surfaceContainerHighest)) {
                Row(Modifier.fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    segments.forEachIndexed { i, (_, used) ->
                        // Tiny shares still get a sliver, so every card shows.
                        Box(Modifier.width((full * (used.toFloat() / limit)).coerceAtLeast(4.dp)).fillMaxHeight().background(tone(i)))
                    }
                }
            }
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                segments.forEachIndexed { i, (cw, used) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(tone(i)))
                        Text(
                            cw.card.nickname, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                        )
                        Text(Money.inr(used), style = MaterialTheme.typography.bodyMedium.tabular)
                        // Each card's own utilisation, which is what counts per card.
                        val own = cw.card.limitPaise.takeIf { it > 0 }?.let { (used * 100 / it).toInt() }
                        Text(
                            own?.let { "$it%" } ?: "", style = MaterialTheme.typography.bodySmall.tabular,
                            color = when {
                                own == null -> scheme.onSurfaceVariant
                                own > 75 -> Danger
                                own > 30 -> Amber
                                else -> scheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.End, modifier = Modifier.width(44.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Full amount up to a lakh, short above it, so pills stay compact. */
private fun pillInr(paise: Long) = if (paise >= 1_00_000_00) shortInr(paise) else Money.inr(paise)

/** ₹950, ₹4.3k, ₹24k, ₹1.2L, ₹3L: short, for tight spots. */
private fun shortInr(paise: Long): String {
    val r = paise / 100.0
    fun trim(v: Double) = if (v >= 10) String.format(Locale.ENGLISH, "%.0f", v) else String.format(Locale.ENGLISH, "%.1f", v).removeSuffix(".0")
    return when {
        r >= 100_000 -> "₹${trim(r / 100_000)}L"
        r >= 1_000 -> "₹${trim(r / 1_000)}k"
        else -> "₹${String.format(Locale.ENGLISH, "%.0f", r)}"
    }
}
