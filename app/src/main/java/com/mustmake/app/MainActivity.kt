package com.mustmake.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.mustmake.app.audio.SoundCuePlayer
import com.mustmake.app.model.ExerciseDefinition
import com.mustmake.app.ui.components.MustMakeToastHost
import com.mustmake.app.ui.components.rememberMustMakeToastState
import com.mustmake.app.ui.screens.DoitScreen
import com.mustmake.app.ui.screens.ExerciseMonitorScreen
import com.mustmake.app.ui.theme.MustMakeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            MustMakeTheme {
                val context = LocalContext.current
                val soundCuePlayer = remember(context) { SoundCuePlayer(context.applicationContext) }
                DisposableEffect(soundCuePlayer) {
                    onDispose { soundCuePlayer.release() }
                }

                val toastState = rememberMustMakeToastState()
                var selectedExercise by remember { mutableStateOf<ExerciseDefinition?>(null) }

                Box(modifier = Modifier.fillMaxSize()) {
                    val currentExercise = selectedExercise
                    if (currentExercise == null) {
                        DoitScreen(
                            onExerciseSelected = { exercise ->
                                selectedExercise = exercise
                            }
                        )
                    } else {
                        key(currentExercise.slug) {
                            ExerciseMonitorScreen(
                                exercise = currentExercise,
                                soundCuePlayer = soundCuePlayer,
                                onShowToast = toastState::show,
                                onBack = { selectedExercise = null }
                            )
                        }
                    }

                    MustMakeToastHost(state = toastState)
                }
            }
        }
    }
}
