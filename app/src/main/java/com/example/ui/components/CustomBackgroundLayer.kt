package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ActiveBackgroundMedia
import com.example.data.BackgroundMediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CustomBackgroundLayer(
    media: ActiveBackgroundMedia,
    opacity: Float,
    blurDp: Float,
    modifier: Modifier = Modifier
) {
    if (media.type == BackgroundMediaType.NONE || media.path.isBlank()) return

    val clampedAlpha = opacity.coerceIn(0.05f, 1.0f)
    val clampedBlur = blurDp.coerceIn(0f, 25f)

    Box(modifier = modifier.fillMaxSize()) {
        when (media.type) {
            BackgroundMediaType.IMAGE -> {
                val useSoftwareBlur = Build.VERSION.SDK_INT < Build.VERSION_CODES.S && clampedBlur > 0.5f
                val imageBitmap by produceState<ImageBitmap?>(
                    initialValue = null,
                    key1 = media.path,
                    key2 = if (useSoftwareBlur) clampedBlur.roundToInt() else 0
                ) {
                    value = withContext(Dispatchers.Default) {
                        val decoded = decodeSampledBitmap(
                            path = media.path,
                            maxDimension = if (useSoftwareBlur) 420 else 1600
                        ) ?: return@withContext null
                        val processed = if (useSoftwareBlur) {
                            fastBoxBlur(decoded, clampedBlur.roundToInt().coerceIn(1, 25))
                        } else {
                            decoded
                        }
                        processed.asImageBitmap()
                    }
                }

                imageBitmap?.let { bmp ->
                    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && clampedBlur > 0.5f) {
                        Modifier.blur(clampedBlur.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    } else {
                        Modifier
                    }
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = clampedAlpha,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(blurMod)
                    )
                }
            }

            BackgroundMediaType.VIDEO -> {
                VideoBackgroundSurface(
                    videoPath = media.path,
                    opacity = clampedAlpha,
                    blurDp = clampedBlur,
                    modifier = Modifier.fillMaxSize()
                )
            }

            BackgroundMediaType.NONE -> Unit
        }
    }
}

@Composable
fun BackgroundThumbnailPreview(
    path: String,
    type: BackgroundMediaType,
    opacity: Float,
    blurDp: Float,
    modifier: Modifier = Modifier
) {
    if (type == BackgroundMediaType.NONE || path.isBlank()) return

    val clampedAlpha = opacity.coerceIn(0.05f, 1.0f)
    val clampedBlur = blurDp.coerceIn(0f, 25f)
    val useSoftwareBlur = Build.VERSION.SDK_INT < Build.VERSION_CODES.S && clampedBlur > 0.5f

    val thumb by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = path,
        key2 = type,
        key3 = if (useSoftwareBlur) clampedBlur.roundToInt() else 0
    ) {
        value = withContext(Dispatchers.IO) {
            val raw = when (type) {
                BackgroundMediaType.IMAGE -> decodeSampledBitmap(path, maxDimension = 320)
                BackgroundMediaType.VIDEO -> decodeVideoFrame(path)
                BackgroundMediaType.NONE -> null
            } ?: return@withContext null

            val processed = if (useSoftwareBlur) {
                fastBoxBlur(raw, (clampedBlur * 0.6f).roundToInt().coerceIn(1, 18))
            } else {
                raw
            }
            processed.asImageBitmap()
        }
    }

    thumb?.let { bmp ->
        val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && clampedBlur > 0.5f) {
            Modifier.blur((clampedBlur * 0.5f).dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        } else {
            Modifier
        }
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = clampedAlpha,
            modifier = modifier.then(blurMod)
        )
    }
}

private class VideoPlayerHolder {
    var player: MediaPlayer? = null
    var surface: Surface? = null
    var activePath: String = ""

    fun releasePlayer() {
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        activePath = ""
    }

    fun releaseAll() {
        releasePlayer()
        try {
            surface?.release()
        } catch (_: Exception) {
        }
        surface = null
    }
}

@Composable
private fun VideoBackgroundSurface(
    videoPath: String,
    opacity: Float,
    blurDp: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val blurPx = with(density) { blurDp.dp.toPx() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val holder = remember { VideoPlayerHolder() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = holder.player ?: return@LifecycleEventObserver
            try {
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> if (mp.isPlaying) mp.pause()
                    Lifecycle.Event.ON_RESUME -> if (!mp.isPlaying) mp.start()
                    else -> Unit
                }
            } catch (_: Exception) {
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            holder.releaseAll()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                alpha = opacity
                applyViewBlur(this, blurPx)

                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        holder.releaseAll()
                        val surface = Surface(surfaceTexture)
                        holder.surface = surface
                        holder.activePath = videoPath
                        holder.player = startMediaPlayer(
                            textureView = this@apply,
                            surface = surface,
                            path = videoPath
                        )
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val mp = holder.player ?: return
                        try {
                            updateCenterCropMatrix(this@apply, mp.videoWidth, mp.videoHeight)
                        } catch (_: Exception) {
                        }
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        holder.releaseAll()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }
            }
        },
        update = { textureView ->
            textureView.alpha = opacity
            applyViewBlur(textureView, blurPx)

            if (textureView.isAvailable && holder.activePath != videoPath) {
                val st = textureView.surfaceTexture
                if (st != null) {
                    holder.releasePlayer()
                    val surface = holder.surface ?: Surface(st).also { holder.surface = it }
                    holder.activePath = videoPath
                    holder.player = startMediaPlayer(
                        textureView = textureView,
                        surface = surface,
                        path = videoPath
                    )
                }
            }
        }
    )
}

