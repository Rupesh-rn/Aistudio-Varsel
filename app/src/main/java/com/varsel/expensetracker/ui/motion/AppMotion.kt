package com.varsel.expensetracker.ui.motion

import android.os.Build
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.UUID

/**
 * Shared motion tokens and helpers implementing VarSel's screen transitions,
 * frosted backdrop blur for overlays, and smooth in-screen data animations.
 */
object AppMotion {
    const val FADE_THROUGH_OUT_MS = 700
    const val FADE_THROUGH_IN_MS = 700
    const val FADE_THROUGH_DELAY_MS = 0

    const val SHARED_AXIS_ENTER_MS = 700
    const val SHARED_AXIS_EXIT_MS = 700
    const val SHARED_AXIS_FADE_IN_MS = 700
    const val SHARED_AXIS_FADE_OUT_MS = 700
    const val SHARED_AXIS_SLIDE_FRACTION = 0.08f

    const val BACKDROP_BLUR_MS = 240
    const val MODAL_BLUR_DP = 12
    const val LOCK_BLUR_DP = 22

    const val DATA_ANIM_MS = 520

    /** Material 3 Emphasized Decelerate — smooth settle for in-screen visuals. */
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

    /** Material 3 Emphasized Accelerate — crisp exit without lingering. */
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    fun fadeThroughEnter(): EnterTransition =
        fadeIn(
            animationSpec = tween(
                durationMillis = FADE_THROUGH_IN_MS,
                delayMillis = FADE_THROUGH_DELAY_MS,
                easing = FastOutSlowInEasing
            )
        )

    fun fadeThroughExit(): ExitTransition =
        fadeOut(
            animationSpec = tween(
                durationMillis = FADE_THROUGH_OUT_MS,
                easing = FastOutSlowInEasing
            )
        )

    fun sharedAxisXEnter(forward: Boolean): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(
                durationMillis = SHARED_AXIS_ENTER_MS,
                easing = FastOutSlowInEasing
            ),
            initialOffsetX = { fullWidth ->
                val offset = (fullWidth * SHARED_AXIS_SLIDE_FRACTION).toInt()
                if (forward) offset else -offset
            }
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = SHARED_AXIS_FADE_IN_MS,
                easing = FastOutSlowInEasing
            )
        )

    fun sharedAxisXExit(forward: Boolean): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(
                durationMillis = SHARED_AXIS_EXIT_MS,
                easing = FastOutSlowInEasing
            ),
            targetOffsetX = { fullWidth ->
                val offset = (fullWidth * SHARED_AXIS_SLIDE_FRACTION).toInt()
                if (forward) -offset else offset
            }
        ) + fadeOut(
            animationSpec = tween(
                durationMillis = SHARED_AXIS_FADE_OUT_MS,
                easing = FastOutSlowInEasing
            )
        )

    val supportsBackdropBlur: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

/**
 * Reference-counted backdrop blur coordinator so overlapping overlays
 * (lock screen, sheets, dialogs) smoothly blur the underlying app shell
 * without racing or flashing when dismissed.
 */
@Stable
class BackdropBlurController {
    private val requests = mutableStateMapOf<String, Dp>()

    val targetRadius: Dp
        get() = requests.values.maxOrNull() ?: 0.dp

    fun acquire(token: String, radius: Dp) {
        requests[token] = radius
    }

    fun release(token: String) {
        requests.remove(token)
    }
}

val LocalBackdropBlurController = staticCompositionLocalOf<BackdropBlurController?> { null }

@Composable
fun rememberBackdropBlurController(): BackdropBlurController = remember { BackdropBlurController() }

/**
 * Requests the underlying app shell to apply a frosted blur while this
 * composable is in composition and [active] is true.
 */
@Composable
fun RegisterBackdropBlur(
    active: Boolean = true,
    radius: Dp = AppMotion.MODAL_BLUR_DP.dp
) {
    val controller = LocalBackdropBlurController.current ?: return
    val token = remember { UUID.randomUUID().toString() }

    DisposableEffect(controller, active, radius) {
        if (active) {
            controller.acquire(token, radius)
        } else {
            controller.release(token)
        }
        onDispose {
            controller.release(token)
        }
    }
}

/**
 * Animates a GPU-backed blur behind overlays on Android 12+ (API 31+).
 * Skips applying the RenderEffect entirely when radius is 0.dp so idle
 * scrolling incurs zero overhead, and gracefully becomes a no-op below API 31.
 */
fun Modifier.animatedBackdropBlur(targetRadius: Dp): Modifier = composed {
    if (!AppMotion.supportsBackdropBlur) {
        this
    } else {
        val animatedRadius by animateDpAsState(
            targetValue = targetRadius,
            animationSpec = tween(
                durationMillis = AppMotion.BACKDROP_BLUR_MS,
                easing = AppMotion.EmphasizedDecelerate
            ),
            label = "backdrop_blur_radius"
        )
        if (animatedRadius > 0.dp) {
            this.blur(
                radius = animatedRadius,
                edgeTreatment = BlurredEdgeTreatment.Rectangle
            )
        } else {
            this
        }
    }
}

/**
 * Smoothly interpolates a Double (preserving full precision for large rupee figures)
 * whenever [targetValue] changes.
 */
@Composable
fun rememberAnimatedDouble(
    targetValue: Double,
    durationMillis: Int = AppMotion.DATA_ANIM_MS
): Double {
    var displayed by remember { mutableDoubleStateOf(targetValue) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(targetValue) {
        val start = displayed
        if (start == targetValue) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMillis,
                easing = AppMotion.EmphasizedDecelerate
            )
        ) {
            displayed = start + (targetValue - start) * value.toDouble()
        }
        displayed = targetValue
    }

    return displayed
}

/**
 * Animates a fraction from [initialValue] to [targetValue] on first composition
 * and smoothly retargets whenever [targetValue] changes (e.g. category progress bars,
 * monthly comparison bars).
 */
@Composable
fun rememberAnimatedProgress(
    targetValue: Float,
    durationMillis: Int = AppMotion.DATA_ANIM_MS,
    delayMillis: Int = 0,
    initialValue: Float = 0f
): Float {
    val anim = remember { Animatable(initialValue) }

    LaunchedEffect(targetValue, delayMillis) {
        anim.animateTo(
            targetValue = targetValue,
            animationSpec = tween(
                durationMillis = durationMillis,
                delayMillis = delayMillis,
                easing = AppMotion.EmphasizedDecelerate
            )
        )
    }

    return anim.value
}
