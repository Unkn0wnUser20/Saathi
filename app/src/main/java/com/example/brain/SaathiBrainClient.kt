package com.example.brain

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.config.SaathiConfig
import com.example.config.SaathiLanguage
import com.example.memory.EncryptedMemoryStore
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class SaathiBrainDecision(
    val intent: String,
    val language: String,
    val risk: Int,
    val riskReasons: List<String>,
    val spokenReply: String,
    val captionText: String,
    val highlightTargetText: String,
    val highlightBoundsHint: String,
    val nextAction: String,
    val requiresConfirmation: Boolean,
    val isLiveCloud: Boolean = true,
    val targetAppToOpen: String = "",
    val cleanSearchQuery: String = "",
    val contactOrPersonTarget: String = "",
    val messageOrTextToType: String = "",
    val uiElementToClick: String = "",
    val brainProviderUsed: String = "Gemini Cloud AI"
)

class SaathiBrainClient(private val memoryStore: EncryptedMemoryStore) {
    companion object {
        private const val TAG = "SaathiBrainClient"
        private const val SARVAM_CHAT_URL = "https://api.sarvam.ai/v1/chat/completions"
        private const val SARVAM_CHAT_MODEL = "sarvam-m"
        private const val GEMINI_BACKUP_MODEL = "gemini-3.5-flash-lite"
        private const val GEMINI_REST_MODEL = "gemini-2.5-flash"

        fun purifyQueryFromConversationalFiller(raw: String): String {
            if (raw.isBlank()) return ""
            return raw
                .replace(
                    Regex("(?i)\\b(let's\\s+say|lets\\s+say|suppose|for\\s+example|i\\s+tell\\s+it\\s+to|i\\s+want\\s+you\\s+to|can\\s+you|could\\s+you|would\\s+you|please|help\\s+me|go\\s+ahead\\s+and|real\\s+quick|really\\s+quick|pretty\\s+quick|super\\s+quick|quick|quickly|fast|right\\s+now|right\\s+away|for\\s+me|for\\s+a\\s+second|bro|buddy|just|actually|basically)\\b"),
                    " "
                )
                .replace(
                    Regex("(?i)^\\s*(open|launch|start|go\\s+to|search\\s+up|search\\s+for|search|look\\s+up|look\\s+for|find|install|download|get)\\s+"),
                    " "
                )
                .replace(
                    Regex("(?i)\\b(on|in|from|at|inside)\\s+(the\\s+)?(google\\s+play\\s*store|play\\s*store|playstore|google|chrome|youtube|instagram|whatsapp)\\b"),
                    " "
                )
                .replace(
                    Regex("(?i)\\b(play\\s*store|playstore)\\b"),
                    " "
                )
                .replace(
                    Regex("(?i)^\\s*(and\\s+)?(then\\s+)?(search\\s+up|search\\s+for|search|look\\s+up|look\\s+for|find|install|download|get)\\s+"),
                    " "
                )
                .replace(
                    Regex("(मुझे|कृपया|जल्दी\\s+से|फटाफट|अभी|खोलो|खोलें|और|में|से|पर|इंस्टॉल|डाउनलोड|करो|करें|मदद|ऐप|खोजो|खोजें)"),
                    " "
                )
                .replace(Regex("[,.;:!?\"']"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }

    private val decisionSchema = Schema.obj(
        properties = mapOf(
            "intent" to Schema.enumeration(
                values = listOf("ANSWER_QUERY", "DO_IT_STEP", "SCAM_WARNING"),
                description = "ANSWER_QUERY for questions/conversation, DO_IT_STEP when an app action or UI interaction should be executed, SCAM_WARNING if scam detected."
            ),
            "language" to Schema.string(description = "BCP-47 or short language code such as en or hi"),
            "risk" to Schema.integer(description = "Scam risk score 0-100"),
            "riskReasons" to Schema.array(
                items = Schema.string(),
                description = "Reasons for scam risk, empty if safe"
            ),
            "spokenReply" to Schema.string(description = "Helpful natural response to speak to the user in their selected language"),
            "captionText" to Schema.string(description = "Same concise text as spokenReply"),
            "highlightTargetText" to Schema.string(description = "UI element text to spotlight on screen, or empty string"),
            "highlightBoundsHint" to Schema.string(description = "Optional hint for screen element, or empty string"),
            "nextAction" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "OPEN_APP",
                    "SEARCH_PLAY_STORE",
                    "SEARCH_WEB",
                    "SEARCH_YOUTUBE",
                    "SEND_MESSAGE",
                    "TYPE_TEXT",
                    "CLICK_ELEMENT"
                ),
                description = "Exact action for the app to execute. NONE for general questions/conversation."
            ),
            "requiresConfirmation" to Schema.boolean(description = "True only for sensitive/payment confirmation"),
            "targetAppToOpen" to Schema.string(description = "Clean app name to open (e.g. Gallery, WhatsApp, Play Store, YouTube, Instagram, Google, Chrome, Settings) or empty string"),
            "cleanSearchQuery" to Schema.string(description = "Pure search keywords only without filler words, or empty string"),
            "contactOrPersonTarget" to Schema.string(description = "Contact/person name if messaging, or empty string"),
            "messageOrTextToType" to Schema.string(description = "Exact message or text to type, or empty string"),
            "uiElementToClick" to Schema.string(description = "Exact button/label to tap on screen (e.g. Install), or empty string")
        )
    )

    private val decisionGenConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = decisionSchema
        temperature = 0.1f
    }

