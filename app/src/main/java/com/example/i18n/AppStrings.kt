package com.example.i18n

import androidx.compose.runtime.compositionLocalOf
import com.example.domain.model.AppLanguage
import com.example.domain.model.FileCategory

data class CoreStrings(
    val language: AppLanguage,
    val appName: String,
    val appTagline: String,
    val langSwitchLabel: String,
    val navHome: String,
    val navFiles: String,
    val navAnalyzer: String,
    val navTools: String,
    val navSettings: String,
    val internalStorage: String,
    val sdCard: String,
    val total: String,
    val used: String,
    val free: String,
    val storageUsage: String,
    val quickCategories: String,
    val favoriteFolders: String,
    val recentDownloads: String,
    val recentFiles: String,
    val seeAll: String,
    val items: String,
    val noFavoritesYet: String,
    val noRecentFilesYet: String,
    val noDownloadsYet: String,
    val grantStorageTitle: String,
    val grantStorageDesc: String,
    val grantAccessBtn: String,
    val addSdCard: String,
    val connectSafFolder: String,
    val safConnected: String,
    val catInternal: String,
    val catDownloads: String,
    val catDocuments: String,
    val catImages: String,
    val catVideos: String,
    val catAudio: String,
    val catApk: String,
    val catArchives: String,
    val catDcim: String,
    val catBluetooth: String,
    val catSdCard: String
)

data class ExplorerStrings(
    val searchHint: String,
    val emptyFolder: String,
    val emptyFolderHint: String,
    val emptySearch: String,
    val newFolder: String,
    val folderNameHint: String,
    val create: String,
    val cancel: String,
    val ok: String,
    val save: String,
    val close: String,
    val rename: String,
    val batchRename: String,
    val copy: String,
    val cut: String,
    val move: String,
    val pasteHere: String,
    val delete: String,
    val moveToRecycle: String,
    val deletePermanently: String,
    val restore: String,
    val share: String,
    val properties: String,
    val openWith: String,
    val selectAll: String,
    val clearSelection: String,
    val selectedCount: String,
    val favorite: String,
    val unfavorite: String,
    val addNoteTag: String,
    val compressZip: String,
    val extractZip: String,
    val moveToVault: String,
    val viewChecksum: String,
    val sortBy: String,
    val sortName: String,
    val sortSize: String,
    val sortDate: String,
    val sortType: String,
    val ascending: String,
    val descending: String,
    val showHidden: String,
    val hideHidden: String,
    val gridView: String,
    val listView: String,
    val clipboardReady: String,
    val copyShort: String,
    val cutShort: String
)

data class DialogStrings(
    val propName: String,
    val propPath: String,
    val propType: String,
    val propSize: String,
    val propModified: String,
    val propContains: String,
    val propReadable: String,
    val propWritable: String,
    val yes: String,
    val no: String,
    val deleteConfirmTitle: String,
    val deleteConfirmMsg: String,
    val permDeleteConfirmMsg: String,
    val operationSuccess: String,
    val operationFailed: String,
    val working: String,
    val folderCreated: String,
    val renamedSuccess: String,
    val zipCreated: String,
    val zipExtracted: String,
    val movedToTrash: String,
    val restoredSuccess: String,
    val addedToFavorites: String,
    val removedFromFavorites: String,
    val noteSaved: String,
    val tagLabel: String,
    val noteLabel: String,
    val copiedToClipboard: String,
    val archiveNameHint: String,
    val prefixLabel: String,
    val suffixLabel: String,
    val findLabel: String,
    val replaceLabel: String,
    val addNumbering: String,
    val previewLabel: String,
    val applyRename: String
)

data class AnalyzerStrings(
    val storageAnalyzer: String,
    val analyzeNow: String,
    val reScan: String,
    val scanning: String,
    val categoryDistribution: String,
    val largestFiles: String,
    val largestFolders: String,
    val cleanupShortcuts: String,
    val otherFiles: String,
    val freeSpace: String,
    val noDataYet: String,
    val tapToScan: String
)

