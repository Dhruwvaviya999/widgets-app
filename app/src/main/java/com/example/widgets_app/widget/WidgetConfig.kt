package com.example.widgets_app.widget

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class ColorMode { AUTO, LIGHT, DARK }

enum class HourFormat { SYSTEM, H12, H24 }

/** When an album shows the next photo by itself. It always does when it is tapped. */
enum class AlbumInterval { TAP, QUARTER, HOUR, DAY }

enum class WeekdayStyle(val format: String) { SHORT("EEE"), FULL("EEEE") }

/** Settings that only make sense for one [WidgetKind]. */
sealed interface WidgetContent {
    /** A clock in one of the [ClockStyle]s. [showSecondHand] and [showHourMarkers] matter to hands only. */
    data class Clock(
        val style: ClockStyle = ClockStyle.HANDS,
        val hourFormat: HourFormat = HourFormat.SYSTEM,
        val showSecondHand: Boolean = false,
        val showHourMarkers: Boolean = false,
    ) : WidgetContent

    data class DigitalClock(val hourFormat: HourFormat = HourFormat.SYSTEM) : WidgetContent

    data class Date(val weekdayStyle: WeekdayStyle = WeekdayStyle.SHORT) : WidgetContent

    data class Battery(val showBluetooth: Boolean = false) : WidgetContent

    /** For every weather widget. They ask to choose a city as long as [city] is null. */
    data class Weather(
        val city: City? = null,
        val unit: TemperatureUnit = TemperatureUnit.SYSTEM,
    ) : WidgetContent

    /** The coming events of the calendars on the phone, or made-up ones for the gallery. */
    data class Calendar(val isSample: Boolean = false) : WidgetContent

    data class Notes(
        val title: String = "",
        val items: List<NoteItem> = emptyList(),
        val isChecklist: Boolean = false,
    ) : WidgetContent {
        companion object {
            // Everything has to fit into one update of the widget, see AppWidgetManager.
            const val MAX_ITEMS = 50
            const val MAX_TEXT_LENGTH = 200
        }
    }

    /** [photo] is a file in [PhotoStore]. The widget asks to choose one as long as it is null. */
    data class Photo(val photo: String? = null) : WidgetContent

    /** [photos] are files in [PhotoStore], and [taps] counts how often the next one was asked for. */
    data class Album(
        val photos: List<String> = emptyList(),
        val interval: AlbumInterval = AlbumInterval.HOUR,
        val taps: Int = 0,
    ) : WidgetContent {
        companion object {
            const val MAX_PHOTOS = 12
        }
    }

    data class PhotoClock(
        val photo: String? = null,
        val hourFormat: HourFormat = HourFormat.SYSTEM,
    ) : WidgetContent

    /** [elapsed] are the milliseconds before [start], which is null while the stopwatch is paused. */
    data class Stopwatch(
        val elapsed: Long = 0,
        val start: StopwatchMoment? = null,
    ) : WidgetContent

    data class Device(val info: DeviceInfo = DeviceInfo.STORAGE) : WidgetContent

    /** Copied from the contacts app when it is chosen. The widget asks for one while it is empty. */
    data class Contact(val name: String = "", val number: String = "") : WidgetContent

    /** [component] is the activity to open, or [AppShortcut.SAMPLE]. */
    data class App(val component: String? = null) : WidgetContent

    /** [zones] are the ids of time zones, such as "Europe/London". */
    data class WorldClock(
        val zones: List<String> = listOf("Europe/London", "America/New_York", "Asia/Tokyo"),
        val hourFormat: HourFormat = HourFormat.SYSTEM,
    ) : WidgetContent {
        companion object {
            const val MAX_ZONES = 3
        }
    }

    /** The next alarm of the phone, or a made-up one for the gallery. */
    data class Alarm(val isSample: Boolean = false) : WidgetContent

    /** The widget asks to choose a date as long as [date] is null. */
    data class Countdown(
        val title: String = "",
        val date: LocalDate? = null,
        val repeatsYearly: Boolean = false,
    ) : WidgetContent

    data class Counter(
        val title: String = "",
        val goal: Int = 8,
        val count: Int = 0,
        /** When [count] was last changed. */
        val day: LocalDate? = null,
        val resetsDaily: Boolean = true,
    ) : WidgetContent {
        companion object {
            const val MAX_GOAL = 50
            const val MAX_COUNT = 9999
        }
    }

