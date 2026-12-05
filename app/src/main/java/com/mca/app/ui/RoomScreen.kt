package com.mca.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mca.app.RoomRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Room screen (v1.5.0): room list, create/edit form, and the live run
 * view (timeline / log / results / summary).
 *
 * This screen is state-driven: MainActivity owns the rooms list and
 * the relay, and refreshes state from RoomRepository on every
 * RoomEvent. This screen never talks to a WebView directly.
 *
 * All user-facing strings come from AppStrings via s.<group>.<key>.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomScreen(
    rooms: List<Room>,
    roles: List<RolePreset>,
    accounts: List<MuseAccount>,
    activeRoom: Room?,
    isRoomActive: Boolean,
    needsAttention: Boolean,
    currentStage: RoomStage,
    quotaUsedByAccount: Map<String, Int?>,
    onSelectRoom: (Room?) -> Unit,
    onSaveRoom: (Room) -> Unit,
    onDeleteRoom: (Room) -> Unit,
    onStartRoom: (Room) -> Unit,
    onStopRoom: () -> Unit,
    onApproveReview: (Boolean) -> Unit,
    onOpenRolesEditor: () -> Unit,
    // v1.5.4 — Kantor: template peran di form, tombol Kantor di run view.
    onApplyRoleTemplate: (List<RolePreset>) -> Unit,
    // v1.5.5 — instruksi peran template mengikuti bahasa aplikasi.
    templateIndonesian: Boolean,
    onOpenOffice: (Room) -> Unit,
    // v1.5.6 — Chat per role: open a member's account WebView
    // (its warm chat) from the run view.
    onOpenChat: (MuseAccount) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var showCreate by remember { mutableStateOf(false) }
    var editingRoom by remember { mutableStateOf<Room?>(null) }
    var roomToDelete by remember { mutableStateOf<Room?>(null) }

    // v1.5.5 — system back mirrors the header back button in every
    // Room state: form -> cancel, run view -> room list, list ->
    // dashboard. Without this, Android back did nothing useful on
    // the Room screen while a run was active.
    BackHandler {
        when {
            showCreate || editingRoom != null -> {
                showCreate = false
                editingRoom = null
            }
            activeRoom != null -> onSelectRoom(null)
            else -> onBack()
        }
    }

    if (showCreate || editingRoom != null) {
        RoomFormView(
            room = editingRoom,
            roles = roles,
            accounts = accounts,
            onApplyRoleTemplate = onApplyRoleTemplate,
            templateIndonesian = templateIndonesian,
            onSave = { saved ->
                onSaveRoom(saved)
                showCreate = false
                editingRoom = null
            },
            onCancel = {
                showCreate = false
                editingRoom = null
            },
            modifier = modifier
        )
        return
    }

    if (activeRoom == null) {
        // ---- Room list ----
        Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = s.rooms.roomBack)
                }
                Text(
                    text = s.workspace.roomsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenRolesEditor) { Text(s.rooms.roomRoles) }
                Spacer(Modifier.width(4.dp))
                Button(onClick = { showCreate = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.rooms.createRoom)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (rooms.isEmpty()) {
                Text(
                    text = s.rooms.roomNoRooms,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(rooms, key = { it.id }) { room ->
                        RoomListCard(
                            room = room,
                            onOpen = { onSelectRoom(room) },
                            onEdit = { editingRoom = room },
                            onDelete = { roomToDelete = room }
                        )
                    }
                }
            }
        }
    } else {
        RoomRunView(
            room = activeRoom,
            roles = roles,
            accounts = accounts,
            isRoomActive = isRoomActive,
            needsAttention = needsAttention,
            currentStage = currentStage,
            quotaUsedByAccount = quotaUsedByAccount,
            onBack = { onSelectRoom(null) },
            onEdit = { editingRoom = activeRoom },
            onStart = { onStartRoom(activeRoom) },
            onStop = onStopRoom,
            onApproveReview = onApproveReview,
            onOpenOffice = onOpenOffice,
            onOpenChat = onOpenChat,
            modifier = modifier
        )
    }

    if (roomToDelete != null) {
        AlertDialog(
            onDismissRequest = { roomToDelete = null },
            title = { Text(s.rooms.roomDeleteConfirm) },
            text = { Text(roomToDelete?.name ?: "") },
            confirmButton = {
                TextButton(onClick = {
                    roomToDelete?.let { onDeleteRoom(it) }
                    roomToDelete = null
                }) { Text(s.accounts.delete) }
            },
            dismissButton = {
                TextButton(onClick = { roomToDelete = null }) { Text(s.accounts.cancel) }
            }
        )
    }
}

