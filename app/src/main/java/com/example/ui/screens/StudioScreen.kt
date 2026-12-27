package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AiProviderMode
import com.example.data.model.ConversationMode
import com.example.data.model.MessageRole
import com.example.data.model.StageStatus
import com.example.data.model.StudioProject
import com.example.data.model.StudioStage
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.Color
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MarkdownText
import com.example.ui.components.liquidGlass
import com.example.ui.components.pressBounce
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.viewmodel.AstroViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    viewModel: AstroViewModel,
    onOpenPreview: (StudioProject) -> Unit,
    onOpenCodeEditor: (StudioProject) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProjectId by viewModel.activeProjectId.collectAsStateWithLifecycle()
    val studioMessages by viewModel.activeStudioMessages.collectAsStateWithLifecycle()
    val studioConversations by viewModel.studioConversations.collectAsStateWithLifecycle()
    val activeStudioConvId by viewModel.activeStudioConversationId.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isStudioGenerating.collectAsStateWithLifecycle()
    val stages by viewModel.studioStages.collectAsStateWithLifecycle()
    val validationNotes by viewModel.lastValidationNotes.collectAsStateWithLifecycle()
    val versions by viewModel.activeProjectVersions.collectAsStateWithLifecycle()
    val files by viewModel.activeProjectFiles.collectAsStateWithLifecycle()
    val providerMode by viewModel.providerMode.collectAsStateWithLifecycle()
    val isLocalFallback = providerMode == AiProviderMode.LOCAL_FALLBACK

    val activeProject = remember(projects, activeProjectId) {
        projects.firstOrNull { it.id == activeProjectId }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Builder, 1 = Projects
    var promptText by remember { mutableStateOf("") }

    var renameTarget by remember { mutableStateOf<StudioProject?>(null) }
    var infoTarget by remember { mutableStateOf<StudioProject?>(null) }
    var exportTarget by remember { mutableStateOf<StudioProject?>(null) }
    var versionsTarget by remember { mutableStateOf<StudioProject?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text(strings.builderTab) },
                modifier = Modifier.testTag("studio_builder_tab")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text("${strings.projectsTab} (${projects.size})") },
                modifier = Modifier.testTag("studio_projects_tab")
            )
        }

        if (selectedTab == 0) {
            // Builder Workspace
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (activeProject != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${activeProject.name} · v${activeProject.currentVersion}",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    TextButton(onClick = { showHistorySheet = true }) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.historyTitle)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeProject != null) {
                        IconButton(onClick = { showHistorySheet = true }) {
                            Icon(Icons.Outlined.History, contentDescription = strings.historyTitle)
                        }
                        IconButton(onClick = { onOpenPreview(activeProject) }) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = strings.openProject)
                        }
                        IconButton(onClick = { onOpenCodeEditor(activeProject) }) {
                            Icon(Icons.Outlined.Code, contentDescription = strings.viewCode)
                        }
                    }
                    IconButton(
                        onClick = { viewModel.startNewStudioProject() },
                        modifier = Modifier.testTag("studio_new_project_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = strings.newProject)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            val builderListState = rememberLazyListState()
            val studioImeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
            LaunchedEffect(studioMessages.size, stages.size, studioImeBottom > 0) {
                val count = studioMessages.size + (if (stages.isNotEmpty()) 1 else 0) + (if (activeProject != null && !isGenerating) 1 else 0)
                if (count > 0) builderListState.animateScrollToItem(count - 1)
            }

            LazyColumn(
                state = builderListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (studioMessages.isEmpty() && stages.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val previewPainter = if (LocalInspectionMode.current) {
                                painterResource(R.drawable.img_studio_empty)
                            } else null
                            AsyncImage(
                                model = R.drawable.img_studio_empty,
                                contentDescription = "HTML Studio blueprint",
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            )
                            Text(
                                strings.studioEmptyTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                strings.studioEmptySubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            strings.studioSuggestions.forEach { suggestion ->
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(22.dp),
                                    onClick = { promptText = suggestion }
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                items(studioMessages, key = { it.id }) { msg ->
                    val isUser = msg.messageRole == MessageRole.USER
                    val isErr = msg.messageRole == MessageRole.ERROR
                    val msgShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                when {
                                    isUser -> Modifier.liquidGlass(
                                        shape = msgShape,
                                        elevated = true,
                                        tintOverride = MaterialTheme.colorScheme.primary
                                    )
                                    isErr -> Modifier
                                        .clip(msgShape)
                                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f), msgShape)
                                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), msgShape)
                                    else -> Modifier.liquidGlass(shape = msgShape, elevated = false)
                                }
                            )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            if (isUser) {
                                Text(msg.text, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                MarkdownText(
                                    markdown = msg.text,
                                    textColor = if (isErr) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (stages.isNotEmpty()) {
                    item(key = "stages_card") {
                        StudioStagesCard(
                            stages = stages,
                            labels = strings.studioStages,
                            validationNotes = validationNotes
                        )
                    }
                }

                if (activeProject != null && !isGenerating) {
                    item(key = "quick_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenPreview(activeProject) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("studio_open_preview_button")
                            ) {
                                Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.openProject)
                            }
                            OutlinedButton(
                                onClick = { onOpenCodeEditor(activeProject) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("studio_open_code_button")
                            ) {
                                Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.viewCode)
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .liquidGlass(shape = RoundedCornerShape(26.dp), elevated = true)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLocalFallback) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.WifiOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = strings.localFallbackNotice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = {
                        Text(
                            if (activeProject != null) strings.studioModifyHint
                            else strings.studioInputHint
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_prompt_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val genInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            val req = promptText
                            promptText = ""
                            viewModel.submitStudioPrompt(req, strings.isArabic)
                        },
                        enabled = promptText.isNotBlank() && !isGenerating && !isLocalFallback,
                        interactionSource = genInteraction,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .pressBounce(genInteraction, 0.95f)
                            .testTag("studio_generate_button")
                    ) {
                        Text(
                            if (activeProject != null) strings.applyChangesBtn
                            else strings.createProjectBtn
                        )
                    }
                    if (isGenerating) {
                        val stopInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = { viewModel.stopStudioGeneration() },
                            interactionSource = stopInteraction,
                            shape = CircleShape,
                            modifier = Modifier
                                .height(50.dp)
                                .pressBounce(stopInteraction, 0.94f)
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = strings.stop, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.stop)
                        }
                    }
                }
            }
        } else {
            // Projects Tab
            if (projects.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        strings.noProjectsYet,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(projects, key = { it.id }) { project ->
                        ProjectCard(
                            project = project,
                            onOpen = {
                                viewModel.selectProject(project)
                                onOpenPreview(project)
                            },
                            onViewCode = {
                                viewModel.selectProject(project)
                                onOpenCodeEditor(project)
                            },
                            onExport = {
                                viewModel.selectProject(project)
                                exportTarget = project
                            },
                            onRename = { renameTarget = project },
                            onReopenChat = {
                                viewModel.selectProject(project)
                                selectedTab = 0
                            },
                            onInfo = {
                                viewModel.selectProject(project)
                                infoTarget = project
                            },
                            onVersions = {
                                viewModel.selectProject(project)
                                versionsTarget = project
                            },
                            onDelete = { viewModel.deleteProject(project.id, strings.isArabic) }
                        )
                    }
                }
            }
        }
    }

    // Rename Dialog
    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(strings.renameProject) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameProject(target.id, newName, strings.isArabic)
                    renameTarget = null
                }) { Text(strings.rename) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    // Export Options Dialog
    exportTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { exportTarget = null },
            title = { Text(strings.exportProject) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        target.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(
                        onClick = {
                            viewModel.exportProjectZip(target, strings.isArabic)
                            exportTarget = null
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportZip)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.exportProjectStandaloneHtml(target, strings.isArabic)
                            exportTarget = null
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(strings.exportSingleHtml)
                    }
                    TextButton(
                        onClick = {
                            viewModel.shareProjectZip(target)
                            exportTarget = null
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.shareZip)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { exportTarget = null }) { Text(strings.close) }
            }
        )
    }

    // Project Info Dialog
    infoTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            title = { Text(strings.projectInfo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (target.description.isNotBlank()) Text(target.description)
                    Text("${strings.projectTypeLabel(target.type)} · ${strings.versionLabel} ${target.currentVersion}")
                    Text("Entry: ${target.entryFile}")
                    Text("${files.size} ${strings.filesCountLabel}")
                }
            },
            confirmButton = {
                Button(onClick = { infoTarget = null }) { Text(strings.ok) }
            }
        )
    }

    // Version History Sheet
    versionsTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { versionsTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${strings.versionHistory} — ${target.name}", style = MaterialTheme.typography.titleMedium)
                HorizontalDivider()
                if (versions.isEmpty()) {
                    Text(
                        if (strings.isArabic) "لا توجد نسخ محفوظة بعد." else "No saved versions yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    versions.forEach { ver ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("v${ver.versionNumber}", fontWeight = FontWeight.Bold)
                                    Text(ver.summary, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                }
                                TextButton(onClick = {
                                    viewModel.restoreProjectVersion(target, ver, strings.isArabic)
                                    versionsTarget = null
                                }) {
                                    Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.restoreVersion)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            ConversationHistorySheet(
                title = strings.historyTitle,
                conversations = studioConversations,
                activeId = activeStudioConvId,
                emptyText = strings.noChatsYet,
                onSelect = { conv ->
                    val linked = projects.firstOrNull { it.id == conv.projectId || it.conversationId == conv.id }
                    viewModel.selectStudioConversation(conv.id, linked?.id)
                    selectedTab = 0
                    showHistorySheet = false
                },
                onDelete = { conv ->
                    viewModel.deleteConversation(conv.id, ConversationMode.STUDIO)
                },
                onNew = {
                    viewModel.startNewStudioProject()
                    showHistorySheet = false
                }
            )
        }
    }
}

