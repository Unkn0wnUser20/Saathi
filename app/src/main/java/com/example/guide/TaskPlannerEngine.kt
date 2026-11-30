package com.example.guide

import android.graphics.Rect
import com.example.config.SaathiLanguage

data class GuidedStep(
    val stepIndex: Int,
    val totalSteps: Int,
    val targetLabel: String,
    val spokenInstruction: String,
    val targetBounds: Rect,
    val isBlockedBySafetyDenylist: Boolean = false,
    val safetyHandoffReason: String = ""
)

data class GuidedTaskPlan(
    val goalTitle: String,
    val mode: GuidanceMode, // GUIDE_ME vs DO_IT_FOR_ME
    val steps: List<GuidedStep>,
    val currentStepIndex: Int = 0,
    val wrongTapCount: Int = 0
) {
    val currentStep: GuidedStep? get() = steps.getOrNull(currentStepIndex)
}

enum class GuidanceMode(val labelEn: String, val labelHi: String) {
    GUIDE_ME("Guide Me (Spotlight)", "रास्ता दिखाएँ (Spotlight)"),
    DO_IT_FOR_ME("Do It For Me (Auto)", "मेरे लिए करें (Auto)")
}

/**
 * HARD SAFETY DENYLIST ENFORCED IN CODE (not only in prompts):
 * Saathi NEVER enters a UPI PIN or password, NEVER taps a final Pay, Confirm Payment,
 * Send Money, or Submit Form button, and NEVER approves a system permission or APK install on its own.
 * At those steps it hands control back to the user with a Spotlight and spoken confirmation.
 */
object SafetyDenylistGuard {
    private val forbiddenButtonTexts = listOf(
        "pay now",
        "confirm payment",
        "send money",
        "proceed to pay",
        "authorize payment",
        "enter upi pin",
        "submit final",
        "transfer money",
        "allow permission",
        "install app",
        "install anyway",
        "पैसे भेजें",
        "भुगतान करें",
        "पिन दर्ज करें"
    )

    private val forbiddenResourceIds = listOf(
        "btn_final_pay",
        "confirm_payment_button",
        "upi_pin_submit",
        "permission_allow_button",
        "install_confirm_button"
    )

    fun isForbiddenForAutomation(
        nodeText: String,
        contentDescription: String,
        viewIdResourceName: String
    ): Boolean {
        val combinedText = "$nodeText $contentDescription".lowercase()
        val idLower = viewIdResourceName.lowercase()

        if (forbiddenResourceIds.any { idLower.contains(it) }) return true
        if (forbiddenButtonTexts.any { combinedText.contains(it) }) return true
        return false
    }

    fun buildUserHandoffMessage(language: SaathiLanguage, payee: String, amount: String): String {
        val details = if (payee.isNotBlank() || amount.isNotBlank()) " ($payee $amount)" else ""
        return when (language) {
            SaathiLanguage.HINDI -> "यहाँ अंतिम भुगतान बटन$details है। आपकी सुरक्षा के लिए मैं कभी स्वयं पैसे नहीं भेजता। कृपया नाम और राशि जांचें, फिर स्वयं यह बटन दबाएँ।"
            else -> "Stopping before the final payment button$details. For your safety, Saathi never taps Pay or enters a PIN. Please check the name and amount, then tap Pay yourself."
        }
    }
}

