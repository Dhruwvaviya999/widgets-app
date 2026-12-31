package com.example.widgets_app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import com.example.widgets_app.R
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Runs when a widget is added, resized, reconfigured, restored or tapped. The time itself is kept
 * up to date by AnalogClock and TextClock inside the launcher, everything else by [RefreshWorker].
 */
abstract class BaseWidgetProvider(private val kind: WidgetKind) : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in REDRAW_ACTIONS) {
            updateWidgets(context, kind)
        }
    }

    /** Only draws. Starting work from here can cause an endless loop, see [RefreshWorker]. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, manager, kind, it) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        updateWidget(context, manager, kind, appWidgetId)
    }

    /** The first widget of this kind was added. */
    override fun onEnabled(context: Context) {
        if (kind.needsRefresh) RefreshWorker.sync(context)
    }

    /** The last widget of this kind was removed. */
    override fun onDisabled(context: Context) {
        if (kind.needsRefresh) RefreshWorker.sync(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetConfigStore(context).delete(appWidgetIds)
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        WidgetConfigStore(context).remap(oldWidgetIds, newWidgetIds)
        // Backups contain the widgets but not the scheduled work.
        if (kind.needsRefresh) RefreshWorker.sync(context)
    }

    /** Saves what a tap on the widget in [intent] changed, and shows it. */
    protected fun changeContent(
        context: Context, intent: Intent, change: (WidgetContent) -> WidgetContent,
    ) {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (WidgetKind.of(context, appWidgetId) != kind) return
        val store = WidgetConfigStore(context)
        val config = store.load(kind, appWidgetId)
        store.save(appWidgetId, config.copy(content = change(config.content)))
        updateWidget(context, AppWidgetManager.getInstance(context), kind, appWidgetId)
    }

    companion object {
        private const val ACTION_REFRESH = "com.example.widgets_app.action.REFRESH"

        private val REDRAW_ACTIONS = setOf(
            ACTION_REFRESH,
            // Some texts and their size depend on the language.
            Intent.ACTION_LOCALE_CHANGED,
            // Only for widgets that show times. Also sent when the 24-hour setting changes.
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            // Only for the next alarm.
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED,
        )

        /** Redraws all widgets of [kind]. */
        fun refreshIntent(context: Context, kind: WidgetKind): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, kind.provider).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        /** Tells the provider of [kind] that the widget was tapped, see [changeContent]. */
        internal fun tapIntent(
            context: Context, kind: WidgetKind, action: String, appWidgetId: Int,
        ): PendingIntent = PendingIntent.getBroadcast(
            context,
            appWidgetId,
            Intent(context, kind.provider)
                .setAction(action)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class AnalogClockWidgetProvider : BaseWidgetProvider(WidgetKind.ANALOG_CLOCK)

class DigitalClockWidgetProvider : BaseWidgetProvider(WidgetKind.DIGITAL_CLOCK)

class DateWidgetProvider : BaseWidgetProvider(WidgetKind.DATE)

class BatteryWidgetProvider : BaseWidgetProvider(WidgetKind.BATTERY)

class WeatherWidgetProvider : BaseWidgetProvider(WidgetKind.WEATHER)

class ForecastWidgetProvider : BaseWidgetProvider(WidgetKind.FORECAST)

class GlanceWidgetProvider : BaseWidgetProvider(WidgetKind.GLANCE)

class CalendarWidgetProvider : BaseWidgetProvider(WidgetKind.CALENDAR)

class TallClockWidgetProvider : BaseWidgetProvider(WidgetKind.TALL_CLOCK)

class ShapeClockWidgetProvider : BaseWidgetProvider(WidgetKind.SHAPE_CLOCK)

class DatePillWidgetProvider : BaseWidgetProvider(WidgetKind.DATE_PILL)

class BatteryRingWidgetProvider : BaseWidgetProvider(WidgetKind.BATTERY_RING)

class BatteryLevelWidgetProvider : BaseWidgetProvider(WidgetKind.BATTERY_LEVEL)

class DeviceWidgetProvider : BaseWidgetProvider(WidgetKind.DEVICE)

class WeatherPillWidgetProvider : BaseWidgetProvider(WidgetKind.WEATHER_PILL)

class SunWidgetProvider : BaseWidgetProvider(WidgetKind.SUN)

class UvWidgetProvider : BaseWidgetProvider(WidgetKind.UV)

class AirWidgetProvider : BaseWidgetProvider(WidgetKind.AIR)

class MonthWidgetProvider : BaseWidgetProvider(WidgetKind.MONTH)

class ContactWidgetProvider : BaseWidgetProvider(WidgetKind.CONTACT)

class AppWidgetProvider : BaseWidgetProvider(WidgetKind.APP)

class WorldClockWidgetProvider : BaseWidgetProvider(WidgetKind.WORLD_CLOCK)

class AlarmWidgetProvider : BaseWidgetProvider(WidgetKind.ALARM)

class CountdownWidgetProvider : BaseWidgetProvider(WidgetKind.COUNTDOWN)

class YearWidgetProvider : BaseWidgetProvider(WidgetKind.YEAR)

class MoonWidgetProvider : BaseWidgetProvider(WidgetKind.MOON)

class RainWidgetProvider : BaseWidgetProvider(WidgetKind.RAIN)

class TorchWidgetProvider : BaseWidgetProvider(WidgetKind.TORCH)

class QuoteWidgetProvider : BaseWidgetProvider(WidgetKind.QUOTE)

class ButtonsWidgetProvider : BaseWidgetProvider(WidgetKind.BUTTONS)

class WeatherGraphWidgetProvider : BaseWidgetProvider(WidgetKind.WEATHER_GRAPH)

class SearchBarWidgetProvider : BaseWidgetProvider(WidgetKind.SEARCH_BAR)

class DockWidgetProvider : BaseWidgetProvider(WidgetKind.DOCK)

class TimetableWidgetProvider : BaseWidgetProvider(WidgetKind.TIMETABLE)

class QrWidgetProvider : BaseWidgetProvider(WidgetKind.QR)

class CounterWidgetProvider : BaseWidgetProvider(WidgetKind.COUNTER) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_ADD) return
        changeContent(context, intent) { content ->
            val today = LocalDate.now()
            (content as WidgetContent.Counter).withCount(content.countOn(today) + 1, today)
        }
    }

    companion object {
        private const val ACTION_ADD = "com.example.widgets_app.action.ADD_TO_COUNTER"

        fun addIntent(context: Context, appWidgetId: Int): PendingIntent =
            tapIntent(context, WidgetKind.COUNTER, ACTION_ADD, appWidgetId)
    }
}

