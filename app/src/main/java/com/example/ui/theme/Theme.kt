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

private val DarkColorScheme = darkColorScheme(
    primary = GcamAmber, // Light Steel Blue: #D0E4FF
    secondary = GcamMediumGrey, // Slate gray: #2F3033
    background = GcamDarkGrey, // Deep Elegant background: #1A1C1E
    surface = GcamMediumGrey,
    onPrimary = GcamBlack,
    onSecondary = ElegantText,
    onBackground = ElegantText,
    onSurface = ElegantText
)

private val LightColorScheme = DarkColorScheme // Standardize both to follow Elegant Dark aesthetic!

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force dark theme for GCam's elegant viewport
  dynamicColor: Boolean = false, // Enforce handcrafted Elegant theme
  content: @Composable () -> Unit,
) {
  val colorScheme = DarkColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
