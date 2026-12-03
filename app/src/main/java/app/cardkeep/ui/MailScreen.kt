package app.cardkeep.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cardkeep.data.Card as CardEntity
import app.cardkeep.data.ImportLog
import app.cardkeep.data.Ledger
import app.cardkeep.data.MailAccount
import app.cardkeep.data.MailCrypt
import app.cardkeep.domain.Dates
import app.cardkeep.domain.Issuers
import app.cardkeep.ingest.StatementSync
import app.cardkeep.ingest.SyncState
import app.cardkeep.ingest.SyncWorker
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Email statements. Not connected: a three-step setup. Connected: status, what needs you,
 * settings, then recent imports (the latest few, the rest behind "Show all").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MailScreen(
    ledger: Ledger,
    log: List<ImportLog>,
    cards: List<CardEntity>,
    needsYou: List<ImportLog>,
    fixKey: String?,
    onFixKeyConsumed: () -> Unit,
    sync: SyncState,
    onSync: () -> Unit,
    onImport: () -> Unit,
    onImported: (StatementSync.Outcome) -> Unit,
    onOpenStatement: (Long) -> Unit,
    onPasswords: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accounts by ledger.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val connected = accounts.isNotEmpty()
    var fixing by remember { mutableStateOf<ImportLog?>(null) }
    // The account sheet: an account to edit, or ADDING for a new one.
    var sheet by remember { mutableStateOf<MailAccount?>(null) }

    // Opened from an import that needs a password or a card: go straight to that fix.
    LaunchedEffect(fixKey, log) {
        val k = fixKey ?: return@LaunchedEffect
        log.firstOrNull { it.key == k }?.let { fixing = it; onFixKeyConsumed() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Email statements") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Gutter).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (connected) StatusCard(accounts, sync, onSync, onImport)
            NeedsYouSection(needsYou) { fixing = it }
            if (!connected) {
                Setup(ledger, cards, onConnected = onSync, onImport = onImport, onPasswords = onPasswords)
            } else {
                // Settings first: the import list grows every month and would push them out of reach.
                AccountsPanel(accounts, onOpen = { sheet = it }, onAdd = { sheet = ADDING })
                Advanced(ledger, cards, onPasswords)
                RecentImports(log, onOpenStatement, onRetry = { scope.launch { ledger.retryFailed(); onSync() } })
            }
        }
    }

    sheet?.let { a ->
        AccountSheet(
            ledger, account = a.takeIf { it !== ADDING }, existing = accounts.map { it.user.lowercase() },
            onDismiss = { sheet = null },
            onSaved = { added -> sheet = null; SyncWorker.enable(context); if (added) onSync() },
        )
    }

    fixing?.let { e ->
        ImportFixDialog(
            entry = e, cards = cards,
            onDismiss = { fixing = null },
            onSkip = { fixing = null; scope.launch { ledger.dismiss(e.key) } },
            onResult = { r -> fixing = null; onImported(r) },
        )
    }
}


@Composable
private fun StatusCard(accounts: List<MailAccount>, sync: SyncState, onSync: () -> Unit, onImport: () -> Unit) {
    val latest = accounts.filter { it.ready }.maxByOrNull { it.lastSyncAt }
    val trouble = accounts.count { !it.ready || !it.lastOk }
    Panel {
        Column {
            Text(
                if (trouble > 0) "$trouble account${if (trouble == 1) "" else "s"} need${if (trouble == 1) "s" else ""} you" else "Connected",
                style = MaterialTheme.typography.labelMedium, color = if (trouble > 0) Amber else Good,
            )
            Text(
                accounts.singleOrNull()?.user ?: "${accounts.size} accounts",
                style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(6.dp))
            if (sync.running) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(sync.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 10.dp))
                }
            } else {
                val result = sync.message.ifBlank { latest?.lastResult.orEmpty() }
                Text(
                    (if (latest == null || latest.lastSyncAt == 0L) "Not synced yet"
                    else "Synced ${android.text.format.DateUtils.getRelativeTimeSpanString(latest.lastSyncAt)}") +
                        (if (result.isBlank()) "" else " · $result"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Checks again automatically once a day.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSync, enabled = !sync.running && accounts.any { it.ready }) {
                    Icon(Icons.Outlined.Sync, null, Modifier.size(18.dp)); Text("  Sync now")
                }
                OutlinedButton(onClick = onImport, enabled = !sync.running) {
                    Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp)); Text("  Import PDF")
                }
            }
        }
    }
}

