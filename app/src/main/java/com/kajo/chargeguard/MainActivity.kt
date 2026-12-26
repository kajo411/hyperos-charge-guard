package com.kajo.chargeguard

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kajo.chargeguard.monitor.BatteryMonitorService

class MainActivity : ComponentActivity() {
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        val preferences = getSharedPreferences("charge_guard", MODE_PRIVATE)
        val savedLimit = preferences.getInt("threshold", 90).coerceIn(50, 100)

        setContent {
            ChargeGuardApp(
                initialLimit = savedLimit,
                onLimitChanged = { value -> preferences.edit().putInt("threshold", value).apply() },
                onMonitoringChanged = { enabled ->
                    val service = Intent(this, BatteryMonitorService::class.java)
                    if (enabled) {
                        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                    } else stopService(service)
                }
            )
        }
    }
}

@Composable
private fun ChargeGuardApp(
    initialLimit: Int,
    onLimitChanged: (Int) -> Unit,
    onMonitoringChanged: (Boolean) -> Unit
) {
    var limit by remember { mutableFloatStateOf(initialLimit.toFloat()) }
    var monitoring by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF9BE7B0),
        background = Color(0xFF090D0B),
        surface = Color(0xFF151B17)
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BatteryChargingFull, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("CHARGE GUARD", style = MaterialTheme.typography.titleMedium)
                }
                Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("ALERT THRESHOLD", style = MaterialTheme.typography.labelMedium)
                        Text("${limit.toInt()}%", style = MaterialTheme.typography.displayLarge)
                        Slider(
                            value = limit,
                            onValueChange = {
                                limit = it
                                onLimitChanged(it.toInt().coerceIn(50, 100))
                            },
                            valueRange = 50f..100f,
                            steps = 49
                        )
                        Text("Notify me when charging reaches this level", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Battery monitoring")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (monitoring) "Monitoring active" else "Monitoring paused", style = MaterialTheme.typography.titleSmall)
                                Text("Runs a foreground service and sends a notification at your selected threshold.", style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = monitoring, onCheckedChange = {
                                monitoring = it
                                onMonitoringChanged(it)
                            })
                        }
                    }
                }
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No-root mode", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "This app uses standard Android battery APIs only. Android does not let ordinary third-party apps cut off charging current directly, so this version alerts you when the threshold is reached. Unplug the charger to stop charging.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Native Kotlin + Jetpack Compose • No root, no shell commands, no hidden kernel writes.", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
