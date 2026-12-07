package com.mca.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mca.app.BuildConfig
import kotlinx.coroutines.launch

/**
 * Home screen (v1.5.3, Midnight ledger).
 *
 * One job: open the right Muse account fast. Accounts are 1:1
 * cells in an adaptive grid (3 columns on a 360dp phone), each
 * with a Sleep toggle so idle accounts stop holding a warm
 * WebView (RAM). Navigation is a solid side menu (drawer) + a
 * floating pill (Home / Ruang / Pengaturan); Monitor / Sessions /
 * Activity / Stats are separate screens reached from Profile,
 * Help is its own screen, and the 7 drawer items each open their
 * own screen (no merged Settings scroll).
 *
 * v1.5.3 (diagnosis Bug 1): NO pressScale on the "+" cell or the
 * account cells — detectTapGestures consumes the tap before the
 * outer clickable, which is why the "+" cell never opened.
 * v1.5.3 (diagnosis Bug 2): the account note is gone — rename the
 * account instead (long-press a card, "Ubah nama akun").
 * No cookie/RAM status text anywhere on this screen: the only
 * count is "N Aktif • M Sleep". Everything shown is real data.
 * The lists pad their bottom so nothing hides behind the
 * floating pill.
 * v1.6.0 ala Musang: wallpaper beranda di belakang konten,
 * toggle Grid/Daftar, kartu daftar besar dengan pill status
 * nyata (Aktif/Idle/Sleep/Sesi habis), dan layar Jadwal Agentic.
 */
@Composable
fun AccountSwitcherScreen(
    accounts: List<MuseAccount>,
    selectedFilter: AccountFilter,
    mascotAnimation: Boolean,
    onFilterSelected: (AccountFilter) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccountClick: () -> Unit,
    onResetSession: (MuseAccount) -> Unit,
    onDeleteAccount: (MuseAccount) -> Unit,
    onSleepToggle: (MuseAccount) -> Unit,
    onRenameAccount: (MuseAccount, String) -> Unit,
    onNavigateToScreen: (Screen) -> Unit,
    onOpenRooms: () -> Unit,
    // v1.5.4 — Kantor: drawer item 8 opens the office.
    onOpenOffice: () -> Unit,
    // v1.6.0 ala Musang: status hangat untuk pill + wallpaper/layout.
    warmAccountIds: Set<String>,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    // v1.6.1: ketuk foto profil banner untuk menggantinya.
    onPickProfile: () -> Unit = {}
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    fun closeDrawer() {
        scope.launch { drawerState.close() }
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = 0.32f),
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(280.dp)
            ) {
                DrawerContent(
                    accountsCount = accounts.size,
                    selected = DrawerItem.HOME,
                    drawerOpen = drawerState.currentValue == DrawerValue.Open,
                    onHome = { closeDrawer() },
                    onProfile = { closeDrawer(); onNavigateToScreen(Screen.Profile) },
                    onCustomize = { closeDrawer(); onNavigateToScreen(Screen.Customize) },
                    onLanguage = { closeDrawer(); onNavigateToScreen(Screen.Language) },
                    onSettings = { closeDrawer(); onNavigateToScreen(Screen.Settings) },
                    onHelp = { closeDrawer(); onNavigateToScreen(Screen.Help) },
                    onAbout = { closeDrawer(); onNavigateToScreen(Screen.About) },
                    onOffice = { closeDrawer(); onOpenOffice() }
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // v1.6.0: wallpaper beranda (preset/kustom) di belakang
            // konten; tanpa wallpaper tidak menggambar apa-apa.
            HomeWallpaperBackground(
                preset = uiSettings.wallpaperPreset,
                customKind = uiSettings.customWallpaperKind,
                customFileName = uiSettings.customWallpaperFile
            )
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                AccountsGridHome(
                    accounts = accounts,
                    selectedFilter = selectedFilter,
                    mascotAnimation = mascotAnimation,
                    onFilterSelected = onFilterSelected,
                    onOpenAccount = onOpenAccount,
                    onAddAccountClick = onAddAccountClick,
                    onResetSession = onResetSession,
                    onDeleteAccount = onDeleteAccount,
                    onSleepToggle = onSleepToggle,
                    onRenameAccount = onRenameAccount,
                    onOpenRooms = onOpenRooms,
                    warmAccountIds = warmAccountIds,
                    uiSettings = uiSettings,
                    onUiSettingsChange = onUiSettingsChange,
                    onPickProfile = onPickProfile
                )
            }
            FloatingNavPill(
                selected = DrawerItem.HOME,
                onHomeClick = {},
                onRoomsClick = onOpenRooms,
                onSettingsClick = { onNavigateToScreen(Screen.Settings) },
                onMenuClick = { scope.launch { drawerState.open() } },
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            )
        }
    }
}