@Composable
private fun StudioStagesCard(
    stages: List<StudioStage>,
    labels: List<String>,
    validationNotes: List<String>
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevated = true
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stages.forEachIndexed { idx, stage ->
                val label = labels.getOrElse(idx) { stage.key }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (stage.status) {
                        StageStatus.DONE -> Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        StageStatus.ACTIVE -> CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        StageStatus.FAILED -> Icon(
                            Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        StageStatus.SKIPPED, StageStatus.PENDING -> Icon(
                            Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${stage.index}. $label",
                        style = MaterialTheme.typography.bodySmall,
                        color = when (stage.status) {
                            StageStatus.ACTIVE, StageStatus.DONE -> MaterialTheme.colorScheme.onSurface
                            StageStatus.FAILED -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (validationNotes.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                validationNotes.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: StudioProject,
    onOpen: () -> Unit,
    onViewCode: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onReopenChat: () -> Unit,
    onInfo: () -> Unit,
    onVersions: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}"),
        shape = RoundedCornerShape(24.dp),
        elevated = true
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strings.projectTypeLabel(project.type)} · v${project.currentVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("project_menu_${project.id}")
                    ) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Project menu")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.viewCode) },
                            leadingIcon = { Icon(Icons.Outlined.Code, null) },
                            onClick = { menuExpanded = false; onViewCode() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.exportProject) },
                            leadingIcon = { Icon(Icons.Outlined.Download, null) },
                            onClick = { menuExpanded = false; onExport() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.renameProject) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                            onClick = { menuExpanded = false; onRename() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.reopenChat) },
                            leadingIcon = { Icon(Icons.Outlined.History, null) },
                            onClick = { menuExpanded = false; onReopenChat() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.versionHistory) },
                            leadingIcon = { Icon(Icons.Outlined.Restore, null) },
                            onClick = { menuExpanded = false; onVersions() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.projectInfo) },
                            leadingIcon = { Icon(Icons.Outlined.Info, null) },
                            onClick = { menuExpanded = false; onInfo() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }

            if (project.description.isNotBlank()) {
                Text(
                    text = project.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.openProject)
                }
                OutlinedButton(
                    onClick = onViewCode,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.Code, contentDescription = strings.viewCode, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
