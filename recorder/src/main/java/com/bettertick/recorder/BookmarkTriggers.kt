package com.bettertick.recorder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import kotlin.math.sqrt

/** Registered only for the life of a user-started capture; not on boot. */
internal class BookmarkTriggers(private val context: Context, private val onMark: (BookmarkKind) -> Unit) :
    SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val detector = ShakeDetector()
    private var shaking = false
    private var screen = false
    private val screenWake = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (screen && intent?.action == Intent.ACTION_SCREEN_ON) onMark(BookmarkKind.SCREEN)
        }
    }

    fun apply(shakeEnabled: Boolean, screenEnabled: Boolean) {
        if (shakeEnabled && !shaking) {
            detector.reset()
            val sensor = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            shaking = sensor != null && sensors?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME) == true
        } else if (!shakeEnabled && shaking) {
            sensors?.unregisterListener(this)
            shaking = false
            detector.reset()
        }
        if (screenEnabled && !screen) {
            runCatching {
                ContextCompat.registerReceiver(
                    context, screenWake, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED,
                )
            }.onSuccess { screen = true }
        } else if (!screenEnabled && screen) {
            runCatching { context.unregisterReceiver(screenWake) }
            screen = false
        }
    }

    fun close() = apply(false, false)

    override fun onSensorChanged(event: SensorEvent) {
        if (!shaking || event.values.size < 3) return
        val (x, y, z) = event.values
        val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (detector.onMagnitude(g, event.timestamp / 1_000_000)) onMark(BookmarkKind.SHAKE)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
