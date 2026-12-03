package app.cardkeep.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.cardkeep.data.Card
import app.cardkeep.data.CardFee
import app.cardkeep.data.Milestone
import app.cardkeep.data.MilestonePeriod
import app.cardkeep.domain.Dates
import app.cardkeep.domain.FeeCharge
import app.cardkeep.domain.Milestones
import app.cardkeep.domain.Money
import app.cardkeep.domain.Progress
import app.cardkeep.domain.Window
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What a milestone section draws from: the card's fee terms, its targets, and its purchases. */
class MilestoneData(
    val fee: CardFee?,
    val milestones: List<Milestone>,
    val purchases: List<Pair<LocalDate, Long>>,
    val statements: List<app.cardkeep.data.Statement>,
    val feeFound: FeeCharge?,
)

/**
 * A credit card's Milestones: the annual fee waiver first (or Lifetime free), then the user's own spend
 * targets as progress rings. Set up from its own sheet ("Manage"), never the edit form.
 */
@Composable
fun MilestonesSection(
    card: Card, data: MilestoneData,
    onSaveFee: (CardFee) -> Unit, onSaveMilestone: (Milestone) -> Unit, onDeleteMilestone: (Milestone) -> Unit,
) {
    var manage by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Milestone?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val fee = data.fee
    val nothing = fee == null && data.milestones.isEmpty()
    val scheme = MaterialTheme.colorScheme
    val today = LocalDate.now()

    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 24.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Milestones", style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (!nothing) TextButton(onClick = { manage = true }) { Icon(Icons.Outlined.Edit, null, Modifier.size(16.dp)); Text("  Manage") }
    }

    if (nothing) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Outlined.Flag, scheme.primary)
                Text(
                    data.feeFound?.let { "Your ${Dates.short(it.on)} statement charged a ${Money.inr(it.amountPaise)} annual fee. Add the yearly spend that waives it to track it here." }
                        ?: "Track spend targets for this card: the annual fee waiver, bonus points, lounge access.",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp),
                )
            }
            Button(onClick = { manage = true }, modifier = Modifier.padding(top = 14.dp).fillMaxWidth()) {
                Text(if (data.feeFound != null) "Add waiver spend" else "Set up milestones")
            }
        }
    } else {
        Panel(padded = false) {
            var first = true
            fun divider(): Boolean = (!first).also { first = false }
            when {
                fee == null -> {}
                fee.lifetimeFree -> {
                    divider()
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundIcon(Icons.Outlined.AllInclusive, Good)
                        Column(Modifier.padding(start = 14.dp)) {
                            Text("Lifetime free", style = MaterialTheme.typography.titleSmall)
                            Text("No annual fee to waive", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                }
                fee.waiverPaise != null && fee.waiverPaise > 0 && Milestones.cardYear(fee, today) != null -> {
                    divider()
                    FeeWaiver(fee, data, today)
                }
                else -> {
                    divider()
                    Row(Modifier.fillMaxWidth().clickable { manage = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundIcon(Icons.Outlined.Flag, scheme.primary)
                        Text(
                            "Add the yearly spend that waives the annual fee, and when the card year starts.",
                            style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp),
                        )
                    }
                }
            }
            data.milestones.forEach { m ->
                if (divider()) HorizontalDivider(color = scheme.outlineVariant, modifier = Modifier.padding(start = 82.dp))
                val p = Milestones.progress(m.targetPaise, Milestones.window(m, fee, today), data.purchases, data.statements, today)
                MilestoneRow(m, p, today, history(m, fee, data, today)) { editing = m }
            }
        }
    }

    if (manage) {
        ManageSheet(
            card, fee, data.feeFound, data.milestones,
            onDismiss = { manage = false },
            onSave = { onSaveFee(it); manage = false },
            onEdit = { manage = false; editing = it },
            onAdd = { manage = false; adding = true },
        )
    }
    if (adding || editing != null) {
        MilestoneSheet(
            card, editing,
            onDismiss = { adding = false; editing = null },
            onSave = { onSaveMilestone(it); adding = false; editing = null },
            onDelete = { onDeleteMilestone(it); editing = null },
        )
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) =
    Box(Modifier.size(52.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint)
    }

@Composable
private fun Chip(text: String, color: Color) = Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
}

/**
 * The fee waiver: spent of the waiver spend on a track with quarter notches and a tick for where spending
 * should be by today. In the first weeks of a new card year it shows how the last one ended instead.
 */
@Composable
private fun FeeWaiver(fee: CardFee, data: MilestoneData, today: LocalDate) {
    val scheme = MaterialTheme.colorScheme
    val waiver = fee.waiverPaise ?: return
    val w = Milestones.cardYear(fee, today) ?: return
    val feeText = fee.feePaise?.let { Money.inr(it) }
    val saves = fee.feePaise?.let { "Saves ${Money.inr(Milestones.withGst(it))}" }

    // Just into a new card year: how the last one ended.
    if (ChronoUnit.DAYS.between(w.start, today) < 45) {
        val last = Window(w.start.minusYears(1), w.start)
        val p = Milestones.progress(waiver, last, data.purchases, data.statements, today)
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Annual fee waiver", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("Card year ended ${Dates.short(w.start)}", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            val tint = if (p.reached) Good else Danger
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (p.reached) Icon(Icons.Filled.Check, null, tint = tint, modifier = Modifier.padding(end = 6.dp).size(22.dp))
                Text(if (p.reached) "Fee waived" else "Missed by ${Money.inr(p.left)}", style = MaterialTheme.typography.headlineSmall, color = tint)
            }
            val charged = data.feeFound?.takeIf { kotlin.math.abs(ChronoUnit.DAYS.between(it.on, w.start)) <= 45 }
            Text(
                when {
                    p.reached -> "You spent ${Money.inr(p.spentPaise)} in the card year."
                    charged != null -> "${Money.inr(charged.amountPaise)} charged on ${Dates.short(charged.on)}" + (if (feeText != null) " ($feeText fee + GST)." else ".")
                    feeText != null -> "The $feeText fee applies."
                    else -> "The annual fee applies."
                },
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
            )
        }
        return
    }

    val p = Milestones.progress(waiver, w, data.purchases, data.statements, today)
    val end = w.end ?: return
    val lastMonth = !p.reached && (p.daysLeft ?: 99) <= 31
    val tint = when {
        p.reached || p.onTrack -> Good
        else -> Amber
    }
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Annual fee waiver", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            saves?.let { Chip(it, Good) }
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
            Text(Money.inr(p.spentPaise), style = MaterialTheme.typography.headlineSmall.tabular)
            Text(" of ${Money.inr(waiver)}", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
        }
        BoxWithConstraints(Modifier.padding(top = 14.dp).fillMaxWidth().height(26.dp)) {
            val width = maxWidth
            Box(Modifier.offset(y = 9.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(scheme.surfaceContainerHighest)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(p.share).clip(RoundedCornerShape(4.dp)).background(tint))
            }
            listOf(0.25f, 0.5f, 0.75f).forEach { q ->
                Box(Modifier.offset(x = width * q - 1.dp, y = 9.dp).width(2.dp).height(8.dp).background(scheme.surfaceContainerHigh))
            }
            if (!p.reached) Box(
                Modifier.offset(x = width * p.elapsed - 1.dp, y = 4.dp).width(2.dp).height(18.dp).clip(RoundedCornerShape(1.dp)).background(scheme.onSurface),
            )
        }
        Row(Modifier.padding(top = 2.dp)) {
            Text(if (p.reached) "" else "Pace for today", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("Card year ends ${Dates.short(end)}", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    p.reached -> "Reached on ${Dates.short(p.reachedOn!!)}. No fee this year."
                    lastMonth -> "Spend ${Money.inr(p.left)} more by ${Dates.short(end)}" + (feeText?.let { " to skip the $it fee" } ?: "")
                    else -> "${Money.inr(p.left)} more by ${Dates.short(end)}"
                },
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f),
            )
            when {
                p.reached -> Chip("Waived", Good)
                lastMonth -> Chip("1 month left", Amber)
                p.onTrack -> Chip("On track", Good)
                else -> Chip("Behind", Amber)
            }
        }
        GapNote(p)
    }
}