data class ToolsStrings(
    val toolsTitle: String,
    val recycleBin: String,
    val recycleBinDesc: String,
    val emptyBin: String,
    val duplicateFinder: String,
    val duplicateFinderDesc: String,
    val largeFilesTool: String,
    val largeFilesDesc: String,
    val emptyFoldersTool: String,
    val emptyFoldersDesc: String,
    val privateVault: String,
    val privateVaultDesc: String,
    val favoritesTool: String,
    val favoritesDesc: String,
    val apkViewerTool: String,
    val apkViewerDesc: String,
    val checksumTool: String,
    val checksumDesc: String,
    val safFoldersTool: String,
    val safFoldersDesc: String,
    val cleanEmptyNow: String,
    val duplicatesFound: String,
    val potentialSavings: String,
    val noDuplicates: String,
    val noEmptyFolders: String,
    val noLargeFiles: String,
    val scanDuplicates: String,
    val scanEmptyFolders: String,
    val scanLargeFiles: String,
    val recycleBinEmpty: String,
    val deletedOn: String,
    val setPinTitle: String,
    val enterPinTitle: String,
    val confirmPinTitle: String,
    val pinMismatch: String,
    val wrongPin: String,
    val pinCreated: String,
    val vaultLockedHint: String,
    val vaultEmpty: String,
    val unlockFromVault: String,
    val changePin: String,
    val addFileToVault: String,
    val lockVault: String,
    val minSizeMbLabel: String
)

data class PreviewStrings(
    val apkPackage: String,
    val apkVersion: String,
    val apkMinSdk: String,
    val apkTargetSdk: String,
    val apkPermissions: String,
    val noPermissions: String,
    val pageLabel: String,
    val prevPage: String,
    val nextPage: String,
    val textPreviewEmpty: String,
    val checksumCalculating: String,
    val audioPlaying: String,
    val audioPaused: String,
    val videoError: String,
    val openExternally: String
)

data class SettingsStrings(
    val settingsTitle: String,
    val sectionAppearance: String,
    val sectionBehavior: String,
    val sectionStorage: String,
    val sectionAbout: String,
    val appLanguage: String,
    val bangla: String,
    val english: String,
    val themeTitle: String,
    val themeLight: String,
    val themeDark: String,
    val themeSystem: String,
    val defaultView: String,
    val defaultSort: String,
    val showHiddenFilesSetting: String,
    val storagePermissions: String,
    val allFilesAccess: String,
    val mediaAccess: String,
    val safAccess: String,
    val granted: String,
    val notGranted: String,
    val manage: String,
    val allFilesExplainTitle: String,
    val allFilesExplainBody: String,
    val openSettingsBtn: String,
    val cacheManagement: String,
    val cacheSizeLabel: String,
    val clearCache: String,
    val cacheCleared: String,
    val appVersion: String,
    val developerInfo: String,
    val packageNameLabel: String,
    val safRootsTitle: String,
    val removeSafRoot: String,
    val noSafRoots: String
)

data class OnboardingStrings(
    val onboardingTitle: String,
    val onboardingSubtitle: String,
    val skipForNow: String,
    val continueBtn: String,
    val permStepMedia: String,
    val permStepMediaDesc: String,
    val permStepAllFiles: String,
    val permStepAllFilesDesc: String,
    val permStepSaf: String,
    val permStepSafDesc: String
)

data class UpgradeStrings(
    val rescanMedia: String,
    val rescanDone: String,
    val filterAll: String,
    val filterFolders: String,
    val filterImages: String,
    val filterVideos: String,
    val filterAudio: String,
    val filterDocs: String,
    val filterApk: String,
    val filterArchives: String,
    val permMissingFolderMsg: String,
    val allowMediaBtn: String,
    val allowAllFilesBtn: String,
    val partialAccessNote: String,
    val virtualFoldersBanner: String,
    val zipContents: String,
    val zipEmpty: String,
    val extractAllBtn: String,
    val zipEntriesCount: String,
    val diagPartial: String
)

