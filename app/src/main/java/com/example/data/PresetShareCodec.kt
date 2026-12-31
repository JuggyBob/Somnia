package com.example.data

import com.example.model.AmbientParameters
import com.example.model.BinauralPreset
import com.example.model.BinauralSettings
import com.example.model.MixPreset
import com.example.model.PresetTag
import com.example.model.SoundLayer
import com.example.model.SoundType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

@Serializable
data class ExportedMixLayer(
    val type: String,
    val volume: Float = 0.65f,
    val isMuted: Boolean = false,
    val pan: Float = 0f,
    val breathSync: Boolean = false,
    val binaural: BinauralSettings = BinauralSettings(),
    val ambient: AmbientParameters = AmbientParameters()
)

@Serializable
data class ExportedMixPreset(
    val name: String,
    val tag: String = PresetTag.GENERAL.name,
    val isPinned: Boolean = false,
    val layers: List<ExportedMixLayer> = emptyList()
)

@Serializable
data class ExportedBinauralPreset(
    val name: String,
    val leftHz: Float,
    val rightHz: Float
)

@Serializable
data class SomniaPresetBackup(
    val format: String = FORMAT_ID,
    val version: Int = 1,
    val mixPresets: List<ExportedMixPreset> = emptyList(),
    val binauralPresets: List<ExportedBinauralPreset> = emptyList()
) {
    companion object {
        const val FORMAT_ID = "somnia-presets-v1"
    }
}

data class DecodedPresetImport(
    val mixPresets: List<ExportedMixPreset>,
    val binauralPresets: List<ExportedBinauralPreset>
)

