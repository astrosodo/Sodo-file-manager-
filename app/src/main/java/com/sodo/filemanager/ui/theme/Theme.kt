package com.sodo.filemanager.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

/** ألوان التمييز الثابتة المتاحة في الإعدادات. */
val SeedColors: List<Pair<String, Long>> = listOf(
    "بنفسجي" to 0xFF6750A4L,
    "أزرق" to 0xFF0061A4L,
    "أخضر" to 0xFF386A20L,
    "برتقالي" to 0xFF8B5000L,
    "أحمر" to 0xFFB3261EL,
    "فيروزي" to 0xFF006A6AL,
)

/**
 * seed = 0 يعني Material You الديناميكي على أندرويد 12+،
 * وإلا يُستخدم لون ARGB ثابت.
 */
@Composable
fun SodoTheme(
    darkTheme: Boolean? = null,
    seed: Long = 0L,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isDark = darkTheme ?: isSystemInDarkTheme()
    val fallback = if (seed == 0L) 0xFF6750A4L else seed

    val scheme = when {
        seed == 0L && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        isDark -> darkScheme(Color(fallback))
        else -> lightScheme(Color(fallback))
    }

    MaterialTheme(colorScheme = scheme, content = content)
}

private fun lightScheme(seed: Color) = lightColorScheme(
    primary = seed,
    onPrimary = Color.White,
    primaryContainer = lerp(seed, Color.White, 0.82f),
    onPrimaryContainer = lerp(seed, Color.Black, 0.35f),
    secondary = lerp(seed, Color.Black, 0.2f),
    onSecondary = Color.White,
    secondaryContainer = lerp(seed, Color.White, 0.86f),
    onSecondaryContainer = lerp(seed, Color.Black, 0.3f),
    tertiary = lerp(seed, Color.White, 0.25f),
)

private fun darkScheme(seed: Color) = darkColorScheme(
    primary = lerp(seed, Color.White, 0.55f),
    onPrimary = lerp(seed, Color.Black, 0.7f),
    primaryContainer = lerp(seed, Color.Black, 0.4f),
    onPrimaryContainer = lerp(seed, Color.White, 0.8f),
    secondary = lerp(seed, Color.White, 0.45f),
    secondaryContainer = lerp(seed, Color.Black, 0.5f),
    onSecondaryContainer = lerp(seed, Color.White, 0.75f),
)