/** Stand-in for "a new account" in the account sheet's state. */
private val ADDING = MailAccount(id = -1, user = "")

/** Every connected mailbox, with how its last sync went, and a row to add another. */
@Composable
private fun AccountsPanel(accounts: List<MailAccount>, onOpen: (MailAccount) -> Unit, onAdd: () -> Unit) {
    SectionHeader("Accounts")
    Panel(padded = false) {
        accounts.forEach { a ->
            val problem = when {
                !a.ready -> "Needs its app password"
                !a.lastOk -> "Sign-in failed. Tap to fix."
                else -> null
            }
            ListRow(
                Icons.Outlined.Email, a.user,
                problem ?: if (a.lastSyncAt == 0L) "Not synced yet" else "Synced ${android.text.format.DateUtils.getRelativeTimeSpanString(a.lastSyncAt)}",
                iconTint = if (problem != null) Danger else MaterialTheme.colorScheme.primary,
                chevron = true, onClick = { onOpen(a) },
            )
            RowDivider()
        }
        ListRow(Icons.Filled.Add, "Add another account", chevron = true, onClick = onAdd)
    }
}

/**
 * One account: add a new one (address + app password), or fix, change or remove an existing one.
 * "Test and save" only saves once the sign-in works. [onSaved] says whether an account was added.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountSheet(ledger: Ledger, account: MailAccount?, existing: List<String>, onDismiss: () -> Unit, onSaved: (Boolean) -> Unit) {
    if (LocalLocked.current) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adding = account == null
    var user by remember { mutableStateOf(account?.user.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var host by remember { mutableStateOf(account?.host ?: "imap.gmail.com") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    val duplicate = adding && user.lowercase() in existing
    val canSave = user.contains('@') && password.isNotBlank() && !duplicate && !busy

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (adding) "Add an account" else account!!.user, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (adding) "Statements from every account show up together." else "Enter a new app password to fix or change the sign-in.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            InlineAction("Create an app password") {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/apppasswords"))) }
            }
            if (adding) {
                OutlinedTextField(
                    user, { user = it.trim().lowercase(); status = null }, label = { Text("Gmail address") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    isError = duplicate, supportingText = if (duplicate) ({ Text("Already added") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
                )
            }
            OutlinedTextField(
                password, { password = cleanAppPassword(it); status = null }, label = { Text(if (adding || account?.ready != true) "App password" else "New app password") },
                placeholder = { Text("16 letters") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            )
            OutlinedTextField(
                host, { host = it.trim().lowercase() }, label = { Text("IMAP server") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            )
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (it.startsWith("Connected")) Good else Danger) }
            Button(
                enabled = canSave, modifier = Modifier.fillMaxWidth().height(48.dp),
                onClick = {
                    scope.launch {
                        busy = true
                        status = "Connecting…"
                        val r = StatementSync.test(host, 993, user, password)
                        status = r
                        busy = false
                        if (r.startsWith("Connected")) {
                            ledger.saveAccount(user, password, host)
                            onSaved(adding)
                        }
                    }
                },
            ) { Text(if (busy) "Testing…" else "Test and save") }
            if (!adding) {
                TextButton(onClick = { confirmRemove = true }, modifier = Modifier.fillMaxWidth()) { Text("Remove account", color = Danger) }
            }
        }
    }

    if (confirmRemove && account != null) {
        ConfirmDialog(
            title = "Remove ${account.user}?",
            body = "Stops reading this inbox and forgets its app password. Statements stay. Revoke the password in your Google account too.",
            confirmLabel = "Remove",
            onDismiss = { confirmRemove = false },
            onConfirm = {
                confirmRemove = false
                scope.launch {
                    ledger.removeAccount(account.id)
                    if (ledger.accountsOnce().none { it.ready }) SyncWorker.disable(context)
                    onDismiss()
                }
            },
        )
    }
}

/** The app password typed during setup, held in memory while you step away to Statement passwords. */
private object TypedMailPassword { var value = "" }

