package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = DigitalPrimary,
    onPrimary = DigitalWhite,
    secondary = DigitalSecondary,
    onSecondary = DigitalWhite,
    tertiary = DigitalTertiary,
    onTertiary = DigitalWhite,
    background = DigitalOffWhite,
    onBackground = DigitalDarkCharcoal,
    surface = DigitalWhite,
    onSurface = DigitalDarkCharcoal,
    outline = DigitalBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = DigitalWhite,
    onPrimary = DigitalDarkCharcoal,
    secondary = DigitalTertiary,
    onSecondary = DigitalDarkCharcoal,
    tertiary = DigitalSlateGray,
    onTertiary = DigitalWhite,
    background = DigitalDarkCharcoal,
    onBackground = DigitalWhite,
    surface = DigitalMediumCharcoal,
    onSurface = DigitalWhite,
    outline = DigitalSecondary
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // We set dynamicColor to false by default to enforce our premium, minimalist "Digital Home" theme
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
