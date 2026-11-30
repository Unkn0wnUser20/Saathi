package com.example.brain

data class RedactionResult(
    val sanitizedText: String,
    val redactedCategories: List<String>
)

/**
 * On-device redaction guard applied before ANY text or screen node tree is sent to a cloud model.
 * Strips OTPs, card numbers, bank account numbers, Aadhaar numbers, phone numbers, and UPI PINs.
 */
object RedactionEngine {
    private val otpRegex = Regex("\\b(?:OTP|otp|code|Code|PIN|pin|ओटीपी|पिन)\\s*(?:is|है|:|-)?\\s*\\d{4,8}\\b")
    private val sixDigitStandaloneOtp = Regex("\\b\\d{6}\\b")
    private val cardOrAccountRegex = Regex("\\b(?:\\d[ -]*?){12,16}\\b")
    private val aadhaarRegex = Regex("\\b\\d{4}\\s\\d{4}\\s\\d{4}\\b")
    private val indianPhoneRegex = Regex("(?:\\+91[\\-\\s]?)?[6-9]\\d{9}\\b")
    private val cvvRegex = Regex("\\b(?:CVV|cvv)\\s*[:\\-]?\\s*\\d{3,4}\\b")

    fun redact(rawText: String): RedactionResult {
        var working = rawText
        val categories = mutableSetOf<String>()

        if (otpRegex.containsMatchIn(working)) {
            working = otpRegex.replace(working, "[REDACTED_OTP_OR_PIN]")
            categories.add("OTP/PIN")
        }
        if (cvvRegex.containsMatchIn(working)) {
            working = cvvRegex.replace(working, "[REDACTED_CVV]")
            categories.add("CVV")
        }
        if (aadhaarRegex.containsMatchIn(working)) {
            working = aadhaarRegex.replace(working, "[REDACTED_AADHAAR]")
            categories.add("Aadhaar Number")
        }
        if (cardOrAccountRegex.containsMatchIn(working)) {
            working = cardOrAccountRegex.replace(working, "[REDACTED_CARD_OR_ACCOUNT]")
            categories.add("Card/Account Number")
        }
        if (indianPhoneRegex.containsMatchIn(working)) {
            working = indianPhoneRegex.replace(working, "[REDACTED_PHONE]")
            categories.add("Phone Number")
        }
        if (sixDigitStandaloneOtp.containsMatchIn(working)) {
            working = sixDigitStandaloneOtp.replace(working, "[REDACTED_6DIGIT_CODE]")
            categories.add("6-Digit Code")
        }

        return RedactionResult(
            sanitizedText = working,
            redactedCategories = categories.toList()
        )
    }
}
