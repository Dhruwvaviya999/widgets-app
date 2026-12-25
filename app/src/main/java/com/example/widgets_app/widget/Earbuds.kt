package com.example.widgets_app.widget

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.example.widgets_app.R

/** Earphones, headphones or a speaker. */
class Earbuds(
    val name: String,
    /** Null if they don't report it, or without the permission for Bluetooth devices. */
    val percent: Int?,
    /** Each side on its own, for earbuds that tell them apart; otherwise both are [percent]. */
    val left: Int? = percent,
    val right: Int? = percent,
) {
    companion object {
        private val TYPES = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
        )

        /** Null if none are connected. */
        fun read(context: Context): Earbuds? {
            val batteries = readBatteries(context, includeBluetooth = true)
                .filter { it.icon == R.drawable.ic_headphones }
            // Needs no permission, and also knows devices without a battery level.
            val names = context.getSystemService(AudioManager::class.java)
                .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .filter { it.type in TYPES }.map { it.productName.toString() }
            val battery = batteries.firstOrNull { it.name in names } ?: batteries.firstOrNull()
            return when {
                battery != null -> Earbuds(
                    battery.name, battery.percent,
                    battery.leftPercent ?: battery.percent, battery.rightPercent ?: battery.percent,
                )
                names.isNotEmpty() -> Earbuds(names.first(), percent = null)
                else -> null
            }
        }
    }
}
