package com.example.widgets_app.widget

import android.content.Context
import android.net.Uri
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.ByteMatrix
import com.google.zxing.qrcode.encoder.Encoder
import kotlin.math.min

enum class QrType { LINK, UPI, WIFI }

/** Such as name@bank. */
private val UPI_ID = Regex("[A-Za-z0-9._-]{2,}@[A-Za-z][A-Za-z0-9.]+")

/** The text that a scanner reads, or null as long as something is missing or can't be right. */
internal val WidgetContent.Qr.code: String?
    get() = when (type) {
        QrType.LINK -> text.trim().ifEmpty { null }
        // Without an amount: whoever pays types it in.
        QrType.UPI -> upiId.trim().takeIf(UPI_ID::matches)?.let { id ->
            val name = upiName.trim()
            "upi://pay?pa=$id" + (if (name.isEmpty()) "" else "&pn=${Uri.encode(name)}") + "&cu=INR"
        }
        // Spaces can be part of both.
        QrType.WIFI -> network.ifEmpty { null }?.let {
            if (password.isEmpty()) "WIFI:T:nopass;S:${escapeWifi(it)};;"
            else "WIFI:T:WPA;S:${escapeWifi(it)};P:${escapeWifi(password)};;"
        }
    }

private fun escapeWifi(text: String) = text.replace(Regex("""[\\;,:"]""")) { "\\" + it.value }

internal fun encodeQr(text: String): ByteMatrix {
    // Not every scanner understands the mark for UTF-8, so it is only added if it is needed.
    val hints = if (text.all { it.code < 0x80 }) emptyMap()
    else mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
    return Encoder.encode(text, ErrorCorrectionLevel.M, hints).matrix
}

/** The code, always dark on light because not every scanner can read the opposite. */
internal fun RemoteViews.bindQr(
    context: Context,
    content: WidgetContent.Qr,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val code = content.code
    bindMessage(
        context,
        R.drawable.ic_qr,
        if (code == null) R.string.qr_choose else null,
        size.width,
        size.height,
        colors,
    )
    show(R.id.widget_qr_body, code != null)
    if (code == null) return

    val label = content.label.trim()
    val padding = maxOf(8f, 0.3f * cornerRadius(config, size))
    val width = size.width - 2 * padding
    val height = size.height - 2 * padding
    // Next to the code in a wide widget, and otherwise below it.
    val isBeside = label.isNotEmpty() && width - height >= 80f
    val labelSize = (0.1f * min(size.width, size.height)).coerceIn(11f, 20f)
    val isBelow = label.isNotEmpty() && !isBeside && height >= 100f
    val side = min(width, height - if (isBelow) 1.6f * labelSize else 0f)

    val light = config.palette.colors(ColorMode.LIGHT)
    val plate = R.id.widget_qr_plate
    for (id in listOf(plate, R.id.widget_qr_code)) {
        setViewLayoutWidth(id, side, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, side, COMPLEX_UNIT_DIP)
    }
    setViewOutlinePreferredRadius(plate, 0.08f * side, COMPLEX_UNIT_DIP)
    setColorStateList(plate, "setImageTintList", light.container)

    setImageViewBitmap(R.id.widget_qr_code, Masks.qr(code))
    setColorStateList(R.id.widget_qr_code, "setImageTintList", light.content)
    setContentDescription(
        R.id.widget_qr_code, label.ifEmpty { context.getString(R.string.widget_qr) },
    )

    show(R.id.widget_qr_label, isBelow)
    setText(R.id.widget_qr_label, label, labelSize, colors.content)
    setInt(R.id.widget_qr_label, "setMaxWidth", px(context, width))
    show(R.id.widget_qr_label_end, isBeside)
    setText(R.id.widget_qr_label_end, label, labelSize, colors.content)
    setInt(R.id.widget_qr_label_end, "setMaxWidth", px(context, width - side - padding))
}
