package com.mustmake.app.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mustmake.app.ui.theme.InterFontFamily
import com.mustmake.app.ui.theme.MustMakeColors

private const val MUSTMAKE_WEB_URL = "https://mustmake.site"

private val WEB_APP_FEATURES = listOf(
    "Individual Profiles & Privacy Settings" to
        "Customize your fitness profile, stats, and public/private visibility controls.",
    "Connections & Competitions" to
        "Connect with friends and compare workout activity through friendly competitions.",
    "On-Device AI Pose Monitoring" to
        "Local browser camera tracking with MediaPipe counts reps and duration privately on your device.",
    "Streaks, Achievements & Exercise Library" to
        "Full workout history, achievements, exercise library, and daily email workout reminders.",
    "Google Sign-In & Account Controls" to
        "Seamless Google authentication and full self-serve account management.",
    "Browser-Enforced Security Suite" to
        "CSRF validation, HttpOnly/Secure SameSite cookies, 5-minute HMAC-hashed OTPs, " +
        "hybrid device + IP rate limiting, and HTTPS/HSTS enforcement."
)

/**
 * Minimalist monochrome pill button that opens the MUSTMAKE Web App info modal.
 */
@Composable
fun AccessMoreButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MustMakeColors.OledBlack)
            .border(1.dp, MustMakeColors.OledPillBorder, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "ⓘ Access More",
            color = MustMakeColors.ModalHeading,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 1
        )
    }
}

/**
 * OLED modal explaining MUSTMAKE Android v1.0 scope versus the full mustmake.site web app.
 */
@Composable
fun AccessMoreDialog(
    onDismiss: () -> Unit,
    onOpenError: () -> Unit = {}
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(14.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp)
                .clip(cardShape)
                .background(MustMakeColors.ModalSurface)
                .border(1.dp, MustMakeColors.ModalBorder, cardShape)
                .padding(22.dp)
        ) {
            Text(
                text = "Access More on Web",
                color = MustMakeColors.ModalHeading,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                letterSpacing = (-0.02).em
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        append("You are using ")
                        withStyle(
                            SpanStyle(
                                color = MustMakeColors.ModalHeading,
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append("Version 1.0")
                        }
                        append(
                            " of the MUSTMAKE Android app, built for initial launch. " +
                                "Open the "
                        )
                        withStyle(
                            SpanStyle(
                                color = MustMakeColors.ModalHeading,
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append("MUSTMAKE Web App")
                        }
                        append(" (")
                        withStyle(
                            SpanStyle(
                                color = MustMakeColors.ModalHeading,
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append("mustmake.site")
                        }
                        append(") for the full experience:")
                    },
                    color = MustMakeColors.ModalBody,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MustMakeColors.ModalBorder)
                )

                Text(
                    text = "Available on mustmake.site",
                    color = MustMakeColors.ModalHeading,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WEB_APP_FEATURES.forEach { (title, description) ->
                        FeatureBulletRow(title = title, description = description)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        openExternalWebApp(
                            context = context,
                            url = MUSTMAKE_WEB_URL,
                            onError = onOpenError
                        )
                        onDismiss()
                    },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MustMakeColors.OledPillBorder),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MustMakeColors.ModalPrimaryButtonBg,
                        contentColor = MustMakeColors.ModalHeading
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = "Open mustmake.site",
                        color = MustMakeColors.ModalHeading,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                TextButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                ) {
                    Text(
                        text = "Close",
                        color = MustMakeColors.ModalSecondaryAction,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureBulletRow(title: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            color = MustMakeColors.ModalHeading,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = MustMakeColors.ModalHeading,
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append(title)
                }
                append(": ")
                append(description)
            },
            color = MustMakeColors.ModalBody,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun openExternalWebApp(
    context: Context,
    url: String,
    onError: () -> Unit
) {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError()
    }
}
