package com.example.ui.screens.devstudio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FileUtils
import com.example.domain.model.AppComparisonResult
import com.example.domain.model.InstalledAppDetails
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.DevStudioUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppManagerScreen(
    state: DevStudioUiState,
    onLoadApps: (Boolean) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectApp: (InstalledAppDetails?) -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenSettings: (String) -> Unit,
    onExportApk: (InstalledAppDetails) -> Unit,
    onShareApk: (InstalledAppDetails) -> Unit,
    onInspectInStudio: (InstalledAppDetails) -> Unit,
    onMarkCompare: (InstalledAppDetails) -> Unit,
    onClearComparison: () -> Unit
) {
    val strings = LocalAppStrings.current

    LaunchedEffect(Unit) {
        if (state.apps.isEmpty() && !state.isLoadingApps) {
            onLoadApps(state.includeSystemApps)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.appSearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchHint) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("app_manager_search")
            )
            IconButton(onClick = { onLoadApps(state.includeSystemApps) }) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FilterChip(
                selected = state.includeSystemApps,
                onClick = { onLoadApps(!state.includeSystemApps) },
                label = { Text(strings.ultimate.showSystemApps) }
            )
            Text(
                text = "${state.visibleApps.size} ${strings.ultimate.installedApps}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.compareAppLeft != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.ultimate.compareApps}: ${state.compareAppLeft.appName}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = onClearComparison) { Text(strings.cancel) }
                }
            }
        }

        if (state.isLoadingApps) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.visibleApps, key = { it.packageName }) { app ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectApp(app) }
                            .testTag("app_row_${app.packageName}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (app.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap.asImageBitmap(),
                                    contentDescription = app.appName,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Apps, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (app.isDebuggable) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            color = WarningAmber.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                "DEBUG",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = WarningAmber,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "v${app.versionName} (${app.versionCode}) • ${FileUtils.formatSize(app.apkSizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedApp?.let { app ->
        ModalBottomSheet(onDismissRequest = { onSelectApp(null) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(app.appName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                Text(
                    "Version: ${app.versionName} (${app.versionCode}) • Target SDK ${app.targetSdk} • Min SDK ${app.minSdk}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Installed: ${FileUtils.formatDate(app.firstInstallTimeMillis, strings.language)} • Size: ${FileUtils.formatSize(app.apkSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (app.splitNames.isNotEmpty()) {
                    Text("${strings.ultimate.splitApks}: ${app.splitNames.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    "SHA-256: ${app.signatureSha256}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { onLaunchApp(app.packageName) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.OpenInNew, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.ultimate.launchApp, maxLines = 1)
                    }
                    OutlinedButton(onClick = { onOpenSettings(app.packageName) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Settings, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("App Info", maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onExportApk(app) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.ultimate.exportApk, maxLines = 1)
                    }
                    OutlinedButton(onClick = { onShareApk(app) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Share, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.ultimate.shareApk, maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { onInspectInStudio(app) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Android, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.ultimate.modApkInspector, maxLines = 1)
                    }
                    AssistChip(
                        onClick = {
                            onSelectApp(null)
                            onMarkCompare(app)
                        },
                        leadingIcon = { Icon(Icons.Outlined.CompareArrows, null, Modifier.size(16.dp)) },
                        label = { Text(strings.ultimate.compareApps) }
                    )
                }

                Text("${strings.apkPermissions} (${app.permissions.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                app.permissions.take(25).forEach { perm ->
                    Text(
                        perm.removePrefix("android.permission."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    state.appComparison?.let { cmp ->
        AppCompareDialog(cmp = cmp, onDismiss = onClearComparison)
    }
}

@Composable
private fun AppCompareDialog(
    cmp: AppComparisonResult,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.ultimate.compareApps) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${cmp.left.appName} vs ${cmp.right.appName}", fontWeight = FontWeight.Bold)
                Text("Size: ${FileUtils.formatSize(cmp.left.apkSizeBytes)} vs ${FileUtils.formatSize(cmp.right.apkSizeBytes)}", style = MaterialTheme.typography.bodySmall)
                Text("Target SDK: ${cmp.left.targetSdk} vs ${cmp.right.targetSdk}", style = MaterialTheme.typography.bodySmall)
                Text("Shared Permissions: ${cmp.sharedPermissions.size}", style = MaterialTheme.typography.bodySmall)
                Text("Only ${cmp.left.appName}: ${cmp.onlyLeftPermissions.size}", style = MaterialTheme.typography.bodySmall)
                Text("Only ${cmp.right.appName}: ${cmp.onlyRightPermissions.size}", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(strings.close) }
        }
    )
}
