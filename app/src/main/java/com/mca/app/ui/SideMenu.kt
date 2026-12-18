package com.mca.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Item menu samping yang sedang aktif. */
enum class DrawerItem {
    HOME, PROFILE, CUSTOMIZE, LANGUAGE, SETTINGS, HELP, ABOUT, OFFICE
}

private val amOut = CubicBezierEasing(0.42f, 0f, 0f, 1f)

/**
 * Konten drawer samping bergaya neumorphism (v1.7.0). Urutan 8 item
 * dipertahankan; baris terpilih memakai cekungan inset kecil agar
 * konsisten dengan tab bawah. Kontrol bawah (Mode gelap + tombol
 * Kunci aplikasi jika aktif) ditempatkan di kaki drawer.
 */
@Composable
fun DrawerContent(
    accountsCount: Int,
    selected: DrawerItem,
    drawerOpen: Boolean,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    appLockEnabled: Boolean,
    onLockNow: () -> Unit,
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
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ClayAvatar(
                initials = "M",
                size = 54.dp,
                seed = 0
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MCSafe App",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$accountsCount ${s.accounts.connectedAccounts}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        // Daftar menu diberi weight + scroll supaya kaki drawer tetap
        // terdorong ke bawah di layar tinggi dan tidak terpotong di layar pendek.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DrawerRow(
                icon = NeoIcons.User,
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
                icon = NeoIcons.Settings,
                label = s.nav.tabSettings,
                selected = selected == DrawerItem.SETTINGS,
                index = 4,
                entered = entered,
                onClick = onSettings
            )
            DrawerRow(
                icon = NeoIcons.Help,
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
            // Kantor tetap di urutan terakhir agar 7 item di atas tidak bergeser.
            DrawerRow(
                icon = Icons.Filled.Store,
                label = s.rooms.officeTitle,
                selected = selected == DrawerItem.OFFICE,
                index = 7,
                entered = entered,
                onClick = onOffice
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = s.nav.darkMode,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            NeoToggle(
                checked = uiSettings.themeMode == ThemeMode.DARK,
                onCheckedChange = { dark ->
                    onUiSettingsChange(
                        uiSettings.copy(
                            themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
                        )
                    )
                },
                contentDescription = s.nav.darkMode
            )
        }
        // Hanya tampil saat kunci aplikasi aktif agar tidak ada tombol mati.
        if (appLockEnabled) {
            Spacer(Modifier.height(12.dp))
            SecondaryButton(
                text = s.accounts.lockNow,
                onClick = onLockNow,
                modifier = Modifier.fillMaxWidth(),
                textColor = MaterialTheme.colorScheme.error
            )
        }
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
    val neo = LocalNeo.current
    val motionOn = rememberMotionEnabled(true)
    val rowShape = RoundedCornerShape(18.dp)
    val alpha by animateFloatAsState(
        targetValue = if (!motionOn || entered) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (motionOn) 200 else 0,
            delayMillis = if (motionOn) index * 30 else 0,
            easing = amOut
        ),
        label = "drawerRowAlpha"
    )
    val offsetX by animateFloatAsState(
        targetValue = if (!motionOn || entered) 0f else -8f,
        animationSpec = tween(
            durationMillis = if (motionOn) 200 else 0,
            delayMillis = if (motionOn) index * 30 else 0,
            easing = amOut
        ),
        label = "drawerRowOffset"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val iconOffset by animateFloatAsState(
        targetValue = if (motionOn && pressed) 2f else 0f,
        animationSpec = tween(durationMillis = if (motionOn) 180 else 0, easing = amOut),
        label = "drawerIconSlide"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .graphicsLayer {
                this.alpha = alpha
                translationX = offsetX
            }
            .then(
                if (selected) {
                    Modifier
                        .background(MaterialTheme.colorScheme.surface, rowShape)
                        .neoInset(shape = rowShape, small = true)
                } else {
                    Modifier.background(Color.Transparent, rowShape)
                }
            )
            .clip(rowShape)
            .clickable(
                // indication null: umpan balik tekan datang dari geseran ikon.
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) neo.accentText else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer { translationX = iconOffset }
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) neo.accentText else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