@Composable
private fun RoomListCard(
    room: Room,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = room.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                RoomStatusChip(room.status)
            }
            if (room.topic.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = room.topic,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = s.rooms.roomMembersCount.replace("{n}", room.members.size.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onEdit) { Text(s.rooms.roomEdit) }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = s.accounts.delete)
                }
            }
        }
    }
}

@Composable
private fun RoomStatusChip(status: RoomStatus) {
    val s = LocalAppStrings.current
    val label = when (status) {
        RoomStatus.IDLE -> s.rooms.roomNotStarted
        RoomStatus.RUNNING -> s.rooms.roomRunning
        RoomStatus.NEEDS_ATTENTION -> s.rooms.roomNeedsAttention
        RoomStatus.DONE -> s.rooms.roomStepDone
        RoomStatus.STOPPED -> s.rooms.roomStopped
    }
    val container = when (status) {
        RoomStatus.RUNNING -> MaterialTheme.colorScheme.primaryContainer
        RoomStatus.NEEDS_ATTENTION -> MaterialTheme.colorScheme.errorContainer
        RoomStatus.DONE -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomFormView(
    room: Room?,
    roles: List<RolePreset>,
    accounts: List<MuseAccount>,
    onApplyRoleTemplate: (List<RolePreset>) -> Unit,
    // v1.5.5 — instruksi peran template mengikuti bahasa aplikasi.
    templateIndonesian: Boolean,
    onSave: (Room) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(room?.name ?: "") }
    var topic by remember { mutableStateOf(room?.topic ?: "") }
    var selectedMembers by remember {
        mutableStateOf(
            // v1.5.6: a stored room can carry roleIds of roles that
            // were deleted or replaced (template v1.5.5) — such a
            // member showed no role at all in the form and its run
            // skipped it. Repair here, to the first role, so the
            // form never saves a dangling roleId. (The relay still
            // fails loud if one slips through from anywhere else.)
            (room?.members ?: emptyList()).map { member ->
                if (roles.any { it.id == member.roleId }) member
                else member.copy(roleId = roles.firstOrNull()?.id ?: "")
            }
        )
    }
    // v1.5.5 — template peran MENGGANTI (bukan gabung): memilih
    // template menghapus semua peran lama dulu, lalu menyimpan
    // tepat peran template itu — peran adalah satu grup template
    // dan tidak tercampur dengan grup lain. "Kosong" = jangan
    // terapkan template (peran tetap seperti sekarang, mode
    // manual); mengetuknya saat Tim Konten aktif tidak mengubah
    // apa pun. Chip yang aktif diturunkan dari daftar peran:
    // sama persis dengan template Tim Konten = Tim Konten,
    // sisanya manual.
    val templateRoles = contentTeamRoles(templateIndonesian)
    val isContentTeam = roles.map { it.id } == templateRoles.map { it.id }
    var messageCap by remember { mutableIntStateOf(room?.messageCap ?: 30) }
    var revisionRounds by remember { mutableIntStateOf(room?.revisionRounds ?: 2) }
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(
        modifier = modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        // v1.5.6: roomier form — the old 12.dp gaps made the long
        // form feel cramped and dark.
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (room == null) s.rooms.createRoom else s.rooms.roomEditTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(60) },
            label = { Text(s.rooms.roomName) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it.take(2000) },
            label = { Text(s.rooms.roomTopic) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = s.rooms.roomMembers,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        // v1.5.6: label above the chips — the old single row
        // squeezed label + two chips on narrow screens.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = s.rooms.roleTemplate,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = !isContentTeam,
                    // Kosong: jangan terapkan template apa pun (peran
                    // tetap seperti sekarang). Bukan aksi batal — tidak
                    // ada yang bisa dibatalkan dari sini.
                    onClick = {},
                    label = { Text(s.rooms.roleTemplateNone) }
                )
                FilterChip(
                    selected = isContentTeam,
                    onClick = {
                        onApplyRoleTemplate(templateRoles)
                        // Peran lama sudah dihapus oleh template (v1.5.5) —
                        // semua roleId anggota yang dipilih kini menggantung,
                        // jadi kembalikan ke peran pertama template.
                        val firstId = templateRoles.firstOrNull()?.id ?: ""
                        selectedMembers = selectedMembers.map { it.copy(roleId = firstId) }
                    },
                    label = { Text(s.rooms.roleTemplateContentTeam) }
                )
            }
        }
        accounts.forEach { account ->
            val member = selectedMembers.firstOrNull { it.accountId == account.id }
            val checked = member != null
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = checked,
                        // Audit fix (v1.5.0): at most MAX_ROOM_MEMBERS
                        // members per room. The 9th checkbox is disabled,
                        // not hidden, so the limit is visible without a
                        // new string.
                        enabled = checked || selectedMembers.size < RoomRepository.MAX_ROOM_MEMBERS,
                        onCheckedChange = { on ->
                            selectedMembers = if (on) {
                                selectedMembers + RoomMember(
                                    accountId = account.id,
                                    roleId = roles.firstOrNull()?.id ?: ""
                                )
                            } else {
                                selectedMembers.filterNot { it.accountId == account.id }
                            }
                        }
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = account.label,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (checked) {
                            // v1.5.6: the member's role is always
                            // visible next to the account — before,
                            // a dangling roleId left this row with
                            // no role shown at all, so every member
                            // silently looked like "no role" while
                            // actually defaulting to the first role.
                            Text(
                                text = roles.firstOrNull { it.id == member?.roleId }?.name
                                    ?: member?.roleId?.takeIf { it.isNotBlank() }
                                    ?: "—",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (checked) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        roles.forEach { role ->
                            FilterChip(
                                selected = member?.roleId == role.id,
                                onClick = {
                                    selectedMembers = selectedMembers.map {
                                        if (it.accountId == account.id) it.copy(roleId = role.id) else it
                                    }
                                },
                                label = { Text(role.name) },
                                leadingIcon = {
                                    Box(
                                        Modifier.size(10.dp)
                                            .clip(CircleShape)
                                            .background(role.color)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
        // v1.5.6: the two steppers grouped in one card, like the
        // member cards above — bare rows blurred into the form.
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NumberStepperRow(
                label = s.rooms.roomMessageCap,
                value = messageCap,
                range = 5..200,
                step = 5,
                onChange = { messageCap = it }
            )
            NumberStepperRow(
                label = s.rooms.roomRevisionRounds,
                value = revisionRounds,
                range = 0..5,
                step = 1,
                onChange = { revisionRounds = it }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        android.widget.Toast.makeText(
                            context, s.rooms.roomEnterName, android.widget.Toast.LENGTH_SHORT
                        ).show()
                        return@Button
                    }
                    if (selectedMembers.isEmpty()) {
                        android.widget.Toast.makeText(
                            context, s.rooms.roomSelectMember, android.widget.Toast.LENGTH_SHORT
                        ).show()
                        return@Button
                    }
                    onSave(
                        Room(
                            id = room?.id ?: "room_${java.util.UUID.randomUUID().toString().replace("-", "").take(12)}",
                            name = name.trim(),
                            topic = topic.trim(),
                            members = selectedMembers,
                            messageCap = messageCap,
                            revisionRounds = revisionRounds,
                            status = room?.status ?: RoomStatus.IDLE,
                            createdAtEpochMs = room?.createdAtEpochMs ?: System.currentTimeMillis(),
                            startedAtEpochMs = room?.startedAtEpochMs ?: 0L,
                            finishedAtEpochMs = room?.finishedAtEpochMs ?: 0L,
                            messages = room?.messages ?: emptyList(),
                            log = room?.log ?: emptyList(),
                            artifacts = room?.artifacts ?: emptyList()
                        )
                    )
                },
                modifier = Modifier.weight(1f)
            ) { Text(s.accounts.save) }
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text(s.accounts.cancel)
            }
        }
    }
}

@Composable
private fun NumberStepperRow(
    label: String,
    value: Int,
    range: IntRange,
    step: Int,
    onChange: (Int) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(
            onClick = { onChange((value - step).coerceIn(range)) },
            enabled = value > range.first
        ) { Text("−") }
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        OutlinedButton(
            onClick = { onChange((value + step).coerceIn(range)) },
            enabled = value < range.last
        ) { Text("+") }
    }
}

