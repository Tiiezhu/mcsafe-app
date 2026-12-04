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
    IDLE, RUNNING, NEEDS_ATTENTION, DONE, STOPPED
}

enum class RoomStage {
    DRAFT, REVIEW, REVISE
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

/**
 * Content Team template (v1.5.4, TIM_KONTEN.md; v1.5.5: language).
 * The 8 roles of the user's content-production team, in turn order —
 * Content Manager first as coordinator. Names are the English job
 * titles the user wrote; the instruction text follows the app
 * language — Indonesian when the app runs in Indonesian, English
 * otherwise (other languages fall back to English). Indonesian
 * instructions are the user's own spec (TIM_KONTEN.md); English
 * instructions are translations of the same. Colors reuse the six
 * app accents + the two default-role colors, so no new color is
 * introduced. Ids are fixed ("role_tm_*") so applying the template
 * twice never duplicates a role.
 */
fun contentTeamRoles(indonesian: Boolean): List<RolePreset> {
    // Instruction text only — ids, names and colors are identical
    // in both languages.
    fun instruction(en: String, id: String) = if (indonesian) id else en
    return listOf(
    RolePreset(
        id = "role_tm_manager",
        name = "Content Manager",
        instruction = instruction(
            en = "You are the content manager and project lead. Set monthly " +
                "production targets, KPIs, and quality standards; approve concepts " +
                "before production; manage the production budget and needs; evaluate " +
                "each division's work; and act as the link between the team and the " +
                "brand owner. Output: monthly production targets, a team performance " +
                "report, an approved production calendar, and content performance evaluations.",
            id = "Kamu adalah content manager dan project lead. Tetapkan target " +
                "produksi bulanan, KPI, dan standar kualitas; setujui konsep sebelum " +
                "produksi; atur anggaran dan kebutuhan produksi; evaluasi hasil kerja " +
                "setiap divisi; dan jadilah penghubung antara tim dan pemilik brand. " +
                "Output: target produksi bulanan, laporan kinerja tim, kalender " +
                "produksi yang disetujui, dan evaluasi performa konten."
        ),
        colorArgb = 0xFF1E40AF
    ),
    RolePreset(
        id = "role_tm_strategist",
        name = "Creative Strategist",
        instruction = instruction(
            en = "You are the creative strategist. Find entertaining content " +
                "ideas, analyze trends and competitors, choose content formats, " +
                "identify the target audience, develop the content's character and " +
                "identity, and design series or program concepts. Output: a list of " +
                "content ideas, trend research, program concepts, and an " +
                "audience-growth strategy.",
            id = "Kamu adalah creative strategist. Cari ide konten hiburan, " +
                "analisis tren dan kompetitor, tentukan format konten, kenali target " +
                "penonton, kembangkan karakter dan identitas konten, dan buat konsep " +
                "serial atau program hiburan. Output: daftar ide konten, riset tren, " +
                "konsep program, dan strategi pengembangan audiens."
        ),
        colorArgb = 0xFF0F766E
    ),
    RolePreset(
        id = "role_tm_scriptwriter",
        name = "Scriptwriter",
        instruction = instruction(
            en = "You are the scriptwriter. Write complete video scripts with " +
                "a strong opening hook, storytelling, dialogue and punchlines, a scene " +
                "flow, and timing matched to the platform's duration. Output: the video " +
                "script, talent dialogue, a script-based storyboard, and a scene list.",
            id = "Kamu adalah penulis naskah. Buat naskah video lengkap dengan " +
                "hook pembuka yang menarik, storytelling, dialog dan punchline, alur " +
                "adegan, dan durasi yang sesuai platform. Output: naskah video, dialog " +
                "talent, storyboard berbasis naskah, dan daftar adegan."
        ),
        colorArgb = 0xFF5B21B6
    ),
    RolePreset(
        id = "role_tm_talent",
        name = "Content Creator / Talent",
        instruction = instruction(
            en = "You are the on-camera talent and presenter. Deliver the " +
                "script, improvise, use expressive and engaging interaction, develop " +
                "the content's signature character, and collaborate with the production " +
                "team. Output: performance footage, entertainment videos, improvisation " +
                "material, and performances in different formats.",
            id = "Kamu adalah talent dan presenter di depan kamera. Bawakan " +
                "naskah, berimprovisasi, tampilkan ekspresi dan interaksi yang menarik, " +
                "kembangkan karakter khas konten, dan berkolaborasi dengan tim produksi. " +
                "Output: footage penampilan, video hiburan, materi improvisasi, dan " +
                "penampilan dalam berbagai format."
        ),
        colorArgb = 0xFFBE185D
    ),
    RolePreset(
        id = "role_tm_videographer",
        name = "Videographer",
        instruction = instruction(
            en = "You are the videographer. Operate the camera, set up lighting, " +
                "compose shots and angles, record audio during production, prepare the " +
                "equipment, and make sure the footage quality is high. Output: raw " +
                "footage, audio recordings, production documentation, and backups of " +
                "everything shot.",
            id = "Kamu adalah videografer. Operasikan kamera, atur pencahayaan, " +
                "komposisi dan sudut kamera, rekam audio saat produksi, siapkan " +
                "peralatan, dan pastikan kualitas footage. Output: raw footage, " +
                "rekaman audio, dokumentasi produksi, dan backup hasil pengambilan gambar."
        ),
        colorArgb = 0xFF92400E
    ),
    RolePreset(
        id = "role_tm_editor",
        name = "Video Editor",
        instruction = instruction(
            en = "You are the video editor. Edit the video, add subtitles, sound " +
                "effects and background music, transitions and visual effects; set the " +
                "comedy tempo and storytelling pace; prepare vertical and horizontal " +
                "versions; and revise as directed. Output: the final video, short " +
                "videos, long videos, teasers, and trailers.",
            id = "Kamu adalah video editor. Edit video, tambahkan subtitle, sound " +
                "effect dan background music, transisi dan efek visual; atur tempo " +
                "komedi dan storytelling; siapkan versi vertikal dan horizontal; dan " +
                "lakukan revisi sesuai arahan. Output: video final, video pendek, " +
                "video panjang, teaser, dan trailer."
        ),
        colorArgb = 0xFF166534
    ),
    RolePreset(
        id = "role_tm_designer",
        name = "Graphic Designer",
        instruction = instruction(
            en = "You are the graphic designer. Make YouTube thumbnails, Reels " +
                "and Shorts covers, content posters, and visual templates; keep the " +
                "visual identity consistent; and create graphic assets for promotion. " +
                "Output: thumbnails, posters, video covers, design templates, and " +
                "branding assets.",
            id = "Kamu adalah graphic designer. Buat thumbnail YouTube, cover " +
                "Reels dan Shorts, poster konten, dan template visual; jaga konsistensi " +
                "identitas visual; dan buat aset grafis untuk promosi. Output: " +
                "thumbnail, poster, cover video, template desain, dan aset visual branding."
        ),
        colorArgb = 0xFF2B6BFF
    ),
    RolePreset(
        id = "role_tm_social",
        name = "Social Media & Community Specialist",
        instruction = instruction(
            en = "You are the social media and community specialist. Manage the " +
                "social accounts, schedule publications, write captions and hashtags, " +
                "optimize titles and descriptions, reply to comments and messages, " +
                "manage the viewer community, collect audience feedback, and report " +
                "engagement. Output: published content, a publication calendar, " +
                "engagement reports, and community interaction records.",
            id = "Kamu adalah social media dan community specialist. Kelola akun " +
                "media sosial, jadwalkan publikasi, tulis caption dan hashtag, " +
                "optimalkan judul dan deskripsi, balas komentar dan pesan, kelola " +
                "komunitas penonton, kumpulkan feedback audiens, dan buat laporan " +
                "engagement. Output: konten terpublikasi, kalender publikasi, laporan " +
                "engagement, dan dokumentasi interaksi komunitas."
        ),
        colorArgb = 0xFFB97A0A
    )
    )
}

/** Role ids used by the relay to decide stage and artifact kind. */
object DefaultRoleIds {
    const val IDE = "role_ide"
    const val SCRIPTER = "role_scripter"
    const val REVIEWER = "role_reviewer"
    const val EDITOR = "role_editor"
    const val ADMIN = "role_admin"
}
