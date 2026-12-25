package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import com.example.core.FileUtils
import com.example.data.local.FavoriteEntity
import com.example.data.local.FileMasterDatabase
import com.example.data.local.FileTagEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RecentFileEntity
import com.example.data.local.RecycleBinEntity
import com.example.data.local.SafRootEntity
import com.example.data.local.TransferHistoryEntity
import com.example.data.local.VaultItemEntity
import com.example.data.service.AnalysisReport
import com.example.data.service.ApkDexInspectorEngine
import com.example.data.service.AppManagerService
import com.example.data.service.ArchiveManagerService
import com.example.data.service.FileAnalyzerService
import com.example.data.service.FileDiffService
import com.example.data.service.FileOperationsService
import com.example.data.service.LanTransferService
import com.example.data.service.MediaMetadataService
import com.example.data.service.SecurityVaultService
import com.example.data.storage.PermissionHelper
import com.example.data.storage.StorageAccessService
import com.example.domain.model.ApkComparisonResult
import com.example.domain.model.ApkDeepAnalysis
import com.example.domain.model.ApkInfo
import com.example.domain.model.AppComparisonResult
import com.example.domain.model.ArchiveInspectionResult
import com.example.domain.model.BatchRenameConfig
import com.example.domain.model.BreadcrumbItem
import com.example.domain.model.ChecksumInfo
import com.example.domain.model.CodeLanguage
import com.example.domain.model.DuplicateGroup
import com.example.domain.model.FileCategory
import com.example.domain.model.FileDiffResult
import com.example.domain.model.FileItem
import com.example.domain.model.InstalledAppDetails
import com.example.domain.model.MediaMetadataInfo
import com.example.domain.model.MountedVolumeInfo
import com.example.domain.model.PermissionStatus
import com.example.domain.model.SecurityAuditSummary
import com.example.domain.model.StorageOverview
import com.example.domain.model.TransferPeer
import com.example.domain.model.TransferSessionInfo
import com.example.domain.model.ZipEntryInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

