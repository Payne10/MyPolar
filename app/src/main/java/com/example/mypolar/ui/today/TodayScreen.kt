package com.example.mypolar.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mypolar.data.MoodEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = viewModel(),
) {
    val state = viewModel.uiState
    val snackbarHostState = remember { SnackbarHostState() }

    val activeMedications by viewModel.activeMedications.collectAsState(initial = emptyList())
    val medLogsToday by viewModel.medLogsToday.collectAsState(initial = emptyList())
    val activeWarnings by viewModel.activeWarnings.collectAsState(initial = emptySet())
    val warningIdsToday by viewModel.warningIdsToday.collectAsState(initial = emptySet())
    val activeTags by viewModel.activeTags.collectAsState(initial = emptyList())
    val tagIdsToday by viewModel.tagIdsToday.collectAsState(initial = emptySet())

    // Re-check the calendar day when returning to the screen, e.g. after sleeping past midnight.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshDay() }

    LaunchedEffect(state.justSaved) {
        if (state.justSaved) {
            snackbarHostState.showSnackbar("Entry saved")
            viewModel.consumeSaved()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            TodayHero(state = state)

            SectionCard(title = "Check-in", subtitle = "Move the sliders to reflect how you feel.") {
                MetricSlider(
                    label = "Mood",
                    valueText = MoodEntry.MOOD_LABELS[state.mood] ?: "",
                    value = state.mood.toFloat(),
                    range = -3f..3f,
                    steps = 5,
                    accent = moodAccent(state.mood),
                    onValueChange = { value -> viewModel.update { it.copy(mood = value.roundToInt()) } },
                )
                MetricSlider(
                    label = "Energy",
                    valueText = MoodEntry.ENERGY_LABELS[state.energy - 1],
                    value = state.energy.toFloat(),
                    range = 1f..5f,
                    steps = 3,
                    onValueChange = { value -> viewModel.update { it.copy(energy = value.roundToInt()) } },
                )
                MetricSlider(
                    label = "Anxiety",
                    valueText = MoodEntry.LEVEL_LABELS[state.anxiety],
                    value = state.anxiety.toFloat(),
                    range = 0f..4f,
                    steps = 3,
                    onValueChange = { value -> viewModel.update { it.copy(anxiety = value.roundToInt()) } },
                )
                MetricSlider(
                    label = "Irritability",
                    valueText = MoodEntry.LEVEL_LABELS[state.irritability],
                    value = state.irritability.toFloat(),
                    range = 0f..4f,
                    steps = 3,
                    onValueChange = { value -> viewModel.update { it.copy(irritability = value.roundToInt()) } },
                )
                MetricSlider(
                    label = "Sleep",
                    valueText = String.format(LocalConfiguration.current.locale, "%.1f h", state.sleepHours),
                    value = state.sleepHours,
                    range = 0f..14f,
                    steps = 27,
                    onValueChange = { value -> viewModel.update { it.copy(sleepHours = value) } },
                )
            }

            if (activeMedications.isNotEmpty()) {
                SectionCard(title = "Medications", subtitle = "Log what you took today.") {
                    activeMedications.forEachIndexed { index, med ->
                        val taken = medLogsToday.firstOrNull { it.medicationId == med.id }?.taken == true
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        ) {
                            Checkbox(checked = taken, onCheckedChange = { viewModel.setMedicationTaken(med.id, it) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(med.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                val detail = listOf(med.dose, med.schedule).filter { it.isNotBlank() }.joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (index < activeMedications.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }

            if (activeWarnings.isNotEmpty()) {
                SectionCard(title = "Warning signs", subtitle = "Anything you noticed today?") {
                    val warningList = activeWarnings.toList()
                    warningList.forEachIndexed { index, sign ->
                        val on = warningIdsToday.contains(sign.id)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(checked = on, onCheckedChange = { viewModel.setWarningActive(sign.id, it) })
                            Text(sign.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                        if (index < warningList.size - 1) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }

            if (activeTags.isNotEmpty()) {
                SectionCard(title = "What shaped today", subtitle = "Tap the things that were part of your day.") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        activeTags.forEach { tag ->
                            val on = tagIdsToday.contains(tag.id)
                            FilterChip(
                                selected = on,
                                onClick = { viewModel.setTagActive(tag.id, !on) },
                                label = { Text(tag.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                }
            }

            SectionCard(title = "Notes", subtitle = "Optional context you'll want to remember.") {
                OutlinedTextField(
                    value = state.note,
                    onValueChange = { value -> viewModel.update { it.copy(note = value) } },
                    placeholder = { Text("Anything worth remembering about today") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = MaterialTheme.shapes.medium,
                )
            }

            Button(
                onClick = viewModel::save,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                Text(
                    if (state.hasEntry) "Update today's entry" else "Save entry",
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            Spacer(Modifier.height(8.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

@Composable
private fun TodayHero(state: TodayUiState) {
    val accent = moodAccent(state.mood)
    val container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    Card(
        colors = CardDefaults.cardColors(containerColor = container),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.18f), Color.Transparent)
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", LocalConfiguration.current.locale)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (state.hasEntry) "Today's check-in" else "How are you today?",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = MoodEntry.MOOD_LABELS[state.mood] ?: "",
                    style = MaterialTheme.typography.titleLarge,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HeroStat("Sleep", String.format(LocalConfiguration.current.locale, "%.1f h", state.sleepHours), Modifier.weight(1f))
                HeroStat("Energy", MoodEntry.ENERGY_LABELS[state.energy - 1], Modifier.weight(1f))
                HeroStat("Anxiety", MoodEntry.LEVEL_LABELS[state.anxiety], Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun MetricSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(text = label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.12f),
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = accent.copy(alpha = 0.18f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = accent.copy(alpha = 0.35f),
            ),
        )
    }
}

private fun moodAccent(mood: Int): Color = when {
    mood <= -2 -> Color(0xFF5C6BC0)
    mood == -1 -> Color(0xFF7E8CD8)
    mood == 0 -> Color(0xFF2A9D8F)
    mood == 1 -> Color(0xFFF4A261)
    else -> Color(0xFFE76F51)
}
