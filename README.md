# SAATHI (साथी) — Voice-First, Screen-Aware Everyday AI Co-Pilot for India

**Saathi** ("companion" in Hindi) is an installable Android APK (`com.aistudio.saathi.rxkvmp`) built with Kotlin, Jetpack Compose, and Android Accessibility APIs. It sits patiently beside elderly adults, blind and low-vision people, first-time smartphone users, and regional-language speakers across India:

1. **Real-Time Screen Awareness (`SaathiAccessibilityService`)**: Watches live window events (debounced to ~400ms, 1–2% battery/hr, paused when screen is off) and draws the floating **Saathi Orb** via `TYPE_ACCESSIBILITY_OVERLAY` (no separate overlay permission required).
2. **Sensitive-Screen Guard & On-Device Redaction (`RedactionEngine`)**: Never reads or stores password fields (`isPassword`), UPI PIN entry screens, OTP boxes, or keyboard keystrokes. Shows the *"Saathi is not looking here, for your safety"* chip on PIN screens and strips OTPs, Aadhaar numbers, card numbers, CVVs, and phone numbers on-device before any cloud call.
3. **Automatic Scam & Link Shield (`ScamShieldEngine` + `SaathiNotificationListener`)**: Intercepts phishing links, fake *"KYC expires today"* threats, *"Enter UPI PIN to receive money"* collect scams, lottery messages, and AnyDesk remote-access traps with an immediate full-screen red spoken warning. Never says *"this is safe"*—says *"I found no warning signs; still be careful."*
4. **Dual Voice Input (`Wispr Flow` + `Sarvam AI Saaras v3`) & Voice Output (`Sarvam AI Bulbul v3`)**:
   - **User Voice Input (STT)**: Routes commands and message dictation through **Wispr Flow Voice Interface API** (auto-edits filler words, fixes punctuation, uses local trusted contact names dictionary) and uses **Sarvam AI Saaras v3 (`saaras:v3`)** for code-mixed Hinglish and verbatim shopkeeper/caller quotes (*"Saathi, listen to this shopkeeper"*), with automatic fallback to **Gemini Audio** and **Android SpeechRecognizer**.
   - **App Voice Output (TTS)**: Uses **Sarvam AI Bulbul v3 (`bulbul:v3`)** with an age-adapted slower default pace (`0.85x` for 60+) and a deterministic SHA-256 disk speech cache (`cache/tts/`), falling back to **Gemini TTS** and **Android TextToSpeech**.
   - **Side-by-Side Voice Test Screen**: Benchmarks Wispr Flow and Sarvam AI Saaras v3 on the same utterance with a one-tap *"Use this one for this language"* button saved in `memory/profile.json`.
5. **Real-Time Spotlight (`Guide Me`) & Automated (`Do It For Me`) with Hard Safety Denylist**: Dims the screen around the target element with touch-consuming panels in strict mode, blocks wrong taps, and enforces a code-level `SafetyDenylistGuard` that **never** enters a UPI PIN or taps a final Pay/Confirm/Send Money button—always handing control back to the user with a Spotlight.
6. **Voice-Driven Document Finder, PDF Renderer & Camera Scanner**: Finds doctor prescriptions and bills, renders PDFs natively via Android's `PdfRenderer`, explains medicines and timings in plain spoken language (*"Please confirm with your doctor or pharmacist"*), creates one-tap medicine reminders, reads Indian currency notes (₹500/₹200) aloud, and shares summaries with family (*"Son: Rahul Sharma"*) only after spoken confirmation.

---

## 1. Configuring API Keys (Wispr Flow, Sarvam AI & Gemini)

