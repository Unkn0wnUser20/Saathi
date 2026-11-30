package com.example.service

import android.annotation.SuppressLint
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.example.config.SaathiConfig
import com.example.guide.SafetyDenylistGuard
import com.example.memory.EncryptedMemoryStore
import com.example.shield.ScamShieldEngine
import com.example.watch.ScreenSnapshot
import com.example.watch.ScreenSnapshotEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Continuous Real-Time Screen Watcher & Multi-App UI Executor (`SaathiAccessibilityService`):
 * - Continuously captures the live screen tree across all external apps every 850ms AND on window events,
 *   WITHOUT streaming every frame to the cloud LLM (saving quota and preventing unsolicited chatter).
 *   Only high-risk scam warnings or user-requested actions trigger speech/cloud reasoning.
 * - Bulletproof Typing Engine (`performTextInputOnScreen`) that works on WhatsApp, Instagram, Google, YouTube, Play Store, and Chrome:
 *   1. Recursively searches all nodes for editable fields (`isEditable`, `EditText`, `AutoCompleteTextView`) or input hints
 *      (`Message...`, `Type a message`, `Search...`, `Write a message`, `chat_input`, `entry`, `row_thread_composer_edittext`).
 *   2. Clicks & focuses the field.
 *   3. Injects text via `ACTION_SET_TEXT` AND falls back to Clipboard + `ACTION_PASTE` if the custom view ignores `ACTION_SET_TEXT`.
 *   4. Optionally taps the Send button (`Send`, `send`, `row_thread_composer_button_send`) or triggers `ACTION_IME_ENTER`.
 */
