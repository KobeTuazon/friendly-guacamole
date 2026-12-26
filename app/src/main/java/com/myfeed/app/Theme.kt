package com.myfeed.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Sheet = Color(0xFF1B1B1D)
val Glass = Color(0xE62E2E33)
val GlassEdge = Color(0x1AFFFFFF)
val Accent = Color(0xFFA9B8FF)
val OnAccent = Color(0xFF12163A)
val Muted = Color(0xFFA5A5AD)
val Divider = Color(0xFF2C2C30)
val FollowUpBubble = Color(0xFF272B45)
val Danger = Color(0xFFFFB4AB)

private val colors = darkColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    background = Color(0xFF0D0D0E),
    onBackground = Color(0xFFECEDF1),
    surface = Sheet,
    onSurface = Color(0xFFECEDF1),
    onSurfaceVariant = Muted,
    surfaceContainerLow = Color(0xFF252528),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, content = content)
