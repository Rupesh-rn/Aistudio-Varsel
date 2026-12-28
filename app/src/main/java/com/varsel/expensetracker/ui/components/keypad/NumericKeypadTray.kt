package com.varsel.expensetracker.ui.components.keypad

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.KeyboardReturn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.varsel.expensetracker.util.numeric.ExpressionEvalResult
import com.varsel.expensetracker.util.numeric.NumericKeypadMode
import kotlinx.coroutines.delay

/**
 * Renders the sleek, ultra-compact, theme-aligned numeric keypad tray inside a dim-free
 * bottom dialog window so it stacks cleanly above full screens, `ModalBottomSheet`s, and
 * `AlertDialog`s while keeping the active inline field crisp and readable above it.
 *
 * There is no top accessory layer—calculated results appear directly inside the wide `=`
 * pill button on the bottom row (occupying the extra width freed by removing `00`).
 */
@Composable
internal fun NumericKeypadTrayDialog(controller: NumericKeypadController) {
    val activeSession = controller.activeSession
    var retainedSession by remember { mutableStateOf<NumericKeypadSession?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(activeSession) {
        if (activeSession != null) {
            retainedSession = activeSession
            visible = true
        } else if (retainedSession != null) {
            visible = false
            delay(200)
            retainedSession = null
        }
    }

    val renderSession = activeSession ?: retainedSession ?: return

    Dialog(
        onDismissRequest = { controller.dismiss() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setDimAmount(0f)
            window.setBackgroundDrawableResource(android.R.color.transparent)
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        }

        val view = LocalView.current
        val lightHaptic = remember(view) {
            {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                Unit
            }
        }
        val confirmHaptic = remember(view) {
            {
                val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.CONTEXT_CLICK
                }
                view.performHapticFeedback(constant)
                Unit
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Transparent tap-to-dismiss area above the compact tray
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickableNoRipple { controller.dismiss() }
            )

            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    initialOffsetY = { it }
                ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
                exit = slideOutVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    targetOffsetY = { it }
                ) + fadeOut()
            ) {
                NumericKeypadTrayContent(
                    session = renderSession,
                    onDigit = {
                        lightHaptic()
                        controller.onDigit(it)
                    },
                    onDecimal = {
                        lightHaptic()
                        controller.onDecimal()
                    },
                    onOperator = {
                        lightHaptic()
                        controller.onOperator(it)
                    },
                    onPercent = {
                        lightHaptic()
                        controller.onPercent()
                    },
                    onBackspace = {
                        lightHaptic()
                        controller.onBackspace()
                    },
                    onClear = {
                        confirmHaptic()
                        controller.onClear()
                    },
                    onPrimaryAction = {
                        if (renderSession.hasOperator) {
                            if (controller.onEquals()) confirmHaptic()
                        } else {
                            if (controller.onEnter()) confirmHaptic()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun NumericKeypadTrayContent(
    session: NumericKeypadSession,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (String) -> Unit,
    onPercent: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("custom_numeric_keypad_tray"),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
        shadowElevation = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (session.mode == NumericKeypadMode.CALCULATOR) {
                CalculatorKeypadGrid(
                    hasOperator = session.hasOperator,
                    previewResult = session.previewResult,
                    onDigit = onDigit,
                    onDecimal = onDecimal,
                    onOperator = onOperator,
                    onPercent = onPercent,
                    onBackspace = onBackspace,
                    onClear = onClear,
                    onPrimaryAction = onPrimaryAction
                )
            } else {
                IntegerKeypadGrid(
                    onDigit = onDigit,
                    onBackspace = onBackspace,
                    onClear = onClear,
                    onEnter = onPrimaryAction
                )
            }
        }
    }
}

@Composable
private fun CalculatorKeypadGrid(
    hasOperator: Boolean,
    previewResult: ExpressionEvalResult,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (String) -> Unit,
    onPercent: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    val digitBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val digitFg = MaterialTheme.colorScheme.onSurface
    val opBg = MaterialTheme.colorScheme.secondaryContainer
    val opFg = MaterialTheme.colorScheme.onSecondaryContainer
    val utilityBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val utilityFg = MaterialTheme.colorScheme.onSurfaceVariant
    val clearBg = MaterialTheme.colorScheme.tertiaryContainer
    val clearFg = MaterialTheme.colorScheme.onTertiaryContainer

    val keyHeight = 56.dp

    // Row 1: AC, %, ÷, ⌫
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KeypadPillKey(
            label = "AC",
            containerColor = clearBg,
            contentColor = clearFg,
            height = keyHeight,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            testTag = "keypad_key_clear",
            modifier = Modifier.weight(1f),
            onClick = onClear
        )
        KeypadPillKey(
            label = "%",
            containerColor = opBg,
            contentColor = opFg,
            height = keyHeight,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            testTag = "keypad_key_percent",
            modifier = Modifier.weight(1f),
            onClick = onPercent
        )
        KeypadPillKey(
            label = "÷",
            containerColor = opBg,
            contentColor = opFg,
            height = keyHeight,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            testTag = "keypad_key_divide",
            modifier = Modifier.weight(1f),
            onClick = { onOperator("÷") }
        )
        KeypadIconKey(
            icon = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = "Backspace (hold to clear)",
            containerColor = utilityBg,
            contentColor = utilityFg,
            height = keyHeight,
            testTag = "keypad_key_backspace",
            modifier = Modifier.weight(1f),
            onClick = onBackspace,
            onLongClick = onClear
        )
    }

    // Row 2: 7, 8, 9, ×
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (d in listOf("7", "8", "9")) {
            KeypadPillKey(
                label = d,
                containerColor = digitBg,
                contentColor = digitFg,
                height = keyHeight,
                testTag = "keypad_key_$d",
                modifier = Modifier.weight(1f),
                onClick = { onDigit(d) }
            )
        }
        KeypadPillKey(
            label = "×",
            containerColor = opBg,
            contentColor = opFg,
            height = keyHeight,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            testTag = "keypad_key_multiply",
            modifier = Modifier.weight(1f),
            onClick = { onOperator("×") }
        )
    }

    // Row 3: 4, 5, 6, −
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (d in listOf("4", "5", "6")) {
            KeypadPillKey(
                label = d,
                containerColor = digitBg,
                contentColor = digitFg,
                height = keyHeight,
                testTag = "keypad_key_$d",
                modifier = Modifier.weight(1f),
                onClick = { onDigit(d) }
            )
        }
        KeypadPillKey(
            label = "−",
            containerColor = opBg,
            contentColor = opFg,
            height = keyHeight,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            testTag = "keypad_key_minus",
            modifier = Modifier.weight(1f),
            onClick = { onOperator("−") }
        )
    }

    // Row 4: 1, 2, 3, +
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (d in listOf("1", "2", "3")) {
            KeypadPillKey(
                label = d,
                containerColor = digitBg,
                contentColor = digitFg,
                height = keyHeight,
                testTag = "keypad_key_$d",
                modifier = Modifier.weight(1f),
                onClick = { onDigit(d) }
            )
        }
        KeypadPillKey(
            label = "+",
            containerColor = opBg,
            contentColor = opFg,
            height = keyHeight,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            testTag = "keypad_key_plus",
            modifier = Modifier.weight(1f),
            onClick = { onOperator("+") }
        )
    }

    // Row 5: [ 0 | . ] [ = result / ↵ ] — split into two equal halves so columns lock precisely
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KeypadPillKey(
                label = "0",
                containerColor = digitBg,
                contentColor = digitFg,
                height = keyHeight,
                testTag = "keypad_key_0",
                modifier = Modifier.weight(1f),
                onClick = { onDigit("0") }
            )
            KeypadPillKey(
                label = ".",
                containerColor = digitBg,
                contentColor = digitFg,
                height = keyHeight,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                testTag = "keypad_key_decimal",
                modifier = Modifier.weight(1f),
                onClick = onDecimal
            )
        }

        PrimaryResultActionKey(
            hasOperator = hasOperator,
            previewResult = previewResult,
            height = keyHeight,
            modifier = Modifier.weight(1f),
            onClick = onPrimaryAction
        )
    }
}

