package xyz.lukioff.nyatime.ui.components

import android.widget.ImageView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import xyz.lukioff.nyatime.data.ThemeInfo
import xyz.lukioff.nyatime.data.ThemeRepository
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun LiveDigitView(
    theme: ThemeInfo,
    digit: Int,
    modifier: Modifier = Modifier,
    animateGif: Boolean = true,
    livingBounce: Boolean = false,
    phaseIndex: Int = 0,
    maxHeightPx: Int = 180
) {
    val context = LocalContext.current

    val bounceModifier = if (livingBounce && !theme.animated) {
        val infiniteTransition = rememberInfiniteTransition(label = "living_digit_$phaseIndex")
        val progress by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
        val angle = (progress + phaseIndex * 0.18f) * 2.0 * PI
        val wave = sin(angle).toFloat()
        Modifier.graphicsLayer {
            translationY = wave * 4f
            scaleX = 1f - wave * 0.025f
            scaleY = 1f + wave * 0.025f
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier.then(bounceModifier),
        contentAlignment = Alignment.Center
    ) {
        if (theme.animated && animateGif) {
            val drawable = remember(theme.id, digit) {
                ThemeRepository.loadPreviewDrawable(context, theme, digit)
            }
            if (drawable != null) {
                DisposableEffect(drawable) {
                    drawable.start()
                    onDispose { drawable.stop() }
                }
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            adjustViewBounds = true
                        }
                    },
                    update = { iv ->
                        iv.setImageDrawable(drawable)
                        if (!drawable.isRunning) drawable.start()
                    },
                    modifier = Modifier.fillMaxSize()
                )
                return@Box
            }
        }

        val bitmap = remember(theme.id, digit, maxHeightPx) {
            ThemeRepository.loadStaticBitmap(context, theme, digit, maxHeightPx).asImageBitmap()
        }
        Image(
            bitmap = bitmap,
            contentDescription = digit.toString(),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}
