package com.opalfocus.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.opalfocus.app.ui.theme.OpalFocusTheme

/**
 * Pure Canvas-drawn 7-Segment Beveled Hexagonal Retro LCD Clock matching Opal reference:
 * - #111111 outer bezel with subtle top rim highlight
 * - Inner screen vertical gradient #6F97AA (top) -> #3E6A82 (bottom), radius 20dp
 * - Unlit ghost "8" segments at ~12% alpha
 * - Lit beveled black segments + per-second blinking colon + bottom inner glass highlight line
 */
@Composable
fun LcdClock(
    remainingMillis: Long,
    isRunningGlow: Boolean = true,
    modifier: Modifier = Modifier
) {
    val totalSec = (remainingMillis / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L

    // Show HH:MM if >= 1 hour (or MM:SS if < 1 hour); colon blinks once per second while running
    val colonVisible = !isRunningGlow || (totalSec % 2L == 0L)
    val leftNum = if (hrs > 0) hrs.coerceAtMost(99).toInt() else mins.toInt()
    val rightNum = if (hrs > 0) mins.toInt() else secs.toInt()

    val d0 = leftNum / 10
    val d1 = leftNum % 10
    val d2 = rightNum / 10
    val d3 = rightNum % 10

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        if (isRunningGlow) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 300.dp)
                    .height(152.dp)
                    .drawWithCache {
                        val glow = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF477287).copy(alpha = 0.28f),
                                Color(0xFF1B3A2D).copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.width * 0.52f
                        )
                        onDrawBehind { drawCircle(brush = glow) }
                    }
            )
        }

        // Sleek brushed metallic rim around dark chassis matching Opal hardware LCD
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0A0B0D),
            border = BorderStroke(
                2.dp,
                Brush.verticalGradient(
                    listOf(Color(0xFF7B838A), Color(0xFF1E2226), Color(0xFF53595E))
                )
            ),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 278.dp)
                .height(130.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(6.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .drawWithCache {
                        val plateBrush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF769CB0),
                                Color(0xFF5A8094),
                                Color(0xFF3E6173)
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.48f),
                            radius = size.width * 0.68f
                        )
                        onDrawBehind { drawRect(brush = plateBrush) }
                    }
                    .border(
                        width = 1.5.dp,
                        brush = Brush.verticalGradient(listOf(Color(0x55000000), Color(0x33FFFFFF))),
                        shape = RoundedCornerShape(22.dp)
                    )
            ) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val colonSlotW = w * 0.085f
                    val gap = w * 0.042f
                    val digitW = (w - colonSlotW - gap * 3f) / 4f
                    val digitH = h

                    drawSevenSegmentDigit(d0, Offset(0f, 0f), digitW, digitH)
                    drawSevenSegmentDigit(d1, Offset(digitW + gap, 0f), digitW, digitH)

                    // Square/rectangular LCD colon blocks matching Opal digital clock reference
                    val colonX = digitW * 2f + gap * 1.5f + colonSlotW * 0.5f
                    val dotW = (digitW * 0.145f).coerceIn(4.dp.toPx(), 6.dp.toPx())
                    val dotH = (dotW * 1.32f)
                    val dotColor = Color(0xFF05090D)
                    val dotAlpha = if (colonVisible) 0.94f else 0.11f
                    drawRect(
                        color = dotColor.copy(alpha = dotAlpha),
                        topLeft = Offset(colonX - dotW * 0.5f, digitH * 0.32f - dotH * 0.5f),
                        size = androidx.compose.ui.geometry.Size(dotW, dotH)
                    )
                    drawRect(
                        color = dotColor.copy(alpha = dotAlpha),
                        topLeft = Offset(colonX - dotW * 0.5f, digitH * 0.68f - dotH * 0.5f),
                        size = androidx.compose.ui.geometry.Size(dotW, dotH)
                    )

                    val rightStart = digitW * 2f + gap * 2f + colonSlotW
                    drawSevenSegmentDigit(d2, Offset(rightStart, 0f), digitW, digitH)
                    drawSevenSegmentDigit(d3, Offset(rightStart + digitW + gap, 0f), digitW, digitH)
                }

                // Bottom inner glass reflection highlight line
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.88f)
                        .padding(bottom = 3.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.24f), Color.Transparent)
                            )
                        )
                )
            }
        }
    }
}

