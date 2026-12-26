package com.kajo.chargeguard

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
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
import com.kajo.chargeguard.control.KernelChargeLimit
import com.kajo.chargeguard.monitor.BatteryMonitorService
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        val preferences = getSharedPreferences("charge_guard", MODE_PRIVATE)
        val savedLimit = preferences.getInt("threshold", 90).coerceIn(50, 100)
        val hardwareEnabled = preferences.getBoolean("hardware_cutoff_enabled", false)

        if (hardwareEnabled) {
            thread(name = "charge-limit-restore") {
                val result = KernelChargeLimit.update(this, savedLimit)
                runOnUiThread { Toast.makeText(this, result.message, Toast.LENGTH_LONG).show() }
            }
        }

        setContent {
            ChargeGuardApp(
                initialLimit = savedLimit,
                initialHardwareEnabled = hardwareEnabled,
                onLimitChanged = { value -> preferences.edit().putInt("threshold", value).apply() },
                onLimitCommitted = { value, report ->
                    thread(name = "charge-limit-update") {
                        val result = KernelChargeLimit.update(this, value)
                        runOnUiThread { report(result.success, result.message) }
                    }
                },
                onHardwareCutoffChanged = { enabled, value, report ->
                    thread(name = "charge-limit-toggle") {
                        val result = if (enabled) KernelChargeLimit.enable(this, value)
                            else KernelChargeLimit.disable(this)
                        runOnUiThread { report(result.success, result.message) }
                    }
                },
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
    initialHardwareEnabled: Boolean,
    onLimitChanged: (Int) -> Unit,
    onLimitCommitted: (Int, (Boolean, String) -> Unit) -> Unit,
    onHardwareCutoffChanged: (Boolean, Int, (Boolean, String) -> Unit) -> Unit,
    onMonitoringChanged: (Boolean) -> Unit
) {
    var limit by remember { mutableFloatStateOf(initialLimit.toFloat()) }
    var monitoring by remember { mutableStateOf(false) }
    var hardwareEnabled by remember { mutableStateOf(initialHardwareEnabled) }
    var hardwareStatus by remember {
        mutableStateOf(if (initialHardwareEnabled) "Rechecking kernel support…" else "Not enabled")
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF9BE7B0),
        background = androidx.compose.ui.graphics.Color(0xFF090D0B),
        surface = androidx.compose.ui.graphics.Color(0xFF151B17)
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
                        Text("CHARGE LIMIT", style = MaterialTheme.typography.labelMedium)
                        Text("${limit.toInt()}%", style = MaterialTheme.typography.displayLarge)
                        Slider(
                            value = limit,
                            onValueChange = {
                                limit = it
                                onLimitChanged(it.toInt().coerceIn(50, 100))
                            },
                            onValueChangeFinished = {
                                if (hardwareEnabled) onLimitCommitted(limit.toInt()) { success, message ->
                                    hardwareStatus = message
                                    if (!success) hardwareEnabled = false
                                }
                            },
                            valueRange = 50f..100f,
                            steps = 49
                        )
                        Text("Charge stop threshold", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bolt, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Hardware charge cutoff")
                        }
                        Text(
                            "Uses the standard Linux battery charge-limit control when this firmware exposes it. Root access is required. The app verifies the value read back from the kernel and restores the previous value if the requested limit is rejected.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Enable hardware cutoff", style = MaterialTheme.typography.titleSmall)
                                Text(hardwareStatus, style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(
                                checked = hardwareEnabled,
                                onCheckedChange = { requested ->
                                    hardwareStatus = if (requested) "Requesting root and checking kernel support…" else "Restoring previous kernel setting…"
                                    onHardwareCutoffChanged(requested, limit.toInt()) { success, message ->
                                        hardwareEnabled = if (requested) success else !success
                                        hardwareStatus = message
                                    }
                                }
                            )
                        }
                    }
                }
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Battery monitoring", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (monitoring) "Active" else "Paused", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Switch(checked = monitoring, onCheckedChange = {
                                monitoring = it
                                onMonitoringChanged(it)
                            })
                        }
                        Text("Notifications are a fallback only; hardware cutoff is reported as active only after kernel read-back verification.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, null)
                    Spacer(Modifier.width(8.dp))
                    Text("If hardware control is unavailable, the app can still notify you at the selected limit.")
                }
                Spacer(Modifier.weight(1f))
                Text("This uses only the documented charge_control_end_threshold interface. Unsupported firmware remains in monitoring-only mode.", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}