package com.example.ui.screens.toolkit

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.core.FileUtils
import com.example.data.local.UserPreferences
import com.example.data.local.VaultItemEntity
import com.example.domain.model.SecuritySeverity
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.ToolkitExtraUiState
import com.example.ui.viewmodel.ToolsUiState

@Composable
fun SecurityCenterScreen(
    prefs: UserPreferences,
    toolsState: ToolsUiState,
    extraState: ToolkitExtraUiState,
    vaultItems: List<VaultItemEntity>,
    onRunAudit: () -> Unit,
    onSetPin: (String) -> Unit,
    onUnlockPin: (String) -> Boolean,
    onUnlockBiometric: () -> Unit,
    onRecoverPin: (String, String, (Boolean, String?) -> Unit) -> Unit,
    onDismissRecoveryBanner: () -> Unit,
    onLockVault: () -> Unit,
    onRestoreVault: (VaultItemEntity) -> Unit,
    onDeleteVault: (VaultItemEntity) -> Unit,
    onToast: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var showRecoveryDialog by remember { mutableStateOf(false) }

    val canUseBiometric = remember(context) {
        BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometricPrompt() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            onToast(strings.operationFailed)
            return
        }
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlockBiometric()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onToast(errString.toString())
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(strings.privateVault)
            .setSubtitle(strings.ultimate.biometricUnlock)
            .setNegativeButtonText(strings.cancel)
            .build()
        prompt.authenticate(info)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Keystore Vault Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.privateVault, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(strings.ultimate.keystoreEncryptedBadge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        if (toolsState.isVaultUnlocked) {
                            IconButton(onClick = onLockVault) {
                                Icon(Icons.Outlined.Lock, contentDescription = strings.lockVault)
                            }
                        }
                    }

                    toolsState.lastRecoveryCode?.let { code ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Key, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.ultimate.recoveryCodeTitle, style = MaterialTheme.typography.labelSmall)
                                    Text(code, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold))
                                }
                                TextButton(onClick = onDismissRecoveryBanner) { Text(strings.ok) }
                            }
                        }
                    }

                    if (!toolsState.isVaultUnlocked) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text(if (prefs.hasVaultPin) strings.enterPinTitle else strings.setPinTitle) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    if (pinInput.length < 4) {
                                        onToast(strings.vaultLockedHint)
                                    } else if (!prefs.hasVaultPin) {
                                        onSetPin(pinInput)
                                        pinInput = ""
                                    } else {
                                        if (!onUnlockPin(pinInput)) onToast(strings.wrongPin)
                                        pinInput = ""
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (prefs.hasVaultPin) strings.unlockFromVault else strings.setPinTitle)
                            }
                            if (prefs.hasVaultPin && prefs.biometricEnabled && canUseBiometric) {
                                OutlinedButton(onClick = { launchBiometricPrompt() }) {
                                    Icon(Icons.Outlined.Fingerprint, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.ultimate.biometricUnlock)
                                }
                            }
                        }
                        if (prefs.hasVaultPin && prefs.vaultRecoveryHash.isNotBlank()) {
                            TextButton(onClick = { showRecoveryDialog = true }) {
                                Text(strings.ultimate.enterRecoveryCode)
                            }
                        }
                    } else if (vaultItems.isEmpty()) {
                        Text(strings.vaultEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (toolsState.isVaultUnlocked && vaultItems.isNotEmpty()) {
            items(vaultItems, key = { it.id }) { entity ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entity.originalName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${FileUtils.formatSize(entity.sizeBytes)} • ${if (entity.isKeystoreEncrypted) "AES-GCM" else "Vault"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onRestoreVault(entity) }) {
                            Icon(Icons.Outlined.LockOpen, contentDescription = strings.unlockFromVault, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeleteVault(entity) }) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = strings.deletePermanently, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Security Audit Section
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.ultimate.securityAuditTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Button(
                        onClick = onRunAudit,
                        enabled = !extraState.isRunningAudit,
                        modifier = Modifier.fillMaxWidth().testTag("run_security_audit_button")
                    ) {
                        if (extraState.isRunningAudit) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Text(strings.ultimate.runAuditBtn)
                        }
                    }
                    extraState.auditSummary?.let { audit ->
                        Text(
                            "Audited Apps: ${audit.auditedAppsCount} • Debuggable: ${audit.debuggableAppsCount} • High-Risk Perms: ${audit.highRiskPermissionAppsCount} • Hidden Files: ${audit.hiddenFilesCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        audit.warnings.forEach { warn ->
                            val tint = when (warn.severity) {
                                SecuritySeverity.HIGH -> MaterialTheme.colorScheme.error
                                SecuritySeverity.MEDIUM -> WarningAmber
                                SecuritySeverity.INFO -> MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                color = tint.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.WarningAmber, null, tint = tint, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(warn.title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = tint)
                                        Text(warn.description, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRecoveryDialog) {
        var codeInput by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            title = { Text(strings.ultimate.enterRecoveryCode) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = { Text("XXXX-XXXX") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text(strings.setPinTitle) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newPin.length >= 4) {
                        onRecoverPin(codeInput, newPin) { ok, _ ->
                            showRecoveryDialog = false
                            onToast(if (ok) strings.pinCreated else strings.wrongPin)
                        }
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
