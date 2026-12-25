@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.widgets_app.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.widgets_app.R
import com.example.widgets_app.widget.WidgetKind

private enum class Tab(
    @get:StringRes val label: Int,
    @get:StringRes val title: Int,
    @get:DrawableRes val icon: Int,
) {
    GALLERY(R.string.tab_gallery, R.string.gallery_title, R.drawable.ic_gallery),
    PLACED(R.string.tab_placed, R.string.placed_title, R.drawable.ic_home),
}

@Composable
fun MainScreen(
    placedWidgets: List<PlacedWidget>,
    onCreate: (WidgetKind) -> Unit,
    onEdit: (PlacedWidget) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.GALLERY) }
    // The title gets small while scrolling. Every tab has a position of its own.
    val scrollBehavior = key(tab) { TopAppBarDefaults.exitUntilCollapsedScrollBehavior() }
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumTopAppBar(
                title = { Text(stringResource(tab.title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = it == tab,
                        onClick = { tab = it },
                        icon = { Icon(painterResource(it.icon), contentDescription = null) },
                        label = { Text(stringResource(it.label)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (tab) {
            Tab.GALLERY -> GalleryScreen(onCreate, modifier)
            Tab.PLACED -> PlacedScreen(placedWidgets, onEdit, modifier) { tab = Tab.GALLERY }
        }
    }
}
