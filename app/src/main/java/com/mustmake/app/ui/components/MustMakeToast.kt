package com.mustmake.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mustmake.app.ui.theme.InterFontFamily
import com.mustmake.app.ui.theme.MustMakeColors
import kotlinx.coroutines.delay

data class ToastMessage(
    val id: Long,
    val text: String
)

@Stable
class MustMakeToastState {
    var currentToast by mutableStateOf<ToastMessage?>(null)
        private set

    private var nextId by mutableLongStateOf(1L)

    fun show(message: String) {
        currentToast = ToastMessage(id = nextId++, text = message)
    }

    fun dismiss(id: Long) {
        if (currentToast?.id == id) {
            currentToast = null
        }
    }
}

@Composable
fun rememberMustMakeToastState(): MustMakeToastState {
    return remember { MustMakeToastState() }
}

/**
 * Replicates .toast-viewport and .mustmake-toast from frontend/assets/css/toast.css
 * and frontend/js/shared/toast.js (3600ms auto-dismiss, 260ms enter, 180ms exit).
 */
@Composable
fun MustMakeToastHost(
    state: MustMakeToastState,
    modifier: Modifier = Modifier
) {
    val activeToast = state.currentToast
    var visibleToast by remember { mutableStateOf<ToastMessage?>(null) }
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(activeToast?.id) {
        if (activeToast != null) {
            visibleToast = activeToast
            isVisible = true
            delay(3600L)
            isVisible = false
            delay(180L)
            state.dismiss(activeToast.id)
        } else {
            isVisible = false
        }
    }

    val easePremium = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(top = 12.dp, start = 12.dp, end = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = isVisible && visibleToast != null,
            enter = fadeIn(animationSpec = tween(260, easing = easePremium)) +
                slideInHorizontally(animationSpec = tween(260, easing = easePremium)) { 24 } +
                scaleIn(initialScale = 0.98f, animationSpec = tween(260, easing = easePremium)),
            exit = fadeOut(animationSpec = tween(180)) +
                slideOutHorizontally(animationSpec = tween(180)) { 16 } +
                scaleOut(targetScale = 0.98f, animationSpec = tween(180))
        ) {
            val toast = visibleToast ?: return@AnimatedVisibility
            Row(
                modifier = Modifier
                    .widthIn(max = 390.dp)
                    .fillMaxWidth()
                    .background(MustMakeColors.PageBg)
                    .border(1.dp, MustMakeColors.GlassBorder)
                    .padding(start = 15.dp, top = 14.dp, end = 13.dp, bottom = 14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = toast.text,
                    color = MustMakeColors.TextPrimary,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    lineHeight = 19.5.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 2.dp)
                )

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable {
                            isVisible = false
                            state.dismiss(toast.id)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(17.dp)) {
                        val strokePx = 2.dp.toPx()
                        val pad = size.width * 0.25f
                        drawLine(
                            color = MustMakeColors.TextMuted,
                            start = Offset(pad, pad),
                            end = Offset(size.width - pad, size.height - pad),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = MustMakeColors.TextMuted,
                            start = Offset(size.width - pad, pad),
                            end = Offset(pad, size.height - pad),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}