    data class Quote(
        val text: String = "",
        val author: String = "",
        val font: QuoteFont = QuoteFont.PLAIN,
    ) : WidgetContent {
        companion object {
            const val MAX_LENGTH = 300
        }
    }

    /** [components] are the activities to open. The gallery shows made-up ones. */
    data class Dock(
        val components: List<String> = emptyList(),
        val isSample: Boolean = false,
    ) : WidgetContent {
        companion object {
            const val MAX_APPS = 8
        }
    }

    data class Timetable(val entries: List<TimetableEntry> = emptyList()) : WidgetContent {
        companion object {
            const val MAX_ENTRIES = 60
        }
    }

    /** [done] are the days on which the habit was ticked off. */
    data class Habit(
        val title: String = "",
        val done: Set<LocalDate> = emptySet(),
    ) : WidgetContent {
        companion object {
            /** Older days are forgotten, so a streak can't get longer than this. */
            const val MAX_DAYS = 1000
        }
    }

    /** What is in the code depends on [type]. The other fields only keep what was typed before. */
    data class Qr(
        val type: QrType = QrType.LINK,
        val label: String = "",
        val text: String = "",
        val upiId: String = "",
        val upiName: String = "",
        val network: String = "",
        val password: String = "",
    ) : WidgetContent {
        companion object {
            /** Of [text], in bytes. */
            const val MAX_LENGTH = 300
        }
    }

    /** The widget asks to choose something as long as [instrument] is null. */
    data class Stock(
        val instrument: Instrument? = null,
        val range: StockRange = StockRange.DAY,
    ) : WidgetContent {
        val query get() = instrument?.let { StockQuery(it, range) }
    }

    /** What is playing on the phone, or a made-up track for the gallery. */
    data class Music(val isSample: Boolean = false) : WidgetContent

    /** The connected earphones, or made-up ones for the gallery. */
    data class Earbuds(val isSample: Boolean = false) : WidgetContent

    /** What was rolled last. */
    data class Dice(val value: Int = 5) : WidgetContent

    /** For widgets without settings of their own. */
    data object Plain : WidgetContent
}

data class NoteItem(val text: String, val isChecked: Boolean = false)

/** Something that happens every week on [days], and ends on the same day. */
data class TimetableEntry(
    val title: String,
    val days: Set<DayOfWeek>,
    val start: LocalTime,
    val end: LocalTime,
)

data class WidgetConfig(
    val palette: WidgetPalette = WidgetPalette.WALLPAPER,
    val mode: ColorMode = ColorMode.AUTO,
    val shape: WidgetShape = WidgetShape.COOKIE_9,
    /** Only used by [WidgetShape.ROUNDED_RECTANGLE]; the other shapes define their own corners. */
    val cornerRadiusDp: Int = 28,
    /** 0 is fully transparent, 100 is opaque. */
    val backgroundOpacity: Int = 100,
    val content: WidgetContent,
) {
    /** The files of a widget with photos. */
    val photos: List<String>
        get() = when (content) {
            is WidgetContent.Photo -> listOfNotNull(content.photo)
            is WidgetContent.PhotoClock -> listOfNotNull(content.photo)
            is WidgetContent.Album -> content.photos
            else -> emptyList()
        }

    fun toJson(): String = JSONObject()
        .put(KEY_PALETTE, palette.name)
        .put(KEY_MODE, mode.name)
        .put(KEY_SHAPE, shape.name)
        .put(KEY_CORNER_RADIUS, cornerRadiusDp)
        .put(KEY_OPACITY, backgroundOpacity)
        .put(KEY_CONTENT, content.toJson())
        .toString()

    companion object {
        const val MAX_CORNER_RADIUS_DP = 96

        /** Unknown or missing values fall back to the kind's defaults, so old configs keep loading. */
        fun fromJson(kind: WidgetKind, json: String?): WidgetConfig {
            val default = kind.defaultConfig
            if (json == null) return default
            val root = try {
                JSONObject(json)
            } catch (_: JSONException) {
                return default
            }
            return WidgetConfig(
                palette = root.enum(KEY_PALETTE, default.palette),
                mode = root.enum(KEY_MODE, default.mode),
                shape = if (kind.hasShapes) root.enum(KEY_SHAPE, default.shape) else default.shape,
                cornerRadiusDp = root.optInt(KEY_CORNER_RADIUS, default.cornerRadiusDp)
                    .coerceIn(0, MAX_CORNER_RADIUS_DP),
                backgroundOpacity = root.optInt(KEY_OPACITY, default.backgroundOpacity)
                    .coerceIn(0, 100),
                content = contentFromJson(
                    root.optJSONObject(KEY_CONTENT) ?: JSONObject(),
                    default.content,
                    kind,
                ),
            )
        }
    }
}

