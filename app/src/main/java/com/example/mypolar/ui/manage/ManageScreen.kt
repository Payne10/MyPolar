package com.example.mypolar.ui.manage

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.example.mypolar.data.Medication
import com.example.mypolar.data.ReminderSettings
import com.example.mypolar.data.SafetyPlan
import com.example.mypolar.data.WarningSign
import com.example.mypolar.reminders.Reminders

@Composable
fun ManageScreen(
    modifier: Modifier = Modifier,
    viewModel: ManageViewModel = viewModel(),
) {
    val medications by viewModel.medications.collectAsState(initial = emptyList())
    val warnings by viewModel.warnings.collectAsState(initial = emptyList())
    val tags by viewModel.tags.collectAsState(initial = emptyList())
    val safetyPlan by viewModel.safetyPlan.collectAsState()
    val settings by viewModel.settings.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Manage", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Medications, reminders, safety plan, and your data.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        MedicationsSection(medications, viewModel)
        WarningSignsSection(warnings, viewModel)
        TagsSection(tags, viewModel)
        RemindersSection(settings, viewModel)
        SafetyPlanSection(safetyPlan ?: SafetyPlan(), viewModel)
        BackupSection(viewModel)
        CrisisSection()

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MedicationsSection(medications: List<Medication>, vm: ManageViewModel) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Medications", "Track what you take and log it each day.")

            medications.forEach { med ->
                MedicationRow(med, vm)
                HorizontalDivider()
            }

            var name by remember { mutableStateOf("") }
            var dose by remember { mutableStateOf("") }
            var schedule by remember { mutableStateOf("") }

            Text("Add medication", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = dose, onValueChange = { dose = it }, label = { Text("Dose") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(value = schedule, onValueChange = { schedule = it }, label = { Text("Schedule") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            Button(
                onClick = { vm.addMedication(name, dose, schedule); name = ""; dose = ""; schedule = "" },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Add") }
        }
    }
}

@Composable
private fun MedicationRow(med: Medication, vm: ManageViewModel) {
    var name by remember(med.id) { mutableStateOf(med.name) }
    var dose by remember(med.id) { mutableStateOf(med.dose) }
    var reminderOn by remember(med.id) { mutableStateOf(med.reminderEnabled) }
    var hour by remember(med.id) { mutableStateOf((med.reminderMinutes ?: 480) / 60) }
    var minute by remember(med.id) { mutableStateOf((med.reminderMinutes ?: 480) % 60) }
    var showStop by remember(med.id) { mutableStateOf(false) }

    fun current() = med.copy(
        name = name.trim(),
        dose = dose.trim(),
        active = med.active,
        reminderEnabled = reminderOn,
        reminderMinutes = if (reminderOn) hour * 60 + minute else null,
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = dose, onValueChange = { dose = it }, label = { Text("Dose") }, singleLine = true, modifier = Modifier.weight(1f))
            if (showStop) {
                AlertDialog(
                    onDismissRequest = { showStop = false },
                    title = { Text("Stop this medication?") },
                    text = { Text("This hides the medication from adherence charts but keeps its history. Continue?") },
                    confirmButton = {
                        TextButton(onClick = { showStop = false; vm.setMedicationActive(med, false) }) { Text("Stop", color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = { TextButton(onClick = { showStop = false }) { Text("Cancel") } },
                )
            } else {
                TextButton(onClick = { showStop = true }) { Text("Remove") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Reminder", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = reminderOn, onCheckedChange = { reminderOn = it; vm.updateMedication(current().copy(reminderEnabled = it)) })
        }
        if (reminderOn) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TimeField("h", hour, 0, 23) { hour = it; vm.updateMedication(current()) }
                Text(":", style = MaterialTheme.typography.titleMedium)
                TimeField("m", minute, 0, 59) { minute = it; vm.updateMedication(current()) }
            }
        }
        Button(onClick = { vm.updateMedication(current()) }, modifier = Modifier.fillMaxWidth()) { Text("Save medication") }
    }
}

@Composable
private fun TimeField(label: String, value: Int, min: Int, max: Int, onValueChange: (Int) -> Unit) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { s -> onValueChange((s.filter(Char::isDigit).toIntOrNull() ?: 0).coerceIn(min, max)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.size(width = 90.dp, height = 56.dp),
        singleLine = true,
    )
}

@Composable
private fun WarningSignsSection(warnings: List<WarningSign>, vm: ManageViewModel) {
    var newText by remember { mutableStateOf("") }
    var newKind by remember { mutableStateOf("BOTH") }
    var showDelete by remember { mutableStateOf<Long?>(null) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Warning signs", "Your personal early-warning signs. Checked on the Today screen.")
            warnings.forEach { sign ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(sign.text, style = MaterialTheme.typography.bodyLarge) }
                    Text(sign.kind.lowercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (showDelete == sign.id) {
                        AlertDialog(
                            onDismissRequest = { showDelete = null },
                            title = { Text("Remove warning sign?") },
                            text = { Text("This permanently deletes this warning sign.") },
                            confirmButton = {
                                TextButton(onClick = { vm.deleteWarning(sign.id); showDelete = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                            },
                            dismissButton = { TextButton(onClick = { showDelete = null }) { Text("Cancel") } },
                        )
                    } else {
                        TextButton(onClick = { showDelete = sign.id }) { Text("Remove") }
                    }
                }
            }

            OutlinedTextField(value = newText, onValueChange = { newText = it }, label = { Text("e.g. Sleeping 2h less than usual") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("BOTH", "MANIA", "DEPRESSION").forEach { k ->
                    FilterChip(selected = newKind == k, onClick = { newKind = k }, label = { Text(k.lowercase()) })
                }
            }
            Button(onClick = { vm.addWarning(newText, newKind); newText = "" }, modifier = Modifier.fillMaxWidth()) { Text("Add") }
        }
    }
}

@Composable
private fun TagsSection(tags: List<com.example.mypolar.data.ActivityTag>, vm: ManageViewModel) {
    var newName by remember { mutableStateOf("") }
    var showDelete by remember { mutableStateOf<Long?>(null) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Activity tags", "Tag days (e.g. exercise, alcohol, social). Insights correlates them with mood.")
            var tagIdToDelete by remember { mutableStateOf<Long?>(null) }

            Row(verticalAlignment = Alignment.CenterVertically) {
                tags.forEach { tag ->
                    FilterChip(selected = true, onClick = {}, label = { Text(tag.name) })
                }
            }
            tags.forEach { tag ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tag.name, Modifier.weight(1f))
                    if (showDelete == tag.id) {
                        AlertDialog(
                            onDismissRequest = { showDelete = null },
                            title = { Text("Remove tag?") },
                            text = { Text("This permanently deletes this tag.") },
                            confirmButton = {
                                TextButton(onClick = { vm.deleteTag(tag.id); showDelete = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                            },
                            dismissButton = { TextButton(onClick = { showDelete = null }) { Text("Cancel") } },
                        )
                    } else {
                        TextButton(onClick = { showDelete = tag.id }) { Text("Remove") }
                    }
                }
            }

            OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("e.g. Exercise") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(onClick = { vm.addTag(newName); newName = "" }, modifier = Modifier.fillMaxWidth()) { Text("Add") }
        }
    }
}

@Composable
private fun RemindersSection(settings: ReminderSettings?, vm: ManageViewModel) {
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val enabled = settings?.dailyLogEnabled ?: false
    val minutes = settings?.dailyLogMinutes ?: 21 * 60
    var hour by remember(settings?.dailyLogMinutes) { mutableStateOf(minutes / 60) }
    var minute by remember(settings?.dailyLogMinutes) { mutableStateOf(minutes % 60) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Reminders", "A daily nudge to log. Medication reminders are set per medication above.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily logging reminder", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = enabled, onCheckedChange = { on -> vm.setDailyLogReminder(on, hour * 60 + minute); if (on) requestNotificationPermission() })
            }
            if (enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TimeField("h", hour, 0, 23) { hour = it }
                    Text(":", style = MaterialTheme.typography.titleMedium)
                    TimeField("m", minute, 0, 59) { minute = it }
                    Button(onClick = { vm.setDailyLogReminder(true, hour * 60 + minute) }) { Text("Set") }
                }
            }
            Text("Notifications require the notification permission. If nothing appears, check Settings > Apps > MyPolar > Notifications.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!Reminders.canScheduleExactAlarms(context)) {
                Text(
                    "Exact medication alarms are not allowed by the system, so medication reminders may be delayed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = android.net.Uri.parse("package:${context.packageName}")
                            }
                        )
                    }) { Text("Allow exact alarms") }
                }
            }
        }
    }
}

