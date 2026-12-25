package com.example.domain.model

import android.graphics.Bitmap

data class MountedVolumeInfo(
    val id: String,
    val label: String,
    val path: String?,
    val isRemovable: Boolean,
    val isUsbOtg: Boolean,
    val totalBytes: Long,
    val freeBytes: Long
)

enum class AppModule(val key: String) {
    DASHBOARD("dashboard"),
    EXPLORER("explorer"),
    APP_MANAGER("app_manager"),
    APK_INSPECTOR("apk_inspector"),
    SOURCE_STUDIO("source_studio"),
    STORAGE_ANALYZER("storage_analyzer"),
    ARCHIVE_MANAGER("archive_manager"),
    FILE_TRANSFER("file_transfer"),
    SECURITY_CENTER("security_center"),
    SETTINGS("settings")
}

enum class PrimaryTab {
    DASHBOARD,
    EXPLORER,
    DEV_STUDIO,
    TOOLKIT,
    SETTINGS
}

enum class DevStudioTab {
    APP_MANAGER,
    APK_INSPECTOR,
    SOURCE_STUDIO
}

enum class ToolkitTab {
    ANALYZER,
    ARCHIVE,
    TRANSFER,
    SECURITY,
    UTILITIES
}

data class InstalledAppDetails(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val apkPath: String,
    val apkSizeBytes: Long,
    val firstInstallTimeMillis: Long,
    val lastUpdateTimeMillis: Long,
    val isSystemApp: Boolean,
    val isDebuggable: Boolean,
    val splitNames: List<String>,
    val splitPaths: List<String>,
    val permissions: List<String>,
    val signatureSha256: String,
    val signatureSha1: String,
    val signatureIssuer: String,
    val iconBitmap: Bitmap? = null
)

data class AppComparisonResult(
    val left: InstalledAppDetails,
    val right: InstalledAppDetails,
    val sharedPermissions: List<String>,
    val onlyLeftPermissions: List<String>,
    val onlyRightPermissions: List<String>
)

data class ApkCertInfo(
    val subject: String,
    val issuer: String,
    val serialNumber: String,
    val sha256: String,
    val sha1: String,
    val md5: String,
    val validFrom: String,
    val validUntil: String,
    val signatureSchemeNote: String
)

data class ApkZipResourceEntry(
    val path: String,
    val sizeBytes: Long,
    val compressedSizeBytes: Long,
    val crc: Long,
    val isDirectory: Boolean,
    val section: ApkEntrySection
)

enum class ApkEntrySection {
    MANIFEST,
    DEX,
    RESOURCES,
    ASSETS,
    NATIVE_LIBS,
    META_INF,
    OTHER
}

data class DexMethodSummary(
    val name: String,
    val returnType: String,
    val parameterTypes: List<String>,
    val modifiers: String
)

data class DexClassSummary(
    val dexName: String,
    val descriptor: String,
    val fullName: String,
    val simpleName: String,
    val packageName: String,
    val superClass: String,
    val interfaces: List<String>,
    val methodCount: Int,
    val fieldCount: Int,
    val methods: List<DexMethodSummary>,
    val fields: List<String>
)

data class ApkDeepAnalysis(
    val apkPath: String,
    val fileName: String,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val fileSizeBytes: Long,
    val permissions: List<String>,
    val activities: List<String>,
    val services: List<String>,
    val receivers: List<String>,
    val providers: List<String>,
    val manifestXml: String,
    val dexFiles: List<String>,
    val dexClasses: List<DexClassSummary>,
    val totalDexClassesCount: Int,
    val totalDexMethodsCount: Int,
    val resourceEntries: List<ApkZipResourceEntry>,
    val assetEntries: List<ApkZipResourceEntry>,
    val nativeLibs: List<ApkZipResourceEntry>,
    val nativeAbis: List<String>,
    val certificates: List<ApkCertInfo>,
    val isSplitApkHint: Boolean,
    val isDebuggable: Boolean,
    val iconBitmap: Bitmap? = null
)

data class ApkComparisonResult(
    val left: ApkDeepAnalysis,
    val right: ApkDeepAnalysis,
    val addedPermissions: List<String>,
    val removedPermissions: List<String>,
    val addedClassesCount: Int,
    val removedClassesCount: Int,
    val sizeDeltaBytes: Long
)

enum class CodeLanguage(val label: String) {
    JAVA_RECONSTRUCTED("Reconstructed Java"),
    KOTLIN_RECONSTRUCTED("Reconstructed Kotlin"),
    SMALI("Smali"),
    XML("XML"),
    JSON("JSON"),
    MARKDOWN("Markdown"),
    PLAIN_TEXT("Text")
}

data class CodeDocument(
    val title: String,
    val subtitle: String,
    val content: String,
    val language: CodeLanguage,
    val isEditable: Boolean = false,
    val sourceFilePath: String? = null,
    val isReconstructedFromDex: Boolean = false
)

data class Zip4jArchiveEntry(
    val path: String,
    val fileName: String,
    val sizeBytes: Long,
    val compressedSizeBytes: Long,
    val crc: Long,
    val isDirectory: Boolean,
    val isEncrypted: Boolean
)

data class ArchiveInspectionResult(
    val archivePath: String,
    val archiveName: String,
    val format: String,
    val totalSizeBytes: Long,
    val uncompressedSizeBytes: Long,
    val entryCount: Int,
    val isEncrypted: Boolean,
    val isIntegrityValid: Boolean,
    val entries: List<Zip4jArchiveEntry>
)

data class TransferPeer(
    val serviceName: String,
    val host: String,
    val port: Int,
    val deviceLabel: String
)

data class TransferSessionInfo(
    val isRunning: Boolean = false,
    val serverUrl: String = "",
    val pairingToken: String = "",
    val qrPayload: String = "",
    val sharedFileNames: List<String> = emptyList(),
    val activeConnections: Int = 0,
    val bytesTransferred: Long = 0L,
    val totalBytesToSend: Long = 0L,
    val lastStatus: String = ""
)

data class SecurityWarningItem(
    val id: String,
    val title: String,
    val description: String,
    val severity: SecuritySeverity,
    val targetPackageOrPath: String = ""
)

enum class SecuritySeverity { HIGH, MEDIUM, INFO }

data class SecurityAuditSummary(
    val auditedAppsCount: Int,
    val debuggableAppsCount: Int,
    val highRiskPermissionAppsCount: Int,
    val hiddenFilesCount: Int,
    val vaultEncryptedCount: Int,
    val warnings: List<SecurityWarningItem>
)

data class MediaMetadataInfo(
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val resolution: String? = null,
    val durationMs: Long? = null,
    val bitrateBps: Long? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val cameraMakeModel: String? = null,
    val dateTaken: String? = null,
    val orientation: String? = null,
    val gpsPresent: Boolean = false
)

data class FileDiffLine(
    val leftLineNumber: Int?,
    val rightLineNumber: Int?,
    val leftText: String,
    val rightText: String,
    val isChanged: Boolean
)

data class FileDiffResult(
    val leftName: String,
    val rightName: String,
    val leftSize: Long,
    val rightSize: Long,
    val leftSha256: String,
    val rightSha256: String,
    val identicalBytes: Boolean,
    val diffLines: List<FileDiffLine>,
    val isBinary: Boolean
)