@Composable
private fun RoomRunView(
    room: Room,
    roles: List<RolePreset>,
    accounts: List<MuseAccount>,
    isRoomActive: Boolean,
    needsAttention: Boolean,
    currentStage: RoomStage,
    quotaUsedByAccount: Map<String, Int?>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onApproveReview: (Boolean) -> Unit,
    // v1.5.4 — Kantor: buka lantai kantor untuk ruang ini.
    onOpenOffice: (Room) -> Unit,
    // v1.5.6 — Chat per role: open a member's account WebView.
    onOpenChat: (MuseAccount) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val tabs = listOf(s.rooms.roomTimeline, s.rooms.roomLog, s.rooms.roomResults, s.rooms.roomSummary)
    var tab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = s.rooms.roomBack)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = room.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (room.topic.isNotBlank()) {
                    Text(
                        text = room.topic,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            RoomStatusChip(room.status)
        }
        Spacer(Modifier.height(8.dp))
        // Stage indicator.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                RoomStage.DRAFT to s.rooms.roomStepDraft,
                RoomStage.REVIEW to s.rooms.roomStepReview,
                RoomStage.REVISE to s.rooms.roomStepRevise
            ).forEach { (stage, label) ->
                val selected = stage == currentStage
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text(label) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else {
                        null
                    }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        // v1.5.1 fix (Bug 2): honest pre-start hint — a member whose
        // account was never opened has no logged-in WebView, so the
        // relay cannot reach muse.ai for it. openCount == 0 is the
        // signal (MainActivity increments it on every open).
        // v1.5.2: the instruction is now a proper i18n key
        // (s.rooms.roomOpenAccountFirst) instead of hardcoded English.
        val unopenedMembers = room.members.mapNotNull { member ->
            accounts.firstOrNull { it.id == member.accountId }
                ?.takeIf { it.openCount == 0 }
        }
        if (unopenedMembers.isNotEmpty() && !isRoomActive) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        text = unopenedMembers.joinToString(", ") { it.label } +
                            " — " + s.accounts.neverOpened,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = s.rooms.roomOpenAccountFirst,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isRoomActive) {
                Button(onClick = onStop, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Stop, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.rooms.stopRoom)
                }
                OutlinedButton(onClick = { onOpenOffice(room) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Store, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.rooms.officeTitle)
                }
            } else {
                Button(
                    onClick = onStart,
                    enabled = room.members.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.rooms.startRoom)
                }
                OutlinedButton(onClick = { onOpenOffice(room) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Store, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.rooms.officeTitle)
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.rooms.roomEdit)
                }
            }
        }
        // v1.5.6 — Chat per role: one button per member opens that
        // account's (warm) WebView — the same openAccount() the
        // Office screen uses — so the user can watch or talk to
        // that role's Muse while the run goes on. Horizontal scroll
        // keeps 8 members from pushing the tabs off-screen. The
        // account label is on the button because several members
        // can share one role (e.g. all Content Manager).
        if (room.members.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                room.members.forEach { member ->
                    val account = accounts.firstOrNull { it.id == member.accountId }
                    val role = roles.firstOrNull { it.id == member.roleId }
                    OutlinedButton(
                        onClick = { account?.let { onOpenChat(it) } },
                        enabled = account != null
                    ) {
                        Box(
                            Modifier.size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    role?.color ?: MaterialTheme.colorScheme.primary
                                )
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = s.misc.quickChats + " · " +
                                (role?.name ?: member.roleId.ifBlank { "—" }) +
                                " (" + (account?.label ?: member.accountId) + ")",
                            maxLines = 1
                        )
                    }
                }
            }
        }
        if (needsAttention) {
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        text = s.rooms.roomNeedsAttention,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onApproveReview(true) }) {
                            Text(s.rooms.roomApprove)
                        }
                        OutlinedButton(onClick = { onApproveReview(false) }) {
                            Text(s.rooms.roomRequestRevision)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(title) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> RoomTimelineTab(room = room, roles = roles, accounts = accounts)
            1 -> RoomLogTab(room = room)
            2 -> RoomResultsTab(room = room)
            else -> RoomSummaryTab(room = room, accounts = accounts, quotaUsedByAccount = quotaUsedByAccount)
        }
    }
}