private fun startMediaPlayer(
    textureView: TextureView,
    surface: Surface,
    path: String
): MediaPlayer? {
    val file = File(path)
    if (!file.exists()) return null
    return try {
        MediaPlayer().apply {
            setSurface(surface)
            setDataSource(path)
            isLooping = true
            setVolume(0f, 0f)
            setOnVideoSizeChangedListener { _, vw, vh ->
                textureView.post {
                    updateCenterCropMatrix(textureView, vw, vh)
                }
            }
            setOnPreparedListener { mp ->
                textureView.post {
                    updateCenterCropMatrix(textureView, mp.videoWidth, mp.videoHeight)
                }
                mp.start()
            }
            setOnErrorListener { _, _, _ -> true }
            prepareAsync()
        }
    } catch (_: Exception) {
        null
    }
}

private fun applyViewBlur(view: TextureView, blurPx: Float) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val effect = if (blurPx > 1f) {
            RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
        } else {
            null
        }
        view.setRenderEffect(effect)
    }
}

private fun updateCenterCropMatrix(view: TextureView, videoWidth: Int, videoHeight: Int) {
    val viewWidth = view.width.toFloat()
    val viewHeight = view.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val viewRatio = viewWidth / viewHeight
    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    }

    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    view.setTransform(matrix)
}

private fun decodeSampledBitmap(path: String, maxDimension: Int): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null

    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = max(w, h)
                if (largest > maxDimension && largest > 0) {
                    val scale = maxDimension.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var inSampleSize = 1
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / inSampleSize > maxDimension) {
                inSampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, opts)
        }
    } catch (_: Exception) {
        null
    }
}

private fun decodeVideoFrame(path: String): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}

private fun fastBoxBlur(source: Bitmap, radius: Int): Bitmap {
    if (radius < 1) return source
    val w = source.width
    val h = source.height
    if (w <= 1 || h <= 1) return source

    val work = source.copy(Bitmap.Config.ARGB_8888, true) ?: return source
    val pix = IntArray(w * h)
    work.getPixels(pix, 0, w, 0, 0, w, h)

    val tmp = IntArray(w * h)
    val div = radius * 2 + 1

    // Two passes of separable box blur approximate Gaussian cleanly and fast
    repeat(2) {
        for (y in 0 until h) {
            val rowOffset = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val c = pix[rowOffset + i.coerceIn(0, w - 1)]
                rSum += (c ushr 16) and 0xFF
                gSum += (c ushr 8) and 0xFF
                bSum += c and 0xFF
            }
            for (x in 0 until w) {
                tmp[rowOffset + x] = (0xFF shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)
                val addIdx = rowOffset + (x + radius + 1).coerceAtMost(w - 1)
                val subIdx = rowOffset + (x - radius).coerceAtLeast(0)
                val cAdd = pix[addIdx]
                val cSub = pix[subIdx]
                rSum += ((cAdd ushr 16) and 0xFF) - ((cSub ushr 16) and 0xFF)
                gSum += ((cAdd ushr 8) and 0xFF) - ((cSub ushr 8) and 0xFF)
                bSum += (cAdd and 0xFF) - (cSub and 0xFF)
            }
        }
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val c = tmp[i.coerceIn(0, h - 1) * w + x]
                rSum += (c ushr 16) and 0xFF
                gSum += (c ushr 8) and 0xFF
                bSum += c and 0xFF
            }
            for (y in 0 until h) {
                pix[y * w + x] = (0xFF shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)
                val addIdx = (y + radius + 1).coerceAtMost(h - 1) * w + x
                val subIdx = (y - radius).coerceAtLeast(0) * w + x
                val cAdd = tmp[addIdx]
                val cSub = tmp[subIdx]
                rSum += ((cAdd ushr 16) and 0xFF) - ((cSub ushr 16) and 0xFF)
                gSum += ((cAdd ushr 8) and 0xFF) - ((cSub ushr 8) and 0xFF)
                bSum += (cAdd and 0xFF) - (cSub and 0xFF)
            }
        }
    }

    work.setPixels(pix, 0, w, 0, 0, w, h)
    return work
}
