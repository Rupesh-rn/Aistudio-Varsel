package com.varsel.expensetracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Displays a calm, straight M3 linear progress track at rest and temporarily animates into
 * an expressive wavy motion only when the progress value changes after initial composition.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReactiveWavyProgressBar(
    progress: Float,
    color: Color,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier: Modifier = Modifier
) {
    val clampedTarget = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "reactive_progress_value"
    )

    var hasInitialized by remember { mutableStateOf(false) }
    var lastObserved by remember { mutableFloatStateOf(clampedTarget) }
    val waveAmplitude = remember { Animatable(0f) }

    LaunchedEffect(clampedTarget) {
        if (!hasInitialized) {
            hasInitialized = true
            lastObserved = clampedTarget
            return@LaunchedEffect
        }
        if (abs(clampedTarget - lastObserved) > 0.001f) {
            lastObserved = clampedTarget
            waveAmplitude.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            delay(1400L)
            waveAmplitude.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 420)
            )
        }
    }

    LinearWavyProgressIndicator(
        progress = { animatedProgress },
        modifier = modifier,
        color = color,
        trackColor = trackColor,
        amplitude = { waveAmplitude.value }
    )
}