class FileRepository(
    private val context: Context,
    private val database: FileMasterDatabase,
    val preferencesManager: PreferencesManager
) {
    private val storageService = StorageAccessService(context)
    private val operationsService = FileOperationsService(context, database.recycleBinDao(), database.vaultDao())
    private val analyzerService = FileAnalyzerService(context)
    private val apkInspectorEngine = ApkDexInspectorEngine(context)
    private val appManagerService = AppManagerService(context)
    private val archiveManagerService = ArchiveManagerService(context)
    private val lanTransferService = LanTransferService(context, database.transferHistoryDao())
    private val securityVaultService = SecurityVaultService(context, database.vaultDao(), appManagerService)
    private val mediaMetadataService = MediaMetadataService(context)
    private val fileDiffService = FileDiffService(context)

    val favorites: Flow<List<FavoriteEntity>> = database.favoriteDao().observeAll()
    val recentFilesHistory: Flow<List<RecentFileEntity>> = database.recentFileDao().observeRecents()
    val recycleBinItems: Flow<List<RecycleBinEntity>> = database.recycleBinDao().observeAll()
    val fileTags: Flow<List<FileTagEntity>> = database.fileTagDao().observeAll()
    val vaultItems: Flow<List<VaultItemEntity>> = database.vaultDao().observeAll()
    val safRoots: Flow<List<SafRootEntity>> = database.safRootDao().observeAll()
    val transferHistory: Flow<List<TransferHistoryEntity>> = database.transferHistoryDao().observeAll()
    val transferSession: StateFlow<TransferSessionInfo> = lanTransferService.session
    val transferPeers: StateFlow<List<TransferPeer>> = lanTransferService.peers

    fun internalRootPath(): String = storageService.internalRootPath()
    fun downloadsPath(): String =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath

    suspend fun getStorageOverview(): StorageOverview = withContext(Dispatchers.IO) {
        storageService.getStorageOverview(database.safRootDao().getAll())
    }

    suspend fun discoverMountedVolumes(): List<MountedVolumeInfo> = withContext(Dispatchers.IO) {
        storageService.discoverMountedVolumes()
    }

    suspend fun getPermissionStatus(): PermissionStatus = withContext(Dispatchers.IO) {
        PermissionHelper.getStatus(context, database.safRootDao().getAll().size)
    }

    suspend fun addSafRoot(treeUri: Uri) = withContext(Dispatchers.IO) {
        PermissionHelper.takePersistableUri(context, treeUri)
        val name = storageService.getSafRootDisplayName(treeUri)
        val isSd = storageService.isRemovableSafRoot(treeUri)
        database.safRootDao().upsert(
            SafRootEntity(treeUri = treeUri.toString(), displayName = name, isSdCard = isSd)
        )
    }

    suspend fun removeSafRoot(entity: SafRootEntity) = withContext(Dispatchers.IO) {
        runCatching { PermissionHelper.releasePersistableUri(context, Uri.parse(entity.treeUri)) }
        database.safRootDao().deleteByUri(entity.treeUri)
    }

    suspend fun listDirectory(path: String, showHidden: Boolean): Pair<List<FileItem>, Boolean> =
        storageService.listDirectory(path, showHidden)

    suspend fun listSafDirectory(treeUri: String, docUri: String?, showHidden: Boolean): List<FileItem> =
        storageService.listSafDirectory(treeUri, docUri, showHidden)

    suspend fun listCategory(category: FileCategory, showHidden: Boolean): List<FileItem> =
        storageService.listCategory(category, showHidden, database.safRootDao().getAll())

    suspend fun getCategoryCounts(): Map<FileCategory, Int> =
        storageService.getCategoryCounts(database.safRootDao().getAll())

    suspend fun rescanMedia(): Int = storageService.rescanMedia()

    suspend fun queryRecentFiles(limit: Int = 15): List<FileItem> =
        storageService.queryRecentFiles(limit)

    suspend fun searchFiles(query: String, showHidden: Boolean): List<FileItem> =
        storageService.searchFiles(query, showHidden, database.safRootDao().getAll())

    fun buildBreadcrumbs(path: String): List<BreadcrumbItem> = storageService.buildBreadcrumbs(path)

    // File operations
    suspend fun createFolder(parentPath: String, name: String, isSaf: Boolean = false): Result<String> =
        operationsService.createFolder(parentPath, name, isSaf)

    suspend fun renameItem(item: FileItem, newName: String): Result<String> =
        operationsService.renameItem(item, newName)

    suspend fun batchRename(items: List<FileItem>, config: BatchRenameConfig): Result<Int> =
        operationsService.batchRename(items, config)

    suspend fun copyOrMove(items: List<FileItem>, targetDir: String, isMove: Boolean): Result<Int> =
        operationsService.copyOrMoveItems(items, targetDir, isMove)

    suspend fun moveToRecycleBin(items: List<FileItem>): Result<Int> =
        operationsService.moveToRecycleBin(items)

    suspend fun deletePermanently(items: List<FileItem>): Result<Int> =
        operationsService.deletePermanently(items)

    suspend fun restoreFromBin(entity: RecycleBinEntity): Result<String> =
        operationsService.restoreFromRecycleBin(entity)

    suspend fun deleteFromBin(entity: RecycleBinEntity): Result<Unit> =
        operationsService.permanentlyDeleteFromBin(entity)

    suspend fun emptyBin(entities: List<RecycleBinEntity>): Result<Unit> =
        operationsService.emptyRecycleBin(entities)

    suspend fun createZip(items: List<FileItem>, destDir: String, zipName: String): Result<String> =
        operationsService.createZip(items, destDir, zipName)

    suspend fun extractZip(item: FileItem, destDir: String): Result<String> =
        operationsService.extractZip(item, destDir)

    suspend fun listZipEntries(item: FileItem): Result<List<ZipEntryInfo>> =
        operationsService.listZipEntries(item)

    // Zip4j Advanced Archive Manager
    suspend fun inspectArchiveDeep(path: String, password: String? = null): Result<ArchiveInspectionResult> =
        archiveManagerService.inspectArchive(path, password)

    suspend fun createProtectedZip(items: List<FileItem>, destDir: String, name: String, password: String?): Result<String> =
        archiveManagerService.createZipArchive(items, destDir, name, password)

    suspend fun extractProtectedArchive(path: String, destDir: String, password: String?): Result<String> =
        archiveManagerService.extractArchive(path, destDir, password)

    // Hardware Keystore AES-256-GCM Vault & Security Audit
    suspend fun moveToVault(item: FileItem): Result<Unit> =
        securityVaultService.lockFileInKeystoreVault(item).map { Unit }

    suspend fun restoreFromVault(entity: VaultItemEntity): Result<String> =
        securityVaultService.unlockFromKeystoreVault(entity)

    suspend fun deleteFromVault(entity: VaultItemEntity): Result<Unit> =
        securityVaultService.deleteFromVault(entity)

    suspend fun runSecurityAudit(vaultCount: Int): SecurityAuditSummary =
        securityVaultService.runSecurityAudit(vaultCount)

    // App Manager
    suspend fun loadInstalledApps(includeSystem: Boolean): List<InstalledAppDetails> =
        appManagerService.loadInstalledApps(includeSystem)

    fun launchInstalledApp(pkg: String): Boolean = appManagerService.launchApp(pkg)
    fun openAppSettings(pkg: String) = appManagerService.openAppSystemSettings(pkg)
    suspend fun exportAppApk(app: InstalledAppDetails): Result<String> = appManagerService.exportApkToDownloads(app)
    fun shareAppApk(app: InstalledAppDetails): Boolean = appManagerService.shareAppApk(app)
    fun compareApps(left: InstalledAppDetails, right: InstalledAppDetails): AppComparisonResult =
        appManagerService.compareApps(left, right)

    // APK Inspector & Source Code Studio
    suspend fun inspectApkDeep(apkPath: String): Result<ApkDeepAnalysis> =
        apkInspectorEngine.inspectApkDeep(apkPath)

    suspend fun disassembleClassToSmali(apkPath: String, dexName: String, descriptor: String): Result<String> =
        apkInspectorEngine.disassembleClassToSmali(apkPath, dexName, descriptor)

    suspend fun reconstructPseudoCode(apkPath: String, dexName: String, descriptor: String, lang: CodeLanguage): Result<String> =
        apkInspectorEngine.reconstructPseudoCode(apkPath, dexName, descriptor, lang)

    suspend fun readApkEntryText(apkPath: String, entryPath: String): Result<String> =
        apkInspectorEngine.readApkEntryText(apkPath, entryPath)

    suspend fun exportApkContent(apkPath: String, destDir: File): Result<Int> =
        apkInspectorEngine.exportApkContentToDirectory(apkPath, destDir)

    fun compareApks(left: ApkDeepAnalysis, right: ApkDeepAnalysis): ApkComparisonResult =
        apkInspectorEngine.compareApks(left, right)

    // LAN & QR File Transfer
    fun startLanTransferServer(port: Int, requirePin: Boolean, files: List<FileItem>): Result<TransferSessionInfo> =
        lanTransferService.startServer(port, requirePin, files)

    fun stopLanTransferServer() = lanTransferService.stopServer()
    fun startLanDiscovery() = lanTransferService.startDiscovery()
    fun stopLanDiscovery() = lanTransferService.stopDiscovery()
    suspend fun downloadFromLanPeer(url: String): Result<String> = lanTransferService.downloadFromPeerUrl(url)
    fun generateQrBitmap(content: String): Bitmap? = lanTransferService.generateQrBitmap(content)
    suspend fun clearTransferHistory() = withContext(Dispatchers.IO) { database.transferHistoryDao().clearAll() }

    // File Comparison, Text Save & Media Metadata
    suspend fun compareFiles(left: FileItem, right: FileItem): Result<FileDiffResult> =
        fileDiffService.compareFiles(left, right)

    suspend fun saveEditedTextFile(item: FileItem, content: String): Result<Unit> =
        fileDiffService.saveTextContent(item, content)

    suspend fun extractMediaMetadata(item: FileItem): MediaMetadataInfo =
        mediaMetadataService.extractMediaMetadata(item)

    // Favorites, Recents, Tags & Notes
    suspend fun toggleFavorite(item: FileItem): Boolean = withContext(Dispatchers.IO) {
        val exists = database.favoriteDao().isFavorite(item.path)
        if (exists) {
            database.favoriteDao().deleteByPath(item.path)
            false
        } else {
            database.favoriteDao().upsert(
                FavoriteEntity(
                    path = item.path,
                    name = item.name,
                    contentUri = item.contentUri,
                    isDirectory = item.isDirectory,
                    isSaf = item.isSaf,
                    safTreeUri = item.safTreeUri
                )
            )
            true
        }
    }

    suspend fun recordRecent(item: FileItem) = withContext(Dispatchers.IO) {
        if (!item.isDirectory) {
            database.recentFileDao().upsert(
                RecentFileEntity(
                    path = item.path,
                    name = item.name,
                    contentUri = item.contentUri,
                    sizeBytes = item.sizeBytes,
                    mimeType = item.mimeType,
                    extension = item.extension
                )
            )
        }
    }

    suspend fun saveTagAndNote(path: String, label: String, colorHex: Long, note: String) =
        withContext(Dispatchers.IO) {
            if (label.isBlank() && note.isBlank()) {
                database.fileTagDao().deleteByPath(path)
            } else {
                database.fileTagDao().upsert(
                    FileTagEntity(
                        path = path,
                        tagLabel = label.trim(),
                        tagColorHex = colorHex,
                        note = note.trim()
                    )
                )
            }
        }

    // Analyzer & Utilities
    suspend fun analyzeStorage(): AnalysisReport = analyzerService.analyzeStorage()
    suspend fun findLargeFiles(minSizeMb: Int): List<FileItem> =
        analyzerService.findLargeFiles(minSizeMb.toLong() * 1024L * 1024L)
    suspend fun findDuplicates(): List<DuplicateGroup> = analyzerService.findDuplicates()
    suspend fun findEmptyFolders(): List<FileItem> = analyzerService.findEmptyFolders()
    suspend fun inspectApk(item: FileItem): ApkInfo? = analyzerService.inspectApk(item)
    suspend fun calculateChecksums(item: FileItem): ChecksumInfo? = analyzerService.calculateChecksums(item)

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        FileUtils.dirSizeBytes(context.cacheDir) + (context.externalCacheDir?.let { FileUtils.dirSizeBytes(it) } ?: 0L)
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        FileUtils.clearDirContents(context.cacheDir)
        context.externalCacheDir?.let { FileUtils.clearDirContents(it) }
    }
}
