package com.mca.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mca.app.BuildConfig
import kotlinx.coroutines.launch

/**
 * Layar beranda akun bergaya neumorphism (v1.7.0).
 *
 * Satu tujuan utama: membuka akun Muse yang tepat dengan cepat.
 * Layout Grid 1:1 dan Daftar berbagi blok header yang sama: tombol
 * menu + judul + avatar ganti akun cepat, tab segmen filter, kartu
 * akun aktif/terakhir (hanya saat filter Semua dan pencarian kosong
 * agar akun tidak tampil ganda), banner v1.6.x, baris hitungan +
 * chip layout, dan kolom pencarian. Navigasi bawah memakai
 * [BottomTabBar] mengambang dari Neo.kt.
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
    // v1.5.4 — Kantor: drawer item 8 membuka layar Kantor.
    onOpenOffice: () -> Unit,
    // v1.6.0: status hangat untuk pill + wallpaper/layout.
    warmAccountIds: Set<String>,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    // v1.6.1: ketuk foto profil banner untuk menggantinya.
    onPickProfile: () -> Unit = {},
    // v1.7.0: tombol kunci langsung di drawer (hanya tampil saat aktif).
    appLockEnabled: Boolean = false,
    onLockNow: () -> Unit = {}
) {
    val s = LocalAppStrings.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    fun closeDrawer() {
        scope.launch { drawerState.close() }
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color(0xFF2A2F45).copy(alpha = 0.4f),
        drawerContent = {
            ModalDrawerSheet(
                drawerShape = RoundedCornerShape(topEnd = 34.dp, bottomEnd = 34.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(296.dp)
            ) {
                DrawerContent(
                    accountsCount = accounts.size,
                    selected = DrawerItem.HOME,
                    drawerOpen = drawerState.currentValue == DrawerValue.Open,
                    uiSettings = uiSettings,
                    onUiSettingsChange = onUiSettingsChange,
                    appLockEnabled = appLockEnabled,
                    onLockNow = {
                        closeDrawer()
                        onLockNow()
                    },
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
            // Wallpaper beranda di belakang konten; tanpa wallpaper tidak menggambar apa-apa.
            HomeWallpaperBackground(
                preset = uiSettings.wallpaperPreset,
                customKind = uiSettings.customWallpaperKind,
                customFileName = uiSettings.customWallpaperFile
            )
            AccountsHomeContent(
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
                onOpenDrawer = { scope.launch { drawerState.open() } },
                warmAccountIds = warmAccountIds,
                uiSettings = uiSettings,
                onUiSettingsChange = onUiSettingsChange,
                onPickProfile = onPickProfile
            )
            BottomTabBar(
                items = listOf(
                    NeoTab(NeoIcons.User, s.nav.tabAccounts),
                    NeoTab(NeoIcons.Bell, s.nav.tabActivity),
                    NeoTab(NeoIcons.Group, s.workspace.roomsTitle),
                    NeoTab(NeoIcons.Settings, s.nav.tabSettings)
                ),
                selectedIndex = 0,
                onSelect = { index ->
                    when (index) {
                        0 -> closeDrawer()
                        1 -> onNavigateToScreen(Screen.Activity)
                        2 -> onOpenRooms()
                        3 -> onNavigateToScreen(Screen.Settings)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
            )
        }
    }
}

/**
 * Konten beranda akun (Grid atau Daftar) beserta sheet kelola,
 * sheet ganti akun cepat, dan dialog ubah nama. Padding horizontal
 * 20dp dipasang lewat contentPadding lazy container agar bayangan
 * timbul neumorphism di tepi kartu tidak terpotong viewport.
 */
