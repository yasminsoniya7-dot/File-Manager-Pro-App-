package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.FileUtils
import com.example.data.local.FavoriteEntity
import com.example.data.local.FileTagEntity
import com.example.data.local.RecentFileEntity
import com.example.data.local.SafRootEntity
import com.example.data.local.UserPreferences
import com.example.data.repository.FileRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.BatchRenameConfig
import com.example.domain.model.BreadcrumbItem
import com.example.domain.model.ClipboardState
import com.example.domain.model.ExplorerFilter
import com.example.domain.model.ExplorerSource
import com.example.domain.model.FileCategory
import com.example.domain.model.FileDiffResult
import com.example.domain.model.FileItem
import com.example.domain.model.MountedVolumeInfo
import com.example.domain.model.PermissionStatus
import com.example.domain.model.PreviewTarget
import com.example.domain.model.SortField
import com.example.domain.model.StorageOverview
import com.example.domain.model.ThemeMode
import com.example.domain.model.ViewMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExplorerUiState(
    val source: ExplorerSource = ExplorerSource.Directory(""),
    val items: List<FileItem> = emptyList(),
    val breadcrumbs: List<BreadcrumbItem> = emptyList(),
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val clipboard: ClipboardState = ClipboardState(),
    val viewMode: ViewMode = ViewMode.LIST,
    val sortField: SortField = SortField.NAME,
    val sortAscending: Boolean = true,
    val showHidden: Boolean = false,
    val activeFilter: ExplorerFilter = ExplorerFilter.ALL,
    val isVirtualFallback: Boolean = false,
    val isDualPane: Boolean = false,
    val dualPanePath: String = "",
    val dualPaneItems: List<FileItem> = emptyList(),
    val fileDiffResult: FileDiffResult? = null,
    val mountedVolumes: List<MountedVolumeInfo> = emptyList(),
    val errorMessage: String? = null
) {
    val filteredItems: List<FileItem>
        get() = when (activeFilter) {
            ExplorerFilter.ALL -> items
            ExplorerFilter.FOLDERS -> items.filter { it.isDirectory }
            ExplorerFilter.IMAGES -> items.filter { !it.isDirectory && FileUtils.isImage(it.extension, it.mimeType) }
            ExplorerFilter.VIDEOS -> items.filter { !it.isDirectory && FileUtils.isVideo(it.extension, it.mimeType) }
            ExplorerFilter.AUDIO -> items.filter { !it.isDirectory && FileUtils.isAudio(it.extension, it.mimeType) }
            ExplorerFilter.DOCS -> items.filter { !it.isDirectory && FileUtils.isDocument(it.extension) }
            ExplorerFilter.APK -> items.filter { !it.isDirectory && FileUtils.isApk(it.extension, it.mimeType) }
            ExplorerFilter.ARCHIVES -> items.filter { !it.isDirectory && FileUtils.isArchive(it.extension) }
        }
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val selectedItems: List<FileItem> get() = items.filter { it.id in selectedIds }
    val currentDirectoryPath: String?
        get() = when (val s = source) {
            is ExplorerSource.Directory -> s.path
            is ExplorerSource.SafFolder -> s.documentUri
            else -> null
        }
    val isCurrentSaf: Boolean get() = source is ExplorerSource.SafFolder
}

data class DashboardUiState(
    val storageOverview: StorageOverview = StorageOverview(0L, 0L, 0L),
    val categoryCounts: Map<FileCategory, Int> = emptyMap(),
    val recentDownloads: List<FileItem> = emptyList(),
    val recentDeviceFiles: List<FileItem> = emptyList(),
    val isLoading: Boolean = false,
    val isRescanning: Boolean = false,
    val permissionStatus: PermissionStatus = PermissionStatus(false, false, false, 0)
)

sealed interface UiEvent {
    data class Toast(val messageKey: String, val fallbackText: String = "") : UiEvent
}

