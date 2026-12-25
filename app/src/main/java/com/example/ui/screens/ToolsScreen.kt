package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderDelete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FileUtils
import com.example.data.local.FavoriteEntity
import com.example.data.local.RecycleBinEntity
import com.example.data.local.SafRootEntity
import com.example.data.local.UserPreferences
import com.example.data.local.VaultItemEntity
import com.example.domain.model.FileCategory
import com.example.domain.model.FileItem
import com.example.i18n.LocalAppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FileRowItem
import com.example.ui.theme.CatApk
import com.example.ui.theme.CatArchives
import com.example.ui.theme.CatDownloads
import com.example.ui.theme.CatInternal
import com.example.ui.theme.CatVideos
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.ToolsUiState

enum class ToolSubScreen {
    HUB,
    RECYCLE_BIN,
    DUPLICATES,
    LARGE_FILES,
    EMPTY_FOLDERS,
    PRIVATE_VAULT,
    FAVORITES,
    SAF_ROOTS
}

@Composable
fun ToolsScreen(
    activeSubScreen: ToolSubScreen,
    onSelectSubScreen: (ToolSubScreen) -> Unit,
    prefs: UserPreferences,
    toolsState: ToolsUiState,
    recycleBinItems: List<RecycleBinEntity>,
    vaultItems: List<VaultItemEntity>,
    favorites: List<FavoriteEntity>,
    safRoots: List<SafRootEntity>,
    onScanDuplicates: () -> Unit,
    onDeleteDuplicate: (FileItem) -> Unit,
    onScanLargeFiles: (Int) -> Unit,
    onDeleteLargeFile: (FileItem) -> Unit,
    onScanEmptyFolders: () -> Unit,
    onCleanEmptyFolders: () -> Unit,
    onRestoreBin: (RecycleBinEntity) -> Unit,
    onDeleteBin: (RecycleBinEntity) -> Unit,
    onEmptyBin: () -> Unit,
    onSetVaultPin: (String) -> Unit,
    onUnlockVault: (String) -> Boolean,
    onLockVault: () -> Unit,
    onRestoreVault: (VaultItemEntity) -> Unit,
    onDeleteVault: (VaultItemEntity) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenFavorite: (FavoriteEntity) -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenSafRoot: (SafRootEntity) -> Unit,
    onRemoveSafRoot: (SafRootEntity) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    BackHandler(enabled = activeSubScreen != ToolSubScreen.HUB) {
        onSelectSubScreen(ToolSubScreen.HUB)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (activeSubScreen != ToolSubScreen.HUB) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSelectSubScreen(ToolSubScreen.HUB) }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    val subTitle = when (activeSubScreen) {
                        ToolSubScreen.RECYCLE_BIN -> strings.recycleBin
                        ToolSubScreen.DUPLICATES -> strings.duplicateFinder
                        ToolSubScreen.LARGE_FILES -> strings.largeFilesTool
                        ToolSubScreen.EMPTY_FOLDERS -> strings.emptyFoldersTool
                        ToolSubScreen.PRIVATE_VAULT -> strings.privateVault
                        ToolSubScreen.FAVORITES -> strings.favoritesTool
                        ToolSubScreen.SAF_ROOTS -> strings.safFoldersTool
                        ToolSubScreen.HUB -> strings.toolsTitle
                    }
                    Text(
                        text = subTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    if (activeSubScreen == ToolSubScreen.RECYCLE_BIN && recycleBinItems.isNotEmpty()) {
                        TextButton(
                            onClick = onEmptyBin,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(strings.emptyBin)
                        }
                    }
                    if (activeSubScreen == ToolSubScreen.PRIVATE_VAULT && toolsState.isVaultUnlocked) {
                        IconButton(onClick = onLockVault) {
                            Icon(Icons.Outlined.Lock, contentDescription = strings.lockVault)
                        }
                    }
                }
            }
        }

        when (activeSubScreen) {
            ToolSubScreen.HUB -> ToolsHubView(
                recycleCount = recycleBinItems.size,
                vaultCount = vaultItems.size,
                favCount = favorites.size,
                safCount = safRoots.size,
                onSelect = onSelectSubScreen,
                onOpenApkCategory = { onOpenCategory(FileCategory.APK) },
                onOpenChecksumHint = { onToast(strings.checksumDesc) }
            )
            ToolSubScreen.RECYCLE_BIN -> RecycleBinView(
                items = recycleBinItems,
                onRestore = onRestoreBin,
                onDelete = onDeleteBin
            )
            ToolSubScreen.DUPLICATES -> DuplicatesView(
                state = toolsState,
                onScan = onScanDuplicates,
                onDelete = onDeleteDuplicate,
                onOpenFile = onOpenFile
            )
            ToolSubScreen.LARGE_FILES -> LargeFilesView(
                state = toolsState,
                onScan = onScanLargeFiles,
                onDelete = onDeleteLargeFile,
                onOpenFile = onOpenFile
            )
            ToolSubScreen.EMPTY_FOLDERS -> EmptyFoldersView(
                state = toolsState,
                onScan = onScanEmptyFolders,
                onCleanAll = onCleanEmptyFolders
            )
            ToolSubScreen.PRIVATE_VAULT -> PrivateVaultView(
                prefs = prefs,
                isUnlocked = toolsState.isVaultUnlocked,
                items = vaultItems,
                onSetPin = onSetVaultPin,
                onUnlock = onUnlockVault,
                onRestore = onRestoreVault,
                onDelete = onDeleteVault,
                onToast = onToast
            )
            ToolSubScreen.FAVORITES -> FavoritesListView(
                favorites = favorites,
                onOpenFavorite = onOpenFavorite
            )
            ToolSubScreen.SAF_ROOTS -> SafRootsView(
                roots = safRoots,
                onAdd = onPickSafFolder,
                onOpen = onOpenSafRoot,
                onRemove = onRemoveSafRoot
            )
        }
    }
}

