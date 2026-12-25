package com.example.ui.screens.toolkit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.FavoriteEntity
import com.example.data.local.RecycleBinEntity
import com.example.data.local.SafRootEntity
import com.example.data.local.TransferHistoryEntity
import com.example.data.local.UserPreferences
import com.example.data.local.VaultItemEntity
import com.example.domain.model.FileCategory
import com.example.domain.model.FileItem
import com.example.domain.model.StorageOverview
import com.example.domain.model.ToolkitTab
import com.example.domain.model.TransferPeer
import com.example.domain.model.TransferSessionInfo
import com.example.i18n.LocalAppStrings
import com.example.ui.screens.AnalyzerScreen
import com.example.ui.screens.ToolSubScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.viewmodel.ToolkitExtraUiState
import com.example.ui.viewmodel.ToolsUiState

@Composable
fun ToolkitContainerScreen(
    activeTab: ToolkitTab,
    onSelectTab: (ToolkitTab) -> Unit,
    toolSubScreen: ToolSubScreen,
    onSelectToolSubScreen: (ToolSubScreen) -> Unit,
    prefs: UserPreferences,
    overview: StorageOverview,
    toolsState: ToolsUiState,
    extraState: ToolkitExtraUiState,
    recycleBinItems: List<RecycleBinEntity>,
    vaultItems: List<VaultItemEntity>,
    favorites: List<FavoriteEntity>,
    safRoots: List<SafRootEntity>,
    transferSession: TransferSessionInfo,
    transferPeers: List<TransferPeer>,
    transferHistory: List<TransferHistoryEntity>,
    pendingTransferFiles: List<FileItem>,
    onAnalyzeStorage: () -> Unit,
    onCancelScan: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (FileItem) -> Unit,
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
    onUnlockWithBiometric: () -> Unit,
    onRecoverVaultPin: (String, String, (Boolean, String?) -> Unit) -> Unit,
    onDismissRecoveryBanner: () -> Unit,
    onLockVault: () -> Unit,
    onRestoreVault: (VaultItemEntity) -> Unit,
    onDeleteVault: (VaultItemEntity) -> Unit,
    onOpenFavorite: (FavoriteEntity) -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenSafRoot: (SafRootEntity) -> Unit,
    onRemoveSafRoot: (SafRootEntity) -> Unit,
    onPickArchive: () -> Unit,
    onInspectArchive: (String, String?) -> Unit,
    onExtractArchive: (String, String?) -> Unit,
    onStartLanServer: (List<FileItem>) -> Unit,
    onStopLanServer: () -> Unit,
    onScanPeers: () -> Unit,
    onDownloadFromUrl: (String) -> Unit,
    onClearTransferHistory: () -> Unit,
    onRunSecurityAudit: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tabs = listOf(
        ToolkitTab.ANALYZER to strings.navAnalyzer,
        ToolkitTab.ARCHIVE to strings.ultimate.modArchiveMgr,
        ToolkitTab.TRANSFER to strings.ultimate.modFileTransfer,
        ToolkitTab.SECURITY to strings.ultimate.modSecurityCenter,
        ToolkitTab.UTILITIES to strings.navTools
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabs, key = { it.first.name }) { (tab, label) ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("toolkit_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (activeTab) {
            ToolkitTab.ANALYZER -> AnalyzerScreen(
                overview = overview,
                toolsState = toolsState,
                onAnalyze = onAnalyzeStorage,
                onCancelScan = onCancelScan,
                onOpenCategory = onOpenCategory,
                onOpenFolder = onOpenFolder,
                onOpenFile = onOpenFile,
                onOpenDuplicates = {
                    onSelectToolSubScreen(ToolSubScreen.DUPLICATES)
                    onSelectTab(ToolkitTab.UTILITIES)
                },
                onOpenLargeFiles = {
                    onSelectToolSubScreen(ToolSubScreen.LARGE_FILES)
                    onSelectTab(ToolkitTab.UTILITIES)
                },
                onOpenEmptyFolders = {
                    onSelectToolSubScreen(ToolSubScreen.EMPTY_FOLDERS)
                    onSelectTab(ToolkitTab.UTILITIES)
                },
                onOpenRecycleBin = {
                    onSelectToolSubScreen(ToolSubScreen.RECYCLE_BIN)
                    onSelectTab(ToolkitTab.UTILITIES)
                }
            )
            ToolkitTab.ARCHIVE -> ArchiveManagerScreen(
                state = extraState,
                onPickArchive = onPickArchive,
                onInspectArchive = onInspectArchive,
                onExtractArchive = onExtractArchive
            )
            ToolkitTab.TRANSFER -> FileTransferScreen(
                prefs = prefs,
                session = transferSession,
                peers = transferPeers,
                history = transferHistory,
                extra = extraState,
                pendingFiles = pendingTransferFiles,
                onStartServer = onStartLanServer,
                onStopServer = onStopLanServer,
                onScanPeers = onScanPeers,
                onDownloadUrl = onDownloadFromUrl,
                onClearHistory = onClearTransferHistory
            )
            ToolkitTab.SECURITY -> SecurityCenterScreen(
                prefs = prefs,
                toolsState = toolsState,
                extraState = extraState,
                vaultItems = vaultItems,
                onRunAudit = onRunSecurityAudit,
                onSetPin = onSetVaultPin,
                onUnlockPin = onUnlockVault,
                onUnlockBiometric = onUnlockWithBiometric,
                onRecoverPin = onRecoverVaultPin,
                onDismissRecoveryBanner = onDismissRecoveryBanner,
                onLockVault = onLockVault,
                onRestoreVault = onRestoreVault,
                onDeleteVault = onDeleteVault,
                onToast = onToast
            )
            ToolkitTab.UTILITIES -> ToolsScreen(
                activeSubScreen = toolSubScreen,
                onSelectSubScreen = onSelectToolSubScreen,
                prefs = prefs,
                toolsState = toolsState,
                recycleBinItems = recycleBinItems,
                vaultItems = vaultItems,
                favorites = favorites,
                safRoots = safRoots,
                onScanDuplicates = onScanDuplicates,
                onDeleteDuplicate = onDeleteDuplicate,
                onScanLargeFiles = onScanLargeFiles,
                onDeleteLargeFile = onDeleteLargeFile,
                onScanEmptyFolders = onScanEmptyFolders,
                onCleanEmptyFolders = onCleanEmptyFolders,
                onRestoreBin = onRestoreBin,
                onDeleteBin = onDeleteBin,
                onEmptyBin = onEmptyBin,
                onSetVaultPin = onSetVaultPin,
                onUnlockVault = onUnlockVault,
                onLockVault = onLockVault,
                onRestoreVault = onRestoreVault,
                onDeleteVault = onDeleteVault,
                onOpenCategory = onOpenCategory,
                onOpenFile = onOpenFile,
                onOpenFavorite = onOpenFavorite,
                onPickSafFolder = onPickSafFolder,
                onOpenSafRoot = onOpenSafRoot,
                onRemoveSafRoot = onRemoveSafRoot,
                onToast = onToast
            )
        }
    }
}
