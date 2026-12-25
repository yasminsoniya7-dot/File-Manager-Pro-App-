package com.example

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.FileUtils
import com.example.data.storage.PermissionHelper
import com.example.domain.model.AppModule
import com.example.domain.model.DevStudioTab
import com.example.domain.model.FileItem
import com.example.domain.model.PrimaryTab
import com.example.domain.model.ToolkitTab
import com.example.domain.model.ViewMode
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.ui.screens.ChecksumDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.OnboardingPermissionScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.ToolSubScreen
import com.example.ui.screens.devstudio.DevStudioContainerScreen
import com.example.ui.screens.toolkit.ToolkitContainerScreen
import com.example.ui.theme.FileMasterTheme
import com.example.ui.viewmodel.FileMasterViewModel
import com.example.ui.viewmodel.ToolsViewModel
import com.example.ui.viewmodel.UltimateStudioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FileMasterApp
        setContent {
            val mainVm: FileMasterViewModel = viewModel(factory = FileMasterViewModel.Factory(app.repository))
            val toolsVm: ToolsViewModel = viewModel(factory = ToolsViewModel.Factory(app.repository))
            val studioVm: UltimateStudioViewModel = viewModel(factory = UltimateStudioViewModel.Factory(app.repository))
            FileMasterRoot(mainVm = mainVm, toolsVm = toolsVm, studioVm = studioVm)
        }
    }
}

