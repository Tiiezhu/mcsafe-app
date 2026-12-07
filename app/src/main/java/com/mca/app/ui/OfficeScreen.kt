package com.mca.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mca.app.R
import com.mca.app.RoomRepository
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

// Kinetic-mograph easing (brief v1.5.3 §4.7), duplicated here
// because the ones in AnimatedBanner.kt are private to that file.
// Only amOut is used in this file — amSym/amMid are not copied
// over just to sit unused.
private val amOut = CubicBezierEasing(0.42f, 0f, 0f, 1f)

private const val OFFICE_CLOCK_MS = 12000
private const val THINKING_WINDOW_MS = 60_000L
private const val DESKS_PER_ROW = 3

/**
 * Member status inside a room (v1.5.4, Kantor). Derived in-memory
 * from data that already exists — never a stored field, never a
 * fake "online" dot. See [memberActivity] for the exact rules.
 */
enum class MemberActivity {
    WORKING, THINKING, OFFLINE, IDLE
}

/**
 * Derive a member's office status, checked in this exact order
 * (first match wins):
 * 1. WORKING — the room is running and this member holds the turn
 *    (message sent, reply awaited). Never while the room needs
 *    attention: a paused run shows no working animation.
 * 2. THINKING — the member replied less than 60 s ago.
 * 3. OFFLINE ("Tidak siap") — the user put the account to sleep,
 *    the session expired, or the account is gone: the member cannot
 *    take a turn right now. This is local readiness, not server
 *    presence. A healthy account that was simply never opened by
 *    hand is IDLE, not asleep (v1.5.5): openCount only counts manual
 *    opens, while the relay warms the member's WebView when its
 *    turn comes.
 * 4. IDLE — everything else.
 */
fun memberActivity(
    member: RoomMember,
    account: MuseAccount?,
    room: Room,
    isRoomActive: Boolean,
    currentTurnAccountId: String?,
    nowMs: Long
): MemberActivity {
    if (isRoomActive && room.status != RoomStatus.NEEDS_ATTENTION &&
        member.accountId == currentTurnAccountId
    ) {
        return MemberActivity.WORKING
    }
    val lastReply = room.messages.lastOrNull { it.accountId == member.accountId }
    if (lastReply != null && lastReply.timestampEpochMs > 0L) {
        val ageMs = nowMs - lastReply.timestampEpochMs
        if (ageMs in 0 until THINKING_WINDOW_MS) return MemberActivity.THINKING
    }
    if (account == null || account.sleeping ||
        account.sessionExpired
    ) {
        return MemberActivity.OFFLINE
    }
    return MemberActivity.IDLE
}

/**
 * Office floor (v1.5.4): one room's team on a 2.5D Compose-native
 * floor — flat surface + desks, fake depth from scale/offset only.
 * No 3D engine, no new image assets, no fake statistics.
 *
 * Gestures (live-test the tap-vs-drag split, brief §12): tap a
 * desk to focus it, tap the empty floor to go back, drag to pan,
 * pinch to zoom 1-2x. Rotation is read and ignored on purpose
 * (it would break the fake depth of the back rows); double-tap
 * reset is deliberately not built — the reset button does that.
 */
