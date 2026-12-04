package io.github.payne10.mypolar.ui.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.payne10.mypolar.data.SafetyPlan
import io.github.payne10.mypolar.ui.components.EmptyState
import io.github.payne10.mypolar.ui.components.RowDivider
import io.github.payne10.mypolar.ui.components.SectionCard
import io.github.payne10.mypolar.ui.components.SectionLabel
import io.github.payne10.mypolar.ui.components.SettingRow
import io.github.payne10.mypolar.ui.components.ScreenScaffold
import io.github.payne10.mypolar.ui.manage.ManageViewModel

private const val FIND_A_HELPLINE_URL = "https://findahelpline.com"

@Composable
fun SafetyScreen(
    modifier: Modifier = Modifier,
    viewModel: ManageViewModel = viewModel(),
) {
    val plan by viewModel.safetyPlan.collectAsState()
    val context = LocalContext.current
    var showEditor by remember { mutableStateOf(false) }

    fun dial(number: String) {
        val digits = number.filter { it.isDigit() || it == '+' }
        if (digits.isEmpty()) return
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
    }

    fun openLink(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    ScreenScaffold(title = "Safety", modifier = modifier) {
        // Emergency action first.
        SectionCard(
            title = "Emergency",
            icon = Icons.Filled.Phone,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "If you are in immediate danger, call emergency services. You don't have to face this alone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                val localEmergency = plan?.emergencyNumber?.takeIf { it.isNotBlank() }?.trim()
                Button(
                    onClick = { dial(localEmergency ?: "112") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(
                        if (localEmergency.isNullOrBlank()) "Call emergency services (112)"
                        else "Call emergency ($localEmergency)"
                    )
                }
                plan?.professionalContact?.takeIf { it.isNotBlank() }?.let { contact ->
                    Text("Professional: $contact", style = MaterialTheme.typography.bodySmall)
                    val digits = contact.filter { it.isDigit() }
                    if (digits.length >= 5) {
                        OutlinedButton(onClick = { dial(digits) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Call professional contact")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        SectionCard(title = "Crisis lines", icon = Icons.Filled.Phone) {
            Text(
                "Free, confidential, 24/7. No app account needed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            SettingRow(
                icon = Icons.Filled.Phone,
                title = "US & Canada",
                subtitle = "988 — call or text",
                trailing = { TextButton(onClick = { dial("988") }) { Text("Call") } },
            )
            RowDivider()
            SettingRow(
                icon = Icons.Filled.Phone,
                title = "UK Samaritans",
                subtitle = "116 123 — free",
                trailing = { TextButton(onClick = { dial("116123") }) { Text("Call") } },
            )
            RowDivider()
            SettingRow(
                icon = Icons.Filled.Phone,
                title = "UK NHS",
                subtitle = "111 — non-emergency",
                trailing = { TextButton(onClick = { dial("111") }) { Text("Call") } },
            )
            RowDivider()
            SettingRow(
                icon = Icons.Filled.Phone,
                title = "Australia Lifeline",
                subtitle = "1300 790 467",
                trailing = { TextButton(onClick = { dial("1300790467") }) { Text("Call") } },
            )
            RowDivider()
            SettingRow(
                icon = Icons.Filled.Phone,
                title = "International",
                subtitle = "116 123 Samaritans · findahelpline.com",
                trailing = { TextButton(onClick = { openLink(FIND_A_HELPLINE_URL) }) { Text("Open") } },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Add your local number in Manage > Safety plan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))

        val current = plan
        if (current == null || current.isEntirelyBlank()) {
            SectionLabel(text = "Safety plan")
            EmptyState(
                icon = Icons.Filled.Info,
                title = "No safety plan yet",
                subtitle = "Write down your warning signs, coping strategies, people to call, and reasons to hold on.",
                action = {
                    Button(onClick = { showEditor = true }) { Text("Add plan") }
                },
            )
        } else {
            SectionLabel(
                text = "Safety plan",
                action = { TextButton(onClick = { showEditor = true }) { Text("Edit") } },
            )
            PlanSection("Reasons for living", current.reasonsForLiving)
            Spacer(Modifier.height(16.dp))
            PlanSection("My personal warning signs", current.personalWarningSigns)
            Spacer(Modifier.height(16.dp))
            PlanSection("What helps me cope", current.copingStrategies)
            Spacer(Modifier.height(16.dp))
            PlanSection("People to contact", current.peopleToContact)
            Spacer(Modifier.height(16.dp))
            PlanSection("Hospital / crisis service", current.hospital)
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "You deserve support. This app is a tracking tool, not a medical device. If you're in crisis, reach out to a person or service in real life.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showEditor) {
        SafetyPlanEditorDialog(
            plan = plan,
            onConfirm = { saved ->
                viewModel.saveSafetyPlan(saved)
                showEditor = false
            },
            onDismiss = { showEditor = false },
        )
    }
}

private fun SafetyPlan.isEntirelyBlank(): Boolean =
    listOf(
        reasonsForLiving,
        personalWarningSigns,
        copingStrategies,
        peopleToContact,
        professionalContact,
        emergencyNumber,
        hospital,
    ).all { it.isBlank() }

@Composable
private fun PlanSection(title: String, body: String) {
    SectionCard(title = title) {
        if (body.isBlank()) {
            Text(
                "Not set yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val lines = body.lineSequence().filter { it.isNotBlank() }.toList()
            lines.forEach { line ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(6.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun SafetyPlanEditorDialog(
    plan: SafetyPlan?,
    onConfirm: (SafetyPlan) -> Unit,
    onDismiss: () -> Unit,
) {
    var reasonsForLiving by remember { mutableStateOf(plan?.reasonsForLiving.orEmpty()) }
    var personalWarningSigns by remember { mutableStateOf(plan?.personalWarningSigns.orEmpty()) }
    var copingStrategies by remember { mutableStateOf(plan?.copingStrategies.orEmpty()) }
    var peopleToContact by remember { mutableStateOf(plan?.peopleToContact.orEmpty()) }
    var professionalContact by remember { mutableStateOf(plan?.professionalContact.orEmpty()) }
    var emergencyNumber by remember { mutableStateOf(plan?.emergencyNumber.orEmpty()) }
    var hospital by remember { mutableStateOf(plan?.hospital.orEmpty()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Safety plan",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                PlanField("Reasons for living", reasonsForLiving) { reasonsForLiving = it }
                PlanField("Personal warning signs", personalWarningSigns) { personalWarningSigns = it }
                PlanField("What helps me cope", copingStrategies) { copingStrategies = it }
                PlanField("People to contact", peopleToContact) { peopleToContact = it }
                PlanField("Professional contact", professionalContact) { professionalContact = it }
                PlanField("Emergency number", emergencyNumber) { emergencyNumber = it }
                PlanField("Hospital / crisis service", hospital) { hospital = it }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            onConfirm(
                                SafetyPlan(
                                    reasonsForLiving = reasonsForLiving.trim(),
                                    personalWarningSigns = personalWarningSigns.trim(),
                                    copingStrategies = copingStrategies.trim(),
                                    peopleToContact = peopleToContact.trim(),
                                    professionalContact = professionalContact.trim(),
                                    emergencyNumber = emergencyNumber.trim(),
                                    hospital = hospital.trim(),
                                )
                            )
                        },
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
        shape = MaterialTheme.shapes.medium,
    )
}
