package com.example.boot

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

enum class BootMediaType {
    IMAGE,
    VIDEO
}

enum class BootScaleMode {
    CROP,
    FIT
}

enum class BootFinishMode {
    FIXED_TIME,
    ON_APP_LOADED,
    WAIT_BOTH,
    VIDEO_COMPLETE;

    companion object {
        fun fromRaw(raw: String): BootFinishMode {
            return when (raw.trim().lowercase()) {
                "on_app_loaded", "on_loaded", "until_loaded", "loaded", "close_on_load" -> ON_APP_LOADED
                "wait_both", "both", "after_both" -> WAIT_BOTH
                "video_complete", "media_end", "until_end", "full" -> VIDEO_COMPLETE
                else -> FIXED_TIME
            }
        }
    }
}

data class BootStepSpec(
    val type: BootMediaType,
    val fileName: String,
    val durationMs: Long,
    val loop: Boolean,
    val muted: Boolean,
    val scale: BootScaleMode
)

data class BootConfig(
    val enabled: Boolean = false,
    val finishMode: BootFinishMode = BootFinishMode.FIXED_TIME,
    val backgroundColorArgb: Int = 0xFF141619.toInt(),
    val allowSkip: Boolean = false,
    val fadeOutMs: Int = 220,
    val steps: List<BootStepSpec> = emptyList()
)

data class ResolvedBootStep(
    val spec: BootStepSpec,
    val localFilePath: String
)

data class ResolvedBootPlan(
    val config: BootConfig = BootConfig(),
    val steps: List<ResolvedBootStep> = emptyList()
) {
    val isActive: Boolean
        get() = config.enabled && steps.isNotEmpty()
}

object BootLoadingManager {

    private const val FOLDER_NAME = "Boot Loading Screen"
    private const val CONFIG_FILE_NAME = "boot.txt"

    fun peekEnabled(context: Context): Boolean {
        val rawText = readConfigText(context) ?: return false
        val cfg = parseConfig(rawText)
        return cfg.enabled && cfg.steps.isNotEmpty()
    }

    suspend fun loadPlan(context: Context): ResolvedBootPlan = withContext(Dispatchers.IO) {
        val rawText = readConfigText(context) ?: return@withContext ResolvedBootPlan()
        val config = parseConfig(rawText)
        if (!config.enabled || config.steps.isEmpty()) {
            return@withContext ResolvedBootPlan(config = config, steps = emptyList())
        }

        val resolvedSteps = config.steps.mapNotNull { spec ->
            val extractedPath = extractMediaToCache(context, spec.fileName)
            if (extractedPath != null) {
                ResolvedBootStep(spec = spec, localFilePath = extractedPath)
            } else {
                null
            }
        }

        ResolvedBootPlan(config = config, steps = resolvedSteps)
    }

