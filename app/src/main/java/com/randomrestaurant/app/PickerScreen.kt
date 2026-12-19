package com.randomrestaurant.app

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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

private const val LUCKY = "lucky"

@Composable
fun PickerScreen(
    data: AppData,
    places: PlacesClient,
    onOpenSettings: () -> Unit,
) {
    val categories = data.categories
    val filterOpen = places.isConfigured && data.onlyPickOpen
    val scope = rememberCoroutineScope()

    var tab by rememberSaveable { mutableStateOf(0) }
    var pickedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedName by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    // Shown instead of a pick, e.g. when nothing is open, or under it as a warning.
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    // The last pick for each button, so the same place never comes up twice in a row.
    val lastPicks = remember { mutableStateMapOf<String, String>() }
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

    fun select(poolKey: String, entry: Entry) {
        lastPicks[poolKey] = entry.key
        pickedCategoryId = entry.category.id
        pickedName = entry.restaurant.name
        pickedPlaceId = entry.restaurant.placeId
    }

    /** Picks a random restaurant from [entries] for the button identified by [poolKey]. */
    fun pick(poolKey: String, label: String, entries: List<Entry>) {
        if (entries.isEmpty()) return
        notice = null
        val last = entries.indexOfFirst { it.key == lastPicks[poolKey] }.takeIf { it >= 0 }
        if (!filterOpen) {
            select(poolKey, entries[pickIndex(entries.size, last)])
            return
        }
        scope.launch {
            checking = true
            try {
                // Try restaurants in random order until one is open (or opens soon).
                // Places Google has no hours for count as open, since we can't tell.
                val chosen = pickOrder(entries.size, last).firstOrNull { i ->
                    val entry = entries[i]
                    val details = places.lookUp(entry.restaurant, entry.category.searchArea)
                    val periods = details?.periods
                    periods == null ||
                        isOpenWithin(periods, nowMinuteOfWeek(details.utcOffsetMinutes), data.openWithinMinutes)
                }
                if (chosen != null) {
                    select(poolKey, entries[chosen])
                } else {
                    pickedCategoryId = null
                    pickedName = null
                    pickedPlaceId = null
                    notice = "Nothing in $label is open now or opening in the next " +
                        "${data.openWithinMinutes} minutes."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                select(poolKey, entries[pickIndex(entries.size, last)])
                notice = "Couldn't check opening hours, so this place might be closed."
            } finally {
                checking = false
            }
        }
    }

    val visibleCategories = categories.filter { !it.hidden }
    val allVisible = visibleEntries(categories)
    val cuisines = cuisineGroups(categories)

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                TabRow(selectedTabIndex = tab, modifier = Modifier.statusBarsPadding()) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Location") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Cuisine") })
                }
            }
        },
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
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // "I'm Feeling Lucky": any restaurant from any category that isn't hidden.
            if (allVisible.isNotEmpty()) {
                Button(
                    onClick = { pick(LUCKY, "your categories", allVisible) },
                    enabled = !checking,
                    colors = buttonColors(data.luckyButtonColor, data.luckyTextColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("I'm Feeling Lucky", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(16.dp))
            }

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
                        checking -> "Checking who's open…"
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
                            checking -> "Looking up opening hours on Google"
                            location == null -> notice
                                ?: (if (tab == 0) "Can't decide? Pick a location below." else "Can't decide? Pick a cuisine below.")
                            else -> listOfNotNull(
                                restaurant?.cuisine?.trim()?.takeIf { it.isNotEmpty() },
                                location.name,
                            ).joinToString(" · ") + (address?.let { "\n$it" } ?: "")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (checking) {
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }

                    AnimatedVisibility(visible = !checking && restaurant != null && location != null) {
                        if (restaurant != null && location != null) {
                            PickedDetails(restaurant, location, hours, notice, data.openWithinMinutes)
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            if (tab == 0) {
                if (visibleCategories.isEmpty()) {
                    Note(
                        if (categories.isEmpty()) "No categories yet. Tap settings to add one."
                        else "All categories are hidden. Tap settings to show one."
                    )
                }
                visibleCategories.forEachIndexed { i, category ->
                    val entries = category.restaurants.map { Entry(category, it) }
                    PickButton(
                        label = if (entries.isEmpty()) "${category.name} (no restaurants)" else category.name,
                        icon = categoryIcon(i),
                        enabled = entries.isNotEmpty() && !checking,
                        colors = buttonColors(category.buttonColor, category.textColor),
                        onClick = { pick("category:${category.id}", category.name, entries) },
                    )
                }
            } else {
                if (cuisines.isEmpty()) {
                    Note(
                        if (allVisible.isEmpty()) "No restaurants yet. Tap settings to add some."
                        else "No cuisines yet. In settings, tap a restaurant to set its cuisine."
                    )
                }
                cuisines.forEachIndexed { i, group ->
                    PickButton(
                        label = group.name,
                        icon = categoryIcon(i),
                        enabled = !checking,
                        colors = data.cuisineColors[cuisineKey(group.name)]
                            .let { buttonColors(it?.buttonColor, it?.textColor) },
                        onClick = { pick("cuisine:${cuisineKey(group.name)}", group.name, group.entries) },
                    )
                }
                val withoutCuisine = allVisible.count { it.restaurant.cuisine.isNullOrBlank() }
                if (cuisines.isNotEmpty() && withoutCuisine > 0) {
                    Spacer(Modifier.height(8.dp))
                    Note(
                        "$withoutCuisine ${if (withoutCuisine == 1) "restaurant has" else "restaurants have"} " +
                            "no cuisine yet, so ${if (withoutCuisine == 1) "it's" else "they're"} only on the Location tab."
                    )
                }
            }
            if (filterOpen && allVisible.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Note("Only picking places open now or within ${data.openWithinMinutes} minutes")
            }
        }
    }
}

@Composable
private fun PickButton(
    label: String,
    @DrawableRes icon: Int,
    enabled: Boolean,
    colors: ButtonColors,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(56.dp),
    ) {
        Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

/** Button colors from ARGB values, falling back to deep purple with white text. */
@Composable
fun buttonColors(buttonColor: Int?, textColor: Int?): ButtonColors =
    ButtonDefaults.buttonColors(
        containerColor = Color(buttonColor ?: DEFAULT_BUTTON_COLOR),
        contentColor = Color(textColor ?: DEFAULT_TEXT_COLOR),
    )

/** The category's chosen button and text colors, or the theme's where none is set. */
@Composable
fun categoryButtonColors(category: Category): ButtonColors = buttonColors(category.buttonColor, category.textColor)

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
