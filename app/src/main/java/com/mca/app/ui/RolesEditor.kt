package com.mca.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** 32-bit ARGB packed in a Long (mask keeps it positive). */
private fun argbOf(accent: AppAccent): Long =
    accent.lightPrimary.toArgb().toLong() and 0xFFFFFFFFL

/**
 * Role preset editor (v1.5.0): add, rename, re-instruct, delete and
 * reorder roles; pick a color from the six app accents (Theme.kt).
 *
 * Roles are data, not code: deleting a role never deletes rooms that
 * use it — the relay logs a warning and skips that member instead.
 *
 * All user-facing strings come from AppStrings via s.<group>.<key>.
 */
@Composable
fun RolesEditorScreen(
    roles: List<RolePreset>,
    onAddRole: (RolePreset) -> Unit,
    onUpdateRole: (RolePreset) -> Unit,
    onDeleteRole: (RolePreset) -> Unit,
    onMoveRole: (from: Int, to: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var editingRole by remember { mutableStateOf<RolePreset?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var roleToDelete by remember { mutableStateOf<RolePreset?>(null) }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = s.rooms.roomBack)
            }
            Text(
                text = s.rooms.roomRoles,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { showAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(s.rooms.addRole)
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(roles, key = { _, role -> role.id }) { index, role ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(16.dp)
                                .clip(CircleShape)
                                .background(role.color)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = role.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = role.instruction,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column {
                            IconButton(
                                onClick = { onMoveRole(index, index - 1) },
                                enabled = index > 0
                            ) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = s.rooms.roomMoveUp)
                            }
                            IconButton(
                                onClick = { onMoveRole(index, index + 1) },
                                enabled = index < roles.lastIndex
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = s.rooms.roomMoveDown)
                            }
                        }
                        IconButton(onClick = { editingRole = role }) {
                            Icon(Icons.Filled.Edit, contentDescription = s.rooms.editRole)
                        }
                        IconButton(onClick = { roleToDelete = role }) {
                            Icon(Icons.Filled.Delete, contentDescription = s.rooms.deleteRole)
                        }
                    }
                }
            }
        }
    }

    if (showAdd || editingRole != null) {
        RoleEditDialog(
            role = editingRole,
            onSave = { saved ->
                if (editingRole == null) onAddRole(saved) else onUpdateRole(saved)
                showAdd = false
                editingRole = null
            },
            onDismiss = {
                showAdd = false
                editingRole = null
            }
        )
    }

    if (roleToDelete != null) {
        AlertDialog(
            onDismissRequest = { roleToDelete = null },
            title = { Text(s.rooms.deleteRole) },
            text = { Text(s.rooms.roomDeleteRoleConfirm.replace("{n}", roleToDelete?.name ?: "")) },
            confirmButton = {
                TextButton(onClick = {
                    roleToDelete?.let { onDeleteRole(it) }
                    roleToDelete = null
                }) { Text(s.accounts.delete) }
            },
            dismissButton = {
                TextButton(onClick = { roleToDelete = null }) { Text(s.accounts.cancel) }
            }
        )
    }
}

@Composable
private fun RoleEditDialog(
    role: RolePreset?,
    onSave: (RolePreset) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf(role?.name ?: "") }
    var instruction by remember { mutableStateOf(role?.instruction ?: "") }
    var colorArgb by remember {
        // toArgb() = 32-bit ARGB. NEVER use Color.value here — that is
        // the 64-bit encoding and would store a wrong color.
        mutableStateOf(role?.colorArgb ?: argbOf(AppAccent.BLUE))
    }
    val context = androidx.compose.ui.platform.LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (role == null) s.rooms.addRole else s.rooms.editRole) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text(s.rooms.roleName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instruction,
                    onValueChange = { instruction = it.take(2000) },
                    label = { Text(s.rooms.roleInstruction) },
                    placeholder = { Text(s.rooms.roleInstructionHint) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = s.rooms.roomColor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppAccent.entries.forEach { accent ->
                        val argb = argbOf(accent)
                        val selected = argb == colorArgb
                        Box(
                            Modifier.size(36.dp)
                                .clip(CircleShape)
                                .background(accent.lightPrimary)
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            3.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { colorArgb = argb }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) {
                    android.widget.Toast.makeText(
                        context, s.rooms.roomEnterRoleName, android.widget.Toast.LENGTH_SHORT
                    ).show()
                    return@TextButton
                }
                onSave(
                    RolePreset(
                        id = role?.id ?: "role_${java.util.UUID.randomUUID().toString().replace("-", "").take(8)}",
                        name = name.trim(),
                        instruction = instruction.trim(),
                        colorArgb = colorArgb
                    )
                )
            }) { Text(s.accounts.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.accounts.cancel) }
        }
    )
}