@Composable
private fun SafetyPlanSection(initial: SafetyPlan, vm: ManageViewModel) {
    var reasons by remember(initial) { mutableStateOf(initial.reasonsForLiving) }
    var warn by remember(initial) { mutableStateOf(initial.personalWarningSigns) }
    var coping by remember(initial) { mutableStateOf(initial.copingStrategies) }
    var people by remember(initial) { mutableStateOf(initial.peopleToContact) }
    var professional by remember(initial) { mutableStateOf(initial.professionalContact) }
    var emergency by remember(initial) { mutableStateOf(initial.emergencyNumber) }
    var hospital by remember(initial) { mutableStateOf(initial.hospital) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Safety plan", "Your own crisis plan. Always reachable on the Safety tab.")

            LabeledArea("Reasons for living", reasons) { reasons = it }
            LabeledArea("My personal warning signs", warn) { warn = it }
            LabeledArea("What helps me cope", coping) { coping = it }
            LabeledArea("People to contact", people) { people = it }
            LabeledArea("Professional contact (therapist / psychiatrist)", professional) { professional = it }
            LabeledArea("Emergency number", emergency) { emergency = it }
            LabeledArea("Hospital / crisis service", hospital) { hospital = it }

            Button(
                onClick = {
                    vm.saveSafetyPlan(
                        SafetyPlan(
                            reasonsForLiving = reasons,
                            personalWarningSigns = warn,
                            copingStrategies = coping,
                            peopleToContact = people,
                            professionalContact = professional,
                            emergencyNumber = emergency,
                            hospital = hospital,
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save safety plan") }
        }
    }
}

@Composable
private fun LabeledArea(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
}


@Composable
private fun BackupSection(vm: ManageViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var showDelete by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var exportConfirm by remember { mutableStateOf("") }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var pendingRestoreEncrypted by remember { mutableStateOf(false) }
    var restorePassphrase by remember { mutableStateOf("") }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var loadDemo by remember { mutableStateOf(false) }
    val exportPassphraseRef = androidx.compose.runtime.rememberUpdatedState(exportPassphrase)

    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) {
            exportPassphrase = ""
            exportConfirm = ""
            return@rememberLauncherForActivityResult
        }
        val pw = exportPassphraseRef.value.takeIf { it.isNotBlank() }
        scope.launch {
            try {
                val json = vm.backupJson(pw)
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                status = if (pw == null) "Backup saved." else "Encrypted backup saved."
            } catch (t: Throwable) {
                status = "Backup failed: ${t.message}"
            } finally {
                exportPassphrase = ""
                exportConfirm = ""
            }
        }
    }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (json == null) {
                    status = "Could not read file."
                } else {
                    pendingRestoreJson = json
                    pendingRestoreEncrypted = vm.isBackupEncrypted(json)
                    restorePassphrase = ""
                    restoreError = null
                }
            } catch (t: Throwable) { status = "Restore failed: ${t.message}" }
        }
    }

    if (showExportDialog) {
        val mismatch = exportPassphrase.isNotBlank() && exportPassphrase != exportConfirm
        AlertDialog(
            onDismissRequest = { showExportDialog = false; exportPassphrase = ""; exportConfirm = "" },
            title = { Text("Back up data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Optionally protect the backup with a passphrase.")
                    OutlinedTextField(
                        value = exportPassphrase,
                        onValueChange = { exportPassphrase = it },
                        label = { Text("Passphrase (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (exportPassphrase.isNotBlank()) {
                        OutlinedTextField(
                            value = exportConfirm,
                            onValueChange = { exportConfirm = it },
                            label = { Text("Confirm passphrase") },
                            singleLine = true,
                            isError = mismatch,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (mismatch) {
                                "Passphrases do not match."
                            } else {
                                "There is no recovery. Without this passphrase the backup cannot be opened."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (mismatch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !mismatch,
                    onClick = {
                        showExportDialog = false
                        createDoc.launch("mypolar-backup.json")
                    },
                ) { Text(if (exportPassphrase.isBlank()) "Back up unencrypted" else "Encrypt & back up") }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false; exportPassphrase = ""; exportConfirm = "" }) { Text("Cancel") }
            },
        )
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null; pendingRestoreEncrypted = false; restorePassphrase = ""; restoreError = null },
            title = { Text(if (pendingRestoreEncrypted) "Encrypted backup" else "Restore backup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (pendingRestoreEncrypted) "Enter the passphrase used when this backup was created."
                        else "This will replace your current data with the backup. Keep a backup first if needed."
                    )
                    if (pendingRestoreEncrypted) {
                        OutlinedTextField(
                            value = restorePassphrase,
                            onValueChange = { restorePassphrase = it },
                            label = { Text("Passphrase") },
                            singleLine = true,
                            isError = restoreError != null,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    restoreError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !pendingRestoreEncrypted || restorePassphrase.isNotBlank(),
                    onClick = {
                        val json = pendingRestoreJson ?: return@TextButton
                        val pw = restorePassphrase.takeIf { pendingRestoreEncrypted }
                        scope.launch {
                            try {
                                vm.restoreJson(json, pw)
                                pendingRestoreJson = null
                                pendingRestoreEncrypted = false
                                restorePassphrase = ""
                                restoreError = null
                                status = "Restored."
                            } catch (t: Throwable) {
                                restoreError = t.message ?: "Could not restore this backup."
                            }
                        }
                    },
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null; pendingRestoreEncrypted = false; restorePassphrase = ""; restoreError = null }) { Text("Cancel") }
            },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete all data?") },
            text = { Text("This permanently deletes your mood entries, medications, tags, warning signs, safety plan, settings, and any cached export files from this device. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteAllData()
                        showDelete = false
                        status = "All data deleted."
                    },
                ) { Text("Delete everything", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } },
        )
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Backup & restore", "Export everything to a JSON file you keep. Nothing leaves your device unless you share it.")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { showExportDialog = true }, modifier = Modifier.weight(1f)) { Text("Back up") }
                Button(onClick = { openDoc.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) { Text("Restore") }
            }
            if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Restore replaces current data. Keep a backup first. Backups can be optionally encrypted with a passphrase.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            HorizontalDivider()
            Text("Demo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Replace everything with 6 months of sample mood/sleep/medication data to explore trends.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { loadDemo = true }, modifier = Modifier.fillMaxWidth()) { Text("Load 6 months demo data") }

            HorizontalDivider()
            Text("Delete all data", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
            Text("Permanently remove everything from this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = { showDelete = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
            ) { Text("Delete all data") }
        }
    }

    if (loadDemo) {
        AlertDialog(
            onDismissRequest = { loadDemo = false },
            title = { Text("Load demo data?") },
            text = { Text("This replaces ALL of your current mood entries and medications with 6 months of sample data. Your real data will be lost.") },
            confirmButton = {
                TextButton(onClick = { loadDemo = false; vm.loadDemoData(); status = "Loaded 6 months of demo data." }) { Text("Load demo data") }
            },
            dismissButton = { TextButton(onClick = { loadDemo = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CrisisSection() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("Crisis resources", "Includes your local number in Safety. These hotlines work without an account.")
            CrisisLine.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

private val CrisisLine = listOf(
    "US & Canada: 988 (Suicide & Crisis Lifeline) — call or text",
    "UK: 116 123 (Samaritans, free 24/7); 111 non-emergency",
    "Australia: 1300 790 467 (Lifeline)",
    "Emergency services: 911 / 999 / 112",
    "Add your local crisis line in the safety plan above.",
)
