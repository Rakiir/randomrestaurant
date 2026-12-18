package com.randomrestaurant.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What we know about the picked restaurant's hours. */
sealed interface HoursState {
    data object NotConfigured : HoursState
    data object Loading : HoursState
    data class Loaded(val details: PlaceDetails) : HoursState
    data object NotFound : HoursState
    data object Failed : HoursState
}

@Composable
fun PickerScreen(
    data: AppData,
    places: PlacesClient,
    onOpenSettings: () -> Unit,
) {
    val categories = data.categories
    val filterOpen = places.isConfigured && data.onlyPickOpen
    val scope = rememberCoroutineScope()

    var pickedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedName by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    // Shown instead of a pick, e.g. when nothing is open, or under it as a warning.
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var checkingCategoryId by remember { mutableStateOf<String?>(null) }
    // Remembers the last pick per category so the same place never comes up twice in a row.
    val lastPicks = remember { mutableStateMapOf<String, Int>() }
    val lookups = remember { mutableStateMapOf<String, HoursState>() }

    val location = categories.firstOrNull { it.id == pickedCategoryId }
    val restaurant = location?.restaurants?.firstOrNull { it.name == pickedName && it.placeId == pickedPlaceId }
        ?: pickedName?.takeIf { location != null }?.let { Restaurant(it, placeId = pickedPlaceId) }
    val lookupKey = if (restaurant != null && location != null) {
        restaurant.placeId ?: searchQuery(restaurant.name, location.searchArea)
    } else null

    LaunchedEffect(lookupKey) {
        if (restaurant == null || location == null || lookupKey == null) return@LaunchedEffect
        if (!places.isConfigured) {
            lookups[lookupKey] = HoursState.NotConfigured
            return@LaunchedEffect
        }
        val cached = lookups[lookupKey]
        if (cached is HoursState.Loaded || cached is HoursState.NotFound) return@LaunchedEffect
        lookups[lookupKey] = HoursState.Loading
        lookups[lookupKey] = try {
            places.lookUp(restaurant, location.searchArea)
                ?.let { HoursState.Loaded(it) } ?: HoursState.NotFound
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HoursState.Failed
        }
    }
    val hours = lookupKey?.let { lookups[it] }
    val address = (hours as? HoursState.Loaded)?.details?.address ?: restaurant?.address

    fun select(category: Category, index: Int) {
        val r = category.restaurants[index]
        lastPicks[category.id] = index
        pickedCategoryId = category.id
        pickedName = r.name
        pickedPlaceId = r.placeId
    }

    fun pick(category: Category) {
        val list = category.restaurants
        notice = null
        if (!filterOpen) {
            select(category, pickIndex(list.size, lastPicks[category.id]))
            return
        }
        scope.launch {
            checkingCategoryId = category.id
            try {
                // Try restaurants in random order until one is open (or opens soon).
                // Places Google has no hours for count as open, since we can't tell.
                val chosen = pickOrder(list.size, lastPicks[category.id]).firstOrNull { i ->
                    val details = places.lookUp(list[i], category.searchArea)
                    val periods = details?.periods
                    periods == null ||
                        isOpenWithin(periods, nowMinuteOfWeek(details.utcOffsetMinutes), data.openWithinMinutes)
                }
                if (chosen != null) {
                    select(category, chosen)
                } else {
                    pickedCategoryId = null
                    pickedName = null
                    pickedPlaceId = null
                    notice = "Nothing in ${category.name} is open now or opening in the next " +
                        "${data.openWithinMinutes} minutes."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                select(category, pickIndex(list.size, lastPicks[category.id]))
                notice = "Couldn't check opening hours, so this place might be closed."
            } finally {
                checkingCategoryId = null
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            MaterialTheme.colorScheme.background,
                        )
                    )
                )
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val title = when {
                        checkingCategoryId != null -> "Checking who's open…"
                        restaurant != null -> restaurant.name
                        notice != null -> "Nothing open"
                        else -> "Random Restaurants"
                    }
                    AnimatedContent(
                        targetState = title,
                        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith fadeOut() },
                        label = "result",
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            checkingCategoryId != null -> "Looking up opening hours on Google"
                            location == null -> notice ?: "Can't decide? Pick a category below."
                            address != null -> address
                            else -> "in ${location.name}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (checkingCategoryId != null) {
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }

                    AnimatedVisibility(visible = checkingCategoryId == null && restaurant != null && location != null) {
                        if (restaurant != null && location != null) {
                            PickedDetails(restaurant, location, hours, notice, data.openWithinMinutes)
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            val visible = categories.filter { !it.hidden }
            if (visible.isEmpty()) {
                Note(
                    if (categories.isEmpty()) "No categories yet. Tap settings to add one."
                    else "All categories are hidden. Tap settings to show one."
                )
            }
            visible.forEachIndexed { i, category ->
                val list = category.restaurants
                Button(
                    onClick = { pick(category) },
                    enabled = list.isNotEmpty() && checkingCategoryId == null,
                    colors = categoryButtonColors(category),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height(56.dp),
                ) {
                    Icon(
                        painter = painterResource(categoryIcon(i)),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (list.isEmpty()) "${category.name} (no restaurants)" else category.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (filterOpen && visible.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Note("Only picking places open now or within ${data.openWithinMinutes} minutes")
            }
        }
    }
}

/** The category's chosen button and text colors, or the theme's where none is set. */
@Composable
fun categoryButtonColors(category: Category): ButtonColors {
    val defaults = ButtonDefaults.buttonColors()
    return ButtonDefaults.buttonColors(
        containerColor = category.buttonColor?.let { Color(it) } ?: defaults.containerColor,
        contentColor = category.textColor?.let { Color(it) } ?: defaults.contentColor,
    )
}

@Composable
private fun PickedDetails(
    restaurant: Restaurant,
    location: Category,
    hours: HoursState?,
    notice: String?,
    openWithinMinutes: Int,
) {
    val context = LocalContext.current
    val details = (hours as? HoursState.Loaded)?.details
    val placeId = restaurant.placeId ?: details?.placeId
    val where = restaurant.address ?: location.searchArea

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (notice != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                notice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onClick = {
                openUrl(context, directionsUrl(restaurant.name, where, placeId))
            }) {
                Icon(Icons.Filled.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Directions")
            }
            FilledTonalButton(onClick = {
                openUrl(context, menuUrl(restaurant.name, location.searchArea))
            }) {
                Icon(
                    painterResource(R.drawable.ic_restaurant),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Menu")
            }
        }

        Spacer(Modifier.height(20.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))
        Text("Hours", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        when (hours) {
            null, HoursState.Loading -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
            HoursState.NotConfigured -> Note("Add a Google Places API key to see hours here.")
            HoursState.NotFound -> Note("Google didn't find this restaurant.")
            HoursState.Failed -> Note("Couldn't load hours. Check your connection.")
            is HoursState.Loaded -> {
                val periods = hours.details.periods
                if (periods != null) {
                    val now = nowMinuteOfWeek(hours.details.utcOffsetMinutes)
                    val (label, color) = when {
                        isOpenWithin(periods, now, 0) -> "Open now" to MaterialTheme.colorScheme.primary
                        isOpenWithin(periods, now, openWithinMinutes) ->
                            "Opens within $openWithinMinutes minutes" to MaterialTheme.colorScheme.tertiary
                        else -> "Closed now" to MaterialTheme.colorScheme.error
                    }
                    Text(label, color = color, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                }
                val days = hours.details.weeklyHours
                if (days.isEmpty()) {
                    Note("Google doesn't list hours for this restaurant.")
                } else {
                    // Google lists Monday first; DayOfWeek.value is 1 for Monday.
                    val today = LocalDate.now().dayOfWeek.value - 1
                    days.forEachIndexed { i, line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (i == today) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
