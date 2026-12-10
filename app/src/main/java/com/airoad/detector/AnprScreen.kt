package com.airoad.detector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AnprScreen(m: AppModel) {
    val cs = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var uncertainOnly by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PlateRecord?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val all = remember(m.store.version) { m.store.plates() }
    val q = query.uppercase().filter { it.isLetterOrDigit() || it == ' ' }.trim()
    val qCompact = q.replace(" ", "")
    val shown = all.filter { p ->
        (!uncertainOnly || p.uncertain) &&
            (qCompact.isEmpty() || p.plate.contains(qCompact) || stateOf(p.plate).uppercase().contains(q))
    }

    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Text("Number Plate Recognition", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))

        Button(
            onClick = { m.scanningPlates = !m.scanningPlates },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (m.scanningPlates) Color(0xFFD32F2F) else cs.primary,
                contentColor = if (m.scanningPlates) Color.White else cs.onPrimary
            )
        ) { Text(if (m.scanningPlates) "Stop scanning" else "Scan Malaysian Plate From Live Camera") }

        if (m.scanningPlates) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black)) {
                CameraView(m, Modifier.fillMaxSize())
            }
            Text(
                "Point at the rear of a vehicle, close enough that the plate is clearly readable.",
                fontSize = 11.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Search plate (e.g. VAA 1234, W, Sabah)") },
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = !uncertainOnly, onClick = { uncertainOnly = false }, label = { Text("All (${all.size})") })
            FilterChip(selected = uncertainOnly, onClick = { uncertainOnly = true },
                label = { Text("Uncertain Only (${all.count { it.uncertain }})") })
            Spacer(Modifier.weight(1f))
            if (all.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("Delete all", color = Red) }
        }
        Spacer(Modifier.height(8.dp))

        if (shown.isEmpty()) {
            Text("No plates yet. Tap the scan button and aim at a vehicle.", color = cs.onSurfaceVariant)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { it.id }) { p -> PlateCard(p, m, onEdit = { editing = p }) }
        }
    }

    editing?.let { rec ->
        var text by remember(rec.id) { mutableStateOf(rec.plate) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Correct plate") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it.uppercase().filter { c -> c.isLetterOrDigit() } }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (text.length >= 2) m.store.updatePlate(rec.id, text, 100, false)
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete all plates?") },
            text = { Text("This removes every saved plate and image from this phone.") },
            confirmButton = { TextButton(onClick = { m.store.deleteAllPlates(); confirmClear = false }) { Text("Delete", color = Red) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PlateCard(p: PlateRecord, m: AppModel, onEdit: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val accent = if (p.uncertain) cs.secondary else cs.tertiary
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        color = cs.surfaceVariant, border = BorderStroke(1.5.dp, accent)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val img = remember(p.imagePath) { p.imagePath?.let { loadThumb(it, 2) } }
            if (img != null) {
                Image(img, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.width(110.dp).height(70.dp).clip(RoundedCornerShape(8.dp)))
            } else {
                Box(Modifier.width(110.dp).height(70.dp).clip(RoundedCornerShape(8.dp)).background(Color.DarkGray))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp), color = Color.Black,
                        border = BorderStroke(1.dp, Color.White)
                    ) {
                        Text(
                            formatPlate(p.plate), color = Color.White, fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold, fontSize = 18.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${p.confidence}%", color = accent, fontSize = 12.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    p.vehicle.replaceFirstChar { it.uppercase() } + " • " + if (p.uncertain) "UNCERTAIN — VERIFY" else "OK",
                    color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium
                )
                val gps = if (p.lat != null && p.lon != null) " • GPS: %.4f, %.4f".format(p.lat, p.lon) else ""
                Text(fmtTime(p.timeMs) + gps, fontSize = 10.sp, color = cs.onSurfaceVariant)
            }
            Column {
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = cs.primary) }
                IconButton(onClick = { m.store.deletePlate(p.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = cs.onSurfaceVariant)
                }
            }
        }
    }
}