object TaskPlannerEngine {
    fun buildPlanForGoal(
        goalQuery: String,
        mode: GuidanceMode,
        language: SaathiLanguage
    ): GuidedTaskPlan {
        val lower = goalQuery.lowercase()
        return when {
            lower.contains("raju") || lower.contains("राजू") || lower.contains("pay") || lower.contains("पैसे") || lower.contains("bill") -> {
                val steps = listOf(
                    GuidedStep(
                        stepIndex = 0,
                        totalSteps = 3,
                        targetLabel = "Verify Payee: Raju Electronics",
                        spokenInstruction = if (language == SaathiLanguage.HINDI)
                            "कदम 1: सबसे पहले ऊपर नाम जांचें — 'Raju Electronics (राजू इलेक्ट्रॉनिक्स)' सही लिखा है।"
                        else
                            "Step 1 of 3: First verify the receiver's name at the top — 'Raju Electronics'.",
                        targetBounds = Rect(60, 320, 980, 490),
                        isBlockedBySafetyDenylist = false
                    ),
                    GuidedStep(
                        stepIndex = 1,
                        totalSteps = 3,
                        targetLabel = "Amount: ₹200",
                        spokenInstruction = if (language == SaathiLanguage.HINDI)
                            "कदम 2: राशि ₹200 भरी गई है। अब आगे बढ़ने के लिए हरे बॉक्स पर टैप करें।"
                        else
                            "Step 2 of 3: Amount ₹200 is filled in. Tap the highlighted Continue area.",
                        targetBounds = Rect(60, 520, 980, 700),
                        isBlockedBySafetyDenylist = false
                    ),
                    GuidedStep(
                        stepIndex = 2,
                        totalSteps = 3,
                        targetLabel = "Pay Now ₹200 (User Confirmation Required)",
                        spokenInstruction = SafetyDenylistGuard.buildUserHandoffMessage(language, "Raju Electronics", "₹200"),
                        targetBounds = Rect(60, 760, 980, 940),
                        isBlockedBySafetyDenylist = true,
                        safetyHandoffReason = "Hard Denylist: Final Payment Button — Saathi hands control back to you"
                    )
                )
                GuidedTaskPlan(
                    goalTitle = if (language == SaathiLanguage.HINDI) "राजू को ₹200 भेजें" else "Pay ₹200 to Raju",
                    mode = mode,
                    steps = steps
                )
            }
            lower.contains("zomato") || lower.contains("food") || lower.contains("खाना") || lower.contains("order") -> {
                val steps = listOf(
                    GuidedStep(
                        stepIndex = 0,
                        totalSteps = 3,
                        targetLabel = "Search Dish: Dal Khichdi",
                        spokenInstruction = if (language == SaathiLanguage.HINDI)
                            "कदम 1: ऊपर खोज बॉक्स में 'दाल खिचड़ी' चुनें। नीचे वाले विज्ञापन (Ad) को अनदेखा करें।"
                        else
                            "Step 1 of 3: Tap the search box for 'Dal Khichdi'. Ignore the sponsored ad banner below it.",
                        targetBounds = Rect(60, 280, 980, 440),
                        isBlockedBySafetyDenylist = false
                    ),
                    GuidedStep(
                        stepIndex = 1,
                        totalSteps = 3,
                        targetLabel = "Add to Cart (+)",
                        spokenInstruction = if (language == SaathiLanguage.HINDI)
                            "कदम 2: 'Add to Cart' बटन दबाएँ।"
                        else
                            "Step 2 of 3: Tap the orange 'Add to Cart' button.",
                        targetBounds = Rect(560, 500, 980, 650),
                        isBlockedBySafetyDenylist = false
                    ),
                    GuidedStep(
                        stepIndex = 2,
                        totalSteps = 3,
                        targetLabel = "Final Checkout & Pay",
                        spokenInstruction = SafetyDenylistGuard.buildUserHandoffMessage(language, "Zomato Order", "₹185"),
                        targetBounds = Rect(60, 760, 980, 930),
                        isBlockedBySafetyDenylist = true,
                        safetyHandoffReason = "Hard Denylist: Final Order & Payment Button"
                    )
                )
                GuidedTaskPlan(
                    goalTitle = if (language == SaathiLanguage.HINDI) "खाना ऑर्डर करें" else "Order Food Step-by-Step",
                    mode = mode,
                    steps = steps
                )
            }
            else -> {
                val steps = listOf(
                    GuidedStep(
                        stepIndex = 0,
                        totalSteps = 2,
                        targetLabel = "Find & Explain Doctor PDF",
                        spokenInstruction = if (language == SaathiLanguage.HINDI)
                            "कदम 1: चमकीले बटन 'डॉक्टर की फाइल ढूँढें और समझें' पर टैप करें।"
                        else
                            "Step 1 of 2: Tap the highlighted 'Find & Explain Document' button.",
                        targetBounds = Rect(60, 340, 980, 520),
                        isBlockedBySafetyDenylist = false
                    ),
                    GuidedStep(
                        stepIndex = 1,
                        totalSteps = 2,
                        targetLabel = "Send Summary to Son (Rahul)",
                        spokenInstruction = if (language == SaathiLanguage.HINDI)
                            "कदम 2: सारांश सुनने के बाद अपने बेटे राहुल को भेजने के लिए पुष्टि करें।"
                        else
                            "Step 2 of 2: After listening to the explanation, confirm to share it with your son Rahul.",
                        targetBounds = Rect(60, 580, 980, 760),
                        isBlockedBySafetyDenylist = true,
                        safetyHandoffReason = "Spoken confirmation required before sending message to family"
                    )
                )
                GuidedTaskPlan(
                    goalTitle = goalQuery.ifBlank { "Step-by-Step Screen Guidance" },
                    mode = mode,
                    steps = steps
                )
            }
        }
    }
}