class StockWidgetProvider : BaseWidgetProvider(WidgetKind.STOCK) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_REFRESH_PRICES) return
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (WidgetKind.of(context, appWidgetId) != WidgetKind.STOCK) return
        val content = WidgetConfigStore(context).load(WidgetKind.STOCK, appWidgetId).content
        val query = (content as WidgetContent.Stock).query ?: return
        if (!StockRefresh.start(query)) return
        // Shows that something is happening.
        updateWidgets(context, WidgetKind.STOCK)
        val pending: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                StockRefresh.fetch(context, query)
                updateWidgets(context, WidgetKind.STOCK)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        private const val ACTION_REFRESH_PRICES = "com.example.widgets_app.action.REFRESH_PRICES"

        fun refreshPricesIntent(context: Context, appWidgetId: Int): PendingIntent =
            tapIntent(context, WidgetKind.STOCK, ACTION_REFRESH_PRICES, appWidgetId)
    }
}

class HabitWidgetProvider : BaseWidgetProvider(WidgetKind.HABIT) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_TOGGLE) return
        changeContent(context, intent) {
            (it as WidgetContent.Habit).toggled(LocalDate.now())
        }
    }

    companion object {
        private const val ACTION_TOGGLE = "com.example.widgets_app.action.TOGGLE_HABIT"

        /** Ticks off today, or takes that back. */
        fun toggleIntent(context: Context, appWidgetId: Int): PendingIntent =
            tapIntent(context, WidgetKind.HABIT, ACTION_TOGGLE, appWidgetId)
    }
}

class NotesWidgetProvider : BaseWidgetProvider(WidgetKind.NOTES) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_TOGGLE) return
        val index = intent.getIntExtra(EXTRA_ITEM, -1)
        changeContent(context, intent) { content ->
            content as WidgetContent.Notes
            if (!content.isChecklist) return@changeContent content
            val items = content.items.mapIndexed { i, item ->
                if (i == index) item.copy(isChecked = !item.isChecked) else item
            }
            content.copy(items = items)
        }
    }

    companion object {
        /** Which note was tapped, added by its row in the list. */
        const val EXTRA_ITEM = "item"
        private const val ACTION_TOGGLE = "com.example.widgets_app.action.TOGGLE_NOTE"

        fun toggleIntent(context: Context, appWidgetId: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                appWidgetId,
                Intent(context, NotesWidgetProvider::class.java)
                    .setAction(ACTION_TOGGLE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                // Mutable because the rows add EXTRA_ITEM to it.
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
    }
}

/** Deletes the photos of a widget together with it. */
abstract class PhotosWidgetProvider(private val kind: WidgetKind) : BaseWidgetProvider(kind) {

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetConfigStore(context)
        val photos = appWidgetIds.flatMap { store.load(kind, it).photos }
        super.onDeleted(context, appWidgetIds)
        PhotoStore.deleteUnused(context, photos)
    }
}

