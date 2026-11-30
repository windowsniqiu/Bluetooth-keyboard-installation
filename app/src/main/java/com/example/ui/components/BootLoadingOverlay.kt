package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.boot.BootFinishMode
import com.example.boot.BootMediaType
import com.example.boot.BootScaleMode
import com.example.boot.ResolvedBootPlan
import com.example.boot.ResolvedBootStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun BootLoadingOverlay(
    plan: ResolvedBootPlan,
    isAppReady: Boolean,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!plan.isActive) {
        LaunchedEffect(Unit) { onDismissed() }
        return
    }

    var currentIndex by remember(plan) { mutableIntStateOf(0) }
    var mediaSequenceFinished by remember(plan) { mutableStateOf(false) }
    var isFadingOut by remember(plan) { mutableStateOf(false) }

    val latestOnDismissed by rememberUpdatedState(onDismissed)
    val latestIsAppReady by rememberUpdatedState(isAppReady)

    fun advanceOrFinish() {
        val nextIndex = currentIndex + 1
        if (nextIndex < plan.steps.size) {
            currentIndex = nextIndex
        } else if (plan.config.finishMode == BootFinishMode.ON_APP_LOADED && !latestIsAppReady) {
            currentIndex = 0
        } else {
            mediaSequenceFinished = true
        }
    }

    LaunchedEffect(plan.config.finishMode, isAppReady, mediaSequenceFinished) {
        val shouldClose = when (plan.config.finishMode) {
            BootFinishMode.ON_APP_LOADED -> isAppReady
            BootFinishMode.FIXED_TIME -> mediaSequenceFinished && isAppReady
            BootFinishMode.WAIT_BOTH -> mediaSequenceFinished && isAppReady
            BootFinishMode.VIDEO_COMPLETE -> mediaSequenceFinished && isAppReady
        }
        if (shouldClose && !isFadingOut) {
            isFadingOut = true
        }
    }

    val overlayAlpha by animateFloatAsState(
        targetValue = if (isFadingOut) 0f else 1f,
        animationSpec = tween(durationMillis = plan.config.fadeOutMs.coerceAtLeast(1)),
        label = "boot_overlay_alpha"
    )

    val activeStep = plan.steps.getOrNull(currentIndex)

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(100f)
            .graphicsLayer { alpha = overlayAlpha }
            .background(Color(plan.config.backgroundColorArgb))
            .pointerInput(plan.config.allowSkip) {
                detectTapGestures {
                    if (plan.config.allowSkip && !isFadingOut) {
                        isFadingOut = true
                    }
                }
            }
            .testTag("boot_loading_overlay")
    ) {
        if (activeStep != null) {
            when (activeStep.spec.type) {
                BootMediaType.IMAGE -> {
                    BootImageStepView(
                        step = activeStep,
                        stepKey = "${currentIndex}_${activeStep.localFilePath}",
                        holdIndefinitely = plan.config.finishMode == BootFinishMode.ON_APP_LOADED &&
                            activeStep.spec.durationMs <= 0L,
                        onStepCompleted = { advanceOrFinish() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                BootMediaType.VIDEO -> {
                    BootVideoStepView(
                        step = activeStep,
                        stepKey = "${currentIndex}_${activeStep.localFilePath}",
                        forceLoopWhileLoading = plan.config.finishMode == BootFinishMode.ON_APP_LOADED &&
                            (activeStep.spec.loop || plan.steps.size == 1),
                        onStepCompleted = { advanceOrFinish() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (plan.config.allowSkip) {
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(18.dp),
                onClick = {
                    if (!isFadingOut) {
                        isFadingOut = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(16.dp)
                    .testTag("boot_loading_skip_button")
            ) {
                Text(
                    text = "跳过",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }

    LaunchedEffect(isFadingOut) {
        if (isFadingOut) {
            delay(plan.config.fadeOutMs.toLong().coerceAtLeast(0L))
            latestOnDismissed()
        }
    }
}

@Composable
private fun BootImageStepView(
    step: ResolvedBootStep,
    stepKey: String,
    holdIndefinitely: Boolean,
    onStepCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnComplete by rememberUpdatedState(onStepCompleted)

    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = stepKey) {
        value = withContext(Dispatchers.IO) {
            decodeBootBitmap(step.localFilePath, maxDimension = 2048)?.asImageBitmap()
        }
    }

    LaunchedEffect(stepKey, holdIndefinitely) {
        if (!holdIndefinitely) {
            val duration = step.spec.durationMs.let { if (it > 0L) it else 2500L }
            delay(duration)
            latestOnComplete()
        }
    }

    bitmap?.let { bmp ->
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = if (step.spec.scale == BootScaleMode.FIT) ContentScale.Fit else ContentScale.Crop,
            modifier = modifier
        )
    }
}

private class BootVideoPlayerHolder {
    var player: MediaPlayer? = null
    var surface: Surface? = null
    var activeKey: String = ""

    fun releasePlayer() {
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        activeKey = ""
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
private fun BootVideoStepView(
    step: ResolvedBootStep,
    stepKey: String,
    forceLoopWhileLoading: Boolean,
    onStepCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val holder = remember { BootVideoPlayerHolder() }
    val latestOnComplete by rememberUpdatedState(onStepCompleted)
    var completionTriggered by remember(stepKey) { mutableStateOf(false) }

    fun finishOnce() {
        if (!completionTriggered) {
            completionTriggered = true
            latestOnComplete()
        }
    }

    if (step.spec.durationMs > 0L) {
        LaunchedEffect(stepKey) {
            delay(step.spec.durationMs)
            finishOnce()
        }
    }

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

    fun bindAndStartPlayer(textureView: TextureView, surface: Surface) {
        holder.releasePlayer()
        holder.activeKey = stepKey
        val shouldLoop = step.spec.loop || forceLoopWhileLoading ||
            (step.spec.durationMs > 0L && step.spec.loop)
        val file = File(step.localFilePath)
        if (!file.exists()) {
            finishOnce()
            return
        }
        try {
            holder.player = MediaPlayer().apply {
                setSurface(surface)
                setDataSource(step.localFilePath)
                isLooping = shouldLoop
                if (step.spec.muted) {
                    setVolume(0f, 0f)
                } else {
                    setVolume(1f, 1f)
                }
                setOnVideoSizeChangedListener { _, vw, vh ->
                    textureView.post {
                        applyBootVideoTransform(textureView, vw, vh, step.spec.scale)
                    }
                }
                setOnPreparedListener { mp ->
                    textureView.post {
                        applyBootVideoTransform(textureView, mp.videoWidth, mp.videoHeight, step.spec.scale)
                    }
                    mp.start()
                }
                setOnCompletionListener {
                    if (!shouldLoop) {
                        textureView.post { finishOnce() }
                    }
                }
                setOnErrorListener { _, _, _ ->
                    textureView.post { finishOnce() }
                    true
                }
                prepareAsync()
            }
        } catch (_: Exception) {
            finishOnce()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        holder.releaseAll()
                        val surface = Surface(surfaceTexture)
                        holder.surface = surface
                        bindAndStartPlayer(this@apply, surface)
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val mp = holder.player ?: return
                        try {
                            applyBootVideoTransform(this@apply, mp.videoWidth, mp.videoHeight, step.spec.scale)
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
            if (textureView.isAvailable && holder.activeKey != stepKey) {
                val st = textureView.surfaceTexture
                if (st != null) {
                    val surface = holder.surface ?: Surface(st).also { holder.surface = it }
                    bindAndStartPlayer(textureView, surface)
                }
            }
        }
    )
}

private fun applyBootVideoTransform(
    view: TextureView,
    videoWidth: Int,
    videoHeight: Int,
    scaleMode: BootScaleMode
) {
    val viewWidth = view.width.toFloat()
    val viewHeight = view.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val viewRatio = viewWidth / viewHeight
    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val scaleX: Float
    val scaleY: Float

    if (scaleMode == BootScaleMode.FIT) {
        if (videoRatio > viewRatio) {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        } else {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        }
    } else {
        if (videoRatio > viewRatio) {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        }
    }

    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    view.setTransform(matrix)
}

private fun decodeBootBitmap(path: String, maxDimension: Int): Bitmap? {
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
