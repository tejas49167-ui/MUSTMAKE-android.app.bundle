package com.mustmake.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mustmake.app.model.ExerciseCatalog
import com.mustmake.app.model.ExerciseDefinition
import com.mustmake.app.ui.theme.InterFontFamily
import com.mustmake.app.ui.theme.MustMakeColors

/**
 * Shared topbar matching .topbar + #navbar .topbar .logo in style.css / style-after.css.
 */
@Composable
fun MustMakeTopBar(
    onBrandClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val brandModifier = if (onBrandClick != null) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onBrandClick
            )
        } else {
            Modifier
        }

        Text(
            text = "MUSTMAKE",
            color = MustMakeColors.TextPrimary,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = 0.04.em,
            modifier = brandModifier
        )
    }
}

/**
 * Exact Compose replica of doit.html (.exercise-library-page -> #exerciseGrid -> .exercise-grid).
 */
@Composable
fun DoitScreen(
    onExerciseSelected: (ExerciseDefinition) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MustMakeColors.PageBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        MustMakeTopBar()

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(
                items = ExerciseCatalog.exercises,
                key = { it.slug }
            ) { exercise ->
                ExerciseGridCard(
                    exercise = exercise,
                    onClick = { onExerciseSelected(exercise) }
                )
            }
        }
    }
}

/**
 * Shared 4:3 #000 rounded-12dp exercise demonstration thumbnail.
 */
@Composable
fun ExerciseMediaBox(
    exercise: ExerciseDefinition,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(12.dp))
            .background(MustMakeColors.MediaBg),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = exercise.imageRes),
            contentDescription = "${exercise.name} demonstration",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Mirrors .exercise-card in style-after.css:702-713 & style.css:3272-3465:
 * transparent card, 4:3 #000 rounded-12dp media box, centered 15sp Medium title.
 */
@Composable
private fun ExerciseGridCard(
    exercise: ExerciseDefinition,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ExerciseMediaBox(exercise = exercise)

        Text(
            text = exercise.name,
            color = MustMakeColors.TextPrimary,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 18.dp)
        )
    }
}
