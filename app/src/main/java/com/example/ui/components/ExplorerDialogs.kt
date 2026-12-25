package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FileUtils
import com.example.domain.model.BatchRenameConfig
import com.example.domain.model.FileItem
import com.example.i18n.LocalAppStrings
import java.io.File

@Composable
fun TextInputDialog(
    title: String,
    initialValue: String = "",
    placeholder: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun BatchRenameDialog(
    items: List<FileItem>,
    onConfirm: (BatchRenameConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var numbering by remember { mutableStateOf(true) }

    val config = BatchRenameConfig(
        prefix = prefix,
        suffix = suffix,
        findText = findText,
        replaceText = replaceText,
        addNumbering = numbering
    )
    val previewSample = items.firstOrNull()?.let {
        FileUtils.previewBatchRename(it.name, it.isDirectory, 0, config)
    }.orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.batchRename} (${items.size})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = prefix,
                    onValueChange = { prefix = it },
                    label = { Text(strings.prefixLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = suffix,
                    onValueChange = { suffix = it },
                    label = { Text(strings.suffixLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = findText,
                    onValueChange = { findText = it },
                    label = { Text(strings.findLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    label = { Text(strings.replaceLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { numbering = !numbering }
                ) {
                    Checkbox(checked = numbering, onCheckedChange = { numbering = it })
                    Text(strings.addNumbering, style = MaterialTheme.typography.bodyMedium)
                }
                if (previewSample.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                            .padding(10.dp)
                    ) {
                        Column {
                            Text(
                                text = strings.previewLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = previewSample,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(config) }) { Text(strings.applyRename) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun PropertiesDialog(
    item: FileItem,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val fileObj = remember(item.path) { if (!item.isSaf) File(item.path) else null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.properties) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PropRow(strings.propName, item.name)
                PropRow(strings.propPath, item.path)
                PropRow(strings.propType, if (item.isDirectory) "Folder" else item.mimeType)
                PropRow(
                    strings.propSize,
                    if (item.isDirectory) "${item.childCount} ${strings.items}" else "${FileUtils.formatSize(item.sizeBytes)} (${item.sizeBytes} B)"
                )
                PropRow(strings.propModified, FileUtils.formatDate(item.lastModifiedMillis, strings.language))
                if (fileObj != null && fileObj.exists()) {
                    PropRow(strings.propReadable, if (fileObj.canRead()) strings.yes else strings.no)
                    PropRow(strings.propWritable, if (fileObj.canWrite()) strings.yes else strings.no)
                }
                if (!item.note.isNullOrBlank()) {
                    PropRow(strings.noteLabel, item.note)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

@Composable
private fun PropRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun TagAndNoteDialog(
    item: FileItem,
    onSave: (String, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var label by remember { mutableStateOf(item.tagLabel.orEmpty()) }
    var note by remember { mutableStateOf(item.note.orEmpty()) }
    var colorHex by remember { mutableLongStateOf(item.tagColorHex ?: 0xFF1C9A5AL) }

    val swatches = listOf(0xFF1C9A5AL, 0xFF0EA5E9L, 0xFF6366F1L, 0xFFF59E0BL, 0xFFEC4899L, 0xFFDC2626L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addNoteTag) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(strings.tagLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    swatches.forEach { hex ->
                        val selected = hex == colorHex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.noteLabel) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(label, colorHex, note) }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    count: Int,
    onMoveToRecycle: () -> Unit,
    onDeletePermanently: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.deleteConfirmTitle} ($count)") },
        text = { Text(strings.deleteConfirmMsg) },
        confirmButton = {
            Button(onClick = onMoveToRecycle) { Text(strings.moveToRecycle) }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDeletePermanently,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.deletePermanently)
                }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
            }
        }
    )
}
