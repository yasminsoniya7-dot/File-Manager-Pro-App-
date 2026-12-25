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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FileUtils
import com.example.domain.model.CodeLanguage
import com.example.domain.model.DexClassSummary
import com.example.i18n.LocalAppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.DevStudioUiState

private enum class InspectorSection { OVERVIEW, MANIFEST, DEX, NATIVE, CERTS, RESOURCES, ASSETS }

@Composable
fun ApkInspectorScreen(
    state: DevStudioUiState,
    onPickApkFile: () -> Unit,
    onUpdateDexSearch: (String) -> Unit,
    onOpenManifestInStudio: () -> Unit,
    onOpenClassInStudio: (DexClassSummary, CodeLanguage) -> Unit,
    onOpenEntryInStudio: (String) -> Unit,
    onExportApkContents: (String, String) -> Unit,
    onMarkCompareApk: () -> Unit,
    onClearApkComparison: () -> Unit
) {
    val strings = LocalAppStrings.current
    var section by remember { mutableStateOf(InspectorSection.OVERVIEW) }

    if (state.isInspectingApk) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val analysis = state.apkAnalysis
    if (analysis == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyStateCard(
                icon = Icons.Outlined.Android,
                title = strings.ultimate.modApkInspector,
                subtitle = strings.ultimate.selectApkPrompt,
                action = {
                    Button(
                        onClick = onPickApkFile,
                        modifier = Modifier.testTag("pick_apk_button")
                    ) {
                        Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.filterApk)
                    }
                }
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Section Selector Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val itemsMap = listOf(
                InspectorSection.OVERVIEW to analysis.appName,
                InspectorSection.MANIFEST to strings.ultimate.manifestXml,
                InspectorSection.DEX to "${strings.ultimate.dexClasses} (${analysis.totalDexClassesCount})",
                InspectorSection.NATIVE to "${strings.ultimate.nativeLibs} (${analysis.nativeLibs.size})",
                InspectorSection.CERTS to "${strings.ultimate.certificates} (${analysis.certificates.size})",
                InspectorSection.RESOURCES to "${strings.ultimate.resourcesTab} (${analysis.resourceEntries.size})",
                InspectorSection.ASSETS to "${strings.ultimate.assetsTab} (${analysis.assetEntries.size})"
            )
            items(itemsMap) { (sec, label) ->
                FilterChip(
                    selected = section == sec,
                    onClick = { section = sec },
                    label = { Text(label, maxLines = 1) }
                )
            }
        }

        when (section) {
            InspectorSection.OVERVIEW -> LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (analysis.iconBitmap != null) {
                                Image(
                                    bitmap = analysis.iconBitmap.asImageBitmap(),
                                    contentDescription = analysis.appName,
                                    modifier = Modifier.size(60.dp).clip(RoundedCornerShape(14.dp))
                                )
                                Spacer(Modifier.width(14.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(analysis.appName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text(analysis.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "v${analysis.versionName} (${analysis.versionCode}) • ${FileUtils.formatSize(analysis.fileSizeBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                if (analysis.isDebuggable) {
                    item {
                        Surface(
                            color = WarningAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WarningAmber, null, tint = WarningAmber)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.ultimate.debuggableWarn, style = MaterialTheme.typography.labelMedium, color = WarningAmber)
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onPickApkFile, modifier = Modifier.weight(1f)) {
                            Text("Load Another APK", maxLines = 1)
                        }
                        OutlinedButton(onClick = { onExportApkContents(analysis.apkPath, analysis.appName) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.ultimate.exportExtracted, maxLines = 1)
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = onMarkCompareApk, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.CompareArrows, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.compareApkLeft == null) "Mark for APK Comparison"
                            else "Compare with ${state.compareApkLeft.appName}"
                        )
                    }
                }
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Min SDK: API ${analysis.minSdk} • Target SDK: API ${analysis.targetSdk}", style = MaterialTheme.typography.bodySmall)
                            Text("DEX Files: ${analysis.dexFiles.joinToString()} (${analysis.totalDexClassesCount} classes, ${analysis.totalDexMethodsCount} methods)", style = MaterialTheme.typography.bodySmall)
                            Text("Activities: ${analysis.activities.size} • Services: ${analysis.services.size} • Receivers: ${analysis.receivers.size} • Providers: ${analysis.providers.size}", style = MaterialTheme.typography.bodySmall)
                            Text("ABIs: ${analysis.nativeAbis.ifEmpty { listOf("Universal / Pure DEX") }.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Text("${strings.apkPermissions} (${analysis.permissions.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                items(analysis.permissions) { perm ->
                    Text(
                        text = perm,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }

            InspectorSection.MANIFEST -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(onClick = onOpenManifestInStudio, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Code, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${strings.ultimate.modCodeStudio} (${strings.ultimate.manifestXml})")
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = analysis.manifestXml,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }

            InspectorSection.DEX -> Column(modifier = Modifier.fillMaxSize()) {
                OutlinedTextField(
                    value = state.dexSearchQuery,
                    onValueChange = onUpdateDexSearch,
                    placeholder = { Text("Search class or package...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.filteredDexClasses.take(250), key = { "${it.dexName}:${it.descriptor}" }) { cls ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenClassInStudio(cls, CodeLanguage.SMALI) },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(cls.simpleName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(cls.fullName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${cls.dexName} • ${cls.methodCount} methods • ${cls.fieldCount} fields", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { onOpenClassInStudio(cls, CodeLanguage.SMALI) }) { Text("Smali") }
                                    OutlinedButton(onClick = { onOpenClassInStudio(cls, CodeLanguage.JAVA_RECONSTRUCTED) }) { Text("Java") }
                                    OutlinedButton(onClick = { onOpenClassInStudio(cls, CodeLanguage.KOTLIN_RECONSTRUCTED) }) { Text("Kotlin") }
                                }
                            }
                        }
                    }
                }
            }

            InspectorSection.NATIVE -> LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(analysis.nativeLibs, key = { it.path }) { lib ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(lib.path, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.weight(1f))
                            Text(FileUtils.formatSize(lib.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            InspectorSection.CERTS -> LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(analysis.certificates) { cert ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Subject: ${cert.subject}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text("Issuer: ${cert.issuer}", style = MaterialTheme.typography.bodySmall)
                            Text("Valid: ${cert.validFrom} -> ${cert.validUntil}", style = MaterialTheme.typography.labelSmall)
                            Text("SHA-256: ${cert.sha256}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                            Text("SHA-1: ${cert.sha1}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                            Text(cert.signatureSchemeNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            InspectorSection.RESOURCES -> LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(analysis.resourceEntries.take(300), key = { it.path }) { entry ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenEntryInStudio(entry.path) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(10.dp)) {
                            Text(entry.path, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(FileUtils.formatSize(entry.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            InspectorSection.ASSETS -> LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(analysis.assetEntries.take(300), key = { it.path }) { entry ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenEntryInStudio(entry.path) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(modifier = Modifier.padding(10.dp)) {
                            Text(entry.path, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(FileUtils.formatSize(entry.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    state.apkComparison?.let { cmp ->
        AlertDialog(
            onDismissRequest = onClearApkComparison,
            title = { Text("APK Comparison") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${cmp.left.appName} vs ${cmp.right.appName}", fontWeight = FontWeight.Bold)
                    Text("Size delta: ${FileUtils.formatSize(kotlin.math.abs(cmp.sizeDeltaBytes))}", style = MaterialTheme.typography.bodySmall)
                    Text("Added permissions: ${cmp.addedPermissions.size}", style = MaterialTheme.typography.bodySmall)
                    Text("Removed permissions: ${cmp.removedPermissions.size}", style = MaterialTheme.typography.bodySmall)
                    Text("Added classes: ${cmp.addedClassesCount}, Removed: ${cmp.removedClassesCount}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = onClearApkComparison) { Text(strings.close) }
            }
        )
    }
}