@Composable
private fun RoomTimelineTab(
    room: Room,
    roles: List<RolePreset>,
    accounts: List<MuseAccount>
) {
    val s = LocalAppStrings.current
    if (room.messages.isEmpty()) {
        Text(
            text = s.rooms.roomNoMessages,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(4.dp)
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(room.messages, key = { it.id }) { message ->
            RoomMessageCard(message = message, roles = roles, accounts = accounts)
        }
    }
}

@Composable
private fun RoomMessageCard(
    message: RoomMessage,
    roles: List<RolePreset>,
    accounts: List<MuseAccount>
) {
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    val roleColor = roles.firstOrNull { it.name == message.roleName }?.color
        ?: MaterialTheme.colorScheme.primary
    val accountLabel = accounts.firstOrNull { it.id == message.accountId }?.label
        ?: message.accountId
    val stageLabel = when (message.stage) {
        RoomStage.DRAFT -> s.rooms.roomStepDraft
        RoomStage.REVIEW -> s.rooms.roomStepReview
        RoomStage.REVISE -> s.rooms.roomStepRevise
    }
    Card(Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(12.dp)
                        .clip(CircleShape)
                        .background(roleColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${message.roleName} · $accountLabel",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatRoomTime(message.timestampEpochMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stageLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RoomLogTab(room: Room) {
    val s = LocalAppStrings.current
    if (room.log.isEmpty()) {
        Text(
            text = s.rooms.roomNoLog,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(4.dp)
        )
        return
    }
    // Audit fix (v1.5.0): log entries are keyed by index, not by
    // timestamp+hash — two entries in the same millisecond with the
    // same text would share a key and crash LazyColumn.
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(room.log, key = { index, _ -> index }) { _, entry ->
            // v1.5.8: WARN was colorScheme.secondary — a muted
            // steel blue (#7E9CCB, ~6.0:1 on the dark log surface)
            // that washes out in practice and reads as "info"
            // next to the blue-grey timestamp. tertiary is the
            // paired bright/dark token in both schemes: #86EFAC on
            // dark (~11.9:1) and #1B6B3A on light (~6.4:1) — both
            // clear the 4.5:1 gate, and the level stays distinct
            // from ERROR (red) and INFO (onSurface). A single fixed
            // amber cannot pass both: bright amber is ~2.1:1 on
            // light, dark amber ~2.4:1 on dark. No raw hex here —
            // the component keeps reading the semantic token.
            val color = when (entry.level) {
                RoomLogLevel.ERROR -> MaterialTheme.colorScheme.error
                RoomLogLevel.WARN -> MaterialTheme.colorScheme.tertiary
                RoomLogLevel.INFO -> MaterialTheme.colorScheme.onSurface
            }
            Row {
                Text(
                    text = formatRoomTime(entry.timestampEpochMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(52.dp)
                )
                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RoomResultsTab(room: Room) {
    val s = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    if (room.artifacts.isEmpty()) {
        Text(
            text = s.rooms.roomNoResults,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(4.dp)
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(room.artifacts, key = { it.kind.name }) { artifact ->
            var expanded by remember { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = artifact.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(artifact.content))
                            android.widget.Toast.makeText(
                                context, s.rooms.roomCopied, android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }) {
                            Text(s.rooms.roomCopy)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = artifact.content,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (expanded) Int.MAX_VALUE else 6,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { expanded = !expanded }
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomSummaryTab(
    room: Room,
    accounts: List<MuseAccount>,
    quotaUsedByAccount: Map<String, Int?>
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SummaryRow(s.rooms.roomMessages, room.messages.size.toString())
        val durationMs = if (room.startedAtEpochMs > 0L && room.finishedAtEpochMs > 0L) {
            room.finishedAtEpochMs - room.startedAtEpochMs
        } else if (room.startedAtEpochMs > 0L) {
            System.currentTimeMillis() - room.startedAtEpochMs
        } else {
            0L
        }
        SummaryRow(s.rooms.roomTotalTime, formatDuration(durationMs))
        // Quota used per account (existing key s.settings.statsQuotaUsed).
        // Audit (v1.5.3, S11): show the account label, not the raw id.
        room.members.map { it.accountId }.distinct().forEach { accountId ->
            val used = quotaUsedByAccount[accountId]
            val label = accounts.firstOrNull { it.id == accountId }?.label ?: accountId
            SummaryRow(
                "${s.settings.statsQuotaUsed} ($label)",
                used?.let { "$it%" } ?: "—"
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

fun formatRoomTime(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
}

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%dh %02dm".format(hours, minutes)
    } else if (minutes > 0) {
        "%dm %02ds".format(minutes, seconds)
    } else {
        "%ds".format(seconds)
    }
}
