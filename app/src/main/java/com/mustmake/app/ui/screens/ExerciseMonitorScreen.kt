package com.mustmake.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mustmake.app.audio.SoundCuePlayer
import com.mustmake.app.detector.DetectionMode
import com.mustmake.app.detector.ExerciseDetectorFactory
import com.mustmake.app.detector.PoseLandmark
import com.mustmake.app.model.ExerciseDefinition
import com.mustmake.app.model.ManualFieldInputType
import com.mustmake.app.model.ManualFieldSpec
import com.mustmake.app.model.WorkoutFormValidator
import com.mustmake.app.model.WorkoutMode
import com.mustmake.app.pose.PoseFrameResult
import com.mustmake.app.pose.PoseLandmarkerHelper
import com.mustmake.app.ui.theme.InterFontFamily
import com.mustmake.app.ui.theme.MustMakeColors
import java.util.concurrent.Executors

private enum class MonitorLifecycle {
    INITIALIZING,
    RUNNING,
    FINISHED,
    ERROR
}

private enum class FeedbackTone {
    POSITIVE,
    SETUP,
    NEGATIVE
}

private val POSE_CONNECTIONS: List<Pair<Int, Int>> = listOf(
    11 to 12, 11 to 13, 13 to 15, 12 to 14, 14 to 16,
    11 to 23, 12 to 24, 23 to 24, 23 to 25, 25 to 27,
    27 to 29, 29 to 31, 24 to 26, 26 to 28, 28 to 30, 30 to 32
)

private fun Context.hasCameraPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
}

private fun feedbackToneFor(message: String): FeedbackTone {
    return when (message) {
        "Get set." -> FeedbackTone.SETUP
        "Nice rep." -> FeedbackTone.POSITIVE
        else -> FeedbackTone.NEGATIVE
    }
}

private fun formatTimeSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    return "%02d:%02d".format(minutes, seconds)
}

/**
 * Replicates the exercise detail & live MediaPipe AI monitor / Manual Entry page from
 * exercise-detail.js, ai-monitor.js, exercise-detail.css, exercise-monitor.css, and pose-rendering.js.
 */
