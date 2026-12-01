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
 * Floating pill tab bar. With [search], a round search button floats beside it (it turns into a close
 * button while [searching]): down here it's in easy reach of the thumb, unlike the top bar.
 */
@Composable
fun PillNavBar(selected: Tab, onSelect: (Tab) -> Unit, search: (() -> Unit)? = null, searching: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        // Same width as the search slot on the right, so the tabs stay centred with or without it.
        Spacer(Modifier.width(SearchSlot))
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
        Box(Modifier.width(SearchSlot), contentAlignment = Alignment.CenterEnd) {
        androidx.compose.animation.AnimatedVisibility(visible = search != null, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            Surface(
                onClick = { search?.invoke() },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shadowElevation = 8.dp,
                tonalElevation = 2.dp,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (searching) Icons.Outlined.Close else Icons.Outlined.Search,
                        if (searching) "Close search" else "Search cards",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        }
    }
}

private val SearchSlot = 66.dp
