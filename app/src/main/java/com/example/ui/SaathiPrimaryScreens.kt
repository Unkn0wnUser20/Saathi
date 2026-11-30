package com.example.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.brain.SaathiBrainDecision
import com.example.config.SaathiLanguage
import com.example.config.SttProviderId
import com.example.guide.GuidanceMode
import com.example.memory.AgentChatMessage
import com.example.memory.SaathiEventLog
import com.example.memory.UserProfile
import com.example.ui.theme.DeepTealSecondary
import com.example.ui.theme.SafeEmeraldGreen
import com.example.ui.theme.SaffronPrimary
import com.example.voice.DualVoiceTestComparison
import com.example.voice.OrbVoiceState
import com.example.voice.SttTranscriptResult
import kotlinx.coroutines.launch

/**
 * 2-Step Clean Onboarding Flow (No Embedded API Keys):
 * - Step 1: Choose language & allow permissions (Floating Orb + Mic), then click "Next".
 * - Step 2: User enters their own Gemini API Key and/or Sarvam AI API Key before entering the app.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialLanguage: SaathiLanguage,
    initialWisprKey: String,
    initialSarvamKey: String,
    initialGeminiKey: String,
    isAccessibilityEnabled: Boolean,
    onSpeakGreeting: (SaathiLanguage) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onFinishOnboarding: (SaathiLanguage, String, String, String) -> Unit
) {
    var selectedLang by remember { mutableStateOf(initialLanguage) }
    var step by remember { mutableIntStateOf(1) }
    var geminiKey by remember { mutableStateOf(initialGeminiKey) }
    var sarvamKey by remember { mutableStateOf(initialSarvamKey) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showSarvamKey by remember { mutableStateOf(false) }
    var keyValidationError by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        step = 2
    }

    val isHindi = (selectedLang == SaathiLanguage.HINDI)

    Surface(
        color = Color(0xFFFFFFFF),
        contentColor = Color(0xFF0F172A),
        modifier = Modifier.fillMaxSize()
    ) {
        if (step == 1) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF2563EB),
                                        Color(0xFF4F46E5),
                                        Color(0xFFF59E0B)
                                    )
                                )
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Saathi • Step 1 of 2",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF2563EB),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isHindi) "भाषा और अनुमतियाँ" else "Language & Permissions",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFF0F172A),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isHindi) "अपनी भाषा चुनें और फ्लोटिंग ऑर्ब अनुमति दें" else "Choose your language, allow permissions, then tap Next",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SaathiLanguage.entries.forEach { lang ->
                        val isSelected = (lang == selectedLang)
                        Surface(
                            color = if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                            contentColor = Color(0xFF0F172A),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .widthIn(min = 142.dp)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color(0xFF2563EB) else Color(0xFFE2E8F0),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    selectedLang = lang
                                    onSpeakGreeting(lang)
                                }
                                .testTag("lang_btn_${lang.code}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = lang.nativeLabel,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color(0xFF2563EB) else Color(0xFF0F172A)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = lang.englishName,
                                    fontSize = 12.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("perm_btn_accessibility")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessibilityNew,
                            contentDescription = null,
                            tint = if (isAccessibilityEnabled) SafeEmeraldGreen else Color(0xFF2563EB)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isAccessibilityEnabled) {
                                if (isHindi) "फ्लोटिंग ऑर्ब चालू है ✓" else "Floating Orb Permission Enabled ✓"
                            } else {
                                if (isHindi) "होम स्क्रीन फ्लोटिंग ऑर्ब अनुमति दें" else "Allow Floating Orb Over All Apps"
                            },
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2563EB),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        Text(
                            text = if (isHindi) "आगे बढ़ें (Next)" else "Next: Enter API Keys",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next")
                    }
                }
            }
        } else {
            val hasAtLeastOneKey = geminiKey.trim().isNotBlank() || sarvamKey.trim().isNotBlank()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEFF6FF))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "API Keys",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Saathi • Step 2 of 2",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF2563EB),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isHindi) "अपनी API कुंजी दर्ज करें" else "Enter Your API Keys",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFF0F172A),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isHindi)
                            "इस ऐप में कोई भी API कुंजी पहले से नहीं डाली गई है। आगे बढ़ने के लिए अपनी Gemini या Sarvam AI कुंजी दर्ज करें।"
                        else
                            "No API keys are embedded in this build. Enter your own Gemini and/or Sarvam AI API keys to continue. Keys stay encrypted on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = {
                            geminiKey = it
                            keyValidationError = false
                        },
                        label = { Text("Gemini API Key (AIza...)") },
                        placeholder = { Text("Paste your Google AI Gemini API Key") },
                        singleLine = true,
                        visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                Icon(
                                    imageVector = if (showGeminiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showGeminiKey) "Hide Gemini key" else "Show Gemini key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_gemini_key_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = sarvamKey,
                        onValueChange = {
                            sarvamKey = it
                            keyValidationError = false
                        },
                        label = { Text("Sarvam AI API Key") },
                        placeholder = { Text("Paste your Sarvam AI Subscription Key") },
                        singleLine = true,
                        visualTransformation = if (showSarvamKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showSarvamKey = !showSarvamKey }) {
                                Icon(
                                    imageVector = if (showSarvamKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showSarvamKey) "Hide Sarvam key" else "Show Sarvam key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_sarvam_key_input")
                    )

                    if (keyValidationError) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isHindi)
                                "कृपया कम से कम एक API कुंजी (Gemini या Sarvam AI) दर्ज करें।"
                            else
                                "Please enter at least one API key (Gemini or Sarvam AI) to continue.",
                            color = Color(0xFFDC2626),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (hasAtLeastOneKey) {
                                onFinishOnboarding(
                                    selectedLang,
                                    "",
                                    sarvamKey.trim(),
                                    geminiKey.trim()
                                )
                            } else {
                                keyValidationError = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hasAtLeastOneKey) Color(0xFF2563EB) else Color(0xFF94A3B8),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("finish_onboarding_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isHindi) "साथी शुरू करें" else "Continue to Saathi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = { step = 1 },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("onboarding_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "पीछे जाएँ (Permissions)" else "Back to Permissions",
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean White Minimalist Gemini-Style AI Agent Interface (`SaathiHomeScreen`):
 * - Pure white (`#FFFFFF`) background with soft slate cards (`#F8FAFC`) and deep navy typography (`#0F172A`).
 * - Collapsible Left Navigation Drawer (`ModalNavigationDrawer`) specifically built for Saathi:
 *   1. Instant Language Switcher (change speaking/listening language in 1 tap from the sidebar)
 *   2. Actions Completed log (live history of apps opened, Play Store searches, messages typed, scams blocked)
 *   3. Previous Conversations & New Chat button
 *   4. Floating Orb & Screen Co-Pilot controls
 * - Quick Action Chips on the main canvas to test/execute real tasks immediately:
 *   "Open Play Store & Search WhatsApp", "Open Instagram & Message Rahul", "Open YouTube & Search Music", "Check Screen for Scams".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaathiHomeScreen(
    profile: UserProfile,
    orbState: OrbVoiceState,
    messages: List<AgentChatMessage>,
    events: List<SaathiEventLog> = emptyList(),
    lastSttResult: SttTranscriptResult?,
    lastBrainDecision: SaathiBrainDecision?,
    guidanceMode: GuidanceMode,
    isAccessibilityConnected: Boolean,
    onTapVoiceMic: () -> Unit,
    onSendTextPrompt: (String) -> Unit,
    onSelectLanguage: (SaathiLanguage) -> Unit = {},
    onClearChat: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onNavigate: (SaathiScreen) -> Unit
) {
    val lang = profile.language
    val isHindi = (lang == SaathiLanguage.HINDI)
    var promptText by remember { mutableStateOf("") }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onTapVoiceMic()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "orbBreathing")
    val activeScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (orbState == OrbVoiceState.LISTENING || orbState == OrbVoiceState.THINKING || orbState == OrbVoiceState.SPEAKING) 1.15f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (orbState == OrbVoiceState.LISTENING) 480 else 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbScale"
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFFF8FAFC),
                drawerContentColor = Color(0xFF0F172A),
                modifier = Modifier.width(320.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Drawer Header + New Action/Chat Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFF2563EB), Color(0xFFF59E0B))
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Saathi AI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                onClearChat()
                                scope.launch { drawerState.close() }
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isHindi) "नया चैट" else "New", fontSize = 13.sp)
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE2E8F0))

                    // 1. Sidebar Language Switcher
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = Color(0xFF2563EB),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "बोलने की भाषा (Speaking Language)" else "Speaking Language",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF475569),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SaathiLanguage.entries.forEach { itemLang ->
                                val selected = (itemLang == lang)
                                Surface(
                                    color = if (selected) Color(0xFF2563EB) else Color.White,
                                    contentColor = if (selected) Color.White else Color(0xFF0F172A),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) Color(0xFF2563EB) else Color(0xFFCBD5E1),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            onSelectLanguage(itemLang)
                                        }
                                ) {
                                    Text(
                                        text = itemLang.nativeLabel,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE2E8F0))

                    // 2. Actions Completed Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.TaskAlt,
                                contentDescription = null,
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "पूरे किए गए कार्य (Actions Completed)" else "Actions Completed",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF475569),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (events.isEmpty()) {
                            Text(
                                text = if (isHindi) "अभी तक कोई कार्य लॉग नहीं हुआ" else "No actions executed yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        } else {
                            events.take(6).forEach { ev ->
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = ev.detail,
                                            fontSize = 13.sp,
                                            color = Color(0xFF0F172A),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${ev.type} • ${ev.timestamp}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE2E8F0))

                    // 3. Previous Conversations Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                tint = Color(0xFF2563EB),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "पिछली बातचीत (Conversations)" else "Previous Conversations",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF475569),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        val userQuestions = messages.filter { it.isUser }
                        if (userQuestions.isEmpty()) {
                            Text(
                                text = if (isHindi) "कोई पिछली बातचीत नहीं" else "Ask Saathi to open an app or answer a question",
                                fontSize = 12.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        } else {
                            userQuestions.reversed().take(5).forEach { q ->
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                                        .clickable {
                                            onSendTextPrompt(q.text)
                                            scope.launch { drawerState.close() }
                                        }
                                ) {
                                    Text(
                                        text = q.text,
                                        fontSize = 13.sp,
                                        color = Color(0xFF0F172A),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE2E8F0))

                    // 4. Quick Tools & Floating Orb Controls
                    OutlinedButton(
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenAccessibilitySettings()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = Color(0xFF2563EB))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "होम स्क्रीन फ्लोटिंग ऑर्ब" else "Launch Floating Orb Over Phone",
                            color = Color(0xFF0F172A)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigate(SaathiScreen.PRACTICE)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFFEF4444))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "स्कैम और लिंक सुरक्षा टेस्ट" else "Malicious Link & Scam Shield",
                            color = Color(0xFF0F172A)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch { drawerState.close() }
                            onNavigate(SaathiScreen.SETTINGS)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFF475569))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "सेटिंग्स और भाषा" else "Settings & Voice Config",
                            color = Color(0xFF0F172A)
                        )
                    }
                }
            }
        }
    ) {
        // Main White Minimalist Gemini-Style Workspace
        Surface(
            color = Color(0xFFFFFFFF),
            contentColor = Color(0xFF0F172A),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Clean Minimalist Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("agent_top_menu_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open Sidebar",
                                tint = Color(0xFF0F172A)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Saathi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable { scope.launch { drawerState.open() } }
                        ) {
                            Text(
                                text = lang.nativeLabel,
                                fontSize = 12.sp,
                                color = Color(0xFF2563EB),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (messages.isNotEmpty()) {
                            IconButton(onClick = onClearChat) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Clear Chat",
                                    tint = Color(0xFF64748B)
                                )
                            }
                        }
                        Surface(
                            color = if (isAccessibilityConnected) Color(0xFFECFDF5) else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .clickable { onOpenAccessibilitySettings() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isAccessibilityConnected) Color(0xFF10B981) else Color(0xFF2563EB)
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isAccessibilityConnected) {
                                        if (isHindi) "ऑर्ब लाइव" else "Orb Live"
                                    } else {
                                        if (isHindi) "ऑर्ब चालू करें" else "Launch Orb"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                        }
                    }
                }

                // Center Gemini-Style Canvas or Conversation Stream
                if (messages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // Breathing Luminous AI Orb
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(116.dp)
                                .scale(activeScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF2563EB),
                                            Color(0xFF4F46E5),
                                            Color(0xFFF59E0B)
                                        )
                                    )
                                )
                                .border(
                                    width = 3.dp,
                                    color = when (orbState) {
                                        OrbVoiceState.LISTENING -> Color(0xFFF59E0B)
                                        OrbVoiceState.SPEAKING -> Color(0xFF10B981)
                                        else -> Color(0xFFDBEAFE)
                                    },
                                    shape = CircleShape
                                )
                                .clickable { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                                .testTag("center_agent_orb")
                        ) {
                            Icon(
                                imageVector = if (orbState == OrbVoiceState.LISTENING) Icons.Default.Mic else Icons.Default.AutoAwesome,
                                contentDescription = "Tap to Speak",
                                tint = Color.White,
                                modifier = Modifier.size(48.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Text(
                            text = when (orbState) {
                                OrbVoiceState.LISTENING -> if (isHindi) "सुन रहा हूँ... बोलिए" else "Listening... Speak naturally"
                                OrbVoiceState.THINKING -> if (isHindi) "Cloud AI ब्रेन से पूछ रहा हूँ..." else "Asking Cloud AI Brain..."
                                OrbVoiceState.SPEAKING -> if (isHindi) "साथी बोल रहा है..." else "Speaking..."
                                else -> if (isHindi) "नमस्ते, मैं आपके लिए क्या करूँ?" else "Hello, what can I do for you?"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (isHindi)
                                "बोलकर या नीचे क्लिक करके कोई भी ऐप खोलें, Play Store पर खोजें, या संदेश भेजें।"
                            else
                                "Tap the orb to speak, or tap a task below to open apps, search Play Store, or type messages.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        // Executable Quick Action Cards (Gemini-Style Suggestion Pills)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val quickTasks = if (isHindi) {
                                listOf(
                                    "Play Store खोलो और WhatsApp इंस्टॉल करने में मदद करो" to "Play Store खोलता है और WhatsApp खोजता है",
                                    "Open Instagram and message Rahul Hello" to "Instagram खोलता है और राहुल को संदेश टाइप करता है",
                                    "Open YouTube and search for Bhajan music" to "YouTube खोलता है और संगीत खोजता है",
                                    "Open Chrome and search weather today" to "Chrome ब्राउज़र में आज का मौसम खोजता है"
                                )
                            } else {
                                listOf(
                                    "Open Play Store and install WhatsApp" to "Launches Google Play Store search & highlights Install",
                                    "Open Instagram and message Rahul Hello" to "Opens Instagram and inputs your message",
                                    "Open YouTube and search relaxing music" to "Launches YouTube and searches keywords",
                                    "Open Chrome and search latest news" to "Opens browser and runs your search"
                                )
                            }

                            quickTasks.forEach { (command, subtitle) ->
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(18.dp))
                                        .clickable { onSendTextPrompt(command) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = command,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF0F172A)
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = subtitle,
                                                fontSize = 12.sp,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = Color(0xFF2563EB)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    color = if (msg.isUser) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                                    contentColor = Color(0xFF0F172A),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .widthIn(max = 330.dp)
                                        .border(
                                            width = 1.dp,
                                            color = if (msg.isUser) Color(0xFFBFDBFE) else Color(0xFFE2E8F0),
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color(0xFF0F172A)
                                        )
                                        if (msg.providerBadge.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = msg.providerBadge,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF2563EB)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Clean White Minimalist Gemini-Style Bottom Prompt Bar
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(28.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            placeholder = {
                                Text(
                                    text = if (isHindi) "ऐप खोलने, खोजने या संदेश भेजने के लिए कहें..." else "Ask Saathi to open an app, search, or message...",
                                    color = Color(0xFF64748B),
                                    fontSize = 14.sp
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF0F172A),
                                unfocusedTextColor = Color(0xFF0F172A),
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("agent_prompt_input")
                        )

                        IconButton(
                            onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier
                                .size(46.dp)
                                .scale(if (orbState == OrbVoiceState.LISTENING) activeScale else 1.0f)
                                .clip(CircleShape)
                                .background(
                                    if (orbState == OrbVoiceState.LISTENING) Color(0xFFF59E0B) else Color(0xFFE2E8F0)
                                )
                                .testTag("home_tap_to_speak_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Speak",
                                tint = if (orbState == OrbVoiceState.LISTENING) Color.White else Color(0xFF0F172A)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = {
                                if (promptText.isNotBlank()) {
                                    onSendTextPrompt(promptText)
                                    promptText = ""
                                }
                            },
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2563EB))
                                .testTag("agent_send_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceTestScreen(
    profile: UserProfile,
    comparison: DualVoiceTestComparison?,
    isRunning: Boolean,
    providerLogs: List<String>,
    onRunComparison: (SaathiLanguage, String) -> Unit,
    onSelectPreferredProvider: (SaathiLanguage, SttProviderId) -> Unit,
    onTestSarvamBulbulTts: (String, SaathiLanguage) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedLang by remember { mutableStateOf(profile.language) }
    var customInput by remember(selectedLang) { mutableStateOf(selectedLang.sampleTestSentence) }

    LaunchedEffect(selectedLang) {
        onRunComparison(selectedLang, selectedLang.sampleTestSentence)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeaderBar(
            title = "Sarvam AI Voice Pipeline Test",
            subtitle = "Test Sarvam AI Saaras v3 (STT) & Bulbul v3 (TTS)",
            onBack = onBack
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SaathiLanguage.entries.take(8).forEach { lang ->
                FilterChip(
                    selected = (lang == selectedLang),
                    onClick = {
                        selectedLang = lang
                        customInput = lang.sampleTestSentence
                    },
                    label = { Text(lang.nativeLabel) }
                )
            }
        }

        OutlinedTextField(
            value = customInput,
            onValueChange = { customInput = it },
            label = { Text("Sample Spoken Sentence") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_test_utterance_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onRunComparison(selectedLang, customInput) },
                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("run_dual_voice_test_btn")
            ) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Sarvam STT")
            }

            Button(
                onClick = { onTestSarvamBulbulTts(customInput, selectedLang) },
                colors = ButtonDefaults.buttonColors(containerColor = DeepTealSecondary),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("test_sarvam_tts_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sarvam Bulbul v3 TTS")
            }
        }

        if (isRunning) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SaffronPrimary)
            }
        }

        if (comparison != null) {
            ProviderComparisonCard(
                title = "Sarvam AI Saaras v3 (saaras:v3)",
                subtitle = "Primary Indian speech & Hinglish transcription + System Voice Fallback",
                result = comparison.sarvamResult,
                isCurrentlyPreferred = true,
                accentColor = DeepTealSecondary,
                testTag = "use_sarvam_for_lang_btn",
                onSelect = { onSelectPreferredProvider(selectedLang, SttProviderId.SARVAM_SAARAS) }
            )
        }
    }
}

@Composable
private fun ProviderComparisonCard(
    title: String,
    subtitle: String,
    result: SttTranscriptResult,
    isCurrentlyPreferred: Boolean,
    accentColor: Color,
    testTag: String,
    onSelect: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isCurrentlyPreferred) 3.dp else 1.dp,
                color = if (isCurrentlyPreferred) SafeEmeraldGreen else accentColor,
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = accentColor
                )
                Text(
                    text = "${result.latencyMs} ms",
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor
                )
            }

            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "\"${result.transcript}\"",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }

            Button(
                onClick = onSelect,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCurrentlyPreferred) SafeEmeraldGreen else accentColor
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag(testTag)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Active Primary Voice Engine ✓")
            }
        }
    }
}

@Composable
fun ScreenHeaderBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag("screen_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back"
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
