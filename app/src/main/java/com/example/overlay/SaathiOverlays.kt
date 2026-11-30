package com.example.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.SaathiLanguage
import com.example.guide.GuidanceMode
import com.example.guide.GuidedTaskPlan
import com.example.shield.ScamShieldAssessment
import com.example.ui.theme.DeepTealSecondary
import com.example.ui.theme.MarigoldAccent
import com.example.ui.theme.SafeEmeraldGreen
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.ScamAlertRed
import com.example.voice.OrbVoiceState
import kotlin.math.roundToInt

/**
 * Sleek Luminous Floating AI Orb + Live Waveform Caption Bubble + Quick Menu
 * Positioned prominently near the top-right of the screen by default, draggable and edge-snapping.
 * Strictly respects the user's selected single language (no mixed Hindi/English strings).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SaathiFloatingOrbAndCaptionOverlay(
    orbState: OrbVoiceState,
    liveCaption: String,
    waveformAmplitudes: List<Float>,
    guidanceMode: GuidanceMode,
    isMenuExpanded: Boolean,
    isMuted: Boolean,
    isSensitiveScreenGuardActive: Boolean,
    language: SaathiLanguage,
    onOrbTap: () -> Unit,
    onOrbLongPress: () -> Unit,
    onStopAll: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleGuidanceMode: () -> Unit,
    onImLost: () -> Unit,
    onReplayLastCaption: () -> Unit,
    onDismissMenu: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isHindi = (language == SaathiLanguage.HINDI)
    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (orbState == OrbVoiceState.LISTENING || orbState == OrbVoiceState.SPEAKING) 1.18f else 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val ringColor = when (orbState) {
        OrbVoiceState.WATCHING -> Color(0xFF38BDF8) // Luminous Cyan
        OrbVoiceState.LISTENING -> Color(0xFFF59E0B) // Warm Amber
        OrbVoiceState.THINKING -> Color(0xFFA855F7) // Violet Glow
        OrbVoiceState.SPEAKING -> Color(0xFF10B981) // Emerald Glow
        OrbVoiceState.ALERT -> ScamAlertRed
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val orbSizePx = with(density) { 68.dp.toPx() }

        // Default position: Top-right floating orb
        var offsetX by remember(maxWidthPx) {
            mutableFloatStateOf((maxWidthPx - orbSizePx - 32f).coerceAtLeast(16f))
        }
        var offsetY by remember(maxHeightPx) {
            mutableFloatStateOf(with(density) { 78.dp.toPx() })
        }

        // Sensitive-Screen Privacy Chip
        AnimatedVisibility(
            visible = isSensitiveScreenGuardActive,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            Surface(
                color = Color(0xFF111827),
                contentColor = Color.White,
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(24.dp))
                    .testTag("sensitive_screen_privacy_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi)
                            "आपकी सुरक्षा के लिए साथी यहाँ नहीं देख रहा है"
                        else
                            "Saathi is not looking here, for your safety",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Live Caption Bubble while listening or speaking
        AnimatedVisibility(
            visible = liveCaption.isNotBlank() && (orbState == OrbVoiceState.LISTENING || orbState == OrbVoiceState.SPEAKING),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 86.dp, start = 16.dp, end = 96.dp)
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF111827).copy(alpha = 0.95f),
                    contentColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ringColor.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("live_caption_bubble")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(ringColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (orbState) {
                                    OrbVoiceState.LISTENING -> if (isHindi) "सुन रहा हूँ..." else "Listening..."
                                    OrbVoiceState.SPEAKING -> if (isHindi) "बोल रहा हूँ..." else "Speaking..."
                                    else -> "Saathi"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = ringColor
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onReplayLastCaption,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("caption_replay_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Replay",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onStopAll,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("caption_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop",
                                    tint = ScamAlertRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        waveformAmplitudes.forEach { amp ->
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height((amp * 18f).coerceIn(3f, 18f).dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ringColor)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = liveCaption,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                }
            }
        }

        // Long-Press Orb Menu
        AnimatedVisibility(
            visible = isMenuExpanded,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 154.dp, end = 20.dp)
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF111827),
                    contentColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
                modifier = Modifier
                    .widthIn(max = 250.dp)
                    .border(1.dp, Color(0xFF374151), RoundedCornerShape(22.dp))
                    .testTag("orb_quick_menu")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "साथी ऑर्ब" else "Saathi Orb",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF38BDF8)
                        )
                        IconButton(onClick = onDismissMenu, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    Button(
                        onClick = {
                            onStopAll()
                            onDismissMenu()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ScamAlertRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("orb_menu_stop")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHindi) "रोकें" else "Stop")
                    }

                    ElevatedButton(
                        onClick = onToggleGuidanceMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("orb_menu_toggle_mode")
                    ) {
                        Icon(Icons.Default.PanTool, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (guidanceMode == GuidanceMode.GUIDE_ME) {
                                if (isHindi) "मोड: रास्ता दिखाएँ" else "Mode: Guide Me"
                            } else {
                                if (isHindi) "मोड: मेरे लिए करें" else "Mode: Do It For Me"
                            }
                        )
                    }

                    ElevatedButton(
                        onClick = {
                            onImLost()
                            onDismissMenu()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("orb_menu_im_lost")
                    ) {
                        Icon(Icons.Default.Explore, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHindi) "मैं अटक गया हूँ" else "I'm Lost")
                    }

                    OutlinedButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("orb_menu_mute")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isMuted) {
                                if (isHindi) "आवाज़ चालू करें" else "Unmute"
                            } else {
                                if (isHindi) "म्यूट करें" else "Mute"
                            },
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Sleek Luminous Floating AI Orb
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size((66 * pulseScale).dp)
                .shadow(18.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFF59E0B),
                            Color(0xFF4F46E5),
                            Color(0xFF0F172A)
                        )
                    )
                )
                .border(3.dp, ringColor, CircleShape)
                .pointerInput(maxWidthPx, maxHeightPx) {
                    detectDragGestures(
                        onDragEnd = {
                            offsetX = if (offsetX + orbSizePx / 2f < maxWidthPx / 2f) {
                                20f
                            } else {
                                (maxWidthPx - orbSizePx - 20f).coerceAtLeast(20f)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(12f, (maxWidthPx - orbSizePx - 12f).coerceAtLeast(16f))
                            offsetY = (offsetY + dragAmount.y).coerceIn(24f, (maxHeightPx - orbSizePx - 100f).coerceAtLeast(60f))
                        }
                    )
                }
                .combinedClickable(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOrbTap()
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOrbLongPress()
                    }
                )
                .semantics {
                    contentDescription = "Saathi Floating AI Orb"
                }
                .testTag("saathi_floating_orb")
        ) {
            Icon(
                imageVector = when (orbState) {
                    OrbVoiceState.LISTENING -> Icons.Default.Mic
                    OrbVoiceState.ALERT -> Icons.Default.Warning
                    else -> Icons.Default.AutoAwesome
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun ScamWarningFullScreenOverlay(
    assessment: ScamShieldAssessment,
    language: SaathiLanguage,
    trustedFamilyContactName: String,
    onGoBackToSafety: () -> Unit,
    onAskFamily: () -> Unit,
    onUnderstandRisk: () -> Unit
) {
    val isHindi = (language == SaathiLanguage.HINDI)
    Surface(
        color = Color(0xFF450A0A).copy(alpha = 0.98f),
        contentColor = Color.White,
        modifier = Modifier
            .fillMaxSize()
            .testTag("scam_warning_fullscreen_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(20.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = ScamAlertRed,
                        modifier = Modifier.size(52.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = MarigoldAccent,
                    contentColor = Color.Black,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (isHindi)
                            "धोखाधड़ी जोखिम: ${assessment.riskScore} / 100"
                        else
                            "SCAM RISK SCORE: ${assessment.riskScore} / 100",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = assessment.warningTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = assessment.spokenExplanation,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = Color(0xFFFECACA)
                )

                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF7F1D1D),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        assessment.reasons.forEach { reason ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text("• ", fontWeight = FontWeight.Bold, color = MarigoldAccent)
                                Text(text = reason, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onGoBackToSafety,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafeEmeraldGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("scam_btn_go_back_safety")
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isHindi) "सुरक्षित वापस जाएँ" else "Go back to safety",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Button(
                    onClick = onAskFamily,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MarigoldAccent,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("scam_btn_ask_family")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isHindi) "परिवार से पूछें ($trustedFamilyContactName)" else "Ask my family ($trustedFamilyContactName)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                OutlinedButton(
                    onClick = onUnderstandRisk,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("scam_btn_understand_risk")
                ) {
                    Text(if (isHindi) "मैं जोखिम समझता हूँ" else "I understand the risk")
                }
            }
        }
    }
}

@Composable
fun RealTimeSpotlightOverlay(
    plan: GuidedTaskPlan,
    strictMode: Boolean,
    language: SaathiLanguage,
    trustedFamilyName: String,
    onTargetTapped: () -> Unit,
    onWrongAreaTapped: () -> Unit,
    onAskFamilyHelp: () -> Unit,
    onStopGuidance: () -> Unit
) {
    val step = plan.currentStep ?: return
    val isHindi = (language == SaathiLanguage.HINDI)
    val infiniteTransition = rememberInfiniteTransition(label = "spotlight_ring")
    val ringPulse by infiniteTransition.animateFloat(
        initialValue = 4f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_width"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("realtime_spotlight_overlay")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .then(
                    if (strictMode) {
                        Modifier.clickable { onWrongAreaTapped() }
                    } else {
                        Modifier
                    }
                )
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF111827),
                contentColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(16.dp)
                .fillMaxWidth()
                .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi)
                            "कदम ${step.stepIndex + 1} / ${step.totalSteps}"
                        else
                            "Step ${step.stepIndex + 1} of ${step.totalSteps}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF38BDF8)
                    )
                    Button(
                        onClick = onStopGuidance,
                        colors = ButtonDefaults.buttonColors(containerColor = ScamAlertRed),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("spotlight_stop_button")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isHindi) "रोकें" else "Stop")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = step.spokenInstruction,
                    style = MaterialTheme.typography.titleLarge
                )

                if (step.isBlockedBySafetyDenylist) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = ScamAlertRed,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = step.safetyHandoffReason,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1E293B),
                contentColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .border(
                    ringPulse.dp,
                    if (step.isBlockedBySafetyDenylist) ScamAlertRed else Color(0xFFF59E0B),
                    RoundedCornerShape(24.dp)
                )
                .clickable { onTargetTapped() }
                .testTag("spotlight_target_cutout")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = step.targetLabel,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onTargetTapped,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (step.isBlockedBySafetyDenylist) SafeEmeraldGreen else Color(0xFFF59E0B),
                        contentColor = if (step.isBlockedBySafetyDenylist) Color.White else Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(
                        imageVector = if (step.isBlockedBySafetyDenylist) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "यहाँ टैप करें" else "Tap Highlighted Target",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
