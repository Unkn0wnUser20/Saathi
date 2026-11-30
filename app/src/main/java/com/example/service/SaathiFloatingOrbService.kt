package com.example.service

import android.accessibilityservice.AccessibilityService
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.brain.SaathiBrainClient
import com.example.config.SaathiLanguage
import com.example.config.ensureAppCheckConfiguredIfNeeded
import com.example.docs.DocumentFinderEngine
import com.example.memory.EncryptedMemoryStore
import com.example.shield.ScamShieldAssessment
import com.example.voice.OrbVoiceState
import com.example.voice.VoicePipelineManager
import com.example.watch.ScreenNodeItem
import com.example.watch.ScreenSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Always-Active System-Wide Floating Orb Service (`TYPE_APPLICATION_OVERLAY`):
 * - Stays alive over the Home Screen, Play Store, Instagram, WhatsApp, Chrome, and all external apps.
 * - Tapping the Orb immediately goes online with a smooth zoom-in/zoom-out breathing pulse,
 *   listens via Sarvam AI Saaras v3 -> Gemini Audio -> Android SpeechRecognizer fallback,
 *   executes real commands (opening apps, searching Play Store, typing text/messages, clicking nodes)
 *   via `SaathiActionExecutor`, and highlights target elements on the external screen.
 */
class SaathiFloatingOrbService : Service() {

    companion object {
        private const val TAG = "SaathiFloatingOrbSvc"
        private const val CHANNEL_ID = "saathi_floating_orb_channel"
        private const val NOTIF_ID = 4102

        fun startIfPermitted(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            return try {
                val intent = Intent(context, SaathiFloatingOrbService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (e: Exception) {
                Log.w(TAG, "Could not start SaathiFloatingOrbService: ${e.message}")
                false
            }
        }

        fun stopService(context: Context) {
            runCatching {
                context.stopService(Intent(context, SaathiFloatingOrbService::class.java))
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var windowManager: WindowManager? = null
    private var orbRootView: LinearLayout? = null
    private var orbCircleView: FrameLayout? = null
    private var liveStatusPill: TextView? = null
    private var spotlightRingView: View? = null
    private var scamOverlayView: View? = null
    private var pulseAnimator: ObjectAnimator? = null

    private lateinit var memoryStore: EncryptedMemoryStore
    private lateinit var brainClient: SaathiBrainClient
    private lateinit var voicePipeline: VoicePipelineManager

    override fun onCreate() {
        super.onCreate()
        ensureAppCheckConfiguredIfNeeded(applicationContext)
        memoryStore = EncryptedMemoryStore.getInstance(applicationContext)
        brainClient = SaathiBrainClient(memoryStore)
        voicePipeline = VoicePipelineManager(applicationContext, memoryStore, serviceScope, brainClient)

        startForegroundWithNotification()
        attachSystemWideFloatingOrb()
        observeOrbVoiceStateForBreathingPulse()
        observeExternalScreenAndScamAlerts()
    }

    private fun startForegroundWithNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Saathi System Floating Orb",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the Saathi AI Orb active over Play Store, Instagram, Chrome, and your home screen"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Saathi Floating Orb Online")
            .setContentText("Tap the floating orb on any screen to open apps, search, or message.")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hasMicPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val fgsType = if (hasMicPermission) {
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            try {
                startForeground(NOTIF_ID, notification, fgsType)
            } catch (e: Exception) {
                runCatching {
                    startForeground(
                        NOTIF_ID,
                        notification,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                }.onFailure {
                    runCatching { startForeground(NOTIF_ID, notification) }
                }
            }
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundWithNotification()
        attachSystemWideFloatingOrb()
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachSystemWideFloatingOrb() {
        if (orbRootView != null || !Settings.canDrawOverlays(this)) return

        try {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            windowManager = wm

            val screenWidth = resources.displayMetrics.widthPixels
            val overlayType = getOverlayWindowType()

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (screenWidth - 190).coerceAtLeast(16)
                y = 180
            }

            val rootLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                setPadding(16, 16, 16, 16)
                clipChildren = false
                clipToPadding = false
            }

            val orbCircle = FrameLayout(this).apply {
                background = createOrbDrawable(borderColor = "#2563EB")
                elevation = 24f
            }

            val innerDot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.WHITE)
                }
            }
            orbCircle.addView(innerDot, FrameLayout.LayoutParams(42, 42, Gravity.CENTER))
            orbCircleView = orbCircle
            rootLayout.addView(orbCircle, LinearLayout.LayoutParams(144, 144))

            val statusPill = TextView(this).apply {
                visibility = View.GONE
                maxWidth = 660
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 14f
                setPadding(32, 20, 32, 20)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 36f
                    setColor(Color.parseColor("#F8FFFFFF"))
                    setStroke(3, Color.parseColor("#2563EB"))
                }
                elevation = 18f
                setOnClickListener {
                    removeExternalSpotlightRing()
                    voicePipeline.stopAllVoiceAndAutomation()
                    visibility = View.GONE
                }
            }
            val pillLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 14
            }
            rootLayout.addView(statusPill, pillLp)
            liveStatusPill = statusPill

            var initialX = 0
            var initialY = 0
            var downRawX = 0f
            var downRawY = 0f
            var isDragging = false

            orbCircle.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        downRawX = event.rawX
                        downRawY = event.rawY
                        isDragging = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downRawX).toInt()
                        val dy = (event.rawY - downRawY).toInt()
                        if (abs(dx) > 12 || abs(dy) > 12) {
                            isDragging = true
                            params.x = initialX + dx
                            params.y = initialY + dy
                            runCatching { wm.updateViewLayout(rootLayout, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (isDragging) {
                            val w = resources.displayMetrics.widthPixels
                            params.x = if (params.x + 72 < w / 2) 16 else (w - 176).coerceAtLeast(16)
                            runCatching { wm.updateViewLayout(rootLayout, params) }
                        } else {
                            onOrbTappedImmediately()
                        }
                        true
                    }
                    else -> false
                }
            }

            wm.addView(rootLayout, params)
            orbRootView = rootLayout
            SaathiCoreStateBus.setFloatingOrbRunning(true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach system-wide floating orb", e)
        }
    }

