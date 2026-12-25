@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.example.widgets_app.ui

import android.util.SizeF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.BLUETOOTH_PERMISSION
import com.example.widgets_app.widget.ClockStyle
import com.example.widgets_app.widget.ColorMode
import com.example.widgets_app.widget.DeviceInfo
import com.example.widgets_app.widget.HourFormat
import com.example.widgets_app.widget.TemperatureUnit
import com.example.widgets_app.widget.WeekdayStyle
import com.example.widgets_app.widget.WidgetConfig
import com.example.widgets_app.widget.WidgetContent
import com.example.widgets_app.widget.WidgetKind
import com.example.widgets_app.widget.WidgetPalette
import com.example.widgets_app.widget.WidgetShape
import com.example.widgets_app.widget.code
import com.example.widgets_app.widget.hasBluetoothPermission
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    kind: WidgetKind,
    config: WidgetConfig,
    previewSize: SizeF,
    confirmLabel: String,
    onChange: (WidgetConfig) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(kind.title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = onConfirm,
                enabled = when (val content = config.content) {
                    is WidgetContent.Weather -> content.city != null
                    is WidgetContent.Photo -> content.photo != null
                    is WidgetContent.Album -> content.photos.isNotEmpty()
                    is WidgetContent.PhotoClock -> content.photo != null
                    is WidgetContent.Contact -> content.number.isNotBlank()
                    is WidgetContent.App -> content.component != null
                    is WidgetContent.Countdown -> content.date != null
                    is WidgetContent.Quote -> content.text.isNotBlank()
                    is WidgetContent.Dock -> content.components.isNotEmpty()
                    is WidgetContent.Qr -> content.code != null
                    is WidgetContent.Stock -> content.instrument != null
                    else -> true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
            ) { Text(confirmLabel) }
        },
    ) { innerPadding ->
        BoxWithConstraints(
            Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
        ) {
            val preview: @Composable (Modifier) -> Unit =
                { PreviewPane(kind, config, previewSize, it) }
            val options: @Composable (Modifier) -> Unit = { Options(kind, config, onChange, it) }
            val previewHeight = minOf(maxHeight * 0.45f, 360.dp)
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize()) {
                    preview(Modifier.weight(1f).fillMaxHeight())
                    options(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    preview(Modifier.fillMaxWidth().height(previewHeight))
                    options(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PreviewPane(
    kind: WidgetKind,
    config: WidgetConfig,
    size: SizeF,
    modifier: Modifier,
) {
    WidgetPreview(
        kind = kind,
        config = config,
        modifier = modifier
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(24.dp),
        size = size,
        maxScale = 2f,
    )
}

@Composable
private fun Options(
    kind: WidgetKind,
    config: WidgetConfig,
    onChange: (WidgetConfig) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
    ) {
        ContentOptions(kind, config) { onChange(config.copy(content = it)) }

        if (kind.hasShapes) {
            SectionTitle(stringResource(R.string.section_shape))
            ShapePicker(config.shape) { onChange(config.copy(shape = it)) }
        }
        if (config.shape == WidgetShape.ROUNDED_RECTANGLE && config.backgroundOpacity > 0) {
            SectionTitle(stringResource(R.string.corner_radius_value, config.cornerRadiusDp))
            IntSlider(config.cornerRadiusDp, WidgetConfig.MAX_CORNER_RADIUS_DP) {
                onChange(config.copy(cornerRadiusDp = it))
            }
        }

        // A photo has its own colors, and only the time on it can have another one.
        val isPhotoClock = kind == WidgetKind.PHOTO_CLOCK
        val isPhoto = isPhotoClock || kind == WidgetKind.PHOTO || kind == WidgetKind.ALBUM
        if (!isPhoto || isPhotoClock) {
            SectionTitle(stringResource(R.string.section_colors))
            PalettePicker(config) { onChange(config.copy(palette = it)) }
        }
        if (!isPhoto) {
            // At a Glance is mostly text, and there "dark" would mean light text.
            val isText = kind == WidgetKind.GLANCE
            SectionTitle(stringResource(if (isText) R.string.section_text else R.string.section_theme))
            Choices(ColorMode.entries, config.mode, { if (isText) it.textLabel else it.label }) {
                onChange(config.copy(mode = it))
            }
        }

        SectionTitle(
            stringResource(
                if (isPhoto) R.string.photo_opacity_value else R.string.opacity_value,
                config.backgroundOpacity,
            ),
        )
        IntSlider(config.backgroundOpacity, max = 100) {
            onChange(config.copy(backgroundOpacity = it))
        }
    }
}

@Composable
private fun ContentOptions(
    kind: WidgetKind,
    config: WidgetConfig,
    onChange: (WidgetContent) -> Unit,
) {
    when (val content = config.content) {
        is WidgetContent.Clock -> {
            SectionTitle(stringResource(R.string.section_clock_style))
            ClockStylePicker(kind, config, content) { onChange(content.copy(style = it)) }
            if (content.style.isAnalog) {
                SwitchRow(stringResource(R.string.option_second_hand), content.showSecondHand) {
                    onChange(content.copy(showSecondHand = it))
                }
                SwitchRow(stringResource(R.string.option_hour_markers), content.showHourMarkers) {
                    onChange(content.copy(showHourMarkers = it))
                }
            } else {
                SectionTitle(stringResource(R.string.section_hour_format))
                Choices(HourFormat.entries, content.hourFormat, { it.label }) {
                    onChange(content.copy(hourFormat = it))
                }
            }
        }
        is WidgetContent.DigitalClock -> {
            SectionTitle(stringResource(R.string.section_hour_format))
            Choices(HourFormat.entries, content.hourFormat, { it.label }) {
                onChange(content.copy(hourFormat = it))
            }
        }
        is WidgetContent.Date -> {
            SectionTitle(stringResource(R.string.section_weekday))
            Choices(WeekdayStyle.entries, content.weekdayStyle, { it.label }) {
                onChange(content.copy(weekdayStyle = it))
            }
        }
        is WidgetContent.Battery -> BluetoothSwitch(content.showBluetooth) {
            onChange(content.copy(showBluetooth = it))
        }
        is WidgetContent.Weather -> {
            SectionTitle(stringResource(R.string.section_city))
            CityPicker(kind, content.city) { onChange(content.copy(city = it)) }
            if (kind in setOf(WidgetKind.SUN, WidgetKind.UV, WidgetKind.AIR, WidgetKind.RAIN)) return
            SectionTitle(stringResource(R.string.section_unit))
            Choices(TemperatureUnit.entries, content.unit, { it.label }) {
                onChange(content.copy(unit = it))
            }
        }
        is WidgetContent.Calendar -> CalendarAccess()
        is WidgetContent.Notes -> NotesEditor(content, onChange)
        is WidgetContent.Photo -> PhotoPicker(content.photo) { onChange(content.copy(photo = it)) }
        is WidgetContent.Album -> AlbumEditor(content, onChange)
        is WidgetContent.PhotoClock -> {
            PhotoPicker(content.photo) { onChange(content.copy(photo = it)) }
            SectionTitle(stringResource(R.string.section_hour_format))
            Choices(HourFormat.entries, content.hourFormat, { it.label }) {
                onChange(content.copy(hourFormat = it))
            }
        }
        is WidgetContent.Device -> {
            SectionTitle(stringResource(R.string.section_device))
            Choices(DeviceInfo.entries, content.info, { it.label }) {
                onChange(content.copy(info = it))
            }
        }
        is WidgetContent.Contact -> ContactPicker(content, onChange)
        is WidgetContent.App -> AppPicker(content.component) { onChange(content.copy(component = it)) }
        is WidgetContent.WorldClock -> {
            SectionTitle(stringResource(R.string.section_world))
            ZonePicker(content.zones) { onChange(content.copy(zones = it)) }
            SectionTitle(stringResource(R.string.section_hour_format))
            Choices(HourFormat.entries, content.hourFormat, { it.label }) {
                onChange(content.copy(hourFormat = it))
            }
        }
        is WidgetContent.Countdown -> CountdownEditor(content, onChange)
        is WidgetContent.Counter -> CounterEditor(content, onChange)
        is WidgetContent.Quote -> QuoteEditor(content, onChange)
        is WidgetContent.Dock -> DockEditor(content.components) {
            onChange(content.copy(components = it))
        }
        is WidgetContent.Timetable -> TimetableEditor(content, onChange)
        is WidgetContent.Habit -> HabitEditor(content, onChange)
        is WidgetContent.Qr -> QrEditor(content, onChange)
        is WidgetContent.Stock -> StockPicker(content, onChange)
        is WidgetContent.Music -> MusicAccess()
        is WidgetContent.Earbuds -> EarbudsAccess()
        is WidgetContent.Plain ->
            when (kind) {
                WidgetKind.SOUND_MODES, WidgetKind.SOUND_SWITCH -> SilentAccess()
                WidgetKind.LOCK -> LockAccess()
                else -> {}
            }
        is WidgetContent.Alarm, is WidgetContent.Stopwatch, is WidgetContent.Dice -> {}
    }
}

private val ColorMode.label
    get() = when (this) {
        ColorMode.AUTO -> R.string.mode_auto
        ColorMode.LIGHT -> R.string.mode_light
        ColorMode.DARK -> R.string.mode_dark
    }

private val ColorMode.textLabel
    get() = when (this) {
        ColorMode.AUTO -> R.string.mode_auto
        ColorMode.LIGHT -> R.string.text_dark
        ColorMode.DARK -> R.string.text_light
    }

private val HourFormat.label
    get() = when (this) {
        HourFormat.SYSTEM -> R.string.hour_format_system
        HourFormat.H12 -> R.string.hour_format_12
        HourFormat.H24 -> R.string.hour_format_24
    }

private val TemperatureUnit.label
    get() = when (this) {
        TemperatureUnit.SYSTEM -> R.string.unit_system
        TemperatureUnit.CELSIUS -> R.string.unit_celsius
        TemperatureUnit.FAHRENHEIT -> R.string.unit_fahrenheit
    }

private val WeekdayStyle.label
    get() = when (this) {
        WeekdayStyle.SHORT -> R.string.weekday_short
        WeekdayStyle.FULL -> R.string.weekday_full
    }

/** Asks for the Bluetooth permission, but only when this is switched on. */
@Composable
private fun BluetoothSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    var isDenied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        isDenied = !isGranted
        if (isGranted) onChange(true)
    }
    SwitchRow(stringResource(R.string.option_bluetooth), checked) {
        if (it && !hasBluetoothPermission(context)) permission.launch(BLUETOOTH_PERMISSION)
        else onChange(it)
    }
    Text(
        text = stringResource(if (isDenied) R.string.bluetooth_denied else R.string.bluetooth_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun IntSlider(value: Int, max: Int, min: Int = 0, onChange: (Int) -> Unit) {
    val state = rememberSliderState(value.toFloat(), trackRange = min.toFloat()..max.toFloat())
    Slider(
        state = state,
        onValueChange = {
            state.value = it
            onChange(it.roundToInt())
        },
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
internal fun <T> Choices(options: List<T>, selected: T, label: (T) -> Int, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(stringResource(label(option))) }
        }
    }
}

@Composable
private fun ShapePicker(selected: WidgetShape, onSelect: (WidgetShape) -> Unit) {
    PickerRow(WidgetShape.entries, selected, onSelect, { stringResource(it.label) }) { shape ->
        val outline: Shape = shape.polygon?.toShape() ?: RoundedCornerShape(10.dp)
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primary, outline),
        )
    }
}

/** Every style as a small clock in the colors of the widget. */
@Composable
private fun ClockStylePicker(
    kind: WidgetKind,
    config: WidgetConfig,
    content: WidgetContent.Clock,
    onSelect: (ClockStyle) -> Unit,
) {
    PickerRow(kind.clockStyles, content.style, onSelect, { stringResource(it.label) }) { style ->
        // The clock on its own, not the whole calendar.
        val previewKind = when {
            kind != WidgetKind.CLOCK_CALENDAR -> kind
            style.isAnalog -> WidgetKind.ANALOG_CLOCK
            else -> WidgetKind.DIGITAL_CLOCK
        }
        WidgetPreview(
            previewKind,
            config.copy(
                shape = if (kind == WidgetKind.CLOCK_CALENDAR) previewKind.defaultConfig.shape else config.shape,
                content = content.copy(style = style, showSecondHand = false),
            ),
            Modifier.size(56.dp),
            size = SizeF(110f, 110f),
        )
    }
}

@Composable
private fun PalettePicker(config: WidgetConfig, onSelect: (WidgetPalette) -> Unit) {
    PickerRow(
        WidgetPalette.entries, config.palette, onSelect, { stringResource(it.label) },
    ) { palette ->
        val colors = palette.colors(config.mode)
        Box(
            Modifier
                .size(40.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .background(colorResource(colors.container), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(18.dp).background(colorResource(colors.highlight), CircleShape))
        }
    }
}

@Composable
private fun <T> PickerRow(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    item: @Composable (T) -> Unit,
) {
    val state = rememberLazyListState(options.indexOf(selected).coerceAtLeast(0))
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options) { option ->
            val isSelected = option == selected
            val description = label(option)
            val shape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(shape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                        } else {
                            Modifier
                        },
                    )
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(option) }
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) { item(option) }
        }
    }
}
