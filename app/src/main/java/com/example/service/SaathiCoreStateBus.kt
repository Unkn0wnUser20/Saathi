package com.example.service

import com.example.guide.GuidanceMode
import com.example.guide.GuidedTaskPlan
import com.example.shield.ScamShieldAssessment
import com.example.watch.ScreenSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared reactive state bus linking `SaathiAccessibilityService`, `SaathiNotificationListener`,
 * the floating `TYPE_ACCESSIBILITY_OVERLAY` Orb, and the in-app Jetpack Compose screens.
 */
object SaathiCoreStateBus {
    private val _isAccessibilityServiceConnected = MutableStateFlow(false)
    val isAccessibilityServiceConnected: StateFlow<Boolean> = _isAccessibilityServiceConnected.asStateFlow()

    private val _isFloatingOrbRunning = MutableStateFlow(false)
    val isFloatingOrbRunning: StateFlow<Boolean> = _isFloatingOrbRunning.asStateFlow()

    private val _isNotificationListenerConnected = MutableStateFlow(false)
    val isNotificationListenerConnected: StateFlow<Boolean> = _isNotificationListenerConnected.asStateFlow()

    private val _latestScreenSnapshot = MutableStateFlow<ScreenSnapshot?>(null)
    val latestScreenSnapshot: StateFlow<ScreenSnapshot?> = _latestScreenSnapshot.asStateFlow()

    private val _activeScamWarning = MutableStateFlow<ScamShieldAssessment?>(null)
    val activeScamWarning: StateFlow<ScamShieldAssessment?> = _activeScamWarning.asStateFlow()

    private val _activeGuidedPlan = MutableStateFlow<GuidedTaskPlan?>(null)
    val activeGuidedPlan: StateFlow<GuidedTaskPlan?> = _activeGuidedPlan.asStateFlow()

    private val _guidanceMode = MutableStateFlow(GuidanceMode.GUIDE_ME)
    val guidanceMode: StateFlow<GuidanceMode> = _guidanceMode.asStateFlow()

    private val _isOrbMenuExpanded = MutableStateFlow(false)
    val isOrbMenuExpanded: StateFlow<Boolean> = _isOrbMenuExpanded.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    fun setAccessibilityConnected(connected: Boolean) {
        _isAccessibilityServiceConnected.value = connected
    }

    fun setFloatingOrbRunning(running: Boolean) {
        _isFloatingOrbRunning.value = running
    }

    fun setNotificationListenerConnected(connected: Boolean) {
        _isNotificationListenerConnected.value = connected
    }

    fun updateScreenSnapshot(snapshot: ScreenSnapshot) {
        _latestScreenSnapshot.value = snapshot
    }

    fun triggerScamWarning(assessment: ScamShieldAssessment?) {
        _activeScamWarning.value = assessment
    }

    fun dismissScamWarning() {
        _activeScamWarning.value = null
    }

    fun setGuidedPlan(plan: GuidedTaskPlan?) {
        _activeGuidedPlan.value = plan
    }

    fun advanceGuidedStep() {
        val current = _activeGuidedPlan.value ?: return
        val nextIdx = current.currentStepIndex + 1
        if (nextIdx < current.steps.size) {
            _activeGuidedPlan.value = current.copy(currentStepIndex = nextIdx, wrongTapCount = 0)
        } else {
            _activeGuidedPlan.value = null
        }
    }

    fun recordWrongTapInStrictSpotlight() {
        val current = _activeGuidedPlan.value ?: return
        _activeGuidedPlan.value = current.copy(wrongTapCount = current.wrongTapCount + 1)
    }

    fun setGuidanceMode(mode: GuidanceMode) {
        _guidanceMode.value = mode
    }

    fun toggleOrbMenu() {
        _isOrbMenuExpanded.value = !_isOrbMenuExpanded.value
    }

    fun setOrbMenuExpanded(expanded: Boolean) {
        _isOrbMenuExpanded.value = expanded
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }
}
