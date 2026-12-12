package com.ledgur.app.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Telegram-style page stack with one level:
 *  - the page slides in from the right over the base screen,
 *  - the base screen drifts left (parallax) and dims,
 *  - swipe right anywhere on the page to go back; it follows your finger and springs back if you let go early,
 *  - Android's predictive back gesture drives the same animation.
 *
 * [target] is the page to show (null = no page). [onPop] must set it back to null.
 */
@Composable
fun <T : Any> PushStack(
    target: T?,
    onPop: () -> Unit,
    modifier: Modifier = Modifier,
    base: @Composable () -> Unit,
    page: @Composable (T) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // 0 = page fully shown, 1 = page fully off-screen to the right.
    val progress = remember { Animatable(1f) }
    var drag by remember { mutableFloatStateOf(0f) }
    var shown by remember { mutableStateOf(target) }
    var widthPx by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(target) {
        if (target != null) {
            if (shown == null) progress.snapTo(1f)
            shown = target
            progress.animateTo(0f, tween(Motion.PUSH_MS, easing = Motion.EaseOutQuint))
        } else if (shown != null) {
            progress.animateTo(1f, tween(Motion.POP_MS, easing = Motion.EaseOutQuint))
            shown = null
            drag = 0f
        }
    }

    PredictiveBackHandler(enabled = target != null) { events ->
        try {
            events.collect { e -> progress.snapTo(e.progress.coerceIn(0f, 1f)) }
            onPop()
        } catch (e: CancellationException) {
            scope.launch { progress.animateTo(0f, Motion.bouncySpring) }
            throw e
        }
    }

    fun current(): Float = (progress.value + drag).coerceIn(0f, 1f)

    val dragState = rememberDraggableState { delta -> drag += delta / widthPx }

    Box(modifier.fillMaxSize().onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (shown != null) translationX = -widthPx * 0.28f * (1f - current())
                }
                .drawWithContent {
                    drawContent()
                    val dim = if (shown != null) 0.22f * (1f - current()) else 0f
                    if (dim > 0f) drawRect(Color.Black.copy(alpha = dim))
                },
        ) { base() }

        val pageItem = shown
        if (pageItem != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = current()
                        translationX = widthPx * p
                        shadowElevation = 18.dp.toPx() * (1f - p)
                    }
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Horizontal,
                        enabled = target != null,
                        onDragStopped = { velocity ->
                            val p = current()
                            progress.snapTo(p)
                            drag = 0f
                            if (p > 0.33f || velocity > 1400f) onPop() else progress.animateTo(0f, Motion.bouncySpring)
                        },
                    ),
            ) { page(pageItem) }
        }
    }
}

/**
 * Numbers that roll digit by digit when they change, like Telegram's counters.
 * Digits are keyed from the right so units stay in place when the number grows.
 */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    Row(modifier.animateContentSize()) {
        val n = text.length
        text.forEachIndexed { i, ch ->
            key(n - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = { digitTransition(initialState, targetState) },
                    label = "digit",
                ) { c ->
                    Text(c.toString(), style = style, color = color, fontWeight = fontWeight)
                }
            }
        }
    }
}

private fun digitTransition(from: Char, to: Char): ContentTransform {
    val spec = if (from.isDigit() && to.isDigit()) {
        val up = to > from
        (slideInVertically(Motion.digitSpring) { h -> if (up) h else -h } + fadeIn(Motion.fadeIn)) togetherWith
            (slideOutVertically(Motion.digitSpring) { h -> if (up) -h else h } + fadeOut(Motion.fadeOut))
    } else {
        fadeIn(Motion.fadeIn) togetherWith fadeOut(Motion.fadeOut)
    }
    return spec using SizeTransform(clip = true)
}
