package com.example.widgets_app.widget

import java.time.LocalDate
import java.time.format.DateTimeParseException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class ColorMode { AUTO, LIGHT, DARK }

enum class HourFormat { SYSTEM, H12, H24 }

enum class WeekdayStyle(val format: String) { SHORT("EEE"), FULL("EEEE") }

/** Settings that only make sense for one [WidgetKind]. */
sealed interface WidgetContent {
    data class AnalogClock(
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

    /** For widgets without settings of their own. */
    data object Plain : WidgetContent
}

data class NoteItem(val text: String, val isChecked: Boolean = false)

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
    /** The file of a photo widget. */
    val photo: String? get() = (content as? WidgetContent.Photo)?.photo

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

private fun WidgetContent.toJson(): JSONObject = when (this) {
    is WidgetContent.AnalogClock -> JSONObject()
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
    is WidgetContent.Plain -> JSONObject()
}

private fun contentFromJson(json: JSONObject, default: WidgetContent): WidgetContent =
    when (default) {
        is WidgetContent.AnalogClock -> WidgetContent.AnalogClock(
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
        is WidgetContent.Plain -> default
    }

/** The photo in a stored config, if it is one of a photo widget. */
internal fun photoInJson(json: String): String? = try {
    JSONObject(json).optJSONObject(KEY_CONTENT)?.optString(KEY_PHOTO)?.ifEmpty { null }
} catch (_: JSONException) {
    null
}

private fun JSONObject.optDate(key: String): LocalDate? = try {
    optString(key).ifEmpty { null }?.let(LocalDate::parse)
} catch (_: DateTimeParseException) {
    null
}

private inline fun <reified T : Enum<T>> JSONObject.enum(key: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == optString(key) } ?: default