@Composable
private fun AccountsHomeContent(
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
    onOpenDrawer: () -> Unit,
    warmAccountIds: Set<String>,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    onPickProfile: () -> Unit
) {
    val s = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<MuseAccount?>(null) }
    var manageTarget by remember { mutableStateOf<MuseAccount?>(null) }
    var showQuickSwitch by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

    val filteredByStatus = when (selectedFilter) {
        AccountFilter.ALL -> accounts
        AccountFilter.ACTIVE -> accounts.filter { it.status == AccountStatus.ACTIVE }
        AccountFilter.NEW -> accounts.filter { it.status == AccountStatus.NEW }
    }
    val visible = if (query.isBlank()) filteredByStatus
    else filteredByStatus.filter { it.label.contains(query, ignoreCase = true) }
    val activeCount = accounts.count { !it.sleeping }
    val sleepCount = accounts.size - activeCount
    // Warna kartu beranda mengikuti slider transparansi di atas wallpaper.
    val cardColor = MaterialTheme.colorScheme.surface
        .copy(alpha = 1f - uiSettings.cardTransparency)
    val mainColor = mainTextColor(uiSettings)
    // Kepadatan daftar (Kostumisasi): Padat = gap rapat, Nyaman = lega.
    // Sebelumnya LocalCompact tidak dibaca layar mana pun (kontrol mati).
    val compact = LocalCompact.current

    // Akun unggulan dari data nyata: hangat pertama (aktif, tidak sleep/expired),
    // atau terakhir dibuka (> 0); bila nihil kartu disembunyikan.
    val warmActive = accounts.firstOrNull {
        it.id in warmAccountIds && !it.sleeping && !it.sessionExpired
    }
    val featuredAccount: MuseAccount?
    val featuredLabel: String?
    if (warmActive != null) {
        featuredAccount = warmActive
        featuredLabel = s.accounts.activeNowLabel
    } else {
        val lastOpened = accounts
            .filter { it.lastOpenedEpochMs > 0L }
            .maxByOrNull { it.lastOpenedEpochMs }
        featuredAccount = lastOpened
        featuredLabel = if (lastOpened != null) s.accounts.lastAccountLabel else null
    }

    // Avatar header tampil selama ada minimal satu akun agar sheet ganti cepat bisa dibuka.
    val headerAvatarAccount = featuredAccount ?: accounts.firstOrNull()
    val showActiveCard = selectedFilter == AccountFilter.ALL &&
        query.isBlank() &&
        featuredAccount != null &&
        featuredLabel != null
    // Saat kartu aktif tampil, keluarkan akun itu dari daftar/grid agar tidak dobel.
    val displayedAccounts = if (showActiveCard && featuredAccount != null) {
        visible.filterNot { it.id == featuredAccount.id }
    } else {
        visible
    }
    val showOtherHeader = showActiveCard && displayedAccounts.isNotEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (uiSettings.homeLayout == HomeLayout.LIST) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 20.dp),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 16.dp,
                    bottom = 110.dp
                )
            ) {
                item {
                    HomeHeaderBlock(
                        accounts = accounts,
                        activeCount = activeCount,
                        sleepCount = sleepCount,
                        selectedFilter = selectedFilter,
                        query = query,
                        mainColor = mainColor,
                        headerAvatarAccount = headerAvatarAccount,
                        activeCardAccount = if (showActiveCard) featuredAccount else null,
                        activeCardLabel = if (showActiveCard) featuredLabel else null,
                        showOtherHeader = showOtherHeader,
                        bannerScrollOffsetPx = if (listState.firstVisibleItemIndex == 0) {
                            listState.firstVisibleItemScrollOffset
                        } else {
                            0
                        },
                        mascotAnimation = mascotAnimation,
                        warmAccountIds = warmAccountIds,
                        uiSettings = uiSettings,
                        onOpenDrawer = onOpenDrawer,
                        onOpenQuickSwitch = { if (accounts.isNotEmpty()) showQuickSwitch = true },
                        onFilterSelected = onFilterSelected,
                        onQueryChange = { query = it },
                        onOpenAccount = onOpenAccount,
                        onLongPressAccount = { manageTarget = it },
                        onUiSettingsChange = onUiSettingsChange,
                        onPickProfile = onPickProfile
                    )
                }
                if (visible.isEmpty()) {
                    item {
                        EmptyAccountsCard(cardColor = cardColor)
                    }
                }
                listItems(displayedAccounts, key = { it.id }) { account ->
                    AccountRow(
                        account = account,
                        isWarm = account.id in warmAccountIds,
                        mainColor = mainColor,
                        cardColor = cardColor,
                        onOpen = { onOpenAccount(account) },
                        onSleepToggle = { onSleepToggle(account) },
                        onLongPress = { manageTarget = account }
                    )
                }
                item {
                    PrimaryButton(
                        text = s.accounts.addAccount,
                        onClick = onAddAccountClick,
                        icon = NeoIcons.Plus,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    )
                }
                item {
                    RoomsEntryCard(
                        cardColor = cardColor,
                        onOpenRooms = onOpenRooms
                    )
                }
            }
        } else {
            // Lebar bersih dikurangi padding horizontal 40dp supaya jumlah
            // kolom tetap 3 pada layar 360dp seperti versi sebelumnya.
            val columns = ((maxWidth - 40.dp) / 104.dp).toInt().coerceAtLeast(3)
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 16.dp,
                    bottom = 110.dp
                )
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HomeHeaderBlock(
                        accounts = accounts,
                        activeCount = activeCount,
                        sleepCount = sleepCount,
                        selectedFilter = selectedFilter,
                        query = query,
                        mainColor = mainColor,
                        headerAvatarAccount = headerAvatarAccount,
                        activeCardAccount = if (showActiveCard) featuredAccount else null,
                        activeCardLabel = if (showActiveCard) featuredLabel else null,
                        showOtherHeader = showOtherHeader,
                        bannerScrollOffsetPx = if (gridState.firstVisibleItemIndex == 0) {
                            gridState.firstVisibleItemScrollOffset
                        } else {
                            0
                        },
                        mascotAnimation = mascotAnimation,
                        warmAccountIds = warmAccountIds,
                        uiSettings = uiSettings,
                        onOpenDrawer = onOpenDrawer,
                        onOpenQuickSwitch = { if (accounts.isNotEmpty()) showQuickSwitch = true },
                        onFilterSelected = onFilterSelected,
                        onQueryChange = { query = it },
                        onOpenAccount = onOpenAccount,
                        onLongPressAccount = { manageTarget = it },
                        onUiSettingsChange = onUiSettingsChange,
                        onPickProfile = onPickProfile
                    )
                }
                if (visible.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyAccountsCard(cardColor = cardColor)
                    }
                }
                items(displayedAccounts, key = { it.id }) { account ->
                    AccountGridCell(
                        account = account,
                        isWarm = account.id in warmAccountIds,
                        mainColor = mainColor,
                        cardColor = cardColor,
                        onOpen = { onOpenAccount(account) },
                        onSleepToggle = { onSleepToggle(account) },
                        onLongPress = { manageTarget = account }
                    )
                }
                item {
                    NeoCard(
                        modifier = Modifier.aspectRatio(1f),
                        shape = RoundedCornerShape(22.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                            .copy(alpha = 1f - uiSettings.cardTransparency),
                        onClick = onAddAccountClick
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = NeoIcons.Plus,
                                contentDescription = null,
                                tint = LocalNeo.current.accentText,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = s.accounts.addAccount,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    RoomsEntryCard(
                        cardColor = cardColor,
                        onOpenRooms = onOpenRooms
                    )
                }
            }
        }
    }

    if (showQuickSwitch && accounts.isNotEmpty()) {
        QuickSwitchAccountSheet(
            accounts = accounts,
            warmAccountIds = warmAccountIds,
            selectedAccountId = featuredAccount?.id,
            onSelectAccount = { account ->
                showQuickSwitch = false
                onOpenAccount(account)
            },
            onManageAll = {
                showQuickSwitch = false
                onFilterSelected(AccountFilter.ALL)
                query = ""
            },
            onDismiss = { showQuickSwitch = false }
        )
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.label) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(s.accounts.renameAccount) },
            text = {
                NeoTextField(
                    value = text,
                    onValueChange = { text = it.take(40) },
                    placeholder = s.accounts.renameHint,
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
 * Blok header beranda bersama untuk layout Grid dan Daftar:
 * 1. Tombol menu + judul + avatar ganti akun cepat
 * 2. Tab segmen filter
 * 3. Kartu akun aktif/terakhir (bila ada & filter Semua tanpa pencarian)
 * 4. Banner animasi v1.6.x
 * 5. Baris hitungan + toggle Grid/Daftar
 * 6. Kolom pencarian + caption "Akun lainnya" bila relevan
 */
@Composable
private fun HomeHeaderBlock(
    accounts: List<MuseAccount>,
    activeCount: Int,
    sleepCount: Int,
    selectedFilter: AccountFilter,
    query: String,
    mainColor: Color,
    headerAvatarAccount: MuseAccount?,
    activeCardAccount: MuseAccount?,
    activeCardLabel: String?,
    showOtherHeader: Boolean,
    bannerScrollOffsetPx: Int,
    mascotAnimation: Boolean,
    warmAccountIds: Set<String>,
    uiSettings: UiSettings,
    onOpenDrawer: () -> Unit,
    onOpenQuickSwitch: () -> Unit,
    onFilterSelected: (AccountFilter) -> Unit,
    onQueryChange: (String) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onLongPressAccount: (MuseAccount) -> Unit,
    onUiSettingsChange: (UiSettings) -> Unit,
    onPickProfile: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header beranda
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NeoIconButton(
                icon = NeoIcons.Menu,
                contentDescription = s.nav.menuOpen,
                onClick = onOpenDrawer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.accounts.accountsTitle,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = uiSettings.textFont.family
                    ),
                    color = mainColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${accounts.size} ${s.accounts.connectedAccounts}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (headerAvatarAccount != null) {
                val avatarInteraction = remember { MutableInteractionSource() }
                ClayAvatar(
                    initials = headerAvatarAccount.initials,
                    size = 46.dp,
                    seed = headerAvatarAccount.id.hashCode(),
                    modifier = Modifier
                        .semantics { contentDescription = s.accounts.switchAccount }
                        .clickable(
                            interactionSource = avatarInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenQuickSwitch
                        )
                )
            }
        }

        // 2. SegmentedTabs filter nyata
        val filterIndex = when (selectedFilter) {
            AccountFilter.ALL -> 0
            AccountFilter.ACTIVE -> 1
            AccountFilter.NEW -> 2
        }
        SegmentedTabs(
            options = listOf(
                s.accounts.filterAll,
                s.accounts.filterActive,
                s.accounts.filterNew
            ),
            selectedIndex = filterIndex,
            onSelect = { index ->
                val next = when (index) {
                    1 -> AccountFilter.ACTIVE
                    2 -> AccountFilter.NEW
                    else -> AccountFilter.ALL
                }
                onFilterSelected(next)
            }
        )

        // 3. Kartu akun aktif/terakhir (hanya saat filter ALL dan query kosong)
        if (activeCardAccount != null && activeCardLabel != null) {
            ActiveAccountCard(
                account = activeCardAccount,
                statusLabel = activeCardLabel,
                isWarm = activeCardAccount.id in warmAccountIds,
                onOpen = { onOpenAccount(activeCardAccount) },
                onLongPress = { onLongPressAccount(activeCardAccount) }
            )
        }

        // 4. Banner v1.6.x tetap dipertahankan dalam bingkai neumorphism radius 28dp
        val bannerShape = RoundedCornerShape(28.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .neoRaised(shape = bannerShape, elevation = NeoElevation.NORMAL)
                .clip(bannerShape)
        ) {
            AnimatedBanner(
                scrollOffsetPx = bannerScrollOffsetPx,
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

        // 5. Baris hitungan + toggle Grid/Daftar
        HomeCountRow(
            activeCount = activeCount,
            sleepCount = sleepCount,
            uiSettings = uiSettings,
            onUiSettingsChange = onUiSettingsChange
        )

        // 6. Pencarian neumorphism
        NeoTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = s.accounts.searchAccounts,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (showOtherHeader) {
            Text(
                text = s.accounts.otherAccounts,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = uiSettings.textFont.family
                ),
                fontWeight = FontWeight.SemiBold,
                color = mainColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Kartu sorotan akun aktif/terakhir bergradasi 145 derajat.
 * Memakai InteractionSource sendiri agar ketuk & tekan-lama
 * memberi umpan balik tekan tanpa konflik sentuhan.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActiveAccountCard(
    account: MuseAccount,
    statusLabel: String,
    isWarm: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit
) {
    val neo = LocalNeo.current
    val shape = RoundedCornerShape(28.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val motionOn = rememberNeoMotionEnabled()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = if (motionOn) 220 else 0),
        label = "activeAccountCardScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .neoRaised(shape = shape, elevation = NeoElevation.LARGE, pressed = pressed)
            .clip(shape)
            .drawBehind {
                // Vektor arah 145deg searah jarum jam dari utara: (sin 145°, -cos 145°).
                val ux = 0.57357645f
                val uy = 0.81915206f
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val halfSpan = (ux * size.width + uy * size.height) * 0.5f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(neo.gradientStart, neo.gradientEnd),
                        start = Offset(cx - ux * halfSpan, cy - uy * halfSpan),
                        end = Offset(cx + ux * halfSpan, cy + uy * halfSpan)
                    )
                )
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOpen,
                onLongClick = onLongPress
            )
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ClayAvatar(
                initials = account.initials,
                size = 54.dp,
                seed = account.id.hashCode(),
                white = true
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = statusLabel,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.06.em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = account.label,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = account.lastOpenedText,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AgentStatusPill(agentStatusFor(account, isWarm))
        }
    }
}

/** Baris hitungan akun aktif/sleep + chip toggle Grid/Daftar. */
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
            color = mainTextColor(uiSettings),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeLayout.entries.forEach { layout ->
                NeoChip(
                    text = when (layout) {
                        HomeLayout.GRID -> s.accounts.layoutGrid
                        HomeLayout.LIST -> s.accounts.layoutList
                    },
                    selected = uiSettings.homeLayout == layout,
                    onClick = { onUiSettingsChange(uiSettings.copy(homeLayout = layout)) }
                )
            }
        }
    }
}

