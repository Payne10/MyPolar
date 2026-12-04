package io.github.payne10.mypolar.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.payne10.mypolar.analytics.CycleEstimator
import io.github.payne10.mypolar.data.Medication
import io.github.payne10.mypolar.data.MoodEntry
import io.github.payne10.mypolar.theme.MoodPalette
import io.github.payne10.mypolar.ui.components.EmptyState
import io.github.payne10.mypolar.ui.components.RowDivider
import io.github.payne10.mypolar.ui.components.SectionCard
import io.github.payne10.mypolar.ui.components.ScreenScaffold
import io.github.payne10.mypolar.ui.components.SectionGap
import io.github.payne10.mypolar.ui.components.SettingRow
import io.github.payne10.mypolar.ui.components.StatTile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    modifier: Modifier = Modifier,
    showSteps: Boolean = true,
    visible: Boolean = true,
    viewModel: InsightsViewModel = viewModel(),
) {
    val entries by viewModel.entries.collectAsState(initial = emptyList())
    var range by remember { mutableStateOf(Range.Month) }
    val filtered = remember(entries, range) { viewModel.filter(entries, range) }
    val aggregate = filtered.size > 60
    val chartEntries = remember(filtered, aggregate) { if (aggregate) InsightsViewModel.weekly(filtered) else filtered }
    val context = LocalContext.current

    val allMedications by viewModel.allMedications.collectAsState(initial = emptyList())
    val medLogs by viewModel.medLogs.collectAsState(initial = emptyList())
    val tags by viewModel.tags.collectAsState(initial = emptyList())
    val entryTags by viewModel.entryTags.collectAsState(initial = emptyList())
    val warnings by viewModel.warnings.collectAsState(initial = emptyList())
    val entryWarnings by viewModel.entryWarnings.collectAsState(initial = emptyList())
    val substanceLogs by viewModel.substanceLogs.collectAsState(initial = emptyList())
    val healthMetrics by viewModel.healthMetrics.collectAsState(initial = emptyList())

    // Heavy analysis runs only while the tab is visible. Hidden tabs keep their composition
    // (instant switching, preserved scroll) but skip this work when inputs change, so logging
    // a mood on another tab doesn't burn CPU recomputing charts/correlations here.
    val adherence = remember(visible, filtered, medLogs, allMedications) {
        if (!visible) emptyMap() else InsightsViewModel.adherenceByDate(
            logs = medLogs,
            medications = allMedications,
            dates = (if (aggregate) filtered else chartEntries).map { it.date }.toSet(),
        )
    }
    val tagCorr = remember(visible, filtered, tags, entryTags, substanceLogs) {
        if (!visible) emptyList() else tagCorrelations(filtered, tags, entryTags, substanceLogs)
    }
    val warnCorr = remember(visible, filtered, warnings, entryWarnings) {
        if (!visible) emptyList() else warningCorrelations(filtered, warnings, entryWarnings)
    }
    // Cycle estimate uses the full history, not the selected range.
    val cycle = remember(visible, entries) { if (visible) CycleEstimator.estimate(entries) else null }
    val hcSleep = remember(healthMetrics) {
        healthMetrics.filter { it.sleepMinutes != null }.associate { it.date to it.sleepMinutes!! / 60f }
    }
    val stepsByDate = remember(chartEntries, healthMetrics, aggregate) {
        if (aggregate) {
            val byWeek = healthMetrics.filter { it.steps != null }
                .groupBy { it.date / 7 }
                .mapValues { (_, g) -> g.mapNotNull { it.steps!!.toFloat() }.average() }
            chartEntries.mapNotNull { e -> byWeek[e.date / 7]?.let { w -> e.date to w.toFloat() } }
                .toMap()
        } else {
            healthMetrics.filter { it.steps != null }.associate { it.date to it.steps!!.toFloat() }
        }
    }

    ScreenScaffold(
        title = "Insights",
        subtitle = "Patterns from your check-ins",
        modifier = modifier,
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                Range.entries.forEachIndexed { index, r ->
                SegmentedButton(
                    selected = range == r,
                    onClick = { range = r },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = Range.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Text(r.label)
                }
            }
        }

        Spacer(Modifier.height(SectionGap))

        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Star,
                title = "Not enough data yet",
                subtitle = "Log a few check-ins to see patterns.",
            )
        } else {
            if (aggregate) {
                Text(
                    text = "Showing weekly averages for readability",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }
            StatsRow(
                entries = filtered,
                adherence = adherence.values.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            )

            cycle?.let { c ->
                Spacer(Modifier.height(SectionGap))
                SectionCard(title = "Cycle estimate") {
                    Text(
                        "Mood tends to swing every ~${c.periodDays} days (${c.confidence} signal). A longer history sharpens this.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Spacer(Modifier.height(SectionGap))
            MoodTrendChart(entries = chartEntries, medications = allMedications, aggregate = aggregate)

            if (!aggregate && adherence.isNotEmpty()) {
                Spacer(Modifier.height(SectionGap))
                AdherenceChart(entries = chartEntries, adherenceByDate = adherence)
            }

            Spacer(Modifier.height(SectionGap))
            SleepChart(entries = chartEntries, hcOverrides = if (aggregate) null else hcSleep.ifEmpty { null })

            if (showSteps && stepsByDate.isNotEmpty()) {
                Spacer(Modifier.height(SectionGap))
                StepsChart(entries = chartEntries, stepsByDate = stepsByDate, aggregate = aggregate)
            }

            HighlightsCard(entries = filtered)

            Spacer(Modifier.height(SectionGap))
            CorrelationsCard(tagCorr, warnCorr)

            Spacer(Modifier.height(SectionGap))
            ExportCard(entries = filtered, context = context)
        }
    }
}

@Composable
private fun StatsRow(entries: List<MoodEntry>, adherence: Float?) {
    val locale = LocalConfiguration.current.locale
    val avgMood = InsightsViewModel.averageMood(entries)
    val avgSleep = InsightsViewModel.averageSleep(entries)
    val streak = InsightsViewModel.streak(entries)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatTile("Days logged", entries.size.toString(), Modifier.width(104.dp), icon = Icons.Filled.DateRange)
        StatTile(
            "Streak",
            "$streak day${if (streak == 1) "" else "s"}",
            Modifier.width(104.dp),
            icon = Icons.Filled.Star,
        )
        StatTile(
            "Avg mood",
            String.format(locale, "%+.2f", avgMood),
            Modifier.width(104.dp),
            icon = Icons.Filled.Face,
        )
        StatTile(
            "Avg sleep",
            String.format(locale, "%.1f h", avgSleep),
            Modifier.width(104.dp),
            icon = Icons.Filled.Notifications,
        )
        adherence?.let {
            StatTile(
                "Med adherence",
                String.format(locale, "%.0f%%", it * 100),
                Modifier.width(104.dp),
                icon = Icons.Filled.Check,
            )
        }
    }
}

@Composable
private fun MoodTrendChart(entries: List<MoodEntry>, medications: List<Medication>, aggregate: Boolean) {
    val locale = LocalConfiguration.current.locale
    val accent = MoodPalette.accent(InsightsViewModel.averageMood(entries).roundToInt().coerceIn(-3, 3))
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val surface = MaterialTheme.colorScheme.surface
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val first = entries.first()
    val last = entries.last()
    val lanes = remember(entries, medications, aggregate) { buildMedLanes(entries, medications, aggregate) }
    val shown = lanes.take(3)
    val more = lanes.size - shown.size
    val laneColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
    )

    SectionCard(title = "Mood trend") {
        Text(
            "−3 depressed to +3 elevated",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(200.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val left = 20f
                val right = 8f
                val top = 12f
                val laneH = 10.dp.toPx()
                val laneGap = 6.dp.toPx()
                val stripPad = 8.dp.toPx()
                val stripH = if (shown.isEmpty()) 0f else stripPad + shown.size * (laneH + laneGap)
                val bottom = 8.dp.toPx() + stripH
                val plotW = size.width - left - right
                val plotH = size.height - top - bottom
                val denom = (entries.size - 1).coerceAtLeast(1)
                fun yOf(mood: Int): Float = top + plotH * (1f - (mood + 3) / 6f)
                fun yOfF(mood: Float): Float = top + plotH * (1f - (mood + 3f) / 6f)
                fun xOf(i: Int): Float = left + i * plotW / denom

                listOf(-3, 0, 3).forEach { m ->
                    drawLine(gridColor, Offset(left, yOf(m)), Offset(size.width - right, yOf(m)), 1f)
                }

                if (entries.size == 1) {
                    drawCircle(accent, 6f, Offset(left + plotW / 2f, yOf(entries[0].mood)))
                } else {
                    val path = Path()
                    val fill = Path()
                    entries.forEachIndexed { i, e ->
                        val x = xOf(i)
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
                    drawPath(
                        fill,
                        Brush.verticalGradient(
                            listOf(accent.copy(alpha = 0.15f), accent.copy(alpha = 0f)),
                            startY = top,
                            endY = size.height - bottom,
                        ),
                    )
                    drawPath(path, accent, style = Stroke(width = 4f, cap = StrokeCap.Round))
                    if (entries.size <= 45) {
                        entries.forEachIndexed { i, e ->
                            val x = xOf(i)
                            val y = yOfF(e.mood.toFloat())
                            drawCircle(surface, 4.5f, Offset(x, y))
                            drawCircle(accent, 3.2f, Offset(x, y))
                        }
                    }
                }

                if (shown.isNotEmpty()) {
                    val laneTop = top + plotH + 8f
                    shown.forEachIndexed { li, lane ->
                        val y = laneTop + li * (laneH + laneGap)
                        lane.runs.forEach { (a, b) ->
                            val xa = xOf(a)
                            val xb = xOf(b)
                            drawRoundRect(
                                color = laneColors[li],
                                topLeft = Offset(xa, y),
                                size = Size(maxOf(xb - xa, laneH), laneH),
                                cornerRadius = CornerRadius(laneH / 2f, laneH / 2f),
                            )
                        }
                    }
                }
            }
            Text("+3", style = MaterialTheme.typography.labelSmall, color = variant, modifier = Modifier.align(Alignment.TopStart))
            Text("0", style = MaterialTheme.typography.labelSmall, color = variant, modifier = Modifier.align(Alignment.CenterStart))
            Text("−3", style = MaterialTheme.typography.labelSmall, color = variant, modifier = Modifier.align(Alignment.BottomStart))
        }
        if (shown.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                shown.forEachIndexed { i, lane ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(laneColors[i]))
                        Spacer(Modifier.width(4.dp))
                        Text(lane.name, style = MaterialTheme.typography.labelSmall, color = variant, maxLines = 1)
                    }
                }
                if (more > 0) {
                    Text("+$more more", style = MaterialTheme.typography.labelSmall, color = variant)
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(first.date.asShortDate(locale), style = MaterialTheme.typography.bodySmall, color = variant)
            Text(last.date.asShortDate(locale), style = MaterialTheme.typography.bodySmall, color = variant)
        }
    }
}

