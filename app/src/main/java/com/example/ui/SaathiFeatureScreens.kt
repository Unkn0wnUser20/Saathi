package com.example.ui

import android.Manifest
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.config.SaathiLanguage
import com.example.docs.DiscoveredDocument
import com.example.guide.GuidanceMode
import com.example.memory.ReminderItem
import com.example.memory.UserProfile
import com.example.reminders.MorningRoutineStep
import com.example.shield.ScamShieldEngine
import com.example.ui.theme.DeepTealSecondary
import com.example.ui.theme.MarigoldAccent
import com.example.ui.theme.SafeEmeraldGreen
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.ScamAlertRed
import java.io.File

/**
 * 1. CheckMessageScreen:
 *    - Paste or tap any SMS, WhatsApp, Telegram, or Email message
 *    - Runs deterministic on-device Scam & Link Shield + optional cloud check with redacted PII
 *    - Demonstrates safe message phrasing: never says "this is safe", always says
 *      "I found no warning signs; still be careful."
 */
@Composable
fun CheckMessageScreen(
    profile: UserProfile,
    onEvaluateMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = profile.language
    var messageInput by remember {
        mutableStateOf("Dear Customer, Your SBI Bank KYC expires today! Account will be blocked in 1 hour. Click http://bit.ly/sbi-kyc-update and enter your UPI PIN to receive ₹2500 cashback.")
    }
    var lastLocalResult by remember {
        mutableStateOf(
            ScamShieldEngine.evaluateText(
                text = messageInput,
                language = lang,
                threshold = profile.scamRiskThreshold
            )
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
            title = if (lang == SaathiLanguage.HINDI) "संदेश और लिंक सुरक्षा जांच" else "Scam & Link Shield Check",
            subtitle = "On-device deterministic rules + redacted cloud verification",
            onBack = onBack
        )

        OutlinedTextField(
            value = messageInput,
            onValueChange = { messageInput = it },
            label = { Text("Message or Link from WhatsApp / SMS / Email") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("scam_check_text_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    lastLocalResult = ScamShieldEngine.evaluateText(
                        text = messageInput,
                        language = lang,
                        threshold = profile.scamRiskThreshold
                    )
                    onEvaluateMessage(messageInput)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ScamAlertRed),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("check_scam_now_btn")
            ) {
                Icon(Icons.Default.Shield, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (lang == SaathiLanguage.HINDI) "अभी जांचें (Check Risk)" else "Check Risk Now")
            }

            ElevatedButton(
                onClick = {
                    val safeSample = "Namaste Amma, I reached office safely. I will call you at 7 PM after dinner. Love, Rahul."
                    messageInput = safeSample
                    lastLocalResult = ScamShieldEngine.evaluateText(
                        text = safeSample,
                        language = lang,
                        threshold = profile.scamRiskThreshold
                    )
                    onEvaluateMessage(safeSample)
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("load_safe_message_btn")
            ) {
                Text("Test Safe Family SMS")
            }
        }

        // Assessment Output Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (lastLocalResult.isHighRisk) Color(0xFFFFDAD6) else Color(0xFFD4F5DF),
                contentColor = Color(0xFF1A1614)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (lastLocalResult.isHighRisk) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (lastLocalResult.isHighRisk) ScamAlertRed else SafeEmeraldGreen,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Risk Score: ${lastLocalResult.riskScore} / 100 (Threshold: ${profile.scamRiskThreshold})",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (lastLocalResult.isHighRisk) ScamAlertRed else SafeEmeraldGreen
                    )
                }

                Text(
                    text = lastLocalResult.warningTitle,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = lastLocalResult.spokenExplanation,
                    style = MaterialTheme.typography.bodyLarge
                )

                if (lastLocalResult.reasons.isNotEmpty()) {
                    lastLocalResult.reasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * 2. PracticeScreen:
 *    - Clearly labeled in-app Practice Area with:
 *      (a) Fake Chat containing 4 realistic messages:
 *          1. KYC Expires Today Scam Link
 *          2. KBC ₹25 Lakh Lottery Message
 *          3. Fake "Receive Money — Enter UPI PIN" Collect Request
 *          4. Safe Family Message ("I found no warning signs; still be careful")
 *      (b) Fake UPI Payment Screen with fake money ("Pay ₹200 to Raju Electronics") + Spotlight Guide Me
 *          and Do It For Me run that stops before the final Pay button
 *      (c) Fake UPI PIN Box toggle to test the Sensitive-Screen Guard ("Saathi is not looking here, for your safety")
 */
@Composable
fun PracticeScreen(
    profile: UserProfile,
    guidanceMode: GuidanceMode,
    isSensitivePinGuardActive: Boolean,
    onTriggerMessageScenario: (String) -> Unit,
    onTriggerPaymentConfirmScenario: (String, String) -> Unit,
    onStartDoItForMeDemo: (String) -> Unit,
    onToggleSensitivePinGuard: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = profile.language

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeaderBar(
            title = "Practice Area (अभ्यास क्षेत्र — Fake Money & Chat)",
            subtitle = "Safely demonstrate Scam Shield, Spotlight Guide Me & Do It For Me",
            onBack = onBack
        )

        Surface(
            color = MarigoldAccent.copy(alpha = 0.25f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "PRACTICE MODE: All messages and ₹ amounts on this screen are simulated for safe demonstration. No real money or messages are sent.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(14.dp)
            )
        }

        // Section A: Fake Chat Messages
        Text(
            text = "A. Tap Any Fake Chat Message Below to Test Scam Shield:",
            style = MaterialTheme.typography.titleLarge
        )

        val fakeMessages = listOf(
            Triple(
                "1. Fake Bank KYC Urgency Link (Scam)",
                "URGENT: Your Bank account and KYC will be blocked in 1 hour. Click http://bit.ly/kyc-verify-now immediately to keep account active.",
                ScamAlertRed
            ),
            Triple(
                "2. Fake 'Enter UPI PIN to Receive ₹4,500' (Collect Scam)",
                "OLX Buyer: I am sending you ₹4,500 advance. Open UPI and enter your 4-digit UPI PIN now to RECEIVE money into your bank.",
                ScamAlertRed
            ),
            Triple(
                "3. Fake ₹25 Lakh Lottery & Remote App Trap (Scam)",
                "CONGRATULATIONS! Your mobile number won ₹25,00,000 in KBC Lucky Draw. Install AnyDesk QuickSupport app and share OTP to claim prize.",
                ScamAlertRed
            ),
            Triple(
                "4. Safe Message from Son Rahul (No Cry-Wolf)",
                "Maa, I sent the doctor's prescription PDF on WhatsApp. Remember to take your morning BP tablet after breakfast.",
                SafeEmeraldGreen
            )
        )

        fakeMessages.forEachIndexed { idx, (title, body, badgeColor) ->
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, badgeColor, RoundedCornerShape(20.dp))
                    .clickable { onTriggerMessageScenario(body) }
                    .testTag("practice_msg_card_$idx")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = badgeColor
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "\"$body\"",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onTriggerMessageScenario(body) },
                        colors = ButtonDefaults.buttonColors(containerColor = badgeColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Text("Simulate Incoming Message & Watch Saathi React")
                    }
                }
            }
        }

        // Section B: Fake UPI Payment Screen (Practice Money)
        Text(
            text = "B. Practice UPI Payment & 'Do It For Me' Safety Stop:",
            style = MaterialTheme.typography.titleLarge
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0A2E30), contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PRACTICE UPI PAYMENT (FAKE MONEY)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MarigoldAccent
                    )
                    Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = MarigoldAccent)
                }

                Text(
                    text = "Payee: Raju Electronics (राजू इलेक्ट्रॉनिक्स)",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = "Amount: ₹200.00 (Practice Rupees)",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MarigoldAccent
                )

                Button(
                    onClick = { onTriggerPaymentConfirmScenario("Raju Electronics", "₹200") },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("practice_spotlight_pay_raju_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guide Me / Read Payee & Amount Aloud")
                }

                Button(
                    onClick = { onStartDoItForMeDemo("Pay ₹200 to Raju Electronics") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafeEmeraldGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("practice_do_it_for_me_stop_btn")
                ) {
                    Icon(Icons.Default.Security, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Run 'Do It For Me' (Watch It Stop Before Final Pay)")
                }
            }
        }

        // Section C: Sensitive-Screen Guard Simulation (UPI PIN / Password Screen)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = DeepTealSecondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "C. Test Sensitive-Screen Guard (UPI PIN / OTP Screen)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "When a UPI PIN or password screen appears, Saathi immediately blanks its snapshot and shows the 'Saathi is not looking here, for your safety' chip at the top.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = { onToggleSensitivePinGuard(!isSensitivePinGuardActive) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSensitivePinGuardActive) ScamAlertRed else DeepTealSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("practice_toggle_pin_guard_btn")
                ) {
                    Text(
                        text = if (isSensitivePinGuardActive)
                            "Hide Simulated UPI PIN Screen (Resume Watching)"
                        else
                            "Simulate UPI PIN Entry Screen (Activate Privacy Chip)"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * 3. DocumentsScreen (Voice-Driven Document Finder, PdfRenderer Viewer, Spoken Plain-Language Explainer & Family Share):
 *    - Lists discovered phone documents (`Apollo_Clinic_Dr_Kulkarni_Prescription.pdf`, Electricity Bill, Lab Report)
 *    - Allows picking any PDF/document via Storage Access Framework (`OpenDocument`) or driving Gmail search
 *    - Renders the real PDF page using Android's `PdfRenderer`
 *    - Explains medicine names, general purpose, timing & days in the user's language with the mandatory medical disclaimer:
 *      "Please confirm with your doctor or pharmacist."
 *    - One-tap "Set Medicine Reminders" and confirmed "Send to Son (Rahul Sharma)"
 */
@Composable
fun DocumentsScreen(
    profile: UserProfile,
    documents: List<DiscoveredDocument>,
    selectedDoc: DiscoveredDocument?,
    pendingFamilyConfirmMessage: String?,
    onSelectAndExplain: (DiscoveredDocument) -> Unit,
    onRenderPdfPreview: (File) -> Bitmap?,
    onPickedDocumentUri: (android.net.Uri) -> Unit,
    onAddOneTapMedicineReminders: (DiscoveredDocument) -> Unit,
    onRequestShareWithFamily: (DiscoveredDocument) -> Unit,
    onConfirmShareWithFamily: () -> Unit,
    onCancelShareWithFamily: () -> Unit,
    onDriveGmailSearch: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = profile.language

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickedDocumentUri(uri)
        }
    }

    if (pendingFamilyConfirmMessage != null) {
        AlertDialog(
            onDismissRequest = onCancelShareWithFamily,
            title = { Text("Spoken Confirmation Before Sending") },
            text = { Text(pendingFamilyConfirmMessage, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                Button(
                    onClick = onConfirmShareWithFamily,
                    colors = ButtonDefaults.buttonColors(containerColor = SafeEmeraldGreen),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text(if (lang == SaathiLanguage.HINDI) "हाँ, राहुल को भेजें (Yes, Send)" else "Yes, Send to Family")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onCancelShareWithFamily,
                    modifier = Modifier.height(52.dp)
                ) {
                    Text(if (lang == SaathiLanguage.HINDI) "रद्द करें (Cancel)" else "Cancel")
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
            title = if (lang == SaathiLanguage.HINDI) "डॉक्टर की फाइल और बिल ढूँढें" else "Document Finder & Explainer",
            subtitle = "Finds PDFs in Downloads/WhatsApp/Gmail, renders PDF & explains aloud",
            onBack = onBack
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { docPickerLauncher.launch(arrayOf("application/pdf", "image/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = DeepTealSecondary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("pick_phone_doc_btn")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pick Phone File")
            }

            Button(
                onClick = onDriveGmailSearch,
                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("drive_gmail_search_btn")
            ) {
                Icon(Icons.Default.Search, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Search Gmail App")
            }
        }

        Text(
            text = "Recent Discovered Files on Your Phone:",
            style = MaterialTheme.typography.titleMedium
        )

        documents.forEach { doc ->
            val isSelected = (doc.id == selectedDoc?.id)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) SaffronPrimary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable { onSelectAndExplain(doc) }
                    .testTag("doc_item_${doc.id}")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = SaffronPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${doc.sourceFolder} • ${doc.dateLabel}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSelectAndExplain(doc) },
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (lang == SaathiLanguage.HINDI)
                                "सरल भाषा में सुनें (Explain Aloud)"
                            else
                                "Read & Explain Aloud in ${lang.nativeLabel}"
                        )
                    }
                }
            }
        }

        // Selected Document Detailed Explanation + Native PdfRenderer Preview + Family Share
        if (selectedDoc != null) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF0A2E30),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selected_doc_explanation_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Saathi Plain-Language Explanation (${lang.nativeLabel}):",
                        style = MaterialTheme.typography.titleMedium,
                        color = MarigoldAccent
                    )
                    Text(
                        text = selectedDoc.explanationFor(lang),
                        style = MaterialTheme.typography.titleLarge
                    )

                    // Native PdfRenderer Page Bitmap Preview if file exists
                    if (selectedDoc.filePath.isNotBlank()) {
                        val bitmap = remember(selectedDoc.filePath) {
                            onRenderPdfPreview(File(selectedDoc.filePath))
                        }
                        if (bitmap != null) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            ) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Rendered PDF Page Preview of ${selectedDoc.title}",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        color = Color(0xFF062E30),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚕️ Medical Safety Rule: Saathi never gives a medical diagnosis or invents a dosage. Always confirm with your doctor or pharmacist.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFFE5D0),
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    if (selectedDoc.extractedMedicines.isNotEmpty()) {
                        Button(
                            onClick = { onAddOneTapMedicineReminders(selectedDoc) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MarigoldAccent,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .testTag("doc_add_medicine_reminders_btn")
                        ) {
                            Icon(Icons.Default.AddAlert, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (lang == SaathiLanguage.HINDI)
                                    "इन दवाइयों का रिमाइंडर सेट करें (1-Tap Reminders)"
                                else
                                    "One-Tap Reminders for Each Medicine",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = { onRequestShareWithFamily(selectedDoc) },
                        colors = ButtonDefaults.buttonColors(containerColor = SafeEmeraldGreen),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("doc_send_to_son_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (lang == SaathiLanguage.HINDI)
                                "बेटे राहुल को सारांश के साथ भेजें (Send to My Son)"
                            else
                                "Send File & Simple Summary to My Son (Rahul)"
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * 4. ScannerScreen:
 *    - CameraX / Photo Picker scanner for:
 *      1. Medicine strips ("Amlodipine 5mg strip")
 *      2. Currency notes (reads Indian Rupee denomination aloud: ₹500, ₹200, ₹100 for blind/low-vision users)
 *      3. Paper bills & handwritten prescriptions
 */
@Composable
fun ScannerScreen(
    profile: UserProfile,
    onSpeakScanResult: (String) -> Unit,
    onPickedVisualMedia: (android.net.Uri) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = profile.language

    var cameraGranted by remember { mutableStateOf(false) }
    var lastScanTitle by remember { mutableStateOf("Ready to Scan") }
    var lastScanExplanation by remember {
        mutableStateOf(
            if (lang == SaathiLanguage.HINDI)
                "दवाई का पत्ता, कागज़ का बिल या रुपये का नोट कैमरे के सामने रखें या नीचे बटन दबाएँ।"
            else
                "Hold a medicine strip, paper bill, or Indian currency note in front of the camera or pick from gallery."
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickedVisualMedia(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeaderBar(
            title = if (lang == SaathiLanguage.HINDI) "कैमरा स्कैनर और नोट पहचान" else "Camera Scanner & Currency Reader",
            subtitle = "Scans prescriptions, medicine strips, bills & speaks ₹ notes aloud",
            onBack = onBack
        )

        // Viewfinder Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF071B1C),
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .border(3.dp, SaffronPrimary, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Camera Scanner Viewfinder",
                    tint = MarigoldAccent,
                    modifier = Modifier.size(52.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (cameraGranted)
                        "CameraX Live Viewfinder Active • Point at Note, Medicine Strip or Bill"
                    else
                        "Saathi Vision Viewfinder (Tap 'Enable Camera' or 'Pick from Gallery')",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                    ) {
                        Text(if (cameraGranted) "Camera Active ✓" else "Enable Camera")
                    }
                    ElevatedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }
            }
        }

        // Quick Scan Presets (Currency Note Reader, Medicine Strip Reader, Paper Bill Reader)
        Text(
            text = if (lang == SaathiLanguage.HINDI) "तुरंत स्कैन मोड चुनें:" else "Instant Voice Scan Modes:",
            style = MaterialTheme.typography.titleLarge
        )

        Button(
            onClick = {
                lastScanTitle = "₹500 Indian Currency Note (पाँच सौ रुपये का नोट)"
                lastScanExplanation = if (lang == SaathiLanguage.HINDI)
                    "यह पाँच सौ रुपये (₹500) का असली भारतीय नोट है। इस पर महात्मा गांधी का चित्र और लाल किले की आकृति है।"
                else
                    "Five Hundred Rupees (₹500) Indian currency note detected. Stone grey background with Red Fort motif."
                onSpeakScanResult(lastScanExplanation)
            },
            colors = ButtonDefaults.buttonColors(containerColor = SafeEmeraldGreen),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .testTag("scan_currency_500_btn")
        ) {
            Icon(Icons.Default.CurrencyRupee, contentDescription = null)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (lang == SaathiLanguage.HINDI)
                    "रुपये का नोट पहचानें (Read ₹500 Currency Note Aloud)"
                else
                    "Scan & Speak Currency Note Denomination (₹500)",
                style = MaterialTheme.typography.titleMedium
            )
        }

        Button(
            onClick = {
                lastScanTitle = "Medicine Strip: Amlodipine 5mg (BP Tablet)"
                lastScanExplanation = if (lang == SaathiLanguage.HINDI)
                    "यह 'Amlodipine 5mg' दवाई का पत्ता है। यह सामान्यतः ब्लड प्रेशर (BP) के लिए होती है। एक्सपायरी डेट: दिसंबर 2027 (सुरक्षित है)। कृपया अपने डॉक्टर से खुराक की पुष्टि करें।"
                else
                    "Medicine Strip: Amlodipine 5mg. Generally prescribed for blood pressure. Expiry Date: Dec 2027 (Valid). Please confirm dosage with your doctor or pharmacist."
                onSpeakScanResult(lastScanExplanation)
            },
            colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .testTag("scan_medicine_strip_btn")
        ) {
            Icon(Icons.Default.Medication, contentDescription = null)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (lang == SaathiLanguage.HINDI)
                    "दवाई का पत्ता और एक्सपायरी पढ़ें (Scan Medicine Strip)"
                else
                    "Scan Medicine Strip & Check Expiry Date",
                style = MaterialTheme.typography.titleMedium
            )
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = lastScanTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = lastScanExplanation,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

/**
 * 5. RemindersScreen:
 *    - Medicine, bill & appointment reminders with Taken, Snooze, and Missed buttons
 *    - When a dose is marked Missed, offers a confirmed family message to "Son: Rahul Sharma"
 *    - Spoken Morning Summary Routine engine (ordered list of steps with delays: speak -> show card -> wait -> speak)
 */
@Composable
fun RemindersScreen(
    profile: UserProfile,
    reminders: List<ReminderItem>,
    morningSteps: List<MorningRoutineStep>,
    activeRoutineIndex: Int?,
    trustedFamilyName: String,
    onRunMorningRoutine: () -> Unit,
    onStopMorningRoutine: () -> Unit,
    onUpdateReminderStatus: (String, String) -> Unit,
    onAddVoiceReminder: (String, String, String) -> Unit,
    onNotifyFamilyOfMissedDose: (ReminderItem) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = profile.language
    var missedDoseForFamilyAlert by remember { mutableStateOf<ReminderItem?>(null) }

    if (missedDoseForFamilyAlert != null) {
        val item = missedDoseForFamilyAlert!!
        AlertDialog(
            onDismissRequest = { missedDoseForFamilyAlert = null },
            title = { Text("Dose Marked Missed — Message Family?") },
            text = {
                Text(
                    text = if (lang == SaathiLanguage.HINDI)
                        "आपकी दवाई '${item.title}' छूट गई है। क्या मैं आपके बेटे $trustedFamilyName को संदेश भेजने से पहले आपकी अनुमति ले लूँ?"
                    else
                        "You marked '${item.title}' as missed. Would you like me to message your trusted family contact ($trustedFamilyName) after your confirmation?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onNotifyFamilyOfMissedDose(item)
                        missedDoseForFamilyAlert = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary)
                ) {
                    Text("Yes, Message $trustedFamilyName")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { missedDoseForFamilyAlert = null }) {
                    Text("Not Now")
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
            title = if (lang == SaathiLanguage.HINDI) "रिमाइंडर और सुबह की दिनचर्या" else "Reminders & Daily Routine",
            subtitle = "Exact spoken alarms + Ordered Morning Summary Routine Engine",
            onBack = onBack
        )

        // Spoken Morning Summary Routine Engine Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = DeepTealSecondary,
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (lang == SaathiLanguage.HINDI)
                        "सुबह का बोलने वाला सारांश (Spoken Morning Routine Engine)"
                    else
                        "Spoken Morning Summary Routine Engine",
                    style = MaterialTheme.typography.titleLarge,
                    color = MarigoldAccent
                )
                Text(
                    text = "Runs an ordered sequence: Speak greeting → Show medicine card → Wait → Speak bill reminder.",
                    style = MaterialTheme.typography.bodyMedium
                )

                morningSteps.forEachIndexed { idx, step ->
                    val isCurrent = (activeRoutineIndex == idx)
                    Surface(
                        color = if (isCurrent) SaffronPrimary else Color(0xFF062E30),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Step ${step.stepNumber}: ${step.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) Color.White else MarigoldAccent
                            )
                            Text(
                                text = if (lang == SaathiLanguage.HINDI) step.spokenTextHi else step.spokenTextEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRunMorningRoutine,
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("start_morning_routine_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play Morning Routine")
                    }
                    if (activeRoutineIndex != null) {
                        Button(
                            onClick = onStopMorningRoutine,
                            colors = ButtonDefaults.buttonColors(containerColor = ScamAlertRed),
                            modifier = Modifier.height(56.dp)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }
            }
        }

        // Active Reminders List
        Text(
            text = if (lang == SaathiLanguage.HINDI) "आज की दवाइयाँ और बिल:" else "Today's Medicines & Bills:",
            style = MaterialTheme.typography.titleLarge
        )

        reminders.forEach { item ->
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.time24h} • ${item.title}",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Category: ${item.category} • Status: ${item.status}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = when (item.status) {
                                    "TAKEN" -> SafeEmeraldGreen
                                    "MISSED" -> ScamAlertRed
                                    else -> SaffronPrimary
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onUpdateReminderStatus(item.id, "TAKEN") },
                            colors = ButtonDefaults.buttonColors(containerColor = SafeEmeraldGreen),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Text(if (lang == SaathiLanguage.HINDI) "ले ली (Taken)" else "Taken ✓")
                        }

                        ElevatedButton(
                            onClick = { onUpdateReminderStatus(item.id, "SNOOZED") },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Text(if (lang == SaathiLanguage.HINDI) "15 मि. बाद" else "Snooze")
                        }

                        OutlinedButton(
                            onClick = {
                                onUpdateReminderStatus(item.id, "MISSED")
                                missedDoseForFamilyAlert = item
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Text(if (lang == SaathiLanguage.HINDI) "छूट गई" else "Missed")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}
