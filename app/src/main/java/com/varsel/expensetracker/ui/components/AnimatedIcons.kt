package com.varsel.expensetracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Provides a crisp spring-based rotation angle that advances by [stepDegrees] whenever
 * [trigger] is called (e.g., spinning a settings gear or refresh icon on click).
 */
@Composable
fun rememberClickRotation(stepDegrees: Float = 90f): Pair<Float, () -> Unit> {
    var targetAngle by remember { mutableFloatStateOf(0f) }
    val animatedAngle by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "icon_click_rotation"
    )
    return animatedAngle to { targetAngle += stepDegrees }
}

/**
 * Returns a subtle spring scale factor that pops slightly (e.g., to 1.15f) and settles
 * back to 1f whenever [isActive] becomes true or [trigger] is incremented.
 */
@Composable
fun rememberSelectionPopScale(isActive: Boolean, activeScale: Float = 1.14f): Float {
    val scale = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(isActive) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (isActive) {
            scale.animateTo(
                targetValue = activeScale,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }
    return scale.value
}

/**
 * Returns a subtle click bounce scale and trigger callback for non-persistent action buttons.
 */
@Composable
fun rememberClickBounceScale(peakScale: Float = 0.86f): Pair<Float, () -> Unit> {
    var nonce by remember { mutableIntStateOf(0) }
    val scale = remember { Animatable(1f) }

    LaunchedEffect(nonce) {
        if (nonce == 0) return@LaunchedEffect
        scale.animateTo(
            targetValue = peakScale,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    return scale.value to { nonce++ }
}
