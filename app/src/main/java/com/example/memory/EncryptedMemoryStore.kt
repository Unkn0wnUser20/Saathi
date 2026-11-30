package com.example.memory

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.example.config.SaathiConfig
import com.example.config.SaathiLanguage
import com.example.config.SttProviderId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class UserProfile(
    val languageCode: String = SaathiLanguage.ENGLISH_IN.code,
    val age: Int = 60,
    val onboardingCompleted: Boolean = false,
    val textSizeMultiplier: Float = 1.05f,
    val speechSpeed: Float = 0.92f,
    val highContrast: Boolean = true,
    val demoModeEnabled: Boolean = false,
    val strictSpotlightMode: Boolean = true,
    val gmailReadOnlyConnected: Boolean = false,
    val wisprApiKeyOverride: String = "",
    val sarvamApiKeyOverride: String = "",
    val geminiApiKeyOverride: String = "",
    val preferredSttByLanguage: Map<String, String> = emptyMap()
) {
    val language: SaathiLanguage get() = SaathiLanguage.fromCode(languageCode)
    val scamRiskThreshold: Int
        get() = if (age >= 60) SaathiConfig.SENIOR_SCAM_RISK_THRESHOLD else SaathiConfig.DEFAULT_SCAM_RISK_THRESHOLD
}

data class TrustedPerson(
    val id: String,
    val relation: String,
    val name: String,
    val phone: String
)

data class MedicineItem(
    val id: String,
    val name: String,
    val purpose: String,
    val timing: String,
    val daysRemaining: Int
)

data class ReminderItem(
    val id: String,
    val title: String,
    val time24h: String,
    val category: String,
    val status: String = "PENDING"
)

data class MemoryFact(
    val id: String,
    val text: String,
    val timestamp: String
)

data class SaathiEventLog(
    val timestamp: String,
    val type: String,
    val detail: String,
    val timeSavedMinutes: Int = 5
)

data class PrivacyLedgerEntry(
    val timestamp: String,
    val provider: String,
    val purpose: String,
    val redactedItems: List<String>,
    val latencyMs: Long
)

data class AgentChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val providerBadge: String = "",
    val timestamp: String = ""
)

class EncryptedMemoryStore(private val context: Context) {
    companion object {
        private const val TAG = "EncryptedMemoryStore"
        private const val KEYSTORE_ALIAS = "saathi_memory_master_key_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        @Volatile
        private var INSTANCE: EncryptedMemoryStore? = null

        fun getInstance(context: Context): EncryptedMemoryStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: EncryptedMemoryStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val memoryDir = File(context.filesDir, "memory").apply { mkdirs() }
    private val summariesDir = File(memoryDir, "summaries").apply { mkdirs() }
    val ttsCacheDir = File(context.filesDir, "cache/tts").apply { mkdirs() }
    val docsCacheDir = File(context.filesDir, "cache/docs").apply { mkdirs() }

    private val profileFile = File(memoryDir, "profile.json")
    private val peopleFile = File(memoryDir, "people.json")
    private val medicinesFile = File(memoryDir, "medicines.json")
    private val remindersFile = File(memoryDir, "reminders.json")
    private val factsFile = File(memoryDir, "facts.json")
    private val eventsLogFile = File(memoryDir, "events.log")
    private val privacyLedgerFile = File(memoryDir, "privacy_ledger.json")

    private val _profileFlow = MutableStateFlow(UserProfile())
    val profileFlow: StateFlow<UserProfile> = _profileFlow.asStateFlow()

    private val _peopleFlow = MutableStateFlow<List<TrustedPerson>>(emptyList())
    val peopleFlow: StateFlow<List<TrustedPerson>> = _peopleFlow.asStateFlow()

    private val _medicinesFlow = MutableStateFlow<List<MedicineItem>>(emptyList())
    val medicinesFlow: StateFlow<List<MedicineItem>> = _medicinesFlow.asStateFlow()

    private val _remindersFlow = MutableStateFlow<List<ReminderItem>>(emptyList())
    val remindersFlow: StateFlow<List<ReminderItem>> = _remindersFlow.asStateFlow()

    private val _factsFlow = MutableStateFlow<List<MemoryFact>>(emptyList())
    val factsFlow: StateFlow<List<MemoryFact>> = _factsFlow.asStateFlow()

    private val _eventsFlow = MutableStateFlow<List<SaathiEventLog>>(emptyList())
    val eventsFlow: StateFlow<List<SaathiEventLog>> = _eventsFlow.asStateFlow()

    private val _privacyLedgerFlow = MutableStateFlow<List<PrivacyLedgerEntry>>(emptyList())
    val privacyLedgerFlow: StateFlow<List<PrivacyLedgerEntry>> = _privacyLedgerFlow.asStateFlow()

    init {
        reloadAll()
    }

    private fun getOrCreateSecretKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
            if (existing != null) {
                existing.secretKey
            } else {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                keyGen.generateKey()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Keystore unavailable in JVM test or restricted environment, using local fallback", e)
            null
        }
    }