private const val KEY_PALETTE = "palette"
private const val KEY_MODE = "mode"
private const val KEY_SHAPE = "shape"
private const val KEY_CORNER_RADIUS = "cornerRadiusDp"
private const val KEY_OPACITY = "backgroundOpacity"
private const val KEY_CONTENT = "content"
private const val KEY_STYLE = "style"
private const val KEY_SECOND_HAND = "showSecondHand"
private const val KEY_HOUR_MARKERS = "showHourMarkers"
private const val KEY_HOUR_FORMAT = "hourFormat"
private const val KEY_WEEKDAY = "weekdayStyle"
private const val KEY_BLUETOOTH = "showBluetooth"
private const val KEY_UNIT = "unit"
private const val KEY_CITY = "city"
private const val KEY_LATITUDE = "latitude"
private const val KEY_LONGITUDE = "longitude"
private const val KEY_MY_LOCATION = "isMyLocation"
private const val KEY_TITLE = "title"
private const val KEY_ITEMS = "items"
private const val KEY_TEXT = "text"
private const val KEY_CHECKED = "isChecked"
private const val KEY_CHECKLIST = "isChecklist"
private const val KEY_PHOTO = "photo"
private const val KEY_PHOTOS = "photos"
private const val KEY_INTERVAL = "interval"
private const val KEY_TAPS = "taps"
private const val KEY_ELAPSED = "elapsed"
private const val KEY_WALL = "startWall"
private const val KEY_UPTIME = "startUptime"
private const val KEY_BOOT = "startBoot"
private const val KEY_INSTRUMENT = "instrument"
private const val KEY_SYMBOL = "symbol"
private const val KEY_MARKET = "market"
private const val KEY_RANGE = "range"
private const val KEY_INFO = "info"
private const val KEY_NAME = "name"
private const val KEY_NUMBER = "number"
private const val KEY_COMPONENT = "component"
private const val KEY_ZONES = "zones"
private const val KEY_DATE = "date"
private const val KEY_YEARLY = "repeatsYearly"
private const val KEY_GOAL = "goal"
private const val KEY_COUNT = "count"
private const val KEY_DAILY = "resetsDaily"
private const val KEY_AUTHOR = "author"
private const val KEY_FONT = "font"
private const val KEY_COMPONENTS = "components"
private const val KEY_ENTRIES = "entries"
private const val KEY_DAYS = "days"
private const val KEY_START = "start"
private const val KEY_END = "end"
private const val KEY_DONE = "done"
private const val KEY_TYPE = "type"
private const val KEY_LABEL = "label"
private const val KEY_UPI_ID = "upiId"
private const val KEY_UPI_NAME = "upiName"
private const val KEY_NETWORK = "network"
private const val KEY_PASSWORD = "password"