object PresetShareCodec {
    const val QR_PREFIX = "somnia://p1/"
    private const val MAX_QR_ENCODED_CHARS = 8_192
    private const val MAX_DECOMPRESSED_BYTES = 64 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = false
    }

    fun encodeBackup(
        mixPresets: List<MixPreset>,
        binauralPresets: List<BinauralPreset> = emptyList()
    ): String = json.encodeToString(buildBackup(mixPresets, binauralPresets))

    /**
     * Produces a compact, QR-friendly payload (`somnia://p1/<base64url-deflated-json>`)
     * using DEFLATE + URL-safe Base64 without padding so codes stay low-density and scannable.
     * Returns null if there are no shareable (non-local-audio) layers/presets.
     */
    fun encodeQrPayload(
        mixPresets: List<MixPreset>,
        binauralPresets: List<BinauralPreset> = emptyList()
    ): String? {
        val backup = buildBackup(mixPresets, binauralPresets)
        if (backup.mixPresets.isEmpty() && backup.binauralPresets.isEmpty()) return null
        val rawBytes = compactJson.encodeToString(backup).toByteArray(Charsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        val compressed = ByteArrayOutputStream(rawBytes.size)
        try {
            deflater.setInput(rawBytes)
            deflater.finish()
            val buf = ByteArray(1024)
            while (!deflater.finished()) {
                val count = deflater.deflate(buf)
                if (count > 0) compressed.write(buf, 0, count)
            }
        } finally {
            deflater.end()
        }
        val b64 = encodeBase64Url(compressed.toByteArray())
        return "$QR_PREFIX$b64"
    }

    fun decodeQrPayload(payload: String): Result<String> {
        val trimmed = payload.trim()
        if (!trimmed.startsWith(QR_PREFIX)) {
            return Result.failure(IllegalArgumentException("Not a Somnia QR payload"))
        }
        val encoded = trimmed.removePrefix(QR_PREFIX)
        if (encoded.isEmpty() || encoded.length > MAX_QR_ENCODED_CHARS) {
            return Result.failure(IllegalArgumentException("Invalid QR payload size"))
        }
        return runCatching {
            val compressedBytes = decodeBase64Url(encoded)
            val inflater = Inflater()
            val output = ByteArrayOutputStream()
            try {
                inflater.setInput(compressedBytes)
                val buf = ByteArray(1024)
                var total = 0
                while (!inflater.finished()) {
                    val count = inflater.inflate(buf)
                    if (count == 0) {
                        if (inflater.needsInput() || inflater.needsDictionary()) break
                        continue
                    }
                    total += count
                    if (total > MAX_DECOMPRESSED_BYTES) {
                        throw IllegalArgumentException("QR payload exceeds safe size limit")
                    }
                    output.write(buf, 0, count)
                }
            } finally {
                inflater.end()
            }
            output.toString(Charsets.UTF_8.name())
        }
    }

    private fun buildBackup(
        mixPresets: List<MixPreset>,
        binauralPresets: List<BinauralPreset>
    ): SomniaPresetBackup {
        val exportedMixes = mixPresets.mapNotNull { preset ->
            val layers = preset.layers
                .filter { it.type != SoundType.LOCAL_AUDIO }
                .map { layer ->
                    ExportedMixLayer(
                        type = layer.type.name,
                        volume = layer.volume.coerceIn(0f, 1f),
                        isMuted = layer.isMuted,
                        pan = layer.pan.coerceIn(-1f, 1f),
                        breathSync = layer.breathSync,
                        binaural = layer.binaural.clamped(),
                        ambient = AmbientParameters(
                            primary = layer.ambient.primary.coerceIn(0f, 1f),
                            secondary = layer.ambient.secondary.coerceIn(0f, 1f)
                        )
                    )
                }
            if (layers.isEmpty()) null else ExportedMixPreset(
                name = preset.name,
                tag = preset.tag.name,
                isPinned = preset.isPinned,
                layers = layers
            )
        }
        val exportedBinaurals = binauralPresets
            .filterNot { it.isBuiltIn }
            .map {
                val clamped = it.settings.clamped()
                ExportedBinauralPreset(
                    name = it.name,
                    leftHz = clamped.leftHz,
                    rightHz = clamped.rightHz
                )
            }
        return SomniaPresetBackup(
            mixPresets = exportedMixes,
            binauralPresets = exportedBinaurals
        )
    }

    fun decodeBackup(rawInput: String): Result<DecodedPresetImport> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty backup text"))
        }
        val jsonText = if (trimmed.startsWith(QR_PREFIX)) {
            decodeQrPayload(trimmed).getOrElse { return Result.failure(it) }
        } else {
            trimmed
        }
        return runCatching {
            val backup = json.decodeFromString<SomniaPresetBackup>(jsonText)
            if (backup.format != SomniaPresetBackup.FORMAT_ID) {
                throw IllegalArgumentException("Unrecognized preset backup format")
            }
            val validMixes = backup.mixPresets.filter { preset ->
                preset.name.isNotBlank() && preset.layers.any { resolveSoundType(it.type) != null }
            }
            val validBinaurals = backup.binauralPresets.filter { it.name.isNotBlank() }
            if (validMixes.isEmpty() && validBinaurals.isEmpty()) {
                throw IllegalArgumentException("No valid presets in backup")
            }
            DecodedPresetImport(
                mixPresets = validMixes,
                binauralPresets = validBinaurals
            )
        }
    }

    fun toSoundLayers(exported: ExportedMixPreset): List<SoundLayer> {
        return exported.layers.mapNotNull { spec ->
            val type = resolveSoundType(spec.type) ?: return@mapNotNull null
            SoundLayer(
                type = type,
                name = type.defaultName,
                volume = spec.volume.coerceIn(0f, 1f),
                isMuted = spec.isMuted,
                pan = spec.pan.coerceIn(-1f, 1f),
                breathSync = spec.breathSync,
                binaural = spec.binaural.clamped(),
                ambient = AmbientParameters(
                    primary = spec.ambient.primary.coerceIn(0f, 1f),
                    secondary = spec.ambient.secondary.coerceIn(0f, 1f)
                )
            )
        }
    }

    fun resolveTag(rawTag: String): PresetTag =
        PresetTag.entries.firstOrNull { it.name.equals(rawTag, ignoreCase = true) } ?: PresetTag.GENERAL

    private fun resolveSoundType(name: String): SoundType? =
        SoundType.entries.firstOrNull { it.name == name && it != SoundType.LOCAL_AUDIO }

    private const val B64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private val B64_DECODE = IntArray(128) { -1 }.apply {
        for (i in B64_ALPHABET.indices) {
            this[B64_ALPHABET[i].code] = i
        }
        // Tolerate standard Base64 '+' and '/' if ever entered.
        this['+'.code] = 62
        this['/'.code] = 63
    }

    internal fun encodeBase64Url(input: ByteArray): String {
        val sb = StringBuilder((input.size * 4 + 2) / 3)
        var i = 0
        while (i < input.size) {
            val b0 = input[i++].toInt() and 0xFF
            val hasB1 = i < input.size
            val b1 = if (hasB1) input[i++].toInt() and 0xFF else 0
            val hasB2 = i < input.size
            val b2 = if (hasB2) input[i++].toInt() and 0xFF else 0

            sb.append(B64_ALPHABET[b0 ushr 2])
            sb.append(B64_ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) {
                sb.append(B64_ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            }
            if (hasB2) {
                sb.append(B64_ALPHABET[b2 and 0x3F])
            }
        }
        return sb.toString()
    }

    internal fun decodeBase64Url(input: String): ByteArray {
        val clean = input.trimEnd('=')
        if (clean.isEmpty()) return ByteArray(0)
        if (clean.length % 4 == 1) throw IllegalArgumentException("Invalid Base64URL length")
        val outLen = (clean.length * 3) / 4
        val out = ByteArray(outLen)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = decodeChar(clean[i++])
            val c1 = decodeChar(clean[i++])
            val hasC2 = i < clean.length
            val c2 = if (hasC2) decodeChar(clean[i++]) else 0
            val hasC3 = i < clean.length
            val c3 = if (hasC3) decodeChar(clean[i++]) else 0

            out[outIdx++] = ((c0 shl 2) or (c1 ushr 4)).toByte()
            if (hasC2 && outIdx < outLen) {
                out[outIdx++] = (((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte()
            }
            if (hasC3 && outIdx < outLen) {
                out[outIdx++] = (((c2 and 0x03) shl 6) or c3).toByte()
            }
        }
        return out
    }

    private fun decodeChar(ch: Char): Int {
        val code = ch.code
        val value = if (code < B64_DECODE.size) B64_DECODE[code] else -1
        if (value < 0) throw IllegalArgumentException("Invalid Base64URL character")
        return value
    }
}
