package com.example.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized purposeful motion constants and helpers.
 * Automatically respects [LocalReducedMotion] across all animations.
 */
object MotionTokens {
    const val MICRO_MS = 140
    const val COMPONENT_MS = 220
    const val SCREEN_MS = 280

    fun <T> microTween(reducedMotion: Boolean) = tween<T>(
        durationMillis = if (reducedMotion) 0 else MICRO_MS,
        easing = FastOutSlowInEasing,
    )

    fun <T> componentTween(reducedMotion: Boolean) = tween<T>(
        durationMillis = if (reducedMotion) 0 else COMPONENT_MS,
        easing = FastOutSlowInEasing,
    )

    fun <T> screenTween(reducedMotion: Boolean) = tween<T>(
        durationMillis = if (reducedMotion) 0 else SCREEN_MS,
        easing = FastOutSlowInEasing,
    )

    fun gentleSpring(reducedMotion: Boolean) = if (reducedMotion) {
        tween<Float>(durationMillis = 0)
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    }

    fun <S> screenContentTransform(reducedMotion: Boolean): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        if (reducedMotion) {
            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
        } else {
            (fadeIn(tween(SCREEN_MS, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.985f, animationSpec = tween(SCREEN_MS, easing = FastOutSlowInEasing))) togetherWith
                fadeOut(tween(MICRO_MS, easing = FastOutSlowInEasing))
        }
    }
}

/**
 * Subtle tactile press scale (0.975f) for interactive buttons and cards, honoring reduced motion.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
): Modifier = composed {
    val reducedMotion = FamilyFeastThemeTokens.reducedMotion
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) 0.975f else 1f,
        animationSpec = MotionTokens.microTween(reducedMotion),
        label = "pressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Accessible loading skeleton block with gentle pulse when motion is enabled.
 */
@Composable
fun LoadingSkeletonBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
) {
    val reducedMotion = FamilyFeastThemeTokens.reducedMotion
    val alpha = if (reducedMotion) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "skeletonPulse")
        val animated by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.7f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "skeletonAlpha",
        )
        animated
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)),
    )
}