@Composable
fun OfficeScreen(
    room: Room?,
    rooms: List<Room>,
    roles: List<RolePreset>,
    accounts: List<MuseAccount>,
    isRoomActive: Boolean,
    needsAttention: Boolean,
    currentStage: RoomStage,
    currentTurnAccountId: String?,
    quotaUsedByAccount: Map<String, Int?>,
    mascotAnimation: Boolean,
    // v1.6.1: gaya figur + foto per anggota (picker di MainActivity).
    figureStyle: OfficeFigureStyle,
    officeAvatars: Map<String, CustomWallpaper>,
    onFigureStyleSelected: (OfficeFigureStyle) -> Unit,
    onPickOfficeAvatar: (String) -> Unit,
    onRemoveOfficeAvatar: (String) -> Unit,
    onSelectRoom: (Room) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onOpenRooms: () -> Unit,
    onApproveReview: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val s = LocalAppStrings.current
    SubScreenScaffold(
        title = s.rooms.officeTitle,
        onBack = onBack
    ) {
        if (rooms.isEmpty()) {
            // No room at all: explain and send the user to the
            // room screen, where the create form lives.
            Spacer(Modifier.height(16.dp))
            Text(
                text = s.rooms.officeNoRoom,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = s.rooms.officeCreateRoomHint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(text = s.rooms.createRoom, onClick = onOpenRooms)
            return@SubScreenScaffold
        }
        if (room == null) {
            // Drawer entry with no room selected: pick one.
            Spacer(Modifier.height(12.dp))
            rooms.forEach { candidate ->
                SolidCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectRoom(candidate) }
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = candidate.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = s.rooms.roomMembersCount
                                .replace("{n}", candidate.members.size.toString()),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        OfficeRoomStatusChip(candidate.status)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            return@SubScreenScaffold
        }
        OfficeRoomContent(
            room = room,
            roles = roles,
            accounts = accounts,
            isRoomActive = isRoomActive,
            needsAttention = needsAttention,
            currentStage = currentStage,
            currentTurnAccountId = currentTurnAccountId,
            quotaUsedByAccount = quotaUsedByAccount,
            mascotAnimation = mascotAnimation,
            figureStyle = figureStyle,
            officeAvatars = officeAvatars,
            onFigureStyleSelected = onFigureStyleSelected,
            onPickOfficeAvatar = onPickOfficeAvatar,
            onRemoveOfficeAvatar = onRemoveOfficeAvatar,
            onOpenAccount = onOpenAccount,
            onApproveReview = onApproveReview
        )
    }
}

/** Local room-status chip: RoomScreen's RoomStatusChip is private,
 * so this is a small duplicate (same labels and colors) instead of
 * refactoring RoomScreen for it. */
@Composable
private fun OfficeRoomStatusChip(status: RoomStatus) {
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

@Composable
private fun OfficeRoomContent(
    room: Room,
    roles: List<RolePreset>,
    accounts: List<MuseAccount>,
    isRoomActive: Boolean,
    needsAttention: Boolean,
    currentStage: RoomStage,
    currentTurnAccountId: String?,
    quotaUsedByAccount: Map<String, Int?>,
    mascotAnimation: Boolean,
    figureStyle: OfficeFigureStyle,
    officeAvatars: Map<String, CustomWallpaper>,
    onFigureStyleSelected: (OfficeFigureStyle) -> Unit,
    onPickOfficeAvatar: (String) -> Unit,
    onRemoveOfficeAvatar: (String) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onApproveReview: (Boolean) -> Unit
) {
    val s = LocalAppStrings.current
    val nowMs = System.currentTimeMillis()
    val accountsById = remember(accounts) { accounts.associateBy { it.id } }
    val rolesById = remember(roles) { roles.associateBy { it.id } }
    val activities = room.members.associate { member ->
        member.accountId to memberActivity(
            member = member,
            account = accountsById[member.accountId],
            room = room,
            isRoomActive = isRoomActive,
            currentTurnAccountId = currentTurnAccountId,
            nowMs = nowMs
        )
    }
    // One master clock (12 s loop), same pattern as AnimatedBanner.
    // It only runs while at least one member is WORKING or THINKING;
    // otherwise it snaps to 0 and no infinite transition exists.
    val motionOn = rememberMotionEnabled(mascotAnimation)
    val anyAnimated = activities.values.any {
        it == MemberActivity.WORKING || it == MemberActivity.THINKING
    }
    val clock = remember { Animatable(0f) }
    LaunchedEffect(motionOn, anyAnimated) {
        if (motionOn && anyAnimated) {
            while (true) {
                clock.animateTo(1f, tween(OFFICE_CLOCK_MS, easing = LinearEasing))
                clock.snapTo(0f)
            }
        } else {
            clock.snapTo(0f)
        }
    }
    val phase = clock.value

    // Focus + view state. Both reset when the room changes, so a
    // focus on an account of another room can never linger.
    var focusedAccountId by remember { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var transformOrigin by remember { mutableStateOf(TransformOrigin.Center) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(room.id) {
        focusedAccountId = null
        scale = 1f
        offset = Offset.Zero
        transformOrigin = TransformOrigin.Center
    }

    // Room status card: name, topic, status + stage chips.
    Spacer(Modifier.height(12.dp))
    SolidCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = room.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OfficeRoomStatusChip(room.status)
                if (isRoomActive) {
                    val stageLabel = when (currentStage) {
                        RoomStage.DRAFT -> s.rooms.roomStepDraft
                        RoomStage.REVIEW -> s.rooms.roomStepReview
                        RoomStage.REVISE -> s.rooms.roomStepRevise
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(text = stageLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    // Stats row: only real data (agents, messages, ready, duration).
    Spacer(Modifier.height(12.dp))
    val readyCount = room.members.count { member ->
        val a = accountsById[member.accountId]
        // v1.5.5: same rule as memberActivity — never-opened is not
        // asleep; only sleeping / expired / gone counts as not ready.
        a != null && !a.sleeping && !a.sessionExpired
    }
    val durationMs = if (room.startedAtEpochMs > 0L && room.finishedAtEpochMs > 0L) {
        room.finishedAtEpochMs - room.startedAtEpochMs
    } else if (room.startedAtEpochMs > 0L) {
        System.currentTimeMillis() - room.startedAtEpochMs
    } else {
        0L
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OfficeStatChip(
            value = "${room.members.size}/${RoomRepository.MAX_ROOM_MEMBERS}",
            label = s.rooms.roomMembers,
            modifier = Modifier.weight(1f)
        )
        OfficeStatChip(
            value = "${room.messages.size}/${room.messageCap}",
            label = s.rooms.roomMessages,
            modifier = Modifier.weight(1f)
        )
        OfficeStatChip(
            value = readyCount.toString(),
            label = s.rooms.officeReady,
            modifier = Modifier.weight(1f)
        )
        OfficeStatChip(
            value = formatDuration(durationMs),
            label = s.rooms.roomTotalTime,
            modifier = Modifier.weight(1f)
        )
    }

    // Needs-attention strip: the room never animates work above a
    // room that waits for a decision without showing this strip.
    if (needsAttention) {
        Spacer(Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    text = s.rooms.roomNeedsAttention,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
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

    // v1.6.1: pemilih gaya figur Kantor (Robot / Maskot / Foto).
    Spacer(Modifier.height(12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = s.rooms.officeFigureLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OfficeFigureStyle.entries.forEach { style ->
                FilterChip(
                    selected = figureStyle == style,
                    onClick = { onFigureStyleSelected(style) },
                    label = {
                        Text(
                            when (style) {
                                OfficeFigureStyle.ROBOT -> s.rooms.officeFigureRobot
                                OfficeFigureStyle.MASCOT -> s.rooms.officeFigureMascot
                                OfficeFigureStyle.PHOTO -> s.rooms.officeFigurePhoto
                            }
                        )
                    }
                )
            }
        }
    }

    // Floor: solid surface card, carpet inside, desks on top.
    Spacer(Modifier.height(12.dp))
    SolidCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = {
                        scale = 1f
                        offset = Offset.Zero
                        transformOrigin = TransformOrigin.Center
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = s.rooms.officeResetView
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .onSizeChanged { viewportSize = it }
                    // Tap the empty floor to clear the focus. A pure
                    // tap (no movement) passes through to this
                    // clickable; a drag is consumed by the transform
                    // detector below, so it never clears the focus.
                    // NO pressScale here (v1.5.3 diagnosis Bug 1:
                    // detectTapGestures would swallow the tap).
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            // Rotation is read and ignored on purpose:
                            // it would break the fake depth of the
                            // back rows.
                            val newScale = (scale * zoom).coerceIn(1f, 2f)
                            if (viewportSize.width > 0 && viewportSize.height > 0) {
                                transformOrigin = TransformOrigin(
                                    (centroid.x / viewportSize.width.toFloat())
                                        .coerceIn(0f, 1f),
                                    (centroid.y / viewportSize.height.toFloat())
                                        .coerceIn(0f, 1f)
                                )
                            }
                            scale = newScale
                            offset = if (newScale <= 1f) {
                                Offset.Zero
                            } else {
                                // Clamp so the floor edges cannot pass
                                // the viewport edges. The bound is exact
                                // for a centered origin and a safe
                                // approximation for a pinch centroid.
                                val maxX = (newScale - 1f) * viewportSize.width / 2f
                                val maxY = (newScale - 1f) * viewportSize.height / 2f
                                Offset(
                                    (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            }
                        }
                    }
                    .clickable { focusedAccountId = null }
            ) {
                if (room.members.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = s.rooms.roomSelectMember,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    // Transform only — the grid layout never moves.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                                this.transformOrigin = transformOrigin
                            }
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            room.members.chunked(DESKS_PER_ROW)
                                .forEachIndexed { rowIndex, rowMembers ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                            .graphicsLayer {
                                                // Back rows are smaller
                                                // and sit higher: fake
                                                // depth, transform only.
                                                if (rowIndex > 0) {
                                                    scaleX = 0.94f
                                                    scaleY = 0.94f
                                                    translationY = (-8).dp.toPx()
                                                }
                                            }
                                    ) {
                                        rowMembers.forEachIndexed { colIndex, member ->
                                            val account = accountsById[member.accountId]
                                            Desk(
                                                member = member,
                                                account = account,
                                                role = rolesById[member.roleId],
                                                activity = activities[member.accountId]
                                                    ?: MemberActivity.IDLE,
                                                messageCount = room.messages.count {
                                                    it.accountId == member.accountId
                                                },
                                                quotaUsed = quotaUsedByAccount[member.accountId],
                                                phase = phase,
                                                motionOn = motionOn,
                                                focused = focusedAccountId == member.accountId,
                                                hasFocus = focusedAccountId != null,
                                                index = rowIndex * DESKS_PER_ROW + colIndex,
                                                figureStyle = figureStyle,
                                                avatar = officeAvatars[member.accountId],
                                                onFocus = { focusedAccountId = member.accountId },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        // Pad a short last row so every
                                        // desk keeps the same width.
                                        repeat(DESKS_PER_ROW - rowMembers.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                        }
                    }
                }
            }
        }
    }

    // Gesture hint, below the floor.
    if (room.members.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = s.rooms.officeFocusHint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    // Detail strip for the focused desk.
    val focusedMember = room.members.firstOrNull { it.accountId == focusedAccountId }
    val focusedAccount = focusedMember?.let { accountsById[it.accountId] }
    if (focusedMember != null) {
        Spacer(Modifier.height(12.dp))
        val focusedRole = rolesById[focusedMember.roleId]
        val lastMessage = room.messages.lastOrNull { it.accountId == focusedMember.accountId }
        SolidCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = focusedAccount?.label ?: focusedMember.accountId,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = focusedRole?.name ?: "—",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (lastMessage != null) {
                        lastMessage.text.take(120) +
                            " · " + formatRoomTime(lastMessage.timestampEpochMs)
                    } else {
                        s.rooms.roomNoMessages
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = s.settings.statsQuotaUsed + ": " +
                        (quotaUsedByAccount[focusedMember.accountId]
                            ?.let { "$it%" } ?: "—"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (focusedAccount != null) {
                        PrimaryButton(
                            text = s.accounts.open,
                            onClick = { onOpenAccount(focusedAccount) }
                        )
                    }
                    TextButton(onClick = { focusedAccountId = null }) {
                        Text(s.rooms.officeShowAll)
                    }
                }
                // v1.6.1: foto/video anggota (gaya Foto) — dipilih
                // dari perangkat, tersimpan per akun.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { onPickOfficeAvatar(focusedMember.accountId) }
                    ) {
                        Text(s.rooms.officeAvatarPick)
                    }
                    if (officeAvatars[focusedMember.accountId] != null) {
                        TextButton(
                            onClick = { onRemoveOfficeAvatar(focusedMember.accountId) }
                        ) {
                            Text(
                                s.rooms.officeAvatarRemove,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
    // Bottom padding: the scaffold scrolls, so the last card never
    // ends flush with the screen edge.
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun OfficeStatChip(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * One desk: accent circle + initials, account name, role chip,
 * status label, typing dots, message + quota line. All motion is
 * transform/alpha from the shared master-clock [phase]; when
 * [motionOn] is off every pose is static and no infinite
 * transition is created.
 */
@Composable
private fun Desk(
    member: RoomMember,
    account: MuseAccount?,
    role: RolePreset?,
    activity: MemberActivity,
    messageCount: Int,
    quotaUsed: Int?,
    phase: Float,
    motionOn: Boolean,
    focused: Boolean,
    hasFocus: Boolean,
    index: Int,
    figureStyle: OfficeFigureStyle,
    avatar: CustomWallpaper?,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val density = LocalDensity.current
    val twoPi = (2f * PI).toFloat()
    // Entrance: stagger 40 ms per desk (same as v1.5.3 §5.4).
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enterAlpha by animateFloatAsState(
        if (entered) 1f else 0f,
        tween(220, delayMillis = index * 40, easing = amOut),
        label = "deskEnterAlpha"
    )
    val enterOffsetPx by animateFloatAsState(
        if (entered) 0f else with(density) { 8.dp.toPx() },
        tween(220, delayMillis = index * 40, easing = amOut),
        label = "deskEnterOffset"
    )
    // Focus: spring up when focused, dim the other desks.
    val focusScale by animateFloatAsState(
        if (focused) 1.06f else 1f,
        spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "deskFocusScale"
    )
    val dimAlpha by animateFloatAsState(
        if (hasFocus && !focused) 0.5f else 1f,
        tween(150),
        label = "deskDimAlpha"
    )
    // OFFLINE: drop 6dp + fade to 0.45 once on entering the status
    // (220 ms, not a loop).
    val offYPx by animateFloatAsState(
        if (activity == MemberActivity.OFFLINE) with(density) { 6.dp.toPx() } else 0f,
        tween(220, easing = amOut),
        label = "deskOffY"
    )
    val offAlpha by animateFloatAsState(
        if (activity == MemberActivity.OFFLINE) 0.45f else 1f,
        tween(220, easing = amOut),
        label = "deskOffAlpha"
    )
    // Poses from the master clock (all zero when motion is off).
    val working = motionOn && activity == MemberActivity.WORKING
    val thinking = motionOn && activity == MemberActivity.THINKING
    val bobPx = if (working) {
        with(density) { (4.dp * sin(phase * twoPi * 3.529f)).toPx() }
    } else {
        0f
    }
    val breathe = if (thinking) {
        1f + 0.04f * (0.5f + 0.5f * sin(phase * twoPi * 4.615f))
    } else {
        1f
    }
    val ringAlpha = if (working) {
        0.4f + 0.6f * (0.5f + 0.5f * sin(phase * twoPi * 7.5f))
    } else {
        0.7f
    }
    val thinkDotAlpha = if (thinking) {
        0.4f + 0.6f * (0.5f + 0.5f * sin(phase * twoPi * 4.615f))
    } else {
        0f
    }

    val accent = account?.accentColor ?: MaterialTheme.colorScheme.primary
    val roleColor = role?.color ?: MaterialTheme.colorScheme.primary
    val statusLabel = when (activity) {
        MemberActivity.WORKING -> s.rooms.officeWorking
        MemberActivity.THINKING -> s.rooms.officeThinking
        MemberActivity.OFFLINE -> s.rooms.officeOffline
        MemberActivity.IDLE -> s.rooms.officeIdle
    }
    val dotColor = when (activity) {
        MemberActivity.WORKING -> MaterialTheme.colorScheme.primary
        MemberActivity.THINKING -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    SolidCard(
        modifier = modifier.graphicsLayer {
            scaleX = focusScale
            scaleY = focusScale
            alpha = enterAlpha * dimAlpha
            translationY = enterOffsetPx
        },
        onClick = onFocus
    ) {
        Column(
            Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Avatar (48dp) + ring + thinking dot + bedtime badge.
            Box(
                modifier = Modifier.size(56.dp).graphicsLayer {
                    translationY = bobPx + offYPx
                    scaleX = breathe
                    scaleY = breathe
                    alpha = offAlpha
                },
                contentAlignment = Alignment.Center
            ) {
                if (activity == MemberActivity.WORKING) {
                    Box(
                        modifier = Modifier.size(56.dp)
                            .border(2.dp, roleColor.copy(alpha = ringAlpha), CircleShape)
                    )
                }
                // Bayangan figur (pola yang sama dengan bayangan
                // maskot di banner: elips gelap di bawah figur).
                Box(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .offset(y = (-2).dp)
                        .size(40.dp, 6.dp)
                        .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                )
                DeskFigure(
                    style = figureStyle,
                    account = account,
                    avatar = avatar,
                    accent = accent,
                    phase = phase,
                    motionOn = motionOn,
                    modifier = Modifier.size(48.dp)
                )
                if (activity == MemberActivity.THINKING) {
                    Box(
                        modifier = Modifier.align(Alignment.TopCenter)
                            .size(6.dp)
                            .background(
                                MaterialTheme.colorScheme.secondary
                                    .copy(alpha = thinkDotAlpha),
                                CircleShape
                            )
                    )
                }
                if (activity == MemberActivity.OFFLINE) {
                    Box(
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .size(20.dp)
                            .background(
                                MaterialTheme.colorScheme.surface,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Text(
                text = account?.label ?: member.accountId,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(10.dp)
                        .clip(CircleShape)
                        .background(role?.color ?: MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = role?.name ?: "—",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            // Typing dots (WORKING only; the row is always laid out
            // so desks keep equal height — dots are transparent
            // otherwise).
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.height(6.dp)
            ) {
                for (i in 0 until 3) {
                    val dotAlpha = if (activity == MemberActivity.WORKING) {
                        if (motionOn) {
                            0.3f + 0.7f * (0.5f + 0.5f * sin(
                                phase * twoPi * 10f + i * (PI.toFloat() / 4f)
                            ))
                        } else {
                            0.7f
                        }
                    } else {
                        0f
                    }
                    Box(
                        Modifier.size(4.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = dotAlpha)
                            )
                    )
                }
            }
            Text(
                text = "$messageCount ${s.rooms.roomMessages.lowercase(Locale.ROOT)} • " +
                    (quotaUsed?.let { "$it%" } ?: "—"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Figur anggota Kantor (v1.6.1): pseudo-3D Compose-native —
 * depth dari rotationX/rotationY + bayangan, tanpa engine 3D.
 * ROBOT = bentuk dasar (antena, kepala, badan); MASCOT = gambar
 * maskot; PHOTO = foto/video anggota (fallback inisial bila
 * anggota belum punya foto).
 */
@Composable
private fun DeskFigure(
    style: OfficeFigureStyle,
    account: MuseAccount?,
    avatar: CustomWallpaper?,
    accent: Color,
    phase: Float,
    motionOn: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val twoPi = (2f * PI).toFloat()
    val tiltY = if (motionOn) sin(phase * twoPi * 2.308f) * 8f else 0f
    val tiltX = if (motionOn) sin(phase * twoPi * 1.967f) * 3f else 0f
    Box(
        modifier = modifier.graphicsLayer {
            rotationY = tiltY
            rotationX = tiltX
            cameraDistance = 12f * density.density
        },
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            OfficeFigureStyle.MASCOT -> {
                Image(
                    painter = painterResource(R.drawable.mcsafe_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            }
            OfficeFigureStyle.PHOTO -> {
                if (avatar != null) {
                    // v1.6.3: foto/video anggota dipotong native ke
                    // lingkaran (clip Compose tidak memotong AndroidView).
                    CustomMediaBox(
                        kind = avatar.kind,
                        fileName = avatar.fileName,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        clip = MediaClip.CIRCLE
                    )
                } else {
                    // Belum ada foto: inisial seperti sebelumnya.
                    Box(
                        modifier = Modifier.fillMaxSize()
                            .clip(CircleShape).background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account?.initials ?: "?",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            OfficeFigureStyle.ROBOT -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    // Antena + lampu.
                    Box(
                        modifier = Modifier.size(2.dp, 5.dp)
                            .background(accent, RoundedCornerShape(1.dp))
                    )
                    Box(
                        modifier = Modifier.size(5.dp)
                            .background(accent, CircleShape)
                    )
                    // Kepala + mata.
                    Box(
                        modifier = Modifier.size(34.dp, 20.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Box(
                                Modifier.size(5.dp)
                                    .background(Color.White, CircleShape)
                            )
                            Box(
                                Modifier.size(5.dp)
                                    .background(Color.White, CircleShape)
                            )
                        }
                    }
                    // Badan.
                    Box(
                        modifier = Modifier.size(40.dp, 14.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.85f))
                    )
                }
            }
        }
    }
}
