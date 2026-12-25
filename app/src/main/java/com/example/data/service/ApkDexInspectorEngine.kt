package com.example.data.service

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.android.tools.smali.baksmali.Adaptors.ClassDefinition
import com.android.tools.smali.baksmali.BaksmaliOptions
import com.android.tools.smali.baksmali.formatter.BaksmaliWriter
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.example.domain.model.ApkCertInfo
import com.example.domain.model.ApkComparisonResult
import com.example.domain.model.ApkDeepAnalysis
import com.example.domain.model.ApkEntrySection
import com.example.domain.model.ApkZipResourceEntry
import com.example.domain.model.CodeLanguage
import com.example.domain.model.DexClassSummary
import com.example.domain.model.DexMethodSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.StringWriter
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipFile

class ApkDexInspectorEngine(private val context: Context) {

    suspend fun inspectApkDeep(apkPath: String, maxDexClasses: Int = 500): Result<ApkDeepAnalysis> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apkFile = File(apkPath)
                require(apkFile.exists() && apkFile.canRead()) { "APK file not readable" }

                val pm = context.packageManager
                @Suppress("DEPRECATION")
                val flags = PackageManager.GET_PERMISSIONS or
                    PackageManager.GET_ACTIVITIES or
                    PackageManager.GET_SERVICES or
                    PackageManager.GET_RECEIVERS or
                    PackageManager.GET_PROVIDERS or
                    PackageManager.GET_SIGNING_CERTIFICATES or
                    PackageManager.GET_SIGNATURES

                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                }

                val appInfo = pkgInfo?.applicationInfo
                appInfo?.sourceDir = apkFile.absolutePath
                appInfo?.publicSourceDir = apkFile.absolutePath

                val appName = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
                    ?: apkFile.nameWithoutExtension
                val icon = appInfo?.let { runCatching { pm.getApplicationIcon(it) }.getOrNull()?.toBitmapSafe() }
                val vCode = if (pkgInfo != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    (pkgInfo?.versionCode?.toLong() ?: 0L)
                }
                val isDebuggable = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

                val resourceEntries = mutableListOf<ApkZipResourceEntry>()
                val assetEntries = mutableListOf<ApkZipResourceEntry>()
                val nativeLibs = mutableListOf<ApkZipResourceEntry>()
                val dexNames = mutableListOf<String>()
                var manifestXml = "<!-- AndroidManifest.xml not found -->"
                val certs = mutableListOf<ApkCertInfo>()

                ZipFile(apkFile).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        val name = entry.name
                        val section = classifySection(name)
                        val zipItem = ApkZipResourceEntry(
                            path = name,
                            sizeBytes = entry.size.coerceAtLeast(0L),
                            compressedSizeBytes = entry.compressedSize.coerceAtLeast(0L),
                            crc = entry.crc,
                            isDirectory = entry.isDirectory,
                            section = section
                        )
                        when (section) {
                            ApkEntrySection.MANIFEST -> {
                                if (name == "AndroidManifest.xml" && !entry.isDirectory) {
                                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                                    manifestXml = runCatching { BinaryXmlDecoder.decode(bytes) }
                                        .getOrElse { "<!-- Failed to decode manifest: ${it.message} -->" }
                                }
                            }
                            ApkEntrySection.DEX -> if (!entry.isDirectory) dexNames.add(name)
                            ApkEntrySection.RESOURCES -> resourceEntries.add(zipItem)
                            ApkEntrySection.ASSETS -> assetEntries.add(zipItem)
                            ApkEntrySection.NATIVE_LIBS -> if (!entry.isDirectory) nativeLibs.add(zipItem)
                            ApkEntrySection.META_INF -> {
                                if (!entry.isDirectory &&
                                    (name.endsWith(".RSA", true) || name.endsWith(".DSA", true) || name.endsWith(".EC", true))
                                ) {
                                    val sigBytes = zip.getInputStream(entry).use { it.readBytes() }
                                    certs.addAll(parsePkcs7Certificates(sigBytes, "JAR v1 ($name)"))
                                }
                            }
                            ApkEntrySection.OTHER -> Unit
                        }
                    }
                }

                if (certs.isEmpty() && pkgInfo != null) {
                    certs.addAll(extractCertsFromPackageInfo(pkgInfo))
                }

                val nativeAbis = nativeLibs.mapNotNull { entry ->
                    val parts = entry.path.split('/')
                    if (parts.size >= 3 && parts[0] == "lib") parts[1] else null
                }.distinct().sorted()

                val dexSummaries = mutableListOf<DexClassSummary>()
                var totalClasses = 0
                var totalMethods = 0
                runCatching {
                    val container = DexFileFactory.loadDexContainer(apkFile, Opcodes.getDefault())
                    for (dexName in container.dexEntryNames) {
                        val dexEntry = container.getEntry(dexName) ?: continue
                        val dexFile = dexEntry.dexFile
                        for (classDef in dexFile.classes) {
                            totalClasses++
                            val methodsList = classDef.methods.toList()
                            totalMethods += methodsList.size
                            if (dexSummaries.size < maxDexClasses) {
                                dexSummaries.add(classDef.toSummary(dexName))
                            }
                        }
                    }
                }

                val splitHint = (pkgInfo?.splitNames?.isNotEmpty() == true) ||
                    (manifestXml.contains("isSplitRequired=\"true\"") || apkFile.name.startsWith("split_"))

                ApkDeepAnalysis(
                    apkPath = apkFile.absolutePath,
                    fileName = apkFile.name,
                    appName = appName,
                    packageName = pkgInfo?.packageName ?: "unknown.package",
                    versionName = pkgInfo?.versionName ?: "—",
                    versionCode = vCode,
                    minSdk = appInfo?.minSdkVersion ?: 0,
                    targetSdk = appInfo?.targetSdkVersion ?: 0,
                    fileSizeBytes = apkFile.length(),
                    permissions = pkgInfo?.requestedPermissions?.toList().orEmpty(),
                    activities = pkgInfo?.activities?.map { it.name }.orEmpty(),
                    services = pkgInfo?.services?.map { it.name }.orEmpty(),
                    receivers = pkgInfo?.receivers?.map { it.name }.orEmpty(),
                    providers = pkgInfo?.providers?.map { it.name }.orEmpty(),
                    manifestXml = manifestXml,
                    dexFiles = dexNames.sorted(),
                    dexClasses = dexSummaries.sortedBy { it.fullName },
                    totalDexClassesCount = totalClasses,
                    totalDexMethodsCount = totalMethods,
                    resourceEntries = resourceEntries.sortedBy { it.path },
                    assetEntries = assetEntries.sortedBy { it.path },
                    nativeLibs = nativeLibs.sortedBy { it.path },
                    nativeAbis = nativeAbis,
                    certificates = certs,
                    isSplitApkHint = splitHint,
                    isDebuggable = isDebuggable,
                    iconBitmap = icon
                )
            }
        }

    suspend fun disassembleClassToSmali(apkPath: String, dexEntryName: String, descriptor: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apkFile = File(apkPath)
                val container = DexFileFactory.loadDexContainer(apkFile, Opcodes.getDefault())
                val dexFile = container.getEntry(dexEntryName)?.dexFile
                    ?: error("DEX entry not found: $dexEntryName")
                val classDef = dexFile.classes.firstOrNull { it.type == descriptor }
                    ?: error("Class not found: $descriptor")

                val options = BaksmaliOptions()
                val sw = StringWriter()
                val writer = BaksmaliWriter(sw, if (options.implicitReferences) classDef.type else null)
                ClassDefinition(options, classDef).writeTo(writer)
                writer.close()
                sw.toString()
            }
        }

    suspend fun reconstructPseudoCode(
        apkPath: String,
        dexEntryName: String,
        descriptor: String,
        targetLang: CodeLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val apkFile = File(apkPath)
            val container = DexFileFactory.loadDexContainer(apkFile, Opcodes.getDefault())
            val dexFile = container.getEntry(dexEntryName)?.dexFile
                ?: error("DEX entry not found: $dexEntryName")
            val classDef = dexFile.classes.firstOrNull { it.type == descriptor }
                ?: error("Class not found: $descriptor")
            buildReconstructedClassSource(classDef, dexEntryName, targetLang == CodeLanguage.KOTLIN_RECONSTRUCTED)
        }
    }

    suspend fun readApkEntryText(apkPath: String, entryPath: String, maxBytes: Int = 256 * 1024): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                ZipFile(File(apkPath)).use { zip ->
                    val entry = zip.getEntry(entryPath) ?: error("Entry not found: $entryPath")
                    val raw = zip.getInputStream(entry).use { input ->
                        val buffer = ByteArray(maxBytes)
                        val read = input.read(buffer)
                        if (read <= 0) ByteArray(0) else buffer.copyOfRange(0, read)
                    }
                    if (entryPath.endsWith(".xml", true) && raw.size >= 4 &&
                        raw[0] == 0x03.toByte() && raw[1] == 0x00.toByte()
                    ) {
                        BinaryXmlDecoder.decode(raw)
                    } else {
                        val isBinary = raw.take(512).any { b -> b == 0.toByte() }
                        if (isBinary) {
                            buildString {
                                appendLine("/* Binary resource: $entryPath (${entry.size} bytes) */")
                                appendLine(raw.take(256).chunked(16).joinToString("\n") { row ->
                                    row.joinToString(" ") { "%02X".format(it) }
                                })
                            }
                        } else {
                            raw.toString(Charsets.UTF_8)
                        }
                    }
                }
            }
        }

    suspend fun exportApkContentToDirectory(apkPath: String, destDir: File): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = destDir.apply { mkdirs() }.canonicalFile
                var count = 0
                ZipFile(File(apkPath)).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (entry.isDirectory) continue
                        val target = File(base, entry.name).canonicalFile
                        val prefix = base.path.trimEnd(File.separatorChar) + File.separatorChar
                        require(target.path.startsWith(prefix)) { "Unsafe entry path: ${entry.name}" }
                        target.parentFile?.mkdirs()
                        zip.getInputStream(entry).use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                        count++
                    }
                }
                count
            }
        }

    fun compareApks(left: ApkDeepAnalysis, right: ApkDeepAnalysis): ApkComparisonResult {
        val leftPerms = left.permissions.toSet()
        val rightPerms = right.permissions.toSet()
        val leftClasses = left.dexClasses.map { it.fullName }.toSet()
        val rightClasses = right.dexClasses.map { it.fullName }.toSet()
        return ApkComparisonResult(
            left = left,
            right = right,
            addedPermissions = (rightPerms - leftPerms).sorted(),
            removedPermissions = (leftPerms - rightPerms).sorted(),
            addedClassesCount = (rightClasses - leftClasses).size,
            removedClassesCount = (leftClasses - rightClasses).size,
            sizeDeltaBytes = right.fileSizeBytes - left.fileSizeBytes
        )
    }

    private fun buildReconstructedClassSource(
        classDef: ClassDef,
        dexName: String,
        kotlinStyle: Boolean
    ): String {
        val fullName = descriptorToJavaName(classDef.type)
        val pkg = fullName.substringBeforeLast('.', "")
        val simpleName = fullName.substringAfterLast('.')
        val superName = classDef.superclass?.let { descriptorToJavaName(it) } ?: "java.lang.Object"
        val access = AccessFlags.formatAccessFlagsForClass(classDef.accessFlags)

        return buildString {
            appendLine("// RECONSTRUCTED PSEUDO-CODE FROM $dexName (dexlib2 bytecode analysis)")
            appendLine("// Disclaimer: APK files do not contain original source code; structure & signatures")
            appendLine("// are reconstructed from Dalvik bytecode for inspection purposes.")
            appendLine()
            if (pkg.isNotEmpty()) {
                appendLine(if (kotlinStyle) "package $pkg" else "package $pkg;")
                appendLine()
            }
            if (kotlinStyle) {
                val mod = access.replace("public ", "").trim()
                val header = listOfNotNull(mod.takeIf { it.isNotEmpty() }, "class", simpleName).joinToString(" ")
                val parents = buildList {
                    if (superName != "java.lang.Object") add("${superName.substringAfterLast('.')}()")
                    addAll(classDef.interfaces.map { descriptorToJavaName(it).substringAfterLast('.') })
                }
                append(header)
                if (parents.isNotEmpty()) append(" : ${parents.joinToString(", ")}")
                appendLine(" {")
            } else {
                append("$access class $simpleName")
                if (superName != "java.lang.Object") append(" extends ${superName.substringAfterLast('.')}")
                if (classDef.interfaces.isNotEmpty()) {
                    append(" implements ${classDef.interfaces.joinToString(", ") { descriptorToJavaName(it).substringAfterLast('.') }}")
                }
                appendLine(" {")
            }

            if (classDef.fields.any()) {
                appendLine()
                for (field in classDef.fields) {
                    val fMod = AccessFlags.formatAccessFlagsForField(field.accessFlags)
                    val fType = descriptorToJavaName(field.type).substringAfterLast('.')
                    if (kotlinStyle) {
                        val mut = if ((field.accessFlags and AccessFlags.FINAL.value) != 0) "val" else "var"
                        appendLine("    $mut ${field.name}: $fType")
                    } else {
                        appendLine("    $fMod $fType ${field.name};".trimStart())
                    }
                }
            }

            for (method in classDef.methods) {
                appendLine()
                val mMod = AccessFlags.formatAccessFlagsForMethod(method.accessFlags)
                val ret = descriptorToJavaName(method.returnType).substringAfterLast('.')
                val params = method.parameters.mapIndexed { idx, p ->
                    val pType = descriptorToJavaName(p.type).substringAfterLast('.')
                    val pName = p.name ?: "arg$idx"
                    if (kotlinStyle) "$pName: $pType" else "$pType $pName"
                }.joinToString(", ")

                if (kotlinStyle) {
                    val retSuffix = if (ret == "void" || method.name == "<init>") "" else ": $ret"
                    val cleanMod = mMod.replace("public ", "").trim()
                    val fnName = if (method.name == "<init>") "constructor" else "fun ${method.name}"
                    appendLine("    $cleanMod $fnName($params)$retSuffix {".trimStart())
                } else {
                    val header = if (method.name == "<init>") simpleName else "$ret ${method.name}"
                    appendLine("    $mMod $header($params) {".trimStart())
                }

                val impl = method.implementation
                if (impl == null) {
                    appendLine("        // abstract or native method (no Dalvik body)")
                } else {
                    val instrs = impl.instructions.toList()
                    appendLine("        // Registers: ${impl.registerCount}, Instructions: ${instrs.size}")
                    instrs.take(18).forEachIndexed { idx, instr ->
                        appendLine("        /* %02d */ %s".format(idx, instr.opcode.name.lowercase()))
                    }
                    if (instrs.size > 18) {
                        appendLine("        // ... +${instrs.size - 18} more Dalvik instructions (switch to Smali tab for full view)")
                    }
                }
                appendLine("    }")
            }
            appendLine("}")
        }
    }

    private fun ClassDef.toSummary(dexName: String): DexClassSummary {
        val full = descriptorToJavaName(type)
        val pkg = full.substringBeforeLast('.', "")
        val simple = full.substringAfterLast('.')
        val methodList = methods.map { m ->
            DexMethodSummary(
                name = m.name,
                returnType = descriptorToJavaName(m.returnType).substringAfterLast('.'),
                parameterTypes = m.parameterTypes.map { descriptorToJavaName(it.toString()).substringAfterLast('.') },
                modifiers = AccessFlags.formatAccessFlagsForMethod(m.accessFlags)
            )
        }
        val fieldList = fields.map { f ->
            "${AccessFlags.formatAccessFlagsForField(f.accessFlags)} ${descriptorToJavaName(f.type).substringAfterLast('.')} ${f.name}".trim()
        }
        return DexClassSummary(
            dexName = dexName,
            descriptor = type,
            fullName = full,
            simpleName = simple,
            packageName = pkg,
            superClass = superclass?.let { descriptorToJavaName(it) } ?: "java.lang.Object",
            interfaces = interfaces.map { descriptorToJavaName(it) },
            methodCount = methodList.size,
            fieldCount = fieldList.size,
            methods = methodList,
            fields = fieldList
        )
    }

    private fun classifySection(name: String): ApkEntrySection = when {
        name == "AndroidManifest.xml" -> ApkEntrySection.MANIFEST
        name.endsWith(".dex", true) -> ApkEntrySection.DEX
        name.startsWith("res/") || name == "resources.arsc" -> ApkEntrySection.RESOURCES
        name.startsWith("assets/") -> ApkEntrySection.ASSETS
        name.startsWith("lib/") -> ApkEntrySection.NATIVE_LIBS
        name.startsWith("META-INF/") -> ApkEntrySection.META_INF
        else -> ApkEntrySection.OTHER
    }

    private fun extractCertsFromPackageInfo(pkgInfo: PackageInfo): List<ApkCertInfo> {
        val rawSigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        } ?: return emptyList()
        return rawSigs.mapNotNull { sig -> parseX509Bytes(sig.toByteArray(), "APK Signature") }
    }

    private fun parsePkcs7Certificates(bytes: ByteArray, note: String): List<ApkCertInfo> {
        return runCatching {
            val factory = CertificateFactory.getInstance("X.509")
            factory.generateCertificates(ByteArrayInputStream(bytes))
                .filterIsInstance<X509Certificate>()
                .map { it.toCertInfo(note) }
        }.getOrDefault(emptyList())
    }

    private fun parseX509Bytes(bytes: ByteArray, note: String): ApkCertInfo? = runCatching {
        val factory = CertificateFactory.getInstance("X.509")
        val cert = factory.generateCertificate(ByteArrayInputStream(bytes)) as X509Certificate
        cert.toCertInfo(note)
    }.getOrNull()

    private fun X509Certificate.toCertInfo(note: String): ApkCertInfo {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val encodedBytes = encoded
        return ApkCertInfo(
            subject = subjectX500Principal?.name ?: "—",
            issuer = issuerX500Principal?.name ?: "—",
            serialNumber = serialNumber.toString(16).uppercase(Locale.ROOT),
            sha256 = digestHex(encodedBytes, "SHA-256"),
            sha1 = digestHex(encodedBytes, "SHA-1"),
            md5 = digestHex(encodedBytes, "MD5"),
            validFrom = fmt.format(notBefore ?: Date(0)),
            validUntil = fmt.format(notAfter ?: Date(0)),
            signatureSchemeNote = note
        )
    }

    private fun digestHex(data: ByteArray, algo: String): String =
        MessageDigest.getInstance(algo).digest(data).joinToString(":") { "%02X".format(it) }

    private fun descriptorToJavaName(desc: String): String {
        if (desc.isEmpty()) return desc
        return when (desc[0]) {
            'V' -> "void"
            'Z' -> "boolean"
            'B' -> "byte"
            'S' -> "short"
            'C' -> "char"
            'I' -> "int"
            'J' -> "long"
            'F' -> "float"
            'D' -> "double"
            '[' -> descriptorToJavaName(desc.substring(1)) + "[]"
            'L' -> desc.removePrefix("L").removeSuffix(";").replace('/', '.')
            else -> desc
        }
    }

    private fun Drawable.toBitmapSafe(): Bitmap? = runCatching {
        if (this is BitmapDrawable && bitmap != null) return bitmap
        val bmp = Bitmap.createBitmap(intrinsicWidth.coerceAtLeast(96), intrinsicHeight.coerceAtLeast(96), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    }.getOrNull()
}
