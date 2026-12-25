package com.example.widgets_app.widget

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.widgets_app.R
import java.util.Locale

enum class DeviceInfo(@get:StringRes val label: Int, @get:DrawableRes val icon: Int) {
    STORAGE(R.string.device_storage, R.drawable.ic_storage),
    MEMORY(R.string.device_memory, R.drawable.ic_memory),
    ANDROID(R.string.device_android, R.drawable.ic_phone);

    fun read(context: Context): String = when (this) {
        // Phones are sold in units of 1000 for storage, but of 1024 for memory.
        STORAGE -> readStorage().let { (used, total) -> gigabytes(used, total, 1e9) }
        MEMORY -> {
            val (used, total) = readMemory(context)
            gigabytes(used, total, 1024.0 * 1024 * 1024)
        }
        ANDROID -> context.getString(R.string.device_android_version, Build.VERSION.RELEASE)
    }
}

/** Used and total, in bytes. */
internal fun readMemory(context: Context): Pair<Long, Long> {
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
    val total = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        maxOf(memory.advertisedMem, memory.totalMem)
    } else {
        memory.totalMem
    }
    return memory.totalMem - memory.availMem to total
}

/** Used and total, in bytes. */
internal fun readStorage(): Pair<Long, Long> {
    val stats = StatFs(Environment.getDataDirectory().path)
    val total = soldSize(stats.totalBytes)
    return total - stats.availableBytes to total
}

/**
 * The size that a phone with a data partition of [bytes] was sold with, such as 128 or 256 GB. The
 * rest of it belongs to Android. StorageStatsManager knows it too, but is too slow for drawing.
 */
internal fun soldSize(bytes: Long): Long =
    generateSequence(1_000_000_000L) { it * 2 }.first { it >= bytes }

internal fun gigabytes(used: Long, total: Long, unit: Double): String {
    fun format(bytes: Long): String {
        val value = bytes / unit
        // "5.6", but "12" and "175".
        val digits = if (value < 10 && Math.round(value * 10) % 10 != 0L) 1 else 0
        return String.format(Locale.getDefault(), "%.${digits}f", value)
    }
    return "${format(used)}/${format(total)} GB"
}