/** First run: connect, confirm banks, optional PDF details. */
@Composable
private fun Setup(ledger: Ledger, cards: List<CardEntity>, onConnected: () -> Unit, onImport: () -> Unit, onPasswords: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by rememberSaveable { mutableStateOf("") }
    // Kept in memory only (a saveable value would sit in plaintext in the saved-instance Bundle), but outside
    // this screen, so a trip to Statement passwords and back doesn't lose it. Cleared once saved.
    var password by remember { mutableStateOf(TypedMailPassword.value) }
    var extra by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val banks = cards.map { it.issuer }.distinct().map(Issuers::byName)
    val known = banks.filter { it.senders.isNotEmpty() }
    val unknown = banks.filter { it.senders.isEmpty() }

    // Only marks progress (the numbers light up as you go); every field stays usable at any time.
    var openedGoogle by rememberSaveable { mutableStateOf(false) }
    val canConnect = user.contains('@') && password.isNotBlank()

    /** Tests the sign-in; if it works, saves it (this screen then shows the connected view) and syncs if [sync]. */
    fun connect(sync: Boolean) {
        scope.launch {
            busy = true
            status = "Connecting…"
            val r = StatementSync.test("imap.gmail.com", 993, user, password)
            status = r
            busy = false
            if (r.startsWith("Connected")) {
                ledger.saveAccount(user, password)
                ledger.saveMailSettings(extra, 120)
                SyncWorker.enable(context)
                password = ""
                TypedMailPassword.value = ""
                if (sync) onConnected()
            }
        }
    }

    Column(Modifier.padding(top = 8.dp)) {
        Text("Import from Gmail", style = MaterialTheme.typography.titleLarge)
        Text(
            "Reads your bank's statement emails and unlocks the PDFs on this phone.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

    Panel {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Step(1, "Create an app password", "Google account → Security → App passwords", reached = true) {
                InlineAction("Open Google") {
                    openedGoogle = true
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/apppasswords"))) }
                }
            }
            Step(2, "Paste it here", null, reached = openedGoogle || user.isNotBlank() || password.isNotBlank()) {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        user, { user = it.trim().lowercase() }, label = { Text("Gmail address") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
                    )
                    OutlinedTextField(
                        password, { password = cleanAppPassword(it); TypedMailPassword.value = password; status = null }, label = { Text("App password") },
                        placeholder = { Text("16 letters") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    )
                    // Check the sign-in and keep it, without syncing yet (statement passwords can come first).
                    FilledTonalButton(onClick = { connect(false) }, enabled = !busy && canConnect) {
                        Text(if (busy) "Testing…" else "Test and save")
                    }
                    // The one result line for both buttons, next to the fields it's about.
                    status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (it.startsWith("Connected")) Good else Danger) }
                }
            }
            Step(3, "Add statement passwords", "Name and birth date, to unlock PDFs", reached = canConnect) {
                InlineAction("Statement passwords", onPasswords)
            }
        }
    }

    // Which banks' emails are looked for; extra senders cover banks without built-in ones.
    Panel {
        Text("Banks to look for", style = MaterialTheme.typography.titleSmall)
        Text(
            when {
                banks.isEmpty() -> "Add a card first. Senders come from your cards' banks."
                known.isEmpty() -> "No known statement senders for your banks yet. Add the sender address below."
                else -> known.joinToString(", ") { it.name } + (if (unknown.isNotEmpty()) ". Add senders for ${unknown.joinToString(", ") { it.name }} below." else "")
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        OutlinedTextField(
            extra, { extra = it }, label = { Text("Extra sender addresses (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        )
    }

    Button(
        enabled = !busy && canConnect,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        onClick = { connect(true) },
    ) { Text(if (busy) "Connecting…" else "Connect and sync") }

    TextButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp)); Text("  Or import a statement PDF")
    }
}

/** One numbered setup step: number circle (greyed until reached), title, muted hint, then its content. */
@Composable
private fun Step(n: Int, title: String, hint: String?, reached: Boolean, content: @Composable () -> Unit) {
    Row {
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$n", style = MaterialTheme.typography.labelMedium,
                color = if (reached) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            // Nudged down so the title's first line centres on the 24dp circle.
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 2.dp))
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            content()
        }
    }
}

