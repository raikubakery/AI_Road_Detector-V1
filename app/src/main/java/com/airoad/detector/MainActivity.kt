package com.airoad.detector

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

private fun granted(ctx: android.content.Context, perm: String) =
    ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

@Composable
fun App() {
    val ctx = LocalContext.current
    val model = remember { AppModel(ctx) }
    var camOk by remember { mutableStateOf(granted(ctx, Manifest.permission.CAMERA)) }
    var tab by remember { mutableIntStateOf(0) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        camOk = granted(ctx, Manifest.permission.CAMERA)
        model.gps.start()
    }
    LaunchedEffect(Unit) {
        if (!camOk) launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        else if (!granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION)) launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        else model.gps.start()
    }
    DisposableEffect(Unit) { onDispose { model.shutdown() } }
    LaunchedEffect(model.selected, model.nnapi) { model.reload() }
    LaunchedEffect(model.conf, model.iou, model.running, model.scanningPlates) { model.applySettings() }
    LaunchedEffect(model.dim) {
        (ctx as? Activity)?.window?.let { w ->
            val lp = w.attributes
            lp.screenBrightness = if (model.dim) 0.15f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            w.attributes = lp
        }
    }

    HudTheme(model.themeMode) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                model.models.isEmpty() -> Message(
                    "No .onnx models found in app/src/main/assets.\nRun scripts/export_models.py (or build with the GitHub Action) and rebuild."
                )
                !camOk -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.Center) {
                    Text("Camera permission is required. Video is processed on this phone only and is never uploaded.")
                    Button(
                        onClick = { launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
                        modifier = Modifier.padding(top = 16.dp)
                    ) { Text("Grant permissions") }
                }
                else -> Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                            val items = listOf("Dash", "Live AI", "ANPR", "Videos")
                            val icons = listOf(Icons.Default.Home, Icons.Default.PlayArrow, Icons.Default.List, Icons.Default.DateRange)
                            items.forEachIndexed { i, label ->
                                NavigationBarItem(
                                    selected = tab == i, onClick = { tab = i },
                                    icon = { Icon(icons[i], contentDescription = label) },
                                    label = { Text(label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = Amber.copy(alpha = 0.25f),
                                        selectedIconColor = Amber, selectedTextColor = Amber
                                    )
                                )
                            }
                        }
                    }
                ) { pad ->
                    Box(Modifier.padding(pad).fillMaxSize()) {
                        when (tab) {
                            0 -> DashScreen(model)
                            1 -> LiveScreen(model)
                            2 -> AnprScreen(model)
                            else -> VideosScreen(model)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.Center) { Text(text) }
}
