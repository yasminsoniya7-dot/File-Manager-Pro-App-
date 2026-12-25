package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.FileUtils
import com.example.data.local.TransferHistoryEntity
import com.example.data.repository.FileRepository
import com.example.domain.model.ApkComparisonResult
import com.example.domain.model.ApkDeepAnalysis
import com.example.domain.model.AppComparisonResult
import com.example.domain.model.ArchiveInspectionResult
import com.example.domain.model.CodeDocument
import com.example.domain.model.CodeLanguage
import com.example.domain.model.DexClassSummary
import com.example.domain.model.FileItem
import com.example.domain.model.InstalledAppDetails
import com.example.domain.model.SecurityAuditSummary
import com.example.domain.model.TransferPeer
import com.example.domain.model.TransferSessionInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class DevStudioUiState(
    // App Manager
    val apps: List<InstalledAppDetails> = emptyList(),
    val isLoadingApps: Boolean = false,
    val includeSystemApps: Boolean = false,
    val appSearchQuery: String = "",
    val selectedApp: InstalledAppDetails? = null,
    val compareAppLeft: InstalledAppDetails? = null,
    val appComparison: AppComparisonResult? = null,

    // APK Inspector Studio
    val apkAnalysis: ApkDeepAnalysis? = null,
    val isInspectingApk: Boolean = false,
    val compareApkLeft: ApkDeepAnalysis? = null,
    val apkComparison: ApkComparisonResult? = null,
    val dexSearchQuery: String = "",

    // Source Code Studio
    val activeCodeDoc: CodeDocument? = null,
    val selectedClass: DexClassSummary? = null,
    val isLoadingCode: Boolean = false,
    val codeSearchQuery: String = "",
    val codeReplaceText: String = ""
) {
    val visibleApps: List<InstalledAppDetails>
        get() = if (appSearchQuery.isBlank()) apps else apps.filter {
            it.appName.contains(appSearchQuery, ignoreCase = true) ||
                it.packageName.contains(appSearchQuery, ignoreCase = true)
        }

    val filteredDexClasses: List<DexClassSummary>
        get() {
            val classes = apkAnalysis?.dexClasses.orEmpty()
            return if (dexSearchQuery.isBlank()) classes else classes.filter {
                it.fullName.contains(dexSearchQuery, ignoreCase = true) ||
                    it.packageName.contains(dexSearchQuery, ignoreCase = true)
            }
        }
}

data class ToolkitExtraUiState(
    // Archive Manager (Zip4j)
    val archiveInspection: ArchiveInspectionResult? = null,
    val isInspectingArchive: Boolean = false,
    val isArchiveWorking: Boolean = false,
    val archiveError: String? = null,

    // File Transfer Studio
    val qrBitmap: Bitmap? = null,
    val isTransferBusy: Boolean = false,

    // Security Center
    val auditSummary: SecurityAuditSummary? = null,
    val isRunningAudit: Boolean = false
)

class UltimateStudioViewModel(private val repository: FileRepository) : ViewModel() {

    private val _dev = MutableStateFlow(DevStudioUiState())
    val dev: StateFlow<DevStudioUiState> = _dev.asStateFlow()

    private val _extra = MutableStateFlow(ToolkitExtraUiState())
    val extra: StateFlow<ToolkitExtraUiState> = _extra.asStateFlow()

    val transferSession: StateFlow<TransferSessionInfo> = repository.transferSession
    val transferPeers: StateFlow<List<TransferPeer>> = repository.transferPeers
    val transferHistory: StateFlow<List<TransferHistoryEntity>> = repository.transferHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- App Manager ---
    fun loadApps(includeSystem: Boolean = _dev.value.includeSystemApps) {
        viewModelScope.launch {
            _dev.update { it.copy(isLoadingApps = true, includeSystemApps = includeSystem) }
            val list = runCatching { repository.loadInstalledApps(includeSystem) }.getOrDefault(emptyList())
            _dev.update { it.copy(isLoadingApps = false, apps = list) }
        }
    }

    fun updateAppSearch(query: String) {
        _dev.update { it.copy(appSearchQuery = query) }
    }

    fun selectApp(app: InstalledAppDetails?) {
        _dev.update { it.copy(selectedApp = app) }
    }

    fun launchApp(pkg: String): Boolean = repository.launchInstalledApp(pkg)
    fun openAppSystemSettings(pkg: String) = repository.openAppSettings(pkg)
    fun shareAppApk(app: InstalledAppDetails): Boolean = repository.shareAppApk(app)