data class UltimateStrings(
    val modAppManager: String,
    val modApkInspector: String,
    val modCodeStudio: String,
    val modArchiveMgr: String,
    val modFileTransfer: String,
    val modSecurityCenter: String,
    val navDevStudio: String,
    val navToolkit: String,
    val dualPaneMode: String,
    val singlePaneMode: String,
    val compareFiles: String,
    val usbOtgDrives: String,
    val installedApps: String,
    val showSystemApps: String,
    val launchApp: String,
    val exportApk: String,
    val shareApk: String,
    val splitApks: String,
    val compareApps: String,
    val selectApkPrompt: String,
    val manifestXml: String,
    val dexClasses: String,
    val nativeLibs: String,
    val certificates: String,
    val resourcesTab: String,
    val assetsTab: String,
    val debuggableWarn: String,
    val pseudoCodeBanner: String,
    val smaliView: String,
    val javaReconstructed: String,
    val kotlinReconstructed: String,
    val findAndReplace: String,
    val exportExtracted: String,
    val archivePasswordOptional: String,
    val archiveIntegrityOk: String,
    val archiveIntegrityBad: String,
    val rar7zNote: String,
    val startLanShare: String,
    val stopLanShare: String,
    val nearbyDevices: String,
    val scanPeers: String,
    val pairingPinLabel: String,
    val downloadFromUrl: String,
    val transferHistoryTitle: String,
    val offlineTransferNote: String,
    val securityAuditTitle: String,
    val runAuditBtn: String,
    val keystoreEncryptedBadge: String,
    val biometricUnlock: String,
    val recoveryCodeTitle: String,
    val enterRecoveryCode: String,
    val mediaMetadataTitle: String
)

/**
 * Aggregated bilingual UI strings grouped into small immutable data classes
 * to stay well under the JVM 255-parameter constructor limit.
 */
