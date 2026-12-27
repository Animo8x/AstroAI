package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import com.example.data.model.FileLanguage
import com.example.ui.theme.AstroMonoFamily

data class ExtractedLink(
    val label: String,
    val url: String,
    val domain: String = extractDomain(url)
)

fun extractDomain(rawUrl: String): String {
    return runCatching {
        Uri.parse(rawUrl.trim()).host?.removePrefix("www.")?.lowercase().orEmpty()
    }.getOrDefault("").ifBlank { rawUrl.take(30) }
}

fun extractMarkdownLinks(markdown: String): List<ExtractedLink> {
    val links = mutableListOf<ExtractedLink>()
    val mdLinkRegex = Regex("\\[([^\\]]+)]\\((https?://[^\\s)]+)\\)")
    val consumedRanges = mutableListOf<IntRange>()
    mdLinkRegex.findAll(markdown).forEach { m ->
        val label = m.groupValues[1].trim()
        val url = m.groupValues[2].trim().trimEnd('.', ',', '،', ';', ':')
        if (label.isNotBlank() && isSafeHttpUrl(url)) {
            links.add(ExtractedLink(label, url, extractDomain(url)))
            consumedRanges.add(m.range)
        }
    }
    // Also capture standalone bare URLs that weren't inside Markdown [label](url)
    val bareUrlRegex = Regex("https?://[^\\s)\\]>\"']+")
    bareUrlRegex.findAll(markdown).forEach { m ->
        if (consumedRanges.none { m.range.first >= it.first && m.range.first <= it.last }) {
            val url = m.value.trim().trimEnd('.', ',', '،', ';', ':')
            if (isSafeHttpUrl(url)) {
                val dom = extractDomain(url)
                links.add(ExtractedLink(label = dom.ifBlank { url }, url = url, domain = dom))
            }
        }
    }
    return links.distinctBy { it.url.trimEnd('/').lowercase() }
}

fun isSafeHttpUrl(raw: String): Boolean {
    val lower = raw.trim().lowercase()
    return lower.startsWith("https://") || lower.startsWith("http://")
}

fun openExternalUrl(context: android.content.Context, rawUrl: String) {
    val url = rawUrl.trim()
    if (!isSafeHttpUrl(url)) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Code(val language: String, val content: String) : MdBlock
    data class Bullet(val marker: String, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data object Divider : MdBlock
}

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val linkColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.labelLarge
                    }
                    Text(
                        text = buildInlineMarkdown(block.text, isDark, linkColor) { url ->
                            openExternalUrl(context, url)
                        },
                        style = style.copy(fontWeight = FontWeight.Bold),
                        color = textColor
                    )
                }
                is MdBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, isDark, linkColor) { url ->
                                openExternalUrl(context, url)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = buildInlineMarkdown(block.text, isDark, linkColor) { url ->
                            openExternalUrl(context, url)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }
                is MdBlock.Divider -> {
                    Spacer(Modifier.height(2.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.height(2.dp))
                }
                is MdBlock.Code -> {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                    RoundedCornerShape(18.dp)
                                ),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .padding(horizontal = 12.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = block.language.ifBlank { "code" }.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = AstroMonoFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(block.content))
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = "Copy code",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                val fileLang = when (block.language.lowercase()) {
                                    "html", "htm", "xml" -> FileLanguage.HTML
                                    "css" -> FileLanguage.CSS
                                    "js", "javascript", "ts", "kotlin", "kt", "py", "python" -> FileLanguage.JS
                                    "json" -> FileLanguage.JSON
                                    else -> FileLanguage.TEXT
                                }
                                val highlighted = remember(block.content, fileLang, isDark) {
                                    SyntaxHighlighter.highlight(block.content, fileLang, isDark)
                                }
                                Text(
                                    text = highlighted,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = AstroMonoFamily,
                                        lineHeight = 19.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdown(raw: String): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    val lines = raw.replace("\r\n", "\n").split("\n")
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                val lang = trimmed.removePrefix("```").trim()
                val buf = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (buf.isNotEmpty()) buf.append('\n')
                    buf.append(lines[i])
                    i++
                }
                result.add(MdBlock.Code(lang, buf.toString()))
                i++
            }
            trimmed == "---" || trimmed == "***" -> {
                result.add(MdBlock.Divider)
                i++
            }
            trimmed.startsWith("### ") -> {
                result.add(MdBlock.Heading(3, trimmed.removePrefix("### ").trim()))
                i++
            }
            trimmed.startsWith("## ") -> {
                result.add(MdBlock.Heading(2, trimmed.removePrefix("## ").trim()))
                i++
            }
            trimmed.startsWith("# ") -> {
                result.add(MdBlock.Heading(1, trimmed.removePrefix("# ").trim()))
                i++
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                result.add(MdBlock.Bullet("•", trimmed.drop(2).trim()))
                i++
            }
            Regex("^\\d+[.)]\\s+").containsMatchIn(trimmed) -> {
                val marker = Regex("^(\\d+[.)])").find(trimmed)?.groupValues?.get(1) ?: "•"
                val content = trimmed.removePrefix(marker).trim()
                result.add(MdBlock.Bullet(marker, content))
                i++
            }
            trimmed.isEmpty() -> i++
            else -> {
                val buf = StringBuilder(line)
                i++
                while (i < lines.size) {
                    val next = lines[i].trim()
                    if (next.isEmpty() || next.startsWith("```") || next.startsWith("#") ||
                        next.startsWith("- ") || next.startsWith("* ") ||
                        next == "---" || Regex("^\\d+[.)]\\s+").containsMatchIn(next)
                    ) {
                        break
                    }
                    buf.append('\n').append(lines[i])
                    i++
                }
                result.add(MdBlock.Paragraph(buf.toString()))
            }
        }
    }
    return result
}