private data class MedLane(val name: String, val runs: List<Pair<Int, Int>>)

/** Contiguous index ranges in [entries] where each medication was in use ([Medication.isExpectedOn]). */
private fun buildMedLanes(entries: List<MoodEntry>, medications: List<Medication>, aggregate: Boolean): List<MedLane> {
    if (entries.isEmpty() || medications.isEmpty()) return emptyList()
    fun inUse(m: Medication, e: MoodEntry): Boolean =
        if (aggregate) (0L..6L).any { m.isExpectedOn(e.date + it) } else m.isExpectedOn(e.date)
    return medications
        .sortedBy { it.name.lowercase(Locale.getDefault()) }
        .map { m ->
            val runs = mutableListOf<Pair<Int, Int>>()
            var start = -1
            entries.forEachIndexed { i, e ->
                if (inUse(m, e)) {
                    if (start < 0) start = i
                } else if (start >= 0) {
                    runs.add(start to i - 1)
                    start = -1
                }
            }
            if (start >= 0) runs.add(start to entries.size - 1)
            MedLane(m.name, runs)
        }
        .filter { it.runs.isNotEmpty() }
}

@Composable
private fun AdherenceChart(entries: List<MoodEntry>, adherenceByDate: Map<Long, Float>) {
    val locale = LocalConfiguration.current.locale
    val today = LocalDate.now().toEpochDay()
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val variant = MaterialTheme.colorScheme.onSurfaceVariant

    SectionCard(title = "Medication adherence") {
        Text(
            "Daily dose coverage · full bar = all expected doses taken",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val bottom = 4f
            val plotH = size.height - bottom
            val slotW = size.width / entries.size
            entries.forEachIndexed { i, e ->
                val a = adherenceByDate[e.date] ?: 0f
                if (a > 0f) {
                    val barH = (plotH * 0.85f * a).coerceAtLeast(4f)
                    val bw = (slotW * 0.5f).coerceAtMost(20f).coerceAtLeast(3f)
                    val x = i * slotW + (slotW - bw) / 2f
                    drawRoundRect(
                        color = if (a >= 1f) primary else secondary,
                        topLeft = Offset(x, size.height - bottom - barH),
                        size = Size(bw, barH),
                        cornerRadius = CornerRadius(bw / 2f, bw / 2f),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            entries.forEach { e ->
                val isToday = e.date == today
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        LocalDate.ofEpochDay(e.date)
                            .dayOfWeek
                            .getDisplayName(TextStyle.SHORT, locale)
                            .take(1)
                            .uppercase(locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) primary else variant,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepChart(entries: List<MoodEntry>, hcOverrides: Map<Long, Float>? = null) {
    val locale = LocalConfiguration.current.locale
    val barColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val first = entries.first()
    val last = entries.last()

    SectionCard(title = "Sleep") {
        Text(
            if (hcOverrides != null) "Hours per night · 7h reference · device data where available" else "Hours per night · 7h reference",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val left = 8f
            val right = 8f
            val top = 8f
            val bottom = 8f
            val plotW = size.width - left - right
            val plotH = size.height - top - bottom
            val maxSleep = 12f
            fun yOf(hours: Float): Float = top + plotH * (1f - (hours / maxSleep).coerceIn(0f, 1f))

            drawLine(gridColor, Offset(left, yOf(7f)), Offset(size.width - right, yOf(7f)), 1f)

            val slotW = plotW / entries.size
            val barWidth = (slotW * 0.62f).coerceAtMost(28f).coerceAtLeast(2f)
            entries.forEachIndexed { i, e ->
                val hours = hcOverrides?.get(e.date) ?: e.sleepHours
                val x = left + i * slotW + (slotW - barWidth) / 2f
                val y = yOf(hours)
                val h = (size.height - bottom - y).coerceAtLeast(0f)
                drawRoundRect(
                    color = barColor.copy(alpha = if (hcOverrides?.containsKey(e.date) == true) 1f else 0.75f),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(first.date.asShortDate(locale), style = MaterialTheme.typography.bodySmall, color = variant)
            Text(last.date.asShortDate(locale), style = MaterialTheme.typography.bodySmall, color = variant)
        }
    }
}

@Composable
private fun StepsChart(entries: List<MoodEntry>, stepsByDate: Map<Long, Float>, aggregate: Boolean) {
    val locale = LocalConfiguration.current.locale
    val barColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val first = entries.first()
    val last = entries.last()
    val maxValue = stepsByDate.values.maxOrNull() ?: return
    val maxSteps = (ceil(maxValue / 5000f) * 5000f).coerceAtLeast(5000f)

    SectionCard(title = "Steps") {
        Text(
            if (aggregate) "Weekly average · device data" else "Per day · 10k reference · device data",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val left = 8f
            val right = 8f
            val top = 8f
            val bottom = 8f
            val plotW = size.width - left - right
            val plotH = size.height - top - bottom
            fun yOf(steps: Float): Float = top + plotH * (1f - (steps / maxSteps).coerceIn(0f, 1f))

            if (10_000f < maxSteps) {
                drawLine(gridColor, Offset(left, yOf(10_000f)), Offset(size.width - right, yOf(10_000f)), 1f)
            }

            val slotW = plotW / entries.size
            val barWidth = (slotW * 0.62f).coerceAtMost(28f).coerceAtLeast(2f)
            entries.forEachIndexed { i, e ->
                val steps = stepsByDate[e.date] ?: return@forEachIndexed
                val x = left + i * slotW + (slotW - barWidth) / 2f
                val y = yOf(steps)
                val h = (size.height - bottom - y).coerceAtLeast(0f)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(first.date.asShortDate(locale), style = MaterialTheme.typography.bodySmall, color = variant)
            Text(last.date.asShortDate(locale), style = MaterialTheme.typography.bodySmall, color = variant)
        }
    }
}

@Composable
private fun HighlightsCard(entries: List<MoodEntry>) {
    val best = entries.maxByOrNull { it.mood }
    val worst = entries.minByOrNull { it.mood }
    if (best == null && worst == null) return

    SectionCard(title = "Highlights") {
        val locale = LocalConfiguration.current.locale
        best?.let {
            HighlightRow(
                "Best day",
                "${MoodEntry.MOOD_LABELS[it.mood]} · ${it.date.asShortDate(locale)}",
                MaterialTheme.colorScheme.primary,
            )
        }
        worst?.let {
            if (best != null) RowDivider()
            HighlightRow(
                "Hardest day",
                "${MoodEntry.MOOD_LABELS[it.mood]} · ${it.date.asShortDate(locale)}",
                MaterialTheme.colorScheme.tertiary,
            )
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

private fun Long.asShortDate(locale: Locale): String =
    LocalDate.ofEpochDay(this).format(DateTimeFormatter.ofPattern("d MMM", locale))

@Composable
private fun CorrelationsCard(tagCorr: List<Correlation>, warnCorr: List<Correlation>) {
    val maxAbs = (tagCorr + warnCorr).maxOfOrNull { abs(it.delta) } ?: 0f
    val locale = LocalConfiguration.current.locale

    if (tagCorr.isEmpty() && warnCorr.isEmpty()) {
        SectionCard(title = "Tag correlations") {
            Text(
                "Add tags/warnings and log a few days to see correlations.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    if (tagCorr.isNotEmpty()) {
        SectionCard(title = "Tag correlations") {
            Text(
                "Average mood difference vs days without it. Not proof of cause.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            tagCorr.take(5).forEachIndexed { i, c ->
                if (i > 0) RowDivider()
                CorrelationItem(c, "tag", maxAbs, locale)
            }
        }
    }

    if (warnCorr.isNotEmpty()) {
        if (tagCorr.isNotEmpty()) Spacer(Modifier.height(SectionGap))
        SectionCard(title = "Warning correlations") {
            warnCorr.take(5).forEachIndexed { i, c ->
                if (i > 0) RowDivider()
                CorrelationItem(c, "warning", maxAbs, locale)
            }
        }
    }
}

@Composable
private fun CorrelationItem(c: Correlation, kind: String, maxAbs: Float, locale: Locale) {
    val positive = c.delta >= 0
    val deltaColor = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val fraction = if (maxAbs > 0f) (abs(c.delta) / maxAbs).coerceIn(0.05f, 1f) else 0f

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    buildString {
                        append("$kind · ${c.withCount} vs ${c.withoutCount} days")
                        c.avgAmount?.let { append(String.format(locale, " · avg %.1f %s", it, c.unit)) }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = String.format(locale, "%+.2f", c.delta),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = deltaColor,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)),
            )
            Box(
                modifier = Modifier
                    .align(if (positive) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width((fraction * 50).dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(deltaColor),
            )
        }
    }
}

@Composable
private fun ExportCard(entries: List<MoodEntry>, context: android.content.Context) {
    val scope = rememberCoroutineScope()

    SectionCard(title = "Export") {
        SettingRow(
            icon = Icons.Filled.Share,
            title = "CSV",
            subtitle = "Spreadsheet-friendly data",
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
        )
        RowDivider()
        SettingRow(
            icon = Icons.Filled.Create,
            title = "PDF",
            subtitle = "Formatted report",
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
        )
    }
}
