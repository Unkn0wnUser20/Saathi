package com.example.shield

import com.example.config.SaathiLanguage

data class ScamShieldAssessment(
    val riskScore: Int, // 0 to 100
    val isHighRisk: Boolean,
    val warningTitle: String,
    val spokenExplanation: String,
    val reasons: List<String>,
    val detectedUrls: List<String>
)

/**
 * Deterministic On-Device Scam and Malicious Link Shield:
 * Continuously evaluates live screen text, browser URLs, and incoming message notifications:
 * - Malicious / phishing / unverified URLs (`http://`, `.xyz`, `.top`, `.click`, `.buzz`, `.apk`, `bit.ly`, `tinyurl`, `free-gift`, `kyc`, `lottery`, `hack`, `mod`, `claim-prize`, `bank-verify`)
 * - Urgency & threat wording ("KYC expires today", "account blocked in 1 hour", "electricity cut tonight")
 * - UPI Collect trap ("Enter UPI PIN to receive money", "Scan QR to receive refund")
 * - Lottery / prize / KBC / reward points expiring
 * - Remote-access app installation traps (AnyDesk, TeamViewer, QuickSupport, unknown APK install)
 * - Requests for OTP, PIN, CVV, Aadhaar, or PAN card update link
 */
object ScamShieldEngine {

    private data class ScamRule(
        val weight: Int,
        val pattern: Regex,
        val reasonEn: String,
        val reasonHi: String
    )

    private val rules = listOf(
        ScamRule(
            weight = 65,
            pattern = Regex("(?:receive|claim|get|credit|पाने के लिए|मिलेंगे).{0,35}(?:enter|put|share|डालें|दें).{0,20}(?:upi\\s*pin|pin|पिन)", RegexOption.IGNORE_CASE),
            reasonEn = "Asks you to enter your UPI PIN to RECEIVE money (UPI PIN is only for sending money!)",
            reasonHi = "पैसे प्राप्त करने के लिए यूपीआई पिन मांगा जा रहा है (पैसे पाने के लिए कभी पिन नहीं लगता!)"
        ),
        ScamRule(
            weight = 55,
            pattern = Regex("(?:kyc|केवाईसी|account|खाता|sim|सिम|electricity|बिजली).{0,30}(?:expire|block|suspend|cut|disconnect|update\\s*now|बंद|ब्लॉक|आज ही)", RegexOption.IGNORE_CASE),
            reasonEn = "Creates fake urgency threatening to block your account, KYC, SIM, or electricity",
            reasonHi = "खाता, केवाईसी या बिजली बंद होने का झूठा डर दिखाया जा रहा है"
        ),
        ScamRule(
            weight = 55,
            pattern = Regex("(?:won|winner|lottery|prize|kbc|jackpot|reward\\s*points|free\\s*gift|लॉटरी|इनाम|जीते हैं).{0,40}(?:lakh|crore|₹|rs|click|claim|लाख|करोड़)", RegexOption.IGNORE_CASE),
            reasonEn = "Promises a fake lottery, prize, or reward points payout",
            reasonHi = "लॉटरी या इनाम जीतने का लालच दिया जा रहा है"
        ),
        ScamRule(
            weight = 65,
            pattern = Regex("(?:anydesk|teamviewer|quicksupport|rustdesk|screen\\s*share|\\.apk\\b|install\\s*unknown\\s*app|mod\\s*apk)", RegexOption.IGNORE_CASE),
            reasonEn = "Attempts to download a dangerous APK file or remote screen-control app",
            reasonHi = "खतरनाक APK फाइल या फोन की स्क्रीन कंट्रोल करने वाला ऐप डाउनलोड करने का प्रयास"
        ),
        ScamRule(
            weight = 55,
            pattern = Regex("(?:share|send|tell|enter|verify|बताएं|भेजें).{0,25}(?:otp|cvv|password|aadhaar|pan\\s*card|ओटीपी|सीवीवी|पासवर्ड)", RegexOption.IGNORE_CASE),
            reasonEn = "Requests your secret OTP, CVV, password, or Aadhaar details",
            reasonHi = "आपका गुप्त ओटीपी (OTP), सीवीवी या पासवर्ड मांगा जा रहा है"
        ),
        ScamRule(
            weight = 60,
            pattern = Regex("(?:https?://)?(?:bit\\.ly|tinyurl\\.com|t\\.co|shorturl\\.at|is\\.gd|cutt\\.ly|[a-z0-9\\-]+\\.(?:xyz|top|buzz|click|link|apk|tk|ml|ga|cf|gq|pw|cc|club|online|site|live)|[a-z0-9\\-]*(?:kyc|prize|lottery|reward|free|gift|hack|phish|malicious|scam|login-bank|verify-account)[a-z0-9\\-]*\\.[a-z]{2,})(/\\S*)?", RegexOption.IGNORE_CASE),
            reasonEn = "Malicious, shortened, or phishing link detected on your screen",
            reasonHi = "स्क्रीन पर एक खतरनाक या नकली वेबसाइट लिंक (Malicious Link) मिला है"
        ),
        ScamRule(
            weight = 50,
            pattern = Regex("http://[a-z0-9\\-.]+\\.[a-z]{2,}(/\\S*)?", RegexOption.IGNORE_CASE),
            reasonEn = "Unencrypted insecure web link (http://) that may steal your information",
            reasonHi = "असुरक्षित वेबसाइट लिंक (http://) जो आपकी जानकारी चुरा सकता है"
        )
    )

