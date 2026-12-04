package io.github.payne10.mypolar.ui.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.payne10.mypolar.data.MoodEntry
import io.github.payne10.mypolar.theme.MoodPalette
import io.github.payne10.mypolar.ui.components.EmptyState
import io.github.payne10.mypolar.ui.components.SectionCard
import io.github.payne10.mypolar.ui.components.SectionLabel
import io.github.payne10.mypolar.ui.components.ScreenGutter
import io.github.payne10.mypolar.ui.components.ScreenHeader
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_HEADER_FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMMM")

private val ENTRY_CARD_DATE_FORMAT = DateTimeFormatter.ofPattern("EEE, d MMM")

@Composable
fun TimelineScreen(
    modifier: Modifier = Modifier,
    viewModel: TimelineViewModel = viewModel(),
) {
    val entries by viewModel.entries.collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf<MoodEntry?>(null) }

    Column(modifier) {
        ScreenHeader(
            title = "Timeline",
            subtitle = "${entries.size} ${if (entries.size == 1) "entry" else "entries"}",
        )
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    icon = Icons.Filled.DateRange,
                    title = "No entries yet",
                    subtitle = "Your daily check-ins will appear here.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = ScreenGutter)
                    .padding(bottom = 24.dp),
            ) {
                entries.forEachIndexed { index, entry ->
                    if (index == 0 || entry.date != entries[index - 1].date) {
                        item(key = "header-${entry.date}") {
                            DayHeader(LocalDate.ofEpochDay(entry.date))
                        }
                    }
                    item(key = entry.id) {
                        EntryCard(entry = entry, onClick = { selected = entry })
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    selected?.let { entry ->
        EntryDetailDialog(entry = entry, onDismiss = { selected = null })
    }
}

@Composable
private fun DayHeader(date: LocalDate) {
    SectionLabel(
        text = date.format(
            DAY_HEADER_FORMAT
        )
    )
}

@Composable
private fun EntryCard(entry: MoodEntry, onClick: () -> Unit) {
    val accent = MoodPalette.accent(entry.mood)
    val date = LocalDate.ofEpochDay(entry.date)
    SectionCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoodCapsule(mood = entry.mood, accent = accent)
            Spacer(Modifier.weight(1f))
            Text(
                text = date.format(
                    ENTRY_CARD_DATE_FORMAT
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricValue("Energy", MoodEntry.ENERGY_LABELS.getOrElse(entry.energy - 1) { "?" }, Modifier.weight(1f))
            MetricValue("Anxiety", MoodEntry.LEVEL_LABELS.getOrElse(entry.anxiety) { "?" }, Modifier.weight(1f))
            MetricValue("Irritability", MoodEntry.LEVEL_LABELS.getOrElse(entry.irritability) { "?" }, Modifier.weight(1f))
            MetricValue(
                "Sleep",
                String.format(Locale.getDefault(), "%.1f h", entry.sleepHours.coerceIn(0f, 24f)),
                Modifier.weight(1f),
            )
        }
        if (entry.note.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = entry.note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MoodCapsule(mood: Int, accent: Color) {
    Surface(shape = CircleShape, color = accent.copy(alpha = 0.16f)) {
        Text(
            text = MoodEntry.MOOD_LABELS[mood] ?: "",
            style = MaterialTheme.typography.titleSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun MetricValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun EntryDetailDialog(entry: MoodEntry, onDismiss: () -> Unit) {
    val accent = MoodPalette.accent(entry.mood)
    val date = LocalDate.ofEpochDay(entry.date)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { MoodCapsule(mood = entry.mood, accent = accent) },
        title = {
            Text(
                text = date.format(
                    DAY_HEADER_FORMAT
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Mood", MoodEntry.MOOD_LABELS[entry.mood] ?: "")
                DetailRow("Energy", MoodEntry.ENERGY_LABELS.getOrElse(entry.energy - 1) { "?" })
                DetailRow("Anxiety", MoodEntry.LEVEL_LABELS.getOrElse(entry.anxiety) { "?" })
                DetailRow("Irritability", MoodEntry.LEVEL_LABELS.getOrElse(entry.irritability) { "?" })
                DetailRow("Sleep", String.format(Locale.getDefault(), "%.1f h", entry.sleepHours.coerceIn(0f, 24f)))
                if (entry.note.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
