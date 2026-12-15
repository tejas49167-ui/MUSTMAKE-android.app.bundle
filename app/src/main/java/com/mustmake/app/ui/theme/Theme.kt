package com.mustmake.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.mustmake.app.R

/**
 * Exact design tokens extracted from style.css, style-after.css, exercise-detail.css, and exercise-monitor.css.
 */
object MustMakeColors {
    val PageBg = Color(0xFF101010)          // --page-bg
    val GlassPanel = Color(0xFF181818)      // --glass-panel
    val GlassSubtle = Color(0xFF1D1D1D)     // --glass-subtle
    val GlassBorder = Color(0xFF303030)     // --glass-border
    val TextPrimary = Color(0xFFF2F2F2)     // --text-primary
    val TextSecondary = Color(0xFFB8B8B8)   // --text-secondary
    val TextMuted = Color(0xFF8D8D8D)       // --text-muted
    val TextOnAccent = Color(0xFF101010)    // --text-on-accent
    val Accent = Color(0xFFFFFFFF)          // --accent / --accent-hover
    val Danger = Color(0xFFFF8A80)          // --danger

    val MediaBg = Color(0xFF000000)         // .exercise-media background: #000
    val GrowthHighlight = Color(0xFFD6B45E) // .exercise-growth-tagline span
    val MainButtonBg = Color(0xFF202124)    // .main-button background: #202124
    val MainButtonText = Color(0xFFFFFFFF)  // .main-button color: #fff

    // Monitor status dots
    val StatusRunning = Color(0xFF22C55E)       // running / saved
    val StatusInitializing = Color(0xFFF59E0B)  // initializing / saving
    val StatusError = Color(0xFFEF4444)         // error

    // Monitor feedback tones
    val FeedbackNegative = Color(0xFFFF2800)    // #monitorFeedback default
    val FeedbackPositive = Color(0xFF4ADE80)    // #monitorFeedback[data-tone="positive"]
    val FeedbackSetup = Color(0xFFFACC15)       // #monitorFeedback[data-tone="setup"]

    // Pose skeleton overlay (pose-rendering.js)
    val SkeletonLine = Color(0xF24ADE80)        // rgba(74, 222, 128, 0.95)
    val SkeletonJoint = Color(0xFFF8FAFC)       // #f8fafc

    // Dialog backdrop
    val SummaryBackdrop = Color(0xCC000000)

    // Monochrome OLED Access More pill & modal tokens
    val OledBlack = Color(0xFF000000)
    val OledPillBorder = Color(0xFF333333)
    val ModalSurface = Color(0xFF0A0A0A)
    val ModalBorder = Color(0xFF262626)
    val ModalHeading = Color(0xFFFFFFFF)
    val ModalBody = Color(0xFFD4D4D4)
    val ModalSecondaryAction = Color(0xFFA3A3A3)
    val ModalPrimaryButtonBg = Color(0xFF141414)
}

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold)
)

private val MustMakeDarkScheme = darkColorScheme(
    primary = MustMakeColors.Accent,
    onPrimary = MustMakeColors.TextOnAccent,
    background = MustMakeColors.PageBg,
    onBackground = MustMakeColors.TextPrimary,
    surface = MustMakeColors.GlassPanel,
    onSurface = MustMakeColors.TextPrimary,
    surfaceVariant = MustMakeColors.GlassSubtle,
    onSurfaceVariant = MustMakeColors.TextSecondary,
    outline = MustMakeColors.GlassBorder,
    error = MustMakeColors.Danger
)

@Composable
fun MustMakeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MustMakeDarkScheme,
        content = content
    )
}
