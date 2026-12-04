package com.mca.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Which drawer item is currently showing. */
enum class DrawerItem {
    HOME, PROFILE, CUSTOMIZE, LANGUAGE, SETTINGS, HELP, ABOUT, OFFICE
}

private val amOut = CubicBezierEasing(0.42f, 0f, 0f, 1f)

/**
 * Solid side menu (v1.5.3, brief §5): ModalNavigationDrawer
 * content. Header in "account settings" style — the same avatar +
 * name + count row as Profile — then the 7 items in the brief's
 * exact order. Every item opens its own screen (no merged
 * Settings scroll). Rows stagger in on open; the selected row
 * gets a solid surfaceVariant fill + a 3dp primary bar on the
 * left. All labels reuse existing i18n keys — no new strings.
 */
@Composable
fun DrawerContent(
    accountsCount: Int,
    selected: DrawerItem,
    drawerOpen: Boolean,
    onHome: () -> Unit,
    onProfile: () -> Unit,
    onCustomize: () -> Unit,
    onLanguage: () -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
    onAbout: () -> Unit,
    onOffice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(drawerOpen) { entered = drawerOpen }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Header: account-settings style.
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "M",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    "MCSafe App",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "$accountsCount ${s.settings.profileAccounts}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        DrawerRow(
            icon = Icons.Filled.Home,
            label = s.workspace.dashboard,
            selected = selected == DrawerItem.HOME,
            index = 0,
            entered = entered,
            onClick = onHome
        )
        DrawerRow(
            icon = Icons.Filled.Person,
            label = s.settings.sectionProfile,
            selected = selected == DrawerItem.PROFILE,
            index = 1,
            entered = entered,
            onClick = onProfile
        )
        DrawerRow(
            icon = Icons.Filled.Palette,
            label = s.settings.sectionCustomize,
            selected = selected == DrawerItem.CUSTOMIZE,
            index = 2,
            entered = entered,
            onClick = onCustomize
        )
        DrawerRow(
            icon = Icons.Filled.Language,
            label = s.settings.sectionLanguage,
            selected = selected == DrawerItem.LANGUAGE,
            index = 3,
            entered = entered,
            onClick = onLanguage
        )
        DrawerRow(
            icon = Icons.Filled.Settings,
            label = s.nav.tabSettings,
            selected = selected == DrawerItem.SETTINGS,
            index = 4,
            entered = entered,
            onClick = onSettings
        )
        DrawerRow(
            icon = Icons.Filled.HelpOutline,
            label = s.misc.helpTitle,
            selected = selected == DrawerItem.HELP,
            index = 5,
            entered = entered,
            onClick = onHelp
        )
        DrawerRow(
            icon = Icons.Filled.Info,
            label = s.settings.sectionAbout,
            selected = selected == DrawerItem.ABOUT,
            index = 6,
            entered = entered,
            onClick = onAbout
        )
        // v1.5.4 — Kantor, last (the v1.5.3 order of the 7 items
        // above is locked; appending at the end moves nothing).
        DrawerRow(
            icon = Icons.Filled.Store,
            label = s.rooms.officeTitle,
            selected = selected == DrawerItem.OFFICE,
            index = 7,
            entered = entered,
            onClick = onOffice
        )
    }
}

@Composable
private fun DrawerRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    index: Int,
    entered: Boolean,
    onClick: () -> Unit
) {
    val alpha by animateFloatAsState(
        if (entered) 1f else 0f,
        tween(200, delayMillis = index * 30, easing = amOut),
        label = "drawerRowAlpha"
    )
    val offsetX by animateFloatAsState(
        if (entered) 0f else -8f,
        tween(200, delayMillis = index * 30, easing = amOut),
        label = "drawerRowOffset"
    )
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.surfaceVariant
        else Color.Transparent,
        tween(150),
        label = "drawerRowBg"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val iconOffset by animateFloatAsState(
        if (pressed) 2f else 0f,
        tween(180, easing = amOut),
        label = "drawerIconSlide"
    )
    Row(
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                translationX = offsetX
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(
                // indication is a required parameter of this overload
                // (no default): null here — pressed feedback already
                // comes from the animated background + icon slide.
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 3dp primary bar on the left when selected (space is
        // always reserved so the icon never shifts).
        Box(
            modifier = Modifier.size(width = 3.dp, height = 24.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else Color.Transparent
                )
        )
        Spacer(Modifier.width(11.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
                .graphicsLayer { translationX = iconOffset }
        )
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Floating pill bottom navigation (v1.5.3, brief §5): solid
 * surface + 1dp outline + 4dp elevation, 16dp corners. Home /
 * Ruang / Pengaturan with text labels (never icon-only) + a
 * hamburger button that opens the drawer. Floats above the
 * content; the screens pad their bottom so nothing hides behind
 * it. Works at 320dp: the pill spans the width and each item
 * takes an equal share.
 */
@Composable
fun FloatingNavPill(
    selected: DrawerItem,
    onHomeClick: () -> Unit,
    onRoomsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    Box(
        modifier = modifier.fillMaxWidth()
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(16.dp))
            .background(
                MaterialTheme.colorScheme.surface,
                RoundedCornerShape(16.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline,
                RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Filled.Menu,
                    contentDescription = s.nav.menuOpen,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            PillItem(
                icon = Icons.Filled.Home,
                label = s.workspace.dashboard,
                selected = selected == DrawerItem.HOME,
                onClick = onHomeClick,
                modifier = Modifier.weight(1f)
            )
            PillItem(
                icon = Icons.Filled.Group,
                label = s.workspace.roomsTitle,
                selected = false,
                onClick = onRoomsClick,
                modifier = Modifier.weight(1f)
            )
            PillItem(
                icon = Icons.Filled.Settings,
                label = s.nav.tabSettings,
                selected = selected == DrawerItem.SETTINGS,
                onClick = onSettingsClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PillItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = color,
            maxLines = 1
        )
    }
}
