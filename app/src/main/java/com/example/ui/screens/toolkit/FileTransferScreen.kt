package com.example.ui.screens.toolkit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FileUtils
import com.example.data.local.TransferHistoryEntity
import com.example.data.local.UserPreferences
import com.example.domain.model.FileItem
import com.example.domain.model.TransferPeer
import com.example.domain.model.TransferSessionInfo
import com.example.i18n.LocalAppStrings
import com.example.ui.viewmodel.ToolkitExtraUiState

@Composable
fun FileTransferScreen(
    prefs: UserPreferences,
    session: TransferSessionInfo,
    peers: List<TransferPeer>,
    history: List<TransferHistoryEntity>,
    extra: ToolkitExtraUiState,
    pendingFiles: List<FileItem>,
    onStartServer: (List<FileItem>) -> Unit,
    onStopServer: () -> Unit,
    onScanPeers: () -> Unit,
    onDownloadUrl: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val strings = LocalAppStrings.current
    var peerUrlInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WifiTethering, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.ultimate.modFileTransfer, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Text(strings.ultimate.offlineTransferNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (pendingFiles.isNotEmpty()) {
                        Text(
                            "Approved for sharing (${pendingFiles.size}): ${pendingFiles.joinToString { it.name }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!session.isRunning) {
                        Button(
                            onClick = { onStartServer(pendingFiles) },
                            modifier = Modifier.fillMaxWidth().testTag("start_lan_server_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.WifiTethering, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${strings.ultimate.startLanShare} (:${prefs.transferPort})")
                        }
                    } else {
                        Button(
                            onClick = onStopServer,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Stop, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.ultimate.stopLanShare)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(session.serverUrl, style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold))
                                if (session.pairingToken.isNotBlank()) {
                                    Text("${strings.ultimate.pairingPinLabel}: ${session.pairingToken}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                }
                                extra.qrBitmap?.let { qr ->
                                    Image(
                                        bitmap = qr.asImageBitmap(),
                                        contentDescription = "LAN QR Code",
                                        modifier = Modifier.size(180.dp)
                                    )
                                }
                                if (session.totalBytesToSend > 0L) {
                                    val frac = (session.bytesTransferred.toFloat() / session.totalBytesToSend.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                                    Text("${FileUtils.formatSize(session.bytesTransferred)} / ${FileUtils.formatSize(session.totalBytesToSend)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Peer Discovery (NSD) & Direct LAN URL Download
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.ultimate.nearbyDevices, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onScanPeers) {
                            Icon(Icons.Outlined.Radar, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.ultimate.scanPeers)
                        }
                    }
                    peers.forEach { peer ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { peerUrlInput = "http://${peer.host}:${peer.port}/" }
                        ) {
                            Text(
                                text = "${peer.deviceLabel} (${peer.host}:${peer.port})",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = peerUrlInput,
                        onValueChange = { peerUrlInput = it },
                        label = { Text(strings.ultimate.downloadFromUrl) },
                        placeholder = { Text("http://192.168.1.10:8787/download?token=...&idx=0") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { if (peerUrlInput.isNotBlank()) onDownloadUrl(peerUrlInput.trim()) },
                        enabled = !extra.isTransferBusy && peerUrlInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.ultimate.downloadFromUrl)
                    }
                }
            }
        }

        // Transfer History
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(strings.ultimate.transferHistoryTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    IconButton(onClick = onClearHistory) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        items(history, key = { it.id }) { h ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${h.direction}: ${h.fileName}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(FileUtils.formatSize(h.fileSizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("${h.peerLabel} • ${h.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (h.sha256.isNotBlank()) {
                        Text("SHA-256: ${h.sha256.take(24)}...", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
