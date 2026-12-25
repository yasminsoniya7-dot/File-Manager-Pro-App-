package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.RecycleBinEntity
import com.example.data.local.UserPreferences
import com.example.data.local.VaultItemEntity
import com.example.data.repository.FileRepository
import com.example.data.service.AnalysisReport
import com.example.domain.model.ApkInfo
import com.example.domain.model.ChecksumInfo
import com.example.domain.model.DuplicateGroup
import com.example.domain.model.FileItem
import com.example.domain.model.MediaMetadataInfo
import com.example.domain.model.ZipEntryInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ToolsUiState(
    val isAnalyzing: Boolean = false,
    val analysisReport: AnalysisReport? = null,
    val isScanningDuplicates: Boolean = false,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val duplicatesScannedOnce: Boolean = false,
    val isScanningLarge: Boolean = false,
    val largeFiles: List<FileItem> = emptyList(),
    val largeMinSizeMb: Int = 10,
    val largeScannedOnce: Boolean = false,
    val isScanningEmpty: Boolean = false,
    val emptyFolders: List<FileItem> = emptyList(),
    val emptyScannedOnce: Boolean = false,
    val isVaultUnlocked: Boolean = false,
    val apkInfo: ApkInfo? = null,
    val isInspectingApk: Boolean = false,
    val checksumInfo: ChecksumInfo? = null,
    val isCalculatingChecksum: Boolean = false,
    val zipEntries: List<ZipEntryInfo> = emptyList(),
    val isReadingZip: Boolean = false,
    val lastRecoveryCode: String? = null,
    val mediaMetadata: MediaMetadataInfo? = null,
    val cacheSizeBytes: Long = 0L
)

class ToolsViewModel(private val repository: FileRepository) : ViewModel() {

    val recycleBinItems: StateFlow<List<RecycleBinEntity>> = repository.recycleBinItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultItems: StateFlow<List<VaultItemEntity>> = repository.vaultItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _state = MutableStateFlow(ToolsUiState())
    val state: StateFlow<ToolsUiState> = _state.asStateFlow()

    private var scanJob: Job? = null

    init {
        refreshCacheSize()
    }