/** Kartu keadaan kosong supaya pesan tidak telanjang di atas wallpaper/latar. */
@Composable
private fun EmptyAccountsCard(cardColor: Color) {
    val s = LocalAppStrings.current
    NeoCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        containerColor = cardColor
    ) {
        Text(
            text = s.accounts.noAccounts,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

/** Kartu pintasan menuju layar Ruang (dipakai bersama oleh Grid dan Daftar). */
@Composable
private fun RoomsEntryCard(
    cardColor: Color,
    onOpenRooms: () -> Unit
) {
    val s = LocalAppStrings.current
    val neo = LocalNeo.current
    NeoCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        containerColor = cardColor,
        onClick = onOpenRooms
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = NeoIcons.Group,
                contentDescription = null,
                tint = neo.accentText,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = s.workspace.roomsTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Kartu baris akun neumorphism (layout Daftar).
 * Ketuk kartu membuka akun, tekan-lama membuka sheet kelola.
 */
@Composable
private fun AccountRow(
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
    NeoCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        containerColor = cardColor,
        onClick = onOpen,
        onLongClick = onLongPress
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClayAvatar(
                    initials = account.initials,
                    size = 46.dp,
                    seed = account.id.hashCode()
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.label,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = mainColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = account.lastOpenedText,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                AgentStatusPill(agentStatusFor(account, isWarm))
                IconButton(
                    onClick = onSleepToggle,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (account.sleeping) Icons.Filled.WbSunny
                        else Icons.Filled.Bedtime,
                        contentDescription = if (account.sleeping) s.accounts.wakeAccount
                        else s.accounts.sleepAccount,
                        modifier = Modifier.size(20.dp),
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
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
            )
        }
    }
}

/**
 * Sel akun 1:1 bergaya neumorphism untuk layout Grid.
 * Memakai [NeoCard] dengan onClick/onLongClick langsung agar deteksi
 * ketuk dan tekan-lama bekerja stabil tanpa konflik gesture.
 */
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
    NeoCard(
        modifier = Modifier.aspectRatio(1f),
        shape = RoundedCornerShape(22.dp),
        containerColor = cardColor,
        onClick = onOpen,
        onLongClick = onLongPress
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClayAvatar(
                    initials = account.initials,
                    size = 28.dp,
                    seed = account.id.hashCode()
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = account.label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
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
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            )
        }
    }
}

