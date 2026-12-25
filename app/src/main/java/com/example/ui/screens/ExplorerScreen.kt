package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FileUtils
import com.example.domain.model.BatchRenameConfig
import com.example.domain.model.ExplorerFilter
import com.example.domain.model.ExplorerSource
import com.example.domain.model.FileItem
import com.example.domain.model.PermissionStatus
import com.example.domain.model.SortField
import com.example.domain.model.ViewMode
import com.example.i18n.LocalAppStrings
import com.example.ui.components.BatchRenameDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FileGridItem
import com.example.ui.components.FileRowItem
import com.example.ui.components.PropertiesDialog
import com.example.ui.components.TagAndNoteDialog
import com.example.ui.components.TextInputDialog
import com.example.ui.viewmodel.ExplorerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorerScreen(
    state: ExplorerUiState,
    permissionStatus: PermissionStatus,
    onRequestMedia: () -> Unit,
    onRequestAllFiles: () -> Unit,
    onChangeFilter: (ExplorerFilter) -> Unit,
    onNavigateBack: () -> Boolean,
    onOpenDirectory: (String) -> Unit,
    onOpenSaf: (String, String, String) -> Unit,
    onItemOpen: (FileItem) -> Unit,
    onToggleSelect: (FileItem) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onStartSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onRefresh: () -> Unit,
    onToggleViewMode: () -> Unit,
    onChangeSort: (SortField, Boolean) -> Unit,
    onToggleHidden: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameItem: (FileItem, String) -> Unit,
    onBatchRename: (List<FileItem>, BatchRenameConfig) -> Unit,
    onCopy: (List<FileItem>) -> Unit,
    onCut: (List<FileItem>) -> Unit,
    onPaste: () -> Unit,
    onClearClipboard: () -> Unit,
    onDeleteToRecycle: (List<FileItem>) -> Unit,
    onDeletePermanently: (List<FileItem>) -> Unit,
    onCreateZip: (List<FileItem>, String) -> Unit,
    onExtractZip: (FileItem) -> Unit,
    onMoveToVault: (FileItem) -> Unit,
    onToggleFavorite: (FileItem) -> Unit,
    onSaveTagAndNote: (String, String, Long, String) -> Unit,
    onShowChecksum: (FileItem) -> Unit,
    onToggleDualPane: () -> Unit = {},
    onOpenDualPaneDir: (String) -> Unit = {},
    onTransferToDualPane: (List<FileItem>, Boolean) -> Unit = { _, _ -> },
    onCompareFiles: (FileItem, FileItem) -> Unit = { _, _ -> },
    onDismissDiff: () -> Unit = {},
    onRequestSaf: () -> Unit = {},
    onOpenInApkInspector: (FileItem) -> Unit = {},
    onOpenInCodeStudio: (FileItem) -> Unit = {},
    onOpenInArchiveManager: (FileItem) -> Unit = {},
    onShareViaLanTransfer: (List<FileItem>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var actionItem by remember { mutableStateOf<FileItem?>(null) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var showBatchRenameDialog by remember { mutableStateOf(false) }
    var propsTarget by remember { mutableStateOf<FileItem?>(null) }
    var tagTarget by remember { mutableStateOf<FileItem?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var zipTargets by remember { mutableStateOf<List<FileItem>?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = state.isSelectionMode || state.isSearchActive) {
        onNavigateBack()
    }

    val titleText = when (val src = state.source) {
        is ExplorerSource.Directory -> state.breadcrumbs.lastOrNull()?.label ?: strings.internalStorage
        is ExplorerSource.SafFolder -> src.displayName
        is ExplorerSource.Category -> strings.categoryName(src.category)
        is ExplorerSource.Search -> strings.searchHint
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar (Normal / Search / Multi-selection)
            Surface(
                color = if (state.isSelectionMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                if (state.isSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = strings.clearSelection)
                        }
                        Text(
                            text = "${state.selectedIds.size} ${strings.selectedCount}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onSelectAll) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = strings.selectAll)
                        }
                        IconButton(onClick = { onCopy(state.selectedItems) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = strings.copy)
                        }
                        IconButton(onClick = { onCut(state.selectedItems) }) {
                            Icon(Icons.Outlined.ContentCut, contentDescription = strings.cut)
                        }
                        IconButton(onClick = { showBatchRenameDialog = true }) {
                            Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = strings.batchRename)
                        }
                        IconButton(onClick = { deleteTargets = state.selectedItems }) {
                            Icon(Icons.Outlined.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                } else if (state.isSearchActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onCloseSearch) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = strings.cancel)
                        }
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text(strings.searchHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("explorer_search_input"),
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = strings.clearSelection)
                                    }
                                }
                            }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onNavigateBack() }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onStartSearch, modifier = Modifier.testTag("explorer_search_button")) {
                            Icon(Icons.Outlined.Search, contentDescription = strings.searchHint)
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("explorer_sort_button")) {
                                Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = strings.sortBy)
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                SortField.entries.forEach { field ->
                                    val label = when (field) {
                                        SortField.NAME -> strings.sortName
                                        SortField.SIZE -> strings.sortSize
                                        SortField.DATE -> strings.sortDate
                                        SortField.TYPE -> strings.sortType
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label + if (state.sortField == field) (if (state.sortAscending) " ↑" else " ↓") else "",
                                                fontWeight = if (state.sortField == field) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            val asc = if (state.sortField == field) !state.sortAscending else true
                                            onChangeSort(field, asc)
                                            showSortMenu = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(if (state.showHidden) strings.hideHidden else strings.showHidden) },
                                    leadingIcon = {
                                        Icon(
                                            if (state.showHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        onToggleHidden()
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                        IconButton(onClick = onToggleDualPane, modifier = Modifier.testTag("explorer_dual_pane_toggle")) {
                            Icon(
                                imageVector = Icons.Outlined.ViewColumn,
                                contentDescription = strings.ultimate.dualPaneMode,
                                tint = if (state.isDualPane) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = onToggleViewMode, modifier = Modifier.testTag("explorer_view_toggle")) {
                            Icon(
                                imageVector = if (state.viewMode == ViewMode.LIST) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.List,
                                contentDescription = if (state.viewMode == ViewMode.LIST) strings.gridView else strings.listView
                            )
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                        }
                    }
                }
            }

            // Secondary selection actions bar (ZIP, Share, LAN Transfer, Compare)
            AnimatedVisibility(visible = state.isSelectionMode) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            TextButton(onClick = { FileUtils.shareItems(context, state.selectedItems) }) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.share)
                            }
                        }
                        item {
                            TextButton(onClick = { zipTargets = state.selectedItems }) {
                                Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.compressZip)
                            }
                        }
                        item {
                            TextButton(onClick = { onShareViaLanTransfer(state.selectedItems.filter { !it.isDirectory }) }) {
                                Icon(Icons.Outlined.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.ultimate.modFileTransfer)
                            }
                        }
                        val twoFiles = state.selectedItems.filter { !it.isDirectory }
                        if (twoFiles.size == 2) {
                            item {
                                TextButton(onClick = { onCompareFiles(twoFiles[0], twoFiles[1]) }) {
                                    Icon(Icons.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.ultimate.compareFiles)
                                }
                            }
                        }
                    }
                }
            }

            MountedVolumesBar(
                volumes = state.mountedVolumes,
                onSelectPath = onOpenDirectory,
                onRequestSaf = onRequestSaf
            )

            if (state.isDualPane) {
                DualPaneSecondaryPanel(
                    dualPanePath = state.dualPanePath,
                    dualPaneItems = state.dualPaneItems,
                    selectedItems = state.selectedItems,
                    onOpenDualDir = onOpenDualPaneDir,
                    onCopyHere = { onTransferToDualPane(state.selectedItems, false) },
                    onMoveHere = { onTransferToDualPane(state.selectedItems, true) }
                )
            }

            // Breadcrumb navigation
            if (state.breadcrumbs.isNotEmpty() && !state.isSearchActive) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(state.breadcrumbs) { idx, crumb ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable {
                                    if (crumb.isSaf && crumb.safTreeUri != null) {
                                        onOpenSaf(crumb.safTreeUri, crumb.path, crumb.label)
                                    } else {
                                        onOpenDirectory(crumb.path)
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (idx == 0 && !crumb.isSaf) strings.internalStorage else crumb.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (idx == state.breadcrumbs.lastIndex) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (idx == state.breadcrumbs.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < state.breadcrumbs.lastIndex) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Clipboard Paste Banner
            AnimatedVisibility(visible = state.clipboard.hasItems && state.currentDirectoryPath != null && !state.isCurrentSaf) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (state.clipboard.isMove) Icons.AutoMirrored.Outlined.DriveFileMove else Icons.Outlined.ContentPaste,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${state.clipboard.items.size} ${strings.clipboardReady} (${if (state.clipboard.isMove) strings.cutShort else strings.copyShort})",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearClipboard) { Text(strings.cancel) }
                        Button(onClick = onPaste, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(strings.pasteHere)
                        }
                    }
                }
            }

            // Quick Filter Chips Row
            if (!state.isSelectionMode && state.items.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ExplorerFilter.entries) { filter ->
                        val fLabel = when (filter) {
                            ExplorerFilter.ALL -> strings.filterAll
                            ExplorerFilter.FOLDERS -> strings.filterFolders
                            ExplorerFilter.IMAGES -> strings.filterImages
                            ExplorerFilter.VIDEOS -> strings.filterVideos
                            ExplorerFilter.AUDIO -> strings.filterAudio
                            ExplorerFilter.DOCS -> strings.filterDocs
                            ExplorerFilter.APK -> strings.filterApk
                            ExplorerFilter.ARCHIVES -> strings.filterArchives
                        }
                        FilterChip(
                            selected = state.activeFilter == filter,
                            onClick = { onChangeFilter(filter) },
                            label = { Text(fLabel, maxLines = 1) }
                        )
                    }
                }
            }

            // Virtual Folders Fallback Banner when All Files Access is off
            if (state.isVirtualFallback && !permissionStatus.hasAllFilesAccess) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.virtualFoldersBanner,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRequestAllFiles) {
                            Text(strings.allowAllFilesBtn, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Main File List / Grid
            val displayItems = state.filteredItems
            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                displayItems.isEmpty() && !permissionStatus.hasAllFilesAccess && !permissionStatus.hasMediaAccess -> {
                    EmptyStateCard(
                        icon = Icons.Outlined.Security,
                        title = strings.grantStorageTitle,
                        subtitle = strings.permMissingFolderMsg,
                        action = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onRequestMedia) { Text(strings.allowMediaBtn) }
                                OutlinedButton(onClick = onRequestAllFiles) { Text(strings.allowAllFilesBtn) }
                            }
                        }
                    )
                }
                displayItems.isEmpty() -> {
                    EmptyStateCard(
                        icon = Icons.Outlined.FolderOpen,
                        title = if (state.isSearchActive) strings.emptySearch else strings.emptyFolder,
                        subtitle = if (state.isSearchActive) "" else strings.emptyFolderHint,
                        action = if (!permissionStatus.hasAllFilesAccess) {
                            {
                                OutlinedButton(onClick = onRequestAllFiles) {
                                    Text(strings.allowAllFilesBtn)
                                }
                            }
                        } else null
                    )
                }
                state.viewMode == ViewMode.LIST -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayItems, key = { it.id }) { item ->
                            FileRowItem(
                                item = item,
                                isSelected = item.id in state.selectedIds,
                                isSelectionMode = state.isSelectionMode,
                                onClick = {
                                    if (state.isSelectionMode) onToggleSelect(item) else onItemOpen(item)
                                },
                                onLongClick = { onToggleSelect(item) },
                                onMoreClick = { actionItem = item }
                            )
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 92.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayItems, key = { it.id }) { item ->
                            FileGridItem(
                                item = item,
                                isSelected = item.id in state.selectedIds,
                                onClick = {
                                    if (state.isSelectionMode) onToggleSelect(item) else onItemOpen(item)
                                },
                                onLongClick = { onToggleSelect(item) },
                                onMoreClick = { actionItem = item }
                            )
                        }
                    }
                }
            }
        }

        // Create New Folder FAB when inside a folder
        if (state.currentDirectoryPath != null && !state.isSelectionMode && !state.isSearchActive) {
            FloatingActionButton(
                onClick = { showNewFolderDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("new_folder_fab")
            ) {
                Icon(Icons.Outlined.CreateNewFolder, contentDescription = strings.newFolder)
            }
        }
    }

    // Bottom Sheet for Single Item Actions
    actionItem?.let { item ->
        ModalBottomSheet(onDismissRequest = { actionItem = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(bottom = 6.dp))
                SheetActionRow(Icons.Outlined.FolderOpen, if (item.isDirectory) strings.navFiles else strings.openWith) {
                    actionItem = null
                    if (item.isDirectory) onItemOpen(item) else FileUtils.openExternally(context, item)
                }
                if (!item.isDirectory) {
                    SheetActionRow(Icons.Outlined.Share, strings.share) {
                        actionItem = null
                        FileUtils.shareItems(context, listOf(item))
                    }
                }
                SheetActionRow(
                    if (item.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    if (item.isFavorite) strings.unfavorite else strings.favorite
                ) {
                    actionItem = null
                    onToggleFavorite(item)
                }
                SheetActionRow(Icons.Outlined.Label, strings.addNoteTag) {
                    actionItem = null
                    tagTarget = item
                }
                SheetActionRow(Icons.Outlined.DriveFileRenameOutline, strings.rename) {
                    actionItem = null
                    renameTarget = item
                }
                SheetActionRow(Icons.Outlined.ContentCopy, strings.copy) {
                    actionItem = null
                    onCopy(listOf(item))
                }
                SheetActionRow(Icons.Outlined.ContentCut, strings.cut) {
                    actionItem = null
                    onCut(listOf(item))
                }
                if (!item.isSaf) {
                    SheetActionRow(Icons.Outlined.FolderZip, strings.compressZip) {
                        actionItem = null
                        zipTargets = listOf(item)
                    }
                }
                if (!item.isDirectory && FileUtils.isZip(item.extension)) {
                    SheetActionRow(Icons.Outlined.Unarchive, strings.extractZip) {
                        actionItem = null
                        onExtractZip(item)
                    }
                    SheetActionRow(Icons.Outlined.FolderZip, strings.ultimate.modArchiveMgr) {
                        actionItem = null
                        onOpenInArchiveManager(item)
                    }
                }
                if (!item.isDirectory && FileUtils.isApk(item.extension, item.mimeType)) {
                    SheetActionRow(Icons.Outlined.Android, strings.ultimate.modApkInspector) {
                        actionItem = null
                        onOpenInApkInspector(item)
                    }
                }
                if (!item.isDirectory && FileUtils.isText(item.extension, item.mimeType)) {
                    SheetActionRow(Icons.Outlined.Code, strings.ultimate.modCodeStudio) {
                        actionItem = null
                        onOpenInCodeStudio(item)
                    }
                }
                if (!item.isDirectory) {
                    SheetActionRow(Icons.Outlined.WifiTethering, strings.ultimate.modFileTransfer) {
                        actionItem = null
                        onShareViaLanTransfer(listOf(item))
                    }
                    SheetActionRow(Icons.Outlined.Lock, strings.moveToVault) {
                        actionItem = null
                        onMoveToVault(item)
                    }
                    SheetActionRow(Icons.Outlined.Fingerprint, strings.viewChecksum) {
                        actionItem = null
                        onShowChecksum(item)
                    }
                }
                SheetActionRow(Icons.Outlined.Info, strings.properties) {
                    actionItem = null
                    propsTarget = item
                }
                SheetActionRow(
                    Icons.Outlined.Delete,
                    strings.delete,
                    tint = MaterialTheme.colorScheme.error
                ) {
                    actionItem = null
                    deleteTargets = listOf(item)
                }
            }
        }
    }

    // Dialogs
    if (showNewFolderDialog) {
        TextInputDialog(
            title = strings.newFolder,
            placeholder = strings.folderNameHint,
            confirmLabel = strings.create,
            onConfirm = {
                showNewFolderDialog = false
                onCreateFolder(it)
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    renameTarget?.let { item ->
        TextInputDialog(
            title = strings.rename,
            initialValue = item.name,
            placeholder = item.name,
            confirmLabel = strings.save,
            onConfirm = {
                renameTarget = null
                onRenameItem(item, it)
            },
            onDismiss = { renameTarget = null }
        )
    }

    if (showBatchRenameDialog && state.selectedItems.isNotEmpty()) {
        BatchRenameDialog(
            items = state.selectedItems,
            onConfirm = { cfg ->
                showBatchRenameDialog = false
                onBatchRename(state.selectedItems, cfg)
            },
            onDismiss = { showBatchRenameDialog = false }
        )
    }

    propsTarget?.let { item ->
        PropertiesDialog(item = item, onDismiss = { propsTarget = null })
    }

    tagTarget?.let { item ->
        TagAndNoteDialog(
            item = item,
            onSave = { lbl, clr, note ->
                tagTarget = null
                onSaveTagAndNote(item.path, lbl, clr, note)
            },
            onDismiss = { tagTarget = null }
        )
    }

    deleteTargets?.let { targets ->
        ConfirmDeleteDialog(
            count = targets.size,
            onMoveToRecycle = {
                deleteTargets = null
                onDeleteToRecycle(targets)
            },
            onDeletePermanently = {
                deleteTargets = null
                onDeletePermanently(targets)
            },
            onDismiss = { deleteTargets = null }
        )
    }

    zipTargets?.let { targets ->
        val defaultName = if (targets.size == 1) "${targets.first().name.substringBeforeLast('.')}.zip" else "archive.zip"
        TextInputDialog(
            title = strings.compressZip,
            initialValue = defaultName,
            placeholder = strings.archiveNameHint,
            confirmLabel = strings.create,
            onConfirm = { name ->
                zipTargets = null
                onCreateZip(targets, name)
            },
            onDismiss = { zipTargets = null }
        )
    }

    state.fileDiffResult?.let { diff ->
        FileDiffDialog(diff = diff, onDismiss = onDismissDiff)
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}
