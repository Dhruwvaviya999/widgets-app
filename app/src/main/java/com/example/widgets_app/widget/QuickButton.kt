package com.example.widgets_app.widget

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.widgets_app.R
import kotlin.math.min

enum class QuickButton(
    @get:StringRes val label: Int,
    @get:DrawableRes val icon: Int,
    val shape: WidgetShape,
    val id: Int,
    val shapeId: Int,
    val iconId: Int,
) {
    CAMERA(
        R.string.button_camera, R.drawable.ic_camera, WidgetShape.COOKIE_9,
        R.id.widget_button1, R.id.widget_button1_shape, R.id.widget_button1_icon,
    ),
    CALCULATOR(
        R.string.button_calculator, R.drawable.ic_calculator, WidgetShape.COOKIE_4,
        R.id.widget_button2, R.id.widget_button2_shape, R.id.widget_button2_icon,
    ),
    SEARCH(
        R.string.button_search, R.drawable.ic_search, WidgetShape.CLOVER_8,
        R.id.widget_button3, R.id.widget_button3_shape, R.id.widget_button3_icon,
    );

    /** What to open. The later ones are for phones without an app for the earlier ones. */
    fun intents(): List<Intent> = when (this) {
        CAMERA -> listOf(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        CALCULATOR ->
            listOf(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
        SEARCH -> listOf(
            Intent(SearchManager.INTENT_ACTION_GLOBAL_SEARCH),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
        )
    }
}

internal fun RemoteViews.bindButtons(context: Context, colors: PaletteColors, size: SizeF) {
    val gap = 0.05f * size.width
    val side = min(0.74f * size.height, (size.width - 4 * gap) / 3).coerceAtMost(96f)
    for (button in QuickButton.entries) {
        setViewLayoutWidth(button.id, side, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(button.id, side, COMPLEX_UNIT_DIP)
        if (button.ordinal > 0) {
            setViewLayoutMargin(button.id, RemoteViews.MARGIN_START, gap, COMPLEX_UNIT_DIP)
        }
        setContentDescription(button.id, context.getString(button.label))
        setImageViewBitmap(button.shapeId, button.shape.bitmap(BADGE_PX))
        setColorStateList(button.shapeId, "setImageTintList", colors.highlight)
        setImageViewResource(button.iconId, button.icon)
        setViewLayoutWidth(button.iconId, 0.5f * side, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(button.iconId, 0.5f * side, COMPLEX_UNIT_DIP)
        setColorStateList(button.iconId, "setImageTintList", colors.container)
    }
}
