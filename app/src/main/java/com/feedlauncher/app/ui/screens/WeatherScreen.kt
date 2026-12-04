package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.ui.theme.safeTopPadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feedlauncher.app.R
import com.feedlauncher.app.data.WeatherData
import com.feedlauncher.app.data.WeatherLocation
import com.feedlauncher.app.ui.theme.LocalWindowWidth
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

// --- helpers: WMO weather codes -> icon / label / colors, temperature formatting -----------------------------

internal fun weatherIcon(code: Int, isDay: Boolean = true): ImageVector = when (code) {
    0, 1 -> if (isDay) Icons.Filled.WbSunny else Icons.Filled.NightsStay
    2 -> if (isDay) Icons.Filled.WbCloudy else Icons.Filled.Cloud
    3 -> Icons.Filled.Cloud
    45, 48 -> Icons.Filled.Dehaze
    51, 53, 55, 56, 57 -> Icons.Filled.Grain
    61, 63, 65, 66, 67 -> Icons.Filled.Umbrella
    71, 73, 75, 77, 85, 86 -> Icons.Filled.AcUnit
    80, 81, 82 -> Icons.Filled.WaterDrop
    95, 96, 99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.Cloud
}

internal fun weatherLabelRes(code: Int): Int = when (code) {
    0 -> R.string.weather_clear
    1 -> R.string.weather_mostly_clear
    2 -> R.string.weather_partly_cloudy
    3 -> R.string.weather_overcast
    45, 48 -> R.string.weather_fog
    51, 53, 55 -> R.string.weather_drizzle
    56, 57, 66, 67 -> R.string.weather_freezing_rain
    61, 63, 65 -> R.string.weather_rain
    71, 73, 75, 77 -> R.string.weather_snow
    80, 81, 82 -> R.string.weather_showers
    85, 86 -> R.string.weather_snow_showers
    95, 96, 99 -> R.string.weather_thunderstorm
    else -> R.string.weather_overcast
}

private fun weatherGradient(code: Int, isDay: Boolean): List<Color> = when {
    code in 95..99 -> listOf(Color(0xFF2B2F4A), Color(0xFF4B4F73))
    code in 71..77 || code in 85..86 -> listOf(Color(0xFF7088A6), Color(0xFFA9BBD3))
    code in 51..67 || code in 80..82 -> listOf(Color(0xFF34465E), Color(0xFF5B7390))
    code == 45 || code == 48 -> listOf(Color(0xFF7C8791), Color(0xFFAAB3BB))
    code == 3 -> listOf(Color(0xFF55657A), Color(0xFF8493A8))
    !isDay -> listOf(Color(0xFF0F1B3D), Color(0xFF283C78))
    code == 2 -> listOf(Color(0xFF3F7FD0), Color(0xFF86A9D6))
    else -> listOf(Color(0xFF2F83F0), Color(0xFF6DB6FF))
}

