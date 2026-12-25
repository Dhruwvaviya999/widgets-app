package com.example.widgets_app.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.AirStore
import com.example.widgets_app.widget.City
import com.example.widgets_app.widget.CityMatch
import com.example.widgets_app.widget.MyLocation
import com.example.widgets_app.widget.WeatherApi
import com.example.widgets_app.widget.WeatherStore
import com.example.widgets_app.widget.WidgetKind
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Finds a city by name or uses the phone's location. The weather is loaded before the city is
 * selected, so that the preview can show it right away.
 */
@Composable
fun CityPicker(kind: WidgetKind, selected: City?, onSelect: (City) -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    // Other settings can change while the weather is loading.
    val currentOnSelect by rememberUpdatedState(onSelect)
    var query by rememberSaveable { mutableStateOf("") }
    var matches by remember { mutableStateOf(emptyList<CityMatch>()) }
    var message by remember { mutableStateOf<Int?>(null) }
    var selection by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(query) {
        matches = emptyList()
        val name = query.trim()
        if (name.length < 2) return@LaunchedEffect
        delay(400) // Wait until the typing stops.
        message = R.string.city_searching
        try {
            matches = withContext(Dispatchers.IO) { WeatherApi.searchCities(name) }
            message = if (matches.isEmpty()) R.string.city_not_found else null
        } catch (_: IOException) {
            message = R.string.city_search_failed
        }
    }

    /** Only the last choice counts if there are several in a row. */
    fun select(findCity: suspend () -> City?) {
        query = ""
        focusManager.clearFocus()
        selection?.cancel()
        selection = scope.launch {
            val city = findCity()
            if (city == null) {
                message = R.string.location_failed
                return@launch
            }
            message = R.string.city_loading
            message = if (loadWeather(context, kind, city)) null else R.string.city_weather_failed
            currentOnSelect(city)
        }
    }

    fun useMyLocation() = select {
        message = R.string.location_searching
        MyLocation.read(context)
    }

    val permission = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        if (isGranted) useMyLocation() else message = R.string.location_denied
    }

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                message = null
            },
            label = { Text(selected?.name ?: stringResource(R.string.city_choose)) },
            placeholder = { Text(stringResource(R.string.city_search)) },
            supportingText = { Text(stringResource(message ?: R.string.weather_credit)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
        matches.forEach { match ->
            ListItem(
                modifier = Modifier.clickable { select { match.city } },
                supportingContent = { Text(match.region) },
            ) { Text(match.city.name) }
        }
        val isFollowing = selected?.isMyLocation == true
        ListItem(
            modifier = Modifier.selectable(isFollowing, role = Role.RadioButton) {
                val state = context.checkSelfPermission(MyLocation.PERMISSION)
                if (state == PackageManager.PERMISSION_GRANTED) useMyLocation()
                else permission.launch(MyLocation.PERMISSION)
            },
            leadingContent = { Icon(painterResource(R.drawable.ic_my_location), contentDescription = null) },
            supportingContent = { Text(stringResource(R.string.location_use_hint)) },
            trailingContent = { RadioButton(selected = isFollowing, onClick = null) },
        ) { Text(stringResource(R.string.location_use)) }
    }
}

private suspend fun loadWeather(context: Context, kind: WidgetKind, city: City): Boolean =
    withContext(Dispatchers.IO) {
        try {
            if (kind == WidgetKind.AIR) AirStore(context).fetch(city)
            else WeatherStore(context).fetch(city)
            true
        } catch (_: IOException) {
            false
        }
    }
