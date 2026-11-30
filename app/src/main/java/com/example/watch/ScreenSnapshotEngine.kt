package com.example.watch

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

data class ScreenNodeItem(
    val text: String,
    val contentDescription: String,
    val className: String,
    val viewIdResourceName: String,
    val bounds: Rect,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isChecked: Boolean,
    val isPassword: Boolean
)

data class ScreenSnapshot(
    val timestampMs: Long,
    val packageName: String,
    val activityName: String,
    val nodes: List<ScreenNodeItem>,
    val isSensitivePasswordOrPinScreen: Boolean,
    val sensitiveReason: String = "",
    val isPaymentConfirmationScreen: Boolean = false,
    val detectedPayee: String = "",
    val detectedAmount: String = ""
) {
    fun toCompactSummaryText(): String {
        if (isSensitivePasswordOrPinScreen) {
            return "[SENSITIVE_SCREEN_GUARD_ACTIVE: Saathi is not looking here for your safety]"
        }
        val items = nodes.take(35).mapIndexed { idx, n ->
            val label = listOf(n.text, n.contentDescription)
                .filter { it.isNotBlank() }
                .joinToString(" / ")
            "#$idx [${n.className.substringAfterLast('.')}] \"$label\" id=${n.viewIdResourceName} clickable=${n.isClickable} bounds=(${n.bounds.left},${n.bounds.top}-${n.bounds.right},${n.bounds.bottom})"
        }
        return "App=$packageName | Elements: ${items.joinToString(" | ")}"
    }
}

/**
 * Extracts a compact, debounced on-device snapshot of the live screen and enforces
 * the Sensitive-Screen Guard (never reads or stores password fields, UPI PIN entry screens,
 * OTP boxes, or keyboard key presses).
 */
object ScreenSnapshotEngine {
    private val pinOrPasswordKeywords = listOf(
        "enter upi pin",
        "enter 4-digit upi pin",
        "enter 6-digit upi pin",
        "upi pin",
        "enter pin",
        "enter otp",
        "one time password",
        "यूपीआई पिन दर्ज करें",
        "ओटीपी दर्ज करें",
        "पिन डालें"
    )

    fun captureFromRootNode(
        root: AccessibilityNodeInfo?,
        packageName: String,
        activityName: String,
        ignorePackageName: String = "com.aistudio.saathi.rxkvmp"
    ): ScreenSnapshot {
        if (root == null) {
            return ScreenSnapshot(
                timestampMs = System.currentTimeMillis(),
                packageName = packageName,
                activityName = activityName,
                nodes = emptyList(),
                isSensitivePasswordOrPinScreen = false
            )
        }

        val collected = mutableListOf<ScreenNodeItem>()
        var hasPasswordNode = false
        var sensitiveKeywordFound = ""

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 18 || collected.size > 80) return
            val nodePkg = node.packageName?.toString().orEmpty()
            // Skip keyboard overlays
            if (nodePkg.contains("inputmethod") || nodePkg.contains("keyboard") || nodePkg.contains("gboard")) {
                return
            }

            if (node.isPassword) {
                hasPasswordNode = true
            }

            val rawText = if (node.isPassword) "" else node.text?.toString()?.trim().orEmpty()
            val rawDesc = if (node.isPassword) "" else node.contentDescription?.toString()?.trim().orEmpty()
            val combinedLower = "$rawText $rawDesc".lowercase()

            for (kw in pinOrPasswordKeywords) {
                if (combinedLower.contains(kw)) {
                    sensitiveKeywordFound = kw
                    break
                }
            }

            val rect = Rect()
            node.getBoundsInScreen(rect)

            if (rawText.isNotEmpty() || rawDesc.isNotEmpty() || node.isClickable || node.isEditable) {
                collected.add(
                    ScreenNodeItem(
                        text = rawText,
                        contentDescription = rawDesc,
                        className = node.className?.toString().orEmpty(),
                        viewIdResourceName = node.viewIdResourceName.orEmpty(),
                        bounds = rect,
                        isClickable = node.isClickable,
                        isEditable = node.isEditable,
                        isChecked = node.isChecked,
                        isPassword = node.isPassword
                    )
                )
            }

            for (i in 0 until node.childCount) {
                traverse(node.getChild(i), depth + 1)
            }
        }

        traverse(root, 0)

        val isSensitive = hasPasswordNode || sensitiveKeywordFound.isNotEmpty()
        if (isSensitive) {
            return ScreenSnapshot(
                timestampMs = System.currentTimeMillis(),
                packageName = packageName,
                activityName = activityName,
                nodes = emptyList(), // Never store nodes from a PIN/password screen
                isSensitivePasswordOrPinScreen = true,
                sensitiveReason = if (hasPasswordNode) "Password/PIN field detected" else "UPI PIN / OTP screen detected"
            )
        }

        // Detect payment confirmation screen (e.g., "Paying Raju Electronics ₹450")
        val allText = collected.joinToString(" ") { "${it.text} ${it.contentDescription}" }
        val amountMatch = Regex("(?:₹|Rs\\.?|INR)\\s*([0-9,]+)").find(allText)
        val payeeMatch = Regex("(?:Paying|Pay to|Sending to|भुगतान)\\s+([A-Za-z0-9 .]+)").find(allText)
        val isPaymentConfirm = amountMatch != null && (allText.contains("Pay", ignoreCase = true) || allText.contains("Send", ignoreCase = true))

        return ScreenSnapshot(
            timestampMs = System.currentTimeMillis(),
            packageName = packageName,
            activityName = activityName,
            nodes = collected,
            isSensitivePasswordOrPinScreen = false,
            isPaymentConfirmationScreen = isPaymentConfirm,
            detectedPayee = payeeMatch?.groupValues?.getOrNull(1)?.trim().orEmpty(),
            detectedAmount = amountMatch?.value.orEmpty()
        )
    }
}
