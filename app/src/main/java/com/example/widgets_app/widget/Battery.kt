package com.example.widgets_app.widget

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.DrawableRes
import com.example.widgets_app.R

class BatteryLevel(
    val name: String,
    @get:DrawableRes val icon: Int,
    val percent: Int,
    val isCharging: Boolean = false,
    /** Instead of a [name] that is too long for the widget. */
    val shortName: String? = null,
    /** The level of each earbud, for the ones that tell them apart. */
    val leftPercent: Int? = null,
    val rightPercent: Int? = null,
) {
    val isLow get() = percent <= 20 && !isCharging
}

/** The phone first, then the connected Bluetooth devices that report a level. */
fun readBatteries(context: Context, includeBluetooth: Boolean): List<BatteryLevel> =
    listOfNotNull(readPhone(context)) + if (includeBluetooth) readBluetooth(context) else emptyList()

private fun readPhone(context: Context): BatteryLevel? {
    // Without a receiver this only returns the current state.
    val state = context.applicationContext
        .registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
    val level = state.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = state.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    val status = state.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    return BatteryLevel(
        name = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
            ?.ifBlank { null } ?: Build.MODEL,
        icon = R.drawable.ic_phone,
        percent = level * 100 / scale,
        isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL,
        shortName = context.getString(R.string.battery_phone),
    )
}

const val BLUETOOTH_PERMISSION = Manifest.permission.BLUETOOTH_CONNECT

fun hasBluetoothPermission(context: Context): Boolean =
    context.checkSelfPermission(BLUETOOTH_PERMISSION) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission") // Checked first, and it can still be taken away in between.
private fun readBluetooth(context: Context): List<BatteryLevel> {
    if (!hasBluetoothPermission(context)) return emptyList()
    val devices = runCatching {
        context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices
    }.getOrNull().orEmpty()
    return devices.mapNotNull { device ->
        runCatching {
            BatteryLevel(
                name = device.alias ?: device.name,
                icon = when (device.bluetoothClass?.majorDeviceClass) {
                    BluetoothClass.Device.Major.AUDIO_VIDEO -> R.drawable.ic_headphones
                    BluetoothClass.Device.Major.WEARABLE -> R.drawable.ic_watch
                    BluetoothClass.Device.Major.PHONE -> R.drawable.ic_phone
                    else -> R.drawable.ic_bluetooth
                },
                percent = batteryLevel(device) ?: return@mapNotNull null,
                leftPercent = metadataLevel(device, METADATA_LEFT_BATTERY),
                rightPercent = metadataLevel(device, METADATA_RIGHT_BATTERY),
            )
        }.getOrNull()
    }.sortedBy { it.name }
}

/**
 * Not a public API, so any phone or Android version may lack it, block it or fail. It returns a
 * negative number for devices that aren't connected or don't report a level.
 */
private fun batteryLevel(device: BluetoothDevice): Int? = runCatching {
    BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device) as Int
}.getOrNull()?.takeIf { it in 0..100 }

/** BluetoothDevice.METADATA_UNTETHERED_LEFT_BATTERY and _RIGHT_BATTERY, which aren't public either. */
private const val METADATA_LEFT_BATTERY = 10
private const val METADATA_RIGHT_BATTERY = 11

/** Earbuds that report each side separately put a number in their metadata; others leave it out. */
private fun metadataLevel(device: BluetoothDevice, key: Int): Int? = runCatching {
    val bytes = BluetoothDevice::class.java.getMethod("getMetadata", Int::class.java).invoke(device, key) as ByteArray?
    bytes?.let { String(it).trim().toInt() }
}.getOrNull()?.takeIf { it in 0..100 }
