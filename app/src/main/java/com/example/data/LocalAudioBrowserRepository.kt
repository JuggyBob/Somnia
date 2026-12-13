package com.example.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.LocalAudioSortOrder
import com.example.model.LocalAudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalAudioBrowserRepository(private val context: Context) {

    fun requiredAudioPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasAudioReadPermission(): Boolean {
        val permission = requiredAudioPermission()
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadDownloadedAudio(
        query: String = "",
        sortOrder: LocalAudioSortOrder = LocalAudioSortOrder.RECENT_FIRST
    ): Result<List<LocalAudioTrack>> = withContext(Dispatchers.IO) {
        runCatching {
            val tracks = mutableListOf<LocalAudioTrack>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.DATE_ADDED)
                add(MediaStore.Audio.Media.MIME_TYPE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    add(MediaStore.Audio.Media.DATA)
                }
            }.toTypedArray()

            val selectionParts = mutableListOf<String>()
            val selectionArgs = mutableListOf<String>()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                selectionParts.add("${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?")
                selectionArgs.add("%${Environment.DIRECTORY_DOWNLOADS}%")
            } else {
                @Suppress("DEPRECATION")
                selectionParts.add("${MediaStore.Audio.Media.DATA} LIKE ?")
                selectionArgs.add("%/Download/%")
            }

            if (query.isNotBlank()) {
                selectionParts.add("${MediaStore.Audio.Media.DISPLAY_NAME} LIKE ?")
                selectionArgs.add("%${query.trim()}%")
            }

            val sortClause = when (sortOrder) {
                LocalAudioSortOrder.NAME_ASC -> "${MediaStore.Audio.Media.DISPLAY_NAME} COLLATE NOCASE ASC"
                LocalAudioSortOrder.NAME_DESC -> "${MediaStore.Audio.Media.DISPLAY_NAME} COLLATE NOCASE DESC"
                LocalAudioSortOrder.RECENT_FIRST -> "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                LocalAudioSortOrder.OLDEST_FIRST -> "${MediaStore.Audio.Media.DATE_ADDED} ASC"
            }

            context.contentResolver.query(
                collection,
                projection,
                selectionParts.joinToString(" AND "),
                selectionArgs.toTypedArray(),
                sortClause
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val fallbackTrackName by lazy {
                    AppLocaleManager.localizedContext(
                        context,
                        AppLocaleManager.getPersistedLanguage(context)
                    ).getString(R.string.local_audio_default_track_name)
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: fallbackTrackName
                    val durationMs = cursor.getLong(durCol).takeIf { it > 0L }
                    val dateAdded = cursor.getLong(dateCol).takeIf { it > 0L }
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    tracks.add(
                        LocalAudioTrack(
                            uriString = contentUri.toString(),
                            displayName = displayName,
                            durationMs = durationMs,
                            dateAddedSec = dateAdded,
                            isAccessible = true
                        )
                    )
                }
            }
            tracks
        }
    }

    suspend fun inspectPickedUri(uri: Uri): LocalAudioTrack? = withContext(Dispatchers.IO) {
        try {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Non-persistable provider; still readable during active session.
            }

            val localized = AppLocaleManager.localizedContext(
                context,
                AppLocaleManager.getPersistedLanguage(context)
            )
            var displayName = localized.getString(R.string.local_audio_default_picked_name)
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = cursor.getString(idx) ?: displayName
                    }
                }
            }

            var durationMs: Long? = null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                durationMs = durStr?.toLongOrNull()?.takeIf { it > 0L }
            } catch (_: Exception) {
                // Metadata extraction might fail for unusual containers; MediaPlayer check will determine playability.
            } finally {
                runCatching { retriever.release() }
            }

            if (!isUriReadable(uri.toString())) {
                return@withContext null
            }

            LocalAudioTrack(
                uriString = uri.toString(),
                displayName = displayName,
                durationMs = durationMs,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                isAccessible = true
            )
        } catch (_: Exception) {
            null
        }
    }

    fun isUriReadable(uriString: String): Boolean {
        return try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }
}