private fun buildInlineMarkdown(
    text: String,
    isDark: Boolean,
    linkColor: androidx.compose.ui.graphics.Color,
    onLinkClick: (String) -> Unit
): AnnotatedString {
    val inlineCodeBg = if (isDark) androidx.compose.ui.graphics.Color(0xFF26262E)
    else androidx.compose.ui.graphics.Color(0xFFE7E7EE)
    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline,
            fontWeight = FontWeight.Medium
        )
    )
    return buildAnnotatedString {
        var idx = 0
        while (idx < text.length) {
            when {
                text[idx] == '[' -> {
                    val closeBracket = text.indexOf(']', idx + 1)
                    if (closeBracket > idx + 1 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                        val closeParen = text.indexOf(')', closeBracket + 2)
                        if (closeParen > closeBracket + 2) {
                            val label = text.substring(idx + 1, closeBracket)
                            val url = text.substring(closeBracket + 2, closeParen).trim()
                            if (isSafeHttpUrl(url)) {
                                pushLink(LinkAnnotation.Clickable(tag = url, styles = linkStyle) {
                                    onLinkClick(url)
                                })
                                append(label)
                                pop()
                                idx = closeParen + 1
                                continue
                            }
                        }
                    }
                    append('[')
                    idx++
                }
                text.startsWith("https://", idx) || text.startsWith("http://", idx) -> {
                    var end = idx
                    while (end < text.length && !text[end].isWhitespace() && text[end] !in listOf(')', ']', '>', '"', '\'')) {
                        end++
                    }
                    val url = text.substring(idx, end).trimEnd('.', ',', '،', ';', ':')
                    if (isSafeHttpUrl(url)) {
                        pushLink(LinkAnnotation.Clickable(tag = url, styles = linkStyle) {
                            onLinkClick(url)
                        })
                        append(url)
                        pop()
                        idx += url.length
                    } else {
                        append(text[idx])
                        idx++
                    }
                }
                text.startsWith("**", idx) -> {
                    val end = text.indexOf("**", idx + 2)
                    if (end > idx + 2) {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        append(text.substring(idx + 2, end))
                        pop()
                        idx = end + 2
                    } else {
                        append("**")
                        idx += 2
                    }
                }
                text[idx] == '`' -> {
                    val end = text.indexOf('`', idx + 1)
                    if (end > idx + 1) {
                        pushStyle(
                            SpanStyle(
                                fontFamily = AstroMonoFamily,
                                background = inlineCodeBg,
                                fontSize = 13.sp
                            )
                        )
                        append(" ${text.substring(idx + 1, end)} ")
                        pop()
                        idx = end + 1
                    } else {
                        append('`')
                        idx++
                    }
                }
                text[idx] == '*' && (idx + 1 < text.length && text[idx + 1] != ' ') -> {
                    val end = text.indexOf('*', idx + 1)
                    if (end > idx + 1) {
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                        append(text.substring(idx + 1, end))
                        pop()
                        idx = end + 1
                    } else {
                        append('*')
                        idx++
                    }
                }
                else -> {
                    append(text[idx])
                    idx++
                }
            }
        }
    }
}