@Composable
private fun FileMasterRoot(
    mainVm: FileMasterViewModel,
    toolsVm: ToolsViewModel,
    studioVm: UltimateStudioViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val prefs by mainVm.preferences.collectAsStateWithLifecycle()
    val dashboard by mainVm.dashboard.collectAsStateWithLifecycle()
    val explorer by mainVm.explorer.collectAsStateWithLifecycle()
    val favorites by mainVm.favorites.collectAsStateWithLifecycle()
    val safRoots by mainVm.safRoots.collectAsStateWithLifecycle()
    val previewTarget by mainVm.previewTarget.collectAsStateWithLifecycle()

    val toolsState by toolsVm.state.collectAsStateWithLifecycle()
    val recycleBin by toolsVm.recycleBinItems.collectAsStateWithLifecycle()
    val vaultItems by toolsVm.vaultItems.collectAsStateWithLifecycle()

    val devState by studioVm.dev.collectAsStateWithLifecycle()
    val extraState by studioVm.extra.collectAsStateWithLifecycle()
    val transferSession by studioVm.transferSession.collectAsStateWithLifecycle()
    val transferPeers by studioVm.transferPeers.collectAsStateWithLifecycle()
    val transferHistory by studioVm.transferHistory.collectAsStateWithLifecycle()

    val strings = stringsFor(prefs.language)
    val snackbarHostState = remember { SnackbarHostState() }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var primaryTab by rememberSaveable { mutableStateOf(PrimaryTab.DASHBOARD) }
    var devTab by rememberSaveable { mutableStateOf(DevStudioTab.APP_MANAGER) }
    var toolkitTab by rememberSaveable { mutableStateOf(ToolkitTab.ANALYZER) }
    var toolSubScreen by rememberSaveable { mutableStateOf(ToolSubScreen.HUB) }
    var showChecksumDialog by remember { mutableStateOf(false) }
    var pendingTransferFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }

    LaunchedEffect(Unit) {
        mainVm.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainVm.refreshDashboard()
                mainVm.refreshMountedVolumes()
                toolsVm.refreshCacheSize()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val cached = copyUriToCache(context, uri, "picked_apks", "selected.apk")
                if (cached != null) {
                    studioVm.inspectApkDeep(cached.absolutePath) { ok ->
                        if (!ok) mainVm.emitToast(strings.operationFailed)
                    }
                    devTab = DevStudioTab.APK_INSPECTOR
                    primaryTab = PrimaryTab.DEV_STUDIO
                } else {
                    mainVm.emitToast(strings.operationFailed)
                }
            }
        }
    }

    val archivePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val cached = copyUriToCache(context, uri, "picked_archives", "archive.zip")
                if (cached != null) {
                    studioVm.inspectArchiveDeep(cached.absolutePath)
                    toolkitTab = ToolkitTab.ARCHIVE
                    primaryTab = PrimaryTab.TOOLKIT
                } else {
                    mainVm.emitToast(strings.operationFailed)
                }
            }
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

    fun navigateToModule(module: AppModule) {
        when (module) {
            AppModule.DASHBOARD -> primaryTab = PrimaryTab.DASHBOARD
            AppModule.EXPLORER -> primaryTab = PrimaryTab.EXPLORER
            AppModule.APP_MANAGER -> {
                devTab = DevStudioTab.APP_MANAGER
                primaryTab = PrimaryTab.DEV_STUDIO
            }
            AppModule.APK_INSPECTOR -> {
                devTab = DevStudioTab.APK_INSPECTOR
                primaryTab = PrimaryTab.DEV_STUDIO
            }
            AppModule.SOURCE_STUDIO -> {
                devTab = DevStudioTab.SOURCE_STUDIO
                primaryTab = PrimaryTab.DEV_STUDIO
            }
            AppModule.STORAGE_ANALYZER -> {
                toolkitTab = ToolkitTab.ANALYZER
                primaryTab = PrimaryTab.TOOLKIT
            }
            AppModule.ARCHIVE_MANAGER -> {
                toolkitTab = ToolkitTab.ARCHIVE
                primaryTab = PrimaryTab.TOOLKIT
            }
            AppModule.FILE_TRANSFER -> {
                toolkitTab = ToolkitTab.TRANSFER
                primaryTab = PrimaryTab.TOOLKIT
            }
            AppModule.SECURITY_CENTER -> {
                toolkitTab = ToolkitTab.SECURITY
                primaryTab = PrimaryTab.TOOLKIT
            }
            AppModule.SETTINGS -> primaryTab = PrimaryTab.SETTINGS
        }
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
                        mediaMetadata = toolsState.mediaMetadata,
                        onLoadMediaMetadata = { toolsVm.loadMediaMetadata(it) },
                        onOpenInApkInspector = { apkItem ->
                            mainVm.closePreview()
                            studioVm.inspectApkDeep(apkItem.path)
                            devTab = DevStudioTab.APK_INSPECTOR
                            primaryTab = PrimaryTab.DEV_STUDIO
                        },
                        onOpenInCodeStudio = { textItem ->
                            mainVm.closePreview()
                            studioVm.openStorageFileInStudio(textItem)
                            devTab = DevStudioTab.SOURCE_STUDIO
                            primaryTab = PrimaryTab.DEV_STUDIO
                        },
                        onClose = { mainVm.closePreview() }
                    )
                }
                else -> {
                    BackHandler(
                        enabled = primaryTab != PrimaryTab.DASHBOARD &&
                            !(primaryTab == PrimaryTab.EXPLORER && explorer.isSelectionMode)
                    ) {
                        when {
                            primaryTab == PrimaryTab.EXPLORER -> {
                                if (!mainVm.navigateUpExplorer()) primaryTab = PrimaryTab.DASHBOARD
                            }
                            primaryTab == PrimaryTab.TOOLKIT &&
                                toolkitTab == ToolkitTab.UTILITIES &&
                                toolSubScreen != ToolSubScreen.HUB -> {
                                toolSubScreen = ToolSubScreen.HUB
                            }
                            else -> primaryTab = PrimaryTab.DASHBOARD
                        }
                    }

                    val navItems = listOf(
                        NavDestination(PrimaryTab.DASHBOARD, strings.navHome, Icons.Outlined.Home, Icons.Rounded.Home),
                        NavDestination(PrimaryTab.EXPLORER, strings.navFiles, Icons.Outlined.Folder, Icons.Rounded.Folder),
                        NavDestination(PrimaryTab.DEV_STUDIO, strings.ultimate.navDevStudio, Icons.Outlined.Code, Icons.Rounded.Code),
                        NavDestination(PrimaryTab.TOOLKIT, strings.ultimate.navToolkit, Icons.Outlined.Build, Icons.Rounded.Build),
                        NavDestination(PrimaryTab.SETTINGS, strings.navSettings, Icons.Outlined.Settings, Icons.Rounded.Settings)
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
                                            val selected = primaryTab == dest.tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { primaryTab = dest.tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = dest.label
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        dest.label,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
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
                                            val selected = primaryTab == dest.tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { primaryTab = dest.tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = dest.label
                                                    )
                                                },
                                                label = { Text(dest.label, maxLines = 1) }
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (primaryTab) {
                                        PrimaryTab.DASHBOARD -> DashboardScreen(
                                            state = dashboard,
                                            favorites = favorites,
                                            mountedVolumes = explorer.mountedVolumes,
                                            onToggleLanguage = { mainVm.toggleLanguage() },
                                            onRescanMedia = { mainVm.rescanMedia(strings.rescanDone) },
                                            onOpenSearch = {
                                                primaryTab = PrimaryTab.EXPLORER
                                                mainVm.startSearch()
                                            },
                                            onOpenSettings = { primaryTab = PrimaryTab.SETTINGS },
                                            onOpenModule = { navigateToModule(it) },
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
                                                primaryTab = PrimaryTab.EXPLORER
                                            },
                                            onFavoriteClick = { fav ->
                                                if (fav.isSaf && fav.safTreeUri != null) {
                                                    mainVm.openSafRoot(fav.safTreeUri, fav.contentUri ?: fav.path, fav.name)
                                                    primaryTab = PrimaryTab.EXPLORER
                                                } else if (fav.isDirectory) {
                                                    mainVm.openDirectory(fav.path)
                                                    primaryTab = PrimaryTab.EXPLORER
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
                                                    primaryTab = PrimaryTab.EXPLORER
                                                } else {
                                                    mainVm.onItemOpened(file)
                                                }
                                            },
                                            onOpenSafRoot = { treeUri, name ->
                                                mainVm.openSafRoot(treeUri, null, name)
                                                primaryTab = PrimaryTab.EXPLORER
                                            },
                                            onOpenVolumePath = { path ->
                                                mainVm.openDirectory(path)
                                                primaryTab = PrimaryTab.EXPLORER
                                            }
                                        )

                                        PrimaryTab.EXPLORER -> ExplorerScreen(
                                            state = explorer,
                                            permissionStatus = dashboard.permissionStatus,
                                            onRequestMedia = requestMediaAndRefresh,
                                            onRequestAllFiles = openAllFilesSettings,
                                            onChangeFilter = { mainVm.setExplorerFilter(it) },
                                            onNavigateBack = {
                                                val handled = mainVm.navigateUpExplorer()
                                                if (!handled) primaryTab = PrimaryTab.DASHBOARD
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
                                            },
                                            onToggleDualPane = { mainVm.toggleDualPane() },
                                            onOpenDualPaneDir = { mainVm.openDualPaneDirectory(it) },
                                            onTransferToDualPane = { items, isMove ->
                                                mainVm.transferToDualPane(items, isMove, strings.operationSuccess, strings.operationFailed)
                                            },
                                            onCompareFiles = { left, right -> mainVm.compareTwoFiles(left, right) },
                                            onDismissDiff = { mainVm.clearFileDiff() },
                                            onRequestSaf = { safTreeLauncher.launch(null) },
                                            onOpenInApkInspector = { apkItem ->
                                                studioVm.inspectApkDeep(apkItem.path) { ok ->
                                                    if (!ok) mainVm.emitToast(strings.operationFailed)
                                                }
                                                devTab = DevStudioTab.APK_INSPECTOR
                                                primaryTab = PrimaryTab.DEV_STUDIO
                                            },
                                            onOpenInCodeStudio = { textItem ->
                                                studioVm.openStorageFileInStudio(textItem)
                                                devTab = DevStudioTab.SOURCE_STUDIO
                                                primaryTab = PrimaryTab.DEV_STUDIO
                                            },
                                            onOpenInArchiveManager = { zipItem ->
                                                studioVm.inspectArchiveDeep(zipItem.path)
                                                toolkitTab = ToolkitTab.ARCHIVE
                                                primaryTab = PrimaryTab.TOOLKIT
                                            },
                                            onShareViaLanTransfer = { files ->
                                                if (files.isNotEmpty()) {
                                                    pendingTransferFiles = files
                                                    toolkitTab = ToolkitTab.TRANSFER
                                                    primaryTab = PrimaryTab.TOOLKIT
                                                }
                                            }
                                        )

                                        PrimaryTab.DEV_STUDIO -> DevStudioContainerScreen(
                                            activeTab = devTab,
                                            onSelectTab = { devTab = it },
                                            state = devState,
                                            onLoadApps = { studioVm.loadApps(it) },
                                            onUpdateAppSearch = { studioVm.updateAppSearch(it) },
                                            onSelectApp = { studioVm.selectApp(it) },
                                            onLaunchApp = { pkg ->
                                                if (!studioVm.launchApp(pkg)) mainVm.emitToast(strings.operationFailed)
                                            },
                                            onOpenAppSettings = { studioVm.openAppSystemSettings(it) },
                                            onExportAppApk = { appItem ->
                                                studioVm.exportAppApk(appItem) { res ->
                                                    mainVm.emitToast(if (res.isSuccess) strings.operationSuccess else strings.operationFailed)
                                                }
                                            },
                                            onShareAppApk = { appItem ->
                                                if (!studioVm.shareAppApk(appItem)) mainVm.emitToast(strings.operationFailed)
                                            },
                                            onCompareApps = { studioVm.markAppForCompare(it) },
                                            onClearAppComparison = { studioVm.clearAppComparison() },
                                            onInspectApkPath = { path ->
                                                studioVm.inspectApkDeep(path) { ok ->
                                                    if (!ok) mainVm.emitToast(strings.operationFailed)
                                                }
                                            },
                                            onPickApkFromStorage = {
                                                apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                                            },
                                            onUpdateDexSearch = { studioVm.updateDexSearch(it) },
                                            onExportApkContents = { path, appName ->
                                                studioVm.exportApkContents(path, appName) { res ->
                                                    mainVm.emitToast(
                                                        if (res.isSuccess) "${res.getOrDefault(0)} ${strings.operationSuccess}"
                                                        else strings.operationFailed
                                                    )
                                                }
                                            },
                                            onCompareApk = {
                                                devState.apkAnalysis?.let { studioVm.markApkForCompare(it) }
                                            },
                                            onClearApkComparison = { studioVm.clearApkComparison() },
                                            onOpenClassInStudio = { cls, lang -> studioVm.openDexClassInStudio(cls, lang) },
                                            onOpenApkEntryInStudio = { entry -> studioVm.openApkEntryInStudio(entry) },
                                            onOpenManifestInStudio = {
                                                devState.apkAnalysis?.let { studioVm.inspectApkDeep(it.apkPath) }
                                            },
                                            onUpdateCodeSearch = { studioVm.updateCodeSearch(it) },
                                            onUpdateCodeReplace = { studioVm.updateCodeReplace(it) },
                                            onUpdateEditableCode = { studioVm.updateEditableCode(it) },
                                            onApplyFindReplace = { studioVm.applyFindReplaceInCode() },
                                            onSaveEditableCode = {
                                                studioVm.saveEditableCode { ok ->
                                                    mainVm.emitToast(if (ok) strings.operationSuccess else strings.operationFailed)
                                                }
                                            },
                                            onExportCode = {
                                                studioVm.exportCurrentCodeToDownloads { res ->
                                                    mainVm.emitToast(if (res.isSuccess) strings.operationSuccess else strings.operationFailed)
                                                }
                                            },
                                            onToast = { mainVm.emitToast(it) }
                                        )

                                        PrimaryTab.TOOLKIT -> ToolkitContainerScreen(
                                            activeTab = toolkitTab,
                                            onSelectTab = { toolkitTab = it },
                                            toolSubScreen = toolSubScreen,
                                            onSelectToolSubScreen = { toolSubScreen = it },
                                            prefs = prefs,
                                            overview = dashboard.storageOverview,
                                            toolsState = toolsState,
                                            extraState = extraState,
                                            recycleBinItems = recycleBin,
                                            vaultItems = vaultItems,
                                            favorites = favorites,
                                            safRoots = safRoots,
                                            transferSession = transferSession,
                                            transferPeers = transferPeers,
                                            transferHistory = transferHistory,
                                            pendingTransferFiles = pendingTransferFiles,
                                            onAnalyzeStorage = { toolsVm.analyzeStorage() },
                                            onCancelScan = { toolsVm.cancelActiveScan() },
                                            onOpenCategory = { cat ->
                                                mainVm.openCategory(cat)
                                                primaryTab = PrimaryTab.EXPLORER
                                            },
                                            onOpenFolder = { path ->
                                                mainVm.openDirectory(path)
                                                primaryTab = PrimaryTab.EXPLORER
                                            },
                                            onOpenFile = { mainVm.onItemOpened(it) },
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
                                            onUnlockWithBiometric = { toolsVm.unlockWithBiometric() },
                                            onRecoverVaultPin = { code, newPin, cb ->
                                                toolsVm.tryRecoverVaultPin(code, newPin, prefs, cb)
                                            },
                                            onDismissRecoveryBanner = { toolsVm.clearRecoveryBanner() },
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
                                            onOpenFavorite = { fav ->
                                                if (fav.isSaf && fav.safTreeUri != null) {
                                                    mainVm.openSafRoot(fav.safTreeUri, fav.contentUri ?: fav.path, fav.name)
                                                    primaryTab = PrimaryTab.EXPLORER
                                                } else if (fav.isDirectory) {
                                                    mainVm.openDirectory(fav.path)
                                                    primaryTab = PrimaryTab.EXPLORER
                                                }
                                            },
                                            onPickSafFolder = { safTreeLauncher.launch(null) },
                                            onOpenSafRoot = { root ->
                                                mainVm.openSafRoot(root.treeUri, null, root.displayName)
                                                primaryTab = PrimaryTab.EXPLORER
                                            },
                                            onRemoveSafRoot = { mainVm.removeSafRoot(it) },
                                            onPickArchive = {
                                                archivePickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                                            },
                                            onInspectArchive = { p, pwd -> studioVm.inspectArchiveDeep(p, pwd) },
                                            onExtractArchive = { archivePath, pwd ->
                                                val dest = File(
                                                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                                    "FileMaster_Extracted"
                                                ).apply { mkdirs() }.absolutePath
                                                studioVm.extractProtectedArchive(archivePath, dest, pwd) { res ->
                                                    mainVm.emitToast(if (res.isSuccess) strings.zipExtracted else strings.operationFailed)
                                                }
                                            },
                                            onStartLanServer = { files ->
                                                studioVm.startLanServer(prefs.transferPort, prefs.transferRequirePin, files) { err ->
                                                    mainVm.emitToast(err)
                                                }
                                            },
                                            onStopLanServer = { studioVm.stopLanServer() },
                                            onScanPeers = { studioVm.startPeerDiscovery() },
                                            onDownloadFromUrl = { url ->
                                                studioVm.downloadFromPeerUrl(url) { res ->
                                                    mainVm.emitToast(if (res.isSuccess) strings.operationSuccess else strings.operationFailed)
                                                }
                                            },
                                            onClearTransferHistory = { studioVm.clearTransferHistory() },
                                            onRunSecurityAudit = { studioVm.runSecurityAudit(vaultItems.size) },
                                            onToast = { mainVm.emitToast(it) }
                                        )

                                        PrimaryTab.SETTINGS -> SettingsScreen(
                                            prefs = prefs,
                                            permissionStatus = dashboard.permissionStatus,
                                            cacheSizeBytes = toolsState.cacheSizeBytes,
                                            showBackButton = false,
                                            onBack = { primaryTab = PrimaryTab.DASHBOARD },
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
                                            },
                                            onSetBiometricEnabled = { studioVm.setBiometricEnabled(it) },
                                            onSetTransferSettings = { port, reqPin ->
                                                studioVm.setTransferSettings(port, reqPin)
                                                mainVm.emitToast(strings.operationSuccess)
                                            }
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

private suspend fun copyUriToCache(
    context: Context,
    uri: Uri,
    folder: String,
    fallbackName: String
): File? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.cacheDir, folder).apply { mkdirs() }
        var name = fallbackName
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val col = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (col >= 0 && !c.isNull(col)) name = c.getString(col)
            }
        }
        val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val dest = File(dir, safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: return@withContext null
        dest
    }.getOrNull()
}

private data class NavDestination(
    val tab: PrimaryTab,
    val label: String,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector
)
