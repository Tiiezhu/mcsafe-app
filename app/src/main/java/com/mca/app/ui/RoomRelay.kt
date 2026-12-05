package com.mca.app.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.net.Uri
import android.os.Build
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mca.app.AccountRepository
import com.mca.app.RoomRepository
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Room relay engine (v1.5.0).
 *
 * The app is the middleman between Muse accounts: it sends the current
 * transcript to one Muse (via its account WebView), waits for the
 * reply, saves it, and forwards it to the next member.
 *
 * =====================================================================
 * HONEST WARNINGS — READ BEFORE TOUCHING THIS FILE
 * =====================================================================
 * 1. THE muse.ai DOM WAS NEVER VERIFIED. There was no access to the
 *    live muse.ai page while writing this code. Every selector below
 *    is a GUESS from common chat-UI patterns (textarea, contenteditable,
 *    data-testid, aria-label). The relay is therefore defensive: it
 *    tries several candidate selectors in order, retries the composer
 *    for up to 20 s, polls for a reply for up to 180 s, and logs a
 *    loud WARN/ERROR (never silent) whenever a guess fails. If muse.ai
 *    changes its markup, the room stops with a clear log entry instead
 *    of pretending to work. A missing new-chat button ends the run
 *    (v1.5.5) instead of typing the room prompt into the user's
 *    active (private) chat.
 * 2. ONE-SHOT evaluateJavascript ONLY. The relay never installs a
 *    persistent hook: no window.fetch override, no Notification hook,
 *    no injected script that survives navigation. Each step is a
 *    single evaluateJavascript call whose result is read once.
 * 3. ROOM CHATS ONLY. The relay only touches the WebViews of the
 *    room's members, only while the room is running, and only while
 *    RoomModeBanner is visible. It never reads chats outside a room
 *    session and never touches passwords/OTP.
 * 4. WARM WEBVIEW LIMIT. SafeWebViewManager keeps at most
 *    MAX_WARM_WEBVIEWS = 3 warm WebViews; opening a 4th destroys the
 *    oldest. A room with more than 3 members can therefore lose a
 *    member's WebView mid-run. The relay warms each member's WebView
 *    right before its turn (via the warmAccount callback) and keeps
 *    at most 3 warm at any time — the LRU still evicts, but only
 *    members whose turn is already done.
 * 5. HOST CHECK. The relay never runs JavaScript on a WebView that
 *    left muse.ai: every turn and every evaluateJavascript call
 *    verifies the exact host first. All https stays in-WebView, so
 *    a member's WebView may be on any site opened from a chat link
 *    — typing the room prompt into a foreign page would leak the
 *    transcript to that site.
 * 6. QUOTA GUARD. Before every send, the relay checks the account's
 *    last synced weekly quota (via the provider lambda, fed from
 *    MuseAccount.usageQuota). At >= 90% used the run stops. If no
 *    snapshot exists, the relay logs that fact once per account and
 *    continues — a missing snapshot must not silently burn quota.
 * =====================================================================
 */

sealed interface RoomEvent {
    data class Log(val roomId: String, val entry: RoomLogEntry) : RoomEvent
    data class Message(val roomId: String, val message: RoomMessage) : RoomEvent
    data class StageChanged(val roomId: String, val stage: RoomStage) : RoomEvent
    data class StatusChanged(val roomId: String, val status: RoomStatus) : RoomEvent
    data class NeedsAttention(val roomId: String, val reason: String) : RoomEvent
    data class Finished(val roomId: String) : RoomEvent
}

private enum class ReviewVerdict { APPROVED, REVISION, UNCLEAR }

/** Control-flow exception: one loud failure ends the run (single finish path). */
private class RoomFailure(val reason: String) : Exception(reason)