    private val primaryGeminiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SaathiConfig.GEMINI_BRAIN_MODEL,
            generationConfig = decisionGenConfig
        )
    }

    private val backupGeminiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_BACKUP_MODEL,
            generationConfig = decisionGenConfig
        )
    }

    private val audioSttGeminiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SaathiConfig.GEMINI_BRAIN_MODEL
        )
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    /**
     * Transcribes recorded WAV audio using user-entered Gemini API key first (if provided),
     * falling back to Firebase AI Logic if configured.
     */
    suspend fun transcribeWavAudioWithGemini(
        wavBytes: ByteArray,
        language: SaathiLanguage
    ): String? = withContext(Dispatchers.IO) {
        if (wavBytes.size <= 100) return@withContext null
        val sttPrompt =
            "Listen to this audio carefully and transcribe ONLY the exact spoken words in ${language.englishName} (${language.nativeLabel}). " +
                "Output only the plain transcription with no extra commentary or quotes. If there is no speech, output empty string."

        val userGeminiKey = memoryStore.getEffectiveGeminiKey()
        if (userGeminiKey.isNotBlank()) {
            try {
                val b64Audio = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
                val parts = JSONArray().apply {
                    put(JSONObject().apply {
                        put("inlineData", JSONObject().apply {
                            put("mimeType", "audio/wav")
                            put("data", b64Audio)
                        })
                    })
                    put(JSONObject().put("text", sttPrompt))
                }
                val body = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                }
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_REST_MODEL:generateContent?key=$userGeminiKey"
                val req = Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                okHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val text = json.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text", "")
                            ?.trim()
                            .orEmpty()
                        if (text.isNotBlank()) return@withContext text
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "User Gemini Key audio STT failed", e)
            }
        }

        try {
            val response = withTimeout(SaathiConfig.AI_TIMEOUT_MS) {
                audioSttGeminiModel.generateContent(
                    content {
                        inlineData(wavBytes, "audio/wav")
                        text(sttPrompt)
                    }
                )
            }
            return@withContext response.text?.trim()?.ifBlank { null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini AI Logic audio STT failed", e)
            null
        }
    }

    /**
     * 100% CLOUD-ONLY AI BRAIN ROUTING USING USER-PROVIDED API KEYS (ZERO EMBEDDED SECRETS):
     * 1. If user entered their Gemini API key, calls Gemini REST API directly.
     * 2. If user entered their Sarvam AI API key, calls Sarvam AI (`sarvam-m`).
     * 3. If user did not provide a Gemini key (or REST failed), attempts Firebase AI Logic if configured.
     * 4. If all cloud AI brains fail, strictly fails with "Lost internet access." (`isLiveCloud = false`).
     */
    suspend fun reasonOverInput(
        userSpeech: String,
        screenSummary: String,
        language: SaathiLanguage,
        userAge: Int,
        optionalBitmap: Bitmap? = null,
        extraContext: String = ""
    ): SaathiBrainDecision = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val redactedSpeech = RedactionEngine.redact(userSpeech)
        val redactedScreen = RedactionEngine.redact(screenSummary)
        val redactedExtra = RedactionEngine.redact(extraContext)

        val systemPrompt = """
            You are SAATHI's Cloud AI Brain — a smart, warm, helpful everyday assistant and screen-aware voice co-pilot.
            EVERY single user request comes directly to you. The app performs ZERO decisions on its own; you decide EVERYTHING.
            User Language: ${language.englishName} (${language.nativeLabel}, code=${language.code}). User Age: $userAge.

            DECISION RULES:
            1. General questions, conversation, weather, health/prescription questions, advice, or greetings -> nextAction = "NONE", intent = "ANSWER_QUERY", targetAppToOpen = "", cleanSearchQuery = "". Give a direct, natural, helpful answer in `spokenReply`. If Context below has details (such as doctor prescriptions, medicines, or contacts), use them directly in `spokenReply`.
            2. Opening an app (e.g., "Open Gallery so I can see my photos", "Open Instagram", "Open Settings") -> nextAction = "OPEN_APP", intent = "DO_IT_STEP", targetAppToOpen = clean app name (e.g. "Gallery", "Instagram", "WhatsApp", "Settings"), cleanSearchQuery = "".
            3. Searching/installing on Play Store (e.g., "Open Play Store and install WhatsApp", "search up BGMI real quick") -> nextAction = "SEARCH_PLAY_STORE", intent = "DO_IT_STEP", targetAppToOpen = "Play Store", cleanSearchQuery = pure app name ONLY (e.g. "WhatsApp" or "BGMI"), uiElementToClick = "Install" if user asked to install/download.
            4. Searching YouTube -> nextAction = "SEARCH_YOUTUBE", targetAppToOpen = "YouTube", cleanSearchQuery = pure search keywords only.
            5. Searching web / Google / Chrome -> nextAction = "SEARCH_WEB", targetAppToOpen = "Google" or "Chrome", cleanSearchQuery = pure search keywords only (NEVER include conversational filler or unrelated phrases).
            6. Sending a message -> nextAction = "SEND_MESSAGE", targetAppToOpen = "WhatsApp"/"Instagram"/"Messages", contactOrPersonTarget = person name, messageOrTextToType = exact message content.
            7. Typing on the current screen -> nextAction = "TYPE_TEXT", messageOrTextToType = text to type.
            8. Clicking an element visible on the current screen -> nextAction = "CLICK_ELEMENT", uiElementToClick = exact button/item text.

            Return ONLY a valid JSON object matching:
            {"intent":"ANSWER_QUERY|DO_IT_STEP|SCAM_WARNING","language":"${language.code}","risk":0,"riskReasons":[],"spokenReply":"","captionText":"","highlightTargetText":"","highlightBoundsHint":"","nextAction":"NONE|OPEN_APP|SEARCH_PLAY_STORE|SEARCH_WEB|SEARCH_YOUTUBE|SEND_MESSAGE|TYPE_TEXT|CLICK_ELEMENT","requiresConfirmation":false,"targetAppToOpen":"","cleanSearchQuery":"","contactOrPersonTarget":"","messageOrTextToType":"","uiElementToClick":""}

            Current Screen Context: ${redactedScreen.sanitizedText}
            ${if (redactedExtra.sanitizedText.isNotBlank()) "User App & Document Context:\n${redactedExtra.sanitizedText}" else ""}
            User Said: "${redactedSpeech.sanitizedText}"
        """.trimIndent()

        // 1. USER-ENTERED GEMINI API KEY (Direct REST call with user's key)
        val userGeminiKey = memoryStore.getEffectiveGeminiKey()
        if (userGeminiKey.isNotBlank()) {
            try {
                val parts = JSONArray().apply {
                    if (optionalBitmap != null) {
                        val baos = ByteArrayOutputStream()
                        optionalBitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                        val b64Img = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        put(JSONObject().apply {
                            put("inlineData", JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", b64Img)
                            })
                        })
                    }
                    put(JSONObject().put("text", systemPrompt))
                }
                val payload = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                    put("generationConfig", JSONObject().apply {
                        put("responseMimeType", "application/json")
                        put("temperature", 0.1)
                    })
                }
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_REST_MODEL:generateContent?key=$userGeminiKey"
                val req = Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                okHttpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val json = JSONObject(bodyStr)
                        val text = json.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text", "")
                            ?.trim()
                            .orEmpty()
                        if (text.isNotBlank()) {
                            val latency = System.currentTimeMillis() - start
                            memoryStore.recordCloudRequest(
                                provider = "User Gemini API Key ($GEMINI_REST_MODEL)",
                                purpose = "Cloud AI Brain Task Decision",
                                redactedItems = (redactedSpeech.redactedCategories + redactedScreen.redactedCategories).distinct().ifEmpty { listOf("PII Redacted") },
                                latencyMs = latency
                            )
                            return@withContext parseDecisionJson(text, language, "Gemini ($GEMINI_REST_MODEL)")
                        }
                    } else {
                        Log.e(TAG, "User Gemini REST HTTP ${resp.code}: $bodyStr")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "User Gemini REST API call failed", e)
            }
        }

        // 2. USER-ENTERED SARVAM AI API KEY (`sarvam-m` REST API)
        if (memoryStore.hasEffectiveSarvamKey()) {
            try {
                val apiKey = memoryStore.getEffectiveSarvamKey()
                val messagesArr = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put(
                            "content",
                            "Return strictly a valid JSON object with fields: intent, language, risk, riskReasons, spokenReply, captionText, highlightTargetText, highlightBoundsHint, nextAction, requiresConfirmation, targetAppToOpen, cleanSearchQuery, contactOrPersonTarget, messageOrTextToType, uiElementToClick."
                        )
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", systemPrompt)
                    })
                }
                val payload = JSONObject().apply {
                    put("model", SARVAM_CHAT_MODEL)
                    put("messages", messagesArr)
                    put("max_tokens", 500)
                    put("temperature", 0.1)
                }

                val req = Request.Builder()
                    .url(SARVAM_CHAT_URL)
                    .addHeader("api-subscription-key", apiKey)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                okHttpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val json = JSONObject(bodyStr)
                        val choices = json.optJSONArray("choices")
                        if (choices != null && choices.length() > 0) {
                            val msg = choices.getJSONObject(0).optJSONObject("message")
                            val content = msg?.optString("content", "")?.trim().orEmpty()
                            if (content.isNotBlank()) {
                                val latency = System.currentTimeMillis() - start
                                memoryStore.recordCloudRequest(
                                    provider = "Sarvam AI Brain ($SARVAM_CHAT_MODEL)",
                                    purpose = "Cloud AI Brain Task Decision",
                                    redactedItems = listOf("PII Redacted"),
                                    latencyMs = latency
                                )
                                return@withContext parseDecisionJson(content, language, "Sarvam AI ($SARVAM_CHAT_MODEL)")
                            }
                        }
                    } else {
                        Log.e(TAG, "Sarvam AI HTTP ${resp.code}: $bodyStr")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sarvam cloud brain failed", e)
            }
        }

        // 3. FIREBASE AI LOGIC FALLBACK (When Firebase project is configured on this build)
        try {
            val response = withTimeout(SaathiConfig.AI_TIMEOUT_MS) {
                if (optionalBitmap != null) {
                    primaryGeminiModel.generateContent(
                        content {
                            image(optionalBitmap)
                            text(systemPrompt)
                        }
                    )
                } else {
                    primaryGeminiModel.generateContent(systemPrompt)
                }
            }
            val latency = System.currentTimeMillis() - start
            val text = response.text?.trim().orEmpty()
            if (text.isNotBlank()) {
                memoryStore.recordCloudRequest(
                    provider = "Gemini (${SaathiConfig.GEMINI_BRAIN_MODEL})",
                    purpose = "Cloud AI Brain Task Decision",
                    redactedItems = listOf("PII Redacted"),
                    latencyMs = latency
                )
                return@withContext parseDecisionJson(text, language, "Gemini (${SaathiConfig.GEMINI_BRAIN_MODEL})")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI primary failed", e)
        }

        try {
            val response = withTimeout(SaathiConfig.AI_TIMEOUT_MS) {
                if (optionalBitmap != null) {
                    backupGeminiModel.generateContent(
                        content {
                            image(optionalBitmap)
                            text(systemPrompt)
                        }
                    )
                } else {
                    backupGeminiModel.generateContent(systemPrompt)
                }
            }
            val latency = System.currentTimeMillis() - start
            val text = response.text?.trim().orEmpty()
            if (text.isNotBlank()) {
                memoryStore.recordCloudRequest(
                    provider = "Gemini ($GEMINI_BACKUP_MODEL)",
                    purpose = "Cloud AI Brain Task Decision",
                    redactedItems = listOf("PII Redacted"),
                    latencyMs = latency
                )
                return@withContext parseDecisionJson(text, language, "Gemini ($GEMINI_BACKUP_MODEL)")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI backup failed", e)
        }

        // 4. CLOUD-ONLY FAILURE: NEVER execute anything locally on its own!
        val latency = System.currentTimeMillis() - start
        memoryStore.recordCloudRequest(
            provider = "Cloud AI Unreachable",
            purpose = "Failed (Lost internet access)",
            redactedItems = listOf("No local action taken"),
            latencyMs = latency
        )

        val failMsg = "Lost internet access."
        return@withContext SaathiBrainDecision(
            intent = "CLOUD_ERROR",
            language = language.code,
            risk = 0,
            riskReasons = emptyList(),
            spokenReply = failMsg,
            captionText = failMsg,
            highlightTargetText = "",
            highlightBoundsHint = "",
            nextAction = "NONE",
            requiresConfirmation = false,
            isLiveCloud = false,
            targetAppToOpen = "",
            cleanSearchQuery = "",
            contactOrPersonTarget = "",
            messageOrTextToType = "",
            uiElementToClick = "",
            brainProviderUsed = "Failed (Lost internet access)"
        )
    }

    private fun parseDecisionJson(
        jsonString: String,
        fallbackLanguage: SaathiLanguage,
        providerLabel: String
    ): SaathiBrainDecision {
        val firstBrace = jsonString.indexOf('{')
        val lastBrace = jsonString.lastIndexOf('}')
        val extractedJson = if (firstBrace >= 0 && lastBrace > firstBrace) {
            jsonString.substring(firstBrace, lastBrace + 1)
        } else {
            jsonString.trim()
        }

        val json = JSONObject(extractedJson)
        val reasonsArr = json.optJSONArray("riskReasons")
        val reasons = if (reasonsArr != null) {
            (0 until reasonsArr.length()).map { reasonsArr.getString(it) }
        } else {
            emptyList()
        }
        val reply = json.optString("spokenReply", "Done.").trim()
        val caption = json.optString("captionText", reply).ifBlank { reply }
        val rawSearchQuery = json.optString("cleanSearchQuery", "").trim()
        val purifiedSearchQuery = purifyQueryFromConversationalFiller(rawSearchQuery)

        return SaathiBrainDecision(
            intent = json.optString("intent", "ANSWER_QUERY"),
            language = json.optString("language", fallbackLanguage.code),
            risk = json.optInt("risk", 0).coerceIn(0, 100),
            riskReasons = reasons,
            spokenReply = reply,
            captionText = caption,
            highlightTargetText = json.optString("highlightTargetText", "").trim(),
            highlightBoundsHint = json.optString("highlightBoundsHint", "").trim(),
            nextAction = json.optString("nextAction", "NONE").trim(),
            requiresConfirmation = json.optBoolean("requiresConfirmation", false),
            isLiveCloud = true,
            targetAppToOpen = json.optString("targetAppToOpen", "").trim(),
            cleanSearchQuery = purifiedSearchQuery,
            contactOrPersonTarget = json.optString("contactOrPersonTarget", "").trim(),
            messageOrTextToType = json.optString("messageOrTextToType", "").trim(),
            uiElementToClick = json.optString("uiElementToClick", "").trim(),
            brainProviderUsed = providerLabel
        )
    }
}
