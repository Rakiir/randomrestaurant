package com.randomrestaurant.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import java.io.File

/**
 * Saves the app's data in two places:
 *
 * - A file inside the app's storage. App updates keep it, and Android's own backup
 *   restores it on a new install when the phone's Google backup is turned on.
 * - Optionally, a backup file the person picks (for example in Documents or Google Drive).
 *   Android removes everything an app owns when it's uninstalled, so this file is what
 *   survives a reinstall: after reinstalling, the person picks it again to restore.
 */
class AppStore(private val context: Context) {
    private val file = File(context.filesDir, "random-restaurant.json")
    private val prefs = context.getSharedPreferences("restaurants", Context.MODE_PRIVATE)

    /** True when there's no saved data yet, so the app can offer to restore a backup file. */
    val isFreshInstall: Boolean
        get() = !file.exists() && !prefs.contains(OLD_CATEGORIES_KEY) &&
            defaultCategories.none { prefs.contains("list:${it.name}") }

    var backupUri: Uri?
        get() = prefs.getString(BACKUP_URI_KEY, null)?.let(Uri::parse)
        private set(value) {
            prefs.edit().putString(BACKUP_URI_KEY, value?.toString()).apply()
        }

    fun load(): AppData {
        if (file.exists()) {
            runCatching { decodeAppData(file.readText()) }.onSuccess { return it }
        }
        return loadFromOlderVersion()
    }

    /** Saves [data] in the app's storage and, if one is set, the backup file. Call off the main thread. */
    fun save(data: AppData) {
        val json = encodeAppData(data)
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(json)
        temp.renameTo(file)
        backupUri?.let { uri ->
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
            }.onFailure { lastBackupError = it }.onSuccess { lastBackupError = null }
        }
    }

    var lastBackupError: Throwable? = null
        private set

    /** Starts saving to [uri] (from a "create file" picker) and writes [data] there now. */
    fun useBackupFile(uri: Uri, data: AppData) {
        keepAccess(uri)
        backupUri = uri
        save(data)
    }

    /** Reads a backup file the person picked, and keeps saving to it from now on. */
    fun restoreFrom(uri: Uri): AppData {
        val json = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            ?: throw IllegalStateException("Couldn't open the file")
        val data = decodeAppData(json)
        if (keepAccess(uri)) backupUri = uri
        save(data)
        return data
    }

    fun stopBackup() {
        backupUri?.let { uri ->
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        backupUri = null
    }

    /** Keeps read and write access to [uri] across restarts. False if we can't write to it. */
    private fun keepAccess(uri: Uri): Boolean = runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    }.isSuccess

    /** Earlier versions kept categories, or only restaurant lists, in shared preferences. */
    private fun loadFromOlderVersion(): AppData {
        prefs.getString(OLD_CATEGORIES_KEY, null)?.let { saved ->
            runCatching { decodeAppData(saved) }.onSuccess { return it }
        }
        return AppData(
            categories = defaultCategories.map { category ->
                val oldList = prefs.getString("list:${category.name}", null)
                    ?.let { runCatching { JSONArray(it) }.getOrNull() }
                    ?.let { array -> List(array.length()) { Restaurant(array.getString(it)) } }
                if (oldList != null) category.copy(restaurants = oldList) else category
            }
        )
    }

    private companion object {
        const val OLD_CATEGORIES_KEY = "categories"
        const val BACKUP_URI_KEY = "backupUri"
    }
}

/** A readable name for a picked file, e.g. "random-restaurant.json". */
fun displayName(context: Context, uri: Uri): String = runCatching {
    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull() ?: uri.lastPathSegment ?: "backup file"
