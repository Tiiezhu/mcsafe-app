package com.mca.app.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Room + role models (v1.5.0).
 *
 * A "Room" is a team of Muse accounts working together. Muse has no
 * Muse-to-Muse channel, so the app relays the transcript: it sends a
 * message to one Muse, reads the reply, and forwards it to the next.
 *
 * PRIVACY BOUNDARY (design tension, documented honestly): the relay
 * reads reply TEXT, but only inside a room chat, only while the room
 * is running, and only while RoomModeBanner is visible. It never reads
 * chats outside a room session and never touches passwords/OTP.
 * See RoomRelay.kt and SECURITY.md.
 */

/** A user-editable role preset (Scripter, Editor, Admin Posting, ...). */
@Immutable
data class RolePreset(
    val id: String,
    val name: String,
    val instruction: String,
    /** 32-bit ARGB packed in a Long (e.g. 0xFF2B6BFF). */
    val colorArgb: Long
) {
    /** Convert back to a Compose Color (32-bit ARGB path). */
    val color: Color get() = Color(colorArgb.toInt())
}

/** One room member: an account playing one role. */
@Immutable
data class RoomMember(
    val accountId: String,
    val roleId: String
)

enum class RoomStatus {
    IDLE, RUNNING, PAUSED, NEEDS_ATTENTION, DONE, STOPPED
}

enum class RoomStage {
    DRAFT, REVIEW, REVISE, DONE
}

@Immutable
data class Room(
    val id: String,
    val name: String,
    val topic: String,
    val members: List<RoomMember> = emptyList(),
    val messageCap: Int = 30,
    val revisionRounds: Int = 2,
    val status: RoomStatus = RoomStatus.IDLE,
    val createdAtEpochMs: Long = 0L,
    val startedAtEpochMs: Long = 0L,
    val finishedAtEpochMs: Long = 0L,
    val messages: List<RoomMessage> = emptyList(),
    val log: List<RoomLogEntry> = emptyList(),
    val artifacts: List<RoomArtifact> = emptyList()
)

@Immutable
data class RoomMessage(
    val id: String,
    val roomId: String,
    val accountId: String,
    val roleName: String,
    val stage: RoomStage,
    val text: String,
    val timestampEpochMs: Long = 0L
)

enum class RoomLogLevel {
    INFO, WARN, ERROR
}

@Immutable
data class RoomLogEntry(
    val timestampEpochMs: Long = 0L,
    val text: String,
    val level: RoomLogLevel = RoomLogLevel.INFO
)

enum class RoomArtifactKind {
    SCRIPT, EDIT_PLAN, CAPTION
}

@Immutable
data class RoomArtifact(
    val kind: RoomArtifactKind,
    val title: String,
    val content: String
)

/**
 * Default roles. Names are shown in the UI (Indonesian, user-editable);
 * instructions are prompts sent to Muse, kept in English because the
 * model follows English role prompts most reliably. Colors reuse the
 * six app accents from Theme.kt (AppAccent.lightPrimary values).
 */
fun defaultRoles(): List<RolePreset> = listOf(
    RolePreset(
        id = "role_ide",
        name = "Ide/Riset",
        instruction = "You are the idea researcher. Find fresh angles, hooks, and " +
            "trending ideas for the given topic. Reply with a short list " +
            "of the best ideas, each with one sentence explaining why it works.",
        colorArgb = 0xFF2B6BFF
    ),
    RolePreset(
        id = "role_scripter",
        name = "Scripter",
        instruction = "You are the script writer. Write a complete video script: " +
            "a strong opening hook, a clear structure, and spoken-style " +
            "lines that sound natural when read aloud.",
        colorArgb = 0xFF0E7C6B
    ),
    RolePreset(
        id = "role_reviewer",
        name = "Reviewer",
        instruction = "You are the quality reviewer. Check the latest draft for " +
            "clarity, hook strength, and factual sense. Reply with APPROVED " +
            "if it is good to proceed, or REVISION NEEDED followed by " +
            "concrete points to fix.",
        colorArgb = 0xFF6C4CF1
    ),
    RolePreset(
        id = "role_editor",
        name = "Editor",
        instruction = "You are the video edit planner. Turn the final script into " +
            "an edit plan: timestamps, cuts, transitions, on-screen text, " +
            "and music suggestions. You do not edit the video itself.",
        colorArgb = 0xFFD6336C
    ),
    RolePreset(
        id = "role_admin",
        name = "Admin Posting",
        instruction = "You are the posting admin. Write the caption, hashtags, and " +
            "a posting schedule for the final video.",
        colorArgb = 0xFFB97A0A
    )
)

/** Role ids used by the relay to decide stage and artifact kind. */
object DefaultRoleIds {
    const val IDE = "role_ide"
    const val SCRIPTER = "role_scripter"
    const val REVIEWER = "role_reviewer"
    const val EDITOR = "role_editor"
    const val ADMIN = "role_admin"
}
