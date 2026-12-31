package com.example.ui.presets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.PresetQrCodec
import com.example.data.PresetShareCodec
import com.example.model.MixPreset
import com.example.model.UiText
import com.example.model.localizedName
import com.example.model.localizedSummaryText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PresetQrDialog(
    preset: MixPreset,
    onDismiss: () -> Unit,
    onEmitMessage: (UiText) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val displayTitle = preset.localizedName()
    val displaySubtitle = preset.localizedSummaryText()
    val brandLabel = stringResource(R.string.app_name)

    var payload by remember(preset.id) { mutableStateOf<String?>(null) }
    var qrBitmap by remember(preset.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var generationFailed by remember(preset.id) { mutableStateOf(false) }
    var isSharing by remember(preset.id) { mutableStateOf(false) }

    LaunchedEffect(preset.id) {
        val result = withContext(Dispatchers.Default) {
            val encoded = PresetShareCodec.encodeQrPayload(listOf(preset)) ?: return@withContext null
            val bmp = runCatching {
                PresetQrCodec.encodeQrBitmap(payload = encoded, sizePx = 560)
            }.getOrNull() ?: return@withContext null
            encoded to bmp
        }
        if (result == null) {
            generationFailed = true
        } else {
            payload = result.first
            qrBitmap = result.second
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.QrCode2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = displayTitle,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.preset_qr_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                        .testTag("preset_qr_image_container")
                ) {
                    AnimatedContent(
                        targetState = Triple(qrBitmap, generationFailed, preset.id),
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.92f))
                                .togetherWith(fadeOut(tween(150)))
                        },
                        label = "qr_preview_transition"
                    ) { (bitmap, failed, _) ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .background(Color.White)
                                .padding(14.dp)
                        ) {
                            when {
                                bitmap != null -> Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = stringResource(R.string.preset_qr_image_cd, displayTitle),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                failed -> Text(
                                    text = stringResource(R.string.preset_qr_unavailable),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF333333),
                                    textAlign = TextAlign.Center
                                )
                                else -> CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    strokeWidth = 3.dp
                                )
                            }
                        }
                    }
                }

                Text(
                    text = displaySubtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                val currentPayload = payload
                if (currentPayload != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Somnia Preset", currentPayload))
                                onEmitMessage(UiText.Resource(R.string.preset_qr_copied))
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preset_qr_copy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.preset_qr_copy_code),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            enabled = !isSharing,
                            onClick = {
                                if (isSharing) return@Button
                                isSharing = true
                                scope.launch {
                                    try {
                                        val shareFile = withContext(Dispatchers.IO) {
                                            val card = PresetQrCodec.encodeQrCardBitmap(
                                                payload = currentPayload,
                                                title = displayTitle,
                                                subtitle = displaySubtitle,
                                                brandLabel = brandLabel
                                            )
                                            val file = PresetQrCodec.writeShareableQrPng(context, card, preset.name)
                                            card.recycle()
                                            file
                                        }
                                        if (shareFile == null) {
                                            onEmitMessage(UiText.Resource(R.string.presets_export_failed))
                                            return@launch
                                        }
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            shareFile
                                        )
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            clipData = ClipData.newRawUri(displayTitle, uri)
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(
                                                    shareIntent,
                                                    context.getString(R.string.preset_qr_share_title)
                                                )
                                            )
                                        }
                                    } finally {
                                        isSharing = false
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preset_qr_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.preset_qr_share_image),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("preset_qr_done_button")
            ) {
                Text(stringResource(R.string.preset_qr_done))
            }
        }
    )
}
