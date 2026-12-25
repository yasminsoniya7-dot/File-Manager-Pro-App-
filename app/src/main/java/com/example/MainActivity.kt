package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.FileUtils
import com.example.data.storage.PermissionHelper
import com.example.domain.model.FileItem
import com.example.domain.model.ViewMode
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.ui.screens.AnalyzerScreen
import com.example.ui.screens.ChecksumDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.OnboardingPermissionScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.ToolSubScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.FileMasterTheme
import com.example.ui.viewmodel.FileMasterViewModel
import com.example.ui.viewmodel.ToolsViewModel

enum class MainTab { HOME, FILES, ANALYZER, TOOLS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FileMasterApp
        setContent {
            val mainVm: FileMasterViewModel = viewModel(factory = FileMasterViewModel.Factory(app.repository))
            val toolsVm: ToolsViewModel = viewModel(factory = ToolsViewModel.Factory(app.repository))
            FileMasterRoot(mainVm = mainVm, toolsVm = toolsVm)
        }
    }
}

@Composable
private fun FileMasterRoot(
    mainVm: FileMasterViewModel,
    toolsVm: ToolsViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by mainVm.preferences.collectAsStateWithLifecycle()
    val dashboard by mainVm.dashboard.collectAsStateWithLifecycle()
    val explorer by mainVm.explorer.collectAsStateWithLifecycle()
    val favorites by mainVm.favorites.collectAsStateWithLifecycle()
    val safRoots by mainVm.safRoots.collectAsStateWithLifecycle()
    val previewTarget by mainVm.previewTarget.collectAsStateWithLifecycle()

    val toolsState by toolsVm.state.collectAsStateWithLifecycle()
    val recycleBin by toolsVm.recycleBinItems.collectAsStateWithLifecycle()
    val vaultItems by toolsVm.vaultItems.collectAsStateWithLifecycle()

    val strings = stringsFor(prefs.language)
    val snackbarHostState = remember { SnackbarHostState() }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var toolSubScreen by rememberSaveable { mutableStateOf(ToolSubScreen.HUB) }
    var showChecksumDialog by remember { mutableStateOf(false) }

    // Toast / Snackbar collector
    LaunchedEffect(Unit) {
        mainVm.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Refresh permissions and real storage stats when returning from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainVm.refreshDashboard()
                toolsVm.refreshCacheSize()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Activity Result Launchers for real native permissions & SAF
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        mainVm.refreshDashboard()
        mainVm.refreshExplorer()
    }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            mainVm.addSafRoot(uri)
            mainVm.emitToast(strings.safConnected)
        }
    }

    val openAllFilesSettings: () -> Unit = {
        runCatching {
            context.startActivity(PermissionHelper.buildAllFilesAccessIntent(context))
        }.onFailure {
            mainVm.emitToast(strings.operationFailed)
        }
    }

    val requestMediaAndRefresh: () -> Unit = {
        mediaPermissionLauncher.launch(PermissionHelper.mediaPermissionsToRequest())
    }

    FileMasterTheme(themeMode = prefs.themeMode) {
        CompositionLocalProvider(LocalAppStrings provides strings) {
            when {
                showSplash -> {
                    SplashScreen(onFinished = { showSplash = false })
                }
                !prefs.onboardingDone && !dashboard.permissionStatus.hasAnyStorageAccess -> {
                    OnboardingPermissionScreen(
                        status = dashboard.permissionStatus,
                        onRequestMedia = requestMediaAndRefresh,
                        onRequestAllFiles = openAllFilesSettings,
                        onPickSaf = { safTreeLauncher.launch(null) },
                        onContinue = {
                            mainVm.markOnboardingDone()
                            mainVm.refreshDashboard()
                            mainVm.refreshExplorer()
                        }
                    )
                }
                previewTarget != null -> {
                    PreviewScreen(
                        target = previewTarget!!,
                        apkInfo = toolsState.apkInfo,
                        isInspectingApk = toolsState.isInspectingApk,
                        onInspectApk = { toolsVm.inspectApk(it) },
                        zipEntries = toolsState.zipEntries,
                        isReadingZip = toolsState.isReadingZip,
                        onInspectZip = { toolsVm.inspectZip(it) },
                        onExtractZip = { mainVm.extractZip(it, strings.zipExtracted, strings.operationFailed) },
                        onClose = { mainVm.closePreview() }
                    )
                }
                showSettings -> {
                    SettingsScreen(
                        prefs = prefs,
                        permissionStatus = dashboard.permissionStatus,
                        cacheSizeBytes = toolsState.cacheSizeBytes,
                        onBack = { showSettings = false },
                        onSetLanguage = { mainVm.setLanguage(it) },
                        onSetTheme = { mainVm.setThemeMode(it) },
                        onSetViewMode = { mainVm.setViewMode(it) },
                        onSetSortField = { mainVm.setSort(it, prefs.sortAscending) },
                        onSetShowHidden = { mainVm.setShowHidden(it) },
                        onRequestMediaPermissions = requestMediaAndRefresh,
                        onOpenAllFilesAccess = openAllFilesSettings,
                        onPickSafFolder = { safTreeLauncher.launch(null) },
                        onRescanMedia = { mainVm.rescanMedia(strings.rescanDone) },
                        onClearCache = {
                            toolsVm.clearCache { mainVm.emitToast(strings.cacheCleared) }
                        }
                    )
                }
                else -> {
                    BackHandler(enabled = currentTab != MainTab.HOME && !(currentTab == MainTab.FILES && explorer.isSelectionMode)) {
                        if (currentTab == MainTab.FILES) {
                            if (!mainVm.navigateUpExplorer()) currentTab = MainTab.HOME
                        } else if (currentTab == MainTab.TOOLS && toolSubScreen != ToolSubScreen.HUB) {
                            toolSubScreen = ToolSubScreen.HUB
                        } else {
                            currentTab = MainTab.HOME
                        }
                    }

                    val navItems = listOf(
                        NavDestination(MainTab.HOME, strings.navHome, Icons.Outlined.Home, Icons.Rounded.Home),
                        NavDestination(MainTab.FILES, strings.navFiles, Icons.Outlined.Folder, Icons.Rounded.Folder),
                        NavDestination(MainTab.ANALYZER, strings.navAnalyzer, Icons.Outlined.Analytics, Icons.Rounded.Analytics),
                        NavDestination(MainTab.TOOLS, strings.navTools, Icons.Outlined.Build, Icons.Rounded.Build)
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 0.dp
                                    ) {
                                        navItems.forEach { dest ->
                                            val selected = currentTab == dest.tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { currentTab = dest.tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = dest.label
                                                    )
                                                },
                                                label = { Text(dest.label, maxLines = 1) },
                                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                        Spacer(Modifier.weight(1f))
                                        navItems.forEach { dest ->
                                            val selected = currentTab == dest.tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = dest.tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = dest.label
                                                    )
                                                },
                                                label = { Text(dest.label) }
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (currentTab) {
                                        MainTab.HOME -> DashboardScreen(
                                            state = dashboard,
                                            favorites = favorites,
                                            onToggleLanguage = { mainVm.toggleLanguage() },
                                            onRescanMedia = { mainVm.rescanMedia(strings.rescanDone) },
                                            onOpenSearch = {
                                                currentTab = MainTab.FILES
                                                mainVm.startSearch()
                                            },
                                            onOpenSettings = { showSettings = true },
                                            onRequestPermissions = {
                                                if (!dashboard.permissionStatus.hasMediaAccess) {
                                                    requestMediaAndRefresh()
                                                } else {
                                                    openAllFilesSettings()
                                                }
                                            },
                                            onPickSafFolder = { safTreeLauncher.launch(null) },
                                            onCategoryClick = { cat ->
                                                mainVm.openCategory(cat)
                                                currentTab = MainTab.FILES
                                            },
                                            onFavoriteClick = { fav ->
                                                if (fav.isSaf && fav.safTreeUri != null) {
                                                    mainVm.openSafRoot(fav.safTreeUri, fav.contentUri ?: fav.path, fav.name)
                                                    currentTab = MainTab.FILES
                                                } else if (fav.isDirectory) {
                                                    mainVm.openDirectory(fav.path)
                                                    currentTab = MainTab.FILES
                                                } else {
                                                    val item = FileItem(
                                                        id = fav.path,
                                                        name = fav.name,
                                                        path = fav.path,
                                                        contentUri = fav.contentUri,
                                                        isDirectory = false,
                                                        sizeBytes = 0L,
                                                        lastModifiedMillis = 0L,
                                                        mimeType = FileUtils.guessMimeType(fav.name),
                                                        extension = fav.name.substringAfterLast('.', "").lowercase()
                                                    )
                                                    mainVm.onItemOpened(item)
                                                }
                                            },
                                            onFileClick = { file ->
                                                if (file.isDirectory) {
                                                    mainVm.openDirectory(file.path)
                                                    currentTab = MainTab.FILES
                                                } else {
                                                    mainVm.onItemOpened(file)
                                                }
                                            },
                                            onOpenAnalyzer = { currentTab = MainTab.ANALYZER },
                                            onOpenSafRoot = { treeUri, name ->
                                                mainVm.openSafRoot(treeUri, null, name)
                                                currentTab = MainTab.FILES
                                            }
                                        )

                                        MainTab.FILES -> ExplorerScreen(
                                            state = explorer,
                                            permissionStatus = dashboard.permissionStatus,
                                            onRequestMedia = requestMediaAndRefresh,
                                            onRequestAllFiles = openAllFilesSettings,
                                            onChangeFilter = { mainVm.setExplorerFilter(it) },
                                            onNavigateBack = {
                                                val handled = mainVm.navigateUpExplorer()
                                                if (!handled) currentTab = MainTab.HOME
                                                true
                                            },
                                            onOpenDirectory = { mainVm.openDirectory(it) },
                                            onOpenSaf = { tree, doc, name -> mainVm.openSafRoot(tree, doc, name) },
                                            onItemOpen = { item ->
                                                mainVm.onItemOpened(item)
                                                if (!item.isDirectory && mainVm.previewTarget.value == null) {
                                                    FileUtils.openExternally(context, item)
                                                }
                                            },
                                            onToggleSelect = { mainVm.toggleSelect(it) },
                                            onSelectAll = { mainVm.selectAll() },
                                            onClearSelection = { mainVm.clearSelection() },
                                            onStartSearch = { mainVm.startSearch() },
                                            onSearchChange = { mainVm.updateSearchQuery(it) },
                                            onCloseSearch = { mainVm.closeSearch() },
                                            onRefresh = { mainVm.refreshExplorer() },
                                            onToggleViewMode = {
                                                val next = if (explorer.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
                                                mainVm.setViewMode(next)
                                            },
                                            onChangeSort = { field, asc -> mainVm.setSort(field, asc) },
                                            onToggleHidden = { mainVm.setShowHidden(!explorer.showHidden) },
                                            onCreateFolder = { mainVm.createFolder(it, strings.folderCreated, strings.operationFailed) },
                                            onRenameItem = { item, newName -> mainVm.renameItem(item, newName, strings.renamedSuccess, strings.operationFailed) },
                                            onBatchRename = { items, cfg -> mainVm.batchRename(items, cfg, strings.renamedSuccess, strings.operationFailed) },
                                            onCopy = { mainVm.copyToClipboard(it) },
                                            onCut = { mainVm.cutToClipboard(it) },
                                            onPaste = { mainVm.pasteClipboard(strings.operationSuccess, strings.operationFailed) },
                                            onClearClipboard = { mainVm.clearClipboard() },
                                            onDeleteToRecycle = { mainVm.deleteToRecycleBin(it, strings.movedToTrash, strings.operationFailed) },
                                            onDeletePermanently = { mainVm.deletePermanently(it, strings.operationSuccess, strings.operationFailed) },
                                            onCreateZip = { items, name -> mainVm.createZip(items, name, strings.zipCreated, strings.operationFailed) },
                                            onExtractZip = { mainVm.extractZip(it, strings.zipExtracted, strings.operationFailed) },
                                            onMoveToVault = { mainVm.moveToVault(it, strings.operationSuccess, strings.operationFailed) },
                                            onToggleFavorite = { mainVm.toggleFavorite(it, strings.addedToFavorites, strings.removedFromFavorites) },
                                            onSaveTagAndNote = { path, lbl, clr, note -> mainVm.saveTagAndNote(path, lbl, clr, note, strings.noteSaved) },
                                            onShowChecksum = { item ->
                                                showChecksumDialog = true
                                                toolsVm.calculateChecksums(item)
                                            }
                                        )

                                        MainTab.ANALYZER -> AnalyzerScreen(
                                            overview = dashboard.storageOverview,
                                            toolsState = toolsState,
                                            onAnalyze = { toolsVm.analyzeStorage() },
                                            onCancelScan = { toolsVm.cancelActiveScan() },
                                            onOpenCategory = { cat ->
                                                mainVm.openCategory(cat)
                                                currentTab = MainTab.FILES
                                            },
                                            onOpenFolder = { path ->
                                                mainVm.openDirectory(path)
                                                currentTab = MainTab.FILES
                                            },
                                            onOpenFile = { mainVm.onItemOpened(it) },
                                            onOpenDuplicates = {
                                                toolSubScreen = ToolSubScreen.DUPLICATES
                                                currentTab = MainTab.TOOLS
                                            },
                                            onOpenLargeFiles = {
                                                toolSubScreen = ToolSubScreen.LARGE_FILES
                                                currentTab = MainTab.TOOLS
                                            },
                                            onOpenEmptyFolders = {
                                                toolSubScreen = ToolSubScreen.EMPTY_FOLDERS
                                                currentTab = MainTab.TOOLS
                                            },
                                            onOpenRecycleBin = {
                                                toolSubScreen = ToolSubScreen.RECYCLE_BIN
                                                currentTab = MainTab.TOOLS
                                            }
                                        )

                                        MainTab.TOOLS -> ToolsScreen(
                                            activeSubScreen = toolSubScreen,
                                            onSelectSubScreen = { toolSubScreen = it },
                                            prefs = prefs,
                                            toolsState = toolsState,
                                            recycleBinItems = recycleBin,
                                            vaultItems = vaultItems,
                                            favorites = favorites,
                                            safRoots = safRoots,
                                            onScanDuplicates = { toolsVm.scanDuplicates() },
                                            onDeleteDuplicate = { file ->
                                                toolsVm.deleteDuplicateFile(file) { ok ->
                                                    mainVm.emitToast(if (ok) strings.movedToTrash else strings.operationFailed)
                                                }
                                            },
                                            onScanLargeFiles = { mb -> toolsVm.scanLargeFiles(mb) },
                                            onDeleteLargeFile = { file ->
                                                toolsVm.deleteLargeFile(file) { ok ->
                                                    mainVm.emitToast(if (ok) strings.movedToTrash else strings.operationFailed)
                                                }
                                            },
                                            onScanEmptyFolders = { toolsVm.scanEmptyFolders() },
                                            onCleanEmptyFolders = {
                                                toolsVm.cleanAllEmptyFolders { cnt ->
                                                    mainVm.emitToast("$cnt — ${strings.operationSuccess}")
                                                }
                                            },
                                            onRestoreBin = { entity ->
                                                toolsVm.restoreFromBin(entity) { ok ->
                                                    mainVm.emitToast(if (ok) strings.restoredSuccess else strings.operationFailed)
                                                }
                                            },
                                            onDeleteBin = { entity ->
                                                toolsVm.deleteFromBin(entity) { ok ->
                                                    mainVm.emitToast(if (ok) strings.operationSuccess else strings.operationFailed)
                                                }
                                            },
                                            onEmptyBin = {
                                                toolsVm.emptyBin { ok ->
                                                    mainVm.emitToast(if (ok) strings.operationSuccess else strings.operationFailed)
                                                }
                                            },
                                            onSetVaultPin = { pin -> toolsVm.setVaultPin(pin) {} },
                                            onUnlockVault = { pin -> toolsVm.tryUnlockVault(pin, prefs) },
                                            onLockVault = { toolsVm.lockVault() },
                                            onRestoreVault = { entity ->
                                                toolsVm.restoreFromVault(entity) { ok ->
                                                    mainVm.emitToast(if (ok) strings.restoredSuccess else strings.operationFailed)
                                                }
                                            },
                                            onDeleteVault = { entity ->
                                                toolsVm.deleteFromVault(entity) { ok ->
                                                    mainVm.emitToast(if (ok) strings.operationSuccess else strings.operationFailed)
                                                }
                                            },
                                            onOpenCategory = { cat ->
                                                mainVm.openCategory(cat)
                                                currentTab = MainTab.FILES
                                            },
                                            onOpenFile = { mainVm.onItemOpened(it) },
                                            onOpenFavorite = { fav ->
                                                if (fav.isSaf && fav.safTreeUri != null) {
                                                    mainVm.openSafRoot(fav.safTreeUri, fav.contentUri ?: fav.path, fav.name)
                                                    currentTab = MainTab.FILES
                                                } else if (fav.isDirectory) {
                                                    mainVm.openDirectory(fav.path)
                                                    currentTab = MainTab.FILES
                                                }
                                            },
                                            onPickSafFolder = { safTreeLauncher.launch(null) },
                                            onOpenSafRoot = { root ->
                                                mainVm.openSafRoot(root.treeUri, null, root.displayName)
                                                currentTab = MainTab.FILES
                                            },
                                            onRemoveSafRoot = { mainVm.removeSafRoot(it) },
                                            onToast = { mainVm.emitToast(it) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showChecksumDialog) {
                ChecksumDialog(
                    info = toolsState.checksumInfo,
                    isLoading = toolsState.isCalculatingChecksum,
                    onCopied = { mainVm.emitToast(it) },
                    onDismiss = {
                        showChecksumDialog = false
                        toolsVm.clearChecksum()
                    }
                )
            }
        }
    }
}

private data class NavDestination(
    val tab: MainTab,
    val label: String,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector
)
