# SAATHI (साथी): a voice-first AI companion for everyday smartphone use in India

> **Saathi** means "companion" in Hindi. It is an Android app that sits beside people who find smartphones hard to use, and protects them from scams while helping them in their own language.

## The problem

Millions of people in India now own a smartphone but struggle to use it safely:

- An elderly person gets *"Your account will be blocked in one hour, click here"* and is too afraid to tap anything, or taps and loses money.
- Someone is told to *"enter your UPI PIN to receive money"* and pays a stranger instead.
- A first-time smartphone user, or someone with limited English or low vision, cannot read the screen well enough to book, pay, or find a document.
- Existing assistants run single commands. They do not see the screen, do not follow Hinglish or regional speech, and do not guide step by step.

## What Saathi does

| Feature | What it does for the user |
|---|---|
| **Floating Saathi Orb** | A small button over every app. Tap it, speak, and Saathi answers in your language. No wake word and no always-listening microphone. |
| **Scam & Link Shield** | Checks messages, notifications and on-screen content for phishing links, fake KYC threats, "enter PIN to receive money" tricks and remote-access traps, and shows a spoken warning banner with a "Go Back to Safety" button. It warns the user; it does not lock the screen. It never says "this is safe"; it says no warning signs were found and to stay careful. |
| **Sensitive-screen guard** | Does not read password fields, UPI PIN screens or OTP boxes. Personal details such as OTPs, Aadhaar, card numbers and phone numbers are removed on the device before any cloud request. |
| **Guide Me (Spotlight)** | Dims the screen around the right button and walks the user through a task step by step. |
| **Do It For Me, with a hard safety stop** | Can perform low-risk steps for the user, but a code-level denylist means it **never enters a UPI PIN and never taps a final Pay / Confirm / Send Money button**. It hands control back to the user. |
| **Document explainer** | Finds a document such as a prescription, renders the PDF, and explains it in plain spoken language with a reminder to confirm with a doctor or pharmacist. |
| **Voice in 11 languages** | English, Hindi, Marathi, Telugu, Punjabi, Bengali, Tamil, Kannada, Gujarati, Malayalam and Odia. |
| **Privacy by design** | No login, no email. Settings and keys are stored on the phone using AES-GCM encryption backed by the Android Keystore. A privacy ledger records what was sent to the cloud. |

## Quick Start (for judges and testers)

**1. Install**
1. Download `app-debug.apk` from the release link above onto your Android phone.
2. Tap it to install. If asked, allow "Install unknown apps" for your browser or file manager.

**2. Get a free API key (about 1 minute)**
Saathi uses **your own key**; none is bundled in the app.
- **Gemini key (recommended):** create one at https://aistudio.google.com/apikey
- **Sarvam AI key (optional, for Indian-language voice):** create one at https://dashboard.sarvam.ai

At least one key is required on the onboarding screen. The key stays on your phone, encrypted.

**3. Choose your language** and continue.

**4. Turn on the Saathi Accessibility Service**
1. Tap **Enable Saathi Accessibility Service** in the app.
2. Open **Settings → Accessibility → Installed apps → Saathi Screen Co-Pilot & Scam Shield** and switch it **ON**.

**If the switch is greyed out ("Restricted setting")**, which is normal for sideloaded apps on Android 13 and later:
1. Open **Settings → Apps → Saathi**.
2. Tap the **three dots (⋮)** at the top right.
3. Choose **Allow restricted settings**.
4. Go back to Accessibility and switch Saathi **ON**.

**5. Try it:** tap the glowing orb and speak, or open the **Practice Area** inside the app to see the scam warning and the "Do It For Me" safety stop without using real apps.

## How it works

```text
Voice in  → Sarvam Saaras v3 → Gemini audio → Android SpeechRecognizer   (first available)
Brain     → Gemini (your key) → Sarvam → structured JSON decision
Voice out → Sarvam Bulbul v3 → Gemini TTS → Android TextToSpeech          (first available)
```

- **Screen awareness:** an Android Accessibility Service watches window changes (debounced), reads visible text from other apps (skipping password and PIN screens), and checks it against on-device scam rules. The scam banner that appears over other apps needs Android's "Display over other apps" permission. Message notifications are checked too once Notification Access is granted.
- **Safety layers:** `RedactionEngine` cleans text before cloud calls, `ScamShieldEngine` scores risk with keyword and pattern rules (not an AI model), and `SafetyDenylistGuard` blocks payment and PIN actions in code, regardless of what the AI model suggests.
- **Fallbacks:** if one speech or AI provider fails, the next one is tried, ending with on-device Android speech.

**Built with:** Kotlin, Jetpack Compose, Android Accessibility APIs, CameraX, Retrofit/OkHttp/Moshi, Gemini API, Sarvam AI.

## Building from source

**Option A: GitHub Actions (no setup).** Push to `main`, open the **Actions** tab, open the latest run, and download **saathi-debug-apk** from *Artifacts*.

**Option B: Android Studio**
1. Install Android Studio (recent version) with JDK 17.
2. Clone the repo and open it. Let Gradle sync (the project uses Gradle 9.3.1).
3. The debug build signs with `debug.keystore` in the project root, which is not committed. Create it once from the project root:
   ```bash
   keytool -genkeypair -v -keystore debug.keystore -storepass android -keypass android \
     -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
     -dname "CN=Android Debug,O=Android,C=US"
   ```
4. Run **Build → Build APK(s)**. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

No `google-services.json` is needed. The Firebase fallback is optional and not configured in this repo.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Accessibility switch is greyed out | Android 13+ blocks sideloaded apps | Use **Allow restricted settings** (see Quick Start step 4) |
| Replies fail or the app says it lost internet access | No internet, or the API key is wrong, expired or out of quota | Check your connection, then re-enter the key in Saathi's settings |
| Cannot continue past onboarding | No API key entered | Enter a Gemini or Sarvam key |
| No sound when Saathi speaks | Media volume low or voice muted | Raise media volume, or long-press the orb and tap **Unmute Voice** |
| Service stops after a few hours | Phone battery optimisation | **Settings → Apps → Saathi → Battery → Unrestricted** |
| A banking app shows nothing | The bank app protects its screens | Expected. Saathi respects secure screens and stays out of the way |
| New APK will not install over an old one | Each CI build uses a fresh debug key | Uninstall the old version first |

## Honest limitations

- **Prototype.** This is a hackathon build. Expect rough edges.
- **Android only for the full experience.** iOS does not allow apps to read other apps' screens or draw system-wide overlays, so cross-app protection is not possible there.
- **Bring your own key.** Voice and AI quality depend on your key's availability and quota.
- **Not a guarantee.** Saathi reduces scam risk, but it cannot catch everything. It does not replace caution, your bank, or your doctor.
- **Planned, not yet active:** Wispr Flow voice input is not enabled in this build.

## Privacy

- No account, login or email.
- Passwords, UPI PINs, OTP fields and keystrokes are never read or stored.
- Personal numbers are removed on the device before any request leaves the phone.
- API keys and settings are encrypted on the device and are never uploaded to this repository.

---

*Made for people who deserve a patient friend on their phone.*
