package com.example.ui.screens

import androidx.activity.compose.BackHandler
import com.example.BuildConfig
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FileUtils
import com.example.data.local.UserPreferences
import com.example.domain.model.AppLanguage
import com.example.domain.model.PermissionStatus
import com.example.domain.model.SortField
import com.example.domain.model.ThemeMode
import com.example.domain.model.ViewMode
import com.example.i18n.LocalAppStrings

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    permissionStatus: PermissionStatus,
    cacheSizeBytes: Long,
    onBack: () -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetViewMode: (ViewMode) -> Unit,
    onSetSortField: (SortField) -> Unit,
    onSetShowHidden: (Boolean) -> Unit,
    onRequestMediaPermissions: () -> Unit,
    onOpenAllFilesAccess: () -> Unit,
    onPickSafFolder: () -> Unit,
    onRescanMedia: () -> Unit,
    onClearCache: () -> Unit,
    onSetBiometricEnabled: (Boolean) -> Unit = {},
    onSetTransferSettings: (Int, Boolean) -> Unit = { _, _ -> },
    showBackButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showAllFilesDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = showBackButton, onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (showBackButton) 6.dp else 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance & Language
            item {
                SettingsGroupCard(title = strings.sectionAppearance, icon = Icons.Outlined.Palette) {
                    Text(strings.appLanguage, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.language == AppLanguage.BN,
                            onClick = { onSetLanguage(AppLanguage.BN) },
                            label = { Text(strings.bangla) },
                            leadingIcon = { Icon(Icons.Outlined.Language, null, Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("settings_lang_bn")
                        )
                        FilterChip(
                            selected = prefs.language == AppLanguage.EN,
                            onClick = { onSetLanguage(AppLanguage.EN) },
                            label = { Text(strings.english) },
                            leadingIcon = { Icon(Icons.Outlined.Language, null, Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("settings_lang_en")
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text(strings.themeTitle, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.LIGHT,
                            onClick = { onSetTheme(ThemeMode.LIGHT) },
                            label = { Text(strings.themeLight, maxLines = 1) }
                        )
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.DARK,
                            onClick = { onSetTheme(ThemeMode.DARK) },
                            label = { Text(strings.themeDark, maxLines = 1) }
                        )
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.SYSTEM,
                            onClick = { onSetTheme(ThemeMode.SYSTEM) },
                            label = { Text(strings.themeSystem, maxLines = 1) }
                        )
                    }
                }
            }

            // Explorer Behavior
            item {
                SettingsGroupCard(title = strings.sectionBehavior, icon = Icons.Outlined.Visibility) {
                    Text(strings.defaultView, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.defaultViewMode == ViewMode.LIST,
                            onClick = { onSetViewMode(ViewMode.LIST) },
                            label = { Text(strings.listView) }
                        )
                        FilterChip(
                            selected = prefs.defaultViewMode == ViewMode.GRID,
                            onClick = { onSetViewMode(ViewMode.GRID) },
                            label = { Text(strings.gridView) }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text(strings.defaultSort, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SortField.entries.forEach { field ->
                            val lbl = when (field) {
                                SortField.NAME -> strings.sortName
                                SortField.SIZE -> strings.sortSize
                                SortField.DATE -> strings.sortDate
                                SortField.TYPE -> strings.sortType
                            }
                            FilterChip(
                                selected = prefs.sortField == field,
                                onClick = { onSetSortField(field) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetShowHidden(!prefs.showHiddenFiles) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.showHiddenFilesSetting, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = prefs.showHiddenFiles, onCheckedChange = onSetShowHidden)
                    }
                }
            }

            // Storage & Permissions
            item {
                SettingsGroupCard(title = strings.sectionStorage, icon = Icons.Outlined.Security) {
                    PermissionRow(
                        label = strings.allFilesAccess,
                        granted = permissionStatus.hasAllFilesAccess,
                        onAction = { showAllFilesDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    PermissionRow(
                        label = strings.mediaAccess,
                        granted = permissionStatus.hasMediaAccess,
                        isPartial = permissionStatus.hasPartialVisualAccess,
                        onAction = onRequestMediaPermissions
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    PermissionRow(
                        label = "${strings.safAccess} (${permissionStatus.safRootsCount})",
                        granted = permissionStatus.safRootsCount > 0,
                        onAction = onPickSafFolder
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.rescanMedia, style = MaterialTheme.typography.labelLarge)
                            Text(strings.permStepMediaDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onRescanMedia, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.rescanMedia)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.cacheManagement, style = MaterialTheme.typography.labelLarge)
                            Text("${strings.cacheSizeLabel}: ${FileUtils.formatSize(cacheSizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onClearCache, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Outlined.CleaningServices, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.clearCache)
                        }
                    }
                }
            }

            // Vault & LAN Transfer Settings
            item {
                SettingsGroupCard(title = strings.ultimate.modSecurityCenter + " & " + strings.ultimate.modFileTransfer, icon = Icons.Outlined.WifiTethering) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetBiometricEnabled(!prefs.biometricEnabled) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Fingerprint, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.ultimate.biometricUnlock, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = prefs.biometricEnabled, onCheckedChange = onSetBiometricEnabled)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetTransferSettings(prefs.transferPort, !prefs.transferRequirePin) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.ultimate.pairingPinLabel, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = prefs.transferRequirePin, onCheckedChange = { onSetTransferSettings(prefs.transferPort, it) })
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    var portInput by remember(prefs.transferPort) { mutableStateOf(prefs.transferPort.toString()) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) portInput = it },
                            label = { Text("LAN Port (1024-65000)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val p = portInput.toIntOrNull() ?: 8787
                            onSetTransferSettings(p, prefs.transferRequirePin)
                        }) {
                            Text(strings.save)
                        }
                    }
                }
            }

            // About
            item {
                SettingsGroupCard(title = strings.sectionAbout, icon = Icons.Outlined.Info) {
                    AboutLine(strings.appName, strings.developerInfo)
                    Spacer(Modifier.height(6.dp))
                    AboutLine(strings.appVersion, BuildConfig.VERSION_NAME)
                    Spacer(Modifier.height(6.dp))
                    AboutLine(strings.packageNameLabel, "com.soniyastudio.filemanager")
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showAllFilesDialog) {
        AlertDialog(
            onDismissRequest = { showAllFilesDialog = false },
            title = { Text(strings.allFilesExplainTitle) },
            text = { Text(strings.allFilesExplainBody) },
            confirmButton = {
                Button(onClick = {
                    showAllFilesDialog = false
                    onOpenAllFilesAccess()
                }) {
                    Text(strings.openSettingsBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAllFilesDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    isPartial: Boolean = false,
    onAction: () -> Unit
) {
    val strings = LocalAppStrings.current
    val statusText = when {
        isPartial -> strings.diagPartial
        granted -> strings.granted
        else -> strings.notGranted
    }
    val statusColor = when {
        isPartial -> MaterialTheme.colorScheme.secondary
        granted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor
            )
        }
        TextButton(onClick = onAction) {
            Text(strings.manage)
        }
    }
}

@Composable
private fun AboutLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
    }
}
