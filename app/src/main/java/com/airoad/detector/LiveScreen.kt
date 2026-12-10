package com.airoad.detector

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LiveScreen(m: AppModel) {
    var showSettings by remember { mutableStateOf(false) }
    var showGallery by remember { mutableStateOf(false) }

    if (showGallery) {
        GalleryScreen(m) { showGallery = false }
    } else {
        val r = m.result
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            CameraView(m, Modifier.fillMaxSize())
            Column(Modifier.fillMaxSize().padding(10.dp)) {
                HudCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${familyName(m.selected)} Object Detection", fontWeight = FontWeight.Medium, fontSize = 17.sp)
                            Text(
                                "${prettyModel(m.selected)} · ${r.provider.ifEmpty { "..." }} · ${r.inputSize}px",
                                fontSize = 11.sp, color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudChip("FPS ${"%.1f".format(r.fps)}", MaterialTheme.colorScheme.tertiary)
                    HudChip("OBJECTS ${r.tracks.size}")
                    HudChip("LATENCY ${r.inferenceMs}ms", MaterialTheme.colorScheme.secondary)
                }
                if (r.status != "Running" && r.status != "Ready") {
                    Spacer(Modifier.height(6.dp))
                    HudChip(r.status, MaterialTheme.colorScheme.secondary)
                }
                Spacer(Modifier.weight(1f))

                HudCard(Modifier.fillMaxWidth()) {
                    val perClass = r.tracks.groupingBy { it.label }.eachCount()
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (perClass.isEmpty()) HudChip("no objects")
                        perClass.forEach { (label, n) -> HudChip("$label ×$n", Color(classColor(label))) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { m.running = true }, enabled = !m.running, modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White)
                        ) { Text("Start Detection", maxLines = 1, fontSize = 13.sp) }
                        Button(
                            onClick = { m.running = false }, enabled = m.running, modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F), contentColor = Color.White)
                        ) { Text("Stop Detection", maxLines = 1, fontSize = 13.sp) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(onClick = { m.front = !m.front }, modifier = Modifier.weight(1f)) {
                            Text(if (m.front) "Front" else "Rear", fontSize = 13.sp)
                        }
                        FilledTonalButton(onClick = { m.pipeline.captureRequested = true }, modifier = Modifier.weight(1f)) {
                            Text("Capture", fontSize = 13.sp)
                        }
                        FilledTonalButton(onClick = { showGallery = true }, modifier = Modifier.weight(1f)) {
                            Text("Gallery", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    if (showSettings) SettingsDialog(m) { showSettings = false }
}

@Composable
fun SettingsDialog(m: AppModel, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
        title = { Text("Detection settings") },
        text = {
            Column {
                Text("Model", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    m.models.forEach { name ->
                        FilterChip(selected = name == m.selected, onClick = { m.selected = name },
                            label = { Text(name.removeSuffix(".onnx")) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Confidence ${"%.2f".format(m.conf)}", style = MaterialTheme.typography.labelMedium)
                Slider(value = m.conf, onValueChange = { m.conf = it }, valueRange = 0.1f..0.9f)
                Text("IoU ${"%.2f".format(m.iou)}", style = MaterialTheme.typography.labelMedium)
                Slider(value = m.iou, onValueChange = { m.iou = it }, valueRange = 0.1f..0.9f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Try NNAPI (GPU/NPU)")
                        Text("Falls back to CPU if unsupported. Compare FPS on your phone.", fontSize = 11.sp)
                    }
                    Switch(checked = m.nnapi, onCheckedChange = { m.nnapi = it })
                }
            }
        }
    )
}

@Composable
fun GalleryScreen(m: AppModel, onBack: () -> Unit) {
    val items = remember(m.store.version) { m.store.captures() }
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Gallery (${items.size})", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onBack) { Text("Back to camera") }
        }
        Spacer(Modifier.height(10.dp))
        if (items.isEmpty()) Text("No captures yet. Press Capture on the Live AI screen.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.id }) { c ->
                HudCard(Modifier.fillMaxWidth()) {
                    val img = remember(c.path) { loadThumb(c.path, 2) }
                    if (img != null) {
                        Image(img, contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(220.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("${fmtTime(c.timeMs)} • ${c.objects} objects • ${familyName(c.model)}", fontSize = 12.sp)
                    if (c.lat != null && c.lon != null) Text("GPS: %.4f, %.4f".format(c.lat, c.lon), fontSize = 11.sp)
                    TextButton(onClick = { m.store.deleteCapture(c) }) { Text("Delete", color = Red) }
                }
            }
        }
    }
}
