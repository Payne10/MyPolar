package com.example.mypolar.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mypolar.data.MoodEntry
import com.example.mypolar.ui.insights.Range
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun InsightsScreen(
    modifier: Modifier = Modifier,
    viewModel: InsightsViewModel = viewModel(),
) {
    val entries by viewModel.entries.collectAsState(initial = emptyList())
    var range by remember { mutableStateOf(Range.Month) }
    val filtered = remember(entries, range) { viewModel.filter(entries, range) }
    val aggregate = filtered.size > 60
    val chartEntries = remember(filtered, aggregate) { if (aggregate) InsightsViewModel.weekly(filtered) else filtered }
    val context = LocalContext.current

    val allMedications by viewModel.allMedications.collectAsState(initial = emptyList())
    val medications by viewModel.medications.collectAsState(initial = emptyList())
    val medLogs by viewModel.medLogs.collectAsState(initial = emptyList())
    val tags by viewModel.tags.collectAsState(initial = emptyList())
    val entryTags by viewModel.entryTags.collectAsState(initial = emptyList())
    val warnings by viewModel.warnings.collectAsState(initial = emptyList())
    val entryWarnings by viewModel.entryWarnings.collectAsState(initial = emptyList())

    val adherence = remember(filtered, medLogs, allMedications) {
        InsightsViewModel.adherenceByDate(
            logs = medLogs,
            medications = allMedications,
            dates = (if (aggregate) filtered else chartEntries).map { it.date }.toSet(),
        )
    }
    val tagCorr = remember(filtered, tags, entryTags) { tagCorrelations(filtered, tags, entryTags) }
    val warnCorr = remember(filtered, warnings, entryWarnings) { warningCorrelations(filtered, warnings, entryWarnings) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Insights",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Patterns, trends, and what your data suggests.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Range.values().forEach { r ->
                FilterChip(
                    selected = range == r,
                    onClick = { range = r },
                    label = { Text(r.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        if (filtered.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("No data for this range", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Log a few days on Today, or load demo data from Manage to explore trends.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            if (aggregate) {
                Text(
                    text = "Showing weekly averages for readability",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MoodChart(entries = chartEntries, adherenceByDate = if (aggregate) emptyMap() else adherence)
            SleepChart(entries = chartEntries)
            StatsCard(entries = filtered, adherence = adherence.values.takeIf { it.isNotEmpty() }?.average()?.toFloat())
            CorrelationsCard(tagCorr, warnCorr)
            ExportRow(entries = filtered, context = context)
        }
    }
}

@Composable
private fun MoodChart(entries: List<MoodEntry>, adherenceByDate: Map<Long, Float> = emptyMap()) {
    val lineColor = MaterialTheme.colorScheme.primary
    val fillTop = lineColor.copy(alpha = 0.22f)
    val fillBottom = lineColor.copy(alpha = 0.0f)
    val adherenceColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val first = entries.first()
    val last = entries.last()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Mood trend", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("−3 depressed to +3 elevated", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (adherenceByDate.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f), RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(6.dp))
                        Text("Adherence", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Canvas(
                modifier = Modifier.fillMaxWidth().height(200.dp).padding(top = 4.dp),
            ) {
                val left = 8f
                val right = 8f
                val top = 12f
                val bottom = 8f
                val plotW = size.width - left - right
                val plotH = size.height - top - bottom
                fun yOf(mood: Int): Float = top + plotH * (1f - (mood + 3) / 6f)
                fun yOfF(mood: Float): Float = top + plotH * (1f - (mood + 3f) / 6f)

                listOf(-3, 0, 3).forEach { m ->
                    val y = yOf(m)
                    drawLine(axisColor.copy(alpha = 0.14f), Offset(left, y), Offset(size.width - right, y), 1f)
                }
                drawLine(axisColor.copy(alpha = 0.35f), Offset(left, yOf(0)), Offset(size.width - right, yOf(0)), 1.5f)

                if (adherenceByDate.isNotEmpty() && entries.isNotEmpty()) {
                    val slotW = plotW / entries.size
                    entries.forEachIndexed { i, e ->
                        val a = adherenceByDate[e.date] ?: 0f
                        if (a > 0f) {
                            val barH = plotH * 0.16f * a
                            val x = if (entries.size == 1) left + plotW / 2f - slotW / 4f else left + i * slotW + slotW * 0.15f
                            drawRoundRect(
                                color = adherenceColor,
                                topLeft = Offset(x, size.height - bottom - barH),
                                size = Size((slotW * 0.7f).coerceAtLeast(3f), barH),
                                cornerRadius = CornerRadius(3f, 3f),
                            )
                        }
                    }
                }

                if (entries.size == 1) {
                    drawCircle(lineColor, 6f, Offset(left + plotW / 2f, yOf(entries[0].mood)))
                } else {
                    val path = Path()
                    val fill = Path()
                    entries.forEachIndexed { i, e ->
                        val x = left + i * plotW / (entries.size - 1)
                        val y = yOfF(e.mood.toFloat())
                        if (i == 0) {
                            path.moveTo(x, y)
                            fill.moveTo(x, size.height - bottom)
                            fill.lineTo(x, y)
                        } else {
                            path.lineTo(x, y)
                            fill.lineTo(x, y)
                        }
                    }
                    val lastX = left + plotW
                    fill.lineTo(lastX, size.height - bottom)
                    fill.close()
                    drawPath(fill, Brush.verticalGradient(listOf(fillTop, fillBottom), startY = top, endY = size.height - bottom))
                    drawPath(path, lineColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
                    if (entries.size <= 45) {
                        entries.forEachIndexed { i, e ->
                            val x = left + i * plotW / (entries.size - 1)
                            val y = yOfF(e.mood.toFloat())
                            drawCircle(Color.White.copy(alpha = 0.9f), 4.5f, Offset(x, y))
                            drawCircle(lineColor, 3.2f, Offset(x, y))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = LocalDate.ofEpochDay(first.date).format(DateTimeFormatter.ofPattern("d MMM", LocalConfiguration.current.locale)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = LocalDate.ofEpochDay(last.date).format(DateTimeFormatter.ofPattern("d MMM", LocalConfiguration.current.locale)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SleepChart(entries: List<MoodEntry>) {
    val barColor = MaterialTheme.colorScheme.secondary
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val first = entries.first()
    val last = entries.last()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text("Sleep", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Hours per night · 7h reference", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Canvas(
                modifier = Modifier.fillMaxWidth().height(140.dp).padding(top = 4.dp),
            ) {
                val left = 8f
                val right = 8f
                val top = 8f
                val bottom = 8f
                val plotW = size.width - left - right
                val plotH = size.height - top - bottom
                val maxSleep = 12f
                fun yOf(hours: Float): Float = top + plotH * (1f - (hours / maxSleep).coerceIn(0f, 1f))

                drawLine(axisColor.copy(alpha = 0.20f), Offset(left, yOf(7f)), Offset(size.width - right, yOf(7f)), 1.5f)

                val slotW = plotW / entries.size
                val barWidth = (slotW * 0.62f).coerceAtMost(28f).coerceAtLeast(2f)
                entries.forEachIndexed { i, e ->
                    val x = left + i * slotW + (slotW - barWidth) / 2f
                    val y = yOf(e.sleepHours)
                    val h = (size.height - bottom - y).coerceAtLeast(0f)
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.75f),
                        topLeft = Offset(x, y),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(LocalDate.ofEpochDay(first.date).format(DateTimeFormatter.ofPattern("d MMM", LocalConfiguration.current.locale)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(LocalDate.ofEpochDay(last.date).format(DateTimeFormatter.ofPattern("d MMM", LocalConfiguration.current.locale)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StatsCard(entries: List<MoodEntry>, adherence: Float? = null) {
    val avgMood = InsightsViewModel.averageMood(entries)
    val avgSleep = InsightsViewModel.averageSleep(entries)
    val best = entries.maxByOrNull { it.mood }
    val worst = entries.minByOrNull { it.mood }
    val streak = InsightsViewModel.streak(entries)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Summary", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Days logged", entries.size.toString(), Modifier.weight(1f))
                    StatTile("Streak", "$streak day${if (streak == 1) "" else "s"}", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Avg mood", String.format(LocalConfiguration.current.locale, "%+.2f", avgMood), Modifier.weight(1f))
                    StatTile("Avg sleep", String.format(LocalConfiguration.current.locale, "%.1f h", avgSleep), Modifier.weight(1f))
                }
                adherence?.let {
                    StatTile("Med adherence", String.format(LocalConfiguration.current.locale, "%.0f%%", it * 100), Modifier.fillMaxWidth())
                }
            }

            if (best != null || worst != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    best?.let {
                        val date = LocalDate.ofEpochDay(it.date).format(DateTimeFormatter.ofPattern("d MMM", LocalConfiguration.current.locale))
                        HighlightRow("Best day", "${MoodEntry.MOOD_LABELS[it.mood]} · $date", MaterialTheme.colorScheme.primary)
                    }
                    worst?.let {
                        val date = LocalDate.ofEpochDay(it.date).format(DateTimeFormatter.ofPattern("d MMM", LocalConfiguration.current.locale))
                        HighlightRow("Hardest day", "${MoodEntry.MOOD_LABELS[it.mood]} · $date", MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HighlightRow(label: String, value: String, accent: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = accent)
    }
}


@Composable
private fun CorrelationsCard(tagCorr: List<Correlation>, warnCorr: List<Correlation>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Correlations", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "Average mood difference vs days without it. Not proof of cause.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (tagCorr.isEmpty() && warnCorr.isEmpty()) {
                Text("Add tags/warnings and log a few days to see correlations.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            tagCorr.take(5).forEach { CorrelationRow(it, "tag") }
            warnCorr.take(5).forEach { CorrelationRow(it, "warning") }
        }
    }
}

@Composable
private fun CorrelationRow(c: Correlation, kind: String) {
    val sign = if (c.delta >= 0) "+" else ""
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.bodyMedium)
            Text("$kind · ${c.withCount} vs ${c.withoutCount} days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = String.format(LocalConfiguration.current.locale, "%s%.2f", sign, c.delta),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (c.delta >= 0) Color(0xFF2E7D32) else Color(0xFFC62828),
        )
    }
}

@Composable
private fun ExportRow(entries: List<MoodEntry>, context: android.content.Context) {
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = {
                scope.launch(Dispatchers.IO) {
                    try {
                        exportCsv(context, entries)
                    } catch (_: Exception) {
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "Export failed", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            modifier = Modifier.weight(1f).height(48.dp),
            shape = MaterialTheme.shapes.large,
        ) { Text("Export CSV") }
        FilledTonalButton(
            onClick = {
                scope.launch(Dispatchers.IO) {
                    try {
                        exportPdf(context, entries)
                    } catch (_: Exception) {
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "Export failed", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            modifier = Modifier.weight(1f).height(48.dp),
            shape = MaterialTheme.shapes.large,
        ) { Text("Export PDF") }
    }
}
