package com.randomrestaurant.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import java.util.UUID

/** A restaurant being added (index null) or confirmed (index of the entry to replace). */
private data class AddressSearch(val categoryId: String, val name: String, val cuisine: String?, val index: Int?)

/** The restaurant at [index] in a category, being edited. */
private data class RestaurantEdit(val categoryId: String, val index: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    data: AppData,
    places: PlacesClient,
    backupName: String?,
    onChange: (AppData) -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onStopBackup: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val categories = data.categories
    // Which dialog is open: NEW to add a category, or a category id to edit or delete.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    var addressSearch by remember { mutableStateOf<AddressSearch?>(null) }
    var restaurantEdit by remember { mutableStateOf<RestaurantEdit?>(null) }
    // Categories whose restaurants are showing; all start collapsed.
    var expanded by remember { mutableStateOf(emptyList<String>()) }

    fun setCategories(updated: List<Category>) = onChange(data.copy(categories = updated))
    fun update(category: Category) = setCategories(categories.map { if (it.id == category.id) category else it })

    /** Adds a restaurant, or tells the person it's already there. True if added. */
    fun add(category: Category, restaurant: Restaurant): Boolean {
        val updated = addRestaurant(category.restaurants, restaurant)
        if (updated == null) {
            if (restaurant.name.isNotBlank()) toast(context, "${restaurant.name.trim()} is already on the list")
            return false
        }
        update(category.copy(restaurants = updated))
        return true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editingId = NEW },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add category") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            item(key = "picking") {
                PickingSettings(data, places.isConfigured, onChange)
                HorizontalDivider()
            }
            item(key = "lucky") {
                LuckySettings(data, onChange)
                HorizontalDivider()
            }
            item(key = "cuisines") {
                CuisineColorsSection(data, onChange)
                HorizontalDivider()
            }
            item(key = "backup") {
                BackupSettings(backupName, onCreateBackup, onRestoreBackup, onStopBackup)
                HorizontalDivider()
            }
            if (categories.isEmpty()) {
                item {
                    Text(
                        "No categories yet. Tap Add category to make one.",
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            categories.forEachIndexed { position, category ->
                item(key = "header:${category.id}") {
                    CategoryHeader(
                        category = category,
                        expanded = category.id in expanded,
                        onToggleExpanded = {
                            expanded = if (category.id in expanded) expanded - category.id else expanded + category.id
                        },
                        canMoveUp = position > 0,
                        canMoveDown = position < categories.lastIndex,
                        onMove = { offset -> setCategories(categories.move(position, offset)) },
                        onToggleHidden = { update(category.copy(hidden = !category.hidden)) },
                        onEdit = { editingId = category.id },
                        onDelete = { deletingId = category.id },
                        onAdd = { name, cuisine ->
                            val typedCuisine = cuisine.trim().takeIf { it.isNotEmpty() }
                            if (places.isConfigured) {
                                addressSearch = AddressSearch(category.id, name.trim(), typedCuisine, index = null)
                                true
                            } else {
                                add(category, Restaurant(name, cuisine = typedCuisine))
                            }
                        },
                    )
                }
                if (category.id !in expanded) {
                    item(key = "footer:${category.id}") { HorizontalDivider(modifier = Modifier.padding(top = 8.dp)) }
                    return@forEachIndexed
                }
                itemsIndexed(category.restaurants, key = { i, _ -> "${category.id}:$i" }) { i, restaurant ->
                    RestaurantRow(
                        restaurant = restaurant,
                        canConfirm = places.isConfigured,
                        onConfirm = { addressSearch = AddressSearch(category.id, restaurant.name, restaurant.cuisine, index = i) },
                        onEdit = { restaurantEdit = RestaurantEdit(category.id, i) },
                        onRemove = {
                            update(category.copy(restaurants = category.restaurants.filterIndexed { j, _ -> j != i }))
                        },
                    )
                }
                item(key = "footer:${category.id}") {
                    if (category.restaurants.isEmpty()) {
                        Text(
                            "No restaurants yet.",
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                }
            }
            // Room so the last rows aren't covered by the Add category button.
            item { Spacer(Modifier.height(88.dp)) }
        }
    }

    addressSearch?.let { search ->
        val category = categories.firstOrNull { it.id == search.categoryId }
        if (category == null) {
            addressSearch = null
        } else {
            AddressPickerDialog(
                places = places,
                name = search.name,
                area = category.searchArea,
                confirming = search.index != null,
                onPick = { found ->
                    // Keep a cuisine the person typed or already set; otherwise use Google's.
                    val picked = found.copy(cuisine = search.cuisine ?: found.cuisine)
                    val index = search.index
                    if (index == null) {
                        add(category, picked)
                    } else {
                        val others = category.restaurants.filterIndexed { j, _ -> j != index }
                        if (addRestaurant(others, picked) == null) {
                            toast(context, "${picked.name} is already on the list")
                        } else {
                            update(category.copy(restaurants = category.restaurants.mapIndexed { j, r -> if (j == index) picked else r }))
                        }
                    }
                    addressSearch = null
                },
                onDismiss = { addressSearch = null },
            )
        }
    }

    restaurantEdit?.let { edit ->
        val category = categories.firstOrNull { it.id == edit.categoryId }
        val restaurant = category?.restaurants?.getOrNull(edit.index)
        if (category == null || restaurant == null) {
            restaurantEdit = null
        } else {
            RestaurantDialog(
                restaurant = restaurant,
                cuisineSuggestions = cuisineGroups(categories.map { it.copy(hidden = false) }).map { it.name },
                onDismiss = { restaurantEdit = null },
                onSave = { updated ->
                    val others = category.restaurants.filterIndexed { j, _ -> j != edit.index }
                    if (addRestaurant(others, updated) == null) {
                        toast(context, "${updated.name.trim()} is already on the list")
                    } else {
                        update(
                            category.copy(
                                restaurants = category.restaurants.mapIndexed { j, r ->
                                    if (j == edit.index) updated.copy(name = updated.name.trim()) else r
                                }
                            )
                        )
                        restaurantEdit = null
                    }
                },
            )
        }
    }

    editingId?.let { id ->
        val existing = categories.firstOrNull { it.id == id }
        CategoryDialog(
            categories = categories,
            existing = existing,
            onDismiss = { editingId = null },
            onSave = { name, area, buttonColor, textColor ->
                if (existing == null) {
                    setCategories(
                        categories + Category(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            searchArea = area,
                            restaurants = emptyList(),
                            buttonColor = buttonColor,
                            textColor = textColor,
                        )
                    )
                } else {
                    update(existing.copy(name = name, searchArea = area, buttonColor = buttonColor, textColor = textColor))
                }
                editingId = null
            },
        )
    }

    deletingId?.let { id ->
        val category = categories.firstOrNull { it.id == id }
        if (category == null) {
            deletingId = null
        } else {
            AlertDialog(
                onDismissRequest = { deletingId = null },
                title = { Text("Delete ${category.name}?") },
                text = {
                    Text(
                        "This removes the category and its ${category.restaurants.size} restaurants. " +
                            "To keep them but take the button away, hide it instead."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        setCategories(categories.filter { it.id != id })
                        deletingId = null
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { deletingId = null }) { Text("Cancel") }
                },
            )
        }
    }
}

private const val NEW = "new"

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun PickingSettings(data: AppData, placesConfigured: Boolean, onChange: (AppData) -> Unit) {
    var minutesText by rememberSaveable { mutableStateOf(data.openWithinMinutes.toString()) }
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        SectionTitle("Picking")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Only pick places that are open")
                Text(
                    if (placesConfigured) "Uses opening hours from Google"
                    else "Needs a Google Places API key in the app build",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = placesConfigured && data.onlyPickOpen,
                enabled = placesConfigured,
                onCheckedChange = { onChange(data.copy(onlyPickOpen = it)) },
            )
        }
        if (placesConfigured && data.onlyPickOpen) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = minutesText,
                onValueChange = { text ->
                    val digits = text.filter(Char::isDigit).take(4)
                    minutesText = digits
                    digits.toIntOrNull()?.takeIf { it <= 24 * 60 }?.let { onChange(data.copy(openWithinMinutes = it)) }
                },
                label = { Text("Or opening within (minutes)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )
        }
    }
}

@Composable
private fun BackupSettings(
    backupName: String?,
    onCreateBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onStopBackup: () -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        SectionTitle("Backup file")
        Text(
            if (backupName != null) {
                "Every change is also saved to $backupName. After reinstalling the app, " +
                    "tap Restore and pick that file."
            } else {
                "Android deletes an app's data when it's uninstalled. Save a backup file " +
                    "(for example in Documents or Google Drive) to keep your categories and " +
                    "restaurants through a reinstall. Updates never remove your data."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onCreateBackup) {
                Text(if (backupName == null) "Save to a file" else "Change file")
            }
            OutlinedButton(onClick = onRestoreBackup) { Text("Restore") }
        }
        if (backupName != null) {
            TextButton(onClick = onStopBackup, modifier = Modifier.padding(start = 12.dp)) {
                Text("Stop saving to the file")
            }
        }
    }
}

