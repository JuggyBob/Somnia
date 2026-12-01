package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppReleaseInfo
import com.example.ui.theme.JetBrainsMonoFamily

private val MARKDOWN_LINK_OR_URL_REGEX =
    Regex("""\[([^\]]+)]\((https?://[^)\s]+)\)|(https?://[^\s<>()]+)""")

@Composable
fun UpdateReleaseDialog(
    release: AppReleaseInfo,
    currentVersionName: String,
    onInstallUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val headingColor = MaterialTheme.colorScheme.onSurface
    val bodyColor = MaterialTheme.colorScheme.onSurfaceVariant
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest

    val formattedNotes = remember(release.releaseNotes, headingColor, bodyColor, linkColor, codeBg) {
        if (release.releaseNotes.isBlank()) {
            null
        } else {
            formatReleaseNotesAnnotatedString(
                markdown = release.releaseNotes,
                headingColor = headingColor,
                bodyColor = bodyColor,
                linkColor = linkColor,
                codeBackground = codeBg
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = release.title.ifBlank { stringResource(R.string.updates_dialog_title) },
                    style = MaterialTheme.typography.headlineSmall
                )
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(
                            R.string.updates_dialog_version_badge,
                            release.versionTag,
                            currentVersionName
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (formattedNotes != null) {
                    Text(
                        text = formattedNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("update_release_notes_text")
                    )
                } else {
                    Text(
                        text = stringResource(R.string.updates_dialog_no_notes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onInstallUpdate,
                modifier = Modifier.testTag("update_install_button")
            ) {
                Text(stringResource(R.string.updates_dialog_install))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("update_later_button")
            ) {
                Text(stringResource(R.string.updates_dialog_later))
            }
        }
    )
}

internal fun formatReleaseNotesAnnotatedString(
    markdown: String,
    headingColor: Color,
    bodyColor: Color,
    linkColor: Color,
    codeBackground: Color
): AnnotatedString = buildAnnotatedString {
    val lines = markdown.replace("\r\n", "\n").lines()
    var firstBlock = true

    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) {
            continue
        }

        if (!firstBlock) {
            append('\n')
        }

        val headingMatch = Regex("^(#{1,3})\\s+(.+)$").find(trimmed)
        if (headingMatch != null) {
            if (!firstBlock) {
                append('\n')
            }
            val level = headingMatch.groupValues[1].length
            val headingText = headingMatch.groupValues[2].trim()
            val fontSize = when (level) {
                1 -> 17.sp
                2 -> 15.5.sp
                else -> 14.5.sp
            }
            withStyle(
                SpanStyle(
                    color = headingColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = fontSize
                )
            ) {
                appendInlineMarkdown(
                    text = headingText,
                    linkColor = linkColor,
                    codeBackground = codeBackground
                )
            }
            firstBlock = false
            continue
        }

        val bulletMatch = Regex("^([-*•])\\s+(.+)$").find(trimmed)
        if (bulletMatch != null) {
            withStyle(SpanStyle(color = bodyColor)) {
                append("•  ")
                appendInlineMarkdown(
                    text = bulletMatch.groupValues[2].trim(),
                    linkColor = linkColor,
                    codeBackground = codeBackground
                )
            }
            firstBlock = false
            continue
        }

        val numberedMatch = Regex("^(\\d+[.)])\\s+(.+)$").find(trimmed)
        if (numberedMatch != null) {
            withStyle(SpanStyle(color = bodyColor)) {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = headingColor)) {
                    append(numberedMatch.groupValues[1])
                    append(' ')
                }
                appendInlineMarkdown(
                    text = numberedMatch.groupValues[2].trim(),
                    linkColor = linkColor,
                    codeBackground = codeBackground
                )
            }
            firstBlock = false
            continue
        }

        withStyle(SpanStyle(color = bodyColor)) {
            appendInlineMarkdown(
                text = trimmed,
                linkColor = linkColor,
                codeBackground = codeBackground
            )
        }
        firstBlock = false
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    linkColor: Color,
    codeBackground: Color
) {
    var cursor = 0
    val matches = MARKDOWN_LINK_OR_URL_REGEX.findAll(text)
    for (match in matches) {
        if (match.range.first > cursor) {
            appendStyledPlainSegment(text.substring(cursor, match.range.first), codeBackground)
        }

        val markdownLabel = match.groups[1]?.value
        val markdownUrl = match.groups[2]?.value
        val bareUrl = match.groups[3]?.value

        if (markdownLabel != null && markdownUrl != null) {
            appendUrlSpan(label = markdownLabel, url = markdownUrl, linkColor = linkColor)
        } else if (bareUrl != null) {
            val cleanedUrl = bareUrl.trimEnd('.', ',', ';', ')', ']')
            val trailing = bareUrl.substring(cleanedUrl.length)
            appendUrlSpan(label = cleanedUrl, url = cleanedUrl, linkColor = linkColor)
            if (trailing.isNotEmpty()) {
                append(trailing)
            }
        }
        cursor = match.range.last + 1
    }

    if (cursor < text.length) {
        appendStyledPlainSegment(text.substring(cursor), codeBackground)
    }
}

private fun AnnotatedString.Builder.appendUrlSpan(
    label: String,
    url: String,
    linkColor: Color
) {
    val safeUrl = url.takeIf {
        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
    }
    if (safeUrl == null) {
        append(label)
        return
    }
    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            fontWeight = FontWeight.Medium,
            textDecoration = TextDecoration.Underline
        )
    )
    pushLink(LinkAnnotation.Url(url = safeUrl, styles = linkStyle))
    append(label)
    pop()
}

private fun AnnotatedString.Builder.appendStyledPlainSegment(
    segment: String,
    codeBackground: Color
) {
    val tokenRegex = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    var cursor = 0
    for (match in tokenRegex.findAll(segment)) {
        if (match.range.first > cursor) {
            append(segment.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                withStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMonoFamily,
                        background = codeBackground
                    )
                ) {
                    append(token.substring(1, token.length - 1))
                }
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < segment.length) {
        append(segment.substring(cursor))
    }
}
