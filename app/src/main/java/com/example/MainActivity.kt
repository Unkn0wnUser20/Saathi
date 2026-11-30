package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.config.configureAppCheck
import com.example.guide.GuidanceMode
import com.example.memory.TrustedPerson
import com.example.overlay.ScamWarningFullScreenOverlay
import com.example.service.SaathiCoreStateBus
import com.example.service.SaathiFloatingOrbService
import com.example.ui.CheckMessageScreen
import com.example.ui.DocumentsScreen
import com.example.ui.HowSaathiWorksScreen
import com.example.ui.ImpactScreen
import com.example.ui.MemoryScreen
import com.example.ui.OnboardingScreen
import com.example.ui.PracticeScreen
import com.example.ui.PrivacyLedgerScreen
import com.example.ui.RemindersScreen
import com.example.ui.SaathiHomeScreen
import com.example.ui.SaathiScreen
import com.example.ui.SaathiViewModel
import com.example.ui.ScannerScreen
import com.example.ui.SettingsScreen
import com.example.ui.VoiceTestScreen
import com.example.ui.theme.SaathiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)
        enableEdgeToEdge()

        // If overlay permission is already granted, immediately launch the system-wide floating orb
        SaathiFloatingOrbService.startIfPermitted(this)

        setContent {
            val vm: SaathiViewModel = viewModel(factory = SaathiViewModel.Factory(applicationContext))
            val profile by vm.memoryStore.profileFlow.collectAsStateWithLifecycle()

            SaathiTheme(
                darkTheme = false,
                highContrast = false,
                textScaleMultiplier = profile.textSizeMultiplier
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SaathiRootApp(vm = vm)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Automatically start the system-wide floating orb as soon as the user grants overlay permission
        SaathiFloatingOrbService.startIfPermitted(this)
    }
}

