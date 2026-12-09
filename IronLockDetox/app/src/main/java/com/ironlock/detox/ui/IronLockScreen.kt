package com.ironlock.detox.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironlock.detox.data.LockOptions
import com.ironlock.detox.data.LockSnapshot
import com.ironlock.detox.domain.AppEntry
import com.ironlock.detox.domain.TimerMath

data class UiHealthState(
    val isDeviceOwner: Boolean,
    val isDeviceAdmin: Boolean,
    val isAccessibilityEnabled: Boolean,
    val isBatteryUnrestricted: Boolean,
    val needsNotificationPermission: Boolean
)

private data class DurationPreset(val label: String, val durationMs: Long)

private val DURATION_PRESETS = listOf(
    DurationPreset("1h", 3_600_000L),
    DurationPreset("6h", 6 * 3_600_000L),
    DurationPreset("24h", 86_400_000L),
    DurationPreset("3d", 3 * 86_400_000L),
    DurationPreset("7d", 7 * 86_400_000L),
    DurationPreset("14d", 14 * 86_400_000L),
    DurationPreset("30d", 30 * 86_400_000L)
)

@Composable
fun IronLockScreen(
    snapshot: LockSnapshot,
    health: UiHealthState,
    installedApps: List<AppEntry>,
    onSaveDraft: (Set<String>, LockOptions) -> Unit,
    onStartLock: (Set<String>, Long, LockOptions) -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestBattery: () -> Unit,
    onRequestAdmin: () -> Unit,
    onRequestNotification: () -> Unit,
    onReleaseDeviceOwner: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (snapshot.isLocked) {
            LockedCountdownView(
                modifier = Modifier.padding(innerPadding),
                snapshot = snapshot,
                health = health,
                installedApps = installedApps
            )
        } else {
            UnlockedSetupView(
                modifier = Modifier.padding(innerPadding),
                snapshot = snapshot,
                health = health,
                installedApps = installedApps,
                onSaveDraft = onSaveDraft,
                onStartLock = onStartLock,
                onOpenAccessibility = onOpenAccessibility,
                onRequestBattery = onRequestBattery,
                onRequestAdmin = onRequestAdmin,
                onRequestNotification = onRequestNotification,
                onReleaseDeviceOwner = onReleaseDeviceOwner
            )
        }
    }
}