    fun exportAppApk(app: InstalledAppDetails, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.exportAppApk(app))
        }
    }

    fun markAppForCompare(app: InstalledAppDetails, onReadyComparison: () -> Unit = {}) {
        val left = _dev.value.compareAppLeft
        if (left == null || left.packageName == app.packageName) {
            _dev.update { it.copy(compareAppLeft = app, appComparison = null) }
        } else {
            val result = repository.compareApps(left, app)
            _dev.update { it.copy(compareAppLeft = null, appComparison = result) }
            onReadyComparison()
        }
    }

    fun clearAppComparison() {
        _dev.update { it.copy(compareAppLeft = null, appComparison = null) }
    }

    // --- APK Inspector Studio ---
    fun inspectApkDeep(apkPath: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _dev.update { it.copy(isInspectingApk = true, apkAnalysis = null) }
            val res = repository.inspectApkDeep(apkPath)
            val analysis = res.getOrNull()
            _dev.update {
                it.copy(
                    isInspectingApk = false,
                    apkAnalysis = analysis,
                    activeCodeDoc = if (analysis != null) {
                        CodeDocument(
                            title = "AndroidManifest.xml",
                            subtitle = analysis.packageName,
                            content = analysis.manifestXml,
                            language = CodeLanguage.XML
                        )
                    } else it.activeCodeDoc
                )
            }
            onDone(analysis != null)
        }
    }

    fun updateDexSearch(query: String) {
        _dev.update { it.copy(dexSearchQuery = query) }
    }

    fun markApkForCompare(analysis: ApkDeepAnalysis) {
        val left = _dev.value.compareApkLeft
        if (left == null || left.apkPath == analysis.apkPath) {
            _dev.update { it.copy(compareApkLeft = analysis, apkComparison = null) }
        } else {
            _dev.update {
                it.copy(
                    compareApkLeft = null,
                    apkComparison = repository.compareApks(left, analysis)
                )
            }
        }
    }

    fun clearApkComparison() {
        _dev.update { it.copy(compareApkLeft = null, apkComparison = null) }
    }

    fun exportApkContents(apkPath: String, appName: String, onResult: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            val outDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FileMaster_APK_Extract/${appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
            )
            onResult(repository.exportApkContent(apkPath, outDir))
        }
    }

    // --- Source Code Studio ---
    fun openDexClassInStudio(cls: DexClassSummary, language: CodeLanguage) {
        val apkPath = _dev.value.apkAnalysis?.apkPath ?: return
        viewModelScope.launch {
            _dev.update { it.copy(isLoadingCode = true, selectedClass = cls) }
            val text = when (language) {
                CodeLanguage.SMALI ->
                    repository.disassembleClassToSmali(apkPath, cls.dexName, cls.descriptor)
                else ->
                    repository.reconstructPseudoCode(apkPath, cls.dexName, cls.descriptor, language)
            }.getOrElse { "// Failed to parse bytecode: ${it.message}" }

            _dev.update {
                it.copy(
                    isLoadingCode = false,
                    activeCodeDoc = CodeDocument(
                        title = cls.simpleName,
                        subtitle = "${cls.dexName} • ${cls.fullName}",
                        content = text,
                        language = language,
                        isReconstructedFromDex = language != CodeLanguage.SMALI
                    )
                )
            }
        }
    }

    fun openApkEntryInStudio(entryPath: String) {
        val apkPath = _dev.value.apkAnalysis?.apkPath ?: return
        viewModelScope.launch {
            _dev.update { it.copy(isLoadingCode = true) }
            val content = repository.readApkEntryText(apkPath, entryPath)
                .getOrElse { "// Unable to read entry: ${it.message}" }
            val lang = when {
                entryPath.endsWith(".xml", true) -> CodeLanguage.XML
                entryPath.endsWith(".json", true) -> CodeLanguage.JSON
                entryPath.endsWith(".md", true) -> CodeLanguage.MARKDOWN
                else -> CodeLanguage.PLAIN_TEXT
            }
            _dev.update {
                it.copy(
                    isLoadingCode = false,
                    activeCodeDoc = CodeDocument(
                        title = entryPath.substringAfterLast('/'),
                        subtitle = entryPath,
                        content = content,
                        language = lang
                    )
                )
            }
        }
    }

    fun openStorageFileInStudio(item: FileItem) {
        viewModelScope.launch {
            _dev.update { it.copy(isLoadingCode = true) }
            val content = runCatching {
                val f = File(item.path)
                if (f.exists() && f.canRead()) {
                    f.inputStream().bufferedReader().use { r -> r.readText().take(256 * 1024) }
                } else ""
            }.getOrDefault("")
            val lang = when (item.extension.lowercase()) {
                "xml" -> CodeLanguage.XML
                "json" -> CodeLanguage.JSON
                "md", "markdown" -> CodeLanguage.MARKDOWN
                "smali" -> CodeLanguage.SMALI
                else -> CodeLanguage.PLAIN_TEXT
            }
            _dev.update {
                it.copy(
                    isLoadingCode = false,
                    activeCodeDoc = CodeDocument(
                        title = item.name,
                        subtitle = item.path,
                        content = content,
                        language = lang,
                        isEditable = true,
                        sourceFilePath = item.path
                    )
                )
            }
        }
    }

    fun updateCodeSearch(query: String) {
        _dev.update { it.copy(codeSearchQuery = query) }
    }

    fun updateCodeReplace(text: String) {
        _dev.update { it.copy(codeReplaceText = text) }
    }

    fun updateEditableCode(newContent: String) {
        _dev.update { st ->
            st.copy(activeCodeDoc = st.activeCodeDoc?.copy(content = newContent))
        }
    }

    fun applyFindReplaceInCode() {
        val doc = _dev.value.activeCodeDoc ?: return
        val q = _dev.value.codeSearchQuery
        if (!doc.isEditable || q.isEmpty()) return
        val replaced = doc.content.replace(q, _dev.value.codeReplaceText, ignoreCase = false)
        _dev.update { it.copy(activeCodeDoc = doc.copy(content = replaced)) }
    }

    fun saveEditableCode(onDone: (Boolean) -> Unit) {
        val doc = _dev.value.activeCodeDoc ?: return onDone(false)
        val path = doc.sourceFilePath ?: return onDone(false)
        viewModelScope.launch {
            val fileItem = FileItem(
                id = path,
                name = doc.title,
                path = path,
                isDirectory = false,
                sizeBytes = doc.content.length.toLong(),
                lastModifiedMillis = System.currentTimeMillis(),
                mimeType = FileUtils.guessMimeType(doc.title),
                extension = doc.title.substringAfterLast('.', "")
            )
            val res = repository.saveEditedTextFile(fileItem, doc.content)
            onDone(res.isSuccess)
        }
    }

    fun exportCurrentCodeToDownloads(onResult: (Result<String>) -> Unit) {
        val doc = _dev.value.activeCodeDoc ?: return
        viewModelScope.launch {
            val res = runCatching {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "FileMaster_Exported_Code"
                ).apply { mkdirs() }
                val ext = when (doc.language) {
                    CodeLanguage.SMALI -> "smali"
                    CodeLanguage.XML -> "xml"
                    CodeLanguage.JSON -> "json"
                    CodeLanguage.MARKDOWN -> "md"
                    CodeLanguage.JAVA_RECONSTRUCTED -> "java"
                    CodeLanguage.KOTLIN_RECONSTRUCTED -> "kt"
                    CodeLanguage.PLAIN_TEXT -> "txt"
                }
                val baseName = doc.title.substringBeforeLast('.')
                val outFile = FileUtils.uniqueTargetFile(dir, "$baseName.$ext")
                outFile.writeText(doc.content, Charsets.UTF_8)
                outFile.absolutePath
            }
            onResult(res)
        }
    }

    // --- Archive Manager (Zip4j) ---
    fun inspectArchiveDeep(path: String, password: String? = null) {
        viewModelScope.launch {
            _extra.update { it.copy(isInspectingArchive = true, archiveError = null) }
            val res = repository.inspectArchiveDeep(path, password)
            _extra.update {
                it.copy(
                    isInspectingArchive = false,
                    archiveInspection = res.getOrNull(),
                    archiveError = res.exceptionOrNull()?.message
                )
            }
        }
    }

    fun createProtectedZip(
        items: List<FileItem>,
        destDir: String,
        zipName: String,
        password: String?,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            _extra.update { it.copy(isArchiveWorking = true) }
            val res = repository.createProtectedZip(items, destDir, zipName, password?.ifBlank { null })
            _extra.update { it.copy(isArchiveWorking = false) }
            onResult(res)
        }
    }

    fun extractProtectedArchive(
        archivePath: String,
        destDir: String,
        password: String?,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            _extra.update { it.copy(isArchiveWorking = true) }
            val res = repository.extractProtectedArchive(archivePath, destDir, password?.ifBlank { null })
            _extra.update { it.copy(isArchiveWorking = false) }
            onResult(res)
        }
    }

    // --- LAN / QR File Transfer ---
    fun startLanServer(port: Int, requirePin: Boolean, files: List<FileItem>, onError: (String) -> Unit) {
        val res = repository.startLanTransferServer(port, requirePin, files)
        res.onSuccess { session ->
            val qr = repository.generateQrBitmap(session.qrPayload)
            _extra.update { it.copy(qrBitmap = qr) }
        }.onFailure { err ->
            onError(err.message ?: "Unable to start LAN server")
        }
    }

    fun stopLanServer() {
        repository.stopLanTransferServer()
        _extra.update { it.copy(qrBitmap = null) }
    }

    fun startPeerDiscovery() = repository.startLanDiscovery()
    fun stopPeerDiscovery() = repository.stopLanDiscovery()

    fun downloadFromPeerUrl(url: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            _extra.update { it.copy(isTransferBusy = true) }
            val res = repository.downloadFromLanPeer(url)
            _extra.update { it.copy(isTransferBusy = false) }
            onResult(res)
        }
    }

    fun clearTransferHistory() {
        viewModelScope.launch { repository.clearTransferHistory() }
    }

    // --- Security Center ---
    fun runSecurityAudit(vaultCount: Int) {
        viewModelScope.launch {
            _extra.update { it.copy(isRunningAudit = true) }
            val summary = repository.runSecurityAudit(vaultCount)
            _extra.update { it.copy(isRunningAudit = false, auditSummary = summary) }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setBiometricEnabled(enabled) }
    }

    fun setTransferSettings(port: Int, requirePin: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setTransferSettings(port, requirePin) }
    }

    override fun onCleared() {
        super.onCleared()
        repository.stopLanTransferServer()
        repository.stopLanDiscovery()
    }

    class Factory(private val repository: FileRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UltimateStudioViewModel(repository) as T
        }
    }
}
