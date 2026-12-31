package com.example.widgets_app.widget

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.widgets_app.R
import kotlin.math.min

object Torch {
    /**
     * Whether [TorchService] keeps the torch on. Not stored: the torch goes off together with the
     * process, so a new one always starts with the right value.
     */
    @Volatile
    var isOn = false
        internal set

    /** The camera whose flash is the torch, or null on a phone without one. */
    fun camera(context: Context): String? = try {
        val cameras = context.getSystemService(CameraManager::class.java)
        cameras.cameraIdList.firstOrNull {
            cameras.getCameraCharacteristics(it)[CameraCharacteristics.FLASH_INFO_AVAILABLE] == true
        }
    } catch (_: CameraAccessException) {
        null
    }

    fun toggleIntent(context: Context): PendingIntent = PendingIntent.getForegroundService(
        context,
        0,
        Intent(context, TorchService::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/**
 * Each start switches the torch. The service only runs while the torch is on, because Android turns
 * it off when the app that turned it on is stopped.
 */
class TorchService : Service() {
    private lateinit var cameras: CameraManager
    private var camera: String? = null
    private var isWatching = false
    /** Set until the first report, which tells what there is to switch. */
    private var isStarting = false

    private val watcher = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId != camera) return
            if (isStarting) {
                isStarting = false
                switch(!enabled)
            } else {
                // Also called when the torch is switched in the quick settings.
                show(enabled)
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId != camera) return
            if (isStarting) {
                isStarting = false
                fail()
            } else {
                show(false)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        cameras = getSystemService(CameraManager::class.java)
        camera = Torch.camera(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Required within seconds, even if the service stops right away.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION,
            notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
        when {
            camera == null -> stop()
            !isWatching -> {
                isWatching = true
                isStarting = true
                // Reports the current state first.
                cameras.registerTorchCallback(watcher, Handler(Looper.getMainLooper()))
            }
            // A second tap before the first report changes nothing.
            !isStarting -> switch(!Torch.isOn)
        }
        return START_NOT_STICKY
    }

    private fun switch(on: Boolean) {
        try {
            cameras.setTorchMode(camera ?: return, on)
        } catch (_: CameraAccessException) {
            fail()
        } catch (_: IllegalArgumentException) {
            // The camera was removed.
            fail()
        }
    }

    private fun fail() {
        Toast.makeText(this, R.string.torch_failed, Toast.LENGTH_LONG).show()
        show(false)
    }

    private fun show(isOn: Boolean) {
        Torch.isOn = isOn
        updateWidgets(this, WidgetKind.TORCH)
        if (!isOn) stop()
    }

    private fun stop() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (isWatching) cameras.unregisterTorchCallback(watcher)
        if (Torch.isOn) {
            // Stopped by the system or the user. The process can go on without the service.
            Torch.isOn = false
            try {
                camera?.let { cameras.setTorchMode(it, false) }
            } catch (_: CameraAccessException) {
                // Then it is off already.
            }
            updateWidgets(this, WidgetKind.TORCH)
        }
        super.onDestroy()
    }

    /** Only visible up to Android 12: the app doesn't ask for the permission to show it. */
    private fun notification() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_torch)
        .setContentTitle(getString(R.string.widget_torch))
        .setContentText(getString(R.string.torch_notification))
        .setContentIntent(Torch.toggleIntent(this))
        .setOngoing(true)
        .build()
        .also {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL, getString(R.string.widget_torch), NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }

    private companion object {
        const val CHANNEL = "torch"
        const val NOTIFICATION = 1
    }
}

/** The whole widget lights up while the torch is on. */
internal fun RemoteViews.bindTorch(context: Context, colors: PaletteColors, size: SizeF, area: ContentArea) {
    val hasTorch = Torch.camera(context) != null
    val isOn = Torch.isOn
    if (isOn) {
        setColorStateList(R.id.widget_shape, "setImageTintList", colors.highlight)
        setBoxColor(colors.highlight)
    }

    val height = min(area.height, size.height)
    val hasLabel = height >= 84f
    val icon = R.id.widget_torch_icon
    val iconSize = min(0.56f * area.width, (if (hasLabel) 0.5f else 0.62f) * height)
    setViewLayoutWidth(icon, iconSize, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(icon, iconSize, COMPLEX_UNIT_DIP)
    setColorStateList(icon, "setImageTintList", if (isOn) colors.container else colors.highlight)

    val state = context.getString(
        when {
            !hasTorch -> R.string.torch_none
            isOn -> R.string.torch_on
            else -> R.string.torch_off
        },
    )
    setContentDescription(R.id.widget_root, "${context.getString(R.string.widget_torch)}: $state")
    show(R.id.widget_torch_label, hasLabel)
    setText(
        R.id.widget_torch_label,
        state,
        min(0.15f * height, 0.7f * area.width / textWidthEm(state)).coerceAtMost(24f),
        if (isOn) colors.container else colors.content,
    )
}