- **Gemini Brain (`gemini-3.8-flash`)**: Powered automatically by **Firebase AI Logic** and **Firebase App Check**—**no `GEMINI_API_KEY` is needed**.
- **Wispr Flow & Sarvam AI Keys**:
  - In **Google AI Studio**: Open the **Secrets panel** in the AI Studio UI and set:
    - `WISPR_API_KEY` (from [https://api-docs.wisprflow.ai](https://api-docs.wisprflow.ai))
    - `SARVAM_API_KEY` (from [https://dashboard.sarvam.ai](https://dashboard.sarvam.ai))
  - The Secrets Gradle Plugin automatically injects `.env` / `.env.example` keys into `BuildConfig.WISPR_API_KEY` and `BuildConfig.SARVAM_API_KEY`.
  - **Production Note**: In production deployments, replace direct client keys with a lightweight backend token proxy (Wispr Flow client-token flow) so no long-lived key ships inside the APK.

---

## 2. How to Build and Install the APK

### Option A: In Google AI Studio (Instant Streaming Emulator & APK Export)
1. Use the **Streaming Android Emulator** on the right to interact with Saathi immediately.
2. To install on your physical Android phone, open the **Settings / Export menu** in AI Studio and click **Generate APK** or **Export Project ZIP**.

### Option B: Build in Android Studio or Command Line
1. Extract the project and open it in **Android Studio Ladybug or newer** (JDK 17+).
2. Let Gradle sync complete, then click **Build > Build Bundle(s) / APK(s) > Build APK(s)**, or run from the terminal:
   ```bash
   ./gradlew assembleDebug
   ```
3. The installable debug APK is generated at:
   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```
4. Copy `app-debug.apk` to your Android phone (or run `adb install -r app/build/outputs/apk/debug/app-debug.apk`) and tap to install.

---

## 3. Enabling the Saathi Accessibility Service (Including Android 13+ Restricted Settings)

1. Open **Saathi** and pick your language (हिन्दी, मराठी, తెలుగు, ਪੰਜਾਬੀ, বাংলা, English, Tamil, ಕನ್ನಡ, മലയാളം, ગુજરાતી, ଓଡ଼ିଆ) and age.
2. Tap **"Enable Saathi Accessibility Service"**.
3. **Android 13 / 14 / 15 Sideloaded APK Note**: If the toggle is greyed out with *"Restricted setting"*:
   - Tap the **"Android 13+ Allow Restricted Settings"** helper button in Saathi (or open Android **Settings > Apps > Saathi**).
   - Tap the **three dots (⋮)** in the top-right corner of the App Info screen and select **"Allow restricted settings"**.
   - Return to **Settings > Accessibility > Installed Apps > Saathi Screen Co-Pilot & Scam Shield** and turn the switch **ON**.

---

## 4. Troubleshooting Table

| Symptom | Cause | Fix |
| :--- | :--- | :--- |
| **Accessibility toggle is greyed out ("Restricted setting")** | Android 13+ blocks sideloaded APKs from enabling accessibility until explicitly allowed. | Go to **Settings > Apps > Saathi > Top-right ⋮ menu > Allow restricted settings**, then enable Saathi in Accessibility Settings. |
| **Service stops after a few hours** | Aggressive OEM battery optimization (Xiaomi/Realme/Vivo/Samsung). | Go to **Settings > Apps > Saathi > Battery** and set to **Unrestricted / Don't Optimize**. |
| **No sound when Saathi speaks** | Media volume is muted or orb mute toggle is active. | Raise phone media volume or long-press the Saathi Orb and tap **Unmute Voice**. |
| **Wispr Flow or Sarvam AI returns HTTP 401/429 or offline** | API key not set or no internet connection. | Saathi automatically falls through its 4-stage chain (Wispr Flow → Sarvam Saaras v3 → Gemini Audio → Android On-Device Speech) and logs the fallback in **Voice Test**. |
| **Banking app blocks overlay or returns empty screen** | Banking apps set `FLAG_SECURE` or block accessibility inspection on PIN screens. | Saathi respects `FLAG_SECURE`, displays *"Saathi is not looking here, for your safety"*, and stays out of the way. |

---

## 5. Honest Limitations & Cross-Platform (Android vs iOS) Architecture

- **Android (Top Priority — Full System Co-Pilot)**: Supports live cross-app screen reading (`SaathiAccessibilityService`), the system-wide floating orb (`TYPE_ACCESSIBILITY_OVERLAY`), zero-click scam interception across WhatsApp/SMS (`SaathiNotificationListener`), Spotlight `Guide Me`, and `Do It For Me` automation with the hard payment denylist.
- **iOS / iPhone Compatibility**: Because iOS sandboxes every app and prohibits third-party apps from reading other apps' screens or drawing system-wide touch-blocking overlays, the cross-platform shared engines (Wispr Flow + Sarvam AI Saaras v3/Bulbul v3 voice pipeline, Gemini JSON Brain, on-device `RedactionEngine`, Doctor PDF Explainer, and Spoken Reminders) run identically inside the app, while scam checks on iOS use the Share Sheet / screenshot import flow.

---

## 6. Five-Minute Live Demo Script (Read While Screen-Recording Your Phone)

- **0:00 – 0:45 | Onboarding & Native Language Greeting**: Launch Saathi. Tap **हिन्दी** and set Age to **68**. Hear Saathi greet you warmly in a slower, clear Sarvam AI voice. Show that there is zero login, zero email, and a plain-language privacy disclosure.
- **0:45 – 1:45 | Floating Orb, Hinglish Input & Voice Test (Wispr Flow vs Sarvam AI)**: Tap the floating saffron **Saathi Orb** (or the quick prompt *"Raju ko do sau rupaye bhejo"*). Watch the live waveform and large caption bubble appear. Open **Voice Test** from the home screen to show **Wispr Flow** (auto-edited) and **Sarvam AI Saaras v3** (code-mixed) transcripts and latency side by side, then tap *"Use this one for this language"*.
- **1:45 – 2:45 | Automatic Scam & Link Shield (Zero User Action)**: Open the **Practice Area** and tap *"1. Fake Bank KYC Urgency Link"* or *"2. Enter UPI PIN to Receive ₹4,500"*. Watch the full-screen red Scam Warning overlay appear immediately with Risk Score `92/100`, spoken explanation in Hindi/English, and large buttons (*"Go back to safety"*, *"Ask my family"*). Test the safe message from Rahul to show Saathi says *"I found no warning signs; still be careful."*
- **2:45 – 3:45 | Spotlight 'Guide Me' & 'Do It For Me' Hard Payment Stop**: In the **Practice Area**, tap *"Run 'Do It For Me' (Pay ₹200 to Raju Electronics)"*. Watch the pulsing Spotlight step through verifying the payee name and amount, and **hard-stop before the final Pay button**, speaking: *"For your safety, Saathi never taps Pay or enters a PIN. Check the name and amount, then tap Pay yourself."* Toggle the **Simulated UPI PIN Screen** to show the top privacy chip: *"Saathi is not looking here, for your safety."*
- **3:45 – 5:00 | Doctor PDF Finder, Currency Scanner & Encrypted Memory / Privacy Ledger**: Open **Find & Explain a Document**, select `Apollo_Clinic_Dr_Kulkarni_Prescription.pdf`, view the rendered PDF page, and hear Saathi explain **Amlodipine 5mg** and **Metformin 500mg** in plain Hindi with the doctor confirmation reminder. Tap **1-Tap Medicine Reminders** and **Send to My Son (Rahul)** (showing the spoken confirmation dialog). Finish by opening **My Memory**, **Privacy Ledger**, and **Impact Stats**.
