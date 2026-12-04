package com.mca.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Which drawer item is currently showing (only Home / Settings can be "here"). */
enum class DrawerItem {
    HOME, PROFILE, CUSTOMIZE, LANGUAGE, SETTINGS, HELP, ABOUT
}

/**
 * Glass side menu (v1.5.2 §4): ModalNavigationDrawer content.
 * Header in "account settings" style — the same avatar + name +
 * count row as Settings > Profile — then the 7 items in the brief's
 * exact order. Items that open a Settings section scroll Settings
 * to that section (MainActivity owns the section state); Help is
 * its own screen; About is the About section of Settings.
 * All labels reuse existing i18n keys — no new strings needed.
 */
@Composable
fun GlassDrawerContent(
    accountsCount: Int,
    selected: DrawerItem,
    onHome: () -> Unit,
    onProfile: () -> Unit,
    onCustomize: () -> Unit,
    onLanguage: () -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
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
            onClick = onHome
        )
        DrawerRow(
            icon = Icons.Filled.Person,
            label = s.settings.sectionProfile,
            selected = selected == DrawerItem.PROFILE,
            onClick = onProfile
        )
        DrawerRow(
            icon = Icons.Filled.Palette,
            label = s.settings.sectionCustomize,
            selected = selected == DrawerItem.CUSTOMIZE,
            onClick = onCustomize
        )
        DrawerRow(
            icon = Icons.Filled.Language,
            label = s.settings.sectionLanguage,
            selected = selected == DrawerItem.LANGUAGE,
            onClick = onLanguage
        )
        DrawerRow(
            icon = Icons.Filled.Settings,
            label = s.nav.tabSettings,
            selected = selected == DrawerItem.SETTINGS,
            onClick = onSettings
        )
        DrawerRow(
            icon = Icons.Filled.HelpOutline,
            label = s.misc.helpTitle,
            selected = selected == DrawerItem.HELP,
            onClick = onHelp
        )
        DrawerRow(
            icon = Icons.Filled.Info,
            label = s.settings.sectionAbout,
            selected = selected == DrawerItem.ABOUT,
            onClick = onAbout
        )
    }
}

@Composable
private fun DrawerRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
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
 * Floating glass pill bottom navigation (v1.5.2 §4): replaces the
 * old 2-tab segmented bar. Home / Ruang / Pengaturan with text
 * labels (never icon-only) + a hamburger button that opens the
 * drawer. Floats above the content; the screens pad their bottom
 * so nothing hides behind it. Works at 320dp: the pill spans the
 * width and each item takes an equal share.
 */
@Composable
fun FloatingNavPill(
    selectedTab: HomeTab,
    onHomeClick: () -> Unit,
    onRoomsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    GlassPill(modifier = modifier.fillMaxWidth()) {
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
                selected = selectedTab == HomeTab.ACCOUNTS,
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
                selected = selectedTab == HomeTab.SETTINGS,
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
            .clip(RoundedCornerShape(20.dp))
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