data class AppStrings(
    val core: CoreStrings,
    val explorer: ExplorerStrings,
    val dialogs: DialogStrings,
    val analyzer: AnalyzerStrings,
    val tools: ToolsStrings,
    val preview: PreviewStrings,
    val settings: SettingsStrings,
    val onboarding: OnboardingStrings,
    val upgrades: UpgradeStrings,
    val ultimate: UltimateStrings
) {
    // Core & Navigation
    val language: AppLanguage get() = core.language
    val appName: String get() = core.appName
    val appTagline: String get() = core.appTagline
    val langSwitchLabel: String get() = core.langSwitchLabel
    val navHome: String get() = core.navHome
    val navFiles: String get() = core.navFiles
    val navAnalyzer: String get() = core.navAnalyzer
    val navTools: String get() = core.navTools
    val navSettings: String get() = core.navSettings

    // Dashboard
    val internalStorage: String get() = core.internalStorage
    val sdCard: String get() = core.sdCard
    val total: String get() = core.total
    val used: String get() = core.used
    val free: String get() = core.free
    val storageUsage: String get() = core.storageUsage
    val quickCategories: String get() = core.quickCategories
    val favoriteFolders: String get() = core.favoriteFolders
    val recentDownloads: String get() = core.recentDownloads
    val recentFiles: String get() = core.recentFiles
    val seeAll: String get() = core.seeAll
    val items: String get() = core.items
    val noFavoritesYet: String get() = core.noFavoritesYet
    val noRecentFilesYet: String get() = core.noRecentFilesYet
    val noDownloadsYet: String get() = core.noDownloadsYet
    val grantStorageTitle: String get() = core.grantStorageTitle
    val grantStorageDesc: String get() = core.grantStorageDesc
    val grantAccessBtn: String get() = core.grantAccessBtn
    val addSdCard: String get() = core.addSdCard
    val connectSafFolder: String get() = core.connectSafFolder
    val safConnected: String get() = core.safConnected

    // Categories
    val catInternal: String get() = core.catInternal
    val catDownloads: String get() = core.catDownloads
    val catDocuments: String get() = core.catDocuments
    val catImages: String get() = core.catImages
    val catVideos: String get() = core.catVideos
    val catAudio: String get() = core.catAudio
    val catApk: String get() = core.catApk
    val catArchives: String get() = core.catArchives
    val catDcim: String get() = core.catDcim
    val catBluetooth: String get() = core.catBluetooth
    val catSdCard: String get() = core.catSdCard

    // Explorer
    val searchHint: String get() = explorer.searchHint
    val emptyFolder: String get() = explorer.emptyFolder
    val emptyFolderHint: String get() = explorer.emptyFolderHint
    val emptySearch: String get() = explorer.emptySearch
    val newFolder: String get() = explorer.newFolder
    val folderNameHint: String get() = explorer.folderNameHint
    val create: String get() = explorer.create
    val cancel: String get() = explorer.cancel
    val ok: String get() = explorer.ok
    val save: String get() = explorer.save
    val close: String get() = explorer.close
    val rename: String get() = explorer.rename
    val batchRename: String get() = explorer.batchRename
    val copy: String get() = explorer.copy
    val cut: String get() = explorer.cut
    val move: String get() = explorer.move
    val pasteHere: String get() = explorer.pasteHere
    val delete: String get() = explorer.delete
    val moveToRecycle: String get() = explorer.moveToRecycle
    val deletePermanently: String get() = explorer.deletePermanently
    val restore: String get() = explorer.restore
    val share: String get() = explorer.share
    val properties: String get() = explorer.properties
    val openWith: String get() = explorer.openWith
    val selectAll: String get() = explorer.selectAll
    val clearSelection: String get() = explorer.clearSelection
    val selectedCount: String get() = explorer.selectedCount
    val favorite: String get() = explorer.favorite
    val unfavorite: String get() = explorer.unfavorite
    val addNoteTag: String get() = explorer.addNoteTag
    val compressZip: String get() = explorer.compressZip
    val extractZip: String get() = explorer.extractZip
    val moveToVault: String get() = explorer.moveToVault
    val viewChecksum: String get() = explorer.viewChecksum
    val sortBy: String get() = explorer.sortBy
    val sortName: String get() = explorer.sortName
    val sortSize: String get() = explorer.sortSize
    val sortDate: String get() = explorer.sortDate
    val sortType: String get() = explorer.sortType
    val ascending: String get() = explorer.ascending
    val descending: String get() = explorer.descending
    val showHidden: String get() = explorer.showHidden
    val hideHidden: String get() = explorer.hideHidden
    val gridView: String get() = explorer.gridView
    val listView: String get() = explorer.listView
    val clipboardReady: String get() = explorer.clipboardReady
    val copyShort: String get() = explorer.copyShort
    val cutShort: String get() = explorer.cutShort

    // Properties & Dialogs
    val propName: String get() = dialogs.propName
    val propPath: String get() = dialogs.propPath
    val propType: String get() = dialogs.propType
    val propSize: String get() = dialogs.propSize
    val propModified: String get() = dialogs.propModified
    val propContains: String get() = dialogs.propContains
    val propReadable: String get() = dialogs.propReadable
    val propWritable: String get() = dialogs.propWritable
    val yes: String get() = dialogs.yes
    val no: String get() = dialogs.no
    val deleteConfirmTitle: String get() = dialogs.deleteConfirmTitle
    val deleteConfirmMsg: String get() = dialogs.deleteConfirmMsg
    val permDeleteConfirmMsg: String get() = dialogs.permDeleteConfirmMsg
    val operationSuccess: String get() = dialogs.operationSuccess
    val operationFailed: String get() = dialogs.operationFailed
    val working: String get() = dialogs.working
    val folderCreated: String get() = dialogs.folderCreated
    val renamedSuccess: String get() = dialogs.renamedSuccess
    val zipCreated: String get() = dialogs.zipCreated
    val zipExtracted: String get() = dialogs.zipExtracted
    val movedToTrash: String get() = dialogs.movedToTrash
    val restoredSuccess: String get() = dialogs.restoredSuccess
    val addedToFavorites: String get() = dialogs.addedToFavorites
    val removedFromFavorites: String get() = dialogs.removedFromFavorites
    val noteSaved: String get() = dialogs.noteSaved
    val tagLabel: String get() = dialogs.tagLabel
    val noteLabel: String get() = dialogs.noteLabel
    val copiedToClipboard: String get() = dialogs.copiedToClipboard
    val archiveNameHint: String get() = dialogs.archiveNameHint
    val prefixLabel: String get() = dialogs.prefixLabel
    val suffixLabel: String get() = dialogs.suffixLabel
    val findLabel: String get() = dialogs.findLabel
    val replaceLabel: String get() = dialogs.replaceLabel
    val addNumbering: String get() = dialogs.addNumbering
    val previewLabel: String get() = dialogs.previewLabel
    val applyRename: String get() = dialogs.applyRename

    // Analyzer
    val storageAnalyzer: String get() = analyzer.storageAnalyzer
    val analyzeNow: String get() = analyzer.analyzeNow
    val reScan: String get() = analyzer.reScan
    val scanning: String get() = analyzer.scanning
    val categoryDistribution: String get() = analyzer.categoryDistribution
    val largestFiles: String get() = analyzer.largestFiles
    val largestFolders: String get() = analyzer.largestFolders
    val cleanupShortcuts: String get() = analyzer.cleanupShortcuts
    val otherFiles: String get() = analyzer.otherFiles
    val freeSpace: String get() = analyzer.freeSpace
    val noDataYet: String get() = analyzer.noDataYet
    val tapToScan: String get() = analyzer.tapToScan

    // Tools
    val toolsTitle: String get() = tools.toolsTitle
    val recycleBin: String get() = tools.recycleBin
    val recycleBinDesc: String get() = tools.recycleBinDesc
    val emptyBin: String get() = tools.emptyBin
    val duplicateFinder: String get() = tools.duplicateFinder
    val duplicateFinderDesc: String get() = tools.duplicateFinderDesc
    val largeFilesTool: String get() = tools.largeFilesTool
    val largeFilesDesc: String get() = tools.largeFilesDesc
    val emptyFoldersTool: String get() = tools.emptyFoldersTool
    val emptyFoldersDesc: String get() = tools.emptyFoldersDesc
    val privateVault: String get() = tools.privateVault
    val privateVaultDesc: String get() = tools.privateVaultDesc
    val favoritesTool: String get() = tools.favoritesTool
    val favoritesDesc: String get() = tools.favoritesDesc
    val apkViewerTool: String get() = tools.apkViewerTool
    val apkViewerDesc: String get() = tools.apkViewerDesc
    val checksumTool: String get() = tools.checksumTool
    val checksumDesc: String get() = tools.checksumDesc
    val safFoldersTool: String get() = tools.safFoldersTool
    val safFoldersDesc: String get() = tools.safFoldersDesc
    val cleanEmptyNow: String get() = tools.cleanEmptyNow
    val duplicatesFound: String get() = tools.duplicatesFound
    val potentialSavings: String get() = tools.potentialSavings
    val noDuplicates: String get() = tools.noDuplicates
    val noEmptyFolders: String get() = tools.noEmptyFolders
    val noLargeFiles: String get() = tools.noLargeFiles
    val scanDuplicates: String get() = tools.scanDuplicates
    val scanEmptyFolders: String get() = tools.scanEmptyFolders
    val scanLargeFiles: String get() = tools.scanLargeFiles
    val recycleBinEmpty: String get() = tools.recycleBinEmpty
    val deletedOn: String get() = tools.deletedOn
    val setPinTitle: String get() = tools.setPinTitle
    val enterPinTitle: String get() = tools.enterPinTitle
    val confirmPinTitle: String get() = tools.confirmPinTitle
    val pinMismatch: String get() = tools.pinMismatch
    val wrongPin: String get() = tools.wrongPin
    val pinCreated: String get() = tools.pinCreated
    val vaultLockedHint: String get() = tools.vaultLockedHint
    val vaultEmpty: String get() = tools.vaultEmpty
    val unlockFromVault: String get() = tools.unlockFromVault
    val changePin: String get() = tools.changePin
    val addFileToVault: String get() = tools.addFileToVault
    val lockVault: String get() = tools.lockVault
    val minSizeMbLabel: String get() = tools.minSizeMbLabel

    // Previewers
    val apkPackage: String get() = preview.apkPackage
    val apkVersion: String get() = preview.apkVersion
    val apkMinSdk: String get() = preview.apkMinSdk
    val apkTargetSdk: String get() = preview.apkTargetSdk
    val apkPermissions: String get() = preview.apkPermissions
    val noPermissions: String get() = preview.noPermissions
    val pageLabel: String get() = preview.pageLabel
    val prevPage: String get() = preview.prevPage
    val nextPage: String get() = preview.nextPage
    val textPreviewEmpty: String get() = preview.textPreviewEmpty
    val checksumCalculating: String get() = preview.checksumCalculating
    val audioPlaying: String get() = preview.audioPlaying
    val audioPaused: String get() = preview.audioPaused
    val videoError: String get() = preview.videoError
    val openExternally: String get() = preview.openExternally

    // Settings
    val settingsTitle: String get() = settings.settingsTitle
    val sectionAppearance: String get() = settings.sectionAppearance
    val sectionBehavior: String get() = settings.sectionBehavior
    val sectionStorage: String get() = settings.sectionStorage
    val sectionAbout: String get() = settings.sectionAbout
    val appLanguage: String get() = settings.appLanguage
    val bangla: String get() = settings.bangla
    val english: String get() = settings.english
    val themeTitle: String get() = settings.themeTitle
    val themeLight: String get() = settings.themeLight
    val themeDark: String get() = settings.themeDark
    val themeSystem: String get() = settings.themeSystem
    val defaultView: String get() = settings.defaultView
    val defaultSort: String get() = settings.defaultSort
    val showHiddenFilesSetting: String get() = settings.showHiddenFilesSetting
    val storagePermissions: String get() = settings.storagePermissions
    val allFilesAccess: String get() = settings.allFilesAccess
    val mediaAccess: String get() = settings.mediaAccess
    val safAccess: String get() = settings.safAccess
    val granted: String get() = settings.granted
    val notGranted: String get() = settings.notGranted
    val manage: String get() = settings.manage
    val allFilesExplainTitle: String get() = settings.allFilesExplainTitle
    val allFilesExplainBody: String get() = settings.allFilesExplainBody
    val openSettingsBtn: String get() = settings.openSettingsBtn
    val cacheManagement: String get() = settings.cacheManagement
    val cacheSizeLabel: String get() = settings.cacheSizeLabel
    val clearCache: String get() = settings.clearCache
    val cacheCleared: String get() = settings.cacheCleared
    val appVersion: String get() = settings.appVersion
    val developerInfo: String get() = settings.developerInfo
    val packageNameLabel: String get() = settings.packageNameLabel
    val safRootsTitle: String get() = settings.safRootsTitle
    val removeSafRoot: String get() = settings.removeSafRoot
    val noSafRoots: String get() = settings.noSafRoots

    // Onboarding
    val onboardingTitle: String get() = onboarding.onboardingTitle
    val onboardingSubtitle: String get() = onboarding.onboardingSubtitle
    val skipForNow: String get() = onboarding.skipForNow
    val continueBtn: String get() = onboarding.continueBtn
    val permStepMedia: String get() = onboarding.permStepMedia
    val permStepMediaDesc: String get() = onboarding.permStepMediaDesc
    val permStepAllFiles: String get() = onboarding.permStepAllFiles
    val permStepAllFilesDesc: String get() = onboarding.permStepAllFilesDesc
    val permStepSaf: String get() = onboarding.permStepSaf
    val permStepSafDesc: String get() = onboarding.permStepSafDesc

    // Stage 2-8 Upgrades
    val rescanMedia: String get() = upgrades.rescanMedia
    val rescanDone: String get() = upgrades.rescanDone
    val filterAll: String get() = upgrades.filterAll
    val filterFolders: String get() = upgrades.filterFolders
    val filterImages: String get() = upgrades.filterImages
    val filterVideos: String get() = upgrades.filterVideos
    val filterAudio: String get() = upgrades.filterAudio
    val filterDocs: String get() = upgrades.filterDocs
    val filterApk: String get() = upgrades.filterApk
    val filterArchives: String get() = upgrades.filterArchives
    val permMissingFolderMsg: String get() = upgrades.permMissingFolderMsg
    val allowMediaBtn: String get() = upgrades.allowMediaBtn
    val allowAllFilesBtn: String get() = upgrades.allowAllFilesBtn
    val partialAccessNote: String get() = upgrades.partialAccessNote
    val virtualFoldersBanner: String get() = upgrades.virtualFoldersBanner
    val zipContents: String get() = upgrades.zipContents
    val zipEmpty: String get() = upgrades.zipEmpty
    val extractAllBtn: String get() = upgrades.extractAllBtn
    val zipEntriesCount: String get() = upgrades.zipEntriesCount
    val diagPartial: String get() = upgrades.diagPartial

    fun categoryName(category: FileCategory): String = when (category) {
        FileCategory.INTERNAL -> catInternal
        FileCategory.DOWNLOADS -> catDownloads
        FileCategory.DOCUMENTS -> catDocuments
        FileCategory.IMAGES -> catImages
        FileCategory.VIDEOS -> catVideos
        FileCategory.AUDIO -> catAudio
        FileCategory.APK -> catApk
        FileCategory.ARCHIVES -> catArchives
        FileCategory.DCIM -> catDcim
        FileCategory.BLUETOOTH -> catBluetooth
        FileCategory.SD_CARD -> catSdCard
    }
}

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.BN -> BanglaStrings
    AppLanguage.EN -> EnglishStrings
}

val LocalAppStrings = compositionLocalOf { BanglaStrings }
