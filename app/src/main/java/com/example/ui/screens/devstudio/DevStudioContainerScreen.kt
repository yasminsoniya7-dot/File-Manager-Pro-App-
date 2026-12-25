package com.example.ui.screens.devstudio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.example.domain.model.CodeLanguage
import com.example.domain.model.DevStudioTab
import com.example.domain.model.DexClassSummary
import com.example.domain.model.InstalledAppDetails
import com.example.i18n.LocalAppStrings
import com.example.ui.viewmodel.DevStudioUiState

@Composable
fun DevStudioContainerScreen(
    activeTab: DevStudioTab,
    onSelectTab: (DevStudioTab) -> Unit,
    state: DevStudioUiState,
    onLoadApps: (Boolean) -> Unit,
    onUpdateAppSearch: (String) -> Unit,
    onSelectApp: (InstalledAppDetails?) -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onExportAppApk: (InstalledAppDetails) -> Unit,
    onShareAppApk: (InstalledAppDetails) -> Unit,
    onCompareApps: (InstalledAppDetails) -> Unit,
    onClearAppComparison: () -> Unit,
    onInspectApkPath: (String) -> Unit,
    onPickApkFromStorage: () -> Unit,
    onUpdateDexSearch: (String) -> Unit,
    onExportApkContents: (String, String) -> Unit,
    onCompareApk: () -> Unit,
    onClearApkComparison: () -> Unit,
    onOpenClassInStudio: (DexClassSummary, CodeLanguage) -> Unit,
    onOpenApkEntryInStudio: (String) -> Unit,
    onOpenManifestInStudio: () -> Unit,
    onUpdateCodeSearch: (String) -> Unit,
    onUpdateCodeReplace: (String) -> Unit,
    onUpdateEditableCode: (String) -> Unit,
    onApplyFindReplace: () -> Unit,
    onSaveEditableCode: () -> Unit,
    onExportCode: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tabs = listOf(
        DevStudioTab.APP_MANAGER to strings.ultimate.modAppManager,
        DevStudioTab.APK_INSPECTOR to strings.ultimate.modApkInspector,
        DevStudioTab.SOURCE_STUDIO to strings.ultimate.modCodeStudio
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PrimaryTabRow(
            selectedTabIndex = tabs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEach { (tab, label) ->
                Tab(
                    selected = activeTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("dev_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (activeTab) {
            DevStudioTab.APP_MANAGER -> AppManagerScreen(
                state = state,
                onLoadApps = onLoadApps,
                onSearchChange = onUpdateAppSearch,
                onSelectApp = onSelectApp,
                onLaunchApp = onLaunchApp,
                onOpenSettings = onOpenAppSettings,
                onExportApk = onExportAppApk,
                onShareApk = onShareAppApk,
                onInspectInStudio = { app ->
                    onSelectApp(null)
                    onInspectApkPath(app.apkPath)
                    onSelectTab(DevStudioTab.APK_INSPECTOR)
                },
                onMarkCompare = onCompareApps,
                onClearComparison = onClearAppComparison
            )
            DevStudioTab.APK_INSPECTOR -> ApkInspectorScreen(
                state = state,
                onPickApkFile = onPickApkFromStorage,
                onUpdateDexSearch = onUpdateDexSearch,
                onOpenManifestInStudio = {
                    onOpenManifestInStudio()
                    onSelectTab(DevStudioTab.SOURCE_STUDIO)
                },
                onOpenClassInStudio = { cls, lang ->
                    onOpenClassInStudio(cls, lang)
                    onSelectTab(DevStudioTab.SOURCE_STUDIO)
                },
                onOpenEntryInStudio = { entry ->
                    onOpenApkEntryInStudio(entry)
                    onSelectTab(DevStudioTab.SOURCE_STUDIO)
                },
                onExportApkContents = onExportApkContents,
                onMarkCompareApk = onCompareApk,
                onClearApkComparison = onClearApkComparison
            )
            DevStudioTab.SOURCE_STUDIO -> SourceCodeStudioScreen(
                doc = state.activeCodeDoc,
                selectedClass = state.selectedClass,
                isLoading = state.isLoadingCode,
                searchQuery = state.codeSearchQuery,
                replaceText = state.codeReplaceText,
                onSearchChange = onUpdateCodeSearch,
                onReplaceChange = onUpdateCodeReplace,
                onEditableContentChange = onUpdateEditableCode,
                onApplyFindReplace = onApplyFindReplace,
                onSaveFile = onSaveEditableCode,
                onExportCode = onExportCode,
                onSwitchDexLanguage = { lang ->
                    val cls = state.selectedClass ?: return@SourceCodeStudioScreen
                    onOpenClassInStudio(cls, lang)
                },
                onToast = onToast
            )
        }
    }
}
