package com.example.widgets_app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.WidgetContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Chooses a phone number in the contacts app. That app lets us read the chosen number only, so
 * this needs no permission for the contacts.
 */
@Composable
fun ContactPicker(selected: WidgetContent.Contact, onSelect: (WidgetContent.Contact) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnSelect by rememberUpdatedState(onSelect)
    var hasFailed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode != Activity.RESULT_OK || uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val contact = withContext(Dispatchers.IO) { readContact(context, uri) }
            hasFailed = contact == null
            if (contact != null) currentOnSelect(contact)
        }
    }
    Button(
        onClick = {
            try {
                picker.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI))
            } catch (_: ActivityNotFoundException) {
                hasFailed = true
            }
        },
        modifier = Modifier.padding(start = 16.dp, top = 16.dp),
    ) {
        val isEmpty = selected.number.isBlank()
        Text(stringResource(if (isEmpty) R.string.contact_choose else R.string.contact_change))
    }
    Text(
        text = stringResource(if (hasFailed) R.string.contact_failed else R.string.contact_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

private fun readContact(context: Context, uri: Uri): WidgetContent.Contact? = try {
    context.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)
        ?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val number = cursor.getString(1).orEmpty()
            WidgetContent.Contact(cursor.getString(0).orEmpty(), number).takeIf { number.isNotBlank() }
        }
} catch (_: RuntimeException) {
    // Such as a SecurityException, if the contacts app doesn't let us read its answer.
    null
}
