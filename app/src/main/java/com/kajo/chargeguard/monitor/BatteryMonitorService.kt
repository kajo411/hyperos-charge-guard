package com.kajo.chargeguard.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
            val percent = level * 100 / scale
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (charging && percent >= 90 && !notified) {
                notified = true
                notifyLimitReached(percent)
            } else if (percent < 88 || !charging) notified = false
        }
    }
    override fun onCreate() {
        super.onCreate()
        createChannel()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        startForeground(1, buildNotification("Monitoring battery level"))
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY
    private fun notifyLimitReached(percent: Int) {
        getSystemService(NotificationManager::class.java).notify(2,
            Notification.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                .setContentTitle("Charge limit reached")
                .setContentText("Battery is at $percent%. Unplug the charger to stop charging.")
                .setAutoCancel(true).build())
    }
    private fun buildNotification(message: String) = Notification.Builder(this, channelId)
        .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
        .setContentTitle("Charge Guard").setContentText(message).setOngoing(true).build()
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channelId, "Battery monitoring", NotificationManager.IMPORTANCE_LOW))
    }
    override fun onDestroy() { unregisterReceiver(batteryReceiver); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}