    private fun onOrbTappedImmediately() {
        val currentState = voicePipeline.orbState.value
        // Only cancel if already actively listening; if currently speaking, tapping the orb interrupts TTS and starts listening right away!
        if (currentState == OrbVoiceState.LISTENING) {
            voicePipeline.stopAllVoiceAndAutomation()
            removeExternalSpotlightRing()
            liveStatusPill?.visibility = View.GONE
            return
        }

        removeExternalSpotlightRing()
        val profile = memoryStore.profileFlow.value
        val isHi = (profile.language == SaathiLanguage.HINDI)

        liveStatusPill?.visibility = View.VISIBLE
        liveStatusPill?.text = if (isHi) "🎤 सुन रहा हूँ... आराम से पूरा वाक्य बोलिए" else "🎤 Listening... Take your time & speak your full query"

        voicePipeline.startListeningAndTranscribe { sttResult ->
            val spokenWords = sttResult.transcript.trim()
            if (spokenWords.isBlank()) {
                val retryMsg = if (isHi) {
                    "कृपया एक बार फिर बोलें या ऐप खोलकर कमांड चुनें।"
                } else {
                    "Tap the orb and tell me what app to open or search."
                }
                liveStatusPill?.text = retryMsg
                voicePipeline.speak(retryMsg, profile.language)
                hideStatusPillAfterDelay(4500L)
                return@startListeningAndTranscribe
            }

            voicePipeline.setOrbState(OrbVoiceState.THINKING)
            liveStatusPill?.text = if (isHi) {
                "🧠 Cloud AI ब्रेन को भेज रहा हूँ: “$spokenWords”..."
            } else {
                "🧠 Asking Cloud AI Brain:\n“$spokenWords”"
            }

            serviceScope.launch {
                val snap = SaathiAccessibilityService.instance?.captureLiveExternalSnapshotNow()
                    ?: SaathiCoreStateBus.latestScreenSnapshot.value
                val pkg = snap?.packageName ?: "External Workspace"
                val summary = snap?.toCompactSummaryText() ?: "User screen workspace"

                val installedApps = SaathiActionExecutor.getInstalledLauncherAppNames(applicationContext)
                val docs = runCatching { DocumentFinderEngine(applicationContext, memoryStore).ensureSampleDocumentsExist() }.getOrDefault(emptyList())
                val docsSummary = docs.joinToString("\n") { "- ${it.title} (${it.category}): ${it.extractedText}" }
                val extraContext = buildString {
                    if (installedApps.isNotEmpty()) append("Installed Apps: ${installedApps.joinToString(", ")}\n")
                    if (docsSummary.isNotBlank()) append("User Documents & Prescriptions:\n$docsSummary")
                }

                // 1. Send prompt to the Cloud AI Brain FIRST — NO local decisions
                val decision = brainClient.reasonOverInput(
                    userSpeech = spokenWords,
                    screenSummary = "App=$pkg | $summary",
                    language = profile.language,
                    userAge = profile.age,
                    extraContext = extraContext
                )

                // 2. If Cloud AI Brain failed, strictly fail and report "Lost internet access."
                if (!decision.isLiveCloud) {
                    val failText = "Lost internet access."
                    liveStatusPill?.text = "⚠️ $failText"
                    voicePipeline.speak(failText, profile.language)
                    hideStatusPillAfterDelay(6000L)
                    return@launch
                }

                // 3. Execute ONLY the exact task decided by the Cloud AI Brain
                val outcome = SaathiActionExecutor.executeDecisionAndUserCommand(
                    context = applicationContext,
                    memoryStore = memoryStore,
                    scope = serviceScope,
                    decision = decision
                )

                // 4. Spotlight ONLY what the Cloud AI Brain specified
                val targetHint = decision.highlightTargetText.ifBlank { decision.uiElementToClick }
                val matchedNode = if (targetHint.isNotBlank()) {
                    findBestMatchingNodeOnScreen(snapshot = snap, targetHint = targetHint)
                } else {
                    null
                }
                if (matchedNode != null) {
                    drawExternalSpotlightRingAt(matchedNode.bounds)
                }

                val displayReply = if (outcome.executed && outcome.summary.isNotBlank()) {
                    "✓ ${outcome.summary}\n${decision.spokenReply}"
                } else {
                    "“$spokenWords”\n${decision.spokenReply}"
                }

                liveStatusPill?.text = displayReply
                voicePipeline.speak(decision.spokenReply, profile.language)
                hideStatusPillAfterDelay(9000L)
            }
        }
    }