@Composable
fun ExerciseMonitorScreen(
    exercise: ExerciseDefinition,
    soundCuePlayer: SoundCuePlayer,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var selectedMode by remember(exercise.slug) {
        mutableStateOf(
            exercise.availableModes.firstOrNull { it == WorkoutMode.AI }
                ?: exercise.availableModes.firstOrNull()
                ?: WorkoutMode.MANUAL
        )
    }
    val isAiMode = selectedMode == WorkoutMode.AI

    val detector = remember(exercise.slug) {
        ExerciseDetectorFactory.create(
            slug = exercise.slug,
            mode = DetectionMode.STRICT
        )!!
    }

    var lifecycleState by remember(exercise.slug) { mutableStateOf(MonitorLifecycle.INITIALIZING) }
    var statusText by remember(exercise.slug) { mutableStateOf("Starting AI.") }
    var feedbackText by remember(exercise.slug) { mutableStateOf("Loading AI.") }
    var cameraStatusText by remember(exercise.slug) { mutableStateOf("Connecting…") }

    var rawCount by remember(exercise.slug) { mutableIntStateOf(0) }
    var elapsedMs by remember(exercise.slug) { mutableLongStateOf(0L) }
    var sessionStarted by remember(exercise.slug) { mutableStateOf(false) }
    var pausedInBackground by remember(exercise.slug) { mutableStateOf(false) }

    var latestLandmarks by remember(exercise.slug) { mutableStateOf<List<PoseLandmark>?>(null) }
    var frameWidth by remember(exercise.slug) { mutableIntStateOf(640) }
    var frameHeight by remember(exercise.slug) { mutableIntStateOf(480) }
    var previewAspectRatio by remember(exercise.slug) { mutableFloatStateOf(4f / 3f) }

    var showDiscardConfirm by remember(exercise.slug) { mutableStateOf(false) }
    var reviewedInput by remember(exercise.slug) { mutableStateOf("0") }
    var correctionError by remember(exercise.slug) { mutableStateOf("") }

    var manualValues by remember(exercise.slug) {
        mutableStateOf(exercise.manualFields.associate { it.name to "" })
    }
    var manualErrors by remember(exercise.slug) {
        mutableStateOf(exercise.manualFields.associate { it.name to "" })
    }
    var manualValidationShown by remember(exercise.slug) { mutableStateOf(false) }
    var cameraPermissionRequested by remember(exercise.slug) { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(context.hasCameraPermission())
    }

    var lastAnimationAtMs by remember { mutableLongStateOf(Long.MIN_VALUE) }
    val feedbackAnim = remember { Animatable(1f) }
    LaunchedEffect(feedbackText) {
        val now = SystemClock.uptimeMillis()
        if (lastAnimationAtMs == Long.MIN_VALUE || now - lastAnimationAtMs >= 350L) {
            lastAnimationAtMs = now
            feedbackAnim.snapTo(0f)
            feedbackAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 360,
                    easing = CubicBezierEasing(0.2f, 0.75f, 0.25f, 1f)
                )
            )
        }
    }

    fun setFeedback(message: String) {
        if (feedbackText != message) {
            feedbackText = message
        }
    }

    fun setExerciseFeedback(message: String) {
        if (message.startsWith("Can't see ") || message == "Get set." || message == "Nice rep.") {
            setFeedback(message)
        } else if (feedbackText.startsWith("Can't see ")) {
            setFeedback("Get set.")
        }
    }

    fun syncAndPausePlank() {
        if (exercise.isPlank) {
            detector.pause()
            elapsedMs = detector.elapsedMs
        }
    }

    fun setMonitorError(message: String, cameraStatus: String = "Camera off") {
        lifecycleState = MonitorLifecycle.ERROR
        statusText = message
        cameraStatusText = cameraStatus
        setFeedback(message)
    }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageAnalysisRef by remember { mutableStateOf<ImageAnalysis?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var landmarkerHelperRef by remember { mutableStateOf<PoseLandmarkerHelper?>(null) }
    var cameraConnected by remember(exercise.slug) { mutableStateOf(false) }
    var landmarkerReady by remember(exercise.slug) { mutableStateOf(false) }

    fun releaseCameraAndLandmarker() {
        latestLandmarks = null
        imageAnalysisRef?.clearAnalyzer()
        imageAnalysisRef = null
        cameraProviderRef?.unbindAll()
        landmarkerHelperRef?.close()
        landmarkerHelperRef = null
        cameraConnected = false
        landmarkerReady = false
        cameraStatusText = "Camera off"
    }

    fun maybeTransitionToRunning() {
        if (cameraConnected && landmarkerReady && lifecycleState == MonitorLifecycle.INITIALIZING) {
            detector.reset(if (exercise.isPlank) elapsedMs else rawCount)
            sessionStarted = true
            lifecycleState = MonitorLifecycle.RUNNING
            statusText = "Monitoring"
            setFeedback("Get set.")
        }
    }

    fun handlePoseFrame(frameResult: PoseFrameResult) {
        if (!isAiMode || lifecycleState != MonitorLifecycle.RUNNING || pausedInBackground) return
        val now = SystemClock.uptimeMillis()

        if (frameResult.imageWidth > 0 && frameResult.imageHeight > 0) {
            frameWidth = frameResult.imageWidth
            frameHeight = frameResult.imageHeight
            val ratio = frameResult.imageWidth.toFloat() / frameResult.imageHeight.toFloat()
            if (ratio > 0f && kotlin.math.abs(previewAspectRatio - ratio) > 0.01f) {
                previewAspectRatio = ratio
            }
        }

        val landmarks = frameResult.landmarks
        if (landmarks.isNullOrEmpty()) {
            latestLandmarks = null
            if (exercise.isPlank) {
                val res = detector.update(null, now)
                elapsedMs = res.elapsedMs
                setExerciseFeedback(res.feedback)
            } else {
                detector.loseTracking(now)
                setExerciseFeedback(detector.feedback)
            }
            return
        }

        latestLandmarks = landmarks
        val previousCount = rawCount
        val res = detector.update(landmarks, now)

        if (exercise.isPlank) {
            elapsedMs = res.elapsedMs
        } else {
            val nextCount = minOf(10_000, res.count)
            rawCount = nextCount
            if (nextCount > previousCount) {
                soundCuePlayer.playRepSound()
            }
        }
        setExerciseFeedback(res.feedback)
    }

    fun bindCameraIfReady(provider: ProcessCameraProvider, previewView: PreviewView, helper: PoseLandmarkerHelper) {
        if (!isAiMode || lifecycleState == MonitorLifecycle.FINISHED) {
            return
        }
        val resolutionSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .build()

        val preview = Preview.Builder()
            .setResolutionSelector(resolutionSelector)
            .build()
            .also { it.surfaceProvider = previewView.surfaceProvider }

        val imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setResolutionSelector(resolutionSelector)
            .build()
            .also { analysis ->
                analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                    helper.detectLiveStream(imageProxy)
                }
            }
        imageAnalysisRef = imageAnalysis

        try {
            provider.unbindAll()
            provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_FRONT_CAMERA,
                preview,
                imageAnalysis
            )
            cameraConnected = true
            cameraStatusText = "Camera connected"
            maybeTransitionToRunning()
        } catch (_: Throwable) {
            cameraConnected = false
            setMonitorError("Camera unavailable.")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            setMonitorError("Allow camera access.")
        }
    }

    LaunchedEffect(exercise.slug, selectedMode) {
        if (isAiMode) {
            val granted = context.hasCameraPermission()
            hasCameraPermission = granted
            if (!granted) {
                if (!cameraPermissionRequested) {
                    cameraPermissionRequested = true
                    lifecycleState = MonitorLifecycle.INITIALIZING
                    statusText = "Starting AI."
                    cameraStatusText = "Connecting…"
                    setFeedback("Allow camera.")
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                } else {
                    setMonitorError("Allow camera access.")
                }
            }
        }
    }

    // Keep screen awake during active camera tracking, release when stopped or exited.
    val keepScreenOn = isAiMode &&
        hasCameraPermission &&
        (lifecycleState == MonitorLifecycle.INITIALIZING || lifecycleState == MonitorLifecycle.RUNNING) &&
        !pausedInBackground
    DisposableEffect(keepScreenOn) {
        val window = (context as? Activity)?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Initialize MediaPipe PoseLandmarker and CameraX when AI mode is active and permission is granted.
    DisposableEffect(hasCameraPermission, exercise.slug, selectedMode) {
        if (!isAiMode || !hasCameraPermission) {
            onDispose { }
        } else {
            lifecycleState = MonitorLifecycle.INITIALIZING
            statusText = "Starting AI."
            cameraStatusText = "Connecting…"
            setFeedback("Loading AI.")

            val helper = PoseLandmarkerHelper(
                context = context.applicationContext,
                onResult = ::handlePoseFrame,
                onInitialized = {
                    landmarkerReady = true
                    maybeTransitionToRunning()
                },
                onFatalError = { message ->
                    syncAndPausePlank()
                    releaseCameraAndLandmarker()
                    setMonitorError(message = message, cameraStatus = "Tracking stopped")
                }
            )
            landmarkerHelperRef = helper
            helper.initializeAsync()

            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val listener = Runnable {
                try {
                    val provider = cameraProviderFuture.get()
                    cameraProviderRef = provider
                    val previewView = previewViewRef
                    if (!pausedInBackground && previewView != null && landmarkerHelperRef === helper) {
                        bindCameraIfReady(provider, previewView, helper)
                    }
                } catch (_: Throwable) {
                    setMonitorError("Camera unavailable.")
                }
            }
            cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

            onDispose {
                if (lifecycleState == MonitorLifecycle.RUNNING) {
                    syncAndPausePlank()
                }
                pausedInBackground = false
                releaseCameraAndLandmarker()
            }
        }
    }

    // Dispose analyzer executor when leaving screen.
    DisposableEffect(Unit) {
        onDispose {
            analyzerExecutor.shutdown()
        }
    }

    // Background / foreground pause behavior matching monitor/session-state.js.
    DisposableEffect(lifecycleOwner, hasCameraPermission, exercise.slug, selectedMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (!isAiMode) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (lifecycleState == MonitorLifecycle.INITIALIZING ||
                        lifecycleState == MonitorLifecycle.RUNNING
                    ) {
                        pausedInBackground = true
                        latestLandmarks = null
                        imageAnalysisRef?.clearAnalyzer()
                        imageAnalysisRef = null
                        cameraProviderRef?.unbindAll()
                        cameraConnected = false
                        cameraStatusText = "Camera off"
                        if (exercise.isPlank) {
                            detector.pause()
                            elapsedMs = detector.elapsedMs
                        } else {
                            detector.loseTracking(null)
                        }
                        setFeedback("Paused in background.")
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    val granted = context.hasCameraPermission()
                    if (granted != hasCameraPermission) {
                        hasCameraPermission = granted
                    }
                    if (pausedInBackground && granted &&
                        (lifecycleState == MonitorLifecycle.RUNNING ||
                            lifecycleState == MonitorLifecycle.INITIALIZING)
                    ) {
                        pausedInBackground = false
                        val provider = cameraProviderRef
                        val previewView = previewViewRef
                        val helper = landmarkerHelperRef
                        if (provider != null && previewView != null && helper != null) {
                            bindCameraIfReady(provider, previewView, helper)
                            if (lifecycleState == MonitorLifecycle.RUNNING) {
                                setFeedback("Welcome back.")
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun finishSession() {
        val canFinish = lifecycleState == MonitorLifecycle.RUNNING ||
            (lifecycleState == MonitorLifecycle.ERROR && sessionStarted)
        if (!canFinish) return

        syncAndPausePlank()
        releaseCameraAndLandmarker()
        val initialVal = if (exercise.isPlank) {
            (elapsedMs / 1000L).toInt().coerceAtLeast(0)
        } else {
            rawCount
        }
        reviewedInput = initialVal.toString()
        correctionError = ""
        setFeedback(if (exercise.isPlank) "Review your time." else "Review your count.")
        lifecycleState = MonitorLifecycle.FINISHED
        statusText = "Session finished."
    }

    fun exitToLibrary() {
        keyboardController?.hide()
        releaseCameraAndLandmarker()
        onBack()
    }

    fun completeWorkout() {
        soundCuePlayer.playFinishSound()
        onShowToast("Great, you have completed workout")
        exitToLibrary()
    }

    fun submitManualWorkout() {
        val errors = WorkoutFormValidator.validateManualForm(
            values = manualValues,
            fields = exercise.manualFields
        )
        manualErrors = errors
        manualValidationShown = true
        if (errors.values.all { it.isEmpty() }) {
            completeWorkout()
        }
    }

    BackHandler {
        if (isAiMode && lifecycleState == MonitorLifecycle.FINISHED) {
            showDiscardConfirm = true
        } else {
            exitToLibrary()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MustMakeColors.PageBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        MustMakeTopBar(onBrandClick = ::exitToLibrary)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 36.dp)
        ) {
            // .exercise-back-link (exercise-detail.css:8-21, exercise-detail.js:629)
            Text(
                text = "← Back to exercises",
                color = MustMakeColors.TextSecondary,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::exitToLibrary
                    )
                    .padding(bottom = 16.dp)
            )

            // .exercise-detail-heading h1 (exercise-detail.css:27-34)
            Text(
                text = exercise.name,
                color = MustMakeColors.TextPrimary,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 32.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.03).em,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            // .exercise-demo-panel (exercise-detail.js:383-390, style-after.css:452-463)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExerciseMediaBox(
                    exercise = exercise,
                    modifier = Modifier.widthIn(max = 200.dp)
                )

                Text(
                    text = buildAnnotatedString {
                        append("It's your ")
                        withStyle(SpanStyle(color = MustMakeColors.GrowthHighlight)) {
                            append("growth,")
                        }
                        append(" keep it real")
                    },
                    color = MustMakeColors.TextPrimary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center
                )
            }

            // .exercise-workout-panel -> .exercise-mode-tabs (exercise-detail.js:259-275, style-after.css:469-490)
            if (exercise.availableModes.size > 1) {
                WorkoutModeTabs(
                    modes = exercise.availableModes,
                    selectedMode = selectedMode,
                    onSelectMode = { mode ->
                        if (lifecycleState != MonitorLifecycle.FINISHED) {
                            keyboardController?.hide()
                            selectedMode = mode
                        }
                    }
                )
                Spacer(modifier = Modifier.height(22.dp))
            }

            if (isAiMode) {
                // .exercise-monitor (exercise-detail.js:131-171, exercise-monitor.css)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // #monitorFeedback
                    val feedbackColor = when (feedbackToneFor(feedbackText)) {
                        FeedbackTone.POSITIVE -> MustMakeColors.FeedbackPositive
                        FeedbackTone.SETUP -> MustMakeColors.FeedbackSetup
                        FeedbackTone.NEGATIVE -> MustMakeColors.FeedbackNegative
                    }
                    val animProgress = feedbackAnim.value
                    Text(
                        text = feedbackText,
                        color = feedbackColor,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.graphicsLayer {
                            alpha = 0.35f + 0.65f * animProgress
                            translationY = (1f - animProgress) * 8.dp.toPx()
                            val s = 0.97f + 0.03f * animProgress
                            scaleX = s
                            scaleY = s
                        }
                    )

                    // .monitor-ai-disclaimer (margin-top: -14px in CSS -> tight spacing under feedback)
                    Text(
                        text = "For good count keep distance so you cover yourself fully in the frame",
                        color = MustMakeColors.TextMuted,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 10.sp,
                        lineHeight = 12.sp
                    )

                    // .monitor-heading -> #monitorStatus
                    val statusDotColor = when (lifecycleState) {
                        MonitorLifecycle.RUNNING -> MustMakeColors.StatusRunning
                        MonitorLifecycle.INITIALIZING -> MustMakeColors.StatusInitializing
                        MonitorLifecycle.ERROR -> MustMakeColors.StatusError
                        MonitorLifecycle.FINISHED -> MustMakeColors.TextMuted
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Text(
                            text = statusText,
                            color = MustMakeColors.TextMuted,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    }

                    // .monitor-preview-slot -> .monitor-preview (max-height: min(52svh, 480px))
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val maxW = maxWidth
                        val maxH = maxHeight.coerceAtMost(420.dp)
                        val safeRatio = previewAspectRatio.coerceIn(0.5f, 2.0f)
                        val boxWidth = minOf(maxW, maxH * safeRatio)
                        val boxHeight = boxWidth / safeRatio

                        Box(
                            modifier = Modifier
                                .size(width = boxWidth, height = boxHeight)
                                .then(
                                    if (!hasCameraPermission) {
                                        Modifier.clickable {
                                            permissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasCameraPermission) {
                                DisposableEffect(Unit) {
                                    onDispose { previewViewRef = null }
                                }

                                AndroidView(
                                    factory = { ctx ->
                                        PreviewView(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                            scaleType = PreviewView.ScaleType.FIT_CENTER
                                            previewViewRef = this
                                            val provider = cameraProviderRef
                                            val helper = landmarkerHelperRef
                                            if (!pausedInBackground && provider != null && helper != null) {
                                                bindCameraIfReady(provider, this, helper)
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                PoseOverlayCanvas(
                                    landmarks = latestLandmarks,
                                    imageWidth = frameWidth,
                                    imageHeight = frameHeight,
                                    mirrored = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    // #monitorCameraStatus
                    if (cameraStatusText.isNotBlank()) {
                        Text(
                            text = cameraStatusText,
                            color = MustMakeColors.TextSecondary,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }

                    // .monitor-controls -> #monitorFinish (.secondary-button)
                    val finishEnabled = lifecycleState == MonitorLifecycle.RUNNING ||
                        (lifecycleState == MonitorLifecycle.ERROR && sessionStarted)

                    MustMakeSecondaryButton(
                        text = "Finish Session",
                        onClick = ::finishSession,
                        enabled = finishEnabled,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        modifier = Modifier.alpha(if (finishEnabled) 1f else 0.52f)
                    )

                    // .monitor-stats monitor-stats-single
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (exercise.isPlank) {
                            Text(
                                text = "Correct plank time",
                                color = MustMakeColors.TextSecondary,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = if (exercise.isPlank) {
                                formatTimeSeconds((elapsedMs / 1000L).toInt())
                            } else {
                                rawCount.toString()
                            },
                            color = MustMakeColors.TextPrimary,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 26.sp,
                            lineHeight = 29.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            } else {
                ManualEntrySection(
                    fields = exercise.manualFields,
                    values = manualValues,
                    errors = manualErrors,
                    onValueChange = { field, updated ->
                        manualValues = manualValues + (field.name to updated)
                        if (manualValidationShown || !manualErrors[field.name].isNullOrEmpty()) {
                            manualErrors = manualErrors + (
                                field.name to WorkoutFormValidator.validateManualField(updated, field)
                            )
                        }
                    },
                    onDone = ::submitManualWorkout
                )
            }
        }
    }

    // #monitorSummary dialog (exercise-detail.js:172-207, exercise-monitor.css:542-645)
    if (isAiMode && lifecycleState == MonitorLifecycle.FINISHED) {
        ReviewSummaryDialog(
            exercise = exercise,
            value = reviewedInput,
            errorText = correctionError,
            onValueChange = { updated ->
                reviewedInput = updated
                val (_, error) = WorkoutFormValidator.validateReviewedValue(updated, exercise)
                correctionError = error
            },
            onDone = {
                val (validValue, error) = WorkoutFormValidator.validateReviewedValue(
                    reviewedInput,
                    exercise
                )
                correctionError = error
                if (validValue != null) {
                    completeWorkout()
                }
            },
            onDiscard = {
                showDiscardConfirm = true
            }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = MustMakeColors.GlassPanel,
            titleContentColor = MustMakeColors.TextPrimary,
            textContentColor = MustMakeColors.TextSecondary,
            text = {
                Text(
                    text = "Discard this session? It will not be saved.",
                    fontFamily = InterFontFamily,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        soundCuePlayer.playDiscardSound()
                        onShowToast("Workout discarded")
                        detector.reset(0)
                        rawCount = 0
                        elapsedMs = 0L
                        sessionStarted = false
                        exitToLibrary()
                    }
                ) {
                    Text(
                        text = "Discard",
                        color = MustMakeColors.Danger,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(
                        text = "Cancel",
                        color = MustMakeColors.TextPrimary,
                        fontFamily = InterFontFamily
                    )
                }
            }
        )
    }
}

/**
 * Draws detected pose landmarks and skeleton connections matching pose-rendering.js:
 * lineWidth = 3dp, stroke = rgba(74, 222, 128, 0.95), joint fill = #f8fafc, radius = 3.5dp,
 * mirrored horizontally to match front-camera PreviewView.
 */
@Composable
private fun PoseOverlayCanvas(
    landmarks: List<PoseLandmark>?,
    imageWidth: Int,
    imageHeight: Int,
    mirrored: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (landmarks.isNullOrEmpty() || imageWidth <= 0 || imageHeight <= 0) return@Canvas

        val frameW = imageWidth.toFloat()
        val frameH = imageHeight.toFloat()
        val scale = minOf(size.width / frameW, size.height / frameH)
        val drawnWidth = frameW * scale
        val drawnHeight = frameH * scale
        val offsetX = (size.width - drawnWidth) / 2f
        val offsetY = (size.height - drawnHeight) / 2f

        fun pointAt(index: Int): Offset? {
            val lm = landmarks.getOrNull(index) ?: return null
            if (lm.visibility < 0.35) return null
            val normX = if (mirrored) (1f - lm.x.toFloat()) else lm.x.toFloat()
            return Offset(
                x = normX * drawnWidth + offsetX,
                y = lm.y.toFloat() * drawnHeight + offsetY
            )
        }

        val strokePx = 3.dp.toPx()
        for ((fromIdx, toIdx) in POSE_CONNECTIONS) {
            val from = pointAt(fromIdx) ?: continue
            val to = pointAt(toIdx) ?: continue
            drawLine(
                color = MustMakeColors.SkeletonLine,
                start = from,
                end = to,
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        val dotRadius = 3.5.dp.toPx()
        landmarks.forEachIndexed { index, lm ->
            if (lm.visibility < 0.45) return@forEachIndexed
            val pos = pointAt(index) ?: return@forEachIndexed
            drawCircle(
                color = MustMakeColors.SkeletonJoint,
                radius = dotRadius,
                center = pos
            )
        }
    }
}

/**
 * Mode switcher tabs matching .exercise-mode-tabs in exercise-detail.css & style-after.css:469-490.
 */
@Composable
private fun WorkoutModeTabs(
    modes: List<WorkoutMode>,
    selectedMode: WorkoutMode,
    onSelectMode: (WorkoutMode) -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MustMakeColors.GlassBorder)
                .align(Alignment.BottomCenter)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            modes.forEach { mode ->
                val isSelected = mode == selectedMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .semantics { selected = isSelected }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectMode(mode) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = if (isSelected) MustMakeColors.Accent else MustMakeColors.TextSecondary,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(MustMakeColors.Accent)
                                .align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Manual entry workout form matching renderManualMode in exercise-detail.js:105-121
 * and .exercise-workout-form in exercise-detail.css & style-after.css:492-505.
 */
@Composable
private fun ManualEntrySection(
    fields: List<ManualFieldSpec>,
    values: Map<String, String>,
    errors: Map<String, String>,
    onValueChange: (ManualFieldSpec, String) -> Unit,
    onDone: () -> Unit
) {
    val focusRequesters = remember(fields) { List(fields.size) { FocusRequester() } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useTwoColumns = fields.size > 1 && maxWidth >= 314.dp
            val rows = if (useTwoColumns) {
                fields.withIndex().toList().chunked(2)
            } else {
                fields.withIndex().map { listOf(it) }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                rows.forEach { rowFields ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        rowFields.forEach { (index, field) ->
                            val nextRequester = focusRequesters.getOrNull(index + 1)
                            MustMakeFormField(
                                label = field.label,
                                value = values[field.name].orEmpty(),
                                errorText = errors[field.name].orEmpty(),
                                keyboardType = if (field.inputType == ManualFieldInputType.DECIMAL) {
                                    KeyboardType.Decimal
                                } else {
                                    KeyboardType.Number
                                },
                                imeAction = if (nextRequester != null) ImeAction.Next else ImeAction.Done,
                                onImeAction = {
                                    if (nextRequester != null) {
                                        nextRequester.requestFocus()
                                    } else {
                                        onDone()
                                    }
                                },
                                onValueChange = { onValueChange(field, it) },
                                modifier = Modifier.weight(1f),
                                fieldModifier = Modifier.focusRequester(focusRequesters[index])
                            )
                        }
                        if (useTwoColumns && rowFields.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        MustMakePrimaryButton(
            text = "Done",
            onClick = onDone,
            fontSize = 14.sp,
            minHeight = 48.dp,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

/**
 * Shared underlined input field matching .exercise-detail-page .exercise-form-field in style-after.css:492-505.
 */
@Composable
private fun MustMakeFormField(
    label: String,
    value: String,
    errorText: String,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    errorBottomPadding: Dp = 0.dp
) {
    var fieldFocused by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = label,
            color = MustMakeColors.TextPrimary,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 7.dp)
        )

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction
            ),
            keyboardActions = KeyboardActions(
                onNext = { onImeAction() },
                onDone = { onImeAction() }
            ),
            textStyle = TextStyle(
                color = MustMakeColors.TextPrimary,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp
            ),
            cursorBrush = SolidColor(MustMakeColors.Accent),
            modifier = fieldModifier
                .fillMaxWidth()
                .onFocusChanged { fieldFocused = it.isFocused },
            decorationBox = { innerTextField ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .padding(horizontal = 2.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        innerTextField()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (fieldFocused) 2.dp else 1.dp)
                            .background(
                                if (fieldFocused) {
                                    MustMakeColors.Accent
                                } else {
                                    MustMakeColors.GlassBorder
                                }
                            )
                    )
                }
            }
        )

        Text(
            text = errorText,
            color = MustMakeColors.FeedbackNegative,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            modifier = Modifier
                .heightIn(min = 18.dp)
                .padding(top = 4.dp, bottom = errorBottomPadding)
        )
    }
}

/**
 * Mirrors #monitorSummary dialog from exercise-detail.js:172-207 & exercise-monitor.css:542-645.
 */
@Composable
private fun ReviewSummaryDialog(
    exercise: ExerciseDefinition,
    value: String,
    errorText: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    onDiscard: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MustMakeColors.SummaryBackdrop)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = "Review",
                    color = MustMakeColors.TextPrimary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    text = exercise.name,
                    color = MustMakeColors.TextSecondary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 5.dp, bottom = 12.dp)
                )

                MustMakeFormField(
                    label = exercise.correctionFieldLabel,
                    value = value,
                    errorText = errorText,
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    onImeAction = onDone,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    errorBottomPadding = 12.dp
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    MustMakePrimaryButton(
                        text = "Done",
                        onClick = onDone
                    )

                    MustMakeSecondaryButton(
                        text = "Discard Session",
                        onClick = onDiscard
                    )
                }
            }
        }
    }
}

@Composable
private fun MustMakePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 12.sp,
    minHeight: Dp = 44.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, MustMakeColors.MainButtonBg),
        colors = ButtonDefaults.buttonColors(
            containerColor = MustMakeColors.MainButtonBg,
            contentColor = MustMakeColors.MainButtonText
        ),
        contentPadding = contentPadding,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
    ) {
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = fontSize
        )
    }
}

@Composable
private fun MustMakeSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, MustMakeColors.GlassBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MustMakeColors.GlassSubtle,
            contentColor = MustMakeColors.TextPrimary,
            disabledContainerColor = MustMakeColors.GlassSubtle,
            disabledContentColor = MustMakeColors.TextPrimary
        ),
        contentPadding = contentPadding,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
    ) {
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp
        )
    }
}