/** Accounts home (v1.5.3): animated banner → 1:1 grid → Ruang. */
@Composable
private fun AccountsGridHome(
    accounts: List<MuseAccount>,
    selectedFilter: AccountFilter,
    mascotAnimation: Boolean,
    onFilterSelected: (AccountFilter) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccountClick: () -> Unit,
    onResetSession: (MuseAccount) -> Unit,
    onDeleteAccount: (MuseAccount) -> Unit,
    onSleepToggle: (MuseAccount) -> Unit,
    onRenameAccount: (MuseAccount, String) -> Unit,
    onOpenRooms: () -> Unit,
    warmAccountIds: Set<String>,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    onPickProfile: () -> Unit
) {
    val s = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<MuseAccount?>(null) }
    var manageTarget by remember { mutableStateOf<MuseAccount?>(null) }
    val gridState = rememberLazyGridState()

    val filteredByStatus = when (selectedFilter) {
        AccountFilter.ALL -> accounts
        AccountFilter.ACTIVE -> accounts.filter { it.status == AccountStatus.ACTIVE }
        AccountFilter.NEW -> accounts.filter { it.status == AccountStatus.NEW }
    }
    val visible = if (query.isBlank()) filteredByStatus
    else filteredByStatus.filter { it.label.contains(query, ignoreCase = true) }
    val activeCount = accounts.count { !it.sleeping }
    val sleepCount = accounts.size - activeCount
    // v1.6.3: warna kartu beranda — surface yang sama dengan alpha
    // slider transparansi (0 = pekat … 0.8 = 80% transparan).
    val cardColor = MaterialTheme.colorScheme.surface
        .copy(alpha = 1f - uiSettings.cardTransparency)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // v1.6.0: Daftar = kartu besar ala Musang (LazyColumn),
        // Grid = grid 1:1 seperti sebelumnya.
        if (uiSettings.homeLayout == HomeLayout.LIST) {
            AccountsListHome(
                accounts = accounts,
                visibleAccounts = visible,
                activeCount = activeCount,
                sleepCount = sleepCount,
                selectedFilter = selectedFilter,
                mascotAnimation = mascotAnimation,
                warmAccountIds = warmAccountIds,
                uiSettings = uiSettings,
                query = query,
                onQueryChange = { query = it },
                onFilterSelected = onFilterSelected,
                onOpenAccount = onOpenAccount,
                onAddAccountClick = onAddAccountClick,
                onSleepToggle = onSleepToggle,
                onLongPress = { manageTarget = it },
                onOpenRooms = onOpenRooms,
                onUiSettingsChange = onUiSettingsChange,
                onPickProfile = onPickProfile
            )
        } else {
        // 1:1 cells (brief §6): 3 columns on a 360dp phone, a cell
        // is ~104dp — small enough that more fit side by side.
        val columns = (maxWidth / 104.dp).toInt().coerceAtLeast(3)
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                AnimatedBanner(
                    scrollOffsetPx = gridState.firstVisibleItemScrollOffset,
                    mascotAnimation = mascotAnimation,
                    showInfo = true,
                    accounts = accounts,
                    warmAccountIds = warmAccountIds,
                    textFont = uiSettings.textFont,
                    profileKind = uiSettings.profileKind,
                    profileFile = uiSettings.profileFile,
                    profileZoom = uiSettings.profileZoom,
                    bannerBgKind = uiSettings.bannerBgKind,
                    bannerBgFile = uiSettings.bannerBgFile,
                    onPickProfile = onPickProfile
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeCountRow(
                    activeCount = activeCount,
                    sleepCount = sleepCount,
                    uiSettings = uiSettings,
                    onUiSettingsChange = onUiSettingsChange
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeFilterRow(
                    selectedFilter = selectedFilter,
                    onFilterSelected = onFilterSelected,
                    uiSettings = uiSettings
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.accounts.searchAccounts) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (visible.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        s.accounts.noAccounts,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(visible, key = { it.id }) { account ->
                AccountGridCell(
                    account = account,
                    isWarm = account.id in warmAccountIds,
                    mainColor = mainTextColor(uiSettings),
                    cardColor = cardColor,
                    onOpen = { onOpenAccount(account) },
                    onSleepToggle = { onSleepToggle(account) },
                    onLongPress = { manageTarget = account }
                )
            }
            item {
                // "Tambah Akun" as a 1:1 grid cell (§6): plain
                // clickable, NO pressScale (diagnosis Bug 1).
                Surface(
                    modifier = Modifier.aspectRatio(1f)
                        .clickable(onClick = onAddAccountClick),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                        .copy(alpha = 1f - uiSettings.cardTransparency),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            s.accounts.addAccount,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            // Ruang last: after the account grid.
            item(span = { GridItemSpan(maxLineSpan) }) {
                SolidCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = cardColor,
                    onClick = onOpenRooms
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            s.workspace.roomsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.label) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(s.accounts.renameAccount) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(40) },
                    placeholder = { Text(s.accounts.renameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = s.accounts.save,
                    onClick = {
                        onRenameAccount(target, text.trim())
                        renameTarget = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(s.accounts.cancel) }
            }
        )
    }
    manageTarget?.let { target ->
        ManageAccountSheet(
            account = target,
            onRename = { renameTarget = target },
            onSleepToggle = { onSleepToggle(target) },
            onResetSession = { onResetSession(target) },
            onDeleteAccount = { onDeleteAccount(target) },
            onDismiss = { manageTarget = null }
        )
    }
}

/**
 * Baris hitungan + toggle Grid/Daftar (v1.6.0). Dipakai grid dan
 * daftar — satu-satunya tempat toggle tinggal.
 */
@Composable
private fun HomeCountRow(
    activeCount: Int,
    sleepCount: Int,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit
) {
    val s = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$activeCount ${s.accounts.statusActive} • $sleepCount ${s.accounts.statusSleep}",
            style = MaterialTheme.typography.bodyMedium,
            // v1.6.2: baris hitungan memakai warna teks utama.
            color = mainTextColor(uiSettings)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HomeLayout.entries.forEach { layout ->
                FilterChip(
                    selected = uiSettings.homeLayout == layout,
                    onClick = { onUiSettingsChange(uiSettings.copy(homeLayout = layout)) },
                    label = {
                        Text(
                            when (layout) {
                                HomeLayout.GRID -> s.accounts.layoutGrid
                                HomeLayout.LIST -> s.accounts.layoutList
                            }
                        )
                    }
                )
            }
        }
    }
}

/** Baris judul + filter status. Dipakai grid dan daftar. */
@Composable
private fun HomeFilterRow(
    selectedFilter: AccountFilter,
    onFilterSelected: (AccountFilter) -> Unit,
    uiSettings: UiSettings
) {
    val s = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // v1.6.1: judul seksi memakai font pilihan user.
        // v1.6.2: judul memakai warna teks utama.
        SectionHeader(
            title = s.accounts.accountsTitle,
            fontFamily = uiSettings.textFont.family,
            color = mainTextColor(uiSettings)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AccountFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = {
                        Text(
                            when (filter) {
                                AccountFilter.ALL -> s.accounts.filterAll
                                AccountFilter.ACTIVE -> s.accounts.filterActive
                                AccountFilter.NEW -> s.accounts.filterNew
                            }
                        )
                    }
                )
            }
        }
    }
}