    private fun readConfigText(context: Context): String? {
        val apkPath = context.applicationInfo?.sourceDir
        if (!apkPath.isNullOrBlank()) {
            try {
                ZipFile(apkPath).use { zip ->
                    val entry = findZipEntryCaseInsensitive(zip, "$FOLDER_NAME/$CONFIG_FILE_NAME")
                        ?: findZipEntryCaseInsensitive(zip, "assets/$FOLDER_NAME/$CONFIG_FILE_NAME")
                    if (entry != null) {
                        return zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    }
                }
            } catch (_: Exception) {
            }
        }

        try {
            val assetList = context.assets.list(FOLDER_NAME).orEmpty()
            val matchedAsset = assetList.firstOrNull { it.equals(CONFIG_FILE_NAME, ignoreCase = true) }
            if (matchedAsset != null) {
                return context.assets.open("$FOLDER_NAME/$matchedAsset")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            }
        } catch (_: Exception) {
        }

        try {
            val resourceStream = BootLoadingManager::class.java.classLoader
                ?.getResourceAsStream("$FOLDER_NAME/$CONFIG_FILE_NAME")
                ?: BootLoadingManager::class.java.classLoader
                    ?.getResourceAsStream("$FOLDER_NAME/Boot.txt")
            if (resourceStream != null) {
                return resourceStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } catch (_: Exception) {
        }

        return null
    }

    private fun extractMediaToCache(context: Context, rawFileName: String): String? {
        val cleanName = rawFileName.trim().trimStart('/', '\\')
        if (cleanName.isBlank()) return null

        val cacheDir = File(context.cacheDir, "boot_loading_media").apply {
            if (!exists()) mkdirs()
        }
        val safeName = cleanName.replace(Regex("[^a-zA-Z0-9._\\-\\u4e00-\\u9fa5]"), "_")
        val targetFile = File(cacheDir, safeName)
        val metaFile = File(cacheDir, "$safeName.meta")

        val apkPath = context.applicationInfo?.sourceDir
        if (!apkPath.isNullOrBlank()) {
            try {
                ZipFile(apkPath).use { zip ->
                    val entry = findZipEntryCaseInsensitive(zip, "$FOLDER_NAME/$cleanName")
                        ?: findZipEntryCaseInsensitive(zip, "assets/$FOLDER_NAME/$cleanName")
                    if (entry != null && !entry.isDirectory) {
                        val stamp = "${entry.size}:${entry.crc}:${entry.time}"
                        if (targetFile.exists() && targetFile.length() == entry.size &&
                            metaFile.exists() && runCatching { metaFile.readText() }.getOrNull() == stamp
                        ) {
                            return targetFile.absolutePath
                        }
                        zip.getInputStream(entry).use { input ->
                            writeStreamToFile(input, targetFile)
                        }
                        runCatching { metaFile.writeText(stamp) }
                        if (targetFile.exists() && targetFile.length() > 0L) {
                            return targetFile.absolutePath
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        try {
            val assetList = context.assets.list(FOLDER_NAME).orEmpty()
            val matchedAsset = assetList.firstOrNull { it.equals(cleanName, ignoreCase = true) }
            if (matchedAsset != null) {
                context.assets.open("$FOLDER_NAME/$matchedAsset").use { input ->
                    writeStreamToFile(input, targetFile)
                }
                if (targetFile.exists() && targetFile.length() > 0L) {
                    return targetFile.absolutePath
                }
            }
        } catch (_: Exception) {
        }

        try {
            val resStream = BootLoadingManager::class.java.classLoader
                ?.getResourceAsStream("$FOLDER_NAME/$cleanName")
            if (resStream != null) {
                resStream.use { input ->
                    writeStreamToFile(input, targetFile)
                }
                if (targetFile.exists() && targetFile.length() > 0L) {
                    return targetFile.absolutePath
                }
            }
        } catch (_: Exception) {
        }

        return null
    }

    private fun writeStreamToFile(input: InputStream, targetFile: File) {
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        tempFile.outputStream().use { output ->
            input.copyTo(output, bufferSize = 16 * 1024)
        }
        if (targetFile.exists()) {
            targetFile.delete()
        }
        tempFile.renameTo(targetFile)
    }

    private fun findZipEntryCaseInsensitive(zip: ZipFile, exactPath: String): ZipEntry? {
        zip.getEntry(exactPath)?.let { return it }
        val targetLower = exactPath.lowercase()
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (entry.name.equals(targetLower, ignoreCase = true)) {
                return entry
            }
        }
        return null
    }

    fun parseConfig(rawText: String): BootConfig {
        var enabled = false
        var finishMode = BootFinishMode.FIXED_TIME
        var bgColor = 0xFF141619.toInt()
        var allowSkip = false
        var fadeOutMs = 220
        val steps = mutableListOf<BootStepSpec>()

        var fallbackImageFile = ""
        var fallbackImageDurationMs = 2500L
        var fallbackVideoFile = ""
        var fallbackVideoDurationMs = 0L
        var fallbackOrder = "image_then_video"

        rawText.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() ||
                trimmed.startsWith("#") ||
                trimmed.startsWith(";") ||
                trimmed.startsWith("//")
            ) {
                return@forEach
            }

            val sepIdx = trimmed.indexOf('=')
            if (sepIdx <= 0) return@forEach

            val key = trimmed.substring(0, sepIdx).trim().lowercase()
            val value = trimmed.substring(sepIdx + 1).trim()

            when (key) {
                "enabled", "enable" -> {
                    enabled = parseBoolean(value, false)
                }
                "finish_mode", "end_mode", "mode" -> {
                    finishMode = BootFinishMode.fromRaw(value)
                }
                "bg_color", "background_color", "background" -> {
                    bgColor = parseHexColor(value, bgColor)
                }
                "allow_skip", "skippable", "click_to_skip" -> {
                    allowSkip = parseBoolean(value, false)
                }
                "fade_out_ms", "fade_ms" -> {
                    fadeOutMs = value.toIntOrNull()?.coerceIn(0, 2000) ?: 220
                }
                "step", "item", "play" -> {
                    parseStructuredStep(value)?.let { steps.add(it) }
                }
                "image" -> {
                    parseShorthandStep(BootMediaType.IMAGE, value)?.let { steps.add(it) }
                }
                "video" -> {
                    parseShorthandStep(BootMediaType.VIDEO, value)?.let { steps.add(it) }
                }
                "image_file" -> {
                    fallbackImageFile = value
                }
                "image_duration", "image_time" -> {
                    fallbackImageDurationMs = parseDurationMs(value, 2500L)
                }
                "video_file" -> {
                    fallbackVideoFile = value
                }
                "video_duration", "video_time" -> {
                    fallbackVideoDurationMs = parseDurationMs(value, 0L)
                }
                "order", "sequence" -> {
                    fallbackOrder = value.lowercase()
                }
            }
        }

        if (steps.isEmpty()) {
            val imgStep = fallbackImageFile.takeIf { it.isNotBlank() }?.let {
                BootStepSpec(
                    type = BootMediaType.IMAGE,
                    fileName = it,
                    durationMs = fallbackImageDurationMs,
                    loop = false,
                    muted = true,
                    scale = BootScaleMode.CROP
                )
            }
            val vidStep = fallbackVideoFile.takeIf { it.isNotBlank() }?.let {
                BootStepSpec(
                    type = BootMediaType.VIDEO,
                    fileName = it,
                    durationMs = fallbackVideoDurationMs,
                    loop = false,
                    muted = true,
                    scale = BootScaleMode.CROP
                )
            }
            when (fallbackOrder) {
                "video_then_image", "video_image" -> {
                    vidStep?.let { steps.add(it) }
                    imgStep?.let { steps.add(it) }
                }
                "image_only" -> {
                    imgStep?.let { steps.add(it) }
                }
                "video_only" -> {
                    vidStep?.let { steps.add(it) }
                }
                else -> {
                    imgStep?.let { steps.add(it) }
                    vidStep?.let { steps.add(it) }
                }
            }
        }

        return BootConfig(
            enabled = enabled,
            finishMode = finishMode,
            backgroundColorArgb = bgColor,
            allowSkip = allowSkip,
            fadeOutMs = fadeOutMs,
            steps = steps
        )
    }

    private fun parseStructuredStep(raw: String): BootStepSpec? {
        val parts = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        var type: BootMediaType? = null
        var fileName = ""
        var durationRaw: String? = null
        var loop = false
        var muted = true
        var scale = BootScaleMode.CROP

        for (part in parts) {
            val kvSep = part.indexOf(':')
            val eqSep = part.indexOf('=')
            val splitAt = when {
                kvSep > 0 && (eqSep < 0 || kvSep < eqSep) -> kvSep
                eqSep > 0 -> eqSep
                else -> -1
            }
            if (splitAt > 0) {
                val k = part.substring(0, splitAt).trim().lowercase()
                val v = part.substring(splitAt + 1).trim()
                when (k) {
                    "type" -> type = when (v.lowercase()) {
                        "video", "mp4" -> BootMediaType.VIDEO
                        "image", "img", "pic", "photo" -> BootMediaType.IMAGE
                        else -> type
                    }
                    "file", "src", "name", "path" -> fileName = v
                    "duration", "time", "ms" -> durationRaw = v
                    "loop" -> loop = parseBoolean(v, false)
                    "muted", "mute" -> muted = parseBoolean(v, true)
                    "scale", "fit" -> scale = parseScaleMode(v)
                }
            }
        }

        if (fileName.isBlank()) return null
        val resolvedType = type ?: inferMediaTypeFromExtension(fileName)
        val defaultDuration = if (resolvedType == BootMediaType.IMAGE) 2500L else 0L
        val durationMs = durationRaw?.let { parseDurationMs(it, defaultDuration) } ?: defaultDuration

        return BootStepSpec(
            type = resolvedType,
            fileName = fileName,
            durationMs = durationMs,
            loop = loop,
            muted = muted,
            scale = scale
        )
    }

    private fun parseShorthandStep(type: BootMediaType, raw: String): BootStepSpec? {
        val parts = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        var fileName = ""
        var durationMs = if (type == BootMediaType.IMAGE) 2500L else 0L
        var loop = false
        var muted = true
        var scale = BootScaleMode.CROP

        parts.forEachIndexed { idx, part ->
            val kvSep = part.indexOf(':')
            if (kvSep > 0) {
                val k = part.substring(0, kvSep).trim().lowercase()
                val v = part.substring(kvSep + 1).trim()
                when (k) {
                    "file", "src", "name" -> fileName = v
                    "duration", "time" -> durationMs = parseDurationMs(v, durationMs)
                    "loop" -> loop = parseBoolean(v, loop)
                    "muted", "mute" -> muted = parseBoolean(v, muted)
                    "scale" -> scale = parseScaleMode(v)
                }
            } else if (idx == 0) {
                fileName = part
            } else {
                val lower = part.lowercase()
                when {
                    lower == "crop" || lower == "fit" -> scale = parseScaleMode(lower)
                    lower == "loop" -> loop = true
                    lower == "muted" || lower == "mute" -> muted = true
                    lower == "unmuted" || lower == "sound" -> muted = false
                    else -> durationMs = parseDurationMs(lower, durationMs)
                }
            }
        }

        if (fileName.isBlank()) return null
        return BootStepSpec(
            type = type,
            fileName = fileName,
            durationMs = durationMs,
            loop = loop,
            muted = muted,
            scale = scale
        )
    }

    private fun inferMediaTypeFromExtension(fileName: String): BootMediaType {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "webm", "mkv", "mov", "3gp", "m4v", "avi" -> BootMediaType.VIDEO
            else -> BootMediaType.IMAGE
        }
    }

    private fun parseScaleMode(raw: String): BootScaleMode {
        return when (raw.trim().lowercase()) {
            "fit", "center", "contain", "inside" -> BootScaleMode.FIT
            else -> BootScaleMode.CROP
        }
    }

    private fun parseDurationMs(raw: String, fallback: Long): Long {
        val cleaned = raw.trim().lowercase()
        return when {
            cleaned == "full" || cleaned == "until_end" || cleaned == "auto" || cleaned == "end" -> 0L
            cleaned.endsWith("ms") -> cleaned.removeSuffix("ms").trim().toDoubleOrNull()?.toLong()?.coerceAtLeast(0L) ?: fallback
            cleaned.endsWith("s") -> {
                val secs = cleaned.removeSuffix("s").trim().toDoubleOrNull()
                if (secs != null) (secs * 1000.0).toLong().coerceAtLeast(0L) else fallback
            }
            else -> cleaned.toLongOrNull()?.coerceAtLeast(0L) ?: fallback
        }
    }

    private fun parseBoolean(raw: String, defaultValue: Boolean): Boolean {
        return when (raw.trim().lowercase()) {
            "true", "1", "yes", "on" -> true
            "false", "0", "no", "off" -> false
            else -> defaultValue
        }
    }

    private fun parseHexColor(raw: String, fallback: Int): Int {
        val cleaned = raw.trim().removePrefix("#")
        return try {
            when (cleaned.length) {
                6 -> (0xFF000000L or cleaned.toLong(16)).toInt()
                8 -> cleaned.toLong(16).toInt()
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
