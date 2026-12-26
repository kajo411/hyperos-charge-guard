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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        primary = androidx.compose.ui.graphics.Color(0xFF9BE7B0),
        background = androidx.compose.ui.graphics.Color(0xFF090D0B),
        surface = androidx.compose.ui.graphics.Color(0xFF151B17)
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BatteryChargingFull, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("CHARGE GUARD", style = MaterialTheme.typography.titleMedium)
                }
                Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("CHARGE LIMIT", style = MaterialTheme.typography.labelMedium)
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
                        Text("Alert threshold", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bolt, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Charging control")
                        }
                        Text("Automatic hardware cutoff is not yet available on this device profile. This version monitors battery level and notifies you at the selected limit; it does not disconnect power.", style = MaterialTheme.typography.bodyMedium)
                        Text("Control status: monitoring only", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Battery monitoring", style = MaterialTheme.typography.titleMedium)
                        Text(if (monitoring) "Active while service runs" else "Paused", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = monitoring, onCheckedChange = {
                        monitoring = it
                        onMonitoringChanged(it)
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, null)
                    Spacer(Modifier.width(8.dp))
                    Text("A notification appears when the battery reaches the selected threshold.")
                }
                Spacer(Modifier.weight(1f))
                Text("HyperOS compatibility varies by device, firmware and privileges.", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}