// Bits: top(0), topRight(1), bottomRight(2), bottom(3), bottomLeft(4), topLeft(5), middle(6)
private val SEGMENT_MASKS = intArrayOf(
    0b0111111, // 0
    0b0000110, // 1
    0b1011011, // 2
    0b1001111, // 3
    0b1100110, // 4
    0b1101101, // 5
    0b1111101, // 6
    0b0000111, // 7
    0b1111111, // 8
    0b1101111  // 9
)

private fun DrawScope.drawSevenSegmentDigit(
    digit: Int,
    topLeft: Offset,
    w: Float,
    h: Float
) {
    val mask = SEGMENT_MASKS[digit.coerceIn(0, 9)]
    val t = (w * 0.21f).coerceAtLeast(3.dp.toPx())
    val bevel = t * 0.46f
    val sep = (t * 0.135f).coerceAtLeast(1.2.dp.toPx())
    val midY = h * 0.5f

    val litColor = Color(0xFF05090D).copy(alpha = 0.95f)
    val ghostColor = Color(0xFF05090D).copy(alpha = 0.11f)

    fun colorFor(bit: Int): Color = if ((mask and (1 shl bit)) != 0) litColor else ghostColor

    fun hSeg(x1: Float, x2: Float, yCenter: Float): Path = Path().apply {
        val half = t / 2f
        moveTo(topLeft.x + x1 + bevel, topLeft.y + yCenter - half)
        lineTo(topLeft.x + x2 - bevel, topLeft.y + yCenter - half)
        lineTo(topLeft.x + x2, topLeft.y + yCenter)
        lineTo(topLeft.x + x2 - bevel, topLeft.y + yCenter + half)
        lineTo(topLeft.x + x1 + bevel, topLeft.y + yCenter + half)
        lineTo(topLeft.x + x1, topLeft.y + yCenter)
        close()
    }

    fun vSeg(xCenter: Float, y1: Float, y2: Float): Path = Path().apply {
        val half = t / 2f
        moveTo(topLeft.x + xCenter, topLeft.y + y1)
        lineTo(topLeft.x + xCenter + half, topLeft.y + y1 + bevel)
        lineTo(topLeft.x + xCenter + half, topLeft.y + y2 - bevel)
        lineTo(topLeft.x + xCenter, topLeft.y + y2)
        lineTo(topLeft.x + xCenter - half, topLeft.y + y2 - bevel)
        lineTo(topLeft.x + xCenter - half, topLeft.y + y1 + bevel)
        close()
    }

    val halfT = t / 2f
    drawPath(hSeg(halfT + sep, w - halfT - sep, halfT), colorFor(0))
    drawPath(vSeg(w - halfT, halfT + sep, midY - sep), colorFor(1))
    drawPath(vSeg(w - halfT, midY + sep, h - halfT - sep), colorFor(2))
    drawPath(hSeg(halfT + sep, w - halfT - sep, h - halfT), colorFor(3))
    drawPath(vSeg(halfT, midY + sep, h - halfT - sep), colorFor(4))
    drawPath(vSeg(halfT, halfT + sep, midY - sep), colorFor(5))
    drawPath(hSeg(halfT + sep, w - halfT - sep, midY), colorFor(6))
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun LcdClockPreview() {
    OpalFocusTheme {
        Box(modifier = Modifier.padding(24.dp)) {
            LcdClock(remainingMillis = 29 * 60_000L + 58_000L, isRunningGlow = true)
        }
    }
}