/**
 * Daftar kartu besar ala Musang (v1.6.0): satu akun per baris.
 * Header yang sama dengan grid (banner, hitungan + toggle,
 * filter, cari), lalu kartu daftar, Tambah Akun, dan Ruang.
 */
@Composable
private fun AccountsListHome(
    accounts: List<MuseAccount>,
    visibleAccounts: List<MuseAccount>,
    activeCount: Int,
    sleepCount: Int,
    selectedFilter: AccountFilter,
    mascotAnimation: Boolean,
    warmAccountIds: Set<String>,
    uiSettings: UiSettings,
    query: String,
    onQueryChange: (String) -> Unit,
    onFilterSelected: (AccountFilter) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccountClick: () -> Unit,
    onSleepToggle: (MuseAccount) -> Unit,
    onLongPress: (MuseAccount) -> Unit,
    onOpenRooms: () -> Unit,
    onUiSettingsChange: (UiSettings) -> Unit,
    onPickProfile: () -> Unit
) {
    val s = LocalAppStrings.current
    val listState = rememberLazyListState()
    // v1.6.3: warna kartu beranda — lihat AccountsGridHome.
    val cardColor = MaterialTheme.colorScheme.surface
        .copy(alpha = 1f - uiSettings.cardTransparency)
    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
    ) {
        item {
            AnimatedBanner(
                scrollOffsetPx = 0,
                mascotAnimation = mascotAnimation,
                showInfo = true,
                accounts = accounts,
                warmAccountIds = warmAccountIds,
                textFont = uiSettings.textFont,
                profileKind = uiSettings.profileKind,
                profileFile = uiSettings.profileFile,
                profileZoom = uiSettings.profileZoom,
                bannerBgKind = uiSettings.bannerBgKind,
                bannerBgFile = uiSettings.bannerBgFile,
                onPickProfile = onPickProfile
            )
        }
        item {
            HomeCountRow(
                activeCount = activeCount,
                sleepCount = sleepCount,
                uiSettings = uiSettings,
                onUiSettingsChange = onUiSettingsChange
            )
        }
        item {
            HomeFilterRow(
                selectedFilter = selectedFilter,
                onFilterSelected = onFilterSelected,
                uiSettings = uiSettings
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(s.accounts.searchAccounts) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (visibleAccounts.isEmpty()) {
            item {
                Text(
                    s.accounts.noAccounts,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        listItems(visibleAccounts, key = { it.id }) { account ->
            AccountListCard(
                account = account,
                isWarm = account.id in warmAccountIds,
                mainColor = mainTextColor(uiSettings),
                cardColor = cardColor,
                onOpen = { onOpenAccount(account) },
                onSleepToggle = { onSleepToggle(account) },
                onLongPress = { onLongPress(account) }
            )
        }
        item {
            SolidCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                containerColor = cardColor,
                onClick = onAddAccountClick
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s.accounts.addAccount,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        item {
            SolidCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                containerColor = cardColor,
                onClick = onOpenRooms
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        s.workspace.roomsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Kartu daftar besar ala Musang (v1.6.0): avatar 40dp, nama +
 * terakhir dibuka, pill status nyata, bilah kuota + %, tombol
 * Buka penuh. Tanpa cuplikan isi chat — hanya lastOpenedText
 * dan kuota, seperti sel grid.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountListCard(
    account: MuseAccount,
    isWarm: Boolean,
    mainColor: Color,
    cardColor: Color,
    onOpen: () -> Unit,
    onSleepToggle: () -> Unit,
    onLongPress: () -> Unit
) {
    val s = LocalAppStrings.current
    val used = account.usageQuota?.weeklyUsedPercent
        ?: account.usageQuota?.additionalUsedPercent
    SolidCard(
        modifier = Modifier.fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress),
        shape = RoundedCornerShape(16.dp),
        containerColor = cardColor
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(40.dp).clip(CircleShape),
                    color = account.accentColor
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            account.initials,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        account.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        // v1.6.2: nama akun memakai warna teks utama.
                        color = mainColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        account.lastOpenedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AgentStatusPill(agentStatusFor(account, isWarm))
                IconButton(
                    onClick = onSleepToggle,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (account.sleeping) Icons.Filled.WbSunny
                        else Icons.Filled.Bedtime,
                        contentDescription = if (account.sleeping) s.accounts.wakeAccount
                        else s.accounts.sleepAccount,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (used != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (used >= 100) {
                        StatusChip(
                            text = s.accounts.quotaExhausted,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { used / 100f },
                            modifier = Modifier.weight(1f).height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (used >= 80) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                    Text(
                        "$used%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            PrimaryButton(
                text = s.accounts.open,
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth().height(40.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            )
        }
    }
}

/**
 * 1:1 account cell (v1.5.3, brief §6). On a 360dp phone a cell
 * is ~104dp square: avatar + name + sleep toggle, status dot +
 * quota bar, and ONE full "Buka" button. No pencil icon (rename
 * lives in the long-press sheet), no pressScale on the cell
 * (diagnosis Bug 1 — combinedClickable alone).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountGridCell(
    account: MuseAccount,
    isWarm: Boolean,
    mainColor: Color,
    cardColor: Color,
    onOpen: () -> Unit,
    onSleepToggle: () -> Unit,
    onLongPress: () -> Unit
) {
    val s = LocalAppStrings.current
    val used = account.usageQuota?.weeklyUsedPercent
        ?: account.usageQuota?.additionalUsedPercent
    SolidCard(
        modifier = Modifier.aspectRatio(1f)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress),
        shape = RoundedCornerShape(16.dp),
        containerColor = cardColor
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(24.dp).clip(CircleShape),
                    color = account.accentColor
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            account.initials,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    account.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    // v1.6.2: nama akun memakai warna teks utama.
                    color = mainColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSleepToggle,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = if (account.sleeping) Icons.Filled.WbSunny
                        else Icons.Filled.Bedtime,
                        contentDescription = if (account.sleeping) s.accounts.wakeAccount
                        else s.accounts.sleepAccount,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // v1.6.0: pill status nyata menggantikan titik; bilah
            // kuota tetap di sampingnya. Kuota habis menempati
            // baris ini sendiri (lebih penting daripada pill) —
            // pill tetap terlihat di tampilan Daftar.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (used != null && used >= 100) {
                    StatusChip(
                        text = s.accounts.quotaExhausted,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                } else {
                    AgentStatusPill(agentStatusFor(account, isWarm))
                    if (used != null) {
                        LinearProgressIndicator(
                            progress = { used / 100f },
                            modifier = Modifier.weight(1f).height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = if (used >= 80) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                text = s.accounts.open,
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth().height(28.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            )
        }
    }
}

/** Long-press a card: rename, sleep/wake, reset session, delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageAccountSheet(
    account: MuseAccount,
    onRename: () -> Unit,
    onSleepToggle: () -> Unit,
    onResetSession: () -> Unit,
    onDeleteAccount: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                account.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(8.dp)
            )
            ManageRow(
                icon = Icons.Filled.Edit,
                label = s.accounts.renameAccount,
                onClick = { onDismiss(); onRename() }
            )
            ManageRow(
                icon = if (account.sleeping) Icons.Filled.WbSunny
                else Icons.Filled.Bedtime,
                label = if (account.sleeping) s.accounts.wakeAccount
                else s.accounts.sleepAccount,
                onClick = { onDismiss(); onSleepToggle() }
            )
            ManageRow(
                icon = Icons.Filled.Refresh,
                label = s.accounts.reset,
                onClick = { onDismiss(); onResetSession() }
            )
            ManageRow(
                icon = Icons.Filled.Delete,
                label = s.accounts.delete,
                onClick = { onDismiss(); onDeleteAccount() },
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ManageRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

/**
 * Monitor as a standalone screen (v1.5.0: no longer a home tab).
 * Shows device/WebView info plus the stale-WebView warning when
 * the system WebView has not been updated for a long time.
 * The muse.ai latency row is labeled as network latency, not app
 * speed (diagnosis: 200-500 ms HEAD latency is normal).
 */
@Composable
fun MonitorPage(
    telemetry: HomeTelemetry,
    accounts: List<MuseAccount>,
    onRefreshTelemetry: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (telemetry.webViewStale) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        s.settings.webViewOutdated,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        s.settings.webViewOutdatedDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    if (telemetry.webViewLastUpdate.isNotBlank()) {
                        Text(
                            telemetry.webViewLastUpdate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionHeader(title = s.workspace.monitorDevice)
                InfoRow(s.workspace.versionLabel, "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow(
                    s.workspace.rowRam,
                    "${"%.1f".format(telemetry.deviceRamUsedGb)} / ${"%.1f".format(telemetry.deviceRamTotalGb)} GB (${telemetry.deviceRamPercent}%)"
                )
                InfoRow(s.workspace.rowHeap, "${telemetry.appHeapUsedMb} / ${telemetry.appHeapMaxMb} MB")
                InfoRow(s.workspace.rowWebViewVersion, telemetry.webViewVersion)
                InfoRow(
                    s.workspace.rowStorageUsed,
                    "${telemetry.profileStorageBytes / (1024 * 1024)} MB"
                )
                InfoRow(s.workspace.rowFreeSpace, "${"%.1f".format(telemetry.deviceFreeGb)} GB")
                InfoRow(
                    s.workspace.rowMuseStatus,
                    (telemetry.museOnline?.let {
                        if (it) s.nav.statusOnline else s.nav.statusOffline
                    } ?: "—") +
                        (telemetry.museLatencyMs?.let { " ($it ms)" } ?: "")
                )
                InfoRow(s.workspace.rowLastUpdated, telemetry.lastUpdatedText)
                Button(
                    onClick = onRefreshTelemetry,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(s.workspace.refresh) }
            }
        }
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SectionHeader(title = s.accounts.accountsTitle)
                accounts.forEach { account ->
                    Text(
                        "${account.label}: ${account.scheduledTasks.size} ${s.workspace.sessionsTitle.lowercase()}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    account.scheduledTasks.take(5).forEach { Text("• $it") }
                }
            }
        }
    }
}

/** Sessions as a standalone screen (v1.5.0: no longer a home tab). */
@Composable
fun SessionsPage(
    accounts: List<MuseAccount>,
    warmAccountIds: Set<String>,
    cookieAccountIds: Set<String>,
    onCloseWarmTab: (MuseAccount) -> Unit,
    onCloseAllWarmTabs: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val warm = accounts.filter { it.id in warmAccountIds }
                if (warm.isEmpty()) {
                    Text(
                        s.workspace.sessionsEmpty,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    warm.forEach { account ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(account.label)
                            TextButton(onClick = { onCloseWarmTab(account) }) { Text(s.workspace.close) }
                        }
                    }
                }
                InfoRow(s.nav.statCookies, cookieAccountIds.size.toString())
                Button(
                    onClick = onCloseAllWarmTabs,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(s.workspace.closeAll) }
            }
        }
    }
}
