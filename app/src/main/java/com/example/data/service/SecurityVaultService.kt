package com.example.data.service

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.core.FileUtils
import com.example.data.local.VaultDao
import com.example.data.local.VaultItemEntity
import com.example.domain.model.FileItem
import com.example.domain.model.SecurityAuditSummary
import com.example.domain.model.SecuritySeverity
import com.example.domain.model.SecurityWarningItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM Vault & Device Security Audit Service.
 */
class SecurityVaultService(
    private val context: Context,
    private val vaultDao: VaultDao,
    private val appManagerService: AppManagerService
) {
    private val keyAlias = "filemaster_pro_vault_aes_key"
    private val vaultDir: File by lazy {
        File(context.filesDir, "private_vault").apply { mkdirs() }
    }

    suspend fun lockFileInKeystoreVault(item: FileItem): Result<VaultItemEntity> = withContext(Dispatchers.IO) {
        runCatching {
            require(!item.isDirectory) { "Select a file to encrypt into Vault" }
            val safeFileName = "${UUID.randomUUID()}.fmv"
            val dest = File(vaultDir, safeFileName)
            val digest = MessageDigest.getInstance("SHA-256")
            var plainSize = 0L

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv

            FileOutputStream(dest).use { fos ->
                // Write 1-byte IV length + IV header followed by GCM ciphertext stream
                fos.write(iv.size)
                fos.write(iv)
                CipherOutputStream(fos, cipher).use { cos ->
                    val input = if (item.isSaf) {
                        context.contentResolver.openInputStream(Uri.parse(item.contentUri ?: item.path))
                    } else {
                        FileInputStream(File(item.path))
                    } ?: error("Unable to read source file")
                    input.use { src ->
                        val buf = ByteArray(16 * 1024)
                        var r = src.read(buf)
                        while (r > 0) {
                            digest.update(buf, 0, r)
                            cos.write(buf, 0, r)
                            plainSize += r
                            r = src.read(buf)
                        }
                    }
                }
            }

            // Remove original after encryption succeeds
            if (item.isSaf) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(item.contentUri ?: item.path)) }
            } else {
                File(item.path).delete()
                MediaScannerConnection.scanFile(context, arrayOf(item.path), null, null)
            }

            val entity = VaultItemEntity(
                originalName = item.name,
                originalPath = item.path,
                vaultFileName = safeFileName,
                vaultPath = dest.absolutePath,
                sizeBytes = plainSize,
                mimeType = item.mimeType,
                extension = item.extension,
                isKeystoreEncrypted = true,
                sha256Checksum = digest.digest().joinToString("") { "%02x".format(it) }
            )
            vaultDao.insert(entity)
            entity
        }
    }

    suspend fun unlockFromKeystoreVault(entity: VaultItemEntity): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val encryptedFile = File(entity.vaultPath)
            require(encryptedFile.exists()) { "Encrypted vault file missing" }

            val fallbackDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val originalParent = File(entity.originalPath).parentFile
            val targetDir = if (originalParent != null && originalParent.exists() && originalParent.canWrite()) {
                originalParent
            } else {
                fallbackDir.apply { mkdirs() }
            }
            val dest = FileUtils.uniqueTargetFile(targetDir, entity.originalName)

            FileInputStream(encryptedFile).use { fis ->
                if (entity.isKeystoreEncrypted) {
                    val ivLen = fis.read()
                    require(ivLen in 12..32) { "Corrupt vault encryption header" }
                    val iv = ByteArray(ivLen)
                    val ivRead = fis.read(iv)
                    require(ivRead == ivLen) { "Incomplete IV header" }
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
                    CipherInputStream(fis, cipher).use { cis ->
                        FileOutputStream(dest).use { fos -> cis.copyTo(fos) }
                    }
                } else {
                    FileOutputStream(dest).use { fos -> fis.copyTo(fos) }
                }
            }

            encryptedFile.delete()
            vaultDao.deleteById(entity.id)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
            dest.absolutePath
        }
    }

    suspend fun deleteFromVault(entity: VaultItemEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            File(entity.vaultPath).delete()
            vaultDao.deleteById(entity.id)
        }
    }

    suspend fun runSecurityAudit(vaultCount: Int): SecurityAuditSummary = withContext(Dispatchers.IO) {
        val apps = appManagerService.loadInstalledApps(includeSystem = false)
        val warnings = mutableListOf<SecurityWarningItem>()
        var debuggableCount = 0
        var highRiskCount = 0

        val sensitivePerms = setOf(
            "android.permission.READ_SMS",
            "android.permission.READ_CONTACTS",
            "android.permission.RECORD_AUDIO",
            "android.permission.CAMERA",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.SYSTEM_ALERT_WINDOW"
        )

        for (app in apps) {
            if (app.isDebuggable) {
                debuggableCount++
                warnings.add(
                    SecurityWarningItem(
                        id = "dbg_${app.packageName}",
                        title = "${app.appName} (Debuggable Build)",
                        description = "Package ${app.packageName} has android:debuggable=true enabled.",
                        severity = SecuritySeverity.HIGH,
                        targetPackageOrPath = app.packageName
                    )
                )
            }
            val matchedSensitive = app.permissions.filter { it in sensitivePerms }
            if (matchedSensitive.size >= 3) {
                highRiskCount++
                warnings.add(
                    SecurityWarningItem(
                        id = "perm_${app.packageName}",
                        title = "${app.appName} — ${matchedSensitive.size} Sensitive Permissions",
                        description = matchedSensitive.joinToString(", ") { it.substringAfterLast('.') },
                        severity = SecuritySeverity.MEDIUM,
                        targetPackageOrPath = app.packageName
                    )
                )
            }
        }

        val root = Environment.getExternalStorageDirectory()
        val hiddenCount = runCatching {
            root.listFiles()?.count { it.name.startsWith('.') }.let { it ?: 0 }
        }.getOrDefault(0)

        SecurityAuditSummary(
            auditedAppsCount = apps.size,
            debuggableAppsCount = debuggableCount,
            highRiskPermissionAppsCount = highRiskCount,
            hiddenFilesCount = hiddenCount,
            vaultEncryptedCount = vaultCount,
            warnings = warnings.take(30)
        )
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
