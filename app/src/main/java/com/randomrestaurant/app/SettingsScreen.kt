package com.randomrestaurant.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    categories: List<Category>,
    onChange: (List<Category>) -> Unit,
    onBack: () -> Unit,
) {
    // Which dialog is open: "new" to add a category, or a category id to edit or delete.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }

    fun update(category: Category) = onChange(categories.map { if (it.id == category.id) category else it })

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
            if (categories.isEmpty()) {
                item {
                    Text(
                        "No categories yet. Tap Add category to make one.",
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            categories.forEach { category ->
                item(key = "header:${category.id}") {
                    CategoryHeader(
                        category = category,
                        onToggleHidden = { update(category.copy(hidden = !category.hidden)) },
                        onEdit = { editingId = category.id },
                        onDelete = { deletingId = category.id },
                        onAdd = { name ->
                            val updated = addRestaurant(category.restaurants, name)
                            if (updated != null) update(category.copy(restaurants = updated))
                            updated != null
                        },
                    )
                }
                items(category.restaurants, key = { "${category.id}:$it" }) { restaurant ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(restaurant, modifier = Modifier.weight(1f))
                        IconButton(onClick = { update(category.copy(restaurants = category.restaurants - restaurant)) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove $restaurant")
                        }
                    }
                }
                item(key = "footer:${category.id}") {
                    val defaults = defaultCategories.firstOrNull { it.id == category.id }
                    if (category.restaurants.isEmpty()) {
                        Text(
                            "No restaurants yet.",
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (defaults != null && defaults.restaurants != category.restaurants) {
                        TextButton(
                            onClick = { update(category.copy(restaurants = defaults.restaurants)) },
                            modifier = Modifier.padding(start = 12.dp),
                        ) { Text("Reset to the original restaurants") }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                }
            }
            // Room so the last rows aren't covered by the Add category button.
            item { Spacer(Modifier.height(88.dp)) }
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
                    onChange(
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
                    update(
                        existing.copy(
                            name = name,
                            searchArea = area,
                            buttonColor = buttonColor,
                            textColor = textColor,
                        )
                    )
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
                        onChange(categories.filter { it.id != id })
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
private fun CategoryHeader(
    category: Category,
    onToggleHidden: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAdd: (String) -> Boolean,
) {
    val context = LocalContext.current
    var newName by rememberSaveable(category.id) { mutableStateOf("") }
    val submit: () -> Unit = {
        if (onAdd(newName)) {
            newName = ""
        } else if (newName.isNotBlank()) {
            Toast.makeText(context, "${newName.trim()} is already on the list", Toast.LENGTH_SHORT).show()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 8.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                category.name,
                style = MaterialTheme.typography.titleLarge,
                color = if (category.hidden) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary,
            )
            Text(
                buildString {
                    append(category.searchArea.ifBlank { "No search area" })
                    if (category.hidden) append(" · Hidden")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text("Add a restaurant") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { submit() }, enabled = newName.isNotBlank()) {
            Icon(Icons.Filled.Add, contentDescription = "Add to ${category.name}")
        }
    }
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
    colorChoices.chunked(7).forEach { row ->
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
