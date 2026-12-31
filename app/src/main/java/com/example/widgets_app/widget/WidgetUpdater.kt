package com.example.widgets_app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.os.BundleCompat
import com.example.widgets_app.R
import com.example.widgets_app.ui.AppTarget
import com.example.widgets_app.ui.OpenAppActivity
import com.example.widgets_app.ui.OpenCalendarActivity
import com.example.widgets_app.ui.QuickButtonActivity
import com.example.widgets_app.ui.SeekReceiver
import com.example.widgets_app.ui.WidgetConfigActivity

fun updateWidget(
    context: Context,
    manager: AppWidgetManager,
    kind: WidgetKind,
    appWidgetId: Int,
) {
    val config = WidgetConfigStore(context).load(kind, appWidgetId)
    val sizes = widgetSizes(kind, manager.getAppWidgetOptions(appWidgetId))
    val views = renderForSizes(context, kind, config, sizes) {
        bindClicks(context, kind, config.content, appWidgetId)
    }
    manager.updateAppWidget(appWidgetId, views)
}

/** The same as the widget on the home screen shows in this [size]. */
internal fun copyOfWidget(context: Context, kind: WidgetKind, appWidgetId: Int, size: SizeF): RemoteViews {
    val config = WidgetConfigStore(context).load(kind, appWidgetId)
    return render(context, kind, config, size).apply { bindClicks(context, kind, config.content, appWidgetId) }
}

/** Redraws all widgets of [kind]. */
fun updateWidgets(context: Context, kind: WidgetKind) {
    val manager = AppWidgetManager.getInstance(context)
    manager.getAppWidgetIds(kind.component(context))
        .forEach { updateWidget(context, manager, kind, it) }
}

