package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FileLanguage
import com.example.data.model.StudioProject
import com.example.ui.components.SyntaxHighlighter
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AstroMonoFamily
import com.example.ui.viewmodel.AstroViewModel

@Composable
fun CodeEditorScreen(
    project: StudioProject,
    viewModel: AstroViewModel,
    onBack: () -> Unit,
    onRunPreview: () -> Unit
) {
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val files by viewModel.activeProjectFiles.collectAsStateWithLifecycle()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var selectedPath by remember { mutableStateOf("") }
    var editorContent by remember { mutableStateOf("") }
    var showNewFileDialog by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    LaunchedEffect(files) {
        if (selectedPath.isBlank() && files.isNotEmpty()) {
            val initial = files.firstOrNull { it.path.equals(project.entryFile, true) } ?: files.first()
            selectedPath = initial.path
            editorContent = initial.content
        }
    }

    val activeLanguage = remember(selectedPath) { FileLanguage.fromPath(selectedPath) }
    val lineCount = remember(editorContent) { editorContent.count { it == '\n' } + 1 }

    val syntaxTransformation = remember(activeLanguage, isDark) {
        VisualTransformation { text ->
            TransformedText(
                SyntaxHighlighter.highlight(text.text, activeLanguage, isDark),
                OffsetMapping.Identity
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.codeEditorTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showNewFileDialog = true },
                    modifier = Modifier.testTag("editor_add_file_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = strings.addFile)
                }
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(editorContent))
                        viewModel.showStatus(strings.copied)
                    }
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = strings.copy)
                }
                IconButton(
                    onClick = onRunPreview,
                    modifier = Modifier.testTag("editor_run_preview_button")
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = strings.openProject)
                }
                IconButton(
                    onClick = {
                        if (selectedPath.isNotBlank()) {
                            viewModel.saveEditedFile(project.id, selectedPath, editorContent, strings.isArabic)
                        }
                    },
                    modifier = Modifier.testTag("editor_save_button")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = strings.saveFile)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // File switcher strip
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    files.forEach { file ->
                        FilterChip(
                            selected = file.path == selectedPath,
                            onClick = {
                                selectedPath = file.path
                                editorContent = file.content
                            },
                            label = {
                                Text(
                                    text = file.path,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = AstroMonoFamily)
                                )
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Code editor body (strictly LTR with line numbers + syntax highlighting)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                if (selectedPath.isBlank()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            if (strings.isArabic) "لا توجد ملفات في هذا المشروع." else "No files in this project.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .verticalScroll(vScroll)
                    ) {
                        // Line number gutter
                        Column(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            for (i in 1..lineCount) {
                                Text(
                                    text = i.toString(),
                                    style = TextStyle(
                                        fontFamily = AstroMonoFamily,
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.width(4.dp))

                        BasicTextField(
                            value = editorContent,
                            onValueChange = { editorContent = it },
                            textStyle = TextStyle(
                                fontFamily = AstroMonoFamily,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            visualTransformation = syntaxTransformation,
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScroll)
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                                .testTag("code_editor_textfield")
                        )
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        var newPath by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text(strings.addFile) },
            text = {
                OutlinedTextField(
                    value = newPath,
                    onValueChange = { newPath = it },
                    placeholder = { Text(strings.fileNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val safe = newPath.trim().removePrefix("/")
                    if (safe.isNotBlank() && !safe.contains("..")) {
                        viewModel.saveEditedFile(project.id, safe, "", strings.isArabic)
                        selectedPath = safe
                        editorContent = ""
                    }
                    showNewFileDialog = false
                }) { Text(strings.saveFile) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
