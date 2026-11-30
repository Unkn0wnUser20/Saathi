package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.brain.SaathiBrainClient
import com.example.brain.SaathiBrainDecision
import com.example.config.SaathiLanguage
import com.example.config.SttProviderId
import com.example.docs.DiscoveredDocument
import com.example.docs.DocumentFinderEngine
import com.example.guide.GuidanceMode
import com.example.guide.SafetyDenylistGuard
import com.example.guide.TaskPlannerEngine
import com.example.memory.AgentChatMessage
import com.example.memory.EncryptedMemoryStore
import com.example.memory.TrustedPerson
import com.example.reminders.DailyRoutineEngine
import com.example.service.SaathiCoreStateBus
import com.example.shield.ScamShieldAssessment
import com.example.shield.ScamShieldEngine
import com.example.voice.DualVoiceTestComparison
import com.example.voice.OrbVoiceState
import com.example.voice.SttTranscriptResult
import com.example.voice.VoicePipelineManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SaathiScreen {
    ONBOARDING,
    HOME,
    VOICE_TEST,
    DOCUMENTS,
    SCANNER,
    CHECK_MESSAGE,
    REMINDERS,
    PRACTICE,
    MEMORY,
    PRIVACY_LEDGER,
    IMPACT,
    HOW_SAATHI_WORKS,
    SETTINGS
}

class SaathiViewModel(private val appContext: Context) : ViewModel() {

    val memoryStore = EncryptedMemoryStore.getInstance(appContext)
    val brainClient = SaathiBrainClient(memoryStore)
    val voicePipeline = VoicePipelineManager(appContext, memoryStore, viewModelScope, brainClient)
    val docFinder = DocumentFinderEngine(appContext, memoryStore)
    val routineEngine = DailyRoutineEngine(memoryStore, viewModelScope)

    private val _currentScreen = MutableStateFlow(
        if (memoryStore.profileFlow.value.onboardingCompleted) SaathiScreen.HOME else SaathiScreen.ONBOARDING
    )
    val currentScreen: StateFlow<SaathiScreen> = _currentScreen.asStateFlow()

    private val _agentMessages = MutableStateFlow<List<AgentChatMessage>>(emptyList())
    val agentMessages: StateFlow<List<AgentChatMessage>> = _agentMessages.asStateFlow()

    private val _lastBrainDecision = MutableStateFlow<SaathiBrainDecision?>(null)
    val lastBrainDecision: StateFlow<SaathiBrainDecision?> = _lastBrainDecision.asStateFlow()

    private val _discoveredDocuments = MutableStateFlow<List<DiscoveredDocument>>(emptyList())
    val discoveredDocuments: StateFlow<List<DiscoveredDocument>> = _discoveredDocuments.asStateFlow()

    private val _selectedDocument = MutableStateFlow<DiscoveredDocument?>(null)
    val selectedDocument: StateFlow<DiscoveredDocument?> = _selectedDocument.asStateFlow()

    private val _voiceTestComparison = MutableStateFlow<DualVoiceTestComparison?>(null)
    val voiceTestComparison: StateFlow<DualVoiceTestComparison?> = _voiceTestComparison.asStateFlow()

    private val _isRunningVoiceTest = MutableStateFlow(false)
    val isRunningVoiceTest: StateFlow<Boolean> = _isRunningVoiceTest.asStateFlow()

    private val _shopkeeperTranslationResult = MutableStateFlow<String?>(null)
    val shopkeeperTranslationResult: StateFlow<String?> = _shopkeeperTranslationResult.asStateFlow()

    private val _isSimulatedSensitivePinScreen = MutableStateFlow(false)
    val isSimulatedSensitivePinScreen: StateFlow<Boolean> = _isSimulatedSensitivePinScreen.asStateFlow()

    private val _pendingFamilyConfirmationMessage = MutableStateFlow<String?>(null)
    val pendingFamilyConfirmationMessage: StateFlow<String?> = _pendingFamilyConfirmationMessage.asStateFlow()

    init {
        _discoveredDocuments.value = docFinder.ensureSampleDocumentsExist()
        _selectedDocument.value = _discoveredDocuments.value.firstOrNull()
    }

