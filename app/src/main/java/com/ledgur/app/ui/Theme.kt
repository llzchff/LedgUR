package com.ledgur.app.ui

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

private val Teal = Color(0xFF0F3D3E)
private val Amber = Color(0xFFE8A33D)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B5E5F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBFE9E7),
    onPrimaryContainer = Teal,
    secondary = Color(0xFF9A6A1E),
    secondaryContainer = Color(0xFFFFDDB0),
    tertiary = Amber,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8DD3D1),
    onPrimary = Teal,
    primaryContainer = Color(0xFF1B5E5F),
    onPrimaryContainer = Color(0xFFBFE9E7),
    secondary = Color(0xFFF2C27A),
    secondaryContainer = Color(0xFF5C3F0E),
    tertiary = Amber,
)

val IncomeGreen = Color(0xFF2E7D32)
val IncomeGreenDark = Color(0xFF81C784)

/** The UI text for the language chosen in Settings. */
val LocalStrings = staticCompositionLocalOf<Strings> { EnglishStrings }

/**
 * One place for motion so every transition feels the same.
 * Modelled on Telegram for Android: quick, decisive ease-out curves for navigation (things arrive fast
 * and settle softly), springs for anything you touch, and short fades.
 */
object Motion {
    /** Fast start, long soft landing - Telegram-style "ease out quint". */
    val EaseOutQuint = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    /** Gentle in-out for things leaving. */
    val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

    const val PUSH_MS = 340
    const val POP_MS = 260

    /** Soft, slightly springy movement for tabs and cards. */
    val screenSpring = spring<IntOffset>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
    val screenSizeSpring = spring<IntSize>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
    val floatSpring = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
    /** A touch of bounce for things you drag and let go. */
    val bouncySpring = spring<Float>(dampingRatio = 0.72f, stiffness = 420f)
    val digitSpring = spring<IntOffset>(dampingRatio = 0.85f, stiffness = 520f)
    val fadeIn = tween<Float>(durationMillis = 220, delayMillis = 30, easing = EaseOutQuint)
    val fadeOut = tween<Float>(durationMillis = 140, easing = EaseInOut)
}

@Composable
fun LedgurTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
