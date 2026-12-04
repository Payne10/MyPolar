package io.github.payne10.mypolar.ui.today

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.payne10.mypolar.data.ActivityTag
import io.github.payne10.mypolar.data.MoodEntry
import io.github.payne10.mypolar.theme.MoodPalette
import io.github.payne10.mypolar.ui.components.SectionCard
import io.github.payne10.mypolar.ui.components.ScreenScaffold
import io.github.payne10.mypolar.ui.components.RowDivider
import io.github.payne10.mypolar.ui.components.TagPill
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val TODAY_TITLE_FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMMM")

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
    val substanceToday by viewModel.substanceToday.collectAsState(initial = emptyMap())

    // Re-check the calendar day when returning to the screen, e.g. after sleeping past midnight.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshDay() }

    LaunchedEffect(state.justSaved) {
        if (state.justSaved) {
            snackbarHostState.showSnackbar("Entry saved")
            viewModel.consumeSaved()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        ScreenScaffold(
            title = "Today",
            subtitle = LocalDate.now().format(TODAY_TITLE_FORMAT),
            content = {
                TodayHero(state = state)
                Spacer(Modifier.height(16.dp))

                SectionCard(title = "Check-in", icon = Icons.Filled.Star) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        MetricSlider(
                            label = "Mood",
                            valueText = MoodEntry.MOOD_LABELS[state.mood] ?: "",
                            value = state.mood.toFloat(),
                            range = -3f..3f,
                            steps = 5,
                            accent = MoodPalette.accent(state.mood),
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
                            valueText = buildString {
                                append(String.format(Locale.getDefault(), "%.1f h", state.sleepHours))
                                if (state.sleepFromDevice) append(" · device")
                            },
                            value = state.sleepHours,
                            range = 0f..14f,
                            steps = 27,
                            onValueChange = { value -> viewModel.update { it.copy(sleepHours = value, sleepFromDevice = false) } },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))

                if (activeMedications.isNotEmpty()) {
                    SectionCard(title = "Medications", icon = Icons.Filled.Notifications) {
                        activeMedications.forEachIndexed { index, med ->
                            val taken = medLogsToday.firstOrNull { it.medicationId == med.id }?.taken == true
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            ) {
                                Checkbox(checked = taken, onCheckedChange = { viewModel.setMedicationTaken(med.id, it) })
                                Column(Modifier.weight(1f)) {
                                    Text(med.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    val detail = listOf(med.dose, med.schedule).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (detail.isNotBlank()) {
                                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            if (index < activeMedications.lastIndex) {
                                Spacer(Modifier.height(4.dp))
                                RowDivider()
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                if (activeWarnings.isNotEmpty()) {
                    SectionCard(title = "Warning signs", icon = Icons.Filled.Warning) {
                        val warningList = activeWarnings.toList()
                        warningList.forEachIndexed { index, sign ->
                            val on = warningIdsToday.contains(sign.id)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Checkbox(checked = on, onCheckedChange = { viewModel.setWarningActive(sign.id, it) })
                                Text(sign.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                            if (index < warningList.size - 1) {
                                Spacer(Modifier.height(4.dp))
                                RowDivider()
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                val activityTags = activeTags.filter { it.kind != ActivityTag.KIND_SUBSTANCE }
                val substanceTags = activeTags.filter { it.kind == ActivityTag.KIND_SUBSTANCE }

                if (activityTags.isNotEmpty()) {
                    SectionCard(title = "What shaped today", icon = Icons.Filled.Face) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            activityTags.forEach { tag ->
                                val on = tagIdsToday.contains(tag.id)
                                TagPill(
                                    text = tag.name,
                                    selected = on,
                                    onClick = { viewModel.setTagActive(tag.id, !on) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                if (substanceTags.isNotEmpty()) {
                    SectionCard(title = "Substances") {
                        substanceTags.forEachIndexed { index, tag ->
                            val amount = substanceToday[tag.id] ?: 0.0
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(tag.name, style = MaterialTheme.typography.bodyMedium)
                                    if (tag.unit.isNotBlank()) {
                                        Text(tag.unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { viewModel.setSubstanceAmount(tag.id, (amount - 1.0).coerceAtLeast(0.0)) }) {
                                    Text("−", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Text(
                                    text = if (amount == amount.toLong().toDouble()) "${amount.toLong()}"
                                    else String.format(Locale.getDefault(), "%.1f", amount),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(44.dp),
                                )
                                IconButton(onClick = { viewModel.setSubstanceAmount(tag.id, (amount + 1.0).coerceAtMost(50.0)) }) {
                                    Text("+", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            if (index < substanceTags.lastIndex) RowDivider()
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                SectionCard(title = "Notes", icon = Icons.Filled.Create) {
                    OutlinedTextField(
                        value = state.note,
                        onValueChange = { value -> viewModel.update { it.copy(note = value) } },
                        placeholder = { Text("Anything worth remembering about today") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        shape = MaterialTheme.shapes.medium,
                    )
                }

                Spacer(Modifier.height(20.dp))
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
            }
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

@Composable
private fun TodayHero(state: TodayUiState) {
    val accent = MoodPalette.accent(state.mood)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (state.hasEntry) "Today's check-in" else "How are you feeling?",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f),
            ) {
                Text(
                    text = MoodEntry.MOOD_LABELS[state.mood] ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HeroStat("Sleep", String.format(Locale.getDefault(), "%.1f h", state.sleepHours), Modifier.weight(1f))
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
            Surface(shape = CircleShape, color = accent.copy(alpha = 0.12f)) {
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