/** Statements missing in the window: the count may be short, so say what it's based on. */
@Composable
private fun GapNote(p: Progress) {
    if (p.statementsDue <= 0 || p.statements >= p.statementsDue) return
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(
            "Based on ${p.statements} of ${p.statementsDue} months. Import the missing statements for an exact count.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun Ring(share: Float, color: Color, done: Boolean) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(52.dp)) {
            val s = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            val inset = Offset(s.width / 2, s.width / 2)
            val box = Size(size.width - s.width, size.height - s.width)
            drawArc(track, 0f, 360f, false, inset, box, style = s)
            drawArc(color, -90f, 360f * share, false, inset, box, style = s)
        }
        if (done) Icon(Icons.Filled.Check, null, tint = color, modifier = Modifier.size(22.dp))
        else Text("${(share * 100).toInt()}%", style = MaterialTheme.typography.labelMedium.tabular)
    }
}

/** One of the user's milestones: a ring, its name and reward, how far along, and how its last few periods went. */
@Composable
private fun MilestoneRow(m: Milestone, p: Progress, today: LocalDate, past: List<Period>, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = when {
        p.reached -> Good
        p.window.end != null && !p.onTrack -> Amber
        else -> scheme.primary
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Edit milestone", onClick = onClick).padding(16.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Top,
    ) {
        Ring(p.share, color, p.reached)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (m.reward.isNotBlank()) Chip(m.reward, if (p.reached) Good else scheme.primary)
            }
            Text(
                when {
                    p.reached && p.window.end != null -> "Reached ${Dates.short(p.reachedOn!!)} · resets ${Dates.short(p.window.end)}"
                    p.reached -> "Reached ${Dates.short(p.reachedOn!!)}"
                    p.window.end != null -> "${Money.inr(p.spentPaise)} of ${Money.inr(p.targetPaise)} · ${daysLeft(today, p.window.end)}"
                    else -> "${Money.inr(p.spentPaise)} of ${Money.inr(p.targetPaise)}"
                },
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
            )
            if (past.size > 1) Periods(past, Modifier.padding(top = 10.dp))
        }
    }
}

