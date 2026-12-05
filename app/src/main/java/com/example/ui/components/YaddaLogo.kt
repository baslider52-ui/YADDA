package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandDarkNavy
import com.example.ui.theme.BrandLightBlue
import com.example.ui.theme.BrandWhite

/**
 * Custom vector geometry matching the YADDA stylized hand-Y logo on a normalized 100x100 grid:
 * - Phase A (leftPath): starts on the leftmost outer curve, sweeps up-right across the left
 *   shoulder, arches over the upper-left finger, and lands at the center diagonal cleft tip.
 * - Phase B (centerPath): continues from the leftmost curve down around the bottom-left corner,
 *   sweeps diagonally up-right through the center, arches over the upper-right finger, and meets
 *   the right shoulder.
 * - Phase C (rightPath): continues from the right shoulder around the rightmost curve and wraps
 *   cleanly down-left to the slanted bottom-right tip.
 * - Three 45-degree diagonal bevel cutouts keep the inner horizontal lips and bottom gap crisp.
 */
object YaddaLogoGeometry {
    const val PHASE_A_END = 0.28f
    const val PHASE_B_END = 0.72f
    const val STROKE_RATIO = 0.064f

    fun buildLeftContourAndUpperArch(scaleX: Float, scaleY: Float): Path = Path().apply {
        fun x(v: Float) = v * scaleX
        fun y(v: Float) = v * scaleY

        moveTo(x(10.8f), y(57.6f))
        cubicTo(x(10.8f), y(51.6f), x(12.6f), y(45.2f), x(21.0f), y(45.2f))
        lineTo(x(34.4f), y(45.2f))
        cubicTo(x(30.2f), y(39.4f), x(27.6f), y(35.4f), x(28.4f), y(31.2f))
        cubicTo(x(29.2f), y(26.6f), x(35.6f), y(26.2f), x(38.6f), y(30.0f))
        lineTo(x(44.2f), y(38.2f))
    }

    fun buildLeftShelfLip(scaleX: Float, scaleY: Float): Path = Path().apply {
        fun x(v: Float) = v * scaleX
        fun y(v: Float) = v * scaleY

        moveTo(x(33.2f), y(45.2f))
        lineTo(x(40.8f), y(45.2f))
    }

    fun buildLowerLeftDiagonalRightArch(scaleX: Float, scaleY: Float): Path = Path().apply {
        fun x(v: Float) = v * scaleX
        fun y(v: Float) = v * scaleY

        moveTo(x(10.8f), y(57.6f))
        cubicTo(x(10.8f), y(64.4f), x(14.8f), y(69.6f), x(22.8f), y(69.6f))
        lineTo(x(34.0f), y(69.6f))
        cubicTo(x(37.8f), y(69.6f), x(40.6f), y(67.8f), x(43.2f), y(64.0f))
        lineTo(x(59.2f), y(32.8f))
        cubicTo(x(62.2f), y(27.0f), x(70.2f), y(27.2f), x(72.8f), y(33.0f))
        cubicTo(x(74.2f), y(36.4f), x(73.2f), y(40.8f), x(69.8f), y(45.2f))
    }

    fun buildRightShelfLip(scaleX: Float, scaleY: Float): Path = Path().apply {
        fun x(v: Float) = v * scaleX
        fun y(v: Float) = v * scaleY

        moveTo(x(71.2f), y(45.2f))
        lineTo(x(61.5f), y(45.2f))
    }

    fun buildRightOuterAndBottom(scaleX: Float, scaleY: Float): Path = Path().apply {
        fun x(v: Float) = v * scaleX
        fun y(v: Float) = v * scaleY

        moveTo(x(69.8f), y(45.2f))
        lineTo(x(79.0f), y(45.2f))
        cubicTo(x(86.6f), y(45.2f), x(89.2f), y(51.4f), x(89.2f), y(57.6f))
        cubicTo(x(89.2f), y(64.4f), x(85.2f), y(69.6f), x(77.2f), y(69.6f))
        lineTo(x(52.6f), y(69.6f))
    }

