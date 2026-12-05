package com.mca.app

import android.content.Context
import com.mca.app.ui.Room
import com.mca.app.ui.RoomArtifact
import com.mca.app.ui.RoomLogEntry
import com.mca.app.ui.RoomLogLevel
import com.mca.app.ui.RoomMember
import com.mca.app.ui.RoomMessage
import com.mca.app.ui.RoomStage
import com.mca.app.ui.RoomStatus
import com.mca.app.ui.RolePreset
import com.mca.app.ui.defaultRoles
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistence for Rooms + role presets (v1.5.0).
 *
 * Stored in a SEPARATE prefs file ("mcsafe_rooms") so a bug here can
 * never wipe the user's accounts (those live in
 * "muse_multi_safe_accounts" and that file name must never change).
 *
 * Stored data: room names, topics, member account ids, role ids,
 * message texts and logs — ONLY from room sessions, never from chats
 * outside a room. No cookies, tokens, or passwords are stored here.
 *
 * Size guards: a room keeps at most 500 messages and 300 log entries;
 * older entries are dropped so the prefs file cannot grow without
 * bound. Same backup discipline as AccountRepository (S3): if the
 * main JSON is corrupt, fall back to the last good backup instead of
 * returning an empty list that would overwrite everything.
 */
class RoomRepository(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ---- Role presets ----

    fun loadRoles(): List<RolePreset> {
        val raw = prefs.getString(KEY_ROLES, null)
        if (raw == null) {
            // No roles yet: restore the backup if there is one,
            // otherwise seed the defaults.
            parseRolesOrNull(prefs.getString(KEY_ROLES_BACKUP, null))?.let { good ->
                saveRoles(good)
                return good
            }
            val defaults = defaultRoles()
            saveRoles(defaults)
            return defaults
        }
        // Audit fix (v1.5.0): custom roles had no backup — a corrupt
        // roles JSON silently reset them to defaults. Fall back to
        // the last good backup, like rooms and accounts do (S3).
        return parseRolesOrNull(raw)
            ?: parseRolesOrNull(prefs.getString(KEY_ROLES_BACKUP, null))?.also { saveRoles(it) }
            ?: defaultRoles()
    }

    private fun parseRolesOrNull(raw: String?): List<RolePreset>? {
        if (raw == null) return null
        return runCatching { parseRoles(JSONArray(raw)) }.getOrNull()
    }

    fun saveRoles(roles: List<RolePreset>) {
        // Stash the last good roles JSON as backup before overwriting.
        prefs.getString(KEY_ROLES, null)?.let { current ->
            if (parseRolesOrNull(current) != null) {
                prefs.edit().putString(KEY_ROLES_BACKUP, current).apply()
            }
        }
        val array = JSONArray()
        roles.forEach { role ->
            array.put(
                JSONObject().apply {
                    put("id", role.id)
                    put("name", role.name.take(40))
                    put("instruction", role.instruction.take(2000))
                    put("colorArgb", role.colorArgb)
                }
            )
        }
        prefs.edit().putString(KEY_ROLES, array.toString()).apply()
    }

    fun addRole(role: RolePreset): List<RolePreset> {
        val updated = loadRoles() + role
        saveRoles(updated)
        return updated
    }

    fun updateRole(role: RolePreset): List<RolePreset> {
        val updated = loadRoles().map { if (it.id == role.id) role else it }
        saveRoles(updated)
        return updated
    }

    fun deleteRole(roleId: String): List<RolePreset> {
        val updated = loadRoles().filterNot { it.id == roleId }
        saveRoles(updated)
        return updated
    }

    fun moveRole(from: Int, to: Int): List<RolePreset> {
        val list = loadRoles().toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return list
        val item = list.removeAt(from)
        list.add(to, item)
        saveRoles(list)
        return list
    }

    /**
     * Role template (v1.5.4, Kantor; v1.5.5: REPLACE, not merge).
     * Applying a template DELETES all previous roles first, then
     * saves exactly the template's roles — roles are one template
     * group, never mixed with another group. "Kosong" means "don't
     * apply a template" (roles stay as they are, manual mode). No
     * new prefs field.
     *
     * Note: rooms whose members point at a deleted role are remapped
     * to the template's first role (v1.5.6, see below) instead of
     * keeping the dangling roleId; a dangling roleId from any other
     * source (a deleted role, old data) fails the run loud as
     * NEEDS_ATTENTION instead of being skipped (RoomRelay).
     */
    fun applyRoleTemplate(template: List<RolePreset>): List<RolePreset> {
        saveRoles(template)
        // v1.5.6: replacing the roles used to leave every stored room
        // pointing at deleted roleIds — the relay then skipped those
        // members until the run finished instantly as DONE. Remap
        // dangling members of ALL rooms to the template's first role:
        // the same remap the room form already applies to the room
        // being edited (RoomScreen). The relay still fails loud if a
        // dangling roleId slips through from anywhere else (a deleted
        // role, old data), so this repair can never hide a bad state.
        val firstId = template.firstOrNull()?.id ?: ""
        val validIds = template.map { it.id }.toSet()
        val rooms = loadRooms()
        var changed = false
        val repaired = rooms.map { room ->
            if (room.members.any { it.roleId !in validIds }) {
                changed = true
                room.copy(members = room.members.map { member ->
                    if (member.roleId in validIds) member
                    else member.copy(roleId = firstId)
                })
            } else room
        }
        if (changed) saveRooms(repaired)
        return loadRoles()
    }

    private fun parseRoles(array: JSONArray): List<RolePreset> =
        buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    RolePreset(
                        id = obj.getString("id"),
                        name = obj.optString("name", "Role").take(40),
                        instruction = obj.optString("instruction", "").take(2000),
                        colorArgb = obj.optLong("colorArgb", 0xFF2B6BFF)
                    )
                )
            }
        }

    // ---- Rooms ----

    fun loadRooms(): List<Room> {
        parseRooms(prefs.getString(KEY_ROOMS, null))?.let { return it }
        parseRooms(prefs.getString(KEY_ROOMS_BACKUP, null))?.let { good ->
            saveRooms(good)
            return good
        }
        return emptyList()
    }

    fun saveRooms(rooms: List<Room>) {
        prefs.getString(KEY_ROOMS, null)?.let { current ->
            if (parseRooms(current) != null) {
                prefs.edit().putString(KEY_ROOMS_BACKUP, current).apply()
            }
        }
        val array = JSONArray()
        rooms.forEach { array.put(roomToJson(it)) }
        prefs.edit().putString(KEY_ROOMS, array.toString()).apply()
    }

    fun upsertRoom(room: Room): List<Room> {
        val rooms = loadRooms()
        // Audit fix (v1.5.0): at most MAX_ROOM_MEMBERS members per
        // room. A NEW room above the cap is rejected (the form
        // disables the 9th checkbox, so this only triggers on
        // crafted data). An EXISTING room is grandfathered so relay
        // updates (messages, status) can still persist for it.
        if (room.members.size > MAX_ROOM_MEMBERS && rooms.none { it.id == room.id }) {
            return rooms
        }
        val updated = if (rooms.any { it.id == room.id }) {
            rooms.map { if (it.id == room.id) room else it }
        } else {
            rooms + room
        }
        saveRooms(updated)
        return updated
    }

    /**
     * Audit fix (v1.5.0): when an account is deleted, drop it from
     * every room's members. Otherwise the room keeps a member whose
     * account no longer exists and the relay fails loudly on its
     * turn instead of just skipping it.
     */
    fun removeAccountFromRooms(accountId: String): List<Room> {
        val rooms = loadRooms()
        var changed = false
        val updated = rooms.map { room ->
            if (room.members.any { it.accountId == accountId }) {
                changed = true
                room.copy(members = room.members.filterNot { it.accountId == accountId })
            } else {
                room
            }
        }
        if (changed) saveRooms(updated)
        return updated
    }

    /** Audit fix (v1.5.0): "Erase all data" must include rooms and
     * roles — they live in this prefs file, not the accounts file. */
    fun clearAll() {
        prefs.edit()
            .remove(KEY_ROLES)
            .remove(KEY_ROLES_BACKUP)
            .remove(KEY_ROOMS)
            .remove(KEY_ROOMS_BACKUP)
            .apply()
    }

    fun deleteRoom(roomId: String): List<Room> {
        val updated = loadRooms().filterNot { it.id == roomId }
        saveRooms(updated)
        return updated
    }

    /** Append a message (bounded to MAX_MESSAGES_PER_ROOM). */
    fun appendMessage(roomId: String, message: RoomMessage): Room? {
        val room = loadRooms().firstOrNull { it.id == roomId } ?: return null
        val updated = room.copy(
            messages = (room.messages + message).takeLast(MAX_MESSAGES_PER_ROOM)
        )
        upsertRoom(updated)
        return updated
    }

    /** Append a log entry (bounded to MAX_LOG_PER_ROOM). */
    fun appendLog(roomId: String, entry: RoomLogEntry): Room? {
        val room = loadRooms().firstOrNull { it.id == roomId } ?: return null
        val updated = room.copy(
            log = (room.log + entry).takeLast(MAX_LOG_PER_ROOM)
        )
        upsertRoom(updated)
        return updated
    }

    /** Insert or replace the artifact of the same kind. */
    fun upsertArtifact(roomId: String, artifact: RoomArtifact): Room? {
        val room = loadRooms().firstOrNull { it.id == roomId } ?: return null
        val updated = room.copy(
            artifacts = (room.artifacts.filterNot { it.kind == artifact.kind } + artifact)
                .takeLast(MAX_ARTIFACTS_PER_ROOM)
        )
        upsertRoom(updated)
        return updated
    }

    private fun parseRooms(raw: String?): List<Room>? {
        if (raw == null) return null
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    add(roomFromJson(array.getJSONObject(i)))
                }
            }
        }.getOrNull()
    }

    private fun roomToJson(room: Room): JSONObject =
        JSONObject().apply {
            put("id", room.id)
            put("name", room.name.take(60))
            put("topic", room.topic.take(2000))
            put("members", JSONArray().apply {
                room.members.forEach { member ->
                    put(
                        JSONObject().apply {
                            put("accountId", member.accountId)
                            put("roleId", member.roleId)
                        }
                    )
                }
            })
            put("messageCap", room.messageCap.coerceIn(5, 200))
            put("revisionRounds", room.revisionRounds.coerceIn(0, 5))
            put("status", room.status.name)
            put("createdAtEpochMs", room.createdAtEpochMs)
            put("startedAtEpochMs", room.startedAtEpochMs)
            put("finishedAtEpochMs", room.finishedAtEpochMs)
            put("messages", JSONArray().apply {
                room.messages.takeLast(MAX_MESSAGES_PER_ROOM).forEach { msg ->
                    put(
                        JSONObject().apply {
                            put("id", msg.id)
                            put("roomId", msg.roomId)
                            put("accountId", msg.accountId)
                            put("roleName", msg.roleName.take(40))
                            put("stage", msg.stage.name)
                            put("text", msg.text.take(20000))
                            put("timestampEpochMs", msg.timestampEpochMs)
                        }
                    )
                }
            })
            put("log", JSONArray().apply {
                room.log.takeLast(MAX_LOG_PER_ROOM).forEach { entry ->
                    put(
                        JSONObject().apply {
                            put("timestampEpochMs", entry.timestampEpochMs)
                            // v1.5.10: batas lama 500 memotong baris diagnostik
                            // new-chat (32 butir, ~700+ karakter); 2000 cukup
                            // untuk 40 butir, ukuran total tetap dijaga (maks 300 entri).
                            put("text", entry.text.take(2000))
                            put("level", entry.level.name)
                        }
                    )
                }
            })
            put("artifacts", JSONArray().apply {
                room.artifacts.takeLast(MAX_ARTIFACTS_PER_ROOM).forEach { artifact ->
                    put(
                        JSONObject().apply {
                            put("kind", artifact.kind.name)
                            put("title", artifact.title.take(80))
                            put("content", artifact.content.take(20000))
                        }
                    )
                }
            })
        }

    private fun roomFromJson(obj: JSONObject): Room {
        val members = obj.optJSONArray("members")?.let { arr ->
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    add(
                        RoomMember(
                            accountId = m.optString("accountId", ""),
                            roleId = m.optString("roleId", "")
                        )
                    )
                }
            }
        } ?: emptyList()
        val messages = obj.optJSONArray("messages")?.let { arr ->
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    add(
                        RoomMessage(
                            id = m.optString("id", ""),
                            roomId = m.optString("roomId", ""),
                            accountId = m.optString("accountId", ""),
                            roleName = m.optString("roleName", ""),
                            stage = RoomStage.entries.firstOrNull {
                                it.name == m.optString("stage", RoomStage.DRAFT.name)
                            } ?: RoomStage.DRAFT,
                            text = m.optString("text", ""),
                            timestampEpochMs = m.optLong("timestampEpochMs", 0L)
                        )
                    )
                }
            }
        } ?: emptyList()
        val log = obj.optJSONArray("log")?.let { arr ->
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val e = arr.getJSONObject(i)
                    add(
                        RoomLogEntry(
                            timestampEpochMs = e.optLong("timestampEpochMs", 0L),
                            text = e.optString("text", ""),
                            level = RoomLogLevel.entries.firstOrNull {
                                it.name == e.optString("level", RoomLogLevel.INFO.name)
                            } ?: RoomLogLevel.INFO
                        )
                    )
                }
            }
        } ?: emptyList()
        val artifacts = obj.optJSONArray("artifacts")?.let { arr ->
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val a = arr.getJSONObject(i)
                    val kind = com.mca.app.ui.RoomArtifactKind.entries.firstOrNull {
                        it.name == a.optString("kind", "")
                    } ?: continue
                    add(
                        RoomArtifact(
                            kind = kind,
                            title = a.optString("title", ""),
                            content = a.optString("content", "")
                        )
                    )
                }
            }
        } ?: emptyList()
        return Room(
            id = obj.getString("id"),
            name = obj.optString("name", "Room").take(60),
            topic = obj.optString("topic", "").take(2000),
            members = members,
            messageCap = obj.optInt("messageCap", 30).coerceIn(5, 200),
            revisionRounds = obj.optInt("revisionRounds", 2).coerceIn(0, 5),
            status = RoomStatus.entries.firstOrNull {
                it.name == obj.optString("status", RoomStatus.IDLE.name)
            } ?: RoomStatus.IDLE,
            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L),
            startedAtEpochMs = obj.optLong("startedAtEpochMs", 0L),
            finishedAtEpochMs = obj.optLong("finishedAtEpochMs", 0L),
            messages = messages,
            log = log,
            artifacts = artifacts
        )
    }

    companion object {
        private const val PREFS_NAME = "mcsafe_rooms"
        private const val KEY_ROLES = "roles_json"
        private const val KEY_ROLES_BACKUP = "roles_json_backup"
        private const val KEY_ROOMS = "rooms_json"
        private const val KEY_ROOMS_BACKUP = "rooms_json_backup"
        private const val MAX_MESSAGES_PER_ROOM = 500
        private const val MAX_LOG_PER_ROOM = 300
        private const val MAX_ARTIFACTS_PER_ROOM = 20
        const val MAX_ROOM_MEMBERS = 8
    }
}
