package com.example.config

enum class SaathiLanguage(
    val code: String,
    val sarvamCode: String,
    val nativeLabel: String,
    val englishName: String,
    val sampleTestSentence: String,
    val greeting: String
) {
    ENGLISH_IN(
        code = "en",
        sarvamCode = "en-IN",
        nativeLabel = "English",
        englishName = "Indian English",
        sampleTestSentence = "What is today's weather or help me open WhatsApp",
        greeting = "Hi! I am Saathi. Tap the glowing orb anytime and ask me anything."
    ),
    HINDI(
        code = "hi",
        sarvamCode = "hi-IN",
        nativeLabel = "हिन्दी",
        englishName = "Hindi / Hinglish",
        sampleTestSentence = "आज का मौसम क्या है या WhatsApp खोलो",
        greeting = "नमस्ते! मैं साथी हूँ। कभी भी चमकते ऑर्ब पर टैप करें और मुझसे कुछ भी पूछें।"
    ),
    MARATHI(
        code = "mr",
        sarvamCode = "mr-IN",
        nativeLabel = "मराठी",
        englishName = "Marathi",
        sampleTestSentence = "आजचे हवामान काय आहे",
        greeting = "नमस्कार! मी साथी आहे. मदतीसाठी कधीही गोल ऑर्बवर टॅप करा."
    ),
    TELUGU(
        code = "te",
        sarvamCode = "te-IN",
        nativeLabel = "తెలుగు",
        englishName = "Telugu",
        sampleTestSentence = "ఈరోజు వాతావరణం ఎలా ఉంది",
        greeting = "నమస్కారం! నేను మీ సాథీని. ఎప్పుడైనా మాట్లాడండి."
    ),
    PUNJABI(
        code = "pa",
        sarvamCode = "pa-IN",
        nativeLabel = "ਪੰਜਾਬੀ",
        englishName = "Punjabi",
        sampleTestSentence = "आज दा मौसम की है",
        greeting = "ਸਤਿ ਸ੍ਰੀ ਅਕਾਲ! ਮੈਂ ਸਾਥੀ ਹਾਂ।"
    ),
    BENGALI(
        code = "bn",
        sarvamCode = "bn-IN",
        nativeLabel = "বাংলা",
        englishName = "Bengali",
        sampleTestSentence = "আজকের আবহাওয়া কেমন",
        greeting = "নমস্কার! আমি সাথী।"
    ),
    TAMIL(
        code = "ta",
        sarvamCode = "ta-IN",
        nativeLabel = "தமிழ்",
        englishName = "Tamil",
        sampleTestSentence = "இன்றைய வானிலை என்ன",
        greeting = "வணக்கம்! நான் சாத்தி."
    ),
    KANNADA(
        code = "kn",
        sarvamCode = "kn-IN",
        nativeLabel = "ಕನ್ನಡ",
        englishName = "Kannada",
        sampleTestSentence = "ಇಂದಿನ ಹವಾಮಾನ ಹೇಗಿದೆ",
        greeting = "ನಮಸ್ಕಾರ! ನಾನು ಸಾಥಿ."
    ),
    GUJARATI(
        code = "gu",
        sarvamCode = "gu-IN",
        nativeLabel = "ગુજરાતી",
        englishName = "Gujarati",
        sampleTestSentence = "આજનું હવામાન કેવું છે",
        greeting = "નમસ્તે! હું સાથી છું."
    ),
    MALAYALAM(
        code = "ml",
        sarvamCode = "ml-IN",
        nativeLabel = "മലയാളം",
        englishName = "Malayalam",
        sampleTestSentence = "ഇന്നത്തെ കാലാവസ്ഥ എന്താണ്",
        greeting = "നമസ്കാരം! ഞാൻ സാഥിയാണ്."
    ),
    ODIA(
        code = "or",
        sarvamCode = "od-IN",
        nativeLabel = "ଓଡ଼ିଆ",
        englishName = "Odia",
        sampleTestSentence = "ଆଜିର ପାଣିପାଗ କିପରି",
        greeting = "ନମସ୍କାର! ମୁଁ ସାଥୀ।"
    );

    companion object {
        fun fromCode(code: String): SaathiLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.sarvamCode.equals(code, ignoreCase = true) }
                ?: ENGLISH_IN
    }
}

enum class SttProviderId(val displayName: String, val badge: String) {
    SARVAM_SAARAS("Sarvam AI Saaras v3", "Sarvam AI (STT)"),
    GEMINI_AUDIO("Gemini Multimodal Audio", "Gemini Audio (STT)"),
    ANDROID_ON_DEVICE("Android SpeechRecognizer", "Android Voice (STT)"),
    WISPR_FLOW("Sarvam AI Saaras v3", "Sarvam AI (STT)")
}

enum class TtsProviderId(val displayName: String) {
    SARVAM_BULBUL("Sarvam AI Bulbul v3"),
    GEMINI_TTS("Gemini 3.1 Flash TTS"),
    ANDROID_TTS("Android TextToSpeech")
}

object SaathiConfig {
    const val GEMINI_BRAIN_MODEL = "gemini-3.8-flash"
    const val GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"
    const val AI_TIMEOUT_MS = 60_000L

    const val SARVAM_STT_URL = "https://api.sarvam.ai/speech-to-text"
    const val SARVAM_STT_MODEL = "saaras:v3"
    const val SARVAM_TTS_URL = "https://api.sarvam.ai/text-to-speech"
    const val SARVAM_TTS_MODEL = "bulbul:v3"
    const val SARVAM_DEFAULT_VOICE = "meera"

    const val WISPR_WS_URL = ""
    const val WISPR_REST_URL = ""
    const val WISPR_WARMUP_URL = ""

    const val AUDIO_SAMPLE_RATE = 16000
    const val SILENCE_DURATION_STOP_MS = 2300L
    const val MAX_RECORDING_DURATION_MS = 12_500L
    const val NOISE_FLOOR_EMA_ALPHA = 0.08f
    const val SPEECH_RMS_MULTIPLIER = 2.2f
    const val MIN_RMS_THRESHOLD = 280f

    const val SCREEN_DEBOUNCE_MS = 350L
    const val DEFAULT_SCAM_RISK_THRESHOLD = 45
    const val SENIOR_SCAM_RISK_THRESHOLD = 40

    val DEFAULT_STT_ROUTING: Map<String, List<SttProviderId>> = SaathiLanguage.entries.associate { lang ->
        lang.code to listOf(
            SttProviderId.SARVAM_SAARAS,
            SttProviderId.GEMINI_AUDIO,
            SttProviderId.ANDROID_ON_DEVICE
        )
    }

    fun hasWisprKey(): Boolean = false
    fun getWisprKey(): String = ""

    fun hasSarvamKey(): Boolean = false

    fun getSarvamKey(): String = ""

    val COMMON_PHRASES: Map<SaathiLanguage, List<String>> = mapOf(
        SaathiLanguage.ENGLISH_IN to listOf(
            "Hi! I am Saathi. Tap the glowing orb anytime and ask me anything.",
            "Warning! This message or link looks like a scam."
        ),
        SaathiLanguage.HINDI to listOf(
            "नमस्ते! मैं साथी हूँ। कभी भी चमकते ऑर्ब पर टैप करें और मुझसे कुछ भी पूछें।",
            "सावधान! यह एक धोखाधड़ी या स्कैम लग रहा है।"
        )
    )
}