@Composable
fun SaathiRootApp(vm: SaathiViewModel) {
    val context = LocalContext.current
    val profile by vm.memoryStore.profileFlow.collectAsStateWithLifecycle()
    val people by vm.memoryStore.peopleFlow.collectAsStateWithLifecycle()
    val medicines by vm.memoryStore.medicinesFlow.collectAsStateWithLifecycle()
    val reminders by vm.memoryStore.remindersFlow.collectAsStateWithLifecycle()
    val facts by vm.memoryStore.factsFlow.collectAsStateWithLifecycle()
    val events by vm.memoryStore.eventsFlow.collectAsStateWithLifecycle()
    val privacyLedger by vm.memoryStore.privacyLedgerFlow.collectAsStateWithLifecycle()

    val currentScreen by vm.currentScreen.collectAsStateWithLifecycle()
    val agentMessages by vm.agentMessages.collectAsStateWithLifecycle()
    val orbState by vm.voicePipeline.orbState.collectAsStateWithLifecycle()
    val lastSttResult by vm.voicePipeline.lastSttResult.collectAsStateWithLifecycle()
    val providerLogs by vm.voicePipeline.providerDebugLogs.collectAsStateWithLifecycle()
    val lastBrainDecision by vm.lastBrainDecision.collectAsStateWithLifecycle()

    val isA11yConnected by SaathiCoreStateBus.isAccessibilityServiceConnected.collectAsStateWithLifecycle()
    val isFloatingOrbRunning by SaathiCoreStateBus.isFloatingOrbRunning.collectAsStateWithLifecycle()
    val isNotifConnected by SaathiCoreStateBus.isNotificationListenerConnected.collectAsStateWithLifecycle()
    val activeScamWarning by SaathiCoreStateBus.activeScamWarning.collectAsStateWithLifecycle()
    val guidanceMode by SaathiCoreStateBus.guidanceMode.collectAsStateWithLifecycle()

    val documents by vm.discoveredDocuments.collectAsStateWithLifecycle()
    val selectedDoc by vm.selectedDocument.collectAsStateWithLifecycle()
    val voiceTestComparison by vm.voiceTestComparison.collectAsStateWithLifecycle()
    val isRunningVoiceTest by vm.isRunningVoiceTest.collectAsStateWithLifecycle()
    val isSimulatedPinGuard by vm.isSimulatedSensitivePinScreen.collectAsStateWithLifecycle()
    val pendingFamilyConfirm by vm.pendingFamilyConfirmationMessage.collectAsStateWithLifecycle()
    val activeRoutineIdx by vm.routineEngine.activeRoutineStepIndex.collectAsStateWithLifecycle()

    val trustedFamilyName = people.firstOrNull()?.name ?: "Rahul Sharma"

    val launchSystemFloatingOrb: () -> Unit = {
        if (Settings.canDrawOverlays(context)) {
            SaathiFloatingOrbService.startIfPermitted(context)
            // Send user to the phone's Home Screen so they see the Floating Orb outside the app immediately
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(homeIntent) }
        } else {
            val overlayIntent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(overlayIntent) }
        }
    }

    LaunchedEffect(Unit) {
        if (Settings.canDrawOverlays(context)) {
            SaathiFloatingOrbService.startIfPermitted(context)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                SaathiScreen.ONBOARDING -> {
                    OnboardingScreen(
                        initialLanguage = profile.language,
                        initialWisprKey = profile.wisprApiKeyOverride,
                        initialSarvamKey = profile.sarvamApiKeyOverride,
                        initialGeminiKey = profile.geminiApiKeyOverride,
                        isAccessibilityEnabled = isFloatingOrbRunning || isA11yConnected,
                        onSpeakGreeting = { lang -> vm.speakIfUnmuted(lang.greeting, lang) },
                        onOpenAccessibilitySettings = launchSystemFloatingOrb,
                        onFinishOnboarding = { lang, wispr, sarvam, gemini ->
                            vm.completeOnboardingWithKeys(lang, wispr, sarvam, gemini)
                            SaathiFloatingOrbService.startIfPermitted(context)
                        }
                    )
                }

                SaathiScreen.HOME -> {
                    SaathiHomeScreen(
                        profile = profile,
                        orbState = orbState,
                        messages = agentMessages,
                        events = events,
                        lastSttResult = lastSttResult,
                        lastBrainDecision = lastBrainDecision,
                        guidanceMode = guidanceMode,
                        isAccessibilityConnected = isFloatingOrbRunning,
                        onTapVoiceMic = { vm.onOrbTapped() },
                        onSendTextPrompt = { text -> vm.sendTextToAgent(text) },
                        onSelectLanguage = { lang -> vm.updateLanguage(lang) },
                        onClearChat = { vm.clearAgentConversation() },
                        onOpenAccessibilitySettings = launchSystemFloatingOrb,
                        onNavigate = { screen -> vm.navigateTo(screen) }
                    )
                }

                SaathiScreen.VOICE_TEST -> {
                    VoiceTestScreen(
                        profile = profile,
                        comparison = voiceTestComparison,
                        isRunning = isRunningVoiceTest,
                        providerLogs = providerLogs,
                        onRunComparison = { lang, sentence -> vm.runDualProviderVoiceTest(lang, sentence) },
                        onSelectPreferredProvider = { lang, provider -> vm.selectPreferredSttProviderForLanguage(lang, provider) },
                        onTestSarvamBulbulTts = { text, lang -> vm.speakIfUnmuted(text, lang) },
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.CHECK_MESSAGE -> {
                    CheckMessageScreen(
                        profile = profile,
                        onEvaluateMessage = { msg -> vm.evaluateMessageOrPracticeScenario(msg) },
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.PRACTICE -> {
                    PracticeScreen(
                        profile = profile,
                        guidanceMode = guidanceMode,
                        isSensitivePinGuardActive = isSimulatedPinGuard,
                        onTriggerMessageScenario = { msg -> vm.evaluateMessageOrPracticeScenario(msg) },
                        onTriggerPaymentConfirmScenario = { payee, amount ->
                            vm.evaluateMessageOrPracticeScenario(
                                messageText = "Paying $payee $amount",
                                isPaymentConfirmScreen = true,
                                payee = payee,
                                amount = amount
                            )
                        },
                        onStartDoItForMeDemo = { goal ->
                            SaathiCoreStateBus.setGuidanceMode(GuidanceMode.DO_IT_FOR_ME)
                            vm.startGuidedTaskForGoal(goal)
                        },
                        onToggleSensitivePinGuard = { active -> vm.setSimulatedSensitivePinScreen(active) },
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.DOCUMENTS -> {
                    DocumentsScreen(
                        profile = profile,
                        documents = documents,
                        selectedDoc = selectedDoc,
                        pendingFamilyConfirmMessage = pendingFamilyConfirm,
                        onSelectAndExplain = { doc -> vm.selectAndExplainDocument(doc) },
                        onRenderPdfPreview = { file -> vm.docFinder.renderPdfFirstPage(file) },
                        onPickedDocumentUri = { uri ->
                            val picked = vm.docFinder.inspectPickedUri(uri, profile.language)
                            vm.selectAndExplainDocument(picked)
                        },
                        onAddOneTapMedicineReminders = { doc -> vm.addOneTapRemindersFromDocument(doc) },
                        onRequestShareWithFamily = { doc -> vm.requestShareDocumentWithFamily(doc) },
                        onConfirmShareWithFamily = { vm.confirmAndLaunchFamilyShare(context) },
                        onCancelShareWithFamily = { vm.cancelPendingFamilyConfirmation() },
                        onDriveGmailSearch = {
                            vm.startGuidedTaskForGoal("Open Gmail, search for Dr. Kulkarni prescription PDF, and open attachment")
                        },
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.SCANNER -> {
                    ScannerScreen(
                        profile = profile,
                        onSpeakScanResult = { text -> vm.speakIfUnmuted(text) },
                        onPickedVisualMedia = { uri ->
                            val doc = vm.docFinder.inspectPickedUri(uri, profile.language)
                            vm.selectAndExplainDocument(doc)
                            vm.navigateTo(SaathiScreen.DOCUMENTS)
                        },
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.REMINDERS -> {
                    RemindersScreen(
                        profile = profile,
                        reminders = reminders,
                        morningSteps = vm.routineEngine.morningSteps,
                        activeRoutineIndex = activeRoutineIdx,
                        trustedFamilyName = trustedFamilyName,
                        onRunMorningRoutine = {
                            vm.routineEngine.runMorningRoutine(profile.language) { line ->
                                vm.speakIfUnmuted(line)
                            }
                        },
                        onStopMorningRoutine = {
                            vm.routineEngine.stopRoutine()
                            vm.voicePipeline.stopAllVoiceAndAutomation()
                        },
                        onUpdateReminderStatus = { id, status -> vm.routineEngine.updateReminderStatus(id, status) },
                        onAddVoiceReminder = { title, time, cat -> vm.routineEngine.addVoiceReminder(title, time, cat) },
                        onNotifyFamilyOfMissedDose = { item ->
                            val doc = selectedDoc ?: documents.first()
                            vm.requestShareDocumentWithFamily(doc.copy(title = "Missed Medicine Alert: ${item.title}"))
                            vm.navigateTo(SaathiScreen.DOCUMENTS)
                        },
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.MEMORY -> {
                    MemoryScreen(
                        profile = profile,
                        people = people,
                        medicines = medicines,
                        facts = facts,
                        onAddPerson = { rel, name, phone ->
                            vm.memoryStore.addOrUpdatePerson(
                                TrustedPerson("p_${System.currentTimeMillis()}", rel, name, phone)
                            )
                        },
                        onDeletePerson = { id -> vm.memoryStore.deletePerson(id) },
                        onAddFact = { txt -> vm.memoryStore.addFact(txt) },
                        onDeleteFact = { id -> vm.memoryStore.deleteFact(id) },
                        onExportJson = { vm.memoryStore.exportAllMemoryJson() },
                        onForgetEverything = { vm.memoryStore.forgetEverything() },
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.PRIVACY_LEDGER -> {
                    PrivacyLedgerScreen(
                        ledgerEntries = privacyLedger,
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.IMPACT -> {
                    ImpactScreen(
                        events = events,
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.HOW_SAATHI_WORKS -> {
                    HowSaathiWorksScreen(
                        isAccessibilityConnected = isA11yConnected,
                        isNotificationConnected = isNotifConnected,
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }

                SaathiScreen.SETTINGS -> {
                    SettingsScreen(
                        profile = profile,
                        isAccessibilityConnected = isFloatingOrbRunning,
                        onSelectLanguage = { lang -> vm.updateLanguage(lang) },
                        onSaveApiKeys = { wispr, sarvam, gemini -> vm.saveApiKeys(wispr, sarvam, gemini) },
                        onUpdateAge = { age -> vm.updateAge(age) },
                        onUpdateTextScale = { scale -> vm.updateTextScale(scale) },
                        onToggleHighContrast = { vm.toggleHighContrast() },
                        onToggleDemoMode = { vm.toggleDemoMode() },
                        onToggleStrictSpotlight = { vm.toggleStrictSpotlightMode() },
                        onToggleGmailReadOnly = { vm.toggleGmailReadOnlyOption() },
                        onOpenAccessibilitySettings = { vm.openSystemAccessibilitySettings(context) },
                        onOpenNotificationSettings = { vm.openSystemNotificationListenerSettings(context) },
                        onOpenRestrictedSettings = { vm.openAppDetailsForRestrictedSettings(context) },
                        onOpenVoiceTest = { vm.navigateTo(SaathiScreen.VOICE_TEST) },
                        onBack = { vm.navigateTo(SaathiScreen.HOME) }
                    )
                }
            }

            // Full-Screen Red Scam Warning Overlay (Only appears when an actual high-risk scam is detected)
            val scamWarning = activeScamWarning
            if (scamWarning != null) {
                ScamWarningFullScreenOverlay(
                    assessment = scamWarning,
                    language = profile.language,
                    trustedFamilyContactName = trustedFamilyName,
                    onGoBackToSafety = {
                        SaathiCoreStateBus.dismissScamWarning()
                        vm.voicePipeline.stopAllVoiceAndAutomation()
                        vm.navigateTo(SaathiScreen.HOME)
                    },
                    onAskFamily = {
                        SaathiCoreStateBus.dismissScamWarning()
                        val doc = selectedDoc ?: documents.first()
                        vm.requestShareDocumentWithFamily(
                            doc.copy(
                                title = "Suspicious Scam Message Alert (${scamWarning.riskScore}/100)",
                                plainSpokenExplanationEn = scamWarning.spokenExplanation,
                                plainSpokenExplanationHi = scamWarning.spokenExplanation
                            )
                        )
                        vm.navigateTo(SaathiScreen.DOCUMENTS)
                    },
                    onUnderstandRisk = {
                        SaathiCoreStateBus.dismissScamWarning()
                        vm.voicePipeline.stopAllVoiceAndAutomation()
                    }
                )
            }
        }
    }
}