@SuppressLint("NewApi", "LocalSuppress")
class SaathiAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "SaathiA11yService"
        @Volatile
        var instance: SaathiAccessibilityService? = null
            private set
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var debounceJob: Job? = null
    private var continuousWatchJob: Job? = null
    private var lastEventTimeMs = 0L
    private var lastWarnedSignature = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        SaathiCoreStateBus.setAccessibilityConnected(true)
        Log.d(TAG, "SaathiAccessibilityService connected with continuous multi-window screen watching.")
        SaathiFloatingOrbService.startIfPermitted(applicationContext)
        startContinuousScreenWatcherLoop()
    }

    private fun startContinuousScreenWatcherLoop() {
        continuousWatchJob?.cancel()
        continuousWatchJob = serviceScope.launch {
            while (isActive) {
                delay(850)
                val pm = getSystemService(POWER_SERVICE) as? PowerManager
                if (pm != null && !pm.isInteractive) continue
                captureLiveExternalSnapshotNow()
            }
        }
    }

    fun captureLiveExternalSnapshotNow(): ScreenSnapshot? {
        return try {
            val myPkg = applicationContext.packageName
            var targetRoot: AccessibilityNodeInfo? = null
            var targetPkg = ""

            val allWindows = runCatching { windows }.getOrNull().orEmpty()
            for (win in allWindows) {
                if (win.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                    val r = win.root ?: continue
                    val pkg = r.packageName?.toString().orEmpty()
                    if (pkg.isNotBlank() && pkg != myPkg && !pkg.contains("inputmethod")) {
                        targetRoot = r
                        targetPkg = pkg
                        break
                    }
                }
            }

            if (targetRoot == null) {
                val activeRoot = rootInActiveWindow
                if (activeRoot != null) {
                    targetRoot = activeRoot
                    targetPkg = activeRoot.packageName?.toString().orEmpty()
                }
            }

            if (targetRoot == null) return SaathiCoreStateBus.latestScreenSnapshot.value

            val snapshot = ScreenSnapshotEngine.captureFromRootNode(
                root = targetRoot,
                packageName = targetPkg,
                activityName = ""
            )

            if (targetPkg != myPkg || SaathiCoreStateBus.latestScreenSnapshot.value == null) {
                SaathiCoreStateBus.updateScreenSnapshot(snapshot)
            }

            if (targetPkg.isNotBlank() && targetPkg != myPkg && !snapshot.isSensitivePasswordOrPinScreen) {
                val memoryStore = EncryptedMemoryStore.getInstance(applicationContext)
                val profile = memoryStore.profileFlow.value
                val allVisibleText = snapshot.nodes.joinToString(" ") { "${it.text} ${it.contentDescription}" }
                if (allVisibleText.isNotBlank()) {
                    val assessment = ScamShieldEngine.evaluateText(
                        text = allVisibleText,
                        language = profile.language,
                        threshold = profile.scamRiskThreshold
                    )
                    val sig = "$targetPkg|${assessment.riskScore}|${assessment.detectedUrls.joinToString()}"
                    if (assessment.isHighRisk && sig != lastWarnedSignature) {
                        lastWarnedSignature = sig
                        SaathiCoreStateBus.triggerScamWarning(assessment)
                        memoryStore.logEvent(
                            type = "SCAM_BLOCKED",
                            detail = "Blocked malicious link / scam screen in $targetPkg (Risk ${assessment.riskScore}/100)",
                            timeSavedMinutes = 15
                        )
                    }
                }
            }

            snapshot
        } catch (e: Exception) {
            Log.w(TAG, "captureLiveExternalSnapshotNow note: ${e.message}")
            SaathiCoreStateBus.latestScreenSnapshot.value
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pm = getSystemService(POWER_SERVICE) as? PowerManager
        if (pm != null && !pm.isInteractive) return

        val now = System.currentTimeMillis()
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            now - lastEventTimeMs < SaathiConfig.SCREEN_DEBOUNCE_MS
        ) {
            return
        }
        lastEventTimeMs = now

        debounceJob?.cancel()
        debounceJob = serviceScope.launch {
            delay(90)
            captureLiveExternalSnapshotNow()
        }
    }

    private fun getBestExternalRootNode(): AccessibilityNodeInfo? {
        val myPkg = applicationContext.packageName
        val allWindows = runCatching { windows }.getOrNull().orEmpty()
        for (win in allWindows) {
            if (win.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                val r = win.root ?: continue
                val pkg = r.packageName?.toString().orEmpty()
                if (pkg.isNotBlank() && pkg != myPkg && !pkg.contains("inputmethod")) {
                    return r
                }
            }
        }
        return rootInActiveWindow
    }

    fun performSafeNodeClick(targetText: String): Boolean {
        if (targetText.isBlank()) return false
        val root = getBestExternalRootNode() ?: return false
        val matched = mutableListOf<AccessibilityNodeInfo>()

        runCatching {
            matched.addAll(root.findAccessibilityNodeInfosByText(targetText))
        }
        collectNodesByTextDescriptionOrId(root, targetText, matched)

        for (node in matched.distinct()) {
            val txt = node.text?.toString().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            val resId = node.viewIdResourceName.orEmpty()
            if (SafetyDenylistGuard.isForbiddenForAutomation(txt, desc, resId)) {
                return false
            }
            if (clickNodeOrClickableParent(node)) {
                return true
            }
        }
        return false
    }

    /**
     * Clicks the Direct Message / Messenger / Chat inbox icon in Instagram or social apps,
     * OR the search icon in WhatsApp / messaging apps.
     */
    fun clickMessengerOrDmIconOnScreen(): Boolean {
        val root = getBestExternalRootNode() ?: return false
        val dmKeywords = listOf(
            "Direct",
            "Messenger",
            "Messages",
            "Message",
            "Send message",
            "action_bar_inbox_button",
            "direct_tab",
            "inbox",
            "New chat",
            "fab"
        )
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        for (kw in dmKeywords) {
            collectNodesByTextDescriptionOrId(root, kw, candidates)
        }
        for (node in candidates.distinct()) {
            if (clickNodeOrClickableParent(node)) {
                return true
            }
        }
        return false
    }

    /**
     * Clicks the Search icon/button in WhatsApp, Instagram, YouTube, or Play Store to open the search input bar.
     */
    fun clickSearchIconOrBarOnScreen(): Boolean {
        val root = getBestExternalRootNode() ?: return false
        val searchKeywords = listOf(
            "Search",
            "खोजें",
            "menuitem_search",
            "action_search",
            "search_src_text",
            "search_bar",
            "search_box",
            " search_edit_text",
            "row_search_edit_text",
            "url_bar"
        )
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        for (kw in searchKeywords) {
            collectNodesByTextDescriptionOrId(root, kw, candidates)
        }
        for (node in candidates.distinct()) {
            if (clickNodeOrClickableParent(node)) {
                return true
            }
        }
        return false
    }

    /**
     * Clicks the Send message button in WhatsApp, Instagram DM, or SMS after typing a message.
     */
    fun clickSendMessageButtonOnScreen(): Boolean {
        val root = getBestExternalRootNode() ?: return false
        val sendKeywords = listOf(
            "Send",
            "भेजें",
            "row_thread_composer_button_send",
            "send_button",
            "send_btn",
            "send"
        )
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        for (kw in sendKeywords) {
            collectNodesByTextDescriptionOrId(root, kw, candidates)
        }
        for (node in candidates.distinct()) {
            val txt = node.text?.toString().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            val resId = node.viewIdResourceName.orEmpty()
            // Avoid clicking "Send money"
            if (SafetyDenylistGuard.isForbiddenForAutomation(txt, desc, resId)) continue
            if (clickNodeOrClickableParent(node)) {
                return true
            }
        }
        return false
    }

    /**
     * Universal Text Typing Engine across WhatsApp, Instagram, YouTube, Google, Chrome, and Play Store:
     * 1. Finds editable nodes (`isEditable`, `EditText`, `AutoCompleteTextView`, or known composer view IDs).
     * 2. If none is open yet, taps the matching Search or Message container to expose the `EditText`, then injects text.
     * 3. Uses BOTH `ACTION_SET_TEXT` and Clipboard + `ACTION_PASTE` fallback so custom composer boxes always receive the text.
     * 4. Optionally triggers IME Enter or clicks the Send button.
     */
    fun performTextInputOnScreen(
        textToType: String,
        fieldHint: String = "",
        submitAfterTyping: Boolean = true,
        clickSendButtonAfter: Boolean = false
    ): Boolean {
        if (textToType.isBlank()) return false
        val root = getBestExternalRootNode() ?: return false

        val editableNodes = mutableListOf<AccessibilityNodeInfo>()
        val searchOrMessageContainers = mutableListOf<AccessibilityNodeInfo>()

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 20) return
            if (node.isPassword) return
            val cls = node.className?.toString().orEmpty()
            val txt = node.text?.toString().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            val viewId = node.viewIdResourceName.orEmpty()
            val hint = runCatching { node.hintText?.toString().orEmpty() }.getOrDefault("")

            val isKnownEditable = node.isEditable ||
                cls.contains("EditText", ignoreCase = true) ||
                cls.contains("AutoCompleteTextView", ignoreCase = true) ||
                viewId.contains("edit_text", ignoreCase = true) ||
                viewId.contains("edittext", ignoreCase = true) ||
                viewId.contains("entry", ignoreCase = true) ||
                viewId.contains("search_src_text", ignoreCase = true) ||
                viewId.contains("row_thread_composer_edittext", ignoreCase = true)

            if (isKnownEditable) {
                editableNodes.add(node)
            } else if (
                txt.contains("Search", ignoreCase = true) ||
                desc.contains("Search", ignoreCase = true) ||
                hint.contains("Search", ignoreCase = true) ||
                viewId.contains("search", ignoreCase = true) ||
                txt.contains("Message", ignoreCase = true) ||
                desc.contains("Message", ignoreCase = true) ||
                hint.contains("Message", ignoreCase = true) ||
                viewId.contains("message", ignoreCase = true) ||
                viewId.contains("composer", ignoreCase = true) ||
                viewId.contains("url_bar", ignoreCase = true)
            ) {
                searchOrMessageContainers.add(node)
            }

            for (i in 0 until node.childCount) {
                traverse(node.getChild(i), depth + 1)
            }
        }

        traverse(root, 0)

        val targetEditable = editableNodes.firstOrNull {
            fieldHint.isNotBlank() && (
                it.text?.toString()?.contains(fieldHint, ignoreCase = true) == true ||
                    it.contentDescription?.toString()?.contains(fieldHint, ignoreCase = true) == true ||
                    it.viewIdResourceName?.contains(fieldHint, ignoreCase = true) == true ||
                    runCatching { it.hintText?.toString()?.contains(fieldHint, ignoreCase = true) == true }.getOrDefault(false)
                )
        } ?: editableNodes.firstOrNull { it.isFocused }
            ?: editableNodes.lastOrNull() // In chat apps (WhatsApp/Instagram), the bottom-most EditText is the message composer

        if (targetEditable != null) {
            return injectTextIntoNode(targetEditable, textToType, submitAfterTyping, clickSendButtonAfter)
        }

        // If no EditText is visible yet, click the Search or Message bar container to open the keyboard & EditText
        val container = searchOrMessageContainers.firstOrNull {
            fieldHint.isNotBlank() && (
                it.text?.toString()?.contains(fieldHint, ignoreCase = true) == true ||
                    it.contentDescription?.toString()?.contains(fieldHint, ignoreCase = true) == true ||
                    it.viewIdResourceName?.contains(fieldHint, ignoreCase = true) == true
                )
        } ?: searchOrMessageContainers.firstOrNull { it.isClickable }
            ?: searchOrMessageContainers.firstOrNull()

        if (container != null) {
            clickNodeOrClickableParent(container)
            serviceScope.launch {
                delay(600)
                val refreshedRoot = getBestExternalRootNode() ?: return@launch
                val refreshedEditables = mutableListOf<AccessibilityNodeInfo>()
                fun findEdit(n: AccessibilityNodeInfo?, d: Int) {
                    if (n == null || d > 18) return
                    val c = n.className?.toString().orEmpty()
                    val id = n.viewIdResourceName.orEmpty()
                    if (n.isEditable ||
                        c.contains("EditText", ignoreCase = true) ||
                        c.contains("AutoComplete", ignoreCase = true) ||
                        id.contains("edit", ignoreCase = true) ||
                        id.contains("entry", ignoreCase = true)
                    ) {
                        refreshedEditables.add(n)
                    }
                    for (i in 0 until n.childCount) findEdit(n.getChild(i), d + 1)
                }
                findEdit(refreshedRoot, 0)
                val edit = refreshedEditables.firstOrNull { it.isFocused } ?: refreshedEditables.lastOrNull()
                if (edit != null) {
                    injectTextIntoNode(edit, textToType, submitAfterTyping, clickSendButtonAfter)
                }
            }
            return true
        }

        return false
    }

    private fun injectTextIntoNode(
        editNode: AccessibilityNodeInfo,
        textToType: String,
        submitAfterTyping: Boolean,
        clickSendButtonAfter: Boolean
    ): Boolean {
        editNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        editNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textToType)
        }
        var setOk = editNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        // Fallback: Copy to Clipboard and dispatch ACTION_PASTE if ACTION_SET_TEXT returned false
        if (!setOk) {
            setOk = runCatching {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("saathi_input", textToType))
                editNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            }.getOrDefault(false)
        }

        if (submitAfterTyping) {
            runCatching {
                editNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }
        }

        if (clickSendButtonAfter) {
            serviceScope.launch {
                delay(450)
                clickSendMessageButtonOnScreen()
            }
        }
        return setOk
    }

    private fun clickNodeOrClickableParent(node: AccessibilityNodeInfo): Boolean {
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        var parent = node.parent
        var hops = 0
        while (parent != null && hops < 5) {
            if (parent.isClickable && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            parent = parent.parent
            hops++
        }
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() > 10 && rect.height() > 10) {
            return performCoordinateTap(rect.centerX().toFloat(), rect.centerY().toFloat())
        }
        return false
    }

    fun performCoordinateTap(x: Float, y: Float): Boolean {
        if (x <= 0f || y <= 0f) return false
        return try {
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 90L)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            dispatchGesture(gesture, null, null)
        } catch (e: Exception) {
            false
        }
    }

    private fun collectNodesByTextDescriptionOrId(
        node: AccessibilityNodeInfo?,
        query: String,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int = 0
    ) {
        if (node == null || depth > 20) return
        val txt = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        val viewId = node.viewIdResourceName.orEmpty().substringAfterLast('/')
        val hint = runCatching { node.hintText?.toString().orEmpty() }.getOrDefault("")
        if (txt.contains(query, ignoreCase = true) ||
            desc.contains(query, ignoreCase = true) ||
            viewId.contains(query, ignoreCase = true) ||
            hint.contains(query, ignoreCase = true)
        ) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            collectNodesByTextDescriptionOrId(node.getChild(i), query, out, depth + 1)
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "SaathiAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        continuousWatchJob?.cancel()
        SaathiCoreStateBus.setAccessibilityConnected(false)
        serviceScope.cancel()
    }
}
