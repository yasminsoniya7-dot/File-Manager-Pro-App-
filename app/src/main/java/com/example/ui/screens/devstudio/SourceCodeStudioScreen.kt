package com.example.ui.screens.devstudio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CodeDocument
import com.example.domain.model.CodeLanguage
import com.example.domain.model.DexClassSummary
import com.example.i18n.LocalAppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.CodeComment
import com.example.ui.theme.CodeDirective
import com.example.ui.theme.CodeEditorBg
import com.example.ui.theme.CodeGutterBg
import com.example.ui.theme.CodeKeyword
import com.example.ui.theme.CodeNumber
import com.example.ui.theme.CodeString
import com.example.ui.theme.CodeType
import com.example.ui.theme.WarningAmber

@Composable
fun SourceCodeStudioScreen(
    doc: CodeDocument?,
    selectedClass: DexClassSummary?,
    isLoading: Boolean,
    searchQuery: String,
    replaceText: String,
    onSearchChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onEditableContentChange: (String) -> Unit,
    onApplyFindReplace: () -> Unit,
    onSaveFile: () -> Unit,
    onExportCode: () -> Unit,
    onSwitchDexLanguage: (CodeLanguage) -> Unit,
    onToast: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showFindBar by remember { mutableStateOf(false) }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (doc == null) {
        EmptyStateCard(
            icon = Icons.Outlined.Code,
            title = strings.ultimate.modCodeStudio,
            subtitle = strings.ultimate.selectApkPrompt
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Toolbar
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(doc.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(doc.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { showFindBar = !showFindBar }) {
                        Icon(Icons.Outlined.FindReplace, contentDescription = strings.ultimate.findAndReplace)
                    }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(doc.title, doc.content))
                        onToast(strings.copiedToClipboard)
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = strings.copy)
                    }
                    IconButton(onClick = onExportCode) {
                        Icon(Icons.Outlined.Download, contentDescription = strings.ultimate.exportExtracted)
                    }
                    if (doc.isEditable) {
                        IconButton(onClick = onSaveFile) {
                            Icon(Icons.Outlined.Save, contentDescription = strings.save, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                if (selectedClass != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val modes = listOf(
                            CodeLanguage.SMALI to strings.ultimate.smaliView,
                            CodeLanguage.JAVA_RECONSTRUCTED to strings.ultimate.javaReconstructed,
                            CodeLanguage.KOTLIN_RECONSTRUCTED to strings.ultimate.kotlinReconstructed
                        )
                        items(modes.size) { idx ->
                            val (lang, lbl) = modes[idx]
                            FilterChip(
                                selected = doc.language == lang,
                                onClick = { onSwitchDexLanguage(lang) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }

                if (doc.isReconstructedFromDex) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = WarningAmber.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, WarningAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Info, null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.ultimate.pseudoCodeBanner, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                        }
                    }
                }

                AnimatedVisibility(visible = showFindBar) {
                    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchChange,
                                placeholder = { Text(strings.findLabel) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (doc.isEditable) {
                                OutlinedTextField(
                                    value = replaceText,
                                    onValueChange = onReplaceChange,
                                    placeholder = { Text(strings.replaceLabel) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (doc.isEditable) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onApplyFindReplace) { Text(strings.ultimate.findAndReplace) }
                                OutlinedButton(onClick = onSaveFile) { Text(strings.save) }
                            }
                        }
                    }
                }
            }
        }

        // Code Canvas
        if (doc.isEditable) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(CodeEditorBg)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                BasicTextField(
                    value = doc.content,
                    onValueChange = onEditableContentChange,
                    textStyle = TextStyle(
                        color = Color(0xFFE2E8F0),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    ),
                    cursorBrush = SolidColor(CodeType),
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            val lines = remember(doc.content) { doc.content.lines() }
            val hScroll = rememberScrollState()
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(CodeEditorBg),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                itemsIndexed(lines) { index, line ->
                    val highlightedMatch = searchQuery.isNotBlank() && line.contains(searchQuery, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (highlightedMatch) Color(0xFF1E3A5F) else Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .background(CodeGutterBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = CodeComment,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = highlightSyntaxLine(line, doc.language),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScroll)
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private val keywordRegex = Regex("\\b(public|private|protected|class|interface|object|fun|val|var|override|suspend|return|if|else|when|for|while|new|static|final|void|import|package|extends|implements|super|this|true|false|null)\\b")
private val smaliDirectiveRegex = Regex("(\\.class|\\.super|\\.implements|\\.method|\\.end method|\\.field|\\.locals|\\.registers|invoke-[a-z-]+|return[a-z-]*)")
private val stringLiteralRegex = Regex("\"([^\"\\\\]|\\\\.)*\"")
private val numberRegex = Regex("\\b(0x[0-9a-fA-F]+|\\d+)\\b")

private fun highlightSyntaxLine(line: String, lang: CodeLanguage): AnnotatedString {
    return buildAnnotatedString {
        append(line)
        addStyle(SpanStyle(color = Color(0xFFE2E8F0)), 0, line.length)
        val trimmed = line.trimStart()
        if (trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("/*") || trimmed.startsWith("*")) {
            addStyle(SpanStyle(color = CodeComment), 0, line.length)
            return@buildAnnotatedString
        }
        if (lang == CodeLanguage.XML && trimmed.startsWith("<")) {
            addStyle(SpanStyle(color = CodeKeyword), 0, line.length)
        }
        keywordRegex.findAll(line).forEach { m ->
            addStyle(SpanStyle(color = CodeKeyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
        }
        if (lang == CodeLanguage.SMALI) {
            smaliDirectiveRegex.findAll(line).forEach { m ->
                addStyle(SpanStyle(color = CodeDirective, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
            }
        }
        numberRegex.findAll(line).forEach { m ->
            addStyle(SpanStyle(color = CodeNumber), m.range.first, m.range.last + 1)
        }
        stringLiteralRegex.findAll(line).forEach { m ->
            addStyle(SpanStyle(color = CodeString), m.range.first, m.range.last + 1)
        }
    }
}
