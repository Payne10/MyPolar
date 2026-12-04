package io.github.payne10.mypolar.ui.manage

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.payne10.mypolar.data.health.HealthConnectService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import io.github.payne10.mypolar.data.ActivityTag
import io.github.payne10.mypolar.data.Medication
import io.github.payne10.mypolar.data.ReminderSettings
import io.github.payne10.mypolar.data.SafetyPlan
import io.github.payne10.mypolar.data.WarningSign
import io.github.payne10.mypolar.reminders.HealthSyncWorker
import io.github.payne10.mypolar.reminders.Reminders
import io.github.payne10.mypolar.ui.components.RowDivider
import io.github.payne10.mypolar.ui.components.SectionCard
import io.github.payne10.mypolar.ui.components.SectionGap
import io.github.payne10.mypolar.ui.components.ScreenScaffold
import io.github.payne10.mypolar.ui.components.SettingRow
import io.github.payne10.mypolar.ui.components.TagPill
import androidx.health.connect.client.PermissionController

@Composable
fun ManageScreen(
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    showSteps: Boolean,
    onShowStepsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ManageViewModel = viewModel(),
) {
    val medications by viewModel.medications.collectAsState(initial = emptyList())
    val warnings by viewModel.warnings.collectAsState(initial = emptyList())
    val tags by viewModel.tags.collectAsState(initial = emptyList())
    val safetyPlan by viewModel.safetyPlan.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var medDialog by remember { mutableStateOf<Medication?>(null) }
    var showAddWarning by remember { mutableStateOf(false) }
    var showAddTag by remember { mutableStateOf(false) }
    var warningToDelete by remember { mutableStateOf<WarningSign?>(null) }
    var tagToDelete by remember { mutableStateOf<ActivityTag?>(null) }

    ScreenScaffold(
        title = "Manage",
        subtitle = "Medications, reminders, safety plan, and your data.",
        modifier = modifier,
    ) {
        SectionCard(title = "Appearance", icon = Icons.Filled.Face) {
            SettingRow(
                title = "Material You colors",
                subtitle = "Match the app to your device wallpaper (Android 12+)",
                trailing = {
                    Switch(
                        checked = dynamicColor,
                        onCheckedChange = onDynamicColorChange,
                        enabled = Build.VERSION.SDK_INT >= 31,
                    )
                },
            )
            SettingRow(
                title = "Show steps in Insights",
                subtitle = "Daily step chart from Health Connect",
                trailing = {
                    Switch(checked = showSteps, onCheckedChange = onShowStepsChange)
                },
            )
        }
        Spacer(Modifier.height(SectionGap))

        HealthConnectSection(viewModel)
        Spacer(Modifier.height(SectionGap))

        SectionCard(
            title = "Medications",
            icon = Icons.Filled.Notifications,
            action = {
                TextButton(onClick = { medDialog = NEW_MEDICATION }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add medication")
                }
            },
        ) {
            if (medications.isEmpty()) {
                Text(
                    "No medications yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                medications.forEachIndexed { index, med ->
                    SettingRow(
                        title = med.name,
                        subtitle = medicationSummary(med),
                        trailing = {
                            IconButton(onClick = { medDialog = med }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${med.name}")
                            }
                        },
                    )
                    if (index < medications.lastIndex) RowDivider()
                }
            }
        }
        Spacer(Modifier.height(SectionGap))

        SectionCard(
            title = "Warning signs",
            icon = Icons.Filled.Warning,
            action = {
                TextButton(onClick = { showAddWarning = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            },
        ) {
            if (warnings.isEmpty()) {
                Text(
                    "No warning signs yet. They appear on the Today screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                warnings.forEachIndexed { index, sign ->
                    SettingRow(
                        title = sign.text,
                        subtitle = sign.kind.lowercase(),
                        trailing = {
                            IconButton(onClick = { warningToDelete = sign }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove ${sign.text}")
                            }
                        },
                    )
                    if (index < warnings.lastIndex) RowDivider()
                }
            }
        }
        Spacer(Modifier.height(SectionGap))

        SectionCard(
            title = "Tags",
            icon = Icons.Filled.Star,
            action = {
                TextButton(onClick = { showAddTag = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            },
        ) {
            if (tags.isEmpty()) {
                Text(
                    "No tags yet. Tag days (exercise, alcohol, social) to correlate them with mood.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                tags.forEachIndexed { index, tag ->
                    SettingRow(
                        title = tag.name,
                        trailing = {
                            IconButton(onClick = { tagToDelete = tag }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove ${tag.name}")
                            }
                        },
                    )
                    if (index < tags.lastIndex) RowDivider()
                }
            }
        }
        Spacer(Modifier.height(SectionGap))

        DataManagementSection(viewModel)
        Spacer(Modifier.height(SectionGap))

        RemindersSection(settings, viewModel)
        Spacer(Modifier.height(SectionGap))

        SafetyPlanSection(safetyPlan ?: SafetyPlan(), viewModel)
        Spacer(Modifier.height(SectionGap))

        CrisisSection()
    }

    if (medDialog != null) {
        MedicationDialog(med = medDialog?.takeUnless { it.id == -1L }, vm = viewModel, onDismiss = { medDialog = null })
    }
    if (showAddWarning) {
        WarningSignDialog(vm = viewModel, onDismiss = { showAddWarning = false })
    }
    if (showAddTag) {
        TagDialog(vm = viewModel, onDismiss = { showAddTag = false })
    }
    warningToDelete?.let { sign ->
        AlertDialog(
            onDismissRequest = { warningToDelete = null },
            title = { Text("Remove warning sign?") },
            text = { Text("This permanently deletes this warning sign.") },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            confirmButton = {
                TextButton(onClick = { viewModel.deleteWarning(sign.id); warningToDelete = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { warningToDelete = null }) { Text("Cancel") } },
        )
    }
    tagToDelete?.let { tag ->
        AlertDialog(
            onDismissRequest = { tagToDelete = null },
            title = { Text("Remove tag?") },
            text = { Text("This permanently deletes this tag.") },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            confirmButton = {
                TextButton(onClick = { viewModel.deleteTag(tag.id); tagToDelete = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { tagToDelete = null }) { Text("Cancel") } },
        )
    }
}

private fun medicationSummary(med: Medication): String =
    buildList {
        if (med.dose.isNotBlank()) add(med.dose)
        if (med.schedule.isNotBlank()) add(med.schedule)
        add(if (med.active) "Active" else "Inactive")
    }.joinToString(" · ")

@Composable
private fun MedicationDialog(
    med: Medication?,
    vm: ManageViewModel,
    onDismiss: () -> Unit,
) {
    var name by remember(med?.id) { mutableStateOf(med?.name.orEmpty()) }
    var dose by remember(med?.id) { mutableStateOf(med?.dose.orEmpty()) }
    var schedule by remember(med?.id) { mutableStateOf(med?.schedule.orEmpty()) }
    var reminderOn by remember(med?.id) { mutableStateOf(med?.reminderEnabled ?: false) }
    var reminderMin by remember(med?.id) { mutableStateOf(med?.reminderMinutes ?: 480) }

    var showStop by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    fun current() = (med ?: Medication(name = "")).copy(
        name = name.trim(),
        dose = dose.trim(),
        schedule = schedule.trim(),
        reminderMinutes = if (reminderOn) reminderMin else null,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (med == null) "Add medication" else "Edit medication") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val suggestions = remember(name) {
                    val q = name.trim()
                    if (q.isEmpty()) emptyList()
                    else DRUG_CATALOG.filter { it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true) }.take(8)
                }
                if (suggestions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestions.forEach { s ->
                            AssistChip(onClick = { name = s }, label = { Text(s) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dose,
                        onValueChange = { dose = it },
                        label = { Text("Dose") },
                        placeholder = { Text("e.g. 100 mg") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = schedule,
                        onValueChange = { schedule = it },
                        label = { Text("Schedule") },
                        placeholder = { Text("e.g. Morning, 2\u00d7 daily") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Reminder", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = reminderOn,
                        onCheckedChange = {
                            reminderOn = it
                            if (med != null) vm.updateMedication(current().copy(reminderEnabled = it))
                        },
                    )
                }
                if (reminderOn) {
                    Button(onClick = { showTimePicker = true }) {
                        Text(formatClock(reminderMin))
                    }
                }
                if (med != null) {
                    if (med.active) {
                        TextButton(onClick = { showStop = true }) {
                            Text("Stop medication", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        TextButton(onClick = { vm.setMedicationActive(med, true); onDismiss() }) {
                            Text("Restart medication")
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        confirmButton = {
            TextButton(onClick = {
                if (med == null) vm.addMedication(name, dose, schedule) else vm.updateMedication(current())
                onDismiss()
            }) { Text(if (med == null) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (showTimePicker) {
        TimePickerDialog(
            initialMinutes = reminderMin,
            onPick = { m ->
                reminderMin = m
                if (med != null) vm.updateMedication(current())
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
    if (showStop) {
        AlertDialog(
            onDismissRequest = { showStop = false },
            title = { Text("Stop this medication?") },
            text = { Text("This hides the medication from adherence charts but keeps its history. Continue?") },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            confirmButton = {
                TextButton(onClick = { showStop = false; onDismiss(); vm.setMedicationActive(med!!, false) }) {
                    Text("Stop", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showStop = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TimePickerDialog(
    initialMinutes: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reminder time") },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun formatClock(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)

@Composable
private fun WarningSignDialog(vm: ManageViewModel, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("BOTH") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add warning sign") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("e.g. Sleeping 2h less than usual") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BOTH", "MANIA", "DEPRESSION").forEach { k ->
                        TagPill(text = k.lowercase(), selected = kind == k, onClick = { kind = k })
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        confirmButton = {
            TextButton(onClick = { vm.addWarning(text, kind); onDismiss() }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TagDialog(vm: ManageViewModel, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var isSubstance by remember { mutableStateOf(false) }
    var unit by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add tag") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("e.g. Exercise") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isSubstance, onClick = { isSubstance = false }, label = { Text("Activity") })
                    FilterChip(selected = isSubstance, onClick = { isSubstance = true }, label = { Text("Substance") })
                }
                if (isSubstance) {
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit (e.g. units, g, cigarettes)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        confirmButton = {
            TextButton(onClick = { vm.addTag(name, isSubstance, unit); onDismiss() }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DataManagementSection(vm: ManageViewModel) {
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
    val exportPassphraseRef = rememberUpdatedState(exportPassphrase)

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

    SectionCard(title = "Backup & restore", icon = Icons.Filled.Lock) {
        SettingRow(
            title = "Export backup",
            subtitle = "Save everything to a JSON file, optionally encrypted with a passphrase.",
            onClick = { showExportDialog = true },
        )
        RowDivider()
        SettingRow(
            title = "Restore from backup",
            subtitle = "Replaces current data. Keep a backup first.",
            onClick = { openDoc.launch(arrayOf("application/json", "*/*")) },
        )
        if (status.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Nothing leaves your device unless you share it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(SectionGap))

    SectionCard(title = "Demo data", icon = Icons.Filled.Refresh) {
        SettingRow(
            title = "Load demo data",
            subtitle = "Replaces ALL current mood entries and medications with 6 months of sample data.",
            onClick = { loadDemo = true },
        )
    }
    Spacer(Modifier.height(SectionGap))

    SectionCard(
        title = "Danger zone",
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Text(
            "Permanently remove everything from this device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { showDelete = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        ) { Text("Delete all data") }
    }

    if (showExportDialog) {
        val mismatch = exportPassphrase.isNotBlank() && exportPassphrase != exportConfirm
        AlertDialog(
            onDismissRequest = { showExportDialog = false; exportPassphrase = ""; exportConfirm = "" },
            title = { Text("Back up data") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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

    if (loadDemo) {
        AlertDialog(
            onDismissRequest = { loadDemo = false },
            title = { Text("Load demo data?") },
            text = { Text("This replaces ALL of your current mood entries and medications with 6 months of sample data. Your real data will be lost.") },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            confirmButton = {
                TextButton(onClick = { loadDemo = false; vm.loadDemoData(); status = "Loaded 6 months of demo data." }) { Text("Load demo data") }
            },
            dismissButton = { TextButton(onClick = { loadDemo = false }) { Text("Cancel") } },
        )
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
    var showTimePicker by remember { mutableStateOf(false) }

    SectionCard(title = "Reminders", icon = Icons.Filled.Notifications) {
        SettingRow(
            title = "Daily logging reminder",
            subtitle = "A daily nudge to log. Medication reminders are set per medication.",
            trailing = {
                Switch(
                    checked = enabled,
                    onCheckedChange = { on ->
                        vm.setDailyLogReminder(on, minutes)
                        if (on) requestNotificationPermission()
                    },
                )
            },
        )
        if (enabled) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = { showTimePicker = true }) { Text(formatClock(minutes)) }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Notifications require the notification permission. If nothing appears, check Settings > Apps > MyPolar > Notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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

    if (showTimePicker) {
        TimePickerDialog(
            initialMinutes = minutes,
            onPick = { m ->
                vm.setDailyLogReminder(true, m)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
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

    SectionCard(title = "Safety plan", icon = Icons.Filled.Person) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Your own crisis plan. Always reachable on the Safety tab.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
    )
}

@Composable
private fun CrisisSection() {
    SectionCard(title = "Crisis resources", icon = Icons.Filled.Phone) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Includes your local number in Safety. These hotlines work without an account.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

/** Common medication names (generics + frequent brand names) offered as autocomplete suggestions. */
private val DRUG_CATALOG = listOf(
    // Mood stabilizers
    "Lithium", "Lamotrigine", "Valproic acid", "Sodium valproate", "Divalproex sodium",
    "Carbamazepine", "Oxcarbazepine",
    // Antipsychotics
    "Quetiapine", "Olanzapine", "Risperidone", "Aripiprazole", "Ziprasidone",
    "Lurasidone", "Cariprazine", "Paliperidone", "Clozapine", "Asenapine",
    // Antidepressants
    "Fluoxetine", "Sertraline", "Escitalopram", "Citalopram", "Paroxetine",
    "Venlafaxine", "Duloxetine", "Bupropion", "Mirtazapine", "Trazodone",
    "Amitriptyline", "Nortriptyline", "Doxepin", "Clomipramine", "Imipramine",
    // Anti-anxiety / sleep
    "Hydroxyzine", "Buspirone", "Alprazolam", "Lorazepam", "Clonazepam",
    "Diazepam", "Temazepam", "Zopiclone", "Zolpidem", "Eszopiclone",
    "Melatonin", "Ramelteon",
    // Other
    "Gabapentin", "Pregabalin", "Modafinil", "Methylphenidate", "Amphetamine",
    "Lisdexamfetamine", "Atomoxetine", "Propranolol", "Prednisone",
    "Testosterone", "Estradiol",
    // Brand names
    "Lithobid", "Lamictal", "Depakote", "Depakene", "Tegretol", "Trileptal",
    "Seroquel", "Zyprexa", "Risperdal", "Abilify", "Geodon", "Latuda",
    "Vraylar", "Invega", "Clozaril", "Saphris", "Prozac", "Zoloft",
    "Lexapro", "Celexa", "Paxil", "Effexor", "Cymbalta", "Wellbutrin",
    "Remeron", "Tryptanol", "Silenor", "Xanax", "Ativan", "Klonopin",
    "Valium", "Restoril", "Lunesta", "Ambien", "Neurontin", "Lyrica",
    "Provigil", "Ritalin", "Adderall", "Vyvanse", "Strattera",
)

/** Sentinel for the "add medication" dialog; `null` means the dialog is closed. */
private val NEW_MEDICATION = Medication(id = -1L, name = "")

@Composable
private fun HealthConnectSection(vm: ManageViewModel) {
    val context = LocalContext.current
    var status by remember { mutableStateOf<HealthConnectService.Status?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    val requestPermissions = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        if (HealthConnectService.isRequiredGranted(granted)) {
            HealthSyncWorker.ensureDailySchedule(context)
        }
        refresh++
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    LaunchedEffect(refresh) {
        status = withContext(Dispatchers.IO) { HealthConnectService.status(context) }
    }

    SectionCard(title = "Health Connect", icon = Icons.Filled.Favorite) {
        val s = status
        when {
            s == null -> {
                Text(
                    "Checking…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            s == HealthConnectService.Status.UNAVAILABLE -> {
                Text(
                    "Health Connect isn't available on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            s == HealthConnectService.Status.NOT_GRANTED -> {
                Text(
                    "Pull sleep and step data from your wearable automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { requestPermissions.launch(HealthConnectService.requiredPermissions()) },
                ) {
                    Text("Grant access")
                }
            }
            s == HealthConnectService.Status.GRANTED -> {
                Text(
                    "Connected. Sleep and steps sync automatically every few hours.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = { vm.syncHealthNow { message = it } }) {
                    Text("Sync now")
                }
            }
        }
        message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
