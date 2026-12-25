package com.example.data.service

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.core.FileUtils
import com.example.domain.model.AppComparisonResult
import com.example.domain.model.InstalledAppDetails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

class AppManagerService(private val context: Context) {

    /**
     * Queries visible launchable & installed apps using PackageManager while respecting
     * Android 11+ <queries> package visibility boundaries.
     */
    suspend fun loadInstalledApps(includeSystem: Boolean): List<InstalledAppDetails> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val seenPackages = LinkedHashMap<String, PackageInfo>()

            val mainIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!seenPackages.containsKey(pkg)) {
                    getPackageInfoSafe(pm, pkg)?.let { seenPackages[pkg] = it }
                }
            }

            // Include directly visible installed packages returned by PackageManager
            val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(packageFlags().toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(packageFlags())
            }
            for (pi in installed) {
                seenPackages.putIfAbsent(pi.packageName, pi)
            }

            seenPackages.values.mapNotNull { pi ->
                val appInfo = pi.applicationInfo ?: return@mapNotNull null
                val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (!includeSystem && isSys && pi.packageName != context.packageName) return@mapNotNull null
                toDetails(pm, pi, appInfo, isSys)
            }.sortedBy { it.appName.lowercase() }
        }

    fun launchApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun openAppSystemSettings(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    suspend fun exportApkToDownloads(app: InstalledAppDetails): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(app.apkPath)
            require(src.exists() && src.canRead()) { "Base APK is not readable" }
            val exportDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FileMaster_Exported_APKs"
            ).apply { mkdirs() }
            val safeName = "${app.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}_v${app.versionName}.apk"
            val dest = FileUtils.uniqueTargetFile(exportDir, safeName)
            FileInputStream(src).use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        }
    }

    fun shareAppApk(app: InstalledAppDetails): Boolean = runCatching {
        val src = File(app.apkPath)
        if (!src.exists() || !src.canRead()) return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", src)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, app.appName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun compareApps(left: InstalledAppDetails, right: InstalledAppDetails): AppComparisonResult {
        val leftSet = left.permissions.toSet()
        val rightSet = right.permissions.toSet()
        return AppComparisonResult(
            left = left,
            right = right,
            sharedPermissions = (leftSet intersect rightSet).sorted(),
            onlyLeftPermissions = (leftSet - rightSet).sorted(),
            onlyRightPermissions = (rightSet - leftSet).sorted()
        )
    }

    private fun toDetails(
        pm: PackageManager,
        pi: PackageInfo,
        appInfo: ApplicationInfo,
        isSystem: Boolean
    ): InstalledAppDetails {
        val apkFile = appInfo.sourceDir?.let { File(it) }
        val apkSize = if (apkFile != null && apkFile.exists()) apkFile.length() else 0L
        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        val (sha256, sha1, issuer) = extractSignature(pi)
        return InstalledAppDetails(
            appName = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pi.packageName),
            packageName = pi.packageName,
            versionName = pi.versionName ?: "—",
            versionCode = vCode,
            minSdk = appInfo.minSdkVersion,
            targetSdk = appInfo.targetSdkVersion,
            apkPath = appInfo.sourceDir.orEmpty(),
            apkSizeBytes = apkSize,
            firstInstallTimeMillis = pi.firstInstallTime,
            lastUpdateTimeMillis = pi.lastUpdateTime,
            isSystemApp = isSystem,
            isDebuggable = (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            splitNames = pi.splitNames?.toList().orEmpty(),
            splitPaths = appInfo.splitSourceDirs?.toList().orEmpty(),
            permissions = pi.requestedPermissions?.toList().orEmpty(),
            signatureSha256 = sha256,
            signatureSha1 = sha1,
            signatureIssuer = issuer,
            iconBitmap = runCatching { pm.getApplicationIcon(appInfo).toBitmapSafe() }.getOrNull()
        )
    }

    @Suppress("DEPRECATION")
    private fun packageFlags(): Int =
        PackageManager.GET_PERMISSIONS or
            PackageManager.GET_SIGNING_CERTIFICATES or
            PackageManager.GET_SIGNATURES

    private fun getPackageInfoSafe(pm: PackageManager, pkg: String): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(packageFlags().toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, packageFlags())
        }
    }.getOrNull()

    private fun extractSignature(pi: PackageInfo): Triple<String, String, String> {
        val sig = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pi.signingInfo?.apkContentsSigners?.firstOrNull()
        } else {
            @Suppress("DEPRECATION")
            pi.signatures?.firstOrNull()
        } ?: return Triple("—", "—", "—")

        return runCatching {
            val bytes = sig.toByteArray()
            val cert = CertificateFactory.getInstance("X.509")
                .generateCertificate(ByteArrayInputStream(bytes)) as X509Certificate
            val encoded = cert.encoded
            val sha256 = MessageDigest.getInstance("SHA-256").digest(encoded).joinToString(":") { "%02X".format(it) }
            val sha1 = MessageDigest.getInstance("SHA-1").digest(encoded).joinToString(":") { "%02X".format(it) }
            Triple(sha256, sha1, cert.issuerX500Principal?.name ?: "—")
        }.getOrDefault(Triple("—", "—", "—"))
    }

    private fun Drawable.toBitmapSafe(): Bitmap? = runCatching {
        if (this is BitmapDrawable && bitmap != null) return bitmap
        val bmp = Bitmap.createBitmap(intrinsicWidth.coerceAtLeast(84), intrinsicHeight.coerceAtLeast(84), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    }.getOrNull()
}
