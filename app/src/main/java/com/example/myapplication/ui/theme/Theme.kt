package com.example.myapplication.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BiteRealColorScheme =
    darkColorScheme(
        primary = FoodieOrange,
        onPrimary = Color.White,
        primaryContainer = FoodieOrangeLight,
        onPrimaryContainer = Color.White,
        secondary = FoodieAmber,
        onSecondary = Color.Black,
        tertiary = FoodieGreen,
        background = DarkBackground,
        onBackground = TextPrimary,
        surface = DarkSurface,
        onSurface = TextPrimary,
        surfaceVariant = DarkSurfaceElevated,
        onSurfaceVariant = TextSecondary,
        outline = DarkBorder,
    )

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BiteRealColorScheme,
        typography = Typography,
        content = content,
    )
}
