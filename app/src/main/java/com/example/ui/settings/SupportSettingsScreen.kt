package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R

object SupportLinks {
    const val MAIN_YOUTUBE = "https://www.youtube.com/@juggybob"
    const val CODING_YOUTUBE = "https://www.youtube.com/@JuggyCode"
    const val GITHUB = "https://github.com/JuggyBob"
    const val WEBSITE = "https://juggybob.github.io"
}

private data class SupportLinkEntry(
    val titleRes: Int,
    val url: String,
    val displayHost: String,
    val icon: ImageVector,
    val testTag: String
)

private val SupportEntries = listOf(
    SupportLinkEntry(
        titleRes = R.string.support_main_youtube,
        url = SupportLinks.MAIN_YOUTUBE,
        displayHost = "youtube.com/@juggybob",
        icon = Icons.Rounded.PlayCircleOutline,
        testTag = "support_link_main_youtube"
    ),
    SupportLinkEntry(
        titleRes = R.string.support_coding_youtube,
        url = SupportLinks.CODING_YOUTUBE,
        displayHost = "youtube.com/@JuggyCode",
        icon = Icons.Rounded.Terminal,
        testTag = "support_link_coding_youtube"
    ),
    SupportLinkEntry(
        titleRes = R.string.support_github,
        url = SupportLinks.GITHUB,
        displayHost = "github.com/JuggyBob",
        icon = Icons.Rounded.Code,
        testTag = "support_link_github"
    ),
    SupportLinkEntry(
        titleRes = R.string.support_website,
        url = SupportLinks.WEBSITE,
        displayHost = "juggybob.github.io",
        icon = Icons.Rounded.Public,
        testTag = "support_link_website"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportSettingsScreen(
    onBack: () -> Unit,
    onLinkError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fallbackError = stringResource(R.string.support_open_link_error)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_support)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("support_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .testTag("support_links_list")
            ) {
                item(key = "support_intro") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_support_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                items(
                    items = SupportEntries,
                    key = { it.url }
                ) { entry ->
                    val label = stringResource(entry.titleRes)
                    SupportLinkRow(
                        label = label,
                        subtitle = entry.displayHost,
                        icon = entry.icon,
                        testTag = entry.testTag,
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(entry.url)).apply {
                                addCategory(Intent.CATEGORY_BROWSABLE)
                            }
                            runCatching {
                                context.startActivity(intent)
                            }.onFailure {
                                onLinkError(fallbackError)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportLinkRow(
    label: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val openLabelCd = stringResource(R.string.support_open_label_cd, label)
    val openExternalCd = stringResource(R.string.support_open_external_cd, label, subtitle)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = openLabelCd,
                    onClick = onClick
                )
                .semantics {
                    contentDescription = openExternalCd
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
