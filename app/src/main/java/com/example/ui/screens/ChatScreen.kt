package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.export.MediaExportHelper
import com.example.data.model.AiProviderMode
import com.example.data.model.AttachedMedia
import com.example.data.model.ChatMessage
import com.example.data.model.ChatToolMode
import com.example.data.model.Conversation
import com.example.data.model.GeneratedImageItem
import com.example.data.model.MessageRole
import com.example.ui.components.AstroBrandMark
import com.example.ui.components.ExtractedLink
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.MarkdownText
import com.example.ui.components.extractMarkdownLinks
import com.example.ui.components.liquidGlass
import com.example.ui.components.openExternalUrl
import com.example.ui.components.pressBounce
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.viewmodel.AstroViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: AstroViewModel,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val conversations by viewModel.chatConversations.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeChatConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isChatGenerating.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingChatImage.collectAsStateWithLifecycle()
    val streamingText by viewModel.chatStreamingText.collectAsStateWithLifecycle()
    val attachments by viewModel.chatAttachments.collectAsStateWithLifecycle()
    val isLoadingMedia by viewModel.isLoadingMedia.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val toolMode by viewModel.chatToolMode.collectAsStateWithLifecycle()
    val providerMode by viewModel.providerMode.collectAsStateWithLifecycle()
    val generatedImages by viewModel.generatedImages.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var toolsMenuExpanded by remember { mutableStateOf(false) }
    var showGallerySheet by remember { mutableStateOf(false) }
    var fullscreenImage by remember { mutableStateOf<GeneratedImageItem?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var sourcesSheetLinks by remember { mutableStateOf<List<ExtractedLink>?>(null) }

    val listState = rememberLazyListState()
    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)

    LaunchedEffect(messages.size, streamingText.length, imeBottomPx > 0) {
        val total = messages.size + (if (streamingText.isNotBlank() || isGenerating) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    // Zero-permission Android Photo Picker (up to 5 images)
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.attachImages(uris, strings.isArabic)
        }
    }

    // Zero-permission Android Photo Picker (1 video)
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachVideo(uri, strings.isArabic)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Minimal active chat header (history moved to side Drawer + top-right 3-dots)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val activeTitle = conversations.firstOrNull { it.id == activeConvId }?.title
                Text(
                    text = activeTitle ?: strings.newChat,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (providerMode == AiProviderMode.LOCAL_FALLBACK) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Outlined.WifiOff,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = strings.localModeActiveChip,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            LiquidGlassIconButton(
                onClick = { viewModel.startNewChat() },
                modifier = Modifier.testTag("new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = strings.newChat,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Messages area
        if (messages.isEmpty() && !isGenerating) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AstroBrandMark(tint = MaterialTheme.colorScheme.onBackground, size = 44.dp)
                Spacer(Modifier.height(16.dp))
                val greeting = profile?.preferredName?.trim()?.takeIf { it.isNotBlank() }?.let {
                    if (strings.isArabic) "أهلاً $it — ${strings.chatEmptyTitle}"
                    else "Hi $it — ${strings.chatEmptyTitle}"
                } ?: strings.chatEmptyTitle
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = strings.chatEmptySubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
                Column(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    strings.suggestions.forEachIndexed { idx, suggestion ->
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_suggestion_$idx"),
                            shape = RoundedCornerShape(22.dp),
                            onClick = { inputText = suggestion }
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    val linkedImage = remember(message.mediaSummary, generatedImages) {
                        if (message.mediaSummary.startsWith("generated_image:")) {
                            val imgId = message.mediaSummary.removePrefix("generated_image:")
                            generatedImages.firstOrNull { it.id == imgId }
                        } else null
                    }
                    ChatMessageBubble(
                        message = message,
                        generatedImage = linkedImage,
                        onOpenFullscreen = { fullscreenImage = it },
                        onSaveImage = { viewModel.saveGeneratedImageToGallery(it, strings.isArabic) },
                        onShareImage = { viewModel.shareGeneratedImage(it) },
                        onCopy = {
                            clipboard.setText(AnnotatedString(message.text))
                            viewModel.showStatus(strings.copied)
                        },
                        onEdit = {
                            editingMessage = message
                        },
                        onOpenSources = { links ->
                            sourcesSheetLinks = links
                        },
                        onShare = {
                            MediaExportHelper.shareText(context, "AstroAI", message.text)
                        }
                    )
                }

                if (isGenerating) {
                    item(key = "streaming") {
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            elevated = true
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                if (isGeneratingImage) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = strings.generatingImageStatus,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else if (streamingText.isBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = if (strings.isArabic) "Astro يفكر..." else "Astro is thinking...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    MarkdownText(markdown = streamingText)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Attachment preview strip
        if (isLoadingMedia) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (attachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                attachments.forEach { media ->
                    AttachmentChip(
                        media = media,
                        onRemove = { viewModel.removeAttachment(media.id) }
                    )
                }
            }
        }

        // Active Tool Mode indicator pill (Image Gen / Browsing)
        if (toolMode != ChatToolMode.NORMAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (toolMode == ChatToolMode.IMAGE_GEN) Icons.Outlined.AutoAwesome else Icons.Outlined.Public,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (toolMode == ChatToolMode.IMAGE_GEN) strings.imageModeActiveChip else strings.browsingActiveChip,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(
                            onClick = { viewModel.setChatToolMode(ChatToolMode.NORMAL) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = strings.cancel,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Floating Liquid Glass Composer Capsule
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(28.dp), elevated = true)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 3-dots tools menu (Image Gen, Browsing, Attach Media, Past Images)
                Box {
                    val toolsInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = { toolsMenuExpanded = true },
                        interactionSource = toolsInteraction,
                        modifier = Modifier
                            .pressBounce(toolsInteraction, 0.90f)
                            .testTag("chat_tools_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = strings.toolMenu,
                            modifier = Modifier.size(22.dp),
                            tint = if (toolMode != ChatToolMode.NORMAL) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = toolsMenuExpanded,
                        onDismissRequest = { toolsMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.toolImageGen) },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            onClick = {
                                toolsMenuExpanded = false
                                viewModel.setChatToolMode(ChatToolMode.IMAGE_GEN)
                            },
                            modifier = Modifier.testTag("tool_option_image_gen")
                        )
                        DropdownMenuItem(
                            text = { Text(strings.toolBrowsing) },
                            leadingIcon = { Icon(Icons.Outlined.Public, contentDescription = null) },
                            onClick = {
                                toolsMenuExpanded = false
                                viewModel.setChatToolMode(ChatToolMode.BROWSING)
                            },
                            modifier = Modifier.testTag("tool_option_browsing")
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(strings.attachImages) },
                            leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                            onClick = {
                                toolsMenuExpanded = false
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("attach_images_button")
                        )
                        DropdownMenuItem(
                            text = { Text(strings.attachVideo) },
                            leadingIcon = { Icon(Icons.Outlined.Videocam, contentDescription = null) },
                            onClick = {
                                toolsMenuExpanded = false
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier.testTag("attach_video_button")
                        )
                        if (generatedImages.isNotEmpty()) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("${strings.toolImageGallery} (${generatedImages.size})") },
                                leadingIcon = { Icon(Icons.Outlined.Collections, contentDescription = null) },
                                onClick = {
                                    toolsMenuExpanded = false
                                    showGallerySheet = true
                                }
                            )
                        }
                    }
                }

                val hint = when (toolMode) {
                    ChatToolMode.IMAGE_GEN -> strings.imgPromptHint
                    ChatToolMode.BROWSING -> strings.browsingInputHint
                    ChatToolMode.NORMAL -> strings.chatInputHint
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    maxLines = 5,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )

                if (isGenerating) {
                    val stopInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { viewModel.stopChatGeneration() },
                        interactionSource = stopInteraction,
                        color = MaterialTheme.colorScheme.error,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .pressBounce(stopInteraction, 0.88f)
                            .testTag("chat_stop_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Stop,
                                contentDescription = strings.stop,
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    val canSend = inputText.isNotBlank() || (toolMode == ChatToolMode.NORMAL && attachments.isNotEmpty())
                    val sendInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            val toSend = inputText
                            inputText = ""
                            viewModel.sendChatMessage(toSend, strings.isArabic)
                        },
                        enabled = canSend,
                        interactionSource = sendInteraction,
                        color = if (canSend) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .pressBounce(sendInteraction, 0.88f)
                            .testTag("chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = strings.send,
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Past generated images modal sheet (replaces separate bottom tab)
    if (showGallerySheet) {
        ModalBottomSheet(
            onDismissRequest = { showGallerySheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.recentImages, style = MaterialTheme.typography.titleMedium)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 110.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(generatedImages, key = { it.id }) { item ->
                        AsyncImage(
                            model = File(item.filePath),
                            contentDescription = item.prompt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                .clickable {
                                    showGallerySheet = false
                                    fullscreenImage = item
                                }
                        )
                    }
                }
            }
        }
    }

    // Fullscreen viewer for generated images
    fullscreenImage?.let { item ->
        Dialog(
            onDismissRequest = { fullscreenImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                AsyncImage(
                    model = File(item.filePath),
                    contentDescription = item.prompt,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(16.dp)
                )
                IconButton(
                    onClick = { fullscreenImage = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.close)
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.saveGeneratedImageToGallery(item, strings.isArabic) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.saveToGallery)
                    }
                    IconButton(
                        onClick = { viewModel.shareGeneratedImage(item) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = strings.share)
                    }
                    IconButton(
                        onClick = {
                            viewModel.deleteGeneratedImage(item)
                            fullscreenImage = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    // Dialog to edit a sent user message and regenerate Astro's response
    editingMessage?.let { targetMsg ->
        var editedText by remember(targetMsg.id) { mutableStateOf(targetMsg.text) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text(strings.editMessageTitle) },
            text = {
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    minLines = 2,
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_message_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = editedText
                        editingMessage = null
                        viewModel.editAndResendMessage(targetMsg, updated, strings.isArabic)
                    },
                    enabled = editedText.isNotBlank(),
                    modifier = Modifier.testTag("edit_message_save_button")
                ) {
                    Text(strings.saveAndResend)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
    // Interactive Sources & Websites Modal Bottom Sheet for Browsing replies
    sourcesSheetLinks?.let { links ->
        ModalBottomSheet(
            onDismissRequest = { sourcesSheetLinks = null },
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.sourcesSheetTitle} (${links.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.sourcesSheetSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LiquidGlassIconButton(onClick = { sourcesSheetLinks = null }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = strings.close,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    items(links, key = { it.url }) { link ->
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            elevated = true,
                            onClick = { openExternalUrl(context, link.url) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = link.domain.firstOrNull()?.uppercase() ?: "W",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = link.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = link.domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = link.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = strings.openWebsite,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    generatedImage: GeneratedImageItem?,
    onOpenFullscreen: (GeneratedImageItem) -> Unit,
    onSaveImage: (GeneratedImageItem) -> Unit,
    onShareImage: (GeneratedImageItem) -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onOpenSources: (List<ExtractedLink>) -> Unit,
    onShare: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isUser = message.messageRole == MessageRole.USER
    val isError = message.messageRole == MessageRole.ERROR
    var userMenuExpanded by remember { mutableStateOf(false) }
    val extractedLinks = remember(message.text, isUser) {
        if (isUser || isError) emptyList() else extractMarkdownLinks(message.text)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Box {
                IconButton(
                    onClick = { userMenuExpanded = true },
                    modifier = Modifier.testTag("user_message_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = strings.messageOptions,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = userMenuExpanded,
                    onDismissRequest = { userMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.copy) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                        onClick = {
                            userMenuExpanded = false
                            onCopy()
                        },
                        modifier = Modifier.testTag("user_message_copy_option")
                    )
                    DropdownMenuItem(
                        text = { Text(strings.edit) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            userMenuExpanded = false
                            onEdit()
                        },
                        modifier = Modifier.testTag("user_message_edit_option")
                    )
                }
            }
        }
        val bubbleShape = RoundedCornerShape(
            topStart = 24.dp,
            topEnd = 24.dp,
            bottomStart = if (isUser) 24.dp else 10.dp,
            bottomEnd = if (isUser) 10.dp else 24.dp
        )
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .then(
                    when {
                        isUser -> Modifier.liquidGlass(
                            shape = bubbleShape,
                            elevated = true,
                            tintOverride = MaterialTheme.colorScheme.primary
                        )
                        isError -> Modifier
                            .clip(bubbleShape)
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f), bubbleShape)
                            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), bubbleShape)
                        else -> Modifier.liquidGlass(shape = bubbleShape, elevated = false)
                    }
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (message.mediaSummary.isNotBlank() &&
                    !message.mediaSummary.startsWith("generated_image:") &&
                    message.mediaSummary != "browsing_links"
                ) {
                    Text(
                        text = message.mediaSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (generatedImage != null) {
                    val bmp = remember(generatedImage.filePath) {
                        BitmapFactory.decodeFile(generatedImage.filePath)
                    }
                    if (bmp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenFullscreen(generatedImage) }
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = generatedImage.prompt,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Fullscreen,
                                        contentDescription = strings.fullscreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onSaveImage(generatedImage) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.saveToGallery, maxLines = 1)
                            }
                            IconButton(
                                onClick = { onShareImage(generatedImage) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = strings.share)
                            }
                        }
                    }
                }

                if (isUser) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    MarkdownText(
                        markdown = message.text,
                        textColor = if (isError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface
                    )
                }

                // Interactive Liquid Glass "Sources" button + compact quick links for Browsing responses
                if (extractedLinks.isNotEmpty()) {
                    val sourcesInteraction = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .pressBounce(sourcesInteraction, 0.94f)
                            .liquidGlass(shape = CircleShape, elevated = true)
                            .clickable(
                                interactionSource = sourcesInteraction,
                                indication = androidx.compose.material3.ripple(),
                                onClick = { onOpenSources(extractedLinks) }
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("message_sources_button")
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                            extractedLinks.take(3).forEach { link ->
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = link.domain.firstOrNull()?.uppercase() ?: "W",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = strings.sourcesLabel,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${strings.sourcesLabel} · ${strings.sourcesCount(extractedLinks.size)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (!isUser && !isError && generatedImage == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val copyInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onCopy,
                    interactionSource = copyInteraction,
                    modifier = Modifier.pressBounce(copyInteraction, 0.88f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = strings.copy,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val shareInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onShare,
                    interactionSource = shareInteraction,
                    modifier = Modifier.pressBounce(shareInteraction, 0.88f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = strings.share,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentChip(
    media: AttachedMedia,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        if (media.previewBitmap != null) {
            Image(
                bitmap = media.previewBitmap.asImageBitmap(),
                contentDescription = media.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (media.isVideo) Icons.Outlined.Videocam else Icons.Outlined.PhotoLibrary,
                    contentDescription = media.displayName
                )
            }
        }
        if (media.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text("VID", style = MaterialTheme.typography.labelSmall)
            }
        }
        Surface(
            onClick = onRemove,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Remove attachment",
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun ConversationHistorySheet(
    title: String,
    conversations: List<Conversation>,
    activeId: String?,
    emptyText: String,
    onSelect: (Conversation) -> Unit,
    onDelete: (Conversation) -> Unit,
    onNew: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onNew) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.newChat)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (conversations.isEmpty()) {
            Text(
                text = emptyText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(conversations, key = { it.id }) { conv ->
                    val isSelected = conv.id == activeId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(conv) },
                        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDelete(conv) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = strings.delete,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
