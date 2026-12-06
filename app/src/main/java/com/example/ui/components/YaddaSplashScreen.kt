package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandDarkNavy
import com.example.ui.theme.BrandWhite
import com.example.ui.theme.PlusJakartaSansFamily
import kotlinx.coroutines.delay

/**
 * Full 5-stage launch splash screen (~1.9s total):
 * 1-2. Draw hand symbol continuously from left outer contour -> two upper fingers -> center diagonal stem.
 * 3. Pause briefly (~300ms) with symbol centered alone.
 * 4. Smoothly shift symbol left while YADDA wordmark reveals on the right as a centered lockup.
 * 5. Hold briefly and invoke onSplashFinished() to transition into the app.
 */
@Composable
fun YaddaSplashScreen(
    onSplashFinished: () -> Unit
) {
    val drawProgress = remember { Animatable(0f) }
    val revealProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Stage 1 & 2: Continuous hand contour + Y-stem drawing (~850ms)
        drawProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
        )
        // Stage 3: Rest centered alone (~300ms)
        delay(300L)
        // Stage 4: Shift symbol left & reveal YADDA wordmark on right (~400ms)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
        )
        // Stage 5: Hold completed lockup briefly before transition (~350ms)
        delay(350L)
        onSplashFinished()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandDarkNavy)
            .safeDrawingPadding()
            .testTag("yadda_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val isCompactWidth = maxWidth < 360.dp
        val symbolSize = if (isCompactWidth) 58.dp else 68.dp
        val gap = if (isCompactWidth) 12.dp else 16.dp
        val wordStyle = remember(isCompactWidth) {
            TextStyle(
                fontFamily = PlusJakartaSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (isCompactWidth) 28.sp else 34.sp,
                letterSpacing = 3.5.sp,
                color = BrandWhite
            )
        }

        val textMeasurer = rememberTextMeasurer()
        val measuredWordWidthPx = remember(wordStyle, density.fontScale) {
            textMeasurer.measure(text = "YADDA", style = wordStyle).size.width.toFloat()
        }

        val symbolSizePx = with(density) { symbolSize.toPx() }
        val gapPx = with(density) { gap.toPx() }
        val slideExtraPx = with(density) { 14.dp.toPx() }
        val availableWidthPx = with(density) { (maxWidth - 32.dp).toPx().coerceAtLeast(1f) }
        val totalLockupWidthPx = symbolSizePx + gapPx + measuredWordWidthPx
        val lockupScale = (availableWidthPx / totalLockupWidthPx).coerceIn(0.45f, 1f)

        val r = revealProgress.value
        val symbolScale = (1.22f - 0.22f * r) * lockupScale
        val scaledGapPx = gapPx * lockupScale
        val scaledSymbolPx = symbolSizePx * lockupScale
        val scaledWordWidthPx = measuredWordWidthPx * lockupScale
        val finalSymbolOffsetX = -(scaledGapPx + scaledWordWidthPx) / 2f
        val finalWordOffsetX = (scaledSymbolPx + scaledGapPx) / 2f

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            YaddaHandMark(
                drawProgress = drawProgress.value,
                showDrawTipHighlight = true,
                onDarkBackground = true,
                modifier = Modifier
                    .size(symbolSize)
                    .graphicsLayer {
                        scaleX = symbolScale
                        scaleY = symbolScale
                        translationX = finalSymbolOffsetX * r
                    }
            )

            Text(
                text = "YADDA",
                style = wordStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.graphicsLayer {
                    alpha = r
                    scaleX = lockupScale
                    scaleY = lockupScale
                    translationX = finalWordOffsetX + (1f - r) * slideExtraPx * lockupScale
                }
            )
        }
    }
}
