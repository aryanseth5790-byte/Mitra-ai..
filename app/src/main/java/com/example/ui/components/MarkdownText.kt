package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay

private sealed interface ContentBlock {
    data class TextBlock(val text: String) : ContentBlock
    data class CodeBlock(val language: String, val code: String) : ContentBlock
}

@Composable
fun FormattedAiMessage(
    text: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(text) { parseCodeBlocks(text) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is ContentBlock.TextBlock -> {
                    val trimmed = block.text.trim()
                    if (trimmed.isNotEmpty()) {
                        MarkdownProseBlock(trimmed)
                    }
                }
                is ContentBlock.CodeBlock -> CodeBlockCard(block.language, block.code)
            }
        }
    }
}

@Composable
private fun MarkdownProseBlock(text: String) {
    val lines = remember(text) { text.lines() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { rawLine ->
            val line = rawLine.trimEnd()
            when {
                line.isBlank() -> Unit
                line.startsWith("### ") -> Text(
                    text = buildInlineAnnotated(line.removePrefix("### ")),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                line.startsWith("## ") || line.startsWith("# ") -> Text(
                    text = buildInlineAnnotated(line.trimStart('#').trim()),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                    val bulletContent = line.trimStart().drop(2)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = buildInlineAnnotated(bulletContent),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> Text(
                    text = buildInlineAnnotated(line),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CodeBlockCard(language: String, code: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.ifBlank { "code" }.lowercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.secondary
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    }
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = if (copied) "Copied code" else "Copy code",
                        tint = if (copied) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = code.trimEnd(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp)
            )
        }
    }
}

private fun parseCodeBlocks(input: String): List<ContentBlock> {
    val result = mutableListOf<ContentBlock>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\n?([\\s\\S]*?)```")
    var cursor = 0
    regex.findAll(input).forEach { match ->
        if (match.range.first > cursor) {
            result.add(ContentBlock.TextBlock(input.substring(cursor, match.range.first)))
        }
        result.add(
            ContentBlock.CodeBlock(
                language = match.groupValues[1],
                code = match.groupValues[2]
            )
        )
        cursor = match.range.last + 1
    }
    if (cursor < input.length) {
        result.add(ContentBlock.TextBlock(input.substring(cursor)))
    }
    return result
}

private val INLINE_TOKEN_REGEX = Regex("(\\*\\*[^*]+\\*\\*|`[^`]+`|\\*[^*]+\\*)")

@Composable
private fun buildInlineAnnotated(text: String): AnnotatedString {
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val codeColor = MaterialTheme.colorScheme.secondary
    val boldColor = MaterialTheme.colorScheme.onSurface
    return remember(text, codeBg, codeColor, boldColor) {
        buildAnnotatedString {
            var lastIndex = 0
            INLINE_TOKEN_REGEX.findAll(text).forEach { match ->
                if (match.range.first > lastIndex) {
                    append(text.substring(lastIndex, match.range.first))
                }
                val token = match.value
                when {
                    token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor))
                        append(token.substring(2, token.length - 2))
                        pop()
                    }
                    token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                        pushStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMono,
                                background = codeBg,
                                color = codeColor,
                                fontSize = 13.5.sp
                            )
                        )
                        append(" ${token.substring(1, token.length - 1)} ")
                        pop()
                    }
                    token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                        append(token.substring(1, token.length - 1))
                        pop()
                    }
                    else -> append(token)
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < text.length) {
                append(text.substring(lastIndex))
            }
        }
    }
}
