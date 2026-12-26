package com.kajo.chargeguard.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder

class BatteryMonitorService : Service() {
    private val channelId = "charge_guard_monitor"
    private var notified = false
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            if (level < 0) return
            val percent = (level * 100f / scale).toInt()
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val threshold = getSharedPreferences("charge_guard", MODE_PRIVATE)
                .getInt("threshold", 90).coerceIn(50, 100)

            if (charging && percent >= threshold && !notified) {
                notified = true
                notifyLimitReached(percent, threshold)
            } else if (percent < (threshold - 2).coerceAtLeast(0) || !charging) {
                notified = false
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(batteryReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(batteryReceiver, filter)
        }
        val notification = buildNotification("Monitoring battery level")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    private fun notifyLimitReached(percent: Int, threshold: Int) {
        getSystemService(NotificationManager::class.java).notify(
            2,
            Notification.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                .setContentTitle("Charge limit reached")
                .setContentText("Battery is at $percent% (limit $threshold%). Unplug the charger to stop charging.")
                .setAutoCancel(true)
                .build()
        )
    }

    private fun buildNotification(message: String) = Notification.Builder(this, channelId)
        .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
        .setContentTitle("Charge Guard")
        .setContentText(message)
        .setOngoing(true)
        .build()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channelId, "Battery monitoring", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        unregisterReceiver(batteryReceiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}