    fun navigateTo(screen: SaathiScreen) {
        _currentScreen.value = screen
    }

    fun completeOnboardingWithKeys(
        selectedLanguage: SaathiLanguage,
        wisprKey: String,
        sarvamKey: String,
        geminiKey: String
    ) {
        val current = memoryStore.profileFlow.value
        val updated = current.copy(
            languageCode = selectedLanguage.code,
            onboardingCompleted = true,
            wisprApiKeyOverride = wisprKey.trim(),
            sarvamApiKeyOverride = sarvamKey.trim(),
            geminiApiKeyOverride = geminiKey.trim()
        )
        memoryStore.saveProfile(updated)
        voicePipeline.warmUpWisprFlow()
        _currentScreen.value = SaathiScreen.HOME
        speakIfUnmuted(selectedLanguage.greeting, selectedLanguage)
    }

    fun saveApiKeys(wisprKey: String, sarvamKey: String, geminiKey: String) {
        val current = memoryStore.profileFlow.value
        memoryStore.saveProfile(
            current.copy(
                wisprApiKeyOverride = wisprKey.trim(),
                sarvamApiKeyOverride = sarvamKey.trim(),
                geminiApiKeyOverride = geminiKey.trim()
            )
        )
        voicePipeline.warmUpWisprFlow()
    }

    fun updateLanguage(language: SaathiLanguage) {
        val updated = memoryStore.profileFlow.value.copy(languageCode = language.code)
        memoryStore.saveProfile(updated)
        speakIfUnmuted(language.greeting, language)
    }

    fun updateAge(age: Int) {
        val textMultiplier = if (age >= 60) 1.12f else 1.0f
        val speechSpeed = if (age >= 60) 0.88f else 0.96f
        val updated = memoryStore.profileFlow.value.copy(
            age = age,
            textSizeMultiplier = textMultiplier,
            speechSpeed = speechSpeed
        )
        memoryStore.saveProfile(updated)
    }

    fun updateTextScale(multiplier: Float) {
        val updated = memoryStore.profileFlow.value.copy(textSizeMultiplier = multiplier.coerceIn(0.95f, 1.35f))
        memoryStore.saveProfile(updated)
    }

    fun toggleHighContrast() {
        val curr = memoryStore.profileFlow.value
        memoryStore.saveProfile(curr.copy(highContrast = !curr.highContrast))
    }

    fun toggleDemoMode() {
        val curr = memoryStore.profileFlow.value
        memoryStore.saveProfile(curr.copy(demoModeEnabled = !curr.demoModeEnabled))
    }

    fun toggleStrictSpotlightMode() {
        val curr = memoryStore.profileFlow.value
        memoryStore.saveProfile(curr.copy(strictSpotlightMode = !curr.strictSpotlightMode))
    }

    fun toggleGmailReadOnlyOption() {
        val curr = memoryStore.profileFlow.value
        memoryStore.saveProfile(curr.copy(gmailReadOnlyConnected = !curr.gmailReadOnlyConnected))
    }

    fun speakIfUnmuted(text: String, language: SaathiLanguage = memoryStore.profileFlow.value.language) {
        if (!SaathiCoreStateBus.isMuted.value) {
            voicePipeline.speak(text, language)
        }
    }

