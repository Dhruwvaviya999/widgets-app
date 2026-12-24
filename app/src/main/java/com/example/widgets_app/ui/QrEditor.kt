package com.example.widgets_app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.QrType
import com.example.widgets_app.widget.WidgetContent
import com.example.widgets_app.widget.WidgetContent.Qr.Companion.MAX_LENGTH
import com.example.widgets_app.widget.code

@Composable
fun QrEditor(content: WidgetContent.Qr, onChange: (WidgetContent.Qr) -> Unit) {
    SectionTitle(stringResource(R.string.section_qr))
    Choices(QrType.entries, content.type, { it.label }) { onChange(content.copy(type = it)) }
    when (content.type) {
        QrType.LINK -> NameField(
            content.text,
            R.string.qr_text,
            { onChange(content.copy(text = it.takeBytes(MAX_LENGTH))) },
            maxLength = MAX_LENGTH,
            isSingleLine = false,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        QrType.UPI -> {
            NameField(
                content.upiId,
                R.string.qr_upi_id,
                { onChange(content.copy(upiId = it)) },
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Email),
                maxLength = MAX_LENGTH,
            )
            NameField(content.upiName, R.string.qr_upi_name, { onChange(content.copy(upiName = it)) })
        }
        QrType.WIFI -> {
            NameField(
                content.network,
                R.string.qr_network,
                { onChange(content.copy(network = it)) },
                keyboard = KeyboardOptions(autoCorrectEnabled = false),
            )
            // Readable while typing, because the code gives it away anyway. This type of keyboard
            // doesn't learn the word.
            NameField(
                content.password,
                R.string.qr_password,
                { onChange(content.copy(password = it)) },
                maxLength = 63,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
        }
    }
    val hint = when (content.type) {
        QrType.LINK -> null
        QrType.UPI ->
            if (content.upiId.isNotBlank() && content.code == null) R.string.qr_upi_invalid
            else R.string.qr_upi_hint
        QrType.WIFI -> R.string.qr_wifi_hint
    }
    if (hint != null) {
        Text(
            text = stringResource(hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    NameField(content.label, R.string.qr_label, { onChange(content.copy(label = it)) })
}

/** Letters of many languages take up more than one byte, and too many make the code too fine to scan. */
internal fun String.takeBytes(max: Int): String {
    var bytes = 0
    var end = 0
    while (end < length) {
        val letter = codePointAt(end)
        bytes += String(Character.toChars(letter)).toByteArray().size
        if (bytes > max) break
        end += Character.charCount(letter)
    }
    return take(end)
}

private val QrType.label
    get() = when (this) {
        QrType.LINK -> R.string.qr_type_link
        QrType.UPI -> R.string.qr_type_upi
        QrType.WIFI -> R.string.qr_type_wifi
    }
