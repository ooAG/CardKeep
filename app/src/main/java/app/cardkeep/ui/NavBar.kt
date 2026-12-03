package app.cardkeep.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Cards("home", "Cards", Icons.Outlined.CreditCard),
    Activity("activity", "Activity", Icons.AutoMirrored.Outlined.ReceiptLong),
}

/**
 * Floating pill tab bar. With [search], a round search button floats beside it. While [searching], the
 * tabs turn into the search field and the button into a close button, and both ride above the keyboard:
 * down here they stay in easy reach of the thumb, and closing never needs the keyboard put away first.
 */
@Composable
fun PillNavBar(
    selected: Tab, onSelect: (Tab) -> Unit,
    search: (() -> Unit)? = null, searching: Boolean = false,
    query: String = "", onQuery: (String) -> Unit = {},
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Box(
        // The keyboard's height while it's up (it already includes the navigation bar), else the navigation bar.
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)).padding(bottom = 12.dp),
    ) {
        // Opening search, the tabs shrink away and the field comes in from the right; closing reverses it.
        AnimatedContent(
            searching, label = "searchBar",
            transitionSpec = {
                if (targetState) (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 5 }) togetherWith (fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.9f))
                else (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.9f)) togetherWith (fadeOut(tween(140)) + slideOutHorizontally(tween(200)) { it / 5 })
            },
        ) { open ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (open) 16.dp else 0.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                if (open) {
                    SearchPill(query, onQuery, Modifier.weight(1f))
                } else {
                    // Same width as the search slot on the right, so the tabs stay centred with or without it.
                    Spacer(Modifier.width(SearchSlot))
                    Tabs(selected, onSelect)
                }
                Box(Modifier.width(SearchSlot), contentAlignment = Alignment.CenterEnd) {
                    androidx.compose.animation.AnimatedVisibility(visible = search != null, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                        RoundButton(
                            if (open) Icons.Outlined.Close else Icons.Outlined.Search,
                            if (open) "Close search" else "Search cards",
                        ) {
                            if (open) keyboard?.hide()
                            search?.invoke()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 8.dp, tonalElevation = 2.dp, modifier = Modifier.size(56.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface) }
    }
}

@Composable
private fun Tabs(selected: Tab, onSelect: (Tab) -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp,
    ) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tab.entries.forEach { t ->
                val sel = t == selected
                val bg by animateColorAsState(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent, label = "tabBg")
                val fg by animateColorAsState(
                    if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, label = "tabFg",
                )
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(bg)
                        .selectable(selected = sel, role = Role.Tab) { onSelect(t) }
                        .height(44.dp).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(t.icon, null, tint = fg)
                    Spacer(Modifier.width(8.dp))
                    Text(t.label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** The search field in the tab bar's place: same height and look, focused (keyboard up) as it opens. */
@Composable
private fun SearchPill(query: String, onQuery: (String) -> Unit, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50), color = scheme.surfaceContainerHighest, shadowElevation = 8.dp, tonalElevation = 2.dp,
        modifier = modifier.height(56.dp),
    ) {
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, null, tint = scheme.onSurfaceVariant)
            Box(Modifier.weight(1f).padding(start = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text("Search cards, banks, last 4", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1)
                BasicTextField(
                    query, onQuery, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Search cards, banks, last 4" },
                )
            }
        }
    }
}

private val SearchSlot = 66.dp
