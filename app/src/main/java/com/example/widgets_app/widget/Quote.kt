package com.example.widgets_app.widget

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TypefaceSpan
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import kotlin.math.min

/** Fonts that every phone has. The first one is the phone's own. */
enum class QuoteFont(val family: String?) { PLAIN(null), SERIF("serif"), SCRIPT("cursive") }

/** The text finds its own size: see the auto size attributes in the layout. */
internal fun RemoteViews.bindQuote(
    context: Context,
    content: WidgetContent.Quote,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val quote = content.text.trim()
    bindMessage(
        context,
        R.drawable.ic_quote,
        if (quote.isEmpty()) R.string.quote_choose else null,
        size.width,
        size.height,
        colors,
    )
    show(R.id.widget_quote_body, quote.isNotEmpty())
    val padding = maxOf(12f, 0.5f * cornerRadius(config, size))
    setPadding(context, R.id.widget_quote_body, padding, 0.7f * padding, padding, 0.8f * padding)

    val mark = R.id.widget_quote_mark
    val markSize = min(0.24f * size.height, 44f)
    show(mark, size.height >= 100f)
    setViewLayoutWidth(mark, markSize, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(mark, markSize, COMPLEX_UNIT_DIP)
    // The marks themselves start further inside of the picture.
    setViewLayoutMargin(mark, RemoteViews.MARGIN_START, -0.2f * markSize, COMPLEX_UNIT_DIP)
    setColorStateList(mark, "setImageTintList", colors.highlight)

    setTextViewText(R.id.widget_quote_text, quote.inFont(content.font))
    setColor(R.id.widget_quote_text, "setTextColor", colors.content)

    val author = content.author.trim()
    show(R.id.widget_quote_author, author.isNotEmpty())
    val authorSize = (0.085f * size.height).coerceIn(10f, 18f)
    setText(R.id.widget_quote_author, "– $author", authorSize, colors.contentVariant)
}

private fun String.inFont(font: QuoteFont): CharSequence = SpannableString(this).also {
    // RemoteViews can't change the font of a view, but it can send a text that brings its own.
    if (font.family != null) {
        it.setSpan(TypefaceSpan(font.family), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
    }
}
