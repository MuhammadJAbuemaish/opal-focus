package com.opalfocus.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opalfocus.app.ui.theme.OpalColors
import com.opalfocus.app.ui.theme.OpalFocusTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Builds the horizontally feathered brush whose soft ~18% transition advances cleanly left-to-right.
 */
fun featheredFillBrush(
    progress: Float,
    fillColor: Color,
    trackColor: Color,
    featherWidth: Float = 0.18f
): Brush {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.001f) return Brush.horizontalGradient(listOf(trackColor, trackColor))
    if (p >= 0.999f) return Brush.horizontalGradient(listOf(fillColor, fillColor))
    val halfFeather = featherWidth / 2f
    val startFade = (p - halfFeather).coerceIn(0f, 0.99f)
    val endFade = (p + halfFeather).coerceIn(startFade + 0.005f, 1f)
    return Brush.horizontalGradient(
        colorStops = arrayOf(
            0.0f to fillColor,
            startFade to fillColor,
            endFade to trackColor,
            1.0f to trackColor
        )
    )
}

/**
 * Zero-recomposition-per-frame tactile Hold button matching Opal reference:
 * - Idle: Muted Rose (#B84A60) pill with soft black radial blobs at top-center & bottom-center
 * - Holding: spring scale 0.95f, dark track #222222 with feathered Bright Rose #E8546F fill, label -> "Keep holding..."
 * - Real VibrationEffect amplitude ramp via HapticRampController, cancelled safely on release/disposal
 * - TalkBack custom action accessibility support
 */
@Composable
fun HoldToConfirmButton(
    label: String,
    holdLabel: String,
    holdMillis: Int = 2000,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    idleColor: Color = OpalColors.RoseMuted,
    activeFillColor: Color = OpalColors.RoseBright,
    trackColor: Color = Color(0xFF222222),
    textColor: Color = Color.White,
    enabled: Boolean = true,
    doneLabel: String = "Done"
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val ramp = remember(context) { HapticRampController(context) }
    val machine = remember { HoldButtonStateMachine() }
    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var showDoneFlash by remember { mutableStateOf(false) }

    DisposableEffect(ramp) {
        onDispose {
            ramp.cancel()
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isHolding) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "holdSpringScale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.45f)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(label = label) {
                        if (enabled) {
                            ramp.playConfirmClick()
                            onConfirm()
                            true
                        } else {
                            false
                        }
                    }
                )
            }
            .drawWithCache {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                val topBlobBrush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.40f), Color.Transparent),
                    center = Offset(size.width * 0.5f, 0f),
                    radius = size.width * 0.42f
                )
                val bottomBlobBrush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.40f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height),
                    radius = size.width * 0.42f
                )
                onDrawBehind {
                    val p = progress.value
                    if (showDoneFlash) {
                        drawRoundRect(
                            color = Color.White,
                            cornerRadius = corner,
                            size = Size(size.width, size.height)
                        )
                    } else {
                        if (isHolding || p > 0.002f) {
                            drawRoundRect(
                                brush = featheredFillBrush(
                                    progress = p,
                                    fillColor = activeFillColor,
                                    trackColor = trackColor
                                ),
                                cornerRadius = corner,
                                size = Size(size.width, size.height)
                            )
                        } else {
                            drawRoundRect(
                                color = idleColor,
                                cornerRadius = corner,
                                size = Size(size.width, size.height)
                            )
                        }
                        // Subtle top-center & bottom-center organic dark radial blobs stay anchored cleanly
                        drawRect(brush = topBlobBrush)
                        drawRect(brush = bottomBlobBrush)
                    }
                }
            }
            .pointerInput(enabled, holdMillis) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (showDoneFlash) return@awaitEachGesture
                    isHolding = true
                    machine.onPressDown()
                    ramp.startRamp(holdMillis)
                    val animJob = scope.launch {
                        progress.snapTo(0f)
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = holdMillis, easing = LinearEasing)
                        )
                        val result = machine.onProgressTick(1f)
                        if (result is HoldState.Completed) {
                            isHolding = false
                            showDoneFlash = true
                            ramp.playConfirmClick()
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            try {
                                delay(300L)
                            } finally {
                                progress.snapTo(0f)
                                showDoneFlash = false
                                machine.onReset()
                            }
                            onConfirm()
                        }
                    }
                    waitForUpOrCancellation()
                    if (animJob.isActive && !showDoneFlash) {
                        animJob.cancel()
                        ramp.cancel()
                        isHolding = false
                        machine.onReleaseBeforeComplete()
                        scope.launch {
                            progress.animateTo(0f, animationSpec = tween(250))
                            machine.onReset()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            val visualState = when {
                showDoneFlash -> 2
                isHolding -> 1
                else -> 0
            }
            AnimatedContent(
                targetState = visualState,
                transitionSpec = { fadeIn(tween(130)) togetherWith fadeOut(tween(100)) },
                label = "holdLabelSwap"
            ) { state ->
                Text(
                    text = when (state) {
                        2 -> doneLabel
                        1 -> holdLabel
                        else -> label
                    },
                    color = if (state == 2) Color(0xFF050505) else textColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun HoldToConfirmButtonPreview() {
    OpalFocusTheme {
        Box(modifier = Modifier.padding(20.dp)) {
            HoldToConfirmButton(
                label = "Hold to leave",
                holdLabel = "Keep holding...",
                onConfirm = {}
            )
        }
    }
}