/** One period of a repeating milestone: its label, and whether the target was met (null: still running). */
private class Period(val label: String, val met: Boolean?)

private val monthName = java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.ENGLISH)

/**
 * The current period and up to three before it, oldest first, for monthly and quarterly milestones. Only
 * periods since the milestone was set up: no ticks for time before there was a target.
 */
private fun history(m: Milestone, fee: CardFee?, data: MilestoneData, today: LocalDate): List<Period> {
    if (m.period != MilestonePeriod.MONTH && m.period != MilestonePeriod.QUARTER) return emptyList()
    val created = LocalDate.ofEpochDay(m.startEpochDay)
    val out = ArrayDeque<Period>()
    var day = today
    repeat(4) { i ->
        val w = Milestones.window(m, fee, day)
        val end = w.end ?: return@repeat
        if (!end.isAfter(created)) return out.toList()
        val label = if (m.period == MilestonePeriod.MONTH) w.start.format(monthName)
        else w.start.format(monthName) + "–" + end.minusDays(1).format(monthName)
        val met = if (i == 0) null else Milestones.progress(m.targetPaise, w, data.purchases, data.statements, today).reached
        out.addFirst(Period(label, met))
        day = w.start.minusDays(1)
    }
    return out.toList()
}

/** Period dots: met (green), missed (muted), and the current one ringed. */
@Composable
private fun Periods(periods: List<Period>, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.semantics(mergeDescendants = true) {
        contentDescription = periods.joinToString(", ") { "${it.label} " + when (it.met) { true -> "met"; false -> "missed"; null -> "now" } }
    }, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        periods.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape).then(
                        when (p.met) {
                            true -> Modifier.background(Good)
                            false -> Modifier.background(scheme.outline)
                            null -> Modifier.border(1.5.dp, scheme.onSurface, CircleShape)
                        },
                    ),
                )
                Text(
                    p.label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

private fun daysLeft(today: LocalDate, end: LocalDate): String {
    val d = ChronoUnit.DAYS.between(today, end)
    return if (d <= 1) "ends today" else "ends ${Dates.short(end.minusDays(1))}"
}

/** Annual fee terms (or Lifetime free) and the list of milestones, from "Manage". */
@Composable
private fun ManageSheet(
    card: Card, fee: CardFee?, found: FeeCharge?, milestones: List<Milestone>,
    onDismiss: () -> Unit, onSave: (CardFee) -> Unit, onEdit: (Milestone) -> Unit, onAdd: () -> Unit,
) {
    var ltf by rememberSaveable { mutableStateOf(fee?.lifetimeFree ?: false) }
    var amount by rememberSaveable { mutableStateOf((fee?.feePaise ?: found?.amountPaise)?.let(Money::toInput) ?: "") }
    var waiver by rememberSaveable { mutableStateOf(fee?.waiverPaise?.let(Money::toInput) ?: "") }
    val foundStart = found?.on
    var start by remember {
        mutableStateOf(
            fee?.yearStartMonth?.let { m -> LocalDate.of(LocalDate.now().year, m, fee.yearStartDay ?: 1) } ?: foundStart,
        )
    }
    val scheme = MaterialTheme.colorScheme
    EditSheet(
        title = "Milestones", note = "${card.nickname} · •• ${card.last4}", confirmLabel = "Save",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                CardFee(
                    card.id, ltf,
                    feePaise = if (ltf) null else Money.parse(amount)?.takeIf { it > 0 },
                    waiverPaise = if (ltf) null else Money.parse(waiver)?.takeIf { it > 0 },
                    yearStartMonth = if (ltf) null else start?.monthValue,
                    yearStartDay = if (ltf) null else start?.dayOfMonth,
                ),
            )
        },
    ) {
        Text("Annual fee", style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Lifetime free", style = MaterialTheme.typography.bodyLarge)
                Text("No fee, nothing to waive", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Switch(checked = ltf, onCheckedChange = { ltf = it })
        }
        if (!ltf) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MoneyField("Fee", amount, Modifier.weight(1f)) { amount = it }
                MoneyField("Waived at", waiver, Modifier.weight(1.4f)) { waiver = it }
            }
            DateField("Card year starts", start, { start = it }, initialPick = start ?: LocalDate.now())
            Text(
                if (found != null && fee?.yearStartMonth == null) "Fee and date found on your ${Dates.short(found.on)} statement"
                else "The yearly spend that waives the fee is in your card's terms.",
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
            )
        }
        Text("Your milestones", style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
        milestones.forEach { m ->
            Row(Modifier.fillMaxWidth().clickable { onEdit(m) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${Money.inr(m.targetPaise)} ${periodText(m.period)}" + (m.reward.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Outlined.Edit, "Edit ${m.name}", tint = scheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().clickable(onClick = onAdd).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Add, null, tint = scheme.primary)
            Text("Add milestone", style = MaterialTheme.typography.bodyLarge, color = scheme.primary, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

private fun periodText(p: String) = when (p) {
    MilestonePeriod.MONTH -> "a month"
    MilestonePeriod.QUARTER -> "a quarter"
    MilestonePeriod.YEAR -> "a year"
    else -> "once"
}

private class Preset(val label: String, val name: String, val period: String, val target: String, val reward: String)

private val PRESETS = listOf(
    Preset("Quarterly bonus", "Quarterly bonus", MilestonePeriod.QUARTER, "100000", "Bonus points"),
    Preset("Lounge access", "Lounge access", MilestonePeriod.QUARTER, "50000", "Lounge visit"),
    Preset("Monthly target", "Monthly target", MilestonePeriod.MONTH, "20000", ""),
    Preset("Custom", "", MilestonePeriod.ONCE, "", ""),
)

/** Add or edit one milestone: start from a preset, then name, spend target, how often, and what you get. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MilestoneSheet(card: Card, existing: Milestone?, onDismiss: () -> Unit, onSave: (Milestone) -> Unit, onDelete: (Milestone) -> Unit) {
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var target by rememberSaveable { mutableStateOf(existing?.targetPaise?.let(Money::toInput) ?: "") }
    var period by rememberSaveable { mutableStateOf(existing?.period ?: MilestonePeriod.QUARTER) }
    var reward by rememberSaveable { mutableStateOf(existing?.reward ?: "") }
    var preset by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val targetPaise = Money.parse(target)?.takeIf { it > 0 }
    EditSheet(
        title = if (existing == null) "New milestone" else "Edit milestone",
        confirmLabel = if (existing == null) "Add milestone" else "Save",
        confirmEnabled = name.isNotBlank() && targetPaise != null,
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                (existing ?: Milestone(cardId = card.id, name = "", targetPaise = 0, period = period, startEpochDay = LocalDate.now().toEpochDay()))
                    .copy(name = name.trim(), targetPaise = targetPaise!!, period = period, reward = reward.trim()),
            )
        },
    ) {
        if (existing == null) {
            Text("Start from one", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.forEach { p ->
                    FilterChip(preset == p.label, {
                        preset = p.label; name = p.name; period = p.period; target = p.target; reward = p.reward
                    }, { Text(p.label) })
                }
            }
        }
        OutlinedTextField(
            name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        MoneyField("Spend target", target) { target = it }
        Text("Every", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val periods = listOf(MilestonePeriod.MONTH to "Month", MilestonePeriod.QUARTER to "Quarter", MilestonePeriod.YEAR to "Year", MilestonePeriod.ONCE to "Once")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            periods.forEachIndexed { i, (key, label) ->
                SegmentedButton(
                    selected = period == key, onClick = { period = key },
                    shape = SegmentedButtonDefaults.itemShape(i, periods.size), icon = {},
                ) { Text(label, maxLines = 1) }
            }
        }
        OutlinedTextField(
            reward, { reward = it.take(30) }, label = { Text("You get (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            supportingText = { Text("Shown on the milestone, e.g. 5,000 points or a lounge visit") },
        )
        if (existing != null) InlineAction("Delete milestone") { confirmDelete = true }
    }
    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "Delete ${existing.name}?", body = "It stops being tracked. Your spends aren't touched.", confirmLabel = "Delete",
            onDismiss = { confirmDelete = false }, onConfirm = { confirmDelete = false; onDelete(existing) },
        )
    }
}
