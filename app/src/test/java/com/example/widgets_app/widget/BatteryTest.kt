package com.example.widgets_app.widget

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.util.SizeF
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31, 37])
class BatteryTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as Application
    private val adapter: BluetoothAdapter =
        context.getSystemService(BluetoothManager::class.java).adapter

    @Before
    fun setUp() {
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(
            Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, 40)
                .putExtra(BatteryManager.EXTRA_SCALE, 50)
                .putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_CHARGING),
        )
        shadowOf(app).grantPermissions(BLUETOOTH_PERMISSION)
        shadowOf(adapter).setBondedDevices(
            setOf(
                device("00:00:00:00:00:01", "Watch", 55),
                device("00:00:00:00:00:02", "Buds", 15),
                device("00:00:00:00:00:03", "Not connected", -1),
            ),
        )
    }

    private fun device(address: String, name: String, level: Int): BluetoothDevice =
        adapter.getRemoteDevice(address).also {
            shadowOf(it).setName(name)
            shadowOf(it).setBatteryLevel(level)
        }

    @Test
    fun showsThePhoneAndOnlyDevicesWithALevel() {
        val batteries = readBatteries(context, includeBluetooth = true)
        assertEquals(listOf(80, 15, 55), batteries.map { it.percent })
        assertEquals(listOf("Buds", "Watch"), batteries.drop(1).map { it.name })
        assertEquals(listOf(true, false, false), batteries.map { it.isCharging })
        assertEquals(listOf(false, true, false), batteries.map { it.isLow })
    }

    @Test
    fun leavesBluetoothOutWhenItIsOffOrNotAllowed() {
        assertEquals(1, readBatteries(context, includeBluetooth = false).size)
        shadowOf(app).denyPermissions(BLUETOOTH_PERMISSION)
        assertEquals(1, readBatteries(context, includeBluetooth = true).size)
    }

    @Test
    fun aLowWidgetShowsFewerRowsWithThePhoneFirst() {
        fun rows(height: Float): Int {
            val kind = WidgetKind.BATTERY
            val config = kind.defaultConfig.copy(content = WidgetContent.Battery(showBluetooth = true))
            val view = render(context, kind, config, SizeF(240f, height))
                .apply(context, FrameLayout(context))
            val texts = visibleTexts(view)
            assertTrue("80%" in texts)
            return texts.count { it.endsWith("%") }
        }
        assertEquals(1, rows(60f))
        assertEquals(2, rows(110f))
        assertEquals(3, rows(200f))
    }
}