@Composable
private fun LockedCountdownView(
    modifier: Modifier,
    snapshot: LockSnapshot,
    health: UiHealthState,
    installedApps: List<AppEntry>
) {
    val labelMap = remember(installedApps) {
        installedApps.associate { it.packageName to it.label }
    }
    val progress = if (snapshot.durationMs > 0L) {
        (snapshot.accumulatedElapsedMs.toFloat() / snapshot.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "LOCK ACTIVE — NO EARLY EXIT",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = TimerMath.formatRemaining(snapshot.remainingMs),
                        fontSize = 36.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Selected apps will unlock automatically when the timer reaches 00:00:00.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Active Anti-Bypass Layers", fontWeight = FontWeight.Bold)
                    StatusRow("Device Owner Enforcement", health.isDeviceOwner)
                    StatusRow("System Clock Locked", health.isDeviceOwner)
                    StatusRow("Safe Mode Blocked", health.isDeviceOwner && snapshot.options.blockSafeMode)
                    StatusRow("New Installs Blocked", health.isDeviceOwner && snapshot.options.blockNewInstalls)
                    StatusRow("Accessibility Settings Guard", health.isAccessibilityEnabled && snapshot.options.blockSettingsTampering)
                }
            }
        }

        item {
            Text(
                text = "Locked Apps (${snapshot.blockedPackages.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(snapshot.blockedPackages.sorted()) { pkg ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(labelMap[pkg] ?: pkg, fontWeight = FontWeight.Medium)
                        Text(
                            pkg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnlockedSetupView(
    modifier: Modifier,
    snapshot: LockSnapshot,
    health: UiHealthState,
    installedApps: List<AppEntry>,
    onSaveDraft: (Set<String>, LockOptions) -> Unit,
    onStartLock: (Set<String>, Long, LockOptions) -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestBattery: () -> Unit,
    onRequestAdmin: () -> Unit,
    onRequestNotification: () -> Unit,
    onReleaseDeviceOwner: () -> Unit
) {
    var selectedPackages by remember(snapshot.blockedPackages) {
        mutableStateOf(snapshot.blockedPackages)
    }
    var options by remember(snapshot.options) {
        mutableStateOf(snapshot.options)
    }
    var selectedDurationMs by remember { mutableLongStateOf(86_400_000L) }
    var customHoursText by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var showReleaseOwnerDialog by remember { mutableStateOf(false) }

    val filteredApps = remember(installedApps, searchQuery, selectedPackages) {
        val q = searchQuery.trim().lowercase()
        installedApps
            .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
            .sortedWith(compareByDescending<AppEntry> { it.packageName in selectedPackages }.thenByDescending { it.isBrowserOrSocialHint }.thenBy { it.label.lowercase() })
    }

    val effectiveDurationMs = customHoursText.toLongOrNull()?.let { hours ->
        if (hours > 0) hours * 3_600_000L else null
    } ?: selectedDurationMs

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "IronLock Detox",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (health.isDeviceOwner) "Device Owner Active (Unbreakable)" else "Device Owner Not Set Yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (health.isDeviceOwner) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (!health.isDeviceOwner) {
            item {
                DeviceOwnerSetupBanner(
                    isAdmin = health.isDeviceAdmin,
                    onRequestAdmin = onRequestAdmin
                )
            }
        }

        item {
            ProtectionChecklistCard(
                health = health,
                onOpenAccessibility = onOpenAccessibility,
                onRequestBattery = onRequestBattery,
                onRequestNotification = onRequestNotification
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("1. Fixed Lock Timer", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DURATION_PRESETS.forEach { preset ->
                            val selected = customHoursText.isBlank() && selectedDurationMs == preset.durationMs
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    customHoursText = ""
                                    selectedDurationMs = preset.durationMs
                                },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customHoursText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() } && input.length <= 4) {
                                customHoursText = input
                            }
                        },
                        label = { Text("Or custom hours (e.g. 48)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("2. Strictness Rules", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OptionSwitchRow(
                        title = "Block Safe Mode",
                        subtitle = "Stops booting into Safe Mode to bypass locks",
                        checked = options.blockSafeMode
                    ) {
                        options = options.copy(blockSafeMode = it)
                        onSaveDraft(selectedPackages, options)
                    }
                    OptionSwitchRow(
                        title = "Block New App Installs & Sideloading",
                        subtitle = "Stops downloading another browser during the lock",
                        checked = options.blockNewInstalls
                    ) {
                        options = options.copy(blockNewInstalls = it)
                        onSaveDraft(selectedPackages, options)
                    }
                    OptionSwitchRow(
                        title = "Guard Settings Pages",
                        subtitle = "Blocks tampering with Accessibility, Admin, or Date/Time",
                        checked = options.blockSettingsTampering
                    ) {
                        options = options.copy(blockSettingsTampering = it)
                        onSaveDraft(selectedPackages, options)
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "3. Apps to Lock (${selectedPackages.size} selected)",
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        val triggers = installedApps
                            .filter { it.isBrowserOrSocialHint }
                            .map { it.packageName }
                            .toSet()
                        selectedPackages = selectedPackages + triggers
                        onSaveDraft(selectedPackages, options)
                    }) {
                        Text("+ Browsers & Social")
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Search installed apps...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(filteredApps, key = { it.packageName }) { app ->
            val checked = app.packageName in selectedPackages
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        selectedPackages = if (checked) {
                            selectedPackages - app.packageName
                        } else {
                            selectedPackages + app.packageName
                        }
                        onSaveDraft(selectedPackages, options)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            selectedPackages = if (isChecked) {
                                selectedPackages + app.packageName
                            } else {
                                selectedPackages - app.packageName
                            }
                            onSaveDraft(selectedPackages, options)
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, fontWeight = FontWeight.Medium)
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { showConfirmDialog = true },
                enabled = selectedPackages.isNotEmpty() && effectiveDurationMs >= 60_000L,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "START UNBREAKABLE LOCK (${TimerMath.formatRemaining(effectiveDurationMs)})",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (health.isDeviceOwner) {
            item {
                TextButton(
                    onClick = { showReleaseOwnerDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Release Device Owner (Allow Uninstall)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Confirm Unbreakable Lock") },
            text = {
                Text(
                    "You are locking ${selectedPackages.size} app(s) for ${TimerMath.formatRemaining(effectiveDurationMs)}.\n\n" +
                        "There is NO cancel button and NO way to unlock early until the countdown reaches zero."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onStartLock(selectedPackages, effectiveDurationMs, options)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Lock Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showReleaseOwnerDialog) {
        AlertDialog(
            onDismissRequest = { showReleaseOwnerDialog = false },
            title = { Text("Release Device Owner?") },
            text = {
                Text("This removes Device Owner protection so you can uninstall IronLock. You will need ADB from a PC to re-enable Device Owner later.")
            },
            confirmButton = {
                Button(onClick = {
                    showReleaseOwnerDialog = false
                    onReleaseDeviceOwner()
                }) {
                    Text("Release")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReleaseOwnerDialog = false }) {
                    Text("Keep Protection")
                }
            }
        )
    }
}

@Composable
private fun DeviceOwnerSetupBanner(
    isAdmin: Boolean,
    onRequestAdmin: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val adbCommand = "adb shell dpm set-device-owner com.ironlock.detox/.admin.IronLockDeviceAdminReceiver"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Enable Unbreakable Mode (One-Time ADB)", fontWeight = FontWeight.Bold)
            }
            Text(
                text = "For true OS-level suspension, Safe Mode blocking, and uninstall lock, run this once from your PC with USB Debugging on (temporarily remove Google/work accounts if Android asks, then sign back in):",
                style = MaterialTheme.typography.bodySmall
            )
            Surface(
                color = MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = adbCommand,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(adbCommand)) }) {
                    Text("Copy ADB Command")
                }
                if (!isAdmin) {
                    OutlinedButton(onClick = onRequestAdmin) {
                        Text("Enable Basic Admin")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtectionChecklistCard(
    health: UiHealthState,
    onOpenAccessibility: () -> Unit,
    onRequestBattery: () -> Unit,
    onRequestNotification: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Permissions & Reliability", fontWeight = FontWeight.Bold)
            ActionCheckRow(
                label = "Accessibility Guard",
                ok = health.isAccessibilityEnabled,
                actionLabel = "Enable",
                onAction = onOpenAccessibility
            )
            ActionCheckRow(
                label = "Unrestricted Battery",
                ok = health.isBatteryUnrestricted,
                actionLabel = "Allow",
                onAction = onRequestBattery
            )
            if (health.needsNotificationPermission) {
                ActionCheckRow(
                    label = "Timer Notification",
                    ok = false,
                    actionLabel = "Grant",
                    onAction = onRequestNotification
                )
            }
        }
    }
}

@Composable
private fun ActionCheckRow(
    label: String,
    ok: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        StatusRow(label, ok)
        if (!ok) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (active) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun OptionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    }
}
