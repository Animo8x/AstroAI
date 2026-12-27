package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.switchGoogleAccount
import com.example.data.model.AccentColorOption
import com.example.data.model.AiProviderMode
import com.example.data.model.AppThemePreset
import com.example.data.model.PersonaStyle
import com.example.data.model.ThemeMode
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.liquidGlass
import com.example.ui.components.pressBounce
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.buildAstroColorScheme
import com.example.ui.theme.resolveAccentColor
import com.example.ui.viewmodel.AstroViewModel
import java.util.Locale

@Composable
fun SettingsScreen(
    userEmail: String?,
    userDisplayName: String?,
    viewModel: AstroViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    isGuestMode: Boolean = false,
    onGuestSignInSuccess: () -> Unit = {},
    onAccountSwitched: () -> Unit = {},
    onSwitchToGuestMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isGuestSigningIn by remember { mutableStateOf(false) }
    var guestSignInError by remember { mutableStateOf<String?>(null) }
    var showSwitchAccountDialog by remember { mutableStateOf(false) }
    var isSwitchingAccount by remember { mutableStateOf(false) }
    var switchAccountError by remember { mutableStateOf<String?>(null) }
    val strings = LocalAppStrings.current
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val hasCustomKey by viewModel.hasCustomKey.collectAsStateWithLifecycle()
    val maskedKey by viewModel.maskedApiKey.collectAsStateWithLifecycle()
    val hasOpenAiKey by viewModel.hasOpenAiKey.collectAsStateWithLifecycle()
    val maskedOpenAiKey by viewModel.maskedOpenAiKey.collectAsStateWithLifecycle()
    val hasClaudeKey by viewModel.hasClaudeKey.collectAsStateWithLifecycle()
    val maskedClaudeKey by viewModel.maskedClaudeKey.collectAsStateWithLifecycle()
    val providerMode by viewModel.providerMode.collectAsStateWithLifecycle()
    val connResult by viewModel.connectionTestState.collectAsStateWithLifecycle()
    val isTesting by viewModel.isTestingConnection.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageUsageBytes.collectAsStateWithLifecycle()
    val memoryEnabled by viewModel.memoryEnabled.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()

    var showNameDialog by remember { mutableStateOf(false) }
    var showMemoryDialog by remember { mutableStateOf(false) }
    var showApiDialog by remember { mutableStateOf(false) }
    var showPersonaDialog by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    val formattedStorage = remember(storageBytes) {
        when {
            storageBytes < 1024L -> "$storageBytes B"
            storageBytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", storageBytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", storageBytes / (1024.0 * 1024.0))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                strings.settingsTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        // 1. Account
        item {
            if (isGuestMode) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = strings.sAccount,
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    strings.guestAccountTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    strings.signInToSync,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        guestSignInError?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                guestSignInError = null
                                isGuestSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isGuestSigningIn = false
                                        onGuestSignInSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isGuestSigningIn = false
                                        guestSignInError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isGuestSigningIn = false
                                    }
                                )
                            },
                            enabled = !isGuestSigningIn,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_guest_sign_in_button")
                        ) {
                            if (isGuestSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(strings.signInWithGoogle)
                            }
                        }
                    }
                }
            } else {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = strings.sAccount,
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    strings.sAccount,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        if (!userDisplayName.isNullOrBlank()) append("$userDisplayName · ")
                                        append(userEmail ?: "Google Account")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                switchAccountError = null
                                showSwitchAccountDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_switch_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.switchAccount)
                        }
                    }
                }
            }
        }

        // 2. Preferred Name
        item {
            val currentName = profile?.preferredName?.takeIf { it.isNotBlank() }
            SettingsCard(
                icon = Icons.Outlined.Badge,
                title = strings.sPreferredName,
                subtitle = currentName ?: strings.noNameSet,
                onClick = { showNameDialog = true },
                testTag = "settings_preferred_name"
            )
        }

        // 2.5 Memory (persistent recall across chats)
        item {
            val memStatus = if (memoryEnabled) {
                "${strings.memoryEnabledLabel} · ${strings.memoryItemsCount(memories.size)}"
            } else {
                strings.memoryDisabledLabel
            }
            SettingsCard(
                icon = Icons.Outlined.Memory,
                title = strings.sMemory,
                subtitle = memStatus,
                onClick = { showMemoryDialog = true },
                testTag = "settings_memory_card"
            )
        }

        // 3. Gemini API Setup
        item {
            val apiSub = when (providerMode) {
                AiProviderMode.LOCAL_FALLBACK -> strings.apiStatusLocalFallback
                AiProviderMode.CUSTOM_API_KEY -> if (hasCustomKey) {
                    "${strings.apiStatusCustom} (${maskedKey.orEmpty()})"
                } else strings.apiStatusDefault
                AiProviderMode.OPENAI_API_KEY -> if (hasOpenAiKey) {
                    "${strings.apiStatusOpenAi} (${maskedOpenAiKey.orEmpty()})"
                } else strings.apiStatusDefault
                AiProviderMode.CLAUDE_API_KEY -> if (hasClaudeKey) {
                    "${strings.apiStatusClaude} (${maskedClaudeKey.orEmpty()})"
                } else strings.apiStatusDefault
                AiProviderMode.FIREBASE_AI_LOGIC -> strings.apiStatusDefault
            }
            SettingsCard(
                icon = Icons.Outlined.Key,
                title = strings.sGeminiApi,
                subtitle = apiSub,
                onClick = { showApiDialog = true },
                testTag = "settings_gemini_api"
            )
        }

        // 4. Customize Astro
        item {
            SettingsCard(
                icon = Icons.Outlined.Psychology,
                title = strings.sCustomizeAstro,
                subtitle = strings.personaLabel(profile?.persona ?: PersonaStyle.PROFESSIONAL),
                onClick = { showPersonaDialog = true },
                testTag = "settings_customize_astro"
            )
        }

        // 5. Appearance
        item {
            val themeSummary = "${strings.themeModeLabel(profile?.theme ?: ThemeMode.DARK)} · ${strings.presetLabel(profile?.preset ?: AppThemePreset.OBSIDIAN)}"
            SettingsCard(
                icon = Icons.Outlined.Palette,
                title = strings.sAppearance,
                subtitle = themeSummary,
                onClick = { showAppearanceDialog = true },
                testTag = "settings_appearance"
            )
        }

        // 6. Language
        item {
            val langLabel = when (profile?.languageCode) {
                "ar" -> strings.langArabic
                "en" -> strings.langEnglish
                else -> strings.langSystem
            }
            SettingsCard(
                icon = Icons.Outlined.Language,
                title = strings.sLanguage,
                subtitle = langLabel,
                onClick = { showLanguageDialog = true },
                testTag = "settings_language"
            )
        }

        // 7. Data Management
        item {
            SettingsCard(
                icon = Icons.Outlined.DeleteOutline,
                title = strings.sDataManagement,
                subtitle = strings.clearAllData,
                onClick = { showClearDataDialog = true },
                testTag = "settings_data_management"
            )
        }

        // 8. Storage
        item {
            SettingsCard(
                icon = Icons.Outlined.Storage,
                title = strings.sStorage,
                subtitle = "${strings.localStorageUsed}: $formattedStorage",
                onClick = { viewModel.refreshStorageUsage() }
            )
        }

        // 9. Privacy
        item {
            SettingsCard(
                icon = Icons.Outlined.PrivacyTip,
                title = strings.sPrivacy,
                subtitle = if (isGuestMode) strings.privacySummaryGuest else strings.privacySummary
            )
        }

        // 10. App Info
        item {
            SettingsCard(
                icon = Icons.Outlined.Info,
                title = strings.sAppInfo,
                subtitle = strings.appInfoSummary
            )
        }

        // 11. Version
        item {
            SettingsCard(
                icon = Icons.Outlined.Tag,
                title = strings.sVersion,
                subtitle = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
            )
        }

        // 12. Sign Out
        item {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isGuestMode) strings.exitGuestMode else strings.sSignOut)
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    // ---- Dialog: Preferred Name ----
    if (showNameDialog) {
        var nameInput by remember { mutableStateOf(profile?.preferredName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text(strings.sPreferredName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 60) nameInput = it },
                        label = { Text(strings.addOrEditName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("preferred_name_input")
                    )
                    if (!profile?.preferredName.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                viewModel.savePreferredName("", markOnboarded = true)
                                showNameDialog = false
                            }
                        ) {
                            Text(strings.removeName, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.savePreferredName(nameInput, markOnboarded = true)
                    showNameDialog = false
                }) { Text(strings.saveName) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    // ---- Dialog: Multi-Provider AI API Setup (Android Keystore) ----
    if (showApiDialog) {
        var selectedKeySlot by remember {
            mutableStateOf(
                when (providerMode) {
                    AiProviderMode.OPENAI_API_KEY -> AiProviderMode.OPENAI_API_KEY
                    AiProviderMode.CLAUDE_API_KEY -> AiProviderMode.CLAUDE_API_KEY
                    else -> AiProviderMode.CUSTOM_API_KEY
                }
            )
        }
        var newKeyInput by remember { mutableStateOf("") }
        var showTypedKey by remember { mutableStateOf(false) }

        val slotHasKey = when (selectedKeySlot) {
            AiProviderMode.OPENAI_API_KEY -> hasOpenAiKey
            AiProviderMode.CLAUDE_API_KEY -> hasClaudeKey
            else -> hasCustomKey
        }
        val slotMaskedKey = when (selectedKeySlot) {
            AiProviderMode.OPENAI_API_KEY -> maskedOpenAiKey
            AiProviderMode.CLAUDE_API_KEY -> maskedClaudeKey
            else -> maskedKey
        }
        val slotHint = when (selectedKeySlot) {
            AiProviderMode.OPENAI_API_KEY -> strings.apiKeyHintOpenAi
            AiProviderMode.CLAUDE_API_KEY -> strings.apiKeyHintClaude
            else -> strings.apiKeyHint
        }

        AlertDialog(
            onDismissRequest = { showApiDialog = false },
            title = { Text(strings.sGeminiApi) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.setProviderMode(AiProviderMode.FIREBASE_AI_LOGIC) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = providerMode == AiProviderMode.FIREBASE_AI_LOGIC,
                            onClick = { viewModel.setProviderMode(AiProviderMode.FIREBASE_AI_LOGIC) }
                        )
                        Text(strings.apiModeFirebase, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedKeySlot = AiProviderMode.CUSTOM_API_KEY
                                if (hasCustomKey) viewModel.setProviderMode(AiProviderMode.CUSTOM_API_KEY)
                            }
                            .testTag("api_mode_gemini_key"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = providerMode == AiProviderMode.CUSTOM_API_KEY,
                            enabled = hasCustomKey,
                            onClick = {
                                selectedKeySlot = AiProviderMode.CUSTOM_API_KEY
                                viewModel.setProviderMode(AiProviderMode.CUSTOM_API_KEY)
                            }
                        )
                        Text(
                            strings.apiModeCustom,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasCustomKey) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedKeySlot = AiProviderMode.OPENAI_API_KEY
                                if (hasOpenAiKey) viewModel.setProviderMode(AiProviderMode.OPENAI_API_KEY)
                            }
                            .testTag("api_mode_openai_key"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = providerMode == AiProviderMode.OPENAI_API_KEY,
                            enabled = hasOpenAiKey,
                            onClick = {
                                selectedKeySlot = AiProviderMode.OPENAI_API_KEY
                                viewModel.setProviderMode(AiProviderMode.OPENAI_API_KEY)
                            }
                        )
                        Text(
                            strings.apiModeOpenAi,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasOpenAiKey) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedKeySlot = AiProviderMode.CLAUDE_API_KEY
                                if (hasClaudeKey) viewModel.setProviderMode(AiProviderMode.CLAUDE_API_KEY)
                            }
                            .testTag("api_mode_claude_key"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = providerMode == AiProviderMode.CLAUDE_API_KEY,
                            enabled = hasClaudeKey,
                            onClick = {
                                selectedKeySlot = AiProviderMode.CLAUDE_API_KEY
                                viewModel.setProviderMode(AiProviderMode.CLAUDE_API_KEY)
                            }
                        )
                        Text(
                            strings.apiModeClaude,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasClaudeKey) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.setProviderMode(AiProviderMode.LOCAL_FALLBACK) }
                            .testTag("api_mode_local_fallback"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = providerMode == AiProviderMode.LOCAL_FALLBACK,
                            onClick = { viewModel.setProviderMode(AiProviderMode.LOCAL_FALLBACK) }
                        )
                        Text(
                            strings.apiModeLocalFallback,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (providerMode == AiProviderMode.LOCAL_FALLBACK) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.localFallbackNotice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    // Provider selector chips for managing saved keys
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedKeySlot == AiProviderMode.CUSTOM_API_KEY,
                            onClick = {
                                selectedKeySlot = AiProviderMode.CUSTOM_API_KEY
                                newKeyInput = ""
                            },
                            label = { Text(if (hasCustomKey) "Gemini ✓" else "Gemini") }
                        )
                        FilterChip(
                            selected = selectedKeySlot == AiProviderMode.OPENAI_API_KEY,
                            onClick = {
                                selectedKeySlot = AiProviderMode.OPENAI_API_KEY
                                newKeyInput = ""
                            },
                            label = { Text(if (hasOpenAiKey) "ChatGPT ✓" else "ChatGPT") }
                        )
                        FilterChip(
                            selected = selectedKeySlot == AiProviderMode.CLAUDE_API_KEY,
                            onClick = {
                                selectedKeySlot = AiProviderMode.CLAUDE_API_KEY
                                newKeyInput = ""
                            },
                            label = { Text(if (hasClaudeKey) "Claude ✓" else "Claude") }
                        )
                    }

                    if (slotHasKey && !slotMaskedKey.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = slotMaskedKey,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newKeyInput,
                        onValueChange = { newKeyInput = it },
                        label = { Text(slotHint) },
                        singleLine = true,
                        visualTransformation = if (showTypedKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showTypedKey = !showTypedKey }) {
                                Icon(
                                    imageVector = if (showTypedKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("api_key_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (newKeyInput.isNotBlank()) {
                                    viewModel.saveProviderApiKey(selectedKeySlot, newKeyInput, strings.isArabic)
                                    newKeyInput = ""
                                }
                            },
                            enabled = newKeyInput.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("save_api_key_button")
                        ) {
                            Text(if (slotHasKey) strings.replaceApiKey else strings.saveApiKey)
                        }
                        if (slotHasKey) {
                            OutlinedButton(
                                onClick = { viewModel.deleteProviderApiKey(selectedKeySlot, strings.isArabic) },
                                modifier = Modifier.testTag("delete_api_key_button")
                            ) {
                                Text(strings.delete, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.testAiConnection(strings.isArabic) },
                        enabled = !isTesting,
                        modifier = Modifier.fillMaxWidth().testTag("test_api_connection_button")
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(strings.testConnection)
                    }

                    connResult?.let { res ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (res.success) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (res.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = res.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (res.success) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Text(
                        text = strings.apiSecurityNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showApiDialog = false }) { Text(strings.close) }
            }
        )
    }

    // ---- Dialog: Customize Astro ----
    if (showPersonaDialog) {
        var selectedStyle by remember { mutableStateOf(profile?.persona ?: PersonaStyle.PROFESSIONAL) }
        var customText by remember { mutableStateOf(profile?.customInstructions.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showPersonaDialog = false },
            title = { Text(strings.sCustomizeAstro) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PersonaStyle.entries.forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedStyle = style }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedStyle == style,
                                onClick = { selectedStyle = style }
                            )
                            Text(strings.personaLabel(style))
                        }
                    }
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { if (it.length <= 2000) customText = it },
                        label = { Text(strings.customInstructionsHint) },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.savePersona(
                        selectedStyle,
                        customText,
                        if (strings.isArabic) "تم حفظ تخصيص Astro." else "Astro customization saved."
                    )
                    showPersonaDialog = false
                }) { Text(strings.savePersona) }
            },
            dismissButton = {
                TextButton(onClick = { showPersonaDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    // ---- Dialog: Appearance with Live Preview ----
    if (showAppearanceDialog) {
        var mode by remember { mutableStateOf(profile?.theme ?: ThemeMode.DARK) }
        var accent by remember { mutableStateOf(profile?.accent ?: AccentColorOption.MONOCHROME) }
        var preset by remember { mutableStateOf(profile?.preset ?: AppThemePreset.OBSIDIAN) }
        val previewIsDark = mode != ThemeMode.LIGHT
        val previewScheme = remember(previewIsDark, accent, preset) {
            buildAstroColorScheme(previewIsDark, accent, preset)
        }

        AlertDialog(
            onDismissRequest = { showAppearanceDialog = false },
            title = { Text(strings.sAppearance) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Live preview card
                    Surface(
                        color = previewScheme.background,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, previewScheme.outline, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.themePreviewLabel,
                                color = previewScheme.onBackground,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = previewScheme.primary,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "AstroAI",
                                        color = previewScheme.onPrimary,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Surface(
                                    color = previewScheme.surfaceContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        strings.modeStudio,
                                        color = previewScheme.onSurface,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThemeMode.entries.forEach { m ->
                            FilterChip(
                                selected = mode == m,
                                onClick = { mode = m },
                                label = { Text(strings.themeModeLabel(m)) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccentColorOption.entries.forEach { a ->
                            val swatch = resolveAccentColor(a, previewIsDark)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        if (accent == a) 3.dp else 1.dp,
                                        if (accent == a) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        CircleShape
                                    )
                                    .clickable { accent = a }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppThemePreset.entries.forEach { p ->
                            FilterChip(
                                selected = preset == p,
                                onClick = { preset = p },
                                label = { Text(strings.presetLabel(p)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveAppearance(
                        mode,
                        accent,
                        preset,
                        if (strings.isArabic) "تم تطبيق المظهر." else "Appearance applied."
                    )
                    showAppearanceDialog = false
                }) { Text(strings.applyAppearance) }
            },
            dismissButton = {
                TextButton(onClick = { showAppearanceDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    // ---- Dialog: Language ----
    if (showLanguageDialog) {
        val current = profile?.languageCode ?: "system"
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(strings.sLanguage) },
            text = {
                Column {
                    listOf(
                        "system" to strings.langSystem,
                        "ar" to strings.langArabic,
                        "en" to strings.langEnglish
                    ).forEach { (code, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.saveLanguage(code)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = current == code, onClick = {
                                viewModel.saveLanguage(code)
                                showLanguageDialog = false
                            })
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text(strings.close) }
            }
        )
    }

    // ---- Dialog: Switch Account ----
    if (showSwitchAccountDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isSwitchingAccount) {
                    showSwitchAccountDialog = false
                }
            },
            title = { Text(strings.switchAccount) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strings.activeAccountLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isGuestMode) {
                                    strings.guestAccountTitle
                                } else {
                                    buildString {
                                        if (!userDisplayName.isNullOrBlank()) append("$userDisplayName · ")
                                        append(userEmail ?: "Google Account")
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Text(
                        text = strings.switchAccountSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    switchAccountError?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            switchAccountError = null
                            isSwitchingAccount = true
                            switchGoogleAccount(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isSwitchingAccount = false
                                    showSwitchAccountDialog = false
                                    onAccountSwitched()
                                },
                                onAuthError = { msg ->
                                    isSwitchingAccount = false
                                    switchAccountError = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isSwitchingAccount = false
                                }
                            )
                        },
                        enabled = !isSwitchingAccount,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("switch_google_account_button")
                    ) {
                        if (isSwitchingAccount) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(strings.chooseGoogleAccount)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            showSwitchAccountDialog = false
                            onSwitchToGuestMode()
                        },
                        enabled = !isSwitchingAccount,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("switch_to_guest_button")
                    ) {
                        Text(strings.switchToGuestMode)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showSwitchAccountDialog = false },
                    enabled = !isSwitchingAccount
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // ---- Dialog: Memory ----
    if (showMemoryDialog) {
        var newMemoryText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMemoryDialog = false },
            title = { Text(strings.sMemory) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (memoryEnabled) strings.memoryEnabledLabel else strings.memoryDisabledLabel,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Switch(
                            checked = memoryEnabled,
                            onCheckedChange = { viewModel.setMemoryEnabled(it, strings.isArabic) },
                            modifier = Modifier.testTag("settings_memory_switch")
                        )
                    }
                    Text(
                        text = strings.memorySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newMemoryText,
                            onValueChange = { if (it.length <= 240) newMemoryText = it },
                            placeholder = { Text(strings.memoryAddHint) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("memory_add_input")
                        )
                        Button(
                            onClick = {
                                viewModel.addMemory(newMemoryText)
                                newMemoryText = ""
                            },
                            enabled = newMemoryText.isNotBlank(),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(strings.memorySaveBtn)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (memories.isEmpty()) {
                        Text(
                            text = strings.memoryEmptyText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(memories, key = { it.id }) { mem ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = mem.content,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = strings.delete,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        TextButton(
                            onClick = { viewModel.clearAllMemories(strings.isArabic) }
                        ) {
                            Text(strings.memoryClearAll, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMemoryDialog = false }) { Text(strings.close) }
            }
        )
    }

    // ---- Dialog: Clear All Data ----
    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text(strings.sDataManagement) },
            text = { Text(if (isGuestMode) strings.clearAllDataConfirmGuest else strings.clearAllDataConfirm) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.clearAllUserData(strings.isArabic)
                        showClearDataDialog = false
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    testTag: String? = null
) {
    val cardMod = Modifier
        .fillMaxWidth()
        .let { if (testTag != null) it.testTag(testTag) else it }

    LiquidGlassCard(
        modifier = cardMod,
        shape = RoundedCornerShape(24.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .liquidGlass(shape = CircleShape, elevated = true),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