    fun buildBevelCutouts(scaleX: Float, scaleY: Float): Path = Path().apply {
        fun x(v: Float) = v * scaleX
        fun y(v: Float) = v * scaleY

        // Left shelf 45-deg bevel cutout (clear of upper finger & diagonal)
        moveTo(x(40.6f), y(41.8f))
        lineTo(x(46.2f), y(41.8f))
        lineTo(x(42.5f), y(48.8f))
        lineTo(x(37.0f), y(48.8f))
        close()

        // Right shelf 45-deg bevel cutout (clear of diagonal right edge)
        moveTo(x(59.6f), y(41.8f))
        lineTo(x(65.4f), y(41.8f))
        lineTo(x(61.8f), y(48.8f))
        lineTo(x(56.0f), y(48.8f))
        close()

        // Bottom-right 45-deg bevel cutout (parallel to diagonal bottom)
        moveTo(x(49.4f), y(65.8f))
        lineTo(x(56.6f), y(65.8f))
        lineTo(x(52.0f), y(73.4f))
        lineTo(x(44.8f), y(73.4f))
        close()
    }
}

@Composable
fun YaddaHandMark(
    modifier: Modifier = Modifier,
    drawProgress: Float = 1f,
    showDrawTipHighlight: Boolean = false,
    onDarkBackground: Boolean = true,
    strokeRatio: Float = YaddaLogoGeometry.STROKE_RATIO
) {
    val clampedProgress = drawProgress.coerceIn(0f, 1f)
    val measureA = remember { PathMeasure() }
    val measureB = remember { PathMeasure() }
    val measureC = remember { PathMeasure() }
    val measureLipL = remember { PathMeasure() }
    val measureLipR = remember { PathMeasure() }
    val segmentPath = remember { Path() }

    val startColor = if (onDarkBackground) BrandLightBlue else BrandBlue
    val endColor = if (onDarkBackground) BrandBlue else BrandDarkNavy

    Canvas(
        modifier = modifier.semantics {
            contentDescription = "YADDA sembolü"
        }
    ) {
        if (clampedProgress <= 0f) return@Canvas

        val side = size.minDimension
        val scale = side / 100f
        val offsetX = (size.width - side) / 2f
        val offsetY = (size.height - side) / 2f
        val shift = Offset(offsetX, offsetY)
        val strokeWidth = (side * strokeRatio).coerceAtLeast(2f)

        val pathA = YaddaLogoGeometry.buildLeftContourAndUpperArch(scale, scale).apply {
            if (shift != Offset.Zero) translate(shift)
        }
        val pathLipL = YaddaLogoGeometry.buildLeftShelfLip(scale, scale).apply {
            if (shift != Offset.Zero) translate(shift)
        }
        val pathB = YaddaLogoGeometry.buildLowerLeftDiagonalRightArch(scale, scale).apply {
            if (shift != Offset.Zero) translate(shift)
        }
        val pathLipR = YaddaLogoGeometry.buildRightShelfLip(scale, scale).apply {
            if (shift != Offset.Zero) translate(shift)
        }
        val pathC = YaddaLogoGeometry.buildRightOuterAndBottom(scale, scale).apply {
            if (shift != Offset.Zero) translate(shift)
        }
        val bevelMask = YaddaLogoGeometry.buildBevelCutouts(scale, scale).apply {
            if (shift != Offset.Zero) translate(shift)
        }

        val brush = Brush.linearGradient(
            colors = listOf(startColor, endColor),
            start = Offset(offsetX + side * 0.12f, offsetY + side * 0.34f),
            end = Offset(offsetX + side * 0.88f, offsetY + side * 0.72f)
        )
        val strokeStyle = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        var tipPosition: Offset? = null
        val pAEnd = YaddaLogoGeometry.PHASE_A_END
        val pBEnd = YaddaLogoGeometry.PHASE_B_END

        clipPath(path = bevelMask, clipOp = ClipOp.Difference) {
            if (clampedProgress >= 1f) {
                drawPath(pathA, brush = brush, style = strokeStyle)
                drawPath(pathLipL, brush = brush, style = strokeStyle)
                drawPath(pathB, brush = brush, style = strokeStyle)
                drawPath(pathLipR, brush = brush, style = strokeStyle)
                drawPath(pathC, brush = brush, style = strokeStyle)
            } else if (clampedProgress <= pAEnd) {
                val fracA = (clampedProgress / pAEnd).coerceIn(0f, 1f)
                measureA.setPath(pathA, false)
                val targetA = measureA.length * fracA
                segmentPath.reset()
                measureA.getSegment(0f, targetA, segmentPath, true)
                drawPath(segmentPath, brush = brush, style = strokeStyle)
                if (targetA > 0f) tipPosition = measureA.getPosition(targetA)

                // Reveal left inner lip smoothly once stroke crosses the shelf junction
                if (fracA > 0.35f) {
                    val lipFrac = ((fracA - 0.35f) / 0.35f).coerceIn(0f, 1f)
                    measureLipL.setPath(pathLipL, false)
                    segmentPath.reset()
                    measureLipL.getSegment(0f, measureLipL.length * lipFrac, segmentPath, true)
                    drawPath(segmentPath, brush = brush, style = strokeStyle)
                }
            } else if (clampedProgress <= pBEnd) {
                drawPath(pathA, brush = brush, style = strokeStyle)
                drawPath(pathLipL, brush = brush, style = strokeStyle)

                val fracB = ((clampedProgress - pAEnd) / (pBEnd - pAEnd)).coerceIn(0f, 1f)
                measureB.setPath(pathB, false)
                val targetB = measureB.length * fracB
                segmentPath.reset()
                measureB.getSegment(0f, targetB, segmentPath, true)
                drawPath(segmentPath, brush = brush, style = strokeStyle)
                if (targetB > 0f) tipPosition = measureB.getPosition(targetB)
            } else {
                drawPath(pathA, brush = brush, style = strokeStyle)
                drawPath(pathLipL, brush = brush, style = strokeStyle)
                drawPath(pathB, brush = brush, style = strokeStyle)

                val fracC = ((clampedProgress - pBEnd) / (1f - pBEnd)).coerceIn(0f, 1f)
                val lipRFrac = (fracC / 0.35f).coerceIn(0f, 1f)
                measureLipR.setPath(pathLipR, false)
                segmentPath.reset()
                measureLipR.getSegment(0f, measureLipR.length * lipRFrac, segmentPath, true)
                drawPath(segmentPath, brush = brush, style = strokeStyle)

                measureC.setPath(pathC, false)
                val targetC = measureC.length * fracC
                segmentPath.reset()
                measureC.getSegment(0f, targetC, segmentPath, true)
                drawPath(segmentPath, brush = brush, style = strokeStyle)
                if (targetC > 0f) tipPosition = measureC.getPosition(targetC)
            }
        }

        val activeTip = tipPosition
        if (showDrawTipHighlight && activeTip != null && clampedProgress in 0.01f..0.99f) {
            val glowColor = if (onDarkBackground) BrandWhite else BrandLightBlue
            drawCircle(
                color = glowColor.copy(alpha = 0.16f),
                radius = strokeWidth * 1.25f,
                center = activeTip
            )
            drawCircle(
                color = glowColor.copy(alpha = 0.55f),
                radius = strokeWidth * 0.55f,
                center = activeTip
            )
        }
    }
}

@Composable
fun YaddaHeaderBadge(
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    val corner = (size.value * 0.28f).dp
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(BrandDarkNavy)
            .border(1.dp, BrandLightBlue.copy(alpha = 0.28f), RoundedCornerShape(corner))
            .padding((size.value * 0.10f).dp),
        contentAlignment = Alignment.Center
    ) {
        YaddaHandMark(
            modifier = Modifier.fillMaxSize(),
            drawProgress = 1f,
            onDarkBackground = true,
            strokeRatio = 0.072f
        )
    }
}

/**
 * Compact non-looping hand drawing loader for in-app loading states.
 * Never renders the YADDA wordmark or leftward slide reserved for app launch.
 */
@Composable
fun YaddaHandLoader(
    modifier: Modifier = Modifier,
    symbolSize: Dp = 68.dp,
    label: String? = "Yükleniyor...",
    onDarkBackground: Boolean? = null
) {
    val resolvedDark = onDarkBackground ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        YaddaHandMark(
            modifier = Modifier.size(symbolSize),
            drawProgress = progress.value,
            showDrawTipHighlight = true,
            onDarkBackground = resolvedDark
        )
        if (!label.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (resolvedDark) BrandWhite.copy(alpha = 0.78f)
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
