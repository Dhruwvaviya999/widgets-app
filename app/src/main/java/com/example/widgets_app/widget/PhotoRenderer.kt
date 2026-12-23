package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R

/** The photo cut out in the selected shape, which it replaces. */
internal fun RemoteViews.bindPhoto(
    context: Context,
    content: WidgetContent.Photo,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    area: ContentArea,
) {
    // A rounded rectangle has the proportions of the widget, so there the launcher crops.
    val isRectangle = config.shape == WidgetShape.ROUNDED_RECTANGLE
    val photo = content.photo?.let {
        if (isRectangle) PhotoStore.load(context, it)
        else PhotoStore.loadInShape(context, it, config.shape, shapeSidePx(context, size))
    }
    show(R.id.widget_shape, photo == null)
    show(R.id.widget_photo_shape, photo != null && !isRectangle)
    show(R.id.widget_photo_rectangle, photo != null && isRectangle)
    if (photo != null) {
        val id = if (isRectangle) R.id.widget_photo_rectangle else R.id.widget_photo_shape
        setImageViewBitmap(id, photo)
        setInt(id, "setImageAlpha", config.backgroundOpacity * 255 / 100)
        setViewOutlinePreferredRadius(
            R.id.widget_photo_rectangle, cornerRadius(config, size), COMPLEX_UNIT_DIP,
        )
    }
    bindMessage(
        context,
        R.drawable.ic_photo,
        if (photo == null) R.string.photo_choose else null,
        area.width * if (area.isRound) 0.9f else 1f,
        area.height,
        colors,
    )
}