private fun WidgetContent.toJson(): JSONObject = when (this) {
    is WidgetContent.Clock -> JSONObject()
        .put(KEY_STYLE, style.name)
        .put(KEY_HOUR_FORMAT, hourFormat.name)
        .put(KEY_SECOND_HAND, showSecondHand)
        .put(KEY_HOUR_MARKERS, showHourMarkers)
    is WidgetContent.DigitalClock -> JSONObject().put(KEY_HOUR_FORMAT, hourFormat.name)
    is WidgetContent.Date -> JSONObject().put(KEY_WEEKDAY, weekdayStyle.name)
    is WidgetContent.Battery -> JSONObject().put(KEY_BLUETOOTH, showBluetooth)
    is WidgetContent.Weather -> JSONObject()
        .put(KEY_UNIT, unit.name)
        .putOpt(KEY_CITY, city?.name)
        .putOpt(KEY_LATITUDE, city?.latitude)
        .putOpt(KEY_LONGITUDE, city?.longitude)
        .putOpt(KEY_MY_LOCATION, city?.isMyLocation)
    is WidgetContent.Calendar -> JSONObject()
    is WidgetContent.Notes -> JSONObject()
        .put(KEY_TITLE, title)
        .put(KEY_CHECKLIST, isChecklist)
        .put(
            KEY_ITEMS,
            JSONArray(
                items.filter { it.text.isNotBlank() }
                    .map { JSONObject().put(KEY_TEXT, it.text).put(KEY_CHECKED, it.isChecked) },
            ),
        )
    is WidgetContent.Photo -> JSONObject().putOpt(KEY_PHOTO, photo)
    is WidgetContent.Album -> JSONObject()
        .put(KEY_PHOTOS, JSONArray(photos))
        .put(KEY_INTERVAL, interval.name)
        .put(KEY_TAPS, taps)
    is WidgetContent.PhotoClock -> JSONObject()
        .putOpt(KEY_PHOTO, photo)
        .put(KEY_HOUR_FORMAT, hourFormat.name)
    is WidgetContent.Stopwatch -> JSONObject()
        .put(KEY_ELAPSED, elapsed)
        .putOpt(KEY_WALL, start?.wall)
        .putOpt(KEY_UPTIME, start?.uptime)
        .putOpt(KEY_BOOT, start?.boot)
    is WidgetContent.Device -> JSONObject().put(KEY_INFO, info.name)
    is WidgetContent.Contact -> JSONObject().put(KEY_NAME, name).put(KEY_NUMBER, number)
    is WidgetContent.App -> JSONObject().putOpt(KEY_COMPONENT, component)
    is WidgetContent.WorldClock -> JSONObject()
        .put(KEY_ZONES, JSONArray(zones))
        .put(KEY_HOUR_FORMAT, hourFormat.name)
    is WidgetContent.Alarm -> JSONObject()
    is WidgetContent.Countdown -> JSONObject()
        .put(KEY_TITLE, title)
        .putOpt(KEY_DATE, date?.toString())
        .put(KEY_YEARLY, repeatsYearly)
    is WidgetContent.Counter -> JSONObject()
        .put(KEY_TITLE, title)
        .put(KEY_GOAL, goal)
        .put(KEY_COUNT, count)
        .putOpt(KEY_DATE, day?.toString())
        .put(KEY_DAILY, resetsDaily)
    is WidgetContent.Quote -> JSONObject()
        .put(KEY_TEXT, text)
        .put(KEY_AUTHOR, author)
        .put(KEY_FONT, font.name)
    is WidgetContent.Dock -> JSONObject().put(KEY_COMPONENTS, JSONArray(components))
    is WidgetContent.Timetable -> JSONObject().put(
        KEY_ENTRIES,
        JSONArray(
            entries.map { entry ->
                JSONObject()
                    .put(KEY_TITLE, entry.title)
                    .put(KEY_DAYS, JSONArray(entry.days.map { it.value }.sorted()))
                    .put(KEY_START, entry.start.toString())
                    .put(KEY_END, entry.end.toString())
            },
        ),
    )
    is WidgetContent.Habit -> JSONObject()
        .put(KEY_TITLE, title)
        .put(KEY_DONE, JSONArray(done.map { it.toEpochDay() }.sorted()))
    is WidgetContent.Qr -> JSONObject()
        .put(KEY_TYPE, type.name)
        .put(KEY_LABEL, label)
        .put(KEY_TEXT, text)
        .put(KEY_UPI_ID, upiId)
        .put(KEY_UPI_NAME, upiName)
        .put(KEY_NETWORK, network)
        .put(KEY_PASSWORD, password)
    is WidgetContent.Stock -> JSONObject()
        .put(KEY_RANGE, range.name)
        .putOpt(KEY_INSTRUMENT, instrument?.key)
        .putOpt(KEY_SYMBOL, instrument?.symbol)
        .putOpt(KEY_NAME, instrument?.name)
        .putOpt(KEY_MARKET, instrument?.market?.name)
    is WidgetContent.Dice -> JSONObject().put(KEY_COUNT, value)
    is WidgetContent.Music, is WidgetContent.Earbuds, is WidgetContent.Plain -> JSONObject()
}