    fun analyzeStorage() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _state.update { it.copy(isAnalyzing = true) }
            val report = runCatching { repository.analyzeStorage() }.getOrNull()
            _state.update { it.copy(isAnalyzing = false, analysisReport = report) }
        }
    }

    fun scanDuplicates() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _state.update { it.copy(isScanningDuplicates = true) }
            val groups = runCatching { repository.findDuplicates() }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    isScanningDuplicates = false,
                    duplicateGroups = groups,
                    duplicatesScannedOnce = true
                )
            }
        }
    }

    fun deleteDuplicateFile(item: FileItem, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.moveToRecycleBin(listOf(item))
            if (res.isSuccess) {
                _state.update { st ->
                    val updated = st.duplicateGroups.mapNotNull { group ->
                        val remaining = group.files.filter { it.path != item.path }
                        if (remaining.size >= 2) group.copy(files = remaining) else null
                    }
                    st.copy(duplicateGroups = updated)
                }
            }
            onDone(res.isSuccess)
        }
    }

    fun scanLargeFiles(minSizeMb: Int = _state.value.largeMinSizeMb) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _state.update { it.copy(isScanningLarge = true, largeMinSizeMb = minSizeMb) }
            val files = runCatching { repository.findLargeFiles(minSizeMb) }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    isScanningLarge = false,
                    largeFiles = files,
                    largeScannedOnce = true
                )
            }
        }
    }

    fun deleteLargeFile(item: FileItem, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.moveToRecycleBin(listOf(item))
            if (res.isSuccess) {
                _state.update { st -> st.copy(largeFiles = st.largeFiles.filter { it.path != item.path }) }
            }
            onDone(res.isSuccess)
        }
    }

    fun scanEmptyFolders() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _state.update { it.copy(isScanningEmpty = true) }
            val empties = runCatching { repository.findEmptyFolders() }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    isScanningEmpty = false,
                    emptyFolders = empties,
                    emptyScannedOnce = true
                )
            }
        }
    }

    fun cleanAllEmptyFolders(onDone: (Int) -> Unit) {
        val list = _state.value.emptyFolders
        viewModelScope.launch {
            val res = repository.deletePermanently(list)
            val deleted = res.getOrDefault(0)
            _state.update { it.copy(emptyFolders = emptyList()) }
            onDone(deleted)
        }
    }

    fun cancelActiveScan() {
        scanJob?.cancel()
        _state.update {
            it.copy(
                isAnalyzing = false,
                isScanningDuplicates = false,
                isScanningLarge = false,
                isScanningEmpty = false
            )
        }
    }

    // Recycle Bin
    fun restoreFromBin(entity: RecycleBinEntity, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.restoreFromBin(entity)
            onDone(res.isSuccess)
        }
    }

    fun deleteFromBin(entity: RecycleBinEntity, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteFromBin(entity)
            onDone(res.isSuccess)
        }
    }

    fun emptyBin(onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.emptyBin(recycleBinItems.value)
            onDone(res.isSuccess)
        }
    }

    // Private Vault
    fun setVaultPin(pin: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val recovery = repository.preferencesManager.setVaultPin(pin)
            _state.update { it.copy(isVaultUnlocked = true, lastRecoveryCode = recovery) }
            onDone(recovery)
        }
    }

    fun tryUnlockVault(pin: String, prefs: UserPreferences): Boolean {
        val ok = repository.preferencesManager.verifyPin(pin, prefs.vaultPinHash, prefs.vaultPinSalt)
        if (ok) _state.update { it.copy(isVaultUnlocked = true) }
        return ok
    }

    fun unlockWithBiometric() {
        _state.update { it.copy(isVaultUnlocked = true) }
    }

    fun tryRecoverVaultPin(recoveryCode: String, newPin: String, prefs: UserPreferences, onDone: (Boolean, String?) -> Unit) {
        val valid = repository.preferencesManager.verifyRecoveryCode(recoveryCode, prefs.vaultRecoveryHash, prefs.vaultPinSalt)
        if (!valid) {
            onDone(false, null)
            return
        }
        setVaultPin(newPin) { nextCode -> onDone(true, nextCode) }
    }

    fun clearRecoveryBanner() {
        _state.update { it.copy(lastRecoveryCode = null) }
    }

    fun loadMediaMetadata(item: FileItem) {
        viewModelScope.launch {
            val meta = repository.extractMediaMetadata(item)
            _state.update { it.copy(mediaMetadata = meta) }
        }
    }

    fun lockVault() {
        _state.update { it.copy(isVaultUnlocked = false) }
    }

    fun restoreFromVault(entity: VaultItemEntity, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.restoreFromVault(entity)
            onDone(res.isSuccess)
        }
    }

    fun deleteFromVault(entity: VaultItemEntity, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteFromVault(entity)
            onDone(res.isSuccess)
        }
    }

    // APK & Checksum
    fun inspectApk(item: FileItem) {
        viewModelScope.launch {
            _state.update { it.copy(isInspectingApk = true, apkInfo = null) }
            val info = repository.inspectApk(item)
            _state.update { it.copy(isInspectingApk = false, apkInfo = info) }
        }
    }

    fun inspectZip(item: FileItem) {
        viewModelScope.launch {
            _state.update { it.copy(isReadingZip = true, zipEntries = emptyList()) }
            val entries = repository.listZipEntries(item).getOrDefault(emptyList())
            _state.update { it.copy(isReadingZip = false, zipEntries = entries) }
        }
    }

    fun calculateChecksums(item: FileItem) {
        viewModelScope.launch {
            _state.update { it.copy(isCalculatingChecksum = true, checksumInfo = null) }
            val info = repository.calculateChecksums(item)
            _state.update { it.copy(isCalculatingChecksum = false, checksumInfo = info) }
        }
    }

    fun clearChecksum() {
        _state.update { it.copy(checksumInfo = null) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = repository.getCacheSizeBytes()
            _state.update { it.copy(cacheSizeBytes = bytes) }
        }
    }

    fun clearCache(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.clearCache()
            val bytes = repository.getCacheSizeBytes()
            _state.update { it.copy(cacheSizeBytes = bytes) }
            onDone()
        }
    }

    class Factory(private val repository: FileRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ToolsViewModel(repository) as T
        }
    }
}
