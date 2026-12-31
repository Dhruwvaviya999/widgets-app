package com.example.widgets_app.widget

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.example.widgets_app.R

/** Color resources, not resolved colors: the launcher resolves them each time it applies the views. */
class PaletteColors(
    @get:ColorRes val container: Int,
    @get:ColorRes val content: Int,
    @get:ColorRes val contentVariant: Int,
    @get:ColorRes val accent: Int,
    /** What should catch the eye first, like the minute hand and the weather icons. */
    @get:ColorRes val highlight: Int = contentVariant,
    /** The calm counterpart of [highlight], for the hour hand. */
    @get:ColorRes val muted: Int = content,
    /** What is over already, like the wave of a track. */
    @get:ColorRes val past: Int = muted,
    /** An icon in front of [highlight]. */
    @get:ColorRes val onHighlight: Int = container,
    /** An icon in front of [accent]. */
    @get:ColorRes val onAccent: Int = container,
)

/** The colors live in values/widget_palettes.xml and values-night/widget_palettes.xml. */
enum class WidgetPalette(
    @get:StringRes val label: Int,
    private val auto: PaletteColors,
    private val light: PaletteColors,
    private val dark: PaletteColors,
) {
    WALLPAPER(
        label = R.string.palette_wallpaper,
        auto = PaletteColors(
            container = R.color.widget_wallpaper_container,
            content = R.color.widget_wallpaper_content,
            contentVariant = R.color.widget_wallpaper_content_variant,
            accent = R.color.widget_wallpaper_accent,
            highlight = R.color.widget_wallpaper_highlight,
            muted = R.color.widget_wallpaper_muted,
        ),
        light = PaletteColors(
            container = R.color.widget_wallpaper_container_light,
            content = R.color.widget_wallpaper_content_light,
            contentVariant = R.color.widget_wallpaper_content_variant_light,
            accent = R.color.widget_wallpaper_accent_light,
            highlight = R.color.widget_wallpaper_highlight_light,
            muted = R.color.widget_wallpaper_muted_light,
        ),
        dark = PaletteColors(
            container = R.color.widget_wallpaper_container_dark,
            content = R.color.widget_wallpaper_content_dark,
            contentVariant = R.color.widget_wallpaper_content_variant_dark,
            accent = R.color.widget_wallpaper_accent_dark,
            highlight = R.color.widget_wallpaper_highlight_dark,
            muted = R.color.widget_wallpaper_muted_dark,
        ),
    ),
    ROSE(
        label = R.string.palette_rose,
        auto = PaletteColors(
            container = R.color.widget_rose_container,
            content = R.color.widget_rose_content,
            contentVariant = R.color.widget_rose_content_variant,
            accent = R.color.widget_rose_accent,
        ),
        light = PaletteColors(
            container = R.color.widget_rose_container_light,
            content = R.color.widget_rose_content_light,
            contentVariant = R.color.widget_rose_content_variant_light,
            accent = R.color.widget_rose_accent_light,
        ),
        dark = PaletteColors(
            container = R.color.widget_rose_container_dark,
            content = R.color.widget_rose_content_dark,
            contentVariant = R.color.widget_rose_content_variant_dark,
            accent = R.color.widget_rose_accent_dark,
        ),
    ),
    AMBER(
        label = R.string.palette_amber,
        auto = PaletteColors(
            container = R.color.widget_amber_container,
            content = R.color.widget_amber_content,
            contentVariant = R.color.widget_amber_content_variant,
            accent = R.color.widget_amber_accent,
        ),
        light = PaletteColors(
            container = R.color.widget_amber_container_light,
            content = R.color.widget_amber_content_light,
            contentVariant = R.color.widget_amber_content_variant_light,
            accent = R.color.widget_amber_accent_light,
        ),
        dark = PaletteColors(
            container = R.color.widget_amber_container_dark,
            content = R.color.widget_amber_content_dark,
            contentVariant = R.color.widget_amber_content_variant_dark,
            accent = R.color.widget_amber_accent_dark,
        ),
    ),
    COCOA(
        label = R.string.palette_cocoa,
        auto = PaletteColors(
            container = R.color.widget_cocoa_container,
            content = R.color.widget_cocoa_content,
            contentVariant = R.color.widget_cocoa_content_variant,
            accent = R.color.widget_cocoa_accent,
            highlight = R.color.widget_cocoa_highlight,
            muted = R.color.widget_cocoa_muted,
            past = R.color.widget_cocoa_past,
            onHighlight = R.color.widget_cocoa_on_highlight,
            onAccent = R.color.widget_cocoa_on_accent,
        ),
        light = PaletteColors(
            container = R.color.widget_cocoa_container_light,
            content = R.color.widget_cocoa_content_light,
            contentVariant = R.color.widget_cocoa_content_variant_light,
            accent = R.color.widget_cocoa_accent_light,
            highlight = R.color.widget_cocoa_highlight_light,
            muted = R.color.widget_cocoa_muted_light,
            past = R.color.widget_cocoa_past_light,
            onHighlight = R.color.widget_cocoa_on_highlight_light,
            onAccent = R.color.widget_cocoa_on_accent_light,
        ),
        dark = PaletteColors(
            container = R.color.widget_cocoa_container_dark,
            content = R.color.widget_cocoa_content_dark,
            contentVariant = R.color.widget_cocoa_content_variant_dark,
            accent = R.color.widget_cocoa_accent_dark,
            highlight = R.color.widget_cocoa_highlight_dark,
            muted = R.color.widget_cocoa_muted_dark,
            past = R.color.widget_cocoa_past_dark,
            onHighlight = R.color.widget_cocoa_on_highlight_dark,
            onAccent = R.color.widget_cocoa_on_accent_dark,
        ),
    ),
    LAVENDER(
        label = R.string.palette_lavender,
        auto = PaletteColors(
            container = R.color.widget_lavender_container,
            content = R.color.widget_lavender_content,
            contentVariant = R.color.widget_lavender_content_variant,
            accent = R.color.widget_lavender_accent,
        ),
        light = PaletteColors(
            container = R.color.widget_lavender_container_light,
            content = R.color.widget_lavender_content_light,
            contentVariant = R.color.widget_lavender_content_variant_light,
            accent = R.color.widget_lavender_accent_light,
        ),
        dark = PaletteColors(
            container = R.color.widget_lavender_container_dark,
            content = R.color.widget_lavender_content_dark,
            contentVariant = R.color.widget_lavender_content_variant_dark,
            accent = R.color.widget_lavender_accent_dark,
        ),
    ),
    FOREST(
        label = R.string.palette_forest,
        auto = PaletteColors(
            container = R.color.widget_forest_container,
            content = R.color.widget_forest_content,
            contentVariant = R.color.widget_forest_content_variant,
            accent = R.color.widget_forest_accent,
        ),
        light = PaletteColors(
            container = R.color.widget_forest_container_light,
            content = R.color.widget_forest_content_light,
            contentVariant = R.color.widget_forest_content_variant_light,
            accent = R.color.widget_forest_accent_light,
        ),
        dark = PaletteColors(
            container = R.color.widget_forest_container_dark,
            content = R.color.widget_forest_content_dark,
            contentVariant = R.color.widget_forest_content_variant_dark,
            accent = R.color.widget_forest_accent_dark,
        ),
    ),
    OCEAN(
        label = R.string.palette_ocean,
        auto = PaletteColors(
            container = R.color.widget_ocean_container,
            content = R.color.widget_ocean_content,
            contentVariant = R.color.widget_ocean_content_variant,
            accent = R.color.widget_ocean_accent,
        ),
        light = PaletteColors(
            container = R.color.widget_ocean_container_light,
            content = R.color.widget_ocean_content_light,
            contentVariant = R.color.widget_ocean_content_variant_light,
            accent = R.color.widget_ocean_accent_light,
        ),
        dark = PaletteColors(
            container = R.color.widget_ocean_container_dark,
            content = R.color.widget_ocean_content_dark,
            contentVariant = R.color.widget_ocean_content_variant_dark,
            accent = R.color.widget_ocean_accent_dark,
        ),
    ),
    MONO(
        label = R.string.palette_mono,
        auto = PaletteColors(
            container = R.color.widget_mono_container,
            content = R.color.widget_mono_content,
            contentVariant = R.color.widget_mono_content_variant,
            accent = R.color.widget_mono_accent,
        ),
        light = PaletteColors(
            container = R.color.widget_mono_container_light,
            content = R.color.widget_mono_content_light,
            contentVariant = R.color.widget_mono_content_variant_light,
            accent = R.color.widget_mono_accent_light,
        ),
        dark = PaletteColors(
            container = R.color.widget_mono_container_dark,
            content = R.color.widget_mono_content_dark,
            contentVariant = R.color.widget_mono_content_variant_dark,
            accent = R.color.widget_mono_accent_dark,
        ),
    );

    fun colors(mode: ColorMode): PaletteColors = when (mode) {
        ColorMode.AUTO -> auto
        ColorMode.LIGHT -> light
        ColorMode.DARK -> dark
    }
}