private fun contentFromJson(json: JSONObject, default: WidgetContent, kind: WidgetKind): WidgetContent =
    when (default) {
        is WidgetContent.Clock -> WidgetContent.Clock(
            // A clock with hands can't be given the style of a digital one, see WidgetKind.clockStyles.
            style = json.enum(KEY_STYLE, default.style).takeIf { it in kind.clockStyles } ?: default.style,
            hourFormat = json.enum(KEY_HOUR_FORMAT, default.hourFormat),
            showSecondHand = json.optBoolean(KEY_SECOND_HAND, default.showSecondHand),
            showHourMarkers = json.optBoolean(KEY_HOUR_MARKERS, default.showHourMarkers),
        )
        is WidgetContent.DigitalClock ->
            WidgetContent.DigitalClock(json.enum(KEY_HOUR_FORMAT, default.hourFormat))
        is WidgetContent.Date ->
            WidgetContent.Date(json.enum(KEY_WEEKDAY, default.weekdayStyle))
        is WidgetContent.Battery ->
            WidgetContent.Battery(json.optBoolean(KEY_BLUETOOTH, default.showBluetooth))
        is WidgetContent.Weather -> {
            val city = City(
                name = json.optString(KEY_CITY),
                latitude = json.optDouble(KEY_LATITUDE),
                longitude = json.optDouble(KEY_LONGITUDE),
                isMyLocation = json.optBoolean(KEY_MY_LOCATION),
            )
            val isValid = city.name.isNotEmpty() && city.latitude in -90.0..90.0 &&
                city.longitude in -180.0..180.0
            WidgetContent.Weather(
                city = if (isValid) city else default.city,
                unit = json.enum(KEY_UNIT, default.unit),
            )
        }
        is WidgetContent.Calendar -> default
        is WidgetContent.Notes -> WidgetContent.Notes(
            title = json.optString(KEY_TITLE, default.title),
            items = json.optJSONArray(KEY_ITEMS)?.let { array ->
                (0 until array.length()).mapNotNull(array::optJSONObject)
                    .map { NoteItem(it.optString(KEY_TEXT), it.optBoolean(KEY_CHECKED)) }
            } ?: default.items,
            isChecklist = json.optBoolean(KEY_CHECKLIST, default.isChecklist),
        )
        is WidgetContent.Photo ->
            WidgetContent.Photo(json.optString(KEY_PHOTO).ifEmpty { default.photo })
        is WidgetContent.Album -> WidgetContent.Album(
            photos = json.optJSONArray(KEY_PHOTOS)?.strings()?.take(WidgetContent.Album.MAX_PHOTOS)
                ?: default.photos,
            interval = json.enum(KEY_INTERVAL, default.interval),
            taps = json.optInt(KEY_TAPS, default.taps).coerceAtLeast(0),
        )
        is WidgetContent.PhotoClock -> WidgetContent.PhotoClock(
            photo = json.optString(KEY_PHOTO).ifEmpty { default.photo },
            hourFormat = json.enum(KEY_HOUR_FORMAT, default.hourFormat),
        )
        is WidgetContent.Stopwatch -> WidgetContent.Stopwatch(
            elapsed = json.optLong(KEY_ELAPSED, default.elapsed).coerceAtLeast(0),
            start = if (json.has(KEY_WALL)) StopwatchMoment(
                json.optLong(KEY_WALL), json.optLong(KEY_UPTIME), json.optInt(KEY_BOOT),
            ) else default.start,
        )
        is WidgetContent.Device -> WidgetContent.Device(json.enum(KEY_INFO, default.info))
        is WidgetContent.Contact -> WidgetContent.Contact(
            name = json.optString(KEY_NAME, default.name),
            number = json.optString(KEY_NUMBER, default.number),
        )
        is WidgetContent.App ->
            WidgetContent.App(json.optString(KEY_COMPONENT).ifEmpty { default.component })
        is WidgetContent.WorldClock -> WidgetContent.WorldClock(
            zones = json.optJSONArray(KEY_ZONES)?.let { array ->
                (0 until array.length()).map(array::optString).filter { it.isNotEmpty() }
                    .take(WidgetContent.WorldClock.MAX_ZONES)
            }?.ifEmpty { null } ?: default.zones,
            hourFormat = json.enum(KEY_HOUR_FORMAT, default.hourFormat),
        )
        is WidgetContent.Alarm -> default
        is WidgetContent.Countdown -> WidgetContent.Countdown(
            title = json.optString(KEY_TITLE, default.title),
            date = json.optDate(KEY_DATE) ?: default.date,
            repeatsYearly = json.optBoolean(KEY_YEARLY, default.repeatsYearly),
        )
        is WidgetContent.Counter -> WidgetContent.Counter(
            title = json.optString(KEY_TITLE, default.title),
            goal = json.optInt(KEY_GOAL, default.goal).coerceIn(1, WidgetContent.Counter.MAX_GOAL),
            count = json.optInt(KEY_COUNT, default.count)
                .coerceIn(0, WidgetContent.Counter.MAX_COUNT),
            day = json.optDate(KEY_DATE) ?: default.day,
            resetsDaily = json.optBoolean(KEY_DAILY, default.resetsDaily),
        )
        is WidgetContent.Quote -> WidgetContent.Quote(
            text = json.optString(KEY_TEXT, default.text),
            author = json.optString(KEY_AUTHOR, default.author),
            font = json.enum(KEY_FONT, default.font),
        )
        is WidgetContent.Dock -> WidgetContent.Dock(
            json.optJSONArray(KEY_COMPONENTS)?.let { array ->
                (0 until array.length()).map(array::optString).filter { it.isNotEmpty() }
                    .take(WidgetContent.Dock.MAX_APPS)
            } ?: default.components,
        )
        is WidgetContent.Timetable -> WidgetContent.Timetable(
            json.optJSONArray(KEY_ENTRIES)?.let { array ->
                (0 until array.length()).mapNotNull(array::optJSONObject)
                    .mapNotNull(::timetableEntryFromJson)
                    .take(WidgetContent.Timetable.MAX_ENTRIES)
            } ?: default.entries,
        )
        is WidgetContent.Habit -> WidgetContent.Habit(
            title = json.optString(KEY_TITLE, default.title),
            done = json.optJSONArray(KEY_DONE)?.let { array ->
                (0 until array.length()).map(array::optLong)
                    // 0 stands for a value that is no number, and LocalDate has a limit.
                    .filter { it in 1..MAX_EPOCH_DAY }
                    .mapTo(mutableSetOf(), LocalDate::ofEpochDay)
            } ?: default.done,
        )
        is WidgetContent.Qr -> WidgetContent.Qr(
            type = json.enum(KEY_TYPE, default.type),
            label = json.optString(KEY_LABEL, default.label),
            text = json.optString(KEY_TEXT, default.text),
            upiId = json.optString(KEY_UPI_ID, default.upiId),
            upiName = json.optString(KEY_UPI_NAME, default.upiName),
            network = json.optString(KEY_NETWORK, default.network),
            password = json.optString(KEY_PASSWORD, default.password),
        )
        is WidgetContent.Stock -> WidgetContent.Stock(
            instrument = json.optString(KEY_INSTRUMENT).ifEmpty { null }?.let {
                Instrument(
                    it, json.optString(KEY_SYMBOL), json.optString(KEY_NAME),
                    json.enum(KEY_MARKET, StockMarket.NSE),
                )
            } ?: default.instrument,
            range = json.enum(KEY_RANGE, default.range),
        )
        is WidgetContent.Dice ->
            WidgetContent.Dice(json.optInt(KEY_COUNT, default.value).coerceIn(1, 6))
        is WidgetContent.Music, is WidgetContent.Earbuds, is WidgetContent.Plain -> default
    }