private fun RemoteViews.bindClicks(
    context: Context,
    kind: WidgetKind,
    content: WidgetContent,
    appWidgetId: Int,
) {
    val editor = editorIntent(context, appWidgetId)
    val onClick = when (content) {
        is WidgetContent.Battery, is WidgetContent.Device ->
            BaseWidgetProvider.refreshIntent(context, kind)
        is WidgetContent.Plain ->
            when (kind) {
                WidgetKind.MONTH -> OpenCalendarActivity.pendingIntent(context)
                WidgetKind.TORCH -> Torch.toggleIntent(context)
                // The editor says how to turn the service on.
                WidgetKind.LOCK -> if (LockService.isOn(context)) LockWidgetProvider.lockIntent(context) else editor
                WidgetKind.THREE_DAYS -> OpenCalendarActivity.pendingIntent(context)
                // Only the buttons themselves.
                WidgetKind.BUTTONS, WidgetKind.SEARCH_BAR,
                WidgetKind.SOUND_MODES, WidgetKind.SOUND_SWITCH, WidgetKind.VOLUME -> null
                else -> BaseWidgetProvider.refreshIntent(context, kind)
            }
        is WidgetContent.Alarm ->
            NextAlarm.read(context)?.open ?: BaseWidgetProvider.refreshIntent(context, kind)
        is WidgetContent.Counter -> CounterWidgetProvider.addIntent(context, appWidgetId)
        // Opens the phone app with the number. Only the user can start the call.
        is WidgetContent.Contact -> if (content.number.isBlank()) editor else openIntent(
            context, appWidgetId, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", content.number, null)),
        )
        is WidgetContent.App -> content.component
            ?.takeIf { AppShortcut.load(context, it) != null }
            ?.let { openIntent(context, appWidgetId, AppShortcut.openIntent(it)) } ?: editor
        // The editor asks for the permission.
        is WidgetContent.Calendar ->
            if (hasCalendarPermission(context)) OpenCalendarActivity.pendingIntent(context) else editor
        // They ask for a city first.
        is WidgetContent.Weather ->
            if (content.city == null) editor else OpenAppActivity.pendingIntent(context, AppTarget.WEATHER)
        is WidgetContent.Notes, is WidgetContent.Photo,
        is WidgetContent.Countdown, is WidgetContent.Quote, is WidgetContent.Timetable,
        is WidgetContent.Qr, is WidgetContent.PhotoClock, is WidgetContent.Stock -> editor
        is WidgetContent.Album ->
            if (content.photos.size < 2) editor else AlbumWidgetProvider.nextIntent(context, appWidgetId)
        // Its buttons start and stop it; a tap next to them opens the stopwatch of the phone.
        is WidgetContent.Stopwatch -> OpenAppActivity.pendingIntent(context, AppTarget.STOPWATCH)
        is WidgetContent.Habit -> HabitWidgetProvider.toggleIntent(context, appWidgetId)
        // Otherwise only the apps themselves.
        is WidgetContent.Dock -> if (content.components.isEmpty()) editor else null
        // The editor asks for the access.
        is WidgetContent.Music -> if (Music.hasAccess(context)) Music.read(context)?.open else editor
        is WidgetContent.Earbuds ->
            if (hasBluetoothPermission(context)) BaseWidgetProvider.refreshIntent(context, kind) else editor
        is WidgetContent.Dice -> DiceWidgetProvider.rollIntent(context, appWidgetId)
        // The clock in front of the calendar opens the clock app, see the taps.
        is WidgetContent.Clock ->
            if (kind == WidgetKind.CLOCK_CALENDAR) OpenCalendarActivity.pendingIntent(context)
            else OpenAppActivity.pendingIntent(context, AppTarget.CLOCK)
        is WidgetContent.DigitalClock, is WidgetContent.WorldClock ->
            OpenAppActivity.pendingIntent(context, AppTarget.CLOCK)
        is WidgetContent.Date -> null
    }
    setOnClickPendingIntent(R.id.widget_root, onClick)

    val taps = when (kind) {
        // The play button is not one of them, see below.
        WidgetKind.MUSIC_DISC -> listOf(MusicKey.NEXT.intent(context, kind))
        WidgetKind.MUSIC_PILL, WidgetKind.MUSIC_CARD, WidgetKind.MUSIC_PHOTO, WidgetKind.MUSIC_WAVE ->
            listOf(MusicKey.PREVIOUS, MusicKey.NEXT).map { it.intent(context, kind) }
        WidgetKind.SOUND_MODES, WidgetKind.SOUND_SWITCH -> SoundMode.entries.map {
            if (it.needsAccess(context)) editor else SoundWidgetProvider.setIntent(context, kind, it)
        }
        WidgetKind.VOLUME -> listOf(true, false).map { VolumeWidgetProvider.changeIntent(context, it) }
        WidgetKind.SEARCH_BAR -> SEARCH_TARGETS.map { OpenAppActivity.pendingIntent(context, it) }
        WidgetKind.CLOCK_CALENDAR -> listOf(OpenAppActivity.pendingIntent(context, AppTarget.CLOCK))
        else -> emptyList()
    }
    TAPS.zip(taps).forEach { (id, intent) -> setOnClickPendingIntent(id, intent) }

    if (content is WidgetContent.Music) {
        val play = MusicKey.PLAY.intent(context, kind)
        setOnClickPendingIntent(R.id.widget_music_play_area, play)
        setOnCheckedChangeResponse(R.id.widget_music_play, RemoteViews.RemoteResponse.fromPendingIntent(play))
        val hasBar = kind in setOf(WidgetKind.MUSIC_CARD, WidgetKind.MUSIC_PHOTO, WidgetKind.MUSIC_WAVE)
        if (hasBar && Music.hasAccess(context)) SEEK_IDS.forEachIndexed { place, id ->
            setOnClickPendingIntent(id, SeekReceiver.pendingIntent(context, kind, appWidgetId, place))
        }
    }
    if (kind == WidgetKind.BUTTONS) {
        for (button in QuickButton.entries) {
            setOnClickPendingIntent(button.id, QuickButtonActivity.pendingIntent(context, button))
        }
    }
    if (content is WidgetContent.Dock) {
        for ((id, component) in DOCK_IDS.zip(content.components)) {
            val isInstalled = AppShortcut.load(context, component) != null
            setOnClickPendingIntent(
                id,
                if (isInstalled) openIntent(context, appWidgetId, AppShortcut.openIntent(component))
                else editor,
            )
        }
    }
    if (content is WidgetContent.Stock) {
        setOnClickPendingIntent(
            R.id.widget_stock_refresh, StockWidgetProvider.refreshPricesIntent(context, appWidgetId),
        )
    }
    if (content is WidgetContent.Stopwatch) {
        val toggle = StopwatchWidgetProvider.toggleIntent(context, appWidgetId)
        STOPWATCH_TOGGLES.forEach { setOnClickPendingIntent(it, toggle) }
        val reset = StopwatchWidgetProvider.resetIntent(context, appWidgetId)
        STOPWATCH_RESETS.forEach { setOnClickPendingIntent(it, reset) }
    }
    if (content is WidgetContent.Timetable) {
        setPendingIntentTemplate(R.id.widget_timetable_entries, editor)
    }
    // The rows of a list add which one of them was tapped.
    if (content is WidgetContent.Calendar) {
        setPendingIntentTemplate(
            R.id.widget_calendar_events, OpenCalendarActivity.eventTemplate(context),
        )
    }
    if (content is WidgetContent.Notes) {
        setOnClickPendingIntent(R.id.widget_notes_title, editor)
        setPendingIntentTemplate(
            R.id.widget_notes_items,
            if (content.isChecklist) NotesWidgetProvider.toggleIntent(context, appWidgetId) else editor,
        )
    }
}

private fun openIntent(context: Context, appWidgetId: Int, intent: Intent): PendingIntent =
    PendingIntent.getActivity(
        context,
        appWidgetId,
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

private fun editorIntent(context: Context, appWidgetId: Int): PendingIntent =
    PendingIntent.getActivity(
        context,
        appWidgetId,
        WidgetConfigActivity.editIntent(context, appWidgetId)
            // Its own task, so that finishing goes back to the home screen.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

/** The sizes in dp that the launcher can show the widget at. Never empty. */
fun widgetSizes(kind: WidgetKind, options: Bundle): List<SizeF> {
    val sizes = BundleCompat.getParcelableArrayList(
        options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java,
    )
    if (!sizes.isNullOrEmpty()) return sizes

    // Some launchers only report the older portrait (min x max) and landscape (max x min) bounds.
    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    return listOf(minWidth to maxHeight, maxWidth to minHeight)
        .filter { (width, height) -> width > 0 && height > 0 }
        .map { (width, height) -> SizeF(width.toFloat(), height.toFloat()) }
        .ifEmpty { listOf(kind.defaultSize) }
}