@Composable
private fun IntegerKeypadGrid(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEnter: () -> Unit
) {
    val digitBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val digitFg = MaterialTheme.colorScheme.onSurface
    val utilityBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val utilityFg = MaterialTheme.colorScheme.onSurfaceVariant

    val keyHeight = 58.dp

    for (row in listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in row) {
                KeypadPillKey(
                    label = d,
                    containerColor = digitBg,
                    contentColor = digitFg,
                    height = keyHeight,
                    testTag = "keypad_key_$d",
                    modifier = Modifier.weight(1f),
                    onClick = { onDigit(d) }
                )
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KeypadIconKey(
            icon = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = "Backspace (hold to clear)",
            containerColor = utilityBg,
            contentColor = utilityFg,
            height = keyHeight,
            testTag = "keypad_key_backspace",
            modifier = Modifier.weight(1f),
            onClick = onBackspace,
            onLongClick = onClear
        )
        KeypadPillKey(
            label = "0",
            containerColor = digitBg,
            contentColor = digitFg,
            height = keyHeight,
            testTag = "keypad_key_0",
            modifier = Modifier.weight(1f),
            onClick = { onDigit("0") }
        )
        PrimaryResultActionKey(
            hasOperator = false,
            previewResult = ExpressionEvalResult.Empty,
            height = keyHeight,
            modifier = Modifier.weight(1f),
            onClick = onEnter
        )
    }
}

