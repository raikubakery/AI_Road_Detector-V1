package com.airoad.detector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Cyan = Color(0xFF00E5FF)
val Amber = Color(0xFFFFB300)
val Green = Color(0xFF39D98A)
val Red = Color(0xFFFF5252)

private val DarkScheme = darkColorScheme(
    primary = Cyan, onPrimary = Color(0xFF00222A),
    secondary = Amber, tertiary = Green,
    background = Color(0xFF0A101C), surface = Color(0xFF0A101C),
    surfaceVariant = Color(0xFF121B2D), onSurfaceVariant = Color(0xFFB8C4D6),
    onBackground = Color(0xFFE6EDF7), onSurface = Color(0xFFE6EDF7),
    outline = Color(0xFF2A3A55)
)
private val LightScheme = lightColorScheme(
    primary = Color(0xFF006B7D), secondary = Color(0xFF9A6A00), tertiary = Color(0xFF0B7A4B),
    background = Color(0xFFF4F7FB), surface = Color(0xFFF4F7FB),
    surfaceVariant = Color(0xFFE3EAF4), outline = Color(0xFFB0BED2)
)

@Composable
fun HudTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) { 0 -> isSystemInDarkTheme(); 1 -> true; else -> false }
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
}

@Composable
fun HudCard(
    modifier: Modifier = Modifier,
    border: Color = MaterialTheme.colorScheme.outline,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, border)
    ) {
        Column(Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun HudChip(text: String, color: Color = MaterialTheme.colorScheme.primary, onClick: (() -> Unit)? = null) {
    val base = if (onClick != null) Modifier.clickable { onClick() } else Modifier
    Surface(
        modifier = base,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
    ) {
        Text(
            text, color = color, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