@Composable
private fun ToolsHubView(
    recycleCount: Int,
    vaultCount: Int,
    favCount: Int,
    safCount: Int,
    onSelect: (ToolSubScreen) -> Unit,
    onOpenApkCategory: () -> Unit,
    onOpenChecksumHint: () -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = strings.toolsTitle,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        item {
            ToolHubCard(Icons.Outlined.DeleteOutline, strings.recycleBin, strings.recycleBinDesc, ErrorRed, if (recycleCount > 0) "$recycleCount" else null) {
                onSelect(ToolSubScreen.RECYCLE_BIN)
            }
        }
        item {
            ToolHubCard(Icons.Outlined.Lock, strings.privateVault, strings.privateVaultDesc, CatInternal, if (vaultCount > 0) "$vaultCount" else null) {
                onSelect(ToolSubScreen.PRIVATE_VAULT)
            }
        }
        item {
            ToolHubCard(Icons.Outlined.FileCopy, strings.duplicateFinder, strings.duplicateFinderDesc, CatVideos, null) {
                onSelect(ToolSubScreen.DUPLICATES)
            }
        }
        item {
            ToolHubCard(Icons.Outlined.Storage, strings.largeFilesTool, strings.largeFilesDesc, CatDownloads, null) {
                onSelect(ToolSubScreen.LARGE_FILES)
            }
        }
        item {
            ToolHubCard(Icons.Outlined.FolderDelete, strings.emptyFoldersTool, strings.emptyFoldersDesc, CatArchives, null) {
                onSelect(ToolSubScreen.EMPTY_FOLDERS)
            }
        }
        item {
            ToolHubCard(Icons.Outlined.Star, strings.favoritesTool, strings.favoritesDesc, WarningAmber, if (favCount > 0) "$favCount" else null) {
                onSelect(ToolSubScreen.FAVORITES)
            }
        }
        item {
            ToolHubCard(Icons.Outlined.Android, strings.apkViewerTool, strings.apkViewerDesc, CatApk, null, onOpenApkCategory)
        }
        item {
            ToolHubCard(Icons.Outlined.SdStorage, strings.safFoldersTool, strings.safFoldersDesc, CatInternal, if (safCount > 0) "$safCount" else null) {
                onSelect(ToolSubScreen.SAF_ROOTS)
            }
        }
        item {
            ToolHubCard(Icons.Outlined.Fingerprint, strings.checksumTool, strings.checksumDesc, CatDownloads, null, onOpenChecksumHint)
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ToolHubCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    badge: String?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (badge != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RecycleBinView(
    items: List<RecycleBinEntity>,
    onRestore: (RecycleBinEntity) -> Unit,
    onDelete: (RecycleBinEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    if (items.isEmpty()) {
        EmptyStateCard(Icons.Outlined.DeleteOutline, strings.recycleBinEmpty)
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.id }) { entity ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entity.originalName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${FileUtils.formatSize(entity.sizeBytes)} • ${FileUtils.formatDate(entity.deletedAt, strings.language)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onRestore(entity) }) {
                        Icon(Icons.Outlined.RestoreFromTrash, contentDescription = strings.restore, tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onDelete(entity) }) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = strings.deletePermanently, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicatesView(
    state: ToolsUiState,
    onScan: () -> Unit,
    onDelete: (FileItem) -> Unit,
    onOpenFile: (FileItem) -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = onScan, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text(strings.scanDuplicates)
            }
        }
        if (state.isScanningDuplicates) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (state.duplicatesScannedOnce && state.duplicateGroups.isEmpty()) {
            item { EmptyStateCard(Icons.Outlined.FileCopy, strings.noDuplicates) }
        } else if (state.duplicateGroups.isNotEmpty()) {
            val totalWasted = state.duplicateGroups.sumOf { it.wastedBytes }
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${state.duplicateGroups.size} ${strings.duplicatesFound}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("${strings.potentialSavings}: ${FileUtils.formatSize(totalWasted)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            items(state.duplicateGroups, key = { it.hash }) { group ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "${FileUtils.formatSize(group.fileSize)} × ${group.files.size}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        group.files.forEach { f ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenFile(f) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(f.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onDelete(f) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LargeFilesView(
    state: ToolsUiState,
    onScan: (Int) -> Unit,
    onDelete: (FileItem) -> Unit,
    onOpenFile: (FileItem) -> Unit
) {
    val strings = LocalAppStrings.current
    val thresholds = listOf(10, 50, 100, 500)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(strings.minSizeMbLabel, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(thresholds) { mb ->
                    FilterChip(
                        selected = state.largeMinSizeMb == mb,
                        onClick = { onScan(mb) },
                        label = { Text("$mb MB+") }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { onScan(state.largeMinSizeMb) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text(strings.scanLargeFiles)
            }
        }
        if (state.isScanningLarge) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (state.largeScannedOnce && state.largeFiles.isEmpty()) {
            item { EmptyStateCard(Icons.Outlined.Storage, strings.noLargeFiles) }
        } else {
            items(state.largeFiles, key = { it.path }) { f ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        FileRowItem(
                            item = f,
                            isSelected = false,
                            isSelectionMode = false,
                            onClick = { onOpenFile(f) },
                            onLongClick = {},
                            onMoreClick = { onDelete(f) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFoldersView(
    state: ToolsUiState,
    onScan: () -> Unit,
    onCleanAll: () -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onScan, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Text(strings.scanEmptyFolders)
                }
                if (state.emptyFolders.isNotEmpty()) {
                    OutlinedButton(onClick = onCleanAll, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.cleanEmptyNow)
                    }
                }
            }
        }
        if (state.isScanningEmpty) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (state.emptyScannedOnce && state.emptyFolders.isEmpty()) {
            item { EmptyStateCard(Icons.Outlined.FolderDelete, strings.noEmptyFolders) }
        } else {
            items(state.emptyFolders, key = { it.path }) { f ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(f.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivateVaultView(
    prefs: UserPreferences,
    isUnlocked: Boolean,
    items: List<VaultItemEntity>,
    onSetPin: (String) -> Unit,
    onUnlock: (String) -> Boolean,
    onRestore: (VaultItemEntity) -> Unit,
    onDelete: (VaultItemEntity) -> Unit,
    onToast: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    if (!isUnlocked) {
        var pin by remember { mutableStateOf("") }
        var firstPin by remember { mutableStateOf<String?>(null) }
        val isSetup = !prefs.hasVaultPin
        val promptTitle = when {
            isSetup && firstPin == null -> strings.setPinTitle
            isSetup -> strings.confirmPinTitle
            else -> strings.enterPinTitle
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(promptTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(4.dp))
            Text(strings.vaultLockedHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { idx ->
                    val filled = idx < pin.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
            keys.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    row.forEach { key ->
                        if (key.isEmpty()) {
                            Spacer(modifier = Modifier.size(68.dp))
                        } else {
                            Surface(
                                onClick = {
                                    if (key == "⌫") {
                                        if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                    } else if (pin.length < 4) {
                                        pin += key
                                        if (pin.length == 4) {
                                            if (isSetup) {
                                                if (firstPin == null) {
                                                    firstPin = pin
                                                    pin = ""
                                                } else if (firstPin == pin) {
                                                    onSetPin(pin)
                                                    onToast(strings.pinCreated)
                                                } else {
                                                    onToast(strings.pinMismatch)
                                                    firstPin = null
                                                    pin = ""
                                                }
                                            } else {
                                                if (!onUnlock(pin)) {
                                                    onToast(strings.wrongPin)
                                                    pin = ""
                                                }
                                            }
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(68.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "⌫") {
                                        Icon(Icons.Rounded.Backspace, contentDescription = "Backspace")
                                    } else {
                                        Text(key, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    if (items.isEmpty()) {
        EmptyStateCard(Icons.Outlined.LockOpen, strings.vaultEmpty, strings.vaultLockedHint)
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.id }) { entity ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entity.originalName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(FileUtils.formatSize(entity.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onRestore(entity) }) {
                        Icon(Icons.Outlined.LockOpen, contentDescription = strings.unlockFromVault, tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onDelete(entity) }) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = strings.deletePermanently, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritesListView(
    favorites: List<FavoriteEntity>,
    onOpenFavorite: (FavoriteEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    if (favorites.isEmpty()) {
        EmptyStateCard(Icons.Outlined.Star, strings.noFavoritesYet)
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(favorites, key = { it.path }) { fav ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenFavorite(fav) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Star, contentDescription = null, tint = WarningAmber)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fav.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(fav.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SafRootsView(
    roots: List<SafRootEntity>,
    onAdd: () -> Unit,
    onOpen: (SafRootEntity) -> Unit,
    onRemove: (SafRootEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth().testTag("saf_add_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(strings.connectSafFolder)
            }
        }
        if (roots.isEmpty()) {
            item { EmptyStateCard(Icons.Outlined.SdStorage, strings.noSafRoots) }
        } else {
            items(roots, key = { it.treeUri }) { root ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpen(root) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.SdStorage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(root.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(root.treeUri, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { onRemove(root) }) {
                            Text(strings.removeSafRoot, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