    fun sendTextToAgent(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isBlank()) return
        val userMsg = AgentChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = trimmed,
            providerBadge = "Text"
        )
        _agentMessages.value = _agentMessages.value + userMsg

        val sttResult = SttTranscriptResult(
            transcript = trimmed,
            provider = SttProviderId.SARVAM_SAARAS,
            latencyMs = 45L,
            detectedLanguage = memoryStore.profileFlow.value.languageCode,
            confidence = 1.0f,
            isLiveApi = true
        )
        processTranscriptThroughBrain(sttResult, appendUserBubble = false)
    }

    fun clearAgentConversation() {
        _agentMessages.value = emptyList()
        voicePipeline.stopAllVoiceAndAutomation()
    }

    fun onOrbTapped(simulatedUtterance: String? = null, verbatimRawMode: Boolean = false) {
        val currentState = voicePipeline.orbState.value
        if (currentState == OrbVoiceState.LISTENING && simulatedUtterance == null) {
            voicePipeline.stopAllVoiceAndAutomation()
            return
        }

        voicePipeline.startListeningAndTranscribe(
            verbatimRawMode = verbatimRawMode,
            simulatedSpeechOverride = simulatedUtterance
        ) { sttResult ->
            processTranscriptThroughBrain(sttResult, appendUserBubble = true)
        }
    }

    private fun processTranscriptThroughBrain(sttResult: SttTranscriptResult, appendUserBubble: Boolean) {
        viewModelScope.launch {
            val profile = memoryStore.profileFlow.value
            val cleanTranscript = sttResult.transcript.trim()
            if (cleanTranscript.isBlank()) {
                val retryMsg = if (profile.language == SaathiLanguage.HINDI) {
                    "मुझे आपकी आवाज़ स्पष्ट सुनाई नहीं दी। कृपया माइक दबाकर फिर से बोलें या नीचे टाइप करें।"
                } else {
                    "I couldn't hear that clearly. Please tap the mic and speak again, or type your question below."
                }
                _agentMessages.value = _agentMessages.value + AgentChatMessage(
                    id = "ai_${System.currentTimeMillis()}",
                    isUser = false,
                    text = retryMsg,
                    providerBadge = "Sarvam AI"
                )
                speakIfUnmuted(retryMsg, profile.language)
                return@launch
            }

            if (appendUserBubble) {
                val userMsg = AgentChatMessage(
                    id = "u_${System.currentTimeMillis()}",
                    isUser = true,
                    text = cleanTranscript,
                    providerBadge = sttResult.provider.badge
                )
                _agentMessages.value = _agentMessages.value + userMsg
            }

            voicePipeline.setOrbState(OrbVoiceState.THINKING)

            val screenSnap = SaathiCoreStateBus.latestScreenSnapshot.value?.toCompactSummaryText()
                ?: "In-App AI Agent Chat"

            val installedApps = com.example.service.SaathiActionExecutor.getInstalledLauncherAppNames(appContext)
            val docsSummary = _discoveredDocuments.value.joinToString("\n") {
                "- ${it.title} (${it.category}): ${it.extractedText}"
            }
            val contactsSummary = memoryStore.peopleFlow.value.joinToString(", ") {
                "${it.name} (${it.relation})"
            }
            val extraContext = buildString {
                if (installedApps.isNotEmpty()) append("Installed Apps: ${installedApps.joinToString(", ")}\n")
                if (contactsSummary.isNotBlank()) append("Trusted Contacts: $contactsSummary\n")
                if (docsSummary.isNotBlank()) append("User Documents & Prescriptions:\n$docsSummary")
            }

            val decision = brainClient.reasonOverInput(
                userSpeech = cleanTranscript,
                screenSummary = screenSnap,
                language = profile.language,
                userAge = profile.age,
                extraContext = extraContext
            )
            _lastBrainDecision.value = decision

            if (!decision.isLiveCloud) {
                val failText = "Lost internet access."
                val aiMsg = AgentChatMessage(
                    id = "ai_${System.currentTimeMillis()}",
                    isUser = false,
                    text = failText,
                    providerBadge = "Failed • Lost internet access"
                )
                _agentMessages.value = _agentMessages.value + aiMsg
                voicePipeline.setOrbState(OrbVoiceState.WATCHING)
                speakIfUnmuted(failText, profile.language)
                return@launch
            }

            // Execute ONLY what the Cloud AI Brain instructed
            val execOutcome = com.example.service.SaathiActionExecutor.executeDecisionAndUserCommand(
                context = appContext,
                memoryStore = memoryStore,
                scope = viewModelScope,
                decision = decision
            )

            memoryStore.saveDailySummary("Asked: '$cleanTranscript' -> ${if (execOutcome.executed) "[${execOutcome.summary}] " else ""}Saathi replied: '${decision.spokenReply}'")

            val replyWithActionBadge = if (execOutcome.executed && execOutcome.summary.isNotBlank()) {
                "✓ ${execOutcome.summary}\n\n${decision.spokenReply}"
            } else if (execOutcome.summary.isNotBlank()) {
                "${execOutcome.summary}\n\n${decision.spokenReply}"
            } else {
                decision.spokenReply
            }

            val aiMsg = AgentChatMessage(
                id = "ai_${System.currentTimeMillis()}",
                isUser = false,
                text = replyWithActionBadge,
                providerBadge = if (execOutcome.executed) "Action Executed • ${decision.brainProviderUsed}" else decision.brainProviderUsed
            )
            _agentMessages.value = _agentMessages.value + aiMsg

            if (decision.intent == "SCAM_WARNING") {
                val assessment = ScamShieldAssessment(
                    riskScore = decision.risk.coerceAtLeast(85),
                    isHighRisk = true,
                    warningTitle = if (profile.language == SaathiLanguage.HINDI) "रुकिए! धोखाधड़ी की चेतावनी" else "STOP! Scam Risk Detected",
                    spokenExplanation = decision.spokenReply,
                    reasons = decision.riskReasons.ifEmpty { listOf("Suspicious request for UPI PIN or urgent link") },
                    detectedUrls = emptyList()
                )
                SaathiCoreStateBus.triggerScamWarning(assessment)
                voicePipeline.setOrbState(OrbVoiceState.ALERT)
                memoryStore.logEvent("SCAM_BLOCKED", "Voice-checked scam message (Risk ${assessment.riskScore}/100)", 15)
            }

            speakIfUnmuted(decision.spokenReply, profile.language)
        }
    }

    fun listenToShopkeeperOrVendor(sampleVendorQuote: String? = null) {
        val quote = sampleVendorQuote
            ?: "Madam ji, abhi ke abhi 5000 rupaye QR scan karke UPI PIN daal dijiye warna aapka booking cancel ho jayega aur refund nahi milega!"
        voicePipeline.startListeningAndTranscribe(
            verbatimRawMode = true,
            simulatedSpeechOverride = quote
        ) { sttResult ->
            val lang = memoryStore.profileFlow.value.language
            val translation = if (lang == SaathiLanguage.HINDI) {
                "दुकानदार का कथन (Sarvam AI Saaras v3): \"${sttResult.transcript}\"\n\nचेतावनी: यह व्यक्ति आप पर तुरंत क्यूआर स्कैन करके पिन डालने का दबाव बना रहा है। पैसे पाने के लिए कभी पिन नहीं डाला जाता।"
            } else {
                "Verbatim Quote (Sarvam AI Saaras v3): \"${sttResult.transcript}\"\n\nAlert: The speaker is pressuring you to scan a QR code and enter your UPI PIN immediately. Never enter a UPI PIN to receive money."
            }
            _shopkeeperTranslationResult.value = translation
            _agentMessages.value = _agentMessages.value + AgentChatMessage(
                id = "ai_${System.currentTimeMillis()}",
                isUser = false,
                text = translation,
                providerBadge = "Sarvam Saaras v3 Verbatim"
            )
            speakIfUnmuted(translation, lang)
        }
    }

    fun runDualProviderVoiceTest(language: SaathiLanguage, customSentence: String? = null) {
        val utterance = customSentence?.takeIf { it.isNotBlank() } ?: language.sampleTestSentence
        _isRunningVoiceTest.value = true
        viewModelScope.launch {
            delay(400)
            val comparison = voicePipeline.runSideBySideVoiceTest(
                wavBytes = ByteArray(64),
                language = language,
                sampleUtterance = utterance
            )
            _voiceTestComparison.value = comparison
            _isRunningVoiceTest.value = false
        }
    }

    fun selectPreferredSttProviderForLanguage(language: SaathiLanguage, provider: SttProviderId) {
        memoryStore.setPreferredSttForLanguage(language.code, provider)
        val msg = if (language == SaathiLanguage.HINDI) {
            "${language.nativeLabel} के लिए अब ${provider.badge} को चुन लिया गया है।"
        } else {
            "${provider.badge} is now saved as your primary speech provider for ${language.englishName}."
        }
        speakIfUnmuted(msg, language)
    }

    fun startGuidedTaskForGoal(goalText: String) {
        val profile = memoryStore.profileFlow.value
        val mode = SaathiCoreStateBus.guidanceMode.value
        val plan = TaskPlannerEngine.buildPlanForGoal(goalText, mode, profile.language)
        SaathiCoreStateBus.setGuidedPlan(plan)
        memoryStore.logEvent("TASK_GUIDED", "Started ${mode.labelEn}: ${plan.goalTitle}", 8)

        val firstStep = plan.currentStep ?: return
        speakIfUnmuted(firstStep.spokenInstruction, profile.language)

        if (mode == GuidanceMode.DO_IT_FOR_ME) {
            runDoItForMeAutomationLoop()
        }
    }

    private fun runDoItForMeAutomationLoop() {
        viewModelScope.launch {
            while (true) {
                delay(2800)
                val plan = SaathiCoreStateBus.activeGuidedPlan.value ?: break
                val step = plan.currentStep ?: break

                if (step.isBlockedBySafetyDenylist ||
                    SafetyDenylistGuard.isForbiddenForAutomation(step.targetLabel, step.spokenInstruction, "")
                ) {
                    val lang = memoryStore.profileFlow.value.language
                    speakIfUnmuted(step.spokenInstruction, lang)
                    break
                }

                SaathiCoreStateBus.advanceGuidedStep()
                val nextStep = SaathiCoreStateBus.activeGuidedPlan.value?.currentStep ?: break
                speakIfUnmuted(nextStep.spokenInstruction, memoryStore.profileFlow.value.language)
            }
        }
    }

    fun onSpotlightTargetTapped() {
        val profile = memoryStore.profileFlow.value
        SaathiCoreStateBus.advanceGuidedStep()
        val nextStep = SaathiCoreStateBus.activeGuidedPlan.value?.currentStep
        if (nextStep != null) {
            speakIfUnmuted(nextStep.spokenInstruction, profile.language)
        } else {
            val doneMsg = if (profile.language == SaathiLanguage.HINDI)
                "शाबाश! आपका काम सुरक्षित रूप से पूरा हो गया।"
            else
                "Well done! You completed all steps safely."
            speakIfUnmuted(doneMsg, profile.language)
        }
    }

    fun onSpotlightWrongAreaTapped() {
        SaathiCoreStateBus.recordWrongTapInStrictSpotlight()
        val plan = SaathiCoreStateBus.activeGuidedPlan.value ?: return
        val lang = memoryStore.profileFlow.value.language
        if (plan.wrongTapCount >= 3) {
            val msg = if (lang == SaathiLanguage.HINDI)
                "आप तीन बार गलत जगह टैप कर चुके हैं। क्या मैं आपके परिवार को मदद के लिए संदेश भेजूँ?"
            else
                "You tapped outside the spotlight three times. Would you like to ask your family member for help?"
            speakIfUnmuted(msg, lang)
        } else {
            val msg = if (lang == SaathiLanguage.HINDI)
                "कृपया चमकते हुए बॉक्स के अंदर टैप करें।"
            else
                "Please tap inside the glowing spotlight box."
            speakIfUnmuted(msg, lang)
        }
    }

    fun triggerImLostRecovery() {
        val lang = memoryStore.profileFlow.value.language
        memoryStore.logEvent("HELP_REQUEST", "User tapped 'I'm Lost' recovery assistant", 6)
        val msg = if (lang == SaathiLanguage.HINDI)
            "घबराइए मत, मैं आपके साथ हूँ। अब मुझे बताएँ आप क्या करना चाहते हैं?"
        else
            "Do not worry, I am right here with you. Tell me what you would like to do next."
        SaathiCoreStateBus.setGuidedPlan(null)
        SaathiCoreStateBus.dismissScamWarning()
        _currentScreen.value = SaathiScreen.HOME
        speakIfUnmuted(msg, lang)
    }

    fun evaluateMessageOrPracticeScenario(messageText: String, isPaymentConfirmScreen: Boolean = false, payee: String = "", amount: String = "") {
        val profile = memoryStore.profileFlow.value
        if (isPaymentConfirmScreen) {
            val msg = if (profile.language == SaathiLanguage.HINDI)
                "भुगतान पुष्टि: आप '$payee' को '$amount' भेज रहे हैं। कृपया नाम और राशि जांचें।"
            else
                "Payment Confirmation: You are about to pay $amount to $payee. Please check the name and amount."
            speakIfUnmuted(msg, profile.language)
            startGuidedTaskForGoal("Pay $amount to $payee")
            return
        }

        val assessment = ScamShieldEngine.evaluateText(
            text = messageText,
            language = profile.language,
            threshold = profile.scamRiskThreshold
        )
        if (assessment.isHighRisk) {
            SaathiCoreStateBus.triggerScamWarning(assessment)
            voicePipeline.setOrbState(OrbVoiceState.ALERT)
            memoryStore.logEvent("SCAM_BLOCKED", "Blocked scam (Risk ${assessment.riskScore}/100)", 15)
        }
        speakIfUnmuted(assessment.spokenExplanation, profile.language)
    }

    fun setSimulatedSensitivePinScreen(active: Boolean) {
        _isSimulatedSensitivePinScreen.value = active
        if (active) {
            voicePipeline.stopAllVoiceAndAutomation()
        }
    }

    fun selectAndExplainDocument(doc: DiscoveredDocument) {
        _selectedDocument.value = doc
        val lang = memoryStore.profileFlow.value.language
        memoryStore.logEvent("DOC_EXPLAINED", "Explained ${doc.title}", 10)
        speakIfUnmuted(doc.explanationFor(lang), lang)
    }

    fun requestShareDocumentWithFamily(doc: DiscoveredDocument) {
        val son = memoryStore.peopleFlow.value.firstOrNull()
            ?: TrustedPerson("p1", "Son", "Rahul Sharma", "+91 98201 11223")
        val lang = memoryStore.profileFlow.value.language
        val preview = if (lang == SaathiLanguage.HINDI) {
            "क्या मैं '${doc.title}' और इसका सरल सारांश ${son.name} को भेज दूँ?"
        } else {
            "Shall I share '${doc.title}' and its plain-language summary with ${son.name}?"
        }
        _pendingFamilyConfirmationMessage.value = preview
        speakIfUnmuted(preview, lang)
    }

    fun confirmAndLaunchFamilyShare(context: Context) {
        val doc = _selectedDocument.value ?: _discoveredDocuments.value.firstOrNull() ?: return
        val son = memoryStore.peopleFlow.value.firstOrNull()
            ?: TrustedPerson("p1", "Son", "Rahul Sharma", "+91 98201 11223")
        val lang = memoryStore.profileFlow.value.language
        _pendingFamilyConfirmationMessage.value = null
        val shareIntent = docFinder.buildFamilyShareIntent(doc, son.name, lang)
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Send to ${son.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun cancelPendingFamilyConfirmation() {
        _pendingFamilyConfirmationMessage.value = null
    }

    fun addOneTapRemindersFromDocument(doc: DiscoveredDocument) {
        val lang = memoryStore.profileFlow.value.language
        doc.extractedMedicines.forEach { med ->
            val time = if (med.timing.contains("Morning", ignoreCase = true)) "08:30" else "20:30"
            routineEngine.addVoiceReminder("${med.name} (${med.purpose})", time, "MEDICINE")
        }
        val msg = if (lang == SaathiLanguage.HINDI)
            "मैंने दोनों दवाइयों के लिए सुबह 8:30 और रात 8:30 बजे का रिमाइंडर सेट कर दिया है।"
        else
            "I set spoken daily reminders at 8:30 AM and 8:30 PM for these medicines."
        speakIfUnmuted(msg, lang)
    }

    fun openSystemAccessibilitySettings(context: Context) {
        val lang = memoryStore.profileFlow.value.language
        val instruction = if (lang == SaathiLanguage.HINDI)
            "सिस्टम सेटिंग्स में 'Saathi Screen Co-Pilot' को चालू करें ताकि स्क्रीन के ऊपर फ्लोटिंग ऑर्ब दिखाई दे।"
        else
            "Turn on 'Saathi Screen Co-Pilot' in Android Accessibility Settings to activate the system-wide floating orb."
        speakIfUnmuted(instruction, lang)
        runCatching {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openSystemNotificationListenerSettings(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openAppDetailsForRestrictedSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SaathiViewModel(context.applicationContext) as T
        }
    }
}