    private fun observeOrbVoiceStateForBreathingPulse() {
        serviceScope.launch {
            voicePipeline.orbState.collectLatest { state ->
                val orb = orbCircleView ?: return@collectLatest
                when (state) {
                    OrbVoiceState.LISTENING -> {
                        orb.background = createOrbDrawable(borderColor = "#F59E0B")
                        startZoomBreathingPulse(orb, maxScale = 1.18f, durationMs = 500L)
                    }
                    OrbVoiceState.THINKING -> {
                        orb.background = createOrbDrawable(borderColor = "#2563EB")
                        startZoomBreathingPulse(orb, maxScale = 1.12f, durationMs = 420L)
                    }
                    OrbVoiceState.SPEAKING -> {
                        orb.background = createOrbDrawable(borderColor = "#10B981")
                        startZoomBreathingPulse(orb, maxScale = 1.14f, durationMs = 580L)
                    }
                    OrbVoiceState.ALERT -> {
                        orb.background = createOrbDrawable(borderColor = "#EF4444")
                        startZoomBreathingPulse(orb, maxScale = 1.22f, durationMs = 380L)
                    }
                    OrbVoiceState.WATCHING -> {
                        stopZoomBreathingPulse(orb)
                        orb.background = createOrbDrawable(borderColor = "#2563EB")
                    }
                }
            }
        }
    }

