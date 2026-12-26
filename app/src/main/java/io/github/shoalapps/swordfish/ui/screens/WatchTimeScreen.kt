@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.week
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

val BREAK_CHOICES = listOf(0, 20, 30, 45, 60, 90)

/** "1 hr, 5 min", as your language writes it. */
fun spokenTime(ms: Long, locale: Locale = Locale.getDefault()): String {
    val minutes = ms / 60_000
    val parts = listOfNotNull(
        Measure(minutes / 60, MeasureUnit.HOUR).takeIf { minutes >= 60 },
        Measure(minutes % 60, MeasureUnit.MINUTE).takeIf { minutes < 60 || minutes % 60 > 0 },
    )
    return MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT).formatMeasures(*parts.toTypedArray())
}

/** How long you watched on each of the last seven days, and when to be told to take a break. */
@Composable
fun WatchTimeScreen(onBack: () -> Unit) {
    val time by AppGraph.store.watchTime.collectAsState()
    val settings by AppGraph.store.settings.collectAsState()
    val days = remember(time) { time.week(LocalDate.now()) }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Time watched") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBottomPadding.current + 24.dp),
        ) {
            item(key = "today") {
                Text("Today", style = MaterialTheme.typography.titleMedium)
                Text(spokenTime(days.last().second), localise = false, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            }
            item(key = "week") { Week(days) }
            item(key = "average") {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text("Daily average, last 7 days", modifier = Modifier.weight(1f))
                    Text(spokenTime(days.sumOf { it.second } / days.size), localise = false, fontWeight = FontWeight.Medium)
                }
                Text(
                    "Only these totals are kept, and only on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (time.isNotEmpty()) item(key = "clear") {
                TextButton(onClick = { AppGraph.store.clearWatchTime() }) { Text("Clear") }
            }
            item(key = "breaks") {
                Text("Remind me to take a break after", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            }
            BREAK_CHOICES.forEach { minutes ->
                item(key = "break$minutes") {
                    val choose = { AppGraph.store.updateSettings { it.copy(breakMinutes = minutes) } }
                    Row(Modifier.fillMaxWidth().clickable(onClick = choose), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = settings.breakMinutes == minutes, onClick = choose)
                        Text(if (minutes == 0) "Off" else "$minutes minutes")
                    }
                }
            }
        }
    }
}

@Composable
private fun Week(days: List<Pair<LocalDate, Long>>) {
    val most = days.maxOf { it.second }.coerceAtLeast(1)
    val locale = Locale.getDefault()
    Row(
        Modifier.fillMaxWidth().padding(top = 24.dp).height(180.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEachIndexed { i, (day, ms) ->
            val spoken = day.dayOfWeek.getDisplayName(TextStyle.FULL, locale) + ", " + spokenTime(ms)
            Column(
                Modifier.weight(1f).fillMaxHeight().clearAndSetSemantics { contentDescription = spoken },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.7f)
                            .fillMaxHeight((ms.toFloat() / most).coerceIn(0.015f, 1f))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (i == days.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer),
                    )
                }
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                    localise = false,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
