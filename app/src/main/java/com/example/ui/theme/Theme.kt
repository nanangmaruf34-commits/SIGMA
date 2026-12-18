package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = SigmaCyanBright,
    onPrimary = SigmaNavyDeep,
    primaryContainer = SigmaCyanContainerDark,
    onPrimaryContainer = SigmaCyanContainerLight,
    secondary = SigmaGoldBright,
    onSecondary = SigmaNavyDeep,
    secondaryContainer = SigmaGoldContainerDark,
    onSecondaryContainer = SigmaGoldContainerLight,
    background = SigmaNavyDeep,
    onBackground = SigmaDarkOnSurface,
    surface = SigmaNavySurface,
    onSurface = SigmaDarkOnSurface,
    surfaceVariant = SigmaNavyElevated,
    onSurfaceVariant = SigmaDarkOnSurfaceVariant,
    error = SigmaErrorDark,
    onError = SigmaNavyDeep,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = SigmaCyanPrimary,
    onPrimary = Color.White,
    primaryContainer = SigmaCyanContainerLight,
    onPrimaryContainer = SigmaNavyDeep,
    secondary = SigmaGoldAccent,
    onSecondary = Color.White,
    secondaryContainer = SigmaGoldContainerLight,
    onSecondaryContainer = SigmaNavyDeep,
    background = SigmaLightBackground,
    onBackground = SigmaLightOnSurface,
    surface = SigmaLightSurface,
    onSurface = SigmaLightOnSurface,
    surfaceVariant = SigmaLightSurfaceVariant,
    onSurfaceVariant = SigmaLightOnSurfaceVariant,
    error = SigmaErrorRed,
    onError = Color.White,
  )

@Composable
fun SigmaTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = SigmaTypography,
    content = content,
  )
}
