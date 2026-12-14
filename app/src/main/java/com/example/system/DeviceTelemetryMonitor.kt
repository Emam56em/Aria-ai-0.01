package com.example.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.model.DeviceTelemetry
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DeviceTelemetryMonitor(private val context: Context) {

    private val appContext = context.applicationContext

    fun observeTelemetry(refreshIntervalMs: Long = 5_000L): Flow<DeviceTelemetry> = callbackFlow {
        var latestLux: Float? = null
        val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.isNotEmpty()) {
                    latestLux = event.values[0]
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (lightSensor != null) {
            sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }

        val networkCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && cm != null) {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    trySend(readSnapshot(latestLux))
                }

                override fun onLost(network: Network) {
                    trySend(readSnapshot(latestLux))
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    trySend(readSnapshot(latestLux))
                }
            }.also { cb ->
                runCatching { cm.registerDefaultNetworkCallback(cb) }
            }
        } else {
            null
        }

        val ticker = launch {
            while (isActive) {
                trySend(readSnapshot(latestLux))
                delay(refreshIntervalMs)
            }
        }

        awaitClose {
            ticker.cancel()
            if (lightSensor != null) {
                sensorManager.unregisterListener(listener)
            }
            if (networkCallback != null && cm != null) {
                runCatching { cm.unregisterNetworkCallback(networkCallback) }
            }
        }
    }

    fun readSnapshot(ambientLux: Float? = null): DeviceTelemetry {
        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPercent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?: Int.MIN_VALUE
        val tempC = if (rawTemp > 0) rawTemp / 10f else null
        val rawVoltage = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, Int.MIN_VALUE)
            ?: Int.MIN_VALUE
        val voltageV = if (rawVoltage > 0) rawVoltage / 1000f else null

        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem.toFloat() / BYTES_PER_GB
        val availRamGb = memInfo.availMem.toFloat() / BYTES_PER_GB
        val usedRamGb = (totalRamGb - availRamGb).coerceAtLeast(0f)
        val ramPercent = if (memInfo.totalMem > 0L) {
            (((memInfo.totalMem - memInfo.availMem) * 100L) / memInfo.totalMem).toInt().coerceIn(0, 100)
        } else 0

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageBytes = statFs.totalBytes
        val availStorageBytes = statFs.availableBytes
        val totalStorageGb = totalStorageBytes.toFloat() / BYTES_PER_GB
        val freeStorageGb = availStorageBytes.toFloat() / BYTES_PER_GB
        val storagePercent = if (totalStorageBytes > 0L) {
            (((totalStorageBytes - availStorageBytes) * 100L) / totalStorageBytes).toInt().coerceIn(0, 100)
        } else 0

        val (networkLabel, online) = readNetworkState()
        val timeFmt = SimpleDateFormat("EEE, dd MMM • HH:mm", Locale.getDefault())

        return DeviceTelemetry(
            batteryPercent = batteryPercent,
            charging = charging,
            batteryTempC = tempC,
            batteryVoltageV = voltageV,
            ramUsedGb = usedRamGb,
            ramTotalGb = totalRamGb,
            ramPercent = ramPercent,
            storageFreeGb = freeStorageGb,
            storageTotalGb = totalStorageGb,
            storagePercent = storagePercent,
            networkLabel = networkLabel,
            online = online,
            ambientLux = ambientLux,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim(),
            androidVersion = Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT.toString(),
            formattedTime = timeFmt.format(Date()),
        )
    }

    private fun readNetworkState(): Pair<String, Boolean> {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "OFFLINE" to false
        val network = cm.activeNetwork ?: return "OFFLINE" to false
        val caps = cm.getNetworkCapabilities(network) ?: return "OFFLINE" to false
        val connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!connected) return "OFFLINE" to false
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WI-FI LINK" to true
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR" to true
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET" to true
            else -> "ONLINE" to true
        }
    }

    private companion object {
        const val BYTES_PER_GB = 1024f * 1024f * 1024f
    }
}
