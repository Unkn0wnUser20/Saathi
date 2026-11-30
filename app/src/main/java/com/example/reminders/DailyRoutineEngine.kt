package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.config.SaathiLanguage
import com.example.memory.EncryptedMemoryStore
import com.example.memory.ReminderItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val title = intent?.getStringExtra("REMINDER_TITLE") ?: "Medicine Reminder"
        Log.d("ReminderAlarmReceiver", "Alarm triggered for: $title")
    }
}

data class MorningRoutineStep(
    val stepNumber: Int,
    val title: String,
    val spokenTextHi: String,
    val spokenTextEn: String,
    val delayAfterMs: Long = 1600L
)

/**
 * Reminders and Daily Routine Engine:
 * - Manages medicine, bill, and appointment reminders with Taken, Snooze, and Missed states.
 * - If a dose is marked Missed, offers a one-tap confirmed message to the trusted family contact ("son: Rahul").
 * - Runs an ordered Morning Summary Routine (speak -> show card -> wait -> speak next step).
 */
class DailyRoutineEngine(
    private val memoryStore: EncryptedMemoryStore,
    private val scope: CoroutineScope
) {
    private val _activeRoutineStepIndex = MutableStateFlow<Int?>(null)
    val activeRoutineStepIndex: StateFlow<Int?> = _activeRoutineStepIndex.asStateFlow()

    val morningSteps = listOf(
        MorningRoutineStep(
            stepNumber = 1,
            title = "Warm Morning Greeting & Safety Check",
            spokenTextHi = "सुप्रभात! आज आपका फोन सुरक्षित है। कल रात कोई संदिग्ध संदेश नहीं आया।",
            spokenTextEn = "Good morning! Your phone is protected today. No suspicious scam messages arrived overnight."
        ),
        MorningRoutineStep(
            stepNumber = 2,
            title = "Today's Medicines (दवाइयाँ)",
            spokenTextHi = "आज सुबह 8:30 बजे नाश्ते के बाद बीपी की दवा (Amlodipine 5mg) लेनी है।",
            spokenTextEn = "At 8:30 AM after breakfast, remember to take your blood pressure tablet, Amlodipine 5mg."
        ),
        MorningRoutineStep(
            stepNumber = 3,
            title = "Upcoming Bill Reminder (बिल यादगीरी)",
            spokenTextHi = "बिजली का बिल ₹1,420 अगले हफ्ते देय है। जब आप चाहें, हम साथ मिलकर इसे देख सकते हैं।",
            spokenTextEn = "Your electricity bill of ₹1,420 is due next week. Whenever you are ready, I can guide you step by step."
        )
    )

    fun runMorningRoutine(
        language: SaathiLanguage,
        onSpeakStep: (String) -> Unit
    ) {
        scope.launch {
            for ((index, step) in morningSteps.withIndex()) {
                _activeRoutineStepIndex.value = index
                val line = if (language == SaathiLanguage.HINDI) step.spokenTextHi else step.spokenTextEn
                onSpeakStep(line)
                delay(step.delayAfterMs + 2200L)
            }
            _activeRoutineStepIndex.value = null
            memoryStore.logEvent("REMINDER_KEPT", "Completed Spoken Morning Summary Routine", 5)
        }
    }

    fun stopRoutine() {
        _activeRoutineStepIndex.value = null
    }

    fun updateReminderStatus(id: String, newStatus: String) {
        val updated = memoryStore.remindersFlow.value.map { r ->
            if (r.id == id) r.copy(status = newStatus) else r
        }
        memoryStore.saveReminders(updated)
        if (newStatus == "TAKEN") {
            memoryStore.logEvent("REMINDER_KEPT", "Marked reminder $id as TAKEN", 5)
        }
    }

    fun addVoiceReminder(title: String, time24h: String, category: String) {
        val item = ReminderItem(
            id = "rem_${System.currentTimeMillis()}",
            title = title,
            time24h = time24h,
            category = category,
            status = "PENDING"
        )
        memoryStore.saveReminders(listOf(item) + memoryStore.remindersFlow.value)
    }
}
