package com.example.mypolar.ui.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mypolar.data.SafetyPlan
import com.example.mypolar.ui.manage.ManageViewModel

private const val FIND_A_HELPLINE_URL = "https://findahelpline.com"

@Composable
fun SafetyScreen(
    modifier: Modifier = Modifier,
    viewModel: ManageViewModel = viewModel(),
) {
    val plan by viewModel.safetyPlan.collectAsState()
    val context = LocalContext.current

    fun dial(number: String) {
        val digits = number.filter { it.isDigit() || it == '+' }
        if (digits.isEmpty()) return
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
    }

    fun openLink(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Safety", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Your plan and support, always within reach.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Big emergency action first
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("If you need help now", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "If you are in immediate danger, call emergency services. You don't have to face this alone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                val localEmergency = plan?.emergencyNumber?.takeIf { it.isNotBlank() }?.trim()
                Button(
                    onClick = { dial(localEmergency ?: "112") },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (localEmergency.isNullOrBlank()) "Call emergency services (112)" else "Call emergency ($localEmergency)") }
                plan?.professionalContact?.takeIf { it.isNotBlank() }?.let { contact ->
                    Text("Professional: $contact", style = MaterialTheme.typography.bodySmall)
                    // If it looks like it contains a number, offer to dial
                    val digits = contact.filter { it.isDigit() }
                    if (digits.length >= 5) {
                        Button(onClick = { dial(digits) }, modifier = Modifier.fillMaxWidth()) { Text("Call professional contact") }
                    }
                }
            }
        }

        PlanCard("Reasons for living", plan?.reasonsForLiving)
        PlanCard("My personal warning signs", plan?.personalWarningSigns)
        PlanCard("What helps me cope", plan?.copingStrategies)
        PlanCard("People to contact", plan?.peopleToContact)
        PlanCard("Hospital / crisis service", plan?.hospital)

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Crisis lines", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Free, confidential, 24/7. No app account needed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CrisisLine("US & Canada", "988 — call or text", onClick = { dial("988") })
                CrisisLine("UK Samaritans", "116 123 — free", onClick = { dial("116123") })
                CrisisLine("UK NHS", "111 — non-emergency", onClick = { dial("111") })
                CrisisLine("Australia Lifeline", "1300 790 467", onClick = { dial("1300790467") })
                CrisisLine("International", "116 123 Samaritans · findahelpline.com", onClick = { openLink(FIND_A_HELPLINE_URL) })
                Text("Add your local number in Manage > Safety plan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Text(
            "You deserve support. This app is a tracking tool, not a medical device. If you're in crisis, reach out to a person or service in real life.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlanCard(title: String, body: String?) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (body.isNullOrBlank()) {
                Text("Not set yet. Add it in Manage.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun CrisisLine(name: String, number: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(name, style = MaterialTheme.typography.bodyMedium)
        androidx.compose.material3.TextButton(onClick = onClick) { Text(number) }
    }
}