    private fun writeEncrypted(file: File, plainText: String) {
        try {
            val key = getOrCreateSecretKey()
            if (key == null) {
                file.writeText(plainText)
                return
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val envelope = JSONObject().apply {
                put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                put("data", Base64.encodeToString(cipherBytes, Base64.NO_WRAP))
            }
            file.writeText(envelope.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write encrypted file ${file.name}", e)
            file.writeText(plainText)
        }
    }

    private fun readEncrypted(file: File): String? {
        if (!file.exists()) return null
        return try {
            val raw = file.readText()
            if (!raw.trim().startsWith("{\"iv\":")) {
                return raw
            }
            val key = getOrCreateSecretKey() ?: return raw
            val envelope = JSONObject(raw)
            val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
            val cipherBytes = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt ${file.name}", e)
            null
        }
    }

    fun reloadAll() {
        loadProfile()
        loadPeople()
        loadMedicines()
        loadReminders()
        loadFacts()
        loadEvents()
        loadPrivacyLedger()
    }

    private fun loadProfile() {
        val raw = readEncrypted(profileFile)
        if (raw == null) {
            val defaultProfile = UserProfile()
            saveProfile(defaultProfile)
            return
        }
        try {
            val obj = JSONObject(raw)
            val routingObj = obj.optJSONObject("preferredSttByLanguage")
            val routingMap = mutableMapOf<String, String>()
            if (routingObj != null) {
                routingObj.keys().forEach { k ->
                    routingMap[k] = routingObj.optString(k)
                }
            }
            _profileFlow.value = UserProfile(
                languageCode = obj.optString("languageCode", SaathiLanguage.ENGLISH_IN.code),
                age = obj.optInt("age", 60),
                onboardingCompleted = obj.optBoolean("onboardingCompleted", false),
                textSizeMultiplier = obj.optDouble("textSizeMultiplier", 1.05).toFloat(),
                speechSpeed = obj.optDouble("speechSpeed", 0.92).toFloat(),
                highContrast = obj.optBoolean("highContrast", true),
                demoModeEnabled = obj.optBoolean("demoModeEnabled", false),
                strictSpotlightMode = obj.optBoolean("strictSpotlightMode", true),
                gmailReadOnlyConnected = obj.optBoolean("gmailReadOnlyConnected", false),
                wisprApiKeyOverride = obj.optString("wisprApiKeyOverride", ""),
                sarvamApiKeyOverride = obj.optString("sarvamApiKeyOverride", ""),
                geminiApiKeyOverride = obj.optString("geminiApiKeyOverride", ""),
                preferredSttByLanguage = routingMap
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing profile.json", e)
        }
    }

    fun saveProfile(profile: UserProfile) {
        val obj = JSONObject().apply {
            put("languageCode", profile.languageCode)
            put("age", profile.age)
            put("onboardingCompleted", profile.onboardingCompleted)
            put("textSizeMultiplier", profile.textSizeMultiplier.toDouble())
            put("speechSpeed", profile.speechSpeed.toDouble())
            put("highContrast", profile.highContrast)
            put("demoModeEnabled", profile.demoModeEnabled)
            put("strictSpotlightMode", profile.strictSpotlightMode)
            put("gmailReadOnlyConnected", profile.gmailReadOnlyConnected)
            put("wisprApiKeyOverride", profile.wisprApiKeyOverride.trim())
            put("sarvamApiKeyOverride", profile.sarvamApiKeyOverride.trim())
            put("geminiApiKeyOverride", profile.geminiApiKeyOverride.trim())
            val routingObj = JSONObject()
            profile.preferredSttByLanguage.forEach { (k, v) -> routingObj.put(k, v) }
            put("preferredSttByLanguage", routingObj)
        }
        writeEncrypted(profileFile, obj.toString())
        _profileFlow.value = profile
    }

    fun getEffectiveWisprKey(): String = ""

    fun getEffectiveSarvamKey(): String = _profileFlow.value.sarvamApiKeyOverride.trim()

    fun getEffectiveGeminiKey(): String = _profileFlow.value.geminiApiKeyOverride.trim()

    fun hasEffectiveWisprKey(): Boolean = false

    fun hasEffectiveSarvamKey(): Boolean {
        val k = getEffectiveSarvamKey()
        return k.isNotBlank() && k != "YOUR_SARVAM_AI_API_KEY" && !k.startsWith("MY_")
    }

    fun hasEffectiveGeminiKey(): Boolean {
        val k = getEffectiveGeminiKey()
        return k.isNotBlank() && k != "YOUR_GEMINI_API_KEY" && !k.startsWith("MY_")
    }

    fun setPreferredSttForLanguage(languageCode: String, provider: SttProviderId) {
        val current = _profileFlow.value
        val updatedMap = current.preferredSttByLanguage.toMutableMap().apply {
            this[languageCode] = provider.name
        }
        saveProfile(current.copy(preferredSttByLanguage = updatedMap))
    }

    fun getSttProviderOrder(languageCode: String): List<SttProviderId> {
        val preferredName = _profileFlow.value.preferredSttByLanguage[languageCode]
        val preferred = SttProviderId.entries.firstOrNull { it.name == preferredName }
        val baseList = SaathiConfig.DEFAULT_STT_ROUTING[languageCode]
            ?: listOf(SttProviderId.WISPR_FLOW, SttProviderId.SARVAM_SAARAS, SttProviderId.GEMINI_AUDIO, SttProviderId.ANDROID_ON_DEVICE)
        return if (preferred != null) {
            listOf(preferred) + baseList.filter { it != preferred }
        } else {
            baseList
        }
    }

    private fun loadPeople() {
        val raw = readEncrypted(peopleFile)
        if (raw == null) {
            val defaults = listOf(
                TrustedPerson("p1", "Son", "Rahul Sharma", "+91 98201 11223"),
                TrustedPerson("p2", "Daughter", "Priya Verma", "+91 98112 33445"),
                TrustedPerson("p3", "Family Doctor", "Dr. Anand Kulkarni", "+91 98450 55667")
            )
            savePeople(defaults)
            return
        }
        try {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TrustedPerson(
                    id = o.optString("id"),
                    relation = o.optString("relation"),
                    name = o.optString("name"),
                    phone = o.optString("phone")
                )
            }
            _peopleFlow.value = list
        } catch (e: Exception) {
            Log.e(TAG, "Error loading people.json", e)
        }
    }

    fun savePeople(list: List<TrustedPerson>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("relation", p.relation)
                put("name", p.name)
                put("phone", p.phone)
            })
        }
        writeEncrypted(peopleFile, arr.toString())
        _peopleFlow.value = list
    }

    fun addOrUpdatePerson(person: TrustedPerson) {
        val updated = _peopleFlow.value.filter { it.id != person.id } + person
        savePeople(updated)
    }

    fun deletePerson(id: String) {
        savePeople(_peopleFlow.value.filter { it.id != id })
    }

    private fun loadMedicines() {
        val raw = readEncrypted(medicinesFile)
        if (raw == null) {
            val defaults = listOf(
                MedicineItem("m1", "Amlodipine 5mg", "Blood Pressure care", "Morning 8:30 AM after breakfast", 14),
                MedicineItem("m2", "Metformin 500mg", "Sugar control", "Night 8:30 PM after dinner", 20)
            )
            saveMedicines(defaults)
            return
        }
        try {
            val arr = JSONArray(raw)
            _medicinesFlow.value = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MedicineItem(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    purpose = o.optString("purpose"),
                    timing = o.optString("timing"),
                    daysRemaining = o.optInt("daysRemaining", 7)
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading medicines.json", e)
        }
    }

    fun saveMedicines(list: List<MedicineItem>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("name", m.name)
                put("purpose", m.purpose)
                put("timing", m.timing)
                put("daysRemaining", m.daysRemaining)
            })
        }
        writeEncrypted(medicinesFile, arr.toString())
        _medicinesFlow.value = list
    }

    private fun loadReminders() {
        val raw = readEncrypted(remindersFile)
        if (raw == null) {
            val defaults = listOf(
                ReminderItem("r1", "Amlodipine 5mg (BP Medicine)", "08:30", "MEDICINE", "TAKEN"),
                ReminderItem("r2", "Electricity Bill Due (₹1,420)", "11:00", "BILL", "PENDING"),
                ReminderItem("r3", "Metformin 500mg (After Dinner)", "20:30", "MEDICINE", "PENDING")
            )
            saveReminders(defaults)
            return
        }
        try {
            val arr = JSONArray(raw)
            _remindersFlow.value = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ReminderItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    time24h = o.optString("time24h"),
                    category = o.optString("category"),
                    status = o.optString("status", "PENDING")
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading reminders.json", e)
        }
    }

    fun saveReminders(list: List<ReminderItem>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("time24h", r.time24h)
                put("category", r.category)
                put("status", r.status)
            })
        }
        writeEncrypted(remindersFile, arr.toString())
        _remindersFlow.value = list
    }

    private fun loadFacts() {
        val raw = readEncrypted(factsFile)
        if (raw == null) {
            val defaults = listOf(
                MemoryFact("f1", "Apollo Clinic prescription sent by Dr. Anand Kulkarni", nowTimestamp())
            )
            saveFacts(defaults)
            return
        }
        try {
            val arr = JSONArray(raw)
            _factsFlow.value = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MemoryFact(o.optString("id"), o.optString("text"), o.optString("timestamp"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading facts.json", e)
        }
    }

    fun saveFacts(list: List<MemoryFact>) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(JSONObject().apply {
                put("id", f.id)
                put("text", f.text)
                put("timestamp", f.timestamp)
            })
        }
        writeEncrypted(factsFile, arr.toString())
        _factsFlow.value = list
    }

    fun addFact(text: String) {
        val fact = MemoryFact("f_${System.currentTimeMillis()}", text, nowTimestamp())
        saveFacts(listOf(fact) + _factsFlow.value)
    }

    fun deleteFact(id: String) {
        saveFacts(_factsFlow.value.filter { it.id != id })
    }

    private fun loadEvents() {
        val raw = readEncrypted(eventsLogFile)
        if (raw == null) {
            val defaults = listOf(
                SaathiEventLog(nowTimestamp(), "SCAM_BLOCKED", "Blocked fake 'KYC expires today, enter UPI PIN' SMS link", 15),
                SaathiEventLog(nowTimestamp(), "DOC_EXPLAINED", "Explained Apollo Clinic Dr. Kulkarni prescription", 10),
                SaathiEventLog(nowTimestamp(), "TASK_GUIDED", "Guided electricity bill lookup with Spotlight", 8),
                SaathiEventLog(nowTimestamp(), "REMINDER_KEPT", "Morning BP medicine Amlodipine 5mg taken on time", 5)
            )
            saveEvents(defaults)
            return
        }
        try {
            val arr = JSONArray(raw)
            _eventsFlow.value = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SaathiEventLog(
                    timestamp = o.optString("timestamp"),
                    type = o.optString("type"),
                    detail = o.optString("detail"),
                    timeSavedMinutes = o.optInt("timeSavedMinutes", 5)
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading events.log", e)
        }
    }

    private fun saveEvents(list: List<SaathiEventLog>) {
        val arr = JSONArray()
        list.forEach { ev ->
            arr.put(JSONObject().apply {
                put("timestamp", ev.timestamp)
                put("type", ev.type)
                put("detail", ev.detail)
                put("timeSavedMinutes", ev.timeSavedMinutes)
            })
        }
        writeEncrypted(eventsLogFile, arr.toString())
        _eventsFlow.value = list
    }

    fun logEvent(type: String, detail: String, timeSavedMinutes: Int = 5) {
        val ev = SaathiEventLog(nowTimestamp(), type, detail, timeSavedMinutes)
        saveEvents(listOf(ev) + _eventsFlow.value)
    }

    private fun loadPrivacyLedger() {
        val raw = readEncrypted(privacyLedgerFile)
        if (raw == null) {
            val defaults = listOf(
                PrivacyLedgerEntry(
                    timestamp = nowTimestamp(),
                    provider = "On-Device Scam Shield",
                    purpose = "Evaluated incoming message locally (0 bytes sent to cloud)",
                    redactedItems = listOf("OTP", "Phone Number"),
                    latencyMs = 4L
                )
            )
            savePrivacyLedger(defaults)
            return
        }
        try {
            val arr = JSONArray(raw)
            _privacyLedgerFlow.value = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val redArr = o.optJSONArray("redactedItems") ?: JSONArray()
                val items = (0 until redArr.length()).map { redArr.getString(it) }
                PrivacyLedgerEntry(
                    timestamp = o.optString("timestamp"),
                    provider = o.optString("provider"),
                    purpose = o.optString("purpose"),
                    redactedItems = items,
                    latencyMs = o.optLong("latencyMs", 0L)
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading privacy_ledger.json", e)
        }
    }

    private fun savePrivacyLedger(list: List<PrivacyLedgerEntry>) {
        val arr = JSONArray()
        list.forEach { entry ->
            arr.put(JSONObject().apply {
                put("timestamp", entry.timestamp)
                put("provider", entry.provider)
                put("purpose", entry.purpose)
                val rArr = JSONArray()
                entry.redactedItems.forEach { rArr.put(it) }
                put("redactedItems", rArr)
                put("latencyMs", entry.latencyMs)
            })
        }
        writeEncrypted(privacyLedgerFile, arr.toString())
        _privacyLedgerFlow.value = list
    }

    fun recordCloudRequest(
        provider: String,
        purpose: String,
        redactedItems: List<String>,
        latencyMs: Long
    ) {
        val entry = PrivacyLedgerEntry(
            timestamp = nowTimestamp(),
            provider = provider,
            purpose = purpose,
            redactedItems = redactedItems,
            latencyMs = latencyMs
        )
        savePrivacyLedger((listOf(entry) + _privacyLedgerFlow.value).take(100))
    }

    fun saveDailySummary(summaryText: String) {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val file = File(summariesDir, "$dateStr.json")
        val obj = JSONObject().apply {
            put("date", dateStr)
            put("summary", summaryText)
        }
        writeEncrypted(file, obj.toString())
    }

    fun getRelevantContextSnippet(): String {
        val peopleNames = _peopleFlow.value.joinToString(", ") { "${it.relation}: ${it.name}" }
        val meds = _medicinesFlow.value.joinToString(", ") { "${it.name} (${it.timing})" }
        val facts = _factsFlow.value.take(3).joinToString("; ") { it.text }
        return "Trusted Contacts: [$peopleNames]. Active Medicines: [$meds]. Notes: [$facts]."
    }

    fun exportAllMemoryJson(): String {
        return JSONObject().apply {
            put("profileLanguage", _profileFlow.value.languageCode)
            put("trustedPeopleCount", _peopleFlow.value.size)
            put("medicinesCount", _medicinesFlow.value.size)
            put("remindersCount", _remindersFlow.value.size)
            put("factsCount", _factsFlow.value.size)
            put("eventsLogged", _eventsFlow.value.size)
        }.toString(2)
    }

    fun forgetEverything() {
        memoryDir.listFiles()?.forEach { it.deleteRecursively() }
        ttsCacheDir.listFiles()?.forEach { it.deleteRecursively() }
        docsCacheDir.listFiles()?.forEach { it.deleteRecursively() }
        memoryDir.mkdirs()
        summariesDir.mkdirs()
        ttsCacheDir.mkdirs()
        docsCacheDir.mkdirs()
        savePeople(emptyList())
        saveMedicines(emptyList())
        saveReminders(emptyList())
        saveFacts(emptyList())
        saveEvents(emptyList())
        savePrivacyLedger(emptyList())
    }

    private fun nowTimestamp(): String =
        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date())
}