/**
 * Wide primary pill button that displays:
 * - The **Enter (`↵`)** icon when the field holds a plain number (or Integer mode)
 * - **`= <result>`** directly inside the button while an arithmetic expression is active
 * - An inline error tint (e.g. `Can't divide by 0`) when evaluation fails
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PrimaryResultActionKey(
    hasOperator: Boolean,
    previewResult: ExpressionEvalResult,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isError = hasOperator && previewResult is ExpressionEvalResult.Error
    val targetBg = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val targetFg = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    val containerColor by animateColorAsState(
        targetValue = targetBg,
        label = "primary_key_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = targetFg,
        label = "primary_key_fg"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "primary_key_scale"
    )
    val shape = RoundedCornerShape(18.dp)

    val displayState = when {
        !hasOperator -> PrimaryKeyState.Enter
        previewResult is ExpressionEvalResult.Calculated -> PrimaryKeyState.Result("= ${previewResult.formatted}")
        previewResult is ExpressionEvalResult.Error -> PrimaryKeyState.Error(previewResult.message)
        else -> PrimaryKeyState.Result("=")
    }

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor),
                onClick = onClick
            )
            .padding(horizontal = 12.dp)
            .testTag(
                when (displayState) {
                    PrimaryKeyState.Enter -> "keypad_key_enter"
                    is PrimaryKeyState.Result -> "keypad_key_equals"
                    is PrimaryKeyState.Error -> "keypad_key_error"
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = displayState,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.9f)) togetherWith
                    (fadeOut() + scaleOut(targetScale = 0.9f))
            },
            label = "primary_key_content"
        ) { state ->
            when (state) {
                PrimaryKeyState.Enter -> {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardReturn,
                        contentDescription = "Apply value",
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                is PrimaryKeyState.Result -> {
                    val adaptiveSize = when {
                        state.text.length <= 7 -> 23.sp
                        state.text.length <= 10 -> 19.sp
                        state.text.length <= 13 -> 16.sp
                        state.text.length <= 16 -> 14.sp
                        else -> 12.5.sp
                    }
                    Text(
                        text = state.text,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = adaptiveSize,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("keypad_equals_result_text")
                    )
                }
                is PrimaryKeyState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("keypad_equals_error_text")
                    )
                }
            }
        }
    }
}

private sealed interface PrimaryKeyState {
    data object Enter : PrimaryKeyState
    data class Result(val text: String) : PrimaryKeyState
    data class Error(val message: String) : PrimaryKeyState
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadPillKey(
    label: String,
    containerColor: Color,
    contentColor: Color,
    height: Dp,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 23.sp,
    fontWeight: FontWeight = FontWeight.Medium,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "key_scale_$label"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor),
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontFeatureSettings = "tnum"
            ),
            color = contentColor,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadIconKey(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    height: Dp,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "icon_key_scale"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return this.combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
    )
}
