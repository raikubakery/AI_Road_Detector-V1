package com.airoad.detector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashScreen(m: AppModel) {
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val f = SimpleDateFormat("HH:mm:ss", Locale.ENGLISH)
        while (true) { clock = f.format(Date()); delay(1000) }
    }
    val (warnText, isAlert) = warningFor(m.result)
    val g = m.gps
    val cs = MaterialTheme.colorScheme

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HudCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("AI Road Detector Malaysia", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "$clock • ALWAYS-ON MONITORING • 100% OFFLINE",
                        fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = cs.tertiary
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudChip("☾ " + listOf("AUTO", "DARK", "LIGHT")[m.themeMode]) { m.themeMode = (m.themeMode + 1) % 3 }
                    HudChip(if (m.dim) "DIM HUD ON" else "DIM HUD") { m.dim = !m.dim }
                }
            }
        }

        val bannerColor = if (isAlert) cs.secondary else cs.primary
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = bannerColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, bannerColor)
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = bannerColor)
                Spacer(Modifier.size(12.dp))
                Text(warnText, color = cs.onSurface)
            }
        }

        val shape = RoundedCornerShape(18.dp)
        Box(
            Modifier.fillMaxWidth().height(300.dp).clip(shape).background(Color.Black).border(1.dp, cs.outline, shape)
        ) {
            CameraView(m, Modifier.fillMaxSize())
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HudCard(Modifier.weight(1f).height(180.dp)) {
                Text(
                    "${g.speedKmh.toInt()}", color = cs.primary, fontSize = 64.sp,
                    fontWeight = FontWeight.Light, modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Text(
                    "km/h • HDG ${g.heading}", fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                    color = cs.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Text(
                    "MAX ${g.maxKmh.toInt()} km/h", fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                    color = cs.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            HudCard(Modifier.weight(1f).height(180.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = if (g.locked) cs.tertiary else cs.secondary)
                    Spacer(Modifier.size(6.dp))
                    Text(if (g.locked) "GPS Locked" else "Searching GPS...", fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (g.street.isNotEmpty()) g.street else "Location name needs internet",
                    color = cs.primary, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 3
                )
                Spacer(Modifier.height(6.dp))
                val la = g.lat; val lo = g.lon
                Text(
                    if (la != null && lo != null) "%.4f, %.4f (±%dm)".format(la, lo, g.accuracy.toInt()) else "-",
                    fontSize = 11.sp, color = cs.onSurfaceVariant
                )
                Text(
                    "Trip: %.2f km • %s".format(g.tripKm, fmtDuration(g.tripSeconds)),
                    fontSize = 11.sp, color = cs.onSurfaceVariant
                )
            }
        }
    }
}