    private fun startZoomBreathingPulse(target: View, maxScale: Float, durationMs: Long) {
        pulseAnimator?.cancel()
        val scaleX = PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, maxScale)
        val scaleY = PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, maxScale)
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(target, scaleX, scaleY).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun stopZoomBreathingPulse(target: View) {
        pulseAnimator?.cancel()
        pulseAnimator = null
        target.scaleX = 1.0f
        target.scaleY = 1.0f
    }

    private fun observeExternalScreenAndScamAlerts() {
        serviceScope.launch {
            SaathiCoreStateBus.activeScamWarning.collectLatest { scam ->
                if (scam != null && scam.isHighRisk) {
                    showSystemWideScamInterceptorOverlay(scam)
                    voicePipeline.setOrbState(OrbVoiceState.ALERT)
                    voicePipeline.speak(scam.spokenExplanation, memoryStore.profileFlow.value.language)
                } else {
                    removeSystemWideScamInterceptorOverlay()
                }
            }
        }
    }

    private fun showSystemWideScamInterceptorOverlay(scam: ScamShieldAssessment) {
        removeSystemWideScamInterceptorOverlay()
        if (!Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return

        val isHi = isHindi()
        val overlayType = getOverlayWindowType()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 110
        }

        val wrapper = FrameLayout(this).apply {
            setPadding(28, 16, 28, 16)
        }

        val alertCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(42, 38, 42, 38)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 44f
                setColor(Color.parseColor("#F77F1D1D"))
                setStroke(6, Color.parseColor("#EF4444"))
            }
            elevation = 32f
        }

        val titleTv = TextView(this).apply {
            text = "🛑 ${scam.warningTitle} (${scam.riskScore}/100)"
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        alertCard.addView(titleTv)

        val reasonTv = TextView(this).apply {
            text = scam.spokenExplanation
            setTextColor(Color.parseColor("#FEE2E2"))
            textSize = 14.5f
            setPadding(0, 16, 0, 24)
        }
        alertCard.addView(reasonTv)

        val safeBackBtn = Button(this).apply {
            text = if (isHi) "🛡️ सुरक्षित वापस जाएँ (Go Back to Safety)" else "🛡️ Go Back to Safety Now"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.parseColor("#0A0E17"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 28f
                setColor(Color.parseColor("#10B981"))
            }
            setOnClickListener {
                SaathiAccessibilityService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                SaathiCoreStateBus.dismissScamWarning()
                voicePipeline.stopAllVoiceAndAutomation()
                removeSystemWideScamInterceptorOverlay()
            }
        }
        alertCard.addView(
            safeBackBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val dismissBtn = Button(this).apply {
            text = if (isHi) "बंद करें (Dismiss)" else "Dismiss Alert"
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 24f
                setColor(Color.parseColor("#450A0A"))
            }
            setOnClickListener {
                SaathiCoreStateBus.dismissScamWarning()
                voicePipeline.stopAllVoiceAndAutomation()
                removeSystemWideScamInterceptorOverlay()
            }
        }
        val dismissLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = 16
        }
        alertCard.addView(dismissBtn, dismissLp)

        wrapper.addView(alertCard)
        runCatching {
            wm.addView(wrapper, params)
            scamOverlayView = wrapper
        }
    }

    private fun removeSystemWideScamInterceptorOverlay() {
        scamOverlayView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        scamOverlayView = null
    }

    private fun findBestMatchingNodeOnScreen(
        snapshot: ScreenSnapshot?,
        targetHint: String
    ): ScreenNodeItem? {
        if (snapshot == null || snapshot.nodes.isEmpty() || targetHint.isBlank()) return null
        if (snapshot.packageName == applicationContext.packageName) return null

        val candidates = snapshot.nodes.filter {
            (it.text.isNotBlank() || it.contentDescription.isNotBlank()) &&
                it.bounds.width() > 20 && it.bounds.height() > 20
        }
        if (candidates.isEmpty()) return null

        return candidates.firstOrNull {
            it.text.contains(targetHint, ignoreCase = true) ||
                it.contentDescription.contains(targetHint, ignoreCase = true)
        }
    }

    private fun drawExternalSpotlightRingAt(bounds: Rect) {
        removeExternalSpotlightRing()
        if (!Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return

        val width = (bounds.width() + 28).coerceAtLeast(140)
        val height = (bounds.height() + 28).coerceAtLeast(88)
        val overlayType = getOverlayWindowType()

        val ringParams = WindowManager.LayoutParams(
            width,
            height,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (bounds.left - 14).coerceAtLeast(0)
            y = (bounds.top - 14).coerceAtLeast(0)
        }

        val ringView = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 30f
                setColor(Color.parseColor("#2E2563EB"))
                setStroke(8, Color.parseColor("#2563EB"))
            }
        }

        runCatching {
            wm.addView(ringView, ringParams)
            spotlightRingView = ringView
        }
    }

    private fun removeExternalSpotlightRing() {
        spotlightRingView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        spotlightRingView = null
    }

    private fun hideStatusPillAfterDelay(delayMs: Long) {
        serviceScope.launch {
            delay(delayMs)
            if (voicePipeline.orbState.value == OrbVoiceState.WATCHING) {
                liveStatusPill?.visibility = View.GONE
            }
        }
    }

    private fun createOrbDrawable(borderColor: String): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#4F46E5"),
                Color.parseColor("#2563EB"),
                Color.parseColor("#F59E0B")
            )
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(6, Color.parseColor(borderColor))
        }
    }

    private fun getOverlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun isHindi(): Boolean =
        memoryStore.profileFlow.value.language == SaathiLanguage.HINDI

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        SaathiCoreStateBus.setFloatingOrbRunning(false)
        pulseAnimator?.cancel()
        removeExternalSpotlightRing()
        removeSystemWideScamInterceptorOverlay()
        orbRootView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        orbRootView = null
        voicePipeline.stopAllVoiceAndAutomation()
        serviceScope.cancel()
    }
}