private fun agentStatusLabel(status: AgentStatus, s: AppStrings): String = when (status) {
    AgentStatus.ACTIVE -> s.accounts.statusActive
    AgentStatus.IDLE -> s.accounts.statusIdle
    AgentStatus.SLEEP -> s.accounts.statusSleep
    AgentStatus.EXPIRED -> s.accounts.statusSessionExpired
}

/** Pegangan tarik seragam 44x6dp untuk bottom sheet neumorphism. */
@Composable
private fun NeoSheetDragHandle() {
    val neo = LocalNeo.current
    Box(
        modifier = Modifier
            .padding(top = 12.dp, bottom = 8.dp)
            .size(width = 44.dp, height = 6.dp)
            .clip(CircleShape)
            .background(neo.shadowDark)
    )
}

/**
 * Sheet ganti akun cepat dari avatar header.
 * Menandai akun aktif/terakhir yang sama dengan [ActiveAccountCard].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickSwitchAccountSheet(
    accounts: List<MuseAccount>,
    warmAccountIds: Set<String>,
    selectedAccountId: String?,
    onSelectAccount: (MuseAccount) -> Unit,
    onManageAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val neo = LocalNeo.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { NeoSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = s.accounts.switchAccount,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                accounts.forEach { account ->
                    val statusText = agentStatusLabel(
                        agentStatusFor(account, account.id in warmAccountIds),
                        s
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectAccount(account) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ClayAvatar(
                            initials = account.initials,
                            size = 46.dp,
                            seed = account.id.hashCode()
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.label,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = statusText,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        RadioIndicator(selected = account.id == selectedAccountId)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SecondaryButton(
                text = s.accounts.manageAllAccounts,
                onClick = onManageAll,
                modifier = Modifier.fillMaxWidth(),
                textColor = neo.accentText
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Tekan-lama kartu akun: ubah nama, tidur/bangun, reset sesi, hapus. */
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { NeoSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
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
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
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
 * Layar Monitor terpisah: info perangkat/WebView dan peringatan
 * bila WebView sistem sudah lama tidak diperbarui.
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
            SolidCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                containerColor = MaterialTheme.colorScheme.errorContainer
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
        SolidCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp)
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
                PrimaryButton(
                    text = s.workspace.refresh,
                    onClick = onRefreshTelemetry,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        SolidCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp)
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

/** Layar Sesi terpisah: daftar WebView hangat dan jumlah profil cookie. */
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
        SolidCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp)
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
                PrimaryButton(
                    text = s.workspace.closeAll,
                    onClick = onCloseAllWarmTabs,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
