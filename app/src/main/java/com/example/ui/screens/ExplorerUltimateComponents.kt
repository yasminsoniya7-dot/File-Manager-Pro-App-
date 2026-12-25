package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FileUtils
import com.example.domain.model.FileDiffResult
import com.example.domain.model.FileItem
import com.example.domain.model.MountedVolumeInfo
import com.example.i18n.LocalAppStrings
import java.io.File

@Composable
fun MountedVolumesBar(
    volumes: List<MountedVolumeInfo>,
    onSelectPath: (String) -> Unit,
    onRequestSaf: () -> Unit
) {
    val removable = volumes.filter { it.isRemovable || it.isUsbOtg }
    if (removable.isEmpty()) return
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(removable, key = { it.id }) { vol ->
            AssistChip(
                onClick = {
                    val p = vol.path
                    if (!p.isNullOrBlank()) onSelectPath(p) else onRequestSaf()
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (vol.isUsbOtg) Icons.Outlined.Usb else Icons.Outlined.SdStorage,
                        contentDescription = vol.label,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(vol.label, maxLines = 1) }
            )
        }
    }
}

@Composable
fun DualPaneSecondaryPanel(
    dualPanePath: String,
    dualPaneItems: List<FileItem>,
    selectedItems: List<FileItem>,
    onOpenDualDir: (String) -> Unit,
    onCopyHere: () -> Unit,
    onMoveHere: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        val parent = File(dualPanePath).parent
                        if (!parent.isNullOrBlank()) onOpenDualDir(parent)
                    }
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Up")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.ultimate.dualPaneMode,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = dualPanePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selectedItems.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = onCopyHere, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(strings.copyShort, style = MaterialTheme.typography.labelSmall)
                        }
                        Button(onClick = onMoveHere, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(strings.move, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 170.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(dualPaneItems.take(50), key = { "dp_${it.path}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = item.isDirectory) { onOpenDualDir(item.path) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.isDirectory) Icons.Outlined.Folder else Icons.Outlined.InsertDriveFile,
                            contentDescription = item.name,
                            tint = if (item.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!item.isDirectory) {
                            Text(
                                text = FileUtils.formatSize(item.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FileDiffDialog(
    diff: FileDiffResult,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.CompareArrows, contentDescription = null) },
        title = { Text(strings.ultimate.compareFiles) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${diff.leftName} (${FileUtils.formatSize(diff.leftSize)})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("${diff.rightName} (${FileUtils.formatSize(diff.rightSize)})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (diff.identicalBytes) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = if (diff.identicalBytes) "SHA-256 Identical" else "Different (${diff.leftSha256.take(10)} != ${diff.rightSha256.take(10)})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                if (!diff.isBinary && diff.diffLines.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .background(Color(0xFF0D1420), RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(diff.diffLines.take(200)) { line ->
                            val bg = if (line.isChanged) Color(0xFF3F1D24) else Color.Transparent
                            Column(modifier = Modifier.fillMaxWidth().background(bg).padding(2.dp)) {
                                if (line.isChanged) {
                                    Text("- ${line.leftText}", color = Color(0xFFFCA5A5), style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                                    Text("+ ${line.rightText}", color = Color(0xFF86EFAC), style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                                } else {
                                    Text("  ${line.leftText}", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(strings.close) }
        }
    )
}