    private val urlExtractor = Regex("(?:https?://|www\\.|bit\\.ly/|tinyurl\\.com/|[a-z0-9\\-]+\\.(?:xyz|top|click|apk|link)/)\\S*", RegexOption.IGNORE_CASE)

    fun evaluateText(
        text: String,
        language: SaathiLanguage,
        threshold: Int
    ): ScamShieldAssessment {
        var totalScore = 0
        val matchedReasons = mutableListOf<String>()

        for (rule in rules) {
            if (rule.pattern.containsMatchIn(text)) {
                totalScore += rule.weight
                matchedReasons.add(
                    if (language == SaathiLanguage.HINDI) rule.reasonHi else rule.reasonEn
                )
            }
        }

        val urls = urlExtractor.findAll(text).map { it.value }.toList()
        if (urls.isNotEmpty() && totalScore == 0 && urls.any { !it.contains(".gov.in") && !it.contains("google.com") }) {
            totalScore += 25
            matchedReasons.add(
                if (language == SaathiLanguage.HINDI) "इसमें एक बाहरी वेबसाइट लिंक है, क्लिक करने से पहले जांचें"
                else "Contains an external web link; check carefully before opening"
            )
        }

        val cappedScore = totalScore.coerceIn(0, 100)
        val isHigh = cappedScore >= threshold

        val title = if (isHigh) {
            if (language == SaathiLanguage.HINDI) "रुकिए! खतरनाक लिंक या धोखाधड़ी (Scam)"
            else "STOP! Malicious Link or Scam Detected"
        } else {
            if (language == SaathiLanguage.HINDI) "कोई खतरे का निशान नहीं मिला; फिर भी सावधान रहें"
            else "I found no warning signs; still be careful."
        }

        val spoken = if (isHigh) {
            val topReasons = matchedReasons.take(2).joinToString(". ")
            if (language == SaathiLanguage.HINDI) {
                "रुकिए! इस स्क्रीन पर धोखाधड़ी का खतरा ($cappedScore प्रतिशत) है। $topReasons। कृपया इस लिंक को तुरंत बंद करें और 'सुरक्षित वापस जाएँ' दबाएँ।"
            } else {
                "Stop! I detected a $cappedScore percent scam risk on this screen. $topReasons. Please do not continue—tap 'Go Back to Safety' right now."
            }
        } else {
            if (language == SaathiLanguage.HINDI) {
                "मुझे इस स्क्रीन पर कोई खतरे का निशान नहीं मिला; फिर भी सावधान रहें और कभी किसी को पिन या ओटीपी न दें।"
            } else {
                "I found no warning signs on this screen; still be careful and never share your PIN or OTP."
            }
        }

        return ScamShieldAssessment(
            riskScore = cappedScore,
            isHighRisk = isHigh,
            warningTitle = title,
            spokenExplanation = spoken,
            reasons = matchedReasons,
            detectedUrls = urls
        )
    }
}