class RoomRelay(
    private val context: Context,
    private val repository: RoomRepository,
    /** Last synced weekly used percent per account, or null if unknown. */
    private val quotaUsedPercent: (String) -> Int? = { null },
    /**
     * Warm (or return) the WebView for an account right before its
     * turn. MainActivity wires this to SafeWebViewManager. A null
     * result falls back to the pre-warmed map passed to startRoom.
     */
    private val warmAccount: (String) -> WebView? = { null }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var runJob: Job? = null
    private var approvalGate: CompletableDeferred<Boolean>? = null

    /**
     * Cancel the relay scope (v1.5.3, S15). Called from
     * MainActivity.onDestroy — the status ticker and timeout
     * watchers must not outlive the Activity.
     */
    fun cancel() {
        scope.cancel()
    }

    private val _isRoomActive = MutableStateFlow(false)
    val isRoomActive: StateFlow<Boolean> = _isRoomActive.asStateFlow()

    private val _currentStage = MutableStateFlow(RoomStage.DRAFT)
    val currentStage: StateFlow<RoomStage> = _currentStage.asStateFlow()

    private val _needsAttention = MutableStateFlow(false)
    val needsAttention: StateFlow<Boolean> = _needsAttention.asStateFlow()

    // v1.5.4 (Kantor): the account whose turn is running right now,
    // so the Office screen can animate the working member. Set just
    // before sendViaComposer (after the host check passed) and
    // cleared on EVERY exit path: after the reply arrives, on
    // RoomFailure, in runRoom's finally, and in stop(). If one path
    // forgets, a member shows "Working" forever — see §11 risk 2
    // of the v1.5.4 brief.
    private val _currentTurnAccountId = MutableStateFlow<String?>(null)
    val currentTurnAccountId: StateFlow<String?> = _currentTurnAccountId.asStateFlow()

    // v1.5.0 — pass 2: artifact titles and room notifications from
    // the same AppStrings table as the UI. Relay LOG entries stay
    // English on purpose — they are diagnostics, not UI.
    private fun stringsFor(): AppStrings {
        val code = runCatching { AccountRepository(context).getLanguageCode() }
            .getOrDefault(AppLanguage.AUTO.code)
        val language = AppLanguage.fromCode(code)
        val resolved = when (language) {
            AppLanguage.AUTO ->
                AppLanguage.fromDeviceLocale(Locale.getDefault().toLanguageTag())
                    ?: AppLanguage.ID
            else -> language
        }
        return appStringsFor(resolved)
    }

    /** Start (or resume) a room run. Ignored while a run is active. */
    fun startRoom(
        room: Room,
        roles: List<RolePreset>,
        webViews: Map<String, WebView>,
        onEvent: (RoomEvent) -> Unit
    ) {
        if (runJob?.isActive == true) return
        _isRoomActive.value = true
        _needsAttention.value = false
        _currentStage.value = RoomStage.DRAFT
        runJob = scope.launch {
            try {
                runRoom(room, roles, webViews, onEvent)
            } finally {
                _isRoomActive.value = false
                _needsAttention.value = false
                approvalGate?.complete(false)
                approvalGate = null
            }
        }
    }

    /** Stop the running room. The run ends as STOPPED with a summary. */
    fun stop() {
        runJob?.cancel()
        runJob = null
        // v1.5.4: clear the turn immediately — the cancelled run's
        // finally clears it too, but the Office screen must not
        // keep showing a working member while the job unwinds.
        _currentTurnAccountId.value = null
    }

    /** User approved the pending review — the relay continues. */
    fun approvePendingReview() {
        approvalGate?.complete(true)
    }

    /** User asked for another revision round instead of approving. */
    fun requestRevisionFromReview() {
        approvalGate?.complete(false)
    }

    // ---- Pipeline ----

    private suspend fun runRoom(
        room: Room,
        roles: List<RolePreset>,
        webViews: Map<String, WebView>,
        onEvent: (RoomEvent) -> Unit
    ) {
        val rolesById = roles.associateBy { it.id }
        val startedAt = System.currentTimeMillis()
        var current = room.copy(
            status = RoomStatus.RUNNING,
            startedAtEpochMs = if (room.startedAtEpochMs == 0L) startedAt else room.startedAtEpochMs
        )
        repository.upsertRoom(current)
        onEvent(RoomEvent.StatusChanged(room.id, RoomStatus.RUNNING))
        logRoom(room.id, "Room started", RoomLogLevel.INFO, onEvent)

        val queue = room.members.toMutableList()
        val nextStage = mutableMapOf<String, RoomStage>()
        var sentCount = current.messages.size
        var reviseRoundsUsed = 0
        var reviewFeedback: String? = null
        val quotaUnknownLogged = mutableSetOf<String>()
        var endStatus = RoomStatus.DONE
        var endReason: String? = null

        try {
            // v1.5.6: validate every member's role UP FRONT. A dangling
            // roleId used to be skipped with a WARN inside the loop —
            // when ALL members dangled (e.g. roles replaced by the
            // Tim Konten template, v1.5.5), the queue drained without
            // sending anything and the run ended instantly as DONE
            // ("start langsung finish"), with only a WARN in the log
            // tab to show for it. Fail hard instead, before any
            // message is sent: NEEDS_ATTENTION + an actionable reason.
            val danglingIds = room.members.map { it.roleId }.distinct()
                .filter { it !in rolesById }
            if (danglingIds.isNotEmpty()) throw danglingRoleFailure(danglingIds)
            while (queue.isNotEmpty()) {
                if (runJob?.isActive == false) throw CancellationException()
                if (sentCount >= room.messageCap) {
                    endReason = "Message limit reached (${room.messageCap})"
                    break
                }
                val member = queue.removeAt(0)
                // Up-front validation guarantees this; the throw is
                // belt and braces — a dangling member must never be
                // silently skipped (see above).
                val role = rolesById[member.roleId]
                    ?: throw danglingRoleFailure(listOf(member.roleId))
                // Per-turn warm-up (v1.5.0 audit fix): warm the member's
                // WebView right before its turn, so LRU eviction of an
                // earlier member cannot break a 4-8 member room. The
                // pre-warmed map is only a fallback.
                val webView = warmAccount(member.accountId)
                    ?: webViews[member.accountId]
                if (webView == null) {
                    throw RoomFailure(
                        "No WebView for account ${member.accountId} — " +
                            "open the account once before starting the room"
                    )
                }
                // v1.5.1 fix (Bug 2): warmAccount() only STARTS the
                // page load — webView.url is still null/about:blank
                // on a cold WebView, so the host check below always
                // failed right after warming. Wait up to 20 s for the
                // WebView to actually land on muse.ai first.
                // Audit fix (Critical): never run relay JavaScript on a
                // WebView that left muse.ai. All https stays in-WebView,
                // so a member's WebView may be on any site the user
                // opened from a chat link — typing the room prompt into
                // a foreign page would leak the transcript to it.
                // Audit (v1.5.3, S15): use the wait result instead of
                // re-checking the host right after waiting.
                if (!waitForMuseHost(webView)) {
                    throw RoomFailure(
                        "WebView for ${role.name} is not on muse.ai — " +
                            "open the account and return to muse.ai first"
                    )
                }
                // Quota guard (see header warning 6).
                val used = quotaUsedPercent(member.accountId)
                if (used != null && used >= QUOTA_STOP_PERCENT) {
                    logRoom(
                        room.id,
                        "Quota low for ${role.name} (${used}% used) — stopping the room",
                        RoomLogLevel.WARN, onEvent
                    )
                    notifyRoom(stringsFor().rooms.roomNeedsAttention, stringsFor().rooms.roomNotifQuotaLowBody.replace("{n}", role.name))
                    endStatus = RoomStatus.NEEDS_ATTENTION
                    endReason = "Quota low (${used}% used)"
                    break
                }
                if (used == null && quotaUnknownLogged.add(member.accountId)) {
                    logRoom(
                        room.id,
                        "No quota snapshot for ${role.name} — continuing without a quota check",
                        RoomLogLevel.WARN, onEvent
                    )
                }
                val stage = nextStage.remove(member.accountId)
                    ?: stageForRole(role)
                _currentStage.value = stage
                onEvent(RoomEvent.StageChanged(room.id, stage))
                logRoom(room.id, "${role.name}: ${stage.name} started", RoomLogLevel.INFO, onEvent)

                // Open a fresh chat for this room turn. FAIL HARD when
                // the button is not found (v1.5.5): typing the room
                // prompt into the active chat would send it to the
                // user's private conversation. The RoomFailure path
                // logs ERROR + toast + notification and ends the run
                // as NEEDS_ATTENTION instead. v1.5.7: before failing,
                // dump what buttons ARE on the page into the Room
                // log, so the next live test reveals the real label.
                if (!tryOpenNewChat(webView, room.id, onEvent)) {
                    logNewChatDiagnostics(webView, room.id, onEvent)
                    logNewChatStructure(webView, room.id, onEvent)
                    logNewChatMainStructure(webView, room.id, onEvent)
                    logNewChatHidden(webView, room.id, onEvent)
                    throw RoomFailure(
                        "Could not open a new chat for ${role.name} — the " +
                            "new-chat button was not found, so the run stopped " +
                            "instead of typing into your active (private) chat. " +
                            "The muse.ai page may have changed, or the session expired."
                    )
                }
                delay(1500L)
                if (!waitForComposer(webView)) {
                    throw RoomFailure(
                        "Composer not found for ${role.name} — the muse.ai page " +
                            "may have changed or the session expired"
                    )
                }
                val baseline = readLastAssistantText(webView)
                val prompt = buildPrompt(
                    role = role,
                    topic = room.topic,
                    stage = stage,
                    transcript = current.messages,
                    reviewFeedback = reviewFeedback
                )
                // v1.5.4: the turn starts here — host check passed,
                // quota passed, composer found. Members whose WebView
                // failed above never show as working.
                _currentTurnAccountId.value = member.accountId
                val sent = sendViaComposer(webView, prompt)
                if (!sent) {
                    throw RoomFailure(
                        "Could not send the message for ${role.name} — " +
                            "no working composer or send button was found"
                    )
                }
                logRoom(room.id, "Message sent to ${role.name} — waiting for a reply", RoomLogLevel.INFO, onEvent)
                val reply = waitForReply(webView, baseline)
                if (reply.isNullOrBlank()) {
                    throw RoomFailure(
                        "No reply from ${role.name} within ${REPLY_TIMEOUT_MS / 1000}s — " +
                            "the model may still be thinking or the page changed"
                    )
                }
                val message = RoomMessage(
                    id = "msg_" + UUID.randomUUID().toString().replace("-", "").take(12),
                    roomId = room.id,
                    accountId = member.accountId,
                    roleName = role.name,
                    stage = stage,
                    text = reply,
                    timestampEpochMs = System.currentTimeMillis()
                )
                repository.appendMessage(room.id, message)
                current = current.copy(messages = current.messages + message)
                sentCount++
                onEvent(RoomEvent.Message(room.id, message))
                // v1.5.4: the reply arrived — this member's turn is
                // over (clear #1 of 4; the next turn sets it again).
                _currentTurnAccountId.value = null
                maybeSaveArtifact(room.id, role, reply)
                logRoom(room.id, "${role.name} replied (${reply.length} chars)", RoomLogLevel.INFO, onEvent)

                // Review loop: a REVIEW reply decides what happens next.
                if (role.id == DefaultRoleIds.REVIEWER && stage == RoomStage.REVIEW) {
                    when (reviewVerdict(reply)) {
                        ReviewVerdict.APPROVED -> {
                            logRoom(room.id, "Review approved — continuing", RoomLogLevel.INFO, onEvent)
                            reviewFeedback = null
                        }
                        ReviewVerdict.REVISION -> {
                            if (reviseRoundsUsed < room.revisionRounds) {
                                reviseRoundsUsed++
                                reviewFeedback = reply
                                val scripter = room.members.firstOrNull {
                                    it.roleId == DefaultRoleIds.SCRIPTER
                                }
                                if (scripter != null) {
                                    nextStage[scripter.accountId] = RoomStage.REVISE
                                    queue.add(0, member) // reviewer again, after the revise
                                    queue.add(0, scripter)
                                    logRoom(
                                        room.id,
                                        "Revision requested (round $reviseRoundsUsed/${room.revisionRounds})",
                                        RoomLogLevel.INFO, onEvent
                                    )
                                } else {
                                    logRoom(
                                        room.id,
                                        "Revision requested but the room has no Scripter member — continuing",
                                        RoomLogLevel.WARN, onEvent
                                    )
                                }
                            } else {
                                reviewFeedback = reply
                                if (!pauseForApproval(room.id, "Revision rounds used up — your decision is needed", onEvent)) {
                                    logRoom(room.id, "No revision rounds left — continuing anyway", RoomLogLevel.WARN, onEvent)
                                }
                            }
                        }
                        ReviewVerdict.UNCLEAR -> {
                            reviewFeedback = reply
                            pauseForApproval(room.id, "The review was unclear — approve or ask for a revision", onEvent)
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            endStatus = RoomStatus.STOPPED
            endReason = "Stopped by the user"
            logRoom(room.id, "Room stopped by the user", RoomLogLevel.INFO, onEvent)
        } catch (e: RoomFailure) {
            // Single loud failure path: log + toast + notify, then the
            // finally block finishes the run exactly once.
            endStatus = RoomStatus.NEEDS_ATTENTION
            endReason = e.reason
            // v1.5.4: the failed member's turn is over (clear #2 of 4).
            _currentTurnAccountId.value = null
            logRoom(room.id, e.reason, RoomLogLevel.ERROR, onEvent)
            Toast.makeText(context, e.reason, Toast.LENGTH_LONG).show()
            notifyRoom(stringsFor().rooms.roomStopped, e.reason)
        } finally {
            // v1.5.4: every other exit (message cap, quota stop,
            // user stop, break) clears the turn too (clear #3 of 4).
            _currentTurnAccountId.value = null
            finishRun(room.id, current, endStatus, endReason, onEvent)
        }
    }

    private suspend fun pauseForApproval(
        roomId: String,
        reason: String,
        onEvent: (RoomEvent) -> Unit
    ): Boolean {
        _needsAttention.value = true
        repository.upsertRoom(
            repository.loadRooms().firstOrNull { it.id == roomId }
                // Audit fix: a missing room must NOT silently approve.
                // Returning false records "revision requested" instead
                // of approving a review nobody saw.
                ?.copy(status = RoomStatus.NEEDS_ATTENTION) ?: return false
        )
        onEvent(RoomEvent.StatusChanged(roomId, RoomStatus.NEEDS_ATTENTION))
        onEvent(RoomEvent.NeedsAttention(roomId, reason))
        logRoom(roomId, "Waiting for your decision: $reason", RoomLogLevel.WARN, onEvent)
        notifyRoom(stringsFor().rooms.roomNeedsAttention, reason)
        val gate = CompletableDeferred<Boolean>()
        approvalGate = gate
        val approved = try {
            gate.await()
        } catch (e: CancellationException) {
            false
        } finally {
            approvalGate = null
            _needsAttention.value = false
        }
        repository.loadRooms().firstOrNull { it.id == roomId }?.let { stored ->
            repository.upsertRoom(stored.copy(status = RoomStatus.RUNNING))
        }
        onEvent(RoomEvent.StatusChanged(roomId, RoomStatus.RUNNING))
        logRoom(
            roomId,
            if (approved) "Approved by you — continuing" else "Revision requested by you",
            RoomLogLevel.INFO, onEvent
        )
        return approved
    }

    private fun finishRun(
        roomId: String,
        current: Room,
        endStatus: RoomStatus,
        endReason: String?,
        onEvent: (RoomEvent) -> Unit
    ) {
        val stored = repository.loadRooms().firstOrNull { it.id == roomId } ?: current
        val finished = stored.copy(
            status = endStatus,
            finishedAtEpochMs = System.currentTimeMillis()
        )
        repository.upsertRoom(finished)
        onEvent(RoomEvent.StatusChanged(roomId, endStatus))
        endReason?.let { logRoom(roomId, it, RoomLogLevel.INFO, onEvent) }
        logRoom(roomId, "Room finished (${endStatus.name})", RoomLogLevel.INFO, onEvent)
        if (endStatus == RoomStatus.DONE) {
            notifyRoom(stringsFor().rooms.roomNotifFinishedTitle, stringsFor().rooms.roomNotifFinishedBody.replace("{n}", finished.name))
        }
        // Audit (v1.5.3, R12): the summary payload was only ever
        // consumed by MainActivity.onRoomEvent, which ignores its
        // parameter — the run end is the StatusChanged event.
        onEvent(RoomEvent.Finished(roomId))
    }

    // ---- Helpers ----

    private fun logRoom(
        roomId: String,
        text: String,
        level: RoomLogLevel,
        onEvent: (RoomEvent) -> Unit
    ) {
        val entry = RoomLogEntry(System.currentTimeMillis(), text, level)
        repository.appendLog(roomId, entry)
        onEvent(RoomEvent.Log(roomId, entry))
    }

    private fun stageForRole(role: RolePreset): RoomStage =
        if (role.id == DefaultRoleIds.REVIEWER) RoomStage.REVIEW else RoomStage.DRAFT

    /**
     * v1.5.6: a member whose role was deleted or replaced (template
     * v1.5.5, or a deleted role) must stop the run LOUDLY as
     * NEEDS_ATTENTION — with a reason the user can act on (open Edit
     * room, pick roles, start again) — instead of being silently
     * skipped until the run ends instantly as DONE. The RoomFailure
     * path logs ERROR + toast + notification and ends the run.
     */
    private fun danglingRoleFailure(roleIds: List<String>): RoomFailure =
        RoomFailure(
            "Role no longer exists (${roleIds.joinToString(", ")}) — " +
                "open Edit room, pick a role for each member, then start again"
        )

    private fun maybeSaveArtifact(roomId: String, role: RolePreset, text: String) {
        // Matched by role ID, not by name — names are user-editable.
        val s = stringsFor()
        val (kind, title) = when (role.id) {
            DefaultRoleIds.SCRIPTER -> RoomArtifactKind.SCRIPT to s.rooms.roomArtifactScript
            DefaultRoleIds.EDITOR -> RoomArtifactKind.EDIT_PLAN to s.rooms.roomArtifactEditPlan
            DefaultRoleIds.ADMIN -> RoomArtifactKind.CAPTION to s.rooms.roomArtifactCaption
            else -> return
        }
        repository.upsertArtifact(roomId, RoomArtifact(kind, title, text))
    }

    private fun buildPrompt(
        role: RolePreset,
        topic: String,
        stage: RoomStage,
        transcript: List<RoomMessage>,
        reviewFeedback: String?
    ): String {
        val stageInstruction = when (stage) {
            RoomStage.DRAFT -> "Write the first draft for the topic above."
            RoomStage.REVIEW -> "Review the latest draft above. Reply with APPROVED " +
                "if it is good to proceed, or REVISION NEEDED followed by " +
                "concrete points to fix."
            RoomStage.REVISE -> "Revise the draft using the review feedback below. " +
                "Output the full revised draft."
        }
        val transcriptText = transcript.takeLast(6).joinToString("\n\n") { msg ->
            "[${msg.roleName}]: ${msg.text.take(MAX_MESSAGE_CHARS)}"
        }.take(MAX_TRANSCRIPT_CHARS)
        return buildString {
            append("[Role: ${role.name}]\n")
            append(role.instruction)
            append("\n\nTopic: $topic\n")
            if (transcriptText.isNotBlank()) {
                append("\nConversation so far:\n$transcriptText\n")
            }
            if (stage == RoomStage.REVISE && !reviewFeedback.isNullOrBlank()) {
                append("\nReview feedback:\n${reviewFeedback.take(MAX_MESSAGE_CHARS)}\n")
            }
            if (stageInstruction.isNotBlank()) append("\n$stageInstruction")
        }
    }

    private fun reviewVerdict(text: String): ReviewVerdict {
        val lower = text.lowercase(Locale.ROOT)
        val revisionWords = listOf(
            "revision needed", "revisi", "perbaiki", "kurang",
            "tolak", "needs revision", "perlu diperbaiki", "belum disetujui",
            // Audit (v1.5.3, S8): "tidak setuju" contains "setuju",
            // so without these the approval check below wins first.
            "tidak setuju", "tidak disetujui"
        )
        val approvedWords = listOf(
            "approved", "disetujui", "setuju", "good to proceed",
            "no revision", "lolos"
        )
        // Revision signals win: a review can say "good, but fix X".
        if (revisionWords.any { lower.contains(it) }) return ReviewVerdict.REVISION
        if (approvedWords.any { lower.contains(it) }) return ReviewVerdict.APPROVED
        return ReviewVerdict.UNCLEAR
    }

    // ---- WebView / DOM interaction (all selectors UNVERIFIED) ----

    // Audit fix (v1.5.0): evaluateJavascript has no timeout by
    // itself — if the WebView is destroyed while a call is pending,
    // the callback may never fire and the run would hang forever.
    // A hung call now returns null after EVAL_TIMEOUT_MS, and the
    // caller treats it as a loud step failure. The host gate is
    // defense in depth for a page that navigates away mid-turn.
    private suspend fun evalJs(webView: WebView, script: String): String? =
        withTimeoutOrNull(EVAL_TIMEOUT_MS) {
            if (!isOnMuseHost(webView)) return@withTimeoutOrNull null
            suspendCancellableCoroutine { cont ->
                runCatching {
                    webView.evaluateJavascript(script) { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

    /** Exact host only — the same rule as the JS bridge (H3). */
    private fun isOnMuseHost(webView: WebView): Boolean =
        runCatching {
            Uri.parse(webView.url).host?.lowercase() == "muse.ai"
        }.getOrDefault(false)

    /**
     * v1.5.1 fix (Bug 2): a page load is asynchronous — after
     * warmAccount() the WebView is still on about:blank for a
     * while. Poll until it actually lands on muse.ai (every
     * 500 ms, 20 s deadline); false if it never arrives, and the
     * caller then fails loud with the usual RoomFailure.
     */
    private suspend fun waitForMuseHost(webView: WebView): Boolean {
        val deadlineMs = System.currentTimeMillis() + 20_000L
        while (System.currentTimeMillis() < deadlineMs) {
            if (isOnMuseHost(webView)) return true
            delay(500L)
        }
        return isOnMuseHost(webView)
    }

    /** evaluateJavascript returns a JSON-encoded string; decode it. */
    private fun decodeJsString(raw: String?): String? {
        if (raw == null || raw == "null") return null
        return runCatching {
            org.json.JSONArray("[$raw]").optString(0)
        }.getOrNull()
    }

    private fun selectorsJs(selectors: List<String>): String =
        selectors.joinToString(",") { JSONObject.quote(it) }

    private suspend fun findComposerIndex(webView: WebView): Int {
        val script = "(function(){var s=[${selectorsJs(COMPOSER_SELECTORS)}];" +
            "for(var i=0;i<s.length;i++){var el=document.querySelector(s[i]);" +
            "if(el&&el.offsetParent!==null)return i;}return -1;})()"
        return evalJs(webView, script)?.trim()?.toIntOrNull() ?: -1
    }

    private suspend fun waitForComposer(webView: WebView): Boolean {
        val deadline = System.currentTimeMillis() + COMPOSER_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            if (findComposerIndex(webView) >= 0) return true
            delay(1000L)
        }
        return false
    }

    /**
     * Tap the "new chat" control. Matches a button/link whose
     * visible text, aria-label, or title CONTAINS one of the
     * needles ("new chat" / "chat baru" plus generic variants),
     * or the [data-testid*="new-chat"] control. Retries 3 times
     * with a pause — the sidebar may still be loading on the
     * first attempt. v1.5.11: the live 11:47 diagnostics list
     * (32 buttons, complete) has NO "(ikon …)" entry and NO
     * "obrolan baru" label — the new-chat button is most likely
     * inside the chat-list panel, which is currently CLOSED
     * (the "Buka obrolan dan obrolan selingan" control opens
     * it). So on the first failed attempt, click that panel
     * opener ONCE, wait, then retry the needle search on the
     * changed DOM. v1.5.12: the panel content is still loading
     * when the next search runs (live 12:11 list still shows
     * "Memuat..." entries), so that wait is 3 s on this step
     * only; the regular retry pause stays 1.5 s. The opener is
     * navigation only (it opens the
     * list), never a typing target — and "buka obrolan" is NOT
     * a new-chat needle: it is only ever clicked as this opener
     * step. The muse.ai DOM was never verified live — if none of
     * these match, the caller fails hard instead of using the
     * active chat (v1.5.5) and logs what buttons ARE on the page
     * (v1.5.7) so the next fix can aim at the real label.
     * v1.5.13: the live 13:02 v4 dump shows the header/sidebar
     * holds navigation only — the button must be in the main
     * content area, possibly a plain clickable div/span. So
     * after the button search (and the [data-testid] fallback)
     * finds nothing, a second pass checks clickable div/span
     * elements (pointer cursor or onclick) whose trimmed text,
     * aria-label, or title (at most 60 chars) contains one of
     * the same 7 needles. The short-text guard is what separates
     * a real control from an ordinary message bubble (default
     * cursor, long text).
     * v1.5.14: the live 13:22 run still failed — the v3 list
     * is now complete (48 items, cap not hit) with no needle
     * label anywhere, the clickable-div/span pass found
     * nothing, and the v4-main line never appeared (the page
     * has no <main> or [role="main"]). The button is not in
     * the reachable light DOM at all. Two hiding places
     * remain that plain querySelectorAll cannot see: shadow
     * DOM and iframes. So a fourth pass, only after the three
     * light-DOM passes fail, walks every shadow host and
     * repeats the same needle matching inside each shadow
     * root (buttons/links first, then the [data-testid]
     * fallback, then clickable div/span with the same 60-char
     * guard). shadowRoot access is same-origin by nature.
     * v1.5.15: a live Brave screenshot (13:40) ends the hunt
     * for the button's label: the new-chat control is the "+"
     * beside the side-chat list heading, and tapping it opens
     * /thread/new on the same origin. That "+" label never
     * appeared in any diagnostics list, so no needle can aim
     * at it — instead, after the four click passes fail in an
     * attempt, tryNavigateNewThread navigates to the relative
     * path /thread/new (no new URL guessed: the origin is the
     * page already open), polls the URL, and only returns true
     * once the composer is ready. The retry loop, the 3 s
     * panel wait, the 1.5 s retry delay, and the fail-hard are
     * unchanged.
     */
    private suspend fun tryOpenNewChat(
        webView: WebView,
        roomId: String,
        onEvent: (RoomEvent) -> Unit
    ): Boolean {
        val script = "(function(){" +
            "var needles=['new chat','chat baru','new conversation','start new chat','obrolan baru','percakapan baru','buat chat baru'];" +
            "function hasNeedle(s){s=(s||'').toLowerCase();" +
            "for(var j=0;j<needles.length;j++){if(s.indexOf(needles[j])>=0)return true;}return false;}" +
            "var els=document.querySelectorAll('button, a, [role=\"button\"]');" +
            "for(var i=0;i<els.length;i++){" +
            "if(hasNeedle(els[i].textContent)||hasNeedle(els[i].getAttribute('aria-label'))||hasNeedle(els[i].getAttribute('title'))){els[i].click();return 1;}}" +
            "var nc=document.querySelector('[data-testid*=\"new-chat\" i]');" +
            "if(nc){nc.click();return 1;}" +
            // v1.5.13: second pass — a clickable div/span with a
            // short needle label (a plain control, not a button).
            // Only runs when the button search found nothing.
            // The pointer-cursor/onclick test plus the 60-char
            // trimmed-text guard keep ordinary message bubbles
            // (default cursor, long text) out of the match.
            "function shortHasNeedle(s){s=(s||'').trim();return s.length<=60&&hasNeedle(s);}" +
            "var divs=document.querySelectorAll('div, span');" +
            "for(var k=0;k<divs.length;k++){" +
            "var d=divs[k];" +
            "if(!(d.hasAttribute('onclick')||getComputedStyle(d).cursor==='pointer'))continue;" +
            "if(shortHasNeedle(d.textContent)||shortHasNeedle(d.getAttribute('aria-label'))||shortHasNeedle(d.getAttribute('title'))){d.click();return 1;}}" +
            // v1.5.14: fourth pass — the button may live inside
            // a shadow root, which querySelectorAll cannot see.
            // Same 7 needles, same clickable-div/span guard.
            // Only runs when the three light-DOM passes found
            // nothing. shadowRoot access is same-origin by
            // nature — no cross-origin risk.
            "var hosts=document.querySelectorAll('*');" +
            "for(var h=0;h<hosts.length;h++){" +
            "var sr=hosts[h].shadowRoot;if(!sr)continue;" +
            "var sels=sr.querySelectorAll('button, a, [role=\"button\"]');" +
            "for(var i=0;i<sels.length;i++){" +
            "if(hasNeedle(sels[i].textContent)||hasNeedle(sels[i].getAttribute('aria-label'))||hasNeedle(sels[i].getAttribute('title'))){sels[i].click();return 1;}}" +
            "var snc=sr.querySelector('[data-testid*=\"new-chat\" i]');" +
            "if(snc){snc.click();return 1;}" +
            "var sdivs=sr.querySelectorAll('div, span');" +
            "for(var k=0;k<sdivs.length;k++){" +
            "var d=sdivs[k];" +
            "if(!(d.hasAttribute('onclick')||getComputedStyle(d).cursor==='pointer'))continue;" +
            "if(shortHasNeedle(d.textContent)||shortHasNeedle(d.getAttribute('aria-label'))||shortHasNeedle(d.getAttribute('title'))){d.click();return 1;}}}" +
            "return 0;})()"
        // v1.5.11: open the chat-list panel once (see KDoc above).
        // Same element set as the diagnostics query; the match is
        // CONTAINS "buka obrolan" (the full phrase, never bare
        // "obrolan") on text, aria-label, or title.
        val openerScript = "(function(){" +
            "var needle=" + JSONObject.quote(PANEL_OPENER_NEEDLE) + ";" +
            "function hasOpener(s){return (s||'').toLowerCase().indexOf(needle)>=0;}" +
            "var els=document.querySelectorAll('button, a, [role=\"button\"], [aria-label], [title]');" +
            "for(var i=0;i<els.length;i++){" +
            "if(hasOpener(els[i].textContent)||hasOpener(els[i].getAttribute('aria-label'))||hasOpener(els[i].getAttribute('title'))){els[i].click();return 1;}}" +
            "return 0;})()"
        var panelOpened = false
        repeat(NEW_CHAT_ATTEMPTS) { attempt ->
            if (evalJs(webView, script)?.trim() == "1") return true
            // v1.5.15: navigation fallback (see KDoc above) —
            // only after the four click passes found nothing
            // in this attempt.
            if (tryNavigateNewThread(webView, roomId, onEvent)) return true
            if (attempt < NEW_CHAT_ATTEMPTS - 1) {
                if (!panelOpened) {
                    panelOpened = true
                    evalJs(webView, openerScript)
                    // v1.5.12: the panel content is still loading
                    // when the next search runs (live 12:11 list
                    // still shows "Memuat..." entries) — wait
                    // longer on this step only.
                    delay(PANEL_LOAD_WAIT_MS)
                } else {
                    delay(NEW_CHAT_RETRY_DELAY_MS)
                }
            }
        }
        return false
    }

    /**
     * v1.5.15: navigation fallback — the last resort inside an
     * attempt, only after the four click passes found nothing.
     * A live Brave screenshot (13:40) shows the new-chat control
     * is the "+" beside the side-chat list heading, and tapping
     * it opens /thread/new on the same origin. That "+" label
     * never appeared in any diagnostics list, so clicking cannot
     * aim at it — navigate to the relative path instead. No new
     * URL is guessed: the origin is the page already open, and
     * the path is what the screenshot's address bar showed.
     * After window.location.assign the page reloads, so the
     * evaluateJavascript result cannot be trusted — fire it
     * with runCatching, ignore the result, then poll the
     * WebView URL (same 500 ms pattern as waitForMuseHost)
     * until it lands on /thread/new (10 s deadline). Only
     * return true once the composer is ready too
     * (waitForComposer), so the caller never types into the
     * wrong page. False on any timeout — the caller's
     * fail-hard then runs as before.
     */
    private suspend fun tryNavigateNewThread(
        webView: WebView,
        roomId: String,
        onEvent: (RoomEvent) -> Unit
    ): Boolean {
        if (!isOnNewThread(webView)) {
            // Fire-and-forget: the reload destroys the JS
            // context, so this call's result is meaningless.
            runCatching {
                evalJs(webView, "window.location.assign('" + NEW_THREAD_PATH + "')")
            }
            val deadlineMs = System.currentTimeMillis() + NEW_THREAD_URL_TIMEOUT_MS
            var arrived = false
            while (System.currentTimeMillis() < deadlineMs) {
                if (isOnNewThread(webView)) { arrived = true; break }
                delay(500L)
            }
            if (!arrived) return false
        }
        if (!waitForComposer(webView)) return false
        logRoom(roomId, "New-chat navigate — /thread/new", RoomLogLevel.INFO, onEvent)
        return true
    }

    /** True only on muse.ai at the /thread/new path. */
    private fun isOnNewThread(webView: WebView): Boolean =
        runCatching {
            val uri = Uri.parse(webView.url)
            uri.host?.lowercase() == "muse.ai" &&
                uri.path?.contains(NEW_THREAD_PATH) == true
        }.getOrDefault(false)

    /**
     * v1.5.7 diagnostics (v2 in v1.5.9): the new-chat button was
     * never found on the live page, so when it still isn't found,
     * dump what controls ARE on the page (up to 40 items, 40
     * chars each) plus the WebView URL into the Room log. The
     * next live test then reveals the button's real label. v2:
     * the query also covers ANY element with an aria-label (the
     * button may be a plain div), and a control with no label at
     * all is recorded as "(ikon <tag>)" instead of being skipped
     * — the new-chat button may be an icon with no name. v3 in
     * v1.5.11: the query also covers [title] (a control may be
     * a div/span with only a tooltip). One combined query keeps
     * each element once, in document order. Never throws — a
     * failed dump just logs nothing. v1.5.13: the cap is now 80
     * items (the live 13:02 list hit 40 and hid the composer
     * tail). The 2000-char per-entry log cap in RoomRepository
     * is NOT raised — a full 80-item line may be cut when saved;
     * accepted for this version.
     */
    private suspend fun logNewChatDiagnostics(
        webView: WebView,
        roomId: String,
        onEvent: (RoomEvent) -> Unit
    ) {
        val script = "(function(){try{" +
            "var els=document.querySelectorAll('button, a, [role=\"button\"], [aria-label], [title]');" +
            "var out=[];" +
            "for(var i=0;i<els.length&&out.length<$NEW_CHAT_DIAG_MAX_ITEMS;i++){" +
            "var s=((els[i].getAttribute('aria-label')||els[i].getAttribute('title')||els[i].textContent||'').trim().replace(/\\s+/g,' '));" +
            "if(s)out.push(s.slice(0,$NEW_CHAT_DIAG_LABEL_CHARS));" +
            "else out.push('(ikon '+els[i].tagName.toLowerCase()+')');}" +
            "return JSON.stringify({url:window.location.href,buttons:out});" +
            "}catch(e){return '';}})()"
        val raw = runCatching { decodeJsString(evalJs(webView, script)) }.getOrNull()
        if (raw.isNullOrBlank()) return
        val dump = runCatching {
            val obj = JSONObject(raw)
            val url = obj.optString("url")
            val arr = obj.optJSONArray("buttons")
            val labels = (0 until (arr?.length() ?: 0)).mapNotNull { arr?.optString(it) }
            "New-chat diagnostics — page: $url | buttons on page (${labels.size}): " +
                labels.joinToString(" | ")
        }.getOrNull() ?: return
        logRoom(roomId, dump, RoomLogLevel.WARN, onEvent)
    }

    /**
     * v1.5.12 diagnostics v4: the v1.5.11 panel opener works (the
     * live 12:11 DOM changed — new "Memuat..." entries, chat
     * links gone) but the button list still has no needle match
     * and no "(ikon …)" entry. The button may be a plain
     * clickable div/span in the header/sidebar, which no
     * selector so far covers (button, a, [role="button"],
     * [aria-label], [title]). So dump the STRUCTURE of the
     * header/sidebar regions: for each descendant, one
     * "tag[role]:label" item, label from aria-label, title, or
     * data-testid (first non-empty). An element is recorded only
     * if it has a label, is a BUTTON/A, or is a clickable
     * DIV/SPAN (pointer cursor or onclick) — recorded as
     * "(klik)" when it has no label. NEVER uses textContent:
     * the user's private chat titles must never enter the Log.
     * Up to 40 items, 60 chars each, one WARN line. Never
     * throws — a failed dump just logs nothing.
     */
    private suspend fun logNewChatStructure(
        webView: WebView,
        roomId: String,
        onEvent: (RoomEvent) -> Unit
    ) {
        val script = "(function(){try{" +
            "var roots=document.querySelectorAll('header, nav, [role=\"navigation\"], aside');" +
            "var out=[];" +
            "for(var r=0;r<roots.length&&out.length<$NEW_CHAT_DIAG_MAX_ITEMS;r++){" +
            "var els=roots[r].querySelectorAll('*');" +
            "for(var i=0;i<els.length&&out.length<$NEW_CHAT_DIAG_MAX_ITEMS;i++){" +
            "var el=els[i];var tag=el.tagName.toLowerCase();" +
            "var label=((el.getAttribute('aria-label')||el.getAttribute('title')||el.getAttribute('data-testid')||'').trim().replace(/\\s+/g,' '));" +
            "var role=el.getAttribute('role')||'';" +
            "var isBtn=(tag==='button'||tag==='a');" +
            "var isClickDiv=(tag==='div'||tag==='span')&&(el.hasAttribute('onclick')||getComputedStyle(el).cursor==='pointer');" +
            "if(!label&&!isBtn&&!isClickDiv)continue;" +
            "var shown=label||(isClickDiv?'(klik)':'(ikon '+tag+')');" +
            "out.push((tag+(role?'['+role+']':'')+':'+shown).slice(0,$NEW_CHAT_STRUCT_LABEL_CHARS));}}" +
            "return JSON.stringify(out);" +
            "}catch(e){return '';}})()"
        val raw = runCatching { decodeJsString(evalJs(webView, script)) }.getOrNull()
        if (raw.isNullOrBlank()) return
        val dump = runCatching {
            val arr = org.json.JSONArray(raw)
            val items = (0 until arr.length()).mapNotNull { arr.optString(it) }
                .filter { it.isNotBlank() }
            if (items.isEmpty()) return
            "New-chat structure — " + items.joinToString(" | ")
        }.getOrNull() ?: return
        logRoom(roomId, dump, RoomLogLevel.WARN, onEvent)
    }

    /**
     * v1.5.13 diagnostics v4-main: the live 13:02 v4 dump shows
     * the header/sidebar holds navigation only ("Lainnya" is the
     * last control) — the new-chat button is NOT there. It must
     * live in the main content area (e.g. a floating "+" or
     * pencil action, or above the chat list), which no structure
     * dump has covered. Same filter as v4, roots are
     * `main, [role="main"]`. NEVER uses textContent: the user's
     * private chat titles and message text must never enter the
     * Log. Up to 40 items, 60 chars each, one WARN line. Never
     * throws — a failed dump just logs nothing.
     */
    private suspend fun logNewChatMainStructure(
        webView: WebView,
        roomId: String,
        onEvent: (RoomEvent) -> Unit
    ) {
        val script = "(function(){try{" +
            "var roots=document.querySelectorAll('main, [role=\"main\"]');" +
            "var out=[];" +
            "for(var r=0;r<roots.length&&out.length<$NEW_CHAT_STRUCT_MAX_ITEMS;r++){" +
            "var els=roots[r].querySelectorAll('*');" +
            "for(var i=0;i<els.length&&out.length<$NEW_CHAT_STRUCT_MAX_ITEMS;i++){" +
            "var el=els[i];var tag=el.tagName.toLowerCase();" +
            "var label=((el.getAttribute('aria-label')||el.getAttribute('title')||el.getAttribute('data-testid')||'').trim().replace(/\\s+/g,' '));" +
            "var role=el.getAttribute('role')||'';" +
            "var isBtn=(tag==='button'||tag==='a');" +
            "var isClickDiv=(tag==='div'||tag==='span')&&(el.hasAttribute('onclick')||getComputedStyle(el).cursor==='pointer');" +
            "if(!label&&!isBtn&&!isClickDiv)continue;" +
            "var shown=label||(isClickDiv?'(klik)':'(ikon '+tag+')');" +
            "out.push((tag+(role?'['+role+']':'')+':'+shown).slice(0,$NEW_CHAT_STRUCT_LABEL_CHARS));}}" +
            "return JSON.stringify(out);" +
            "}catch(e){return '';}})()"
        val raw = runCatching { decodeJsString(evalJs(webView, script)) }.getOrNull()
        if (raw.isNullOrBlank()) return
        val dump = runCatching {
            val arr = org.json.JSONArray(raw)
            val items = (0 until arr.length()).mapNotNull { arr.optString(it) }
                .filter { it.isNotBlank() }
            if (items.isEmpty()) return
            "New-chat main — " + items.joinToString(" | ")
        }.getOrNull() ?: return
        logRoom(roomId, dump, RoomLogLevel.WARN, onEvent)
    }

    /**
     * v1.5.14 diagnostics (hidden): the live 13:22 run still
     * failed — the v3 list is complete (48 items) with no
     * needle label, and the v4-main line never appeared (no
     * <main> or [role="main"] on the page). The button is not
     * in the reachable light DOM. Two hiding places remain
     * that plain querySelectorAll cannot see: shadow DOM and
     * iframes. So when the button still isn't found, record
     * what hides there: up to 20 shadow hosts (tag + aria-label
     * / title / data-testid, or "(shadow)" when all are empty)
     * and up to 10 iframes (tag + src cut to 60 chars, or
     * "(tanpa src)", plus title/name when present). NEVER uses
     * textContent: the user's private chat content must never
     * enter the Log. One WARN line, "New-chat hidden — ...".
     * Never throws — a failed dump just logs nothing; when
     * both lists are empty, nothing is logged at all.
     */
    private suspend fun logNewChatHidden(
        webView: WebView,
        roomId: String,
        onEvent: (RoomEvent) -> Unit
    ) {
        val script = "(function(){try{" +
            "var out=[];" +
            "var hosts=document.querySelectorAll('*');" +
            "for(var h=0;h<hosts.length&&out.length<$NEW_CHAT_HIDDEN_HOSTS_MAX;h++){" +
            "var sr=hosts[h].shadowRoot;if(!sr)continue;" +
            "var tag=hosts[h].tagName.toLowerCase();" +
            "var label=((hosts[h].getAttribute('aria-label')||hosts[h].getAttribute('title')||hosts[h].getAttribute('data-testid')||'').trim().replace(/\\s+/g,' '));" +
            "out.push((tag+':'+(label||'(shadow)')).slice(0,$NEW_CHAT_STRUCT_LABEL_CHARS));}" +
            "var frs=document.querySelectorAll('iframe');" +
            "for(var f=0;f<frs.length&&f<$NEW_CHAT_HIDDEN_FRAMES_MAX;f++){" +
            "var src=(frs[f].getAttribute('src')||'').trim();" +
            "var nm=((frs[f].getAttribute('title')||frs[f].getAttribute('name')||'').trim().replace(/\\s+/g,' '));" +
            "var item='iframe:'+(src?src.slice(0,$NEW_CHAT_STRUCT_LABEL_CHARS):'(tanpa src)');" +
            "if(nm)item+=' ['+nm.slice(0,$NEW_CHAT_DIAG_LABEL_CHARS)+']';" +
            "out.push(item);}" +
            "return JSON.stringify(out);" +
            "}catch(e){return '';}})()"
        val raw = runCatching { decodeJsString(evalJs(webView, script)) }.getOrNull()
        if (raw.isNullOrBlank()) return
        val dump = runCatching {
            val arr = org.json.JSONArray(raw)
            val items = (0 until arr.length()).mapNotNull { arr.optString(it) }
                .filter { it.isNotBlank() }
            if (items.isEmpty()) return
            "New-chat hidden — " + items.joinToString(" | ")
        }.getOrNull() ?: return
        logRoom(roomId, dump, RoomLogLevel.WARN, onEvent)
    }

    private suspend fun sendViaComposer(webView: WebView, text: String): Boolean {
        val index = findComposerIndex(webView)
        if (index < 0) return false
        val sel = JSONObject.quote(COMPOSER_SELECTORS[index])
        val safeText = JSONObject.quote(text)
        val sendSels = selectorsJs(SEND_BUTTON_SELECTORS)
        val script = "(function(){" +
            "var el=document.querySelector($sel);if(!el)return 'no-composer';" +
            "try{" +
            "if(el.tagName==='TEXTAREA'){" +
            "var setter=Object.getOwnPropertyDescriptor(" +
            "window.HTMLTextAreaElement.prototype,'value').set;" +
            "setter.call(el,$safeText);" +
            "}else{el.focus();document.execCommand('insertText',false,$safeText);}" +
            "el.dispatchEvent(new Event('input',{bubbles:true}));" +
            "el.dispatchEvent(new Event('change',{bubbles:true}));" +
            "}catch(e){return 'set-failed:'+e;}" +
            "var s=[$sendSels];" +
            "for(var i=0;i<s.length;i++){" +
            "var b=document.querySelector(s[i]);" +
            "if(b&&!b.disabled&&b.offsetParent!==null){b.click();return 'sent';}}" +
            "el.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',bubbles:true}));" +
            "return 'sent-enter';})()"
        val raw = decodeJsString(evalJs(webView, script)) ?: return false
        return raw == "sent" || raw == "sent-enter"
    }

    private suspend fun readLastAssistantText(webView: WebView): String {
        val script = "(function(){" +
            "var s=[${selectorsJs(ASSISTANT_MESSAGE_SELECTORS)}];" +
            "for(var i=0;i<s.length;i++){" +
            "var els=document.querySelectorAll(s[i]);" +
            "if(els.length===0)continue;" +
            "var last=els[els.length-1];" +
            "var t=(last.innerText||'').trim();" +
            "if(t)return t;}" +
            "return '';})()"
        return decodeJsString(evalJs(webView, script)) ?: ""
    }

    private suspend fun isGenerating(webView: WebView): Boolean {
        val script = "(function(){" +
            "var s=[${selectorsJs(GENERATING_SELECTORS)}];" +
            "for(var i=0;i<s.length;i++){" +
            "var b=document.querySelector(s[i]);" +
            "if(b&&b.offsetParent!==null)return 1;}" +
            "var btns=document.querySelectorAll('button');" +
            "for(var i=0;i<btns.length;i++){" +
            "var t=(btns[i].textContent||'').toLowerCase();" +
            "if(t.indexOf('stop generating')>=0||t.indexOf('berhenti')>=0)return 1;}" +
            "return 0;})()"
        return evalJs(webView, script)?.trim() == "1"
    }

    /**
     * Poll for a new assistant reply. The reply counts as finished
     * when its text is non-empty, differs from the baseline, stays
     * identical across two polls, and no generating indicator is
     * visible. Returns null on timeout (loud failure, never silent).
     */
    private suspend fun waitForReply(webView: WebView, baseline: String): String? {
        val deadline = System.currentTimeMillis() + REPLY_TIMEOUT_MS
        var last = ""
        var stablePolls = 0
        while (System.currentTimeMillis() < deadline) {
            delay(POLL_INTERVAL_MS)
            val current = readLastAssistantText(webView)
            if (current.isBlank() || current == baseline) {
                last = ""
                stablePolls = 0
                continue
            }
            if (current == last && !isGenerating(webView)) {
                stablePolls++
                if (stablePolls >= 2) return current
            } else {
                last = current
                stablePolls = 0
            }
        }
        return null
    }

    // ---- Room notifications (own channel; MuseNotificationHelper untouched) ----

    private fun notifyRoom(title: String, body: String) {
        runCatching {
            val manager = NotificationManagerCompat.from(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ROOM,
                    "MCSafe Room",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                manager.createNotificationChannel(channel)
            }
            val intent = context.packageManager
                .getLaunchIntentForPackage(context.packageName)
            val pending = intent?.let {
                PendingIntent.getActivity(
                    context, 0, it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ROOM)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build()
            manager.notify(NOTIFICATION_ID_ROOM, notification)
        }
    }

    companion object {
        private const val CHANNEL_ROOM = "mcsafe_room"
        private const val NOTIFICATION_ID_ROOM = 9001
        private const val REPLY_TIMEOUT_MS = 180_000L
        private const val POLL_INTERVAL_MS = 2_000L
        private const val COMPOSER_WAIT_MS = 20_000L
        private const val EVAL_TIMEOUT_MS = 15_000L
        // v1.5.7: new-chat detection — the button was still not
        // found on the live page (v1.5.6 test), so try 3 times
        // with a pause (sidebar may still be loading) before
        // giving up and logging what buttons ARE on the page.
        private const val NEW_CHAT_ATTEMPTS = 3
        private const val NEW_CHAT_RETRY_DELAY_MS = 1_500L
        // v1.5.11: panel opener — the chat-list panel is closed on
        // the live page, so the new-chat button is not in the DOM
        // until this control is clicked once. Full phrase only:
        // "buka obrolan" (never bare "obrolan"). NOT a new-chat
        // needle — it only opens the panel; the needle search
        // still has to find the real new-chat button afterwards.
        private const val PANEL_OPENER_NEEDLE = "buka obrolan"
        // v1.5.12: after the panel opener is clicked, its content
        // is still loading when the next needle search runs (live
        // 12:11 diagnostics still show "Memuat..." entries) — wait
        // 3 s on that step only, before retrying the needle search.
        private const val PANEL_LOAD_WAIT_MS = 3_000L
        // v1.5.12: structure diagnostics (v4) — max item length.
        private const val NEW_CHAT_STRUCT_LABEL_CHARS = 60
        // v1.5.13: structure diagnostics cap — the header/sidebar
        // and main-area dumps record at most 40 items each.
        private const val NEW_CHAT_STRUCT_MAX_ITEMS = 40
        // v1.5.13: the live 13:02 v3 list hit the 40-item cap and
        // hid its tail (the composer area). 80 covers the whole
        // page; the constant governs v3 and v4 as before. The
        // 2000-char per-entry log cap in RoomRepository is NOT
        // raised here — a full 80-item v3 line may be cut when
        // saved; that is accepted for this version.
        // v1.5.14: hidden diagnostics — how many shadow hosts
        // and iframes the "New-chat hidden" line records.
        private const val NEW_CHAT_HIDDEN_HOSTS_MAX = 20
        private const val NEW_CHAT_HIDDEN_FRAMES_MAX = 10
        // v1.5.15: navigation fallback — relative path of the
        // fresh-thread page (see tryNavigateNewThread). The
        // origin is never written here: the WebView is already
        // on muse.ai, and the path is relative to it.
        private const val NEW_THREAD_PATH = "/thread/new"
        private const val NEW_THREAD_URL_TIMEOUT_MS = 10_000L
        private const val NEW_CHAT_DIAG_MAX_ITEMS = 80
        private const val NEW_CHAT_DIAG_LABEL_CHARS = 40
        private const val QUOTA_STOP_PERCENT = 90
        private const val MAX_TRANSCRIPT_CHARS = 6000
        private const val MAX_MESSAGE_CHARS = 1500

        // DOM selectors — ALL UNVERIFIED (see file header). Tried in
        // order; the first visible match wins.
        private val COMPOSER_SELECTORS = listOf(
            "textarea",
            "[contenteditable=\"true\"]",
            "textarea[placeholder]",
            "[data-testid*=\"composer\" i]",
            "div[contenteditable=\"true\"]",
            "[role=\"textbox\"]"
        )
        private val SEND_BUTTON_SELECTORS = listOf(
            "button[aria-label*=\"Send\" i]",
            "button[data-testid*=\"send\" i]",
            "form button[type=\"submit\"]",
            "button[aria-label*=\"Kirim\" i]"
        )
        private val ASSISTANT_MESSAGE_SELECTORS = listOf(
            "[data-message-author-role=\"assistant\"]",
            "[data-testid*=\"conversation-turn\"] [data-message-author-role=\"assistant\"]",
            "article [data-message-author-role=\"assistant\"]",
            "[class*=\"assistant\"]"
        )
        private val GENERATING_SELECTORS = listOf(
            "button[aria-label*=\"Stop\" i]",
            "[data-testid*=\"stop\" i]"
        )
    }
}

/**
 * Small banner shown while a room is running, so the user always
 * knows the app is relaying messages between accounts. MainActivity
 * places this above the current screen; the wiring agent only needs
 * to call RoomModeBanner(roomRelay) once, at the top of setContent.
 */
@Composable
fun RoomModeBanner(relay: RoomRelay, modifier: Modifier = Modifier) {
    val active by relay.isRoomActive.collectAsState()
    if (!active) return
    val s = LocalAppStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Text(
            text = s.rooms.roomRunning,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
