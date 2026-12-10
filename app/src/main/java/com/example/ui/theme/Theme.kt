package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MotoWireDarkColorScheme = darkColorScheme(
  primary = SparkAmber,
  onPrimary = Color(0xFF1A1000),
  primaryContainer = Color(0xFF422800),
  onPrimaryContainer = SparkAmberGlow,
  secondary = VoltCyan,
  onSecondary = Color(0xFF001E2C),
  secondaryContainer = Color(0xFF0A3247),
  onSecondaryContainer = Color(0xFFBAE6FD),
  tertiary = GroundEmerald,
  onTertiary = Color(0xFF002114),
  tertiaryContainer = Color(0xFF064E3B),
  onTertiaryContainer = Color(0xFFA7F3D0),
  background = BlueprintVoid,
  onBackground = TextPrimary,
  surface = BlueprintSurface,
  onSurface = TextPrimary,
  surfaceVariant = BlueprintSurfaceElevated,
  onSurfaceVariant = TextSecondary,
  outline = BlueprintBorder,
  outlineVariant = BlueprintGridMajor,
  error = FaultCrimson,
  onError = Color.White,
  errorContainer = Color(0xFF450A0A),
  onErrorContainer = Color(0xFFFECACA),
)

@Composable
fun MotoWireTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = MotoWireDarkColorScheme,
    typography = MotoWireTypography,
    content = content,
  )
}