class PhotoWidgetProvider : PhotosWidgetProvider(WidgetKind.PHOTO)

class PhotoClockWidgetProvider : PhotosWidgetProvider(WidgetKind.PHOTO_CLOCK)

class AlbumWidgetProvider : PhotosWidgetProvider(WidgetKind.ALBUM) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_NEXT) return
        changeContent(context, intent) { content ->
            content as WidgetContent.Album
            // Any multiple of the number of photos can be left out.
            content.copy(taps = (content.taps + 1) % content.photos.size.coerceAtLeast(1))
        }
    }

    companion object {
        private const val ACTION_NEXT = "com.example.widgets_app.action.NEXT_PHOTO"

        fun nextIntent(context: Context, appWidgetId: Int): PendingIntent =
            tapIntent(context, WidgetKind.ALBUM, ACTION_NEXT, appWidgetId)
    }
}

class StopwatchWidgetProvider : BaseWidgetProvider(WidgetKind.STOPWATCH) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE -> changeContent(context, intent) {
                (it as WidgetContent.Stopwatch).toggled(StopwatchMoment.now(context))
            }
            ACTION_RESET -> changeContent(context, intent) { WidgetContent.Stopwatch() }
        }
    }

    companion object {
        private const val ACTION_TOGGLE = "com.example.widgets_app.action.TOGGLE_STOPWATCH"
        private const val ACTION_RESET = "com.example.widgets_app.action.RESET_STOPWATCH"

        fun toggleIntent(context: Context, appWidgetId: Int): PendingIntent =
            tapIntent(context, WidgetKind.STOPWATCH, ACTION_TOGGLE, appWidgetId)

        fun resetIntent(context: Context, appWidgetId: Int): PendingIntent =
            tapIntent(context, WidgetKind.STOPWATCH, ACTION_RESET, appWidgetId)
    }
}

class ClockCalendarWidgetProvider : BaseWidgetProvider(WidgetKind.CLOCK_CALENDAR)

class ThreeDaysWidgetProvider : BaseWidgetProvider(WidgetKind.THREE_DAYS)

class DayClockWidgetProvider : BaseWidgetProvider(WidgetKind.DAY_CLOCK)

class FaceClockWidgetProvider : BaseWidgetProvider(WidgetKind.FACE_CLOCK)

class TimePillWidgetProvider : BaseWidgetProvider(WidgetKind.TIME_PILL)

class GaugesWidgetProvider : BaseWidgetProvider(WidgetKind.GAUGES)

/** Finishes the broadcast after [block], which can take up to about ten seconds. */
private fun BroadcastReceiver.runLater(block: suspend () -> Unit) {
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try {
            block()
        } finally {
            pending?.finish()
        }
    }
}

/** In the order of the buttons in the widgets. */
enum class MusicKey(val code: Int) {
    PREVIOUS(KeyEvent.KEYCODE_MEDIA_PREVIOUS),
    PLAY(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE),
    NEXT(KeyEvent.KEYCODE_MEDIA_NEXT);

    private val action get() = "com.example.widgets_app.action.MUSIC_$name"

    fun intent(context: Context, kind: WidgetKind): PendingIntent =
        BaseWidgetProvider.tapIntent(context, kind, action, 0)

    companion object {
        fun of(intent: Intent) = entries.firstOrNull { it.action == intent.action }
    }
}

/** The places on a progress bar that can be tapped, see layout/widget_part_seek. */
internal val SEEK_IDS = listOf(
    R.id.widget_seek1, R.id.widget_seek2, R.id.widget_seek3, R.id.widget_seek4, R.id.widget_seek5,
    R.id.widget_seek6, R.id.widget_seek7, R.id.widget_seek8, R.id.widget_seek9, R.id.widget_seek10,
    R.id.widget_seek11, R.id.widget_seek12, R.id.widget_seek13, R.id.widget_seek14, R.id.widget_seek15,
    R.id.widget_seek16, R.id.widget_seek17, R.id.widget_seek18, R.id.widget_seek19, R.id.widget_seek20,
)