/** About the year 4700. */
private const val MAX_EPOCH_DAY = 1_000_000L

/** Null if something is missing or can't be right. */
private fun timetableEntryFromJson(json: JSONObject): TimetableEntry? {
    val days = json.optJSONArray(KEY_DAYS)?.let { array ->
        (0 until array.length()).map(array::optInt).filter { it in 1..7 }.map(DayOfWeek::of).toSet()
    }.orEmpty()
    val start = json.optTime(KEY_START)
    val end = json.optTime(KEY_END)
    if (days.isEmpty() || start == null || end == null || end <= start) return null
    return TimetableEntry(json.optString(KEY_TITLE), days, start, end)
}

/** The photos in a stored config, if it is one of a widget with photos. */
internal fun photosInJson(json: String): List<String> = try {
    val content = JSONObject(json).optJSONObject(KEY_CONTENT)
    listOfNotNull(content?.optString(KEY_PHOTO)?.ifEmpty { null }) +
        content?.optJSONArray(KEY_PHOTOS)?.strings().orEmpty()
} catch (_: JSONException) {
    emptyList()
}

private fun JSONArray.strings(): List<String> =
    (0 until length()).map(::optString).filter { it.isNotEmpty() }

private fun JSONObject.optDate(key: String): LocalDate? = try {
    optString(key).ifEmpty { null }?.let(LocalDate::parse)
} catch (_: DateTimeParseException) {
    null
}

private fun JSONObject.optTime(key: String): LocalTime? = try {
    optString(key).ifEmpty { null }?.let(LocalTime::parse)
} catch (_: DateTimeParseException) {
    null
}

private inline fun <reified T : Enum<T>> JSONObject.enum(key: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == optString(key) } ?: default