/** Imports by month; duplicates and skipped ones folded away. */
@Composable
private fun RecentImports(log: List<ImportLog>, onOpenStatement: (Long) -> Unit, onRetry: () -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val quiet = setOf("duplicate", "dismissed")
    val relevant = (if (showAll) log else log.filter { it.outcome !in quiet && it.outcome !in FIXABLE }).take(60)
    val shown = if (expanded) relevant else relevant.take(RECENT_PREVIEW)
    val hidden = log.count { it.outcome in quiet }
    if (log.isEmpty()) return

    Row(verticalAlignment = Alignment.Bottom) {
        SectionHeader("Recent imports", Modifier.weight(1f))
        if (log.any { it.outcome in setOf("unparsed", "error") }) TextButton(onClick = onRetry) { Text("Retry failed") }
    }
    if (shown.isEmpty()) {
        Text("Nothing new imported yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        Panel(padded = false) {
            Column {
                val fmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
                shown.groupBy { YearMonth.from(Instant.ofEpochMilli(it.receivedAt).atZone(ZoneId.systemDefault())) }.forEach { (ym, list) ->
                    Text(
                        ym.format(fmt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
                    )
                    list.forEachIndexed { i, e ->
                        val sid = e.statementId
                        if (i > 0) RowDivider(inset = false)
                        ListRow(
                            icon = null,
                            title = e.subject.ifBlank { "(no subject)" },
                            subtitle = Dates.short(Instant.ofEpochMilli(e.receivedAt).atZone(ZoneId.systemDefault()).toLocalDate()) + " · " + e.detail,
                            onClick = sid?.let { { onOpenStatement(it) } },
                            action = {
                                Text(
                                    outcomeLabel(e.outcome), style = MaterialTheme.typography.labelMedium,
                                    color = when (e.outcome) {
                                        "imported" -> Good; "needs_review" -> Amber
                                        "duplicate", "dismissed" -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> Danger
                                    },
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
    Row {
        if (relevant.size > RECENT_PREVIEW) {
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show fewer" else "Show all ${relevant.size}") }
        }
        if (hidden > 0 && (expanded || relevant.size <= RECENT_PREVIEW)) {
            TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Hide duplicates and skipped" else "Show $hidden duplicates and skipped") }
        }
    }
}

private const val RECENT_PREVIEW = 6

/** Settings shared by every account: statement passwords, extra senders and how far back to look. */
@Composable
private fun Advanced(ledger: Ledger, cards: List<CardEntity>, onPasswords: () -> Unit) {
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    // Saveable like the fields it guards, so rotation keeps your edits instead of reloading from the DB.
    var loaded by rememberSaveable { mutableStateOf(false) }
    var extra by rememberSaveable { mutableStateOf("") }
    var lookback by rememberSaveable { mutableStateOf("120") }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(open) {
        if (!open || loaded) return@LaunchedEffect
        ledger.mailSourceOnce()?.let { m -> extra = m.extraSenders; lookback = m.lookbackDays.toString() }
        loaded = true
    }

    SectionHeader("Settings")
    Panel(padded = false) {
        ListRow(Icons.Outlined.Key, "Statement passwords", "Name, birth date, PAN, used to unlock PDFs", chevron = true, onClick = onPasswords)
        RowDivider()
        ListRow(
            Icons.Outlined.Tune, "Senders and look-back", "For every account", onClick = { open = !open },
            action = { Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
        AnimatedVisibility(open && loaded) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    extra, { extra = it.lowercase(); status = null }, label = { Text("Extra sender addresses (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    supportingText = {
                        val known = cards.map { it.issuer }.distinct().map(Issuers::byName).filter { it.senders.isNotEmpty() }
                        Text(if (known.isEmpty()) "No built-in senders for your banks" else "Built in: " + known.joinToString(", ") { it.name })
                    },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                )
                OutlinedTextField(
                    lookback, { lookback = it.filter(Char::isDigit).take(3); status = null }, label = { Text("Look back (days)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = {
                        scope.launch { ledger.saveMailSettings(extra, lookback.toIntOrNull()?.coerceIn(7, 730) ?: 120); status = "Saved" }
                    }) { Text("Save") }
                    status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Good, modifier = Modifier.padding(start = 12.dp)) }
                }
            }
        }
    }
}

private fun outcomeLabel(o: String) = when (o) {
    "imported" -> "Imported"
    "needs_review" -> "Review"
    "duplicate" -> "Duplicate"
    "dismissed" -> "Skipped"
    "locked" -> "Locked"
    "unmatched" -> "No card"
    "unparsed" -> "Unreadable"
    else -> "Error"
}