internal fun formatTemp(celsius: Double, fahrenheit: Boolean): String {
    if (celsius.isNaN()) return "–"
    val v = if (fahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius
    return "${v.roundToInt()}°"
}

internal fun formatTempWithUnit(celsius: Double, fahrenheit: Boolean): String =
    formatTemp(celsius, fahrenheit) + if (fahrenheit) "F" else "C"

private fun formatWind(kmh: Double, fahrenheit: Boolean): String =
    if (fahrenheit) "${(kmh * 0.621371).roundToInt()} mph" else "${kmh.roundToInt()} km/h"

// --- Home pill ------------------------------------------------------------------------------------------------

/** Pill on the Home screen showing the current weather; tapping it opens the weather screen. */
@Composable
internal fun HomeWeatherPill(
    location: WeatherLocation?,
    weather: WeatherData?,
    fahrenheit: Boolean,
    isLoading: Boolean,
    contentColor: Color,
    containerColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (weather != null) {
                Icon(
                    imageVector = weatherIcon(weather.current.code, weather.current.isDay),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatTempWithUnit(weather.current.tempC, fahrenheit),
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = location?.name.orEmpty(),
                    color = contentColor.copy(alpha = 0.8f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp)
                )
            } else if (location != null) {
                if (isLoading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = contentColor, modifier = Modifier.size(16.dp))
                } else {
                    Icon(Icons.Filled.Cloud, null, tint = contentColor, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(location.name, color = contentColor, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Icon(Icons.Filled.WbSunny, null, tint = contentColor, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.weather_pill_add),
                    color = contentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// --- Weather screen (opened from the Home pill only) ----------------------------------------------------------

@Composable
fun WeatherScreen(
    location: WeatherLocation?,
    weather: WeatherData?,
    isLoading: Boolean,
    error: String?,
    fahrenheit: Boolean,
    searchResults: List<WeatherLocation>,
    isSearching: Boolean,
    searchError: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectLocation: (WeatherLocation) -> Unit,
    onSetFahrenheit: (Boolean) -> Unit
) {
    var searching by remember { mutableStateOf(location == null) }
    var query by remember { mutableStateOf("") }
    val wide = LocalWindowWidth.current >= 720.dp
    val cardBorder = null as BorderStroke?

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = if (wide) 760.dp else 1000.dp)
                    .fillMaxSize()
                    .safeTopPadding()
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                // Top bar
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = location?.name ?: stringResource(R.string.weather_title),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (location != null) {
                                Text(
                                    text = listOf(location.region, location.country).filter { it.isNotBlank() }.joinToString(", "),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (location != null) {
                            if (isLoading) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                            } else {
                                IconButton(onClick = onRefresh) {
                                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.weather_refresh))
                                }
                            }
                            IconButton(onClick = { searching = !searching; if (!searching) onClearSearch() }) {
                                Icon(
                                    imageVector = if (searching) Icons.Filled.Close else Icons.Filled.LocationOn,
                                    contentDescription = stringResource(R.string.weather_change_city)
                                )
                            }
                        }
                    }
                }

                // City search
                if (searching) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = cardBorder
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                if (location == null) {
                                    Text(
                                        stringResource(R.string.weather_pick_city_title),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        stringResource(R.string.weather_pick_city_body),
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
                                androidx.compose.runtime.LaunchedEffect(Unit) {
                                    try { focusRequester.requestFocus() } catch (_: Exception) {}
                                }
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it; onSearch(it) },
                                    singleLine = true,
                                    placeholder = { Text(stringResource(R.string.weather_search_hint)) },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    shape = RoundedCornerShape(24.dp),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                                )
                                if (isSearching) {
                                    Spacer(Modifier.height(10.dp))
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                }
                                if (!searchError.isNullOrBlank() && !isSearching) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(searchError, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                searchResults.forEach { result ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                query = ""
                                                searching = false
                                                onSelectLocation(result)
                                            }
                                            .padding(horizontal = 6.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(result.description, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (error != null && weather == null && !searching) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(error, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (weather != null) {
                    val cur = weather.current
                    val today = weather.daily.firstOrNull()
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Brush.verticalGradient(weatherGradient(cur.code, cur.isDay)))
                                .padding(20.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = weatherIcon(cur.code, cur.isDay),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = formatTemp(cur.tempC, fahrenheit),
                                    color = Color.White,
                                    fontSize = 72.sp,
                                    fontWeight = FontWeight.Light
                                )
                                Text(
                                    text = stringResource(weatherLabelRes(cur.code)),
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.weather_feels_like, formatTemp(cur.feelsLikeC, fahrenheit)) +
                                        (today?.let { "  ·  ↑ ${formatTemp(it.maxC, fahrenheit)}  ↓ ${formatTemp(it.minC, fahrenheit)}" } ?: ""),
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 13.sp
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    HeroStat(stringResource(R.string.weather_humidity), "${cur.humidity}%")
                                    HeroStat(stringResource(R.string.weather_wind), formatWind(cur.windKmh, fahrenheit))
                                    today?.let { HeroStat(stringResource(R.string.weather_precip), "${it.precipitationChance}%") }
                                }
                            }
                        }
                    }

                    if (weather.hourly.isNotEmpty()) {
                        item {
                            SectionCard(title = stringResource(R.string.weather_hourly), border = cardBorder) {
                                val hourFormat = remember { DateTimeFormatter.ofPattern("HH:mm") }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(weather.hourly) { h ->
                                        Column(
                                            modifier = Modifier.width(62.dp).padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(h.time.format(hourFormat), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.height(6.dp))
                                            Icon(
                                                weatherIcon(h.code, h.isDay),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(formatTemp(h.tempC, fahrenheit), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                            if (h.precipitationChance >= 10) {
                                                Text(
                                                    "${h.precipitationChance}%",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                Spacer(Modifier.height(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionCard(title = stringResource(R.string.weather_daily), border = cardBorder) {
                            val locale = Locale.getDefault()
                            weather.daily.forEachIndexed { index, d ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (index == 0) stringResource(R.string.weather_today)
                                        else d.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                                            .replaceFirstChar { it.titlecase(locale) },
                                        fontSize = 15.sp,
                                        fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (d.precipitationChance >= 10) "${d.precipitationChance}%" else "",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(44.dp)
                                    )
                                    Icon(
                                        weatherIcon(d.code),
                                        contentDescription = stringResource(weatherLabelRes(d.code)),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = formatTemp(d.minC, fahrenheit),
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(40.dp)
                                    )
                                    Text(
                                        text = formatTemp(d.maxC, fahrenheit),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(40.dp)
                                    )
                                }
                            }
                            today?.let { d ->
                                if (d.sunrise.isNotBlank() && d.sunset.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${stringResource(R.string.weather_sunrise)} ${d.sunrise}   ·   ${stringResource(R.string.weather_sunset)} ${d.sunset}",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer: unit + source
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp)) {
                        Text(
                            stringResource(R.string.weather_unit_title),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !fahrenheit, onClick = { onSetFahrenheit(false) }, label = { Text("°C") })
                            FilterChip(selected = fahrenheit, onClick = { onSetFahrenheit(true) }, label = { Text("°F") })
                        }
                        Spacer(Modifier.height(10.dp))
                        val updated = weather?.let {
                            java.time.Instant.ofEpochMilli(it.fetchedAtMs)
                                .atZone(java.time.ZoneId.systemDefault())
                                .format(DateTimeFormatter.ofPattern("HH:mm"))
                        }
                        Text(
                            text = listOfNotNull(
                                updated?.let { stringResource(R.string.weather_updated, it) },
                                stringResource(R.string.weather_source)
                            ).joinToString("  ·  "),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (error != null && weather != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(error, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
    }
}

@Composable
private fun SectionCard(title: String, border: BorderStroke?, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = border
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.5.sp
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}
