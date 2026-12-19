package com.randomrestaurant.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = AppStore(applicationContext)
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
fun RandomRestaurantApp(store: AppStore, places: PlacesClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveLock = remember { Mutex() }
    var data by remember { mutableStateOf(store.load()) }
    var backupUri by remember { mutableStateOf(store.backupUri) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var offerRestore by rememberSaveable { mutableStateOf(store.isFreshInstall) }

    fun change(updated: AppData) {
        data = updated
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                saveLock.withLock {
                    store.save(updated)
                    store.lastBackupError
                }
            }
            if (error != null) toast(context, "Couldn't write the backup file. Check it in settings.")
        }
    }

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                saveLock.withLock { runCatching { store.useBackupFile(uri, data) }.isSuccess && store.lastBackupError == null }
            }
            backupUri = store.backupUri
            toast(context, if (ok) "Saving to ${displayName(context, uri)}" else "Couldn't write to that file")
        }
    }
    val restoreBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) scope.launch {
            val restored = withContext(Dispatchers.IO) {
                saveLock.withLock { runCatching { store.restoreFrom(uri) } }
            }
            restored
                .onSuccess {
                    data = it
                    backupUri = store.backupUri
                    offerRestore = false
                    toast(context, "Restored from ${displayName(context, uri)}")
                }
                .onFailure { toast(context, "That file couldn't be read as a Random Restaurant backup") }
        }
    }

    if (offerRestore) {
        AlertDialog(
            onDismissRequest = {
                offerRestore = false
                change(data)
            },
            title = { Text("Restore your restaurants?") },
            text = {
                Text(
                    "If you saved a backup file before (for example before reinstalling), " +
                        "pick it to bring back your categories, restaurants and settings."
                )
            },
            confirmButton = {
                TextButton(onClick = { restoreBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) {
                    Text("Restore from file")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    offerRestore = false
                    change(data) // Saves the starting data so this isn't asked again.
                }) { Text("Start fresh") }
            },
        )
    }

    if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(
            data = data,
            places = places,
            backupName = backupUri?.let { displayName(context, it) },
            onChange = ::change,
            onCreateBackup = { createBackup.launch("random-restaurant.json") },
            onRestoreBackup = { restoreBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
            onStopBackup = {
                store.stopBackup()
                backupUri = null
            },
            onBack = { showSettings = false },
        )
    } else {
        PickerScreen(
            data = data,
            places = places,
            onOpenSettings = { showSettings = true },
        )
    }
}

fun toast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        toast(context, "No app can open this link")
    }
}