abstract class MusicWidgetProvider(kind: WidgetKind) : BaseWidgetProvider(kind) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val key = MusicKey.of(intent) ?: return
        val hasAccess = Music.hasAccess(context)
        val wasPlaying = Music.isPlaying(context)
        Music.press(context, key.code)
        // With access, MusicListenerService notices what happens. Waiting here would hold up the next tap.
        if (hasAccess && key != MusicKey.PLAY) return
        runLater {
            // Players take a moment, and the launcher has already changed the icon of the play button.
            if (key == MusicKey.PLAY) repeat(10) { if (Music.isPlaying(context) == wasPlaying) delay(200) }
            else delay(700)
            // If nothing plays now, the icon is wrong.
            if (!hasAccess || Music.isPlaying(context) == wasPlaying) {
                Music.KINDS.forEach { updateWidgets(context, it) }
            }
        }
    }
}

class MusicPillWidgetProvider : MusicWidgetProvider(WidgetKind.MUSIC_PILL)

class MusicCardWidgetProvider : MusicWidgetProvider(WidgetKind.MUSIC_CARD)

class MusicPhotoWidgetProvider : MusicWidgetProvider(WidgetKind.MUSIC_PHOTO)

class MusicWaveWidgetProvider : MusicWidgetProvider(WidgetKind.MUSIC_WAVE)

class MusicDiscWidgetProvider : MusicWidgetProvider(WidgetKind.MUSIC_DISC)

class EarbudsWidgetProvider : BaseWidgetProvider(WidgetKind.EARBUDS)

/**
 * Redraws what shows Bluetooth devices when one is connected or disconnected. It has to be exported,
 * unlike the widgets: Bluetooth isn't part of the system process, so Android would leave it out. Nobody
 * else can send these messages.
 */
class BluetoothReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val kinds = listOf(WidgetKind.EARBUDS, WidgetKind.GAUGES, WidgetKind.BATTERY)
            .filter { hasWidgets(context, it) }
        if (kinds.isEmpty()) return
        runLater {
            // The sound only moves to them after a moment, and they tell their level even later.
            for (wait in listOf(1_000L, 3_000L, 5_000L)) {
                delay(wait)
                kinds.forEach { updateWidgets(context, it) }
            }
        }
    }

    companion object {
        val ACTIONS = setOf(
            BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED,
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
        )
    }
}

abstract class SoundWidgetProvider(kind: WidgetKind) : BaseWidgetProvider(kind) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val mode = SoundMode.entries.firstOrNull { action(it) == intent.action } ?: return
        mode.set(context)
        if (mode == SoundMode.VIBRATE && SoundMode.read(context) == SoundMode.VIBRATE) buzz(context)
        SoundWorker.KINDS.forEach { updateWidgets(context, it) }
    }

    companion object {
        private fun action(mode: SoundMode) = "com.example.widgets_app.action.SOUND_${mode.name}"

        fun setIntent(context: Context, kind: WidgetKind, mode: SoundMode): PendingIntent =
            tapIntent(context, kind, action(mode), 0)
    }
}

class SoundModesWidgetProvider : SoundWidgetProvider(WidgetKind.SOUND_MODES)

class SoundSwitchWidgetProvider : SoundWidgetProvider(WidgetKind.SOUND_SWITCH)

class VolumeWidgetProvider : BaseWidgetProvider(WidgetKind.VOLUME) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_LOUDER && intent.action != ACTION_QUIETER) return
        Volume.change(context, isLouder = intent.action == ACTION_LOUDER)
        updateWidgets(context, WidgetKind.VOLUME)
    }

    companion object {
        private const val ACTION_LOUDER = "com.example.widgets_app.action.LOUDER"
        private const val ACTION_QUIETER = "com.example.widgets_app.action.QUIETER"

        fun changeIntent(context: Context, isLouder: Boolean): PendingIntent =
            tapIntent(context, WidgetKind.VOLUME, if (isLouder) ACTION_LOUDER else ACTION_QUIETER, 0)
    }
}

class DiceWidgetProvider : BaseWidgetProvider(WidgetKind.DICE) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_ROLL) changeContent(context, intent) { WidgetContent.Dice((1..6).random()) }
    }

    companion object {
        private const val ACTION_ROLL = "com.example.widgets_app.action.ROLL_DICE"

        fun rollIntent(context: Context, appWidgetId: Int): PendingIntent =
            tapIntent(context, WidgetKind.DICE, ACTION_ROLL, appWidgetId)
    }
}