class FileMasterViewModel(private val repository: FileRepository) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferencesManager.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val favorites: StateFlow<List<FavoriteEntity>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentHistory: StateFlow<List<RecentFileEntity>> = repository.recentFilesHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fileTags: StateFlow<List<FileTagEntity>> = repository.fileTags
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val safRoots: StateFlow<List<SafRootEntity>> = repository.safRoots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _dashboard = MutableStateFlow(DashboardUiState())
    val dashboard: StateFlow<DashboardUiState> = _dashboard.asStateFlow()

    private val _explorer = MutableStateFlow(
        ExplorerUiState(source = ExplorerSource.Directory(repository.internalRootPath()))
    )
    val explorer: StateFlow<ExplorerUiState> = _explorer.asStateFlow()

    private val _previewTarget = MutableStateFlow<PreviewTarget?>(null)
    val previewTarget: StateFlow<PreviewTarget?> = _previewTarget.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var explorerStack: ArrayDeque<ExplorerSource> = ArrayDeque()

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                _explorer.update { state ->
                    val needsReload = state.showHidden != prefs.showHiddenFiles
                    val updated = state.copy(
                        viewMode = prefs.defaultViewMode,
                        sortField = prefs.sortField,
                        sortAscending = prefs.sortAscending,
                        showHidden = prefs.showHiddenFiles,
                        items = FileUtils.sortFiles(state.items, prefs.sortField, prefs.sortAscending)
                    )
                    if (needsReload && state.items.isNotEmpty()) {
                        reloadExplorer(updated.source, prefs.showHiddenFiles)
                    }
                    updated
                }
            }
        }
        refreshDashboard()
        openDirectory(repository.internalRootPath(), pushToStack = false)
    }

    fun internalRootPath(): String = repository.internalRootPath()

    fun refreshDashboard() {
        viewModelScope.launch {
            _dashboard.update { it.copy(isLoading = true) }
            val perms = repository.getPermissionStatus()
            val overview = repository.getStorageOverview()
            val counts = runCatching { repository.getCategoryCounts() }.getOrDefault(emptyMap())
            val downloads = runCatching {
                repository.listCategory(FileCategory.DOWNLOADS, false)
                    .sortedByDescending { it.lastModifiedMillis }
                    .take(8)
            }.getOrDefault(emptyList())
            val recents = runCatching { repository.queryRecentFiles(12) }.getOrDefault(emptyList())
            _dashboard.value = DashboardUiState(
                storageOverview = overview,
                categoryCounts = counts,
                recentDownloads = downloads,
                recentDeviceFiles = recents,
                isLoading = false,
                isRescanning = false,
                permissionStatus = perms
            )
        }
    }

    fun rescanMedia(doneMsg: String) {
        viewModelScope.launch {
            _dashboard.update { it.copy(isRescanning = true) }
            runCatching { repository.rescanMedia() }
            refreshDashboard()
            refreshExplorer()
            emitToast(doneMsg)
        }
    }

    fun setExplorerFilter(filter: ExplorerFilter) {
        _explorer.update { it.copy(activeFilter = filter) }
    }

    fun openDirectory(path: String, pushToStack: Boolean = true) {
        if (pushToStack && _explorer.value.source != ExplorerSource.Directory(path)) {
            explorerStack.addLast(_explorer.value.source)
        }
        val source = ExplorerSource.Directory(path)
        _explorer.update {
            it.copy(
                source = source,
                isSearchActive = false,
                searchQuery = "",
                selectedIds = emptySet(),
                breadcrumbs = repository.buildBreadcrumbs(path)
            )
        }
        reloadExplorer(source, preferences.value.showHiddenFiles)
    }

    fun openSafRoot(treeUri: String, documentUri: String? = null, displayName: String) {
        explorerStack.addLast(_explorer.value.source)
        val docUri = documentUri ?: treeUri
        val source = ExplorerSource.SafFolder(treeUri, docUri, displayName)
        _explorer.update {
            it.copy(
                source = source,
                isSearchActive = false,
                searchQuery = "",
                selectedIds = emptySet(),
                breadcrumbs = listOf(BreadcrumbItem(displayName, docUri, isSaf = true, safTreeUri = treeUri))
            )
        }
        reloadExplorer(source, preferences.value.showHiddenFiles)
    }

    fun openCategory(category: FileCategory) {
        if (category == FileCategory.INTERNAL) {
            openDirectory(repository.internalRootPath())
            return
        }
        explorerStack.addLast(_explorer.value.source)
        val source = ExplorerSource.Category(category)
        _explorer.update {
            it.copy(
                source = source,
                isSearchActive = false,
                searchQuery = "",
                selectedIds = emptySet(),
                breadcrumbs = emptyList()
            )
        }
        reloadExplorer(source, preferences.value.showHiddenFiles)
    }

    fun navigateUpExplorer(): Boolean {
        val state = _explorer.value
        if (state.isSelectionMode) {
            clearSelection()
            return true
        }
        if (state.isSearchActive) {
            closeSearch()
            return true
        }
        if (state.source is ExplorerSource.Directory) {
            val current = state.source.path
            val root = repository.internalRootPath()
            if (current != root && current.startsWith(root)) {
                val parent = java.io.File(current).parent ?: root
                openDirectory(parent, pushToStack = false)
                return true
            }
        }
        if (explorerStack.isNotEmpty()) {
            val prev = explorerStack.removeLast()
            _explorer.update {
                it.copy(
                    source = prev,
                    selectedIds = emptySet(),
                    breadcrumbs = if (prev is ExplorerSource.Directory) repository.buildBreadcrumbs(prev.path) else emptyList()
                )
            }
            reloadExplorer(prev, preferences.value.showHiddenFiles)
            return true
        }
        return false
    }

    fun refreshExplorer() {
        reloadExplorer(_explorer.value.source, preferences.value.showHiddenFiles)
        refreshDashboard()
    }

    private fun reloadExplorer(source: ExplorerSource, showHidden: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _explorer.update { it.copy(isLoading = true, errorMessage = null, activeFilter = ExplorerFilter.ALL) }
            var virtualFallback = false
            val raw = runCatching {
                when (source) {
                    is ExplorerSource.Directory -> {
                        val (list, isFallback) = repository.listDirectory(source.path, showHidden)
                        virtualFallback = isFallback
                        list
                    }
                    is ExplorerSource.SafFolder -> repository.listSafDirectory(
                        source.treeUri,
                        if (source.documentUri == source.treeUri) null else source.documentUri,
                        showHidden
                    )
                    is ExplorerSource.Category -> repository.listCategory(source.category, showHidden)
                    is ExplorerSource.Search -> repository.searchFiles(source.query, showHidden)
                }
            }.getOrElse { err ->
                _explorer.update { it.copy(isLoading = false, errorMessage = err.message) }
                return@launch
            }
            val favSet = favorites.value.map { it.path }.toSet()
            val tagMap = fileTags.value.associateBy { it.path }
            val enriched = raw.map { item ->
                val tag = tagMap[item.path]
                item.copy(
                    isFavorite = item.path in favSet,
                    tagLabel = tag?.tagLabel?.takeIf { it.isNotBlank() },
                    tagColorHex = tag?.tagColorHex,
                    note = tag?.note?.takeIf { it.isNotBlank() }
                )
            }
            val sorted = FileUtils.sortFiles(enriched, preferences.value.sortField, preferences.value.sortAscending)
            _explorer.update { it.copy(items = sorted, isLoading = false, isVirtualFallback = virtualFallback) }
        }
    }

    fun startSearch() {
        _explorer.update { it.copy(isSearchActive = true) }
    }

    fun updateSearchQuery(query: String) {
        _explorer.update { it.copy(searchQuery = query, isSearchActive = true) }
        if (query.trim().length >= 2) {
            reloadExplorer(ExplorerSource.Search(query.trim()), preferences.value.showHiddenFiles)
        } else if (query.isBlank()) {
            reloadExplorer(_explorer.value.source, preferences.value.showHiddenFiles)
        }
    }

    fun closeSearch() {
        _explorer.update { it.copy(isSearchActive = false, searchQuery = "") }
        reloadExplorer(_explorer.value.source, preferences.value.showHiddenFiles)
    }

    // Selection & Clipboard
    fun toggleSelect(item: FileItem) {
        _explorer.update { state ->
            val next = if (item.id in state.selectedIds) state.selectedIds - item.id else state.selectedIds + item.id
            state.copy(selectedIds = next)
        }
    }

    fun selectAll() {
        _explorer.update { state -> state.copy(selectedIds = state.items.map { it.id }.toSet()) }
    }

    fun clearSelection() {
        _explorer.update { it.copy(selectedIds = emptySet()) }
    }

    fun copyToClipboard(items: List<FileItem>) {
        _explorer.update { it.copy(clipboard = ClipboardState(items, isMove = false), selectedIds = emptySet()) }
    }

    fun cutToClipboard(items: List<FileItem>) {
        _explorer.update { it.copy(clipboard = ClipboardState(items, isMove = true), selectedIds = emptySet()) }
    }

    fun clearClipboard() {
        _explorer.update { it.copy(clipboard = ClipboardState()) }
    }

    fun pasteClipboard(successMsg: String, failMsg: String) {
        val clip = _explorer.value.clipboard
        val destDir = _explorer.value.currentDirectoryPath ?: return
        if (!clip.hasItems || _explorer.value.isCurrentSaf) {
            emitToast(failMsg)
            return
        }
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.copyOrMove(clip.items, destDir, clip.isMove)
            _explorer.update { it.copy(isBusy = false) }
            if (result.isSuccess) {
                if (clip.isMove) clearClipboard()
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast("$failMsg: ${result.exceptionOrNull()?.message.orEmpty()}")
            }
        }
    }

    // CRUD Operations
    fun createFolder(name: String, successMsg: String, failMsg: String) {
        val state = _explorer.value
        val target = state.currentDirectoryPath ?: repository.internalRootPath()
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.createFolder(target, name, state.isCurrentSaf)
            _explorer.update { it.copy(isBusy = false) }
            if (result.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast("$failMsg: ${result.exceptionOrNull()?.message.orEmpty()}")
            }
        }
    }

    fun renameItem(item: FileItem, newName: String, successMsg: String, failMsg: String) {
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.renameItem(item, newName)
            _explorer.update { it.copy(isBusy = false) }
            if (result.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast("$failMsg: ${result.exceptionOrNull()?.message.orEmpty()}")
            }
        }
    }

    fun batchRename(items: List<FileItem>, config: BatchRenameConfig, successMsg: String, failMsg: String) {
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.batchRename(items, config)
            _explorer.update { it.copy(isBusy = false, selectedIds = emptySet()) }
            if (result.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast(failMsg)
            }
        }
    }

    fun deleteToRecycleBin(items: List<FileItem>, successMsg: String, failMsg: String) {
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.moveToRecycleBin(items)
            _explorer.update { it.copy(isBusy = false, selectedIds = emptySet()) }
            if (result.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast(failMsg)
            }
        }
    }

    fun deletePermanently(items: List<FileItem>, successMsg: String, failMsg: String) {
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.deletePermanently(items)
            _explorer.update { it.copy(isBusy = false, selectedIds = emptySet()) }
            if (result.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast(failMsg)
            }
        }
    }

    fun createZip(items: List<FileItem>, zipName: String, successMsg: String, failMsg: String) {
        val destDir = _explorer.value.currentDirectoryPath?.takeIf { !_explorer.value.isCurrentSaf }
            ?: repository.downloadsPath()
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.createZip(items, destDir, zipName)
            _explorer.update { it.copy(isBusy = false, selectedIds = emptySet()) }
            if (result.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast(failMsg)
            }
        }
    }

    fun extractZip(item: FileItem, successMsg: String, failMsg: String) {
        val destDir = java.io.File(item.path).parent?.takeIf { !item.isSaf } ?: repository.downloadsPath()
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.extractZip(item, destDir)
            _explorer.update { it.copy(isBusy = false) }
            if (result.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast(failMsg)
            }
        }
    }

    fun moveToVault(item: FileItem, successMsg: String, failMsg: String) {
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val result = repository.moveToVault(item)
            _explorer.update { it.copy(isBusy = false, selectedIds = emptySet()) }
            if (result.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
            } else {
                emitToast(failMsg)
            }
        }
    }

    fun toggleFavorite(item: FileItem, addedMsg: String, removedMsg: String) {
        viewModelScope.launch {
            val isNowFav = repository.toggleFavorite(item)
            _explorer.update { state ->
                state.copy(items = state.items.map { if (it.path == item.path) it.copy(isFavorite = isNowFav) else it })
            }
            emitToast(if (isNowFav) addedMsg else removedMsg)
        }
    }

    fun saveTagAndNote(path: String, label: String, colorHex: Long, note: String, msg: String) {
        viewModelScope.launch {
            repository.saveTagAndNote(path, label, colorHex, note)
            _explorer.update { state ->
                state.copy(
                    items = state.items.map {
                        if (it.path == path) {
                            it.copy(
                                tagLabel = label.takeIf { l -> l.isNotBlank() },
                                tagColorHex = colorHex,
                                note = note.takeIf { n -> n.isNotBlank() }
                            )
                        } else it
                    }
                )
            }
            emitToast(msg)
        }
    }

    fun onItemOpened(item: FileItem) {
        if (item.isDirectory) {
            if (item.isSaf && item.safTreeUri != null) {
                openSafRoot(item.safTreeUri, item.contentUri ?: item.path, item.name)
            } else {
                openDirectory(item.path)
            }
            return
        }
        viewModelScope.launch { repository.recordRecent(item) }
        val ext = item.extension
        val mime = item.mimeType
        val target = when {
            FileUtils.isImage(ext, mime) -> {
                val images = _explorer.value.items.filter { !it.isDirectory && FileUtils.isImage(it.extension, it.mimeType) }
                PreviewTarget.Image(item, images.ifEmpty { listOf(item) })
            }
            FileUtils.isVideo(ext, mime) -> PreviewTarget.Video(item)
            FileUtils.isAudio(ext, mime) -> PreviewTarget.Audio(item)
            FileUtils.isPdf(ext, mime) -> PreviewTarget.Pdf(item)
            FileUtils.isApk(ext, mime) -> PreviewTarget.Apk(item)
            FileUtils.isZip(ext) -> PreviewTarget.Zip(item)
            FileUtils.isText(ext, mime) -> PreviewTarget.Text(item)
            else -> null
        }
        _previewTarget.value = target
    }

    fun openPreviewDirect(target: PreviewTarget) {
        _previewTarget.value = target
    }

    fun closePreview() {
        _previewTarget.value = null
    }

    // SAF & Preferences
    fun addSafRoot(treeUri: Uri) {
        viewModelScope.launch {
            repository.addSafRoot(treeUri)
            refreshDashboard()
        }
    }

    fun removeSafRoot(entity: SafRootEntity) {
        viewModelScope.launch {
            repository.removeSafRoot(entity)
            refreshDashboard()
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.preferencesManager.setLanguage(language) }
    }

    fun toggleLanguage() {
        val next = if (preferences.value.language == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
        setLanguage(next)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.preferencesManager.setThemeMode(mode) }
    }

    fun setViewMode(mode: ViewMode) {
        viewModelScope.launch { repository.preferencesManager.setViewMode(mode) }
    }

    fun setSort(field: SortField, ascending: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setSort(field, ascending) }
    }

    fun setShowHidden(show: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setShowHidden(show) }
    }

    fun markOnboardingDone() {
        viewModelScope.launch { repository.preferencesManager.setOnboardingDone(true) }
    }

    // Dual-Pane Explorer, Mounted Volumes (SD/USB OTG), and File Comparison
    fun toggleDualPane() {
        val next = !_explorer.value.isDualPane
        val initialSecondary = _explorer.value.dualPanePath.ifEmpty { repository.downloadsPath() }
        _explorer.update { it.copy(isDualPane = next, dualPanePath = initialSecondary) }
        if (next) openDualPaneDirectory(initialSecondary)
    }

    fun openDualPaneDirectory(path: String) {
        viewModelScope.launch {
            val (items, _) = repository.listDirectory(path, _explorer.value.showHidden)
            val sorted = FileUtils.sortFiles(items, _explorer.value.sortField, _explorer.value.sortAscending)
            _explorer.update { it.copy(dualPanePath = path, dualPaneItems = sorted) }
        }
    }

    fun transferToDualPane(items: List<FileItem>, isMove: Boolean, successMsg: String, failMsg: String) {
        val dest = _explorer.value.dualPanePath
        if (dest.isBlank()) return
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val res = repository.copyOrMove(items, dest, isMove)
            _explorer.update { it.copy(isBusy = false, selectedIds = emptySet()) }
            if (res.isSuccess) {
                emitToast(successMsg)
                refreshExplorer()
                openDualPaneDirectory(dest)
            } else {
                emitToast(failMsg)
            }
        }
    }

    fun refreshMountedVolumes() {
        viewModelScope.launch {
            val vols = repository.discoverMountedVolumes()
            _explorer.update { it.copy(mountedVolumes = vols) }
        }
    }

    fun compareTwoFiles(left: FileItem, right: FileItem) {
        viewModelScope.launch {
            _explorer.update { it.copy(isBusy = true) }
            val res = repository.compareFiles(left, right).getOrNull()
            _explorer.update { it.copy(isBusy = false, fileDiffResult = res) }
        }
    }

    fun clearFileDiff() {
        _explorer.update { it.copy(fileDiffResult = null) }
    }

    fun saveEditedText(item: FileItem, content: String, okMsg: String, failMsg: String) {
        viewModelScope.launch {
            val res = repository.saveEditedTextFile(item, content)
            emitToast(if (res.isSuccess) okMsg else failMsg)
        }
    }

    fun emitToast(message: String) {
        viewModelScope.launch { _events.emit(message) }
    }

    class Factory(private val repository: FileRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FileMasterViewModel(repository) as T
        }
    }
}
