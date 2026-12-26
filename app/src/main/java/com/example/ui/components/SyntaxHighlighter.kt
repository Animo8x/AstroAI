package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.example.data.model.FileLanguage
import com.example.ui.theme.SyntaxAttrDark
import com.example.ui.theme.SyntaxAttrLight
import com.example.ui.theme.SyntaxCommentDark
import com.example.ui.theme.SyntaxCommentLight
import com.example.ui.theme.SyntaxKeywordDark
import com.example.ui.theme.SyntaxKeywordLight
import com.example.ui.theme.SyntaxNumberDark
import com.example.ui.theme.SyntaxNumberLight
import com.example.ui.theme.SyntaxStringDark
import com.example.ui.theme.SyntaxStringLight
import com.example.ui.theme.SyntaxTagDark
import com.example.ui.theme.SyntaxTagLight

object SyntaxHighlighter {
    private val jsKeywords = Regex(
        """\b(const|let|var|function|return|if|else|for|while|do|switch|case|break|continue|new|class|extends|super|this|import|export|from|async|await|try|catch|finally|throw|true|false|null|undefined|typeof|instanceof|of|in)\b"""
    )
    private val cssProps = Regex("""([a-zA-Z\-]+)\s*:""")
    private val htmlTags = Regex("""</?[a-zA-Z][a-zA-Z0-9\-]*|/?\s*>""")
    private val htmlAttrs = Regex("""\s([a-zA-Z\-:]+)(?=\s*=)""")
    private val strings = Regex("""("(\\.|[^"\\])*"|'(\\.|[^'\\])*'|`(\\.|[^`\\])*`)""")
    private val numbers = Regex("""\b\d+(\.\d+)?(px|em|rem|%|vh|vw|deg|ms|s)?\b""")
    private val commentsJsCss = Regex("""(/\*[\s\S]*?\*/|//[^\n]*)""")
    private val commentsHtml = Regex("""<!--[\s\S]*?-->""")

    fun highlight(code: String, language: FileLanguage, isDark: Boolean): AnnotatedString {
        val keywordColor = if (isDark) SyntaxKeywordDark else SyntaxKeywordLight
        val stringColor = if (isDark) SyntaxStringDark else SyntaxStringLight
        val tagColor = if (isDark) SyntaxTagDark else SyntaxTagLight
        val attrColor = if (isDark) SyntaxAttrDark else SyntaxAttrLight
        val commentColor = if (isDark) SyntaxCommentDark else SyntaxCommentLight
        val numberColor = if (isDark) SyntaxNumberDark else SyntaxNumberLight

        return buildAnnotatedString {
            append(code)
            when (language) {
                FileLanguage.HTML, FileLanguage.SVG -> {
                    applyRegex(code, htmlTags, tagColor)
                    applyGroupRegex(code, htmlAttrs, 1, attrColor)
                    applyRegex(code, strings, stringColor)
                    applyRegex(code, commentsHtml, commentColor)
                }
                FileLanguage.CSS -> {
                    applyRegex(code, numbers, numberColor)
                    applyGroupRegex(code, cssProps, 1, attrColor)
                    applyRegex(code, strings, stringColor)
                    applyRegex(code, commentsJsCss, commentColor)
                }
                FileLanguage.JS -> {
                    applyRegex(code, numbers, numberColor)
                    applyRegex(code, jsKeywords, keywordColor)
                    applyRegex(code, strings, stringColor)
                    applyRegex(code, commentsJsCss, commentColor)
                }
                FileLanguage.JSON -> {
                    applyRegex(code, numbers, numberColor)
                    applyRegex(code, Regex("""\b(true|false|null)\b"""), keywordColor)
                    applyRegex(code, strings, stringColor)
                }
                FileLanguage.TEXT -> Unit
            }
        }
    }

    private fun AnnotatedString.Builder.applyRegex(text: String, regex: Regex, color: Color) {
        regex.findAll(text).forEach { match ->
            addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.applyGroupRegex(
        text: String,
        regex: Regex,
        groupIndex: Int,
        color: Color
    ) {
        regex.findAll(text).forEach { match ->
            val group = match.groups[groupIndex] ?: return@forEach
            addStyle(SpanStyle(color = color), group.range.first, group.range.last + 1)
        }
    }
}
