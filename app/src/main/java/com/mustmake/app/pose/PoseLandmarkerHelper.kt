package com.mustmake.app.pose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.mustmake.app.detector.PoseLandmark
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

data class PoseFrameResult(
    val landmarks: List<PoseLandmark>?,
    val imageWidth: Int,
    val imageHeight: Int,
    val timestampMs: Long
)

/**
 * Offline MediaPipe PoseLandmarker wrapper running in LIVE_STREAM mode.
 * Initializes with GPU delegate first and falls back automatically to CPU on error.
 */
class PoseLandmarkerHelper(
    private val context: Context,
    private val onResult: (PoseFrameResult) -> Unit,
    private val onInitialized: (Delegate) -> Unit,
    private val onFatalError: (String) -> Unit
) {
    companion object {
        private const val MODEL_ASSET_PATH = "pose_landmarker_lite.task"
        const val INFERENCE_INTERVAL_MS = 110L
        private const val MIN_POSE_DETECTION_CONFIDENCE = 0.55f
        private const val MIN_POSE_PRESENCE_CONFIDENCE = 0.55f
        private const val MIN_TRACKING_CONFIDENCE = 0.55f
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val closed = AtomicBoolean(false)

    private var poseLandmarker: PoseLandmarker? = null
    private var activeDelegate: Delegate = Delegate.GPU
    private var switchingToCpu = false
    private var lastInferenceAtMs = 0L
    private var lastTimestampMs = 0L
    private var reusableBitmap: Bitmap? = null

    fun initializeAsync() {
        Thread {
            if (closed.get()) return@Thread
            try {
                createLandmarker(Delegate.GPU)
                activeDelegate = Delegate.GPU
                if (!closed.get()) {
                    mainHandler.post {
                        if (!closed.get()) onInitialized(Delegate.GPU)
                    }
                }
            } catch (_: Throwable) {
                try {
                    createLandmarker(Delegate.CPU)
                    activeDelegate = Delegate.CPU
                    if (!closed.get()) {
                        mainHandler.post {
                            if (!closed.get()) onInitialized(Delegate.CPU)
                        }
                    }
                } catch (_: Throwable) {
                    if (!closed.get()) {
                        mainHandler.post {
                            if (!closed.get()) onFatalError("AI failed. Retry.")
                        }
                    }
                }
            }
        }.apply {
            name = "MediaPipeInit"
            start()
        }
    }

    private fun createLandmarker(delegate: Delegate) {
        val baseOptions = BaseOptions.builder()
            .setDelegate(delegate)
            .setModelAssetPath(MODEL_ASSET_PATH)
            .build()

        val options = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumPoses(1)
            .setMinPoseDetectionConfidence(MIN_POSE_DETECTION_CONFIDENCE)
            .setMinPosePresenceConfidence(MIN_POSE_PRESENCE_CONFIDENCE)
            .setMinTrackingConfidence(MIN_TRACKING_CONFIDENCE)
            .setResultListener(::handleLiveResult)
            .setErrorListener(::handleLiveError)
            .build()

        val created = PoseLandmarker.createFromOptions(context, options)
        synchronized(lock) {
            if (closed.get()) {
                created.close()
                return
            }
            poseLandmarker?.close()
            poseLandmarker = created
            activeDelegate = delegate
        }
    }

    fun detectLiveStream(imageProxy: ImageProxy) {
        try {
            if (closed.get()) return
            val now = SystemClock.uptimeMillis()
            if (now - lastInferenceAtMs < INFERENCE_INTERVAL_MS) return

            synchronized(lock) {
                if (closed.get()) return
                val landmarker = poseLandmarker ?: return

                lastInferenceAtMs = now
                val timestampMs = max(now, lastTimestampMs + 1L)
                lastTimestampMs = timestampMs

                val uprightBitmap = imageProxyToUprightBitmap(imageProxy)
                val mpImage = BitmapImageBuilder(uprightBitmap).build()
                try {
                    landmarker.detectAsync(mpImage, timestampMs)
                } catch (error: RuntimeException) {
                    mpImage.close()
                    handleRuntimeInferenceFailure(error)
                }
            }
        } finally {
            imageProxy.close()
        }
    }

    private fun imageProxyToUprightBitmap(imageProxy: ImageProxy): Bitmap {
        val plane = imageProxy.planes[0]
        val width = imageProxy.width
        val height = imageProxy.height
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val buffer = plane.buffer
        buffer.rewind()

        val baseBitmap = reusableBitmap?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                reusableBitmap = it
            }

        if (pixelStride == 4 && rowStride == width * 4) {
            baseBitmap.copyPixelsFromBuffer(buffer)
        } else {
            val rowBytes = width * 4
            val rowData = ByteArray(rowStride)
            val packed = ByteBuffer.allocateDirect(height * rowBytes)
            for (y in 0 until height) {
                val toRead = minOf(rowStride, buffer.remaining())
                buffer.get(rowData, 0, toRead)
                packed.put(rowData, 0, minOf(rowBytes, toRead))
            }
            packed.rewind()
            baseBitmap.copyPixelsFromBuffer(packed)
        }

        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        return if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(baseBitmap, 0, 0, baseBitmap.width, baseBitmap.height, matrix, false)
        } else {
            baseBitmap.copy(Bitmap.Config.ARGB_8888, false)
        }
    }

    private fun handleLiveResult(result: PoseLandmarkerResult, inputImage: MPImage) {
        if (closed.get()) return
        val firstPose = result.landmarks().firstOrNull()
        val mapped = firstPose?.map { lm ->
            val vis = lm.visibility().orElse(lm.presence().orElse(1f)).toDouble()
            val pres = lm.presence().orElse(vis.toFloat()).toDouble()
            PoseLandmark(
                x = lm.x().toDouble(),
                y = lm.y().toDouble(),
                z = lm.z().toDouble(),
                visibility = vis,
                presence = pres
            )
        }
        val frameResult = PoseFrameResult(
            landmarks = mapped,
            imageWidth = inputImage.width,
            imageHeight = inputImage.height,
            timestampMs = result.timestampMs()
        )
        mainHandler.post {
            if (!closed.get()) {
                onResult(frameResult)
            }
        }
    }

    private fun handleLiveError(error: RuntimeException) {
        handleRuntimeInferenceFailure(error)
    }

    private fun handleRuntimeInferenceFailure(@Suppress("UNUSED_PARAMETER") error: RuntimeException) {
        if (closed.get()) return
        val shouldSwitchToCpu = synchronized(lock) {
            if (activeDelegate == Delegate.GPU && !switchingToCpu) {
                switchingToCpu = true
                true
            } else {
                false
            }
        }

        if (shouldSwitchToCpu) {
            Thread {
                if (closed.get()) return@Thread
                try {
                    synchronized(lock) {
                        poseLandmarker?.close()
                        poseLandmarker = null
                    }
                    createLandmarker(Delegate.CPU)
                    synchronized(lock) { switchingToCpu = false }
                } catch (_: Throwable) {
                    if (!closed.get()) {
                        mainHandler.post {
                            if (!closed.get()) onFatalError("AI paused. Finish session to review.")
                        }
                    }
                }
            }.apply {
                name = "MediaPipeCpuFallback"
                start()
            }
        } else if (!switchingToCpu) {
            mainHandler.post {
                if (!closed.get()) onFatalError("AI paused. Finish session to review.")
            }
        }
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        synchronized(lock) {
            try {
                poseLandmarker?.close()
            } catch (_: Throwable) {
            } finally {
                poseLandmarker = null
            }
            reusableBitmap?.recycle()
            reusableBitmap = null
        }
    }
}