@Composable
private fun RestaurantRow(
    restaurant: Restaurant,
    canConfirm: Boolean,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onEdit)
            .padding(start = 24.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(restaurant.name)
            Text(
                restaurant.cuisine?.takeIf { it.isNotBlank() } ?: "No cuisine · tap to set",
                style = MaterialTheme.typography.bodySmall,
                color = if (restaurant.cuisine.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary,
            )
            if (restaurant.address != null) {
                Text(
                    restaurant.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (canConfirm && restaurant.placeId == null) {
            IconButton(onClick = onConfirm) {
                Icon(Icons.Filled.Place, contentDescription = "Confirm address of ${restaurant.name}")
            }
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Delete, contentDescription = "Remove ${restaurant.name}")
        }
    }
}

@Composable
private fun CategoryHeader(
    category: Category,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (Int) -> Unit,
    onToggleHidden: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAdd: (name: String, cuisine: String) -> Boolean,
) {
    var newName by rememberSaveable(category.id) { mutableStateOf("") }
    var newCuisine by rememberSaveable(category.id) { mutableStateOf("") }
    val submit: () -> Unit = {
        if (newName.isNotBlank() && onAdd(newName, newCuisine)) {
            newName = ""
            newCuisine = ""
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 4.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onToggleExpanded)
                .padding(vertical = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    category.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (category.hidden) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse ${category.name}" else "Expand ${category.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                buildString {
                    append(category.searchArea.ifBlank { "No search area" })
                    if (category.hidden) append(" · Hidden")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { onMove(-1) }, enabled = canMoveUp) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move ${category.name} up")
        }
        IconButton(onClick = { onMove(1) }, enabled = canMoveDown) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move ${category.name} down")
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit ${category.name}")
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete ${category.name}")
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Show on main screen", modifier = Modifier.weight(1f))
        Switch(checked = !category.hidden, onCheckedChange = { onToggleHidden() })
    }
    if (!expanded) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Add a restaurant") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = newCuisine,
                onValueChange = { newCuisine = it },
                label = { Text("Cuisine (optional)") },
                placeholder = { Text("e.g. Mexican") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        IconButton(onClick = { submit() }, enabled = newName.isNotBlank()) {
            Icon(Icons.Filled.Add, contentDescription = "Add to ${category.name}")
        }
    }
}

/**
 * Searches Google for [name] in [area] and lists the matches with their addresses,
 * so the person can tap the right one.
 */
@Composable
private fun AddressPickerDialog(
    places: PlacesClient,
    name: String,
    area: String,
    confirming: Boolean,
    onPick: (Restaurant) -> Unit,
    onDismiss: () -> Unit,
) {
    var results by remember { mutableStateOf<List<PlaceDetails>?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(name, area) {
        try {
            results = places.search(searchQuery(name, area), max = 10).filter { it.placeId != null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (confirming) "Which $name?" else "Add $name") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                val found = results
                when {
                    failed -> Text("Couldn't search Google. Check your connection.")
                    found == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Searching${if (area.isNotBlank()) " near $area" else ""}…")
                    }
                    found.isEmpty() -> Text("Google didn't find any matches${if (area.isNotBlank()) " near $area" else ""}.")
                    else -> {
                        Text(
                            "Tap the right one:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        found.forEach { place ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPick(
                                            Restaurant(
                                                name = place.name.ifBlank { name },
                                                address = place.address,
                                                placeId = place.placeId,
                                                cuisine = cuisineFromGoogleType(place.primaryType),
                                            )
                                        )
                                    }
                                    .padding(vertical = 10.dp),
                            ) {
                                Text(place.name.ifBlank { name }, style = MaterialTheme.typography.bodyLarge)
                                listOfNotNull(cuisineFromGoogleType(place.primaryType), place.address)
                                    .joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!confirming) {
                TextButton(onClick = { onPick(Restaurant(name)) }) { Text("Add without address") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** Colors for each Cuisine tab button, in one section that starts collapsed. */
@Composable
private fun CuisineColorsSection(data: AppData, onChange: (AppData) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    // Every cuisine in any category, hidden ones included, so colors can be set ahead of time.
    val cuisines = cuisineGroups(data.categories.map { it.copy(hidden = false) }).map { it.name }

    Column(modifier = Modifier.padding(bottom = if (isOpen) 12.dp else 0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isOpen = !isOpen }
                .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Cuisine buttons",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (isOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (isOpen) "Collapse cuisine buttons" else "Expand cuisine buttons",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isOpen) {
            if (cuisines.isEmpty()) {
                Text(
                    "No cuisines yet. Tap a restaurant in a category to set its cuisine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            } else {
                Text(
                    "Tap a cuisine to change its colors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
            cuisines.forEach { cuisine ->
                val style = data.cuisineColors[cuisineKey(cuisine)]
                Button(
                    onClick = { editing = cuisine },
                    colors = buttonColors(style?.buttonColor, style?.textColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                ) { Text(cuisine) }
            }
        }
    }

    editing?.let { cuisine ->
        val key = cuisineKey(cuisine)
        val current = data.cuisineColors[key] ?: ButtonStyle()
        var buttonColor by remember(key) { mutableStateOf(current.buttonColor) }
        var textColor by remember(key) { mutableStateOf(current.textColor) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("$cuisine button") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ColorPicker("Button color", buttonColor) { buttonColor = it }
                    Spacer(Modifier.height(12.dp))
                    ColorPicker("Text color", textColor) { textColor = it }
                    Spacer(Modifier.height(16.dp))
                    Text("Preview", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {},
                        colors = buttonColors(buttonColor, textColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(cuisine) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val style = ButtonStyle(buttonColor, textColor)
                    onChange(
                        data.copy(
                            cuisineColors = if (style == ButtonStyle()) data.cuisineColors - key
                            else data.cuisineColors + (key to style)
                        )
                    )
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("Cancel") }
            },
        )
    }
}

/** Colors for the "I'm Feeling Lucky" button. Its name can't be changed. */
@Composable
private fun LuckySettings(data: AppData, onChange: (AppData) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        SectionTitle("I'm Feeling Lucky button")
        Button(
            onClick = { expanded = !expanded },
            colors = buttonColors(data.luckyButtonColor, data.luckyTextColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) { Text("I'm Feeling Lucky") }
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.padding(start = 12.dp)) {
            Text(if (expanded) "Done changing colors" else "Change colors")
        }
        if (expanded) {
            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                ColorPicker("Button color", data.luckyButtonColor) { onChange(data.copy(luckyButtonColor = it)) }
                Spacer(Modifier.height(12.dp))
                ColorPicker("Text color", data.luckyTextColor) { onChange(data.copy(luckyTextColor = it)) }
            }
        }
    }
}

/** Renames a restaurant or sets its cuisine. */
@Composable
private fun RestaurantDialog(
    restaurant: Restaurant,
    cuisineSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (Restaurant) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(restaurant.name) }
    var cuisine by rememberSaveable { mutableStateOf(restaurant.cuisine.orEmpty()) }
    val suggestions = cuisineSuggestions.filter {
        !it.equals(cuisine.trim(), ignoreCase = true) &&
            (cuisine.isBlank() || it.contains(cuisine.trim(), ignoreCase = true))
    }.take(8)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit restaurant") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = cuisine,
                    onValueChange = { cuisine = it },
                    label = { Text("Cuisine") },
                    placeholder = { Text("e.g. Mexican") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Cuisines you've used:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    suggestions.forEach { suggestion ->
                        TextButton(onClick = { cuisine = suggestion }) { Text(suggestion) }
                    }
                }
                restaurant.address?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(restaurant.copy(name = name, cuisine = cuisine.trim().takeIf { it.isNotEmpty() })) },
                enabled = name.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** Adds a category ([existing] null) or edits its name, search area and button colors. */
@Composable
private fun CategoryDialog(
    categories: List<Category>,
    existing: Category?,
    onDismiss: () -> Unit,
    onSave: (name: String, area: String, buttonColor: Int?, textColor: Int?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var area by rememberSaveable { mutableStateOf(existing?.searchArea ?: "") }
    var buttonColor by rememberSaveable { mutableStateOf(existing?.buttonColor) }
    var textColor by rememberSaveable { mutableStateOf(existing?.textColor) }
    val nameTaken = name.isNotBlank() && !isCategoryNameAvailable(categories, name, existing?.id)
    val canSave = name.isNotBlank() && !nameTaken

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add category" else "Edit category") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    isError = nameTaken,
                    supportingText = {
                        if (nameTaken) Text("Another category already has this name")
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text("Area for Google searches") },
                    placeholder = { Text("e.g. Columbus, OH") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )

                Spacer(Modifier.height(16.dp))
                ColorPicker("Button color", buttonColor) { buttonColor = it }
                Spacer(Modifier.height(12.dp))
                ColorPicker("Text color", textColor) { textColor = it }

                Spacer(Modifier.height(16.dp))
                Text("Preview", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {},
                    colors = categoryButtonColors(
                        Category("", name, area, emptyList(), buttonColor = buttonColor, textColor = textColor)
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(name.ifBlank { "Category" }) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), area.trim(), buttonColor, textColor) },
                enabled = canSave,
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** A row of color swatches; "Default" (null) uses the app's theme color. */
@Composable
private fun ColorPicker(label: String, selected: Int?, onSelect: (Int?) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { onSelect(null) }, enabled = selected != null) {
            Text(if (selected == null) "Default" else "Use default")
        }
    }
    colorChoices.chunked(6).forEach { row ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 3.dp),
        ) {
            row.forEach { argb ->
                val isSelected = argb == selected
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.outline,
                            shape = CircleShape,
                        )
                        .clickable { onSelect(argb) }
                        .semantics { contentDescription = "Color ${"%08X".format(argb)}" + if (isSelected) ", selected" else "" },
                )
            }
        }
    }
}
