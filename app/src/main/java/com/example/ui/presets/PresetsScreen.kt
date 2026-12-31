package com.example.ui.presets

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PresetQrCodec
import com.example.model.MixPreset
import com.example.model.PresetTag
import com.example.model.UiText
import com.example.model.localizedName
import com.example.model.localizedSummaryText
import com.example.ui.components.SavePresetDialog
import com.example.ui.components.presetTagLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsScreen(
    uiState: PresetsUiState,
    onSelectTagFilter: (PresetTag?) -> Unit,
    onLoadPreset: (MixPreset) -> Unit,
    onSaveCurrentMix: (String, PresetTag) -> Unit,
    onRenamePreset: (MixPreset, String) -> Unit,
    onUpdatePresetTag: (MixPreset, PresetTag) -> Unit,
    onTogglePinned: (MixPreset) -> Unit,
    onDeletePreset: (MixPreset) -> Unit,
    onBuildBackupJson: suspend (MixPreset?) -> String,
    onImportBackupJson: (String) -> Unit,
    onEmitMessage: (UiText) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showSaveDialog by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var presetToRename by remember { mutableStateOf<MixPreset?>(null) }
    var presetToTag by remember { mutableStateOf<MixPreset?>(null) }
    var presetToDelete by remember { mutableStateOf<MixPreset?>(null) }
    var presetForQr by remember { mutableStateOf<MixPreset?>(null) }

    val qrImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decodedText = withContext(Dispatchers.IO) {
                PresetQrCodec.decodeQrFromUri(context, uri)
            }
            if (decodedText.isNullOrBlank()) {
                onEmitMessage(UiText.Resource(R.string.preset_qr_not_found))
            } else {
                showImportDialog = false
                onImportBackupJson(decodedText)
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val payload = onBuildBackupJson(null)
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Null output stream")
                }.isSuccess
            }
            onEmitMessage(
                UiText.Resource(
                    if (saved) R.string.presets_export_saved else R.string.presets_export_failed
                )
            )
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                }.getOrNull()
            }
            if (raw.isNullOrBlank()) {
                onEmitMessage(UiText.Resource(R.string.presets_import_invalid))
            } else {
                showImportDialog = false
                onImportBackupJson(raw)
            }
        }
    }

    fun shareJson(singlePreset: MixPreset? = null) {
        scope.launch {
            val payload = onBuildBackupJson(singlePreset)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.presets_share_subject))
                putExtra(Intent.EXTRA_TEXT, payload)
            }
            runCatching {
                context.startActivity(
                    Intent.createChooser(intent, context.getString(R.string.presets_share_title))
                )
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.presets_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            actions = {
                if (uiState.canSaveCurrentMix) {
                    FilledTonalButton(
                        onClick = { showSaveDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("presets_save_current_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.presets_save_mix_short))
                    }
                }
                Box {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        modifier = Modifier.testTag("presets_backup_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.presets_backup_menu_cd)
                        )
                    }
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.presets_export_file)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null)
                            },
                            onClick = {
                                overflowExpanded = false
                                exportFileLauncher.launch("somnia-presets.json")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.presets_share_backup)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Share, contentDescription = null)
                            },
                            onClick = {
                                overflowExpanded = false
                                shareJson(null)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.presets_import_action)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null)
                            },
                            onClick = {
                                overflowExpanded = false
                                showImportDialog = true
                            }
                        )
                    }
                }
            }
        )

        val navBottomInset = WindowInsets.navigationBars
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues()
            .calculateBottomPadding()

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.End))
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp)
                ) {
                    FilterChip(
                        selected = uiState.selectedTagFilter == null,
                        onClick = { onSelectTagFilter(null) },
                        label = { Text(stringResource(R.string.presets_filter_all)) },
                        modifier = Modifier.testTag("preset_filter_all")
                    )
                    listOf(PresetTag.SLEEP, PresetTag.STUDY, PresetTag.RELAX, PresetTag.GENERAL).forEach { tag ->
                        FilterChip(
                            selected = uiState.selectedTagFilter == tag,
                            onClick = {
                                onSelectTagFilter(if (uiState.selectedTagFilter == tag) null else tag)
                            },
                            label = { Text(presetTagLabel(tag)) },
                            modifier = Modifier.testTag("preset_filter_${tag.name.lowercase()}")
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(top = 2.dp, bottom = 104.dp + navBottomInset),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("presets_list")
                ) {
                    if (uiState.builtInPresets.isNotEmpty()) {
                        item(key = "header_builtin") {
                            SectionHeading(title = stringResource(R.string.presets_builtin))
                        }

                        items(
                            items = uiState.builtInPresets,
                            key = { it.id }
                        ) { preset ->
                            PresetCard(
                                preset = preset,
                                isActive = preset.id == uiState.activePresetId,
                                onLoad = { onLoadPreset(preset) },
                                onTogglePin = { onTogglePinned(preset) },
                                onShareQr = { presetForQr = preset },
                                onShare = { shareJson(preset) },
                                onEditTag = null,
                                onRename = null,
                                onDelete = null
                            )
                        }
                    }

                    item(key = "header_yours") {
                        if (uiState.builtInPresets.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        SectionHeading(title = stringResource(R.string.presets_yours))
                    }

                    if (uiState.userPresets.isEmpty()) {
                        item(key = "empty_user_presets") {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(
                                        if (uiState.selectedTagFilter != null) {
                                            R.string.presets_empty_filtered
                                        } else {
                                            R.string.presets_empty
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(
                            items = uiState.userPresets,
                            key = { it.id }
                        ) { preset ->
                            PresetCard(
                                preset = preset,
                                isActive = preset.id == uiState.activePresetId,
                                onLoad = { onLoadPreset(preset) },
                                onTogglePin = { onTogglePinned(preset) },
                                onShareQr = { presetForQr = preset },
                                onShare = { shareJson(preset) },
                                onEditTag = { presetToTag = preset },
                                onRename = { presetToRename = preset },
                                onDelete = { presetToDelete = preset }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SavePresetDialog(
            initialName = "",
            initialTag = uiState.selectedTagFilter ?: PresetTag.GENERAL,
            onDismiss = { showSaveDialog = false },
            onConfirm = { name ->
                showSaveDialog = false
                onSaveCurrentMix(name, PresetTag.GENERAL)
            },
            onConfirmWithTag = { name, tag ->
                showSaveDialog = false
                onSaveCurrentMix(name, tag)
            }
        )
    }

    presetToRename?.let { target ->
        SavePresetDialog(
            initialName = target.name,
            title = stringResource(R.string.presets_rename_dialog_title),
            confirmLabel = stringResource(R.string.presets_save),
            onDismiss = { presetToRename = null },
            onConfirm = { newName ->
                presetToRename = null
                onRenamePreset(target, newName)
            }
        )
    }

    presetToTag?.let { target ->
        AlertDialog(
            onDismissRequest = { presetToTag = null },
            title = { Text(stringResource(R.string.presets_change_tag_title)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    PresetTag.entries.forEach { tag ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    presetToTag = null
                                    onUpdatePresetTag(target, tag)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                        ) {
                            RadioButton(
                                selected = target.tag == tag,
                                onClick = {
                                    presetToTag = null
                                    onUpdatePresetTag(target, tag)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = presetTagLabel(tag),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { presetToTag = null }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    presetToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { presetToDelete = null },
            title = { Text(stringResource(R.string.presets_delete_dialog_title)) },
            text = {
                Text(stringResource(R.string.presets_delete_dialog_body, target.localizedName()))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        presetToDelete = null
                        onDeletePreset(target)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_preset_button")
                ) {
                    Text(stringResource(R.string.presets_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { presetToDelete = null }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(stringResource(R.string.presets_import_dialog_title)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.presets_import_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            qrImagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_presets_scan_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.preset_qr_scan_photo))
                    }
                    OutlinedButton(
                        onClick = { importFileLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.presets_import_pick_file))
                    }
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        label = { Text(stringResource(R.string.presets_import_paste_label)) },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_presets_json_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showImportDialog = false
                        onImportBackupJson(jsonInput)
                    },
                    enabled = jsonInput.isNotBlank(),
                    modifier = Modifier.testTag("confirm_import_presets_button")
                ) {
                    Text(stringResource(R.string.presets_import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    presetForQr?.let { target ->
        PresetQrDialog(
            preset = target,
            onDismiss = { presetForQr = null },
            onEmitMessage = onEmitMessage
        )
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    )
}

@Composable
private fun PresetCard(
    preset: MixPreset,
    isActive: Boolean,
    onLoad: () -> Unit,
    onTogglePin: () -> Unit,
    onShareQr: () -> Unit,
    onShare: () -> Unit,
    onEditTag: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_card_${preset.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onLoad)
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (preset.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = stringResource(R.string.presets_pinned_badge),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = preset.localizedName(),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (preset.tag != PresetTag.GENERAL) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = presetTagLabel(preset.tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isActive) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = stringResource(R.string.presets_loaded_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = preset.localizedSummaryText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            FilledTonalButton(
                onClick = onLoad,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("load_preset_${preset.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.presets_load))
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("preset_menu_${preset.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.presets_options_cd, preset.localizedName())
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (preset.isPinned) R.string.presets_unpin else R.string.presets_pin
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.PushPin, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.preset_qr_menu_item)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onShareQr()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.presets_share_single)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                    if (!preset.isBuiltIn && onEditTag != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.presets_change_tag)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Label, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onEditTag()
                            }
                        )
                    }
                    if (!preset.isBuiltIn && onRename != null && onDelete != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.presets_rename)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.presets_delete)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}
