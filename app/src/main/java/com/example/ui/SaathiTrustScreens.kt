package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.config.SaathiConfig
import com.example.config.SaathiLanguage
import com.example.memory.MemoryFact
import com.example.memory.MedicineItem
import com.example.memory.PrivacyLedgerEntry
import com.example.memory.SaathiEventLog
import com.example.memory.TrustedPerson
import com.example.memory.UserProfile
import com.example.ui.theme.DeepTealSecondary
import com.example.ui.theme.MarigoldAccent
import com.example.ui.theme.SafeEmeraldGreen
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.ScamAlertRed

/**
 * 1. MemoryScreen:
 *    - Displays and edits local Android Keystore AES-GCM encrypted files:
 *      `memory/profile.json`, `memory/people.json`, `memory/medicines.json`, `memory/facts.json`
 *    - Add/Delete trusted family contacts ("Son: Rahul Sharma") and facts
 *    - "Export Memory JSON" and "Forget Everything" (wipes all memory & caches)
 */
@Composable
fun MemoryScreen(
    profile: UserProfile,
    people: List<TrustedPerson>,
    medicines: List<MedicineItem>,
    facts: List<MemoryFact>,
    onAddPerson: (String, String, String) -> Unit,
    onDeletePerson: (String) -> Unit,
    onAddFact: (String) -> Unit,
    onDeleteFact: (String) -> Unit,
    onExportJson: () -> String,
    onForgetEverything: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var newRelation by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newFactText by remember { mutableStateOf("") }
    var showConfirmWipeDialog by remember { mutableStateOf(false) }

    if (showConfirmWipeDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmWipeDialog = false },
            title = { Text("Forget Everything?") },
            text = {
                Text("This permanently deletes all encrypted files in memory/ (people, medicines, reminders, facts, events.log, summaries) and clears cache/tts/ and cache/docs/.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onForgetEverything()
                        showConfirmWipeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ScamAlertRed)
                ) {
                    Text("Yes, Forget Everything")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showConfirmWipeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeaderBar(
            title = "My Local Encrypted Memory",
            subtitle = "Stored on-device in memory/*.json (AES-GCM Android Keystore)",
            onBack = onBack
        )

        // Storage Architecture Summary Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = DeepTealSecondary,
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Encrypted Local Folder Tree (On-Phone Only)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MarigoldAccent
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• memory/profile.json • memory/people.json\n• memory/medicines.json • memory/reminders.json\n• memory/facts.json • memory/events.log\n• memory/summaries/ • cache/tts/ • cache/docs/",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Trusted Family Contacts (memory/people.json)
        Text(
            text = "1. Trusted Family & Contacts (memory/people.json)",
            style = MaterialTheme.typography.titleLarge
        )

        people.forEach { person ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = SaffronPrimary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "${person.relation}: ${person.name}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = person.phone,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    IconButton(onClick = { onDeletePerson(person.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete contact", tint = ScamAlertRed)
                    }
                }
            }
        }

        // Quick Add Trusted Person
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Add Trusted Family Contact:", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newRelation,
                        onValueChange = { newRelation = it },
                        label = { Text("Relation (e.g. Nephew)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Name") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = newPhone,
                    onValueChange = { newPhone = it },
                    label = { Text("Phone Number") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onAddPerson(newRelation.ifBlank { "Family" }, newName, newPhone.ifBlank { "+91 98000 00000" })
                            newRelation = ""
                            newName = ""
                            newPhone = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Trusted Contact")
                }
            }
        }

        // Facts & Preferences (memory/facts.json)
        Text(
            text = "2. Remembered Facts (memory/facts.json)",
            style = MaterialTheme.typography.titleLarge
        )

        facts.forEach { fact ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fact.text, style = MaterialTheme.typography.bodyLarge)
                        Text(fact.timestamp, style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = { onDeleteFact(fact.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete fact", tint = ScamAlertRed)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newFactText,
                onValueChange = { newFactText = it },
                label = { Text("Tell Saathi to remember a fact...") },
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (newFactText.isNotBlank()) {
                        onAddFact(newFactText)
                        newFactText = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeepTealSecondary),
                modifier = Modifier.height(56.dp)
            ) {
                Text("Save")
            }
        }

        // Export & Forget Everything buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ElevatedButton(
                onClick = {
                    val exported = onExportJson()
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, exported)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(share, "Export Saathi Memory"))
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("export_memory_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export JSON")
            }

            Button(
                onClick = { showConfirmWipeDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = ScamAlertRed),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("forget_everything_btn")
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Forget Everything")
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * 2. PrivacyLedgerScreen:
 *    - Lists every cloud request (provider, timestamp, purpose, latency, and what PII categories were redacted on-device)
 *    - Proves that nothing leaves the phone except redacted text to the AI service and speech audio after an explicit Orb tap.
 */
@Composable
fun PrivacyLedgerScreen(
    ledgerEntries: List<PrivacyLedgerEntry>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeaderBar(
            title = "Privacy & Redaction Ledger",
            subtitle = "Audit log of every AI/Speech request & on-device PII redaction",
            onBack = onBack
        )

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = SafeEmeraldGreen,
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "On-Device Redaction Guarantee",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Before any screen text or document snippet is sent to the cloud model, RedactionEngine strips all OTPs, UPI PINs, Aadhaar numbers, card numbers, CVVs, and phone numbers on-device.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        ledgerEntries.forEach { entry ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = entry.provider,
                            style = MaterialTheme.typography.titleMedium,
                            color = SaffronPrimary
                        )
                        Text(
                            text = "${entry.timestamp} • ${entry.latencyMs}ms",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Purpose: ${entry.purpose}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Redacted On-Device: ${entry.redactedItems.joinToString(", ")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SafeEmeraldGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * 3. ImpactScreen:
 *    - Computed directly from `memory/events.log`:
 *      - Scams Blocked
 *      - Tasks Done with Guidance
 *      - Documents Explained
 *      - Reminders Kept
 *      - Total Time Saved (minutes)
 */
@Composable
fun ImpactScreen(
    events: List<SaathiEventLog>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scamsBlocked = events.count { it.type == "SCAM_BLOCKED" }
    val tasksGuided = events.count { it.type == "TASK_GUIDED" }
    val docsExplained = events.count { it.type == "DOC_EXPLAINED" }
    val remindersKept = events.count { it.type == "REMINDER_KEPT" }
    val totalMinutesSaved = events.sumOf { it.timeSavedMinutes }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeaderBar(
            title = "Saathi Real-World Impact",
            subtitle = "Computed live from local encrypted memory/events.log",
            onBack = onBack
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ImpactMetricCard(
                value = "$scamsBlocked",
                label = "Scams Blocked Automatically",
                color = ScamAlertRed,
                modifier = Modifier.weight(1f)
            )
            ImpactMetricCard(
                value = "$tasksGuided",
                label = "Tasks Done with Spotlight",
                color = SaffronPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ImpactMetricCard(
                value = "$docsExplained",
                label = "Doctor PDFs & Bills Explained",
                color = DeepTealSecondary,
                modifier = Modifier.weight(1f)
            )
            ImpactMetricCard(
                value = "$remindersKept",
                label = "Medicine Reminders Kept",
                color = SafeEmeraldGreen,
                modifier = Modifier.weight(1f)
            )
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = DeepTealSecondary,
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$totalMinutesSaved Minutes Saved & Protected",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MarigoldAccent
                )
                Text(
                    text = "Every scam blocked prevents financial loss and anxiety for elderly & first-time smartphone users.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Text(
            text = "Timestamped Local Event Log (memory/events.log):",
            style = MaterialTheme.typography.titleLarge
        )

        events.forEach { ev ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "[${ev.type}] • ${ev.timestamp}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SaffronPrimary
                    )
                    Text(
                        text = ev.detail,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

@Composable
private fun ImpactMetricCard(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = color,
            contentColor = Color.White
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.displayLarge,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )
        }
    }
}

/**
 * 4. HowSaathiWorksScreen:
 *    - Honest Platform Capabilities Table: What works on Android (live screen reading, TYPE_ACCESSIBILITY_OVERLAY orb,
 *      automatic scam shield across WhatsApp/SMS, Spotlight Guide Me, Do It For Me) vs what is restricted on iOS/iPhone
 *      (sandbox prevents cross-app AccessibilityService overlays, so iOS works as an in-app Voice Companion, Document Explainer & Reminders hub).
 *    - Live status of each speech & brain provider (Wispr Flow, Sarvam AI Saaras v3, Sarvam AI Bulbul v3, Gemini Flash, On-Device Fallbacks).
 */
@Composable
fun HowSaathiWorksScreen(
    isAccessibilityConnected: Boolean,
    isNotificationConnected: Boolean,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeaderBar(
            title = "How Saathi Works (Android vs iOS)",
            subtitle = "Honest platform capability matrix & live speech provider status",
            onBack = onBack
        )

        // Live Speech & Brain Provider Status Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = DeepTealSecondary,
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Live Speech & AI Provider Status",
                    style = MaterialTheme.typography.titleLarge,
                    color = MarigoldAccent
                )
                Text(
                    text = "• User Voice Input Primary & Indic Speech: Sarvam AI Saaras v3 (User API Key)",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "• App Voice Output Primary: Sarvam AI Bulbul v3 + SHA-256 Disk Speech Cache + Android TTS",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "• AI Brain (Task Planner & Decision Engine): User-Entered Gemini API Key / Sarvam-M LLM",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "• SaathiAccessibilityService: ${if (isAccessibilityConnected) "Connected & Watching ✓" else "Ready to Enable in Android Settings"}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MarigoldAccent
                )
            }
        }

        // Honest Android vs iPhone Capabilities Table
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Android (Priority #1) vs iOS / iPhone Capability Matrix",
                    style = MaterialTheme.typography.titleLarge,
                    color = SaffronPrimary
                )

                CapabilityComparisonRow(
                    feature = "Live Cross-App Screen Reading (WhatsApp, SMS, UPI)",
                    androidStatus = "YES — Full live node tree via SaathiAccessibilityService",
                    iosStatus = "NO — iOS app sandbox blocks reading other apps' screens"
                )
                CapabilityComparisonRow(
                    feature = "Floating Orb & Spotlight Cutout Over Every App",
                    androidStatus = "YES — TYPE_ACCESSIBILITY_OVERLAY draws over all apps",
                    iosStatus = "In-App Only — iOS does not allow third-party system overlays"
                )
                CapabilityComparisonRow(
                    feature = "Automatic Scam & Link Shield on Incoming Messages",
                    androidStatus = "YES — Zero-click interception via Accessibility & NotificationListener",
                    iosStatus = "Manual Share Sheet / Screenshot Check only on iOS"
                )
                CapabilityComparisonRow(
                    feature = "'Do It For Me' Automated Clicks with Payment Denylist",
                    androidStatus = "YES — ACTION_CLICK + gesture dispatch with hard Pay stop",
                    iosStatus = "NO — iOS forbids cross-app UI automation"
                )
                CapabilityComparisonRow(
                    feature = "Sarvam AI Voice & Doctor PDF Explainer",
                    androidStatus = "YES — Full parity across 11 Indian languages",
                    iosStatus = "YES — Works identically via shared voice & PDF REST pipeline"
                )
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

@Composable
private fun CapabilityComparisonRow(
    feature: String,
    androidStatus: String,
    iosStatus: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(feature, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text("• Android APK: $androidStatus", style = MaterialTheme.typography.bodyMedium, color = SafeEmeraldGreen, fontWeight = FontWeight.Bold)
            Text("• iPhone / iOS: $iosStatus", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * 5. SettingsScreen:
 *    - Language switcher (11 Indian languages)
 *    - Sarvam AI (Saaras v3 STT & Bulbul v3 TTS) status & optional override
 *    - Guided buttons to enable SaathiAccessibilityService and Android 13+ Restricted Settings
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile,
    isAccessibilityConnected: Boolean,
    onSelectLanguage: (SaathiLanguage) -> Unit,
    onSaveApiKeys: (String, String, String) -> Unit,
    onUpdateAge: (Int) -> Unit,
    onUpdateTextScale: (Float) -> Unit,
    onToggleHighContrast: () -> Unit,
    onToggleDemoMode: () -> Unit,
    onToggleStrictSpotlight: () -> Unit,
    onToggleGmailReadOnly: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenRestrictedSettings: () -> Unit,
    onOpenVoiceTest: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var geminiKey by remember(profile.geminiApiKeyOverride) { mutableStateOf(profile.geminiApiKeyOverride) }
    var sarvamKey by remember(profile.sarvamApiKeyOverride) { mutableStateOf(profile.sarvamApiKeyOverride) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showSarvamKey by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeaderBar(
            title = "Language & User API Keys",
            subtitle = "Zero embedded keys — stored encrypted on your device",
            onBack = onBack
        )

        // Language Selection
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("1. Language:", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SaathiLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = (lang.code == profile.languageCode),
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang.nativeLabel) }
                        )
                    }
                }
            }
        }

        // User-Provided API Keys Card (No keys embedded in APK)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("2. Your API Keys (Stored Locally)", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "• Gemini API Key: ${if (geminiKey.isNotBlank()) "Entered ✓" else "Not entered"}\n" +
                        "• Sarvam AI Key (Saaras v3 STT, Bulbul v3 TTS, Sarvam-M): ${if (sarvamKey.isNotBlank()) "Entered ✓" else "Not entered"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (geminiKey.isNotBlank() || sarvamKey.isNotBlank()) SafeEmeraldGreen else SaffronPrimary
                )
                OutlinedTextField(
                    value = geminiKey,
                    onValueChange = { geminiKey = it; savedBanner = false },
                    label = { Text("Gemini API Key") },
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                            Icon(
                                imageVector = if (showGeminiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Gemini Key"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sarvamKey,
                    onValueChange = { sarvamKey = it; savedBanner = false },
                    label = { Text("Sarvam AI API Key") },
                    singleLine = true,
                    visualTransformation = if (showSarvamKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showSarvamKey = !showSarvamKey }) {
                            Icon(
                                imageVector = if (showSarvamKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Sarvam Key"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSaveApiKeys("", sarvamKey.trim(), geminiKey.trim())
                        savedBanner = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(if (savedBanner) "API Keys Saved ✓" else "Save API Keys")
                }
            }
        }

        // System Permissions & Voice Benchmark Shortcuts
        Button(
            onClick = onOpenAccessibilitySettings,
            colors = ButtonDefaults.buttonColors(containerColor = DeepTealSecondary),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(
                if (isAccessibilityConnected)
                    "System Floating Orb Active ✓"
                else
                    "Enable Floating Orb Over All Apps (Accessibility)"
            )
        }

        OutlinedButton(
            onClick = onOpenRestrictedSettings,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text("Android 13+ 'Allow Restricted Settings' App Info")
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}
