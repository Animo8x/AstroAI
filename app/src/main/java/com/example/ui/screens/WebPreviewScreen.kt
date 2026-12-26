package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.StudioProject
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AstroMonoFamily
import com.example.ui.viewmodel.AstroViewModel

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPreviewScreen(
    project: StudioProject,
    viewModel: AstroViewModel,
    onBack: () -> Unit,
    onOpenCodeEditor: () -> Unit,
    onExport: () -> Unit
) {
    val strings = LocalAppStrings.current
    val versionCounter by viewModel.previewVersionCounter.collectAsStateWithLifecycle()
    val consoleLogs = remember { mutableStateListOf<String>() }

    var isFullscreen by remember { mutableStateOf(false) }
    var showConsole by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        if (isFullscreen) isFullscreen = false else onBack()
    }

    val entryFile = remember(project.id, versionCounter) {
        viewModel.getProjectEntryFileUri(project)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isFullscreen) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
        ) {
            if (!isFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("preview_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.previewTitle} · v${project.currentVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showConsole = !showConsole },
                        modifier = Modifier.testTag("preview_console_button")
                    ) {
                        Icon(
                            Icons.Outlined.BugReport,
                            contentDescription = strings.consoleErrors,
                            tint = if (consoleLogs.any { it.startsWith("[ERROR]") }) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = {
                            consoleLogs.clear()
                            webViewRef?.reload()
                        },
                        modifier = Modifier.testTag("preview_reload_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = strings.reload)
                    }
                    IconButton(
                        onClick = onOpenCodeEditor,
                        modifier = Modifier.testTag("preview_code_button")
                    ) {
                        Icon(Icons.Outlined.Code, contentDescription = strings.viewCode)
                    }
                    IconButton(onClick = onExport) {
                        Icon(Icons.Outlined.Download, contentDescription = strings.exportProject)
                    }
                    IconButton(onClick = { isFullscreen = true }) {
                        Icon(Icons.Outlined.Fullscreen, contentDescription = strings.fullscreen)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (entryFile != null && entryFile.exists()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        AndroidView(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("project_webview"),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        allowFileAccess = true
                                        allowContentAccess = false
                                        @Suppress("DEPRECATION")
                                        allowFileAccessFromFileURLs = false
                                        @Suppress("DEPRECATION")
                                        allowUniversalAccessFromFileURLs = false
                                        cacheMode = WebSettings.LOAD_NO_CACHE
                                        useWideViewPort = true
                                        loadWithOverviewMode = true
                                        mediaPlaybackRequiresUserGesture = false
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                            return scheme !in setOf("file", "about", "data", "blob")
                                        }
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                            if (msg != null) {
                                                val prefix = when (msg.messageLevel()) {
                                                    ConsoleMessage.MessageLevel.ERROR -> "[ERROR]"
                                                    ConsoleMessage.MessageLevel.WARNING -> "[WARN]"
                                                    else -> "[LOG]"
                                                }
                                                consoleLogs.add("$prefix ${msg.message()} (${msg.lineNumber()})")
                                            }
                                            return true
                                        }
                                    }
                                    loadUrl(Uri.fromFile(entryFile).toString())
                                    webViewRef = this
                                }
                            },
                            update = { wv ->
                                val target = Uri.fromFile(entryFile).toString()
                                if (wv.url != target || versionCounter > 0) {
                                    if (wv.tag != versionCounter) {
                                        wv.tag = versionCounter
                                        consoleLogs.clear()
                                        wv.loadUrl(target)
                                    }
                                }
                            }
                        )
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            if (strings.isArabic) "جارٍ تحميل ملفات المشروع..." else "Loading project files...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isFullscreen) {
                    Surface(
                        onClick = { isFullscreen = false },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(12.dp)
                            .size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.FullscreenExit, contentDescription = strings.exitFullscreen)
                        }
                    }
                }
            }

            if (showConsole && !isFullscreen) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.consoleErrors, style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(8.dp))
                            Text("${consoleLogs.size}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (consoleLogs.isEmpty()) {
                            Text(
                                strings.noConsoleErrors,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        } else {
                            LazyColumn(modifier = Modifier.padding(top = 6.dp)) {
                                items(consoleLogs) { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AstroMonoFamily),
                                        color = if (line.startsWith("[ERROR]")) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
