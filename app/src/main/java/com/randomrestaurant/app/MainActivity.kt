package com.randomrestaurant.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = RestaurantStore(applicationContext)
        val places = PlacesClient(BuildConfig.PLACES_API_KEY)
        setContent {
            RandomRestaurantTheme {
                RandomRestaurantApp(store, places)
            }
        }
    }
}

@Composable
fun RandomRestaurantTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF90CAF9))
    } else {
        lightColorScheme(primary = Color(0xFF1976D2))
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun RandomRestaurantApp(store: RestaurantStore, places: PlacesClient) {
    // Each location's current restaurant list, as edited in settings.
    val lists = remember {
        mutableStateMapOf<String, List<String>>().apply {
            locations.forEach { put(it.name, store.load(it)) }
        }
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(
            lists = lists,
            onChange = { location, newList ->
                lists[location.name] = newList
                store.save(location, newList)
            },
            onReset = { location ->
                store.reset(location)
                lists[location.name] = location.restaurants
            },
            onBack = { showSettings = false },
        )
    } else {
        PickerScreen(
            lists = lists,
            places = places,
            onOpenSettings = { showSettings = true },
        )
    }
}

fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
    }
}
