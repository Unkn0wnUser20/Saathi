package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.example.brain.SaathiBrainClient
import com.example.brain.SaathiBrainDecision
import com.example.memory.EncryptedMemoryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ActionExecutionOutcome(
    val executed: Boolean,
    val summary: String,
    val launchedPackageOrUrl: String = ""
)

/**
 * Strict Cloud-AI-Driven Action Executor (`SaathiActionExecutor`):
 * - NEVER parses or acts on `userSpeech` locally on its own.
 * - If `!decision.isLiveCloud`, does NOTHING and returns failure ("Lost internet access.").
 * - Strictly executes ONLY the `nextAction` and structured parameters returned by the Cloud AI Brain:
 *   - `NONE`: Do not launch/click anything; speak the AI Brain's answer.
 *   - `OPEN_APP`: Opens `decision.targetAppToOpen` (including Gallery, Photos, WhatsApp, Instagram, Settings, etc.).
 *   - `SEARCH_PLAY_STORE`: Opens Play Store searching `decision.cleanSearchQuery` and taps `Install` if AI specified it.
 *   - `SEARCH_YOUTUBE`: Opens YouTube searching `decision.cleanSearchQuery`.
 *   - `SEARCH_WEB`: Opens Google/Chrome searching `decision.cleanSearchQuery`.
 *   - `SEND_MESSAGE`: Opens `targetAppToOpen`, finds `contactOrPersonTarget`, types `messageOrTextToType`, and sends.
 *   - `TYPE_TEXT`: Types `decision.messageOrTextToType` into the active screen field.
 *   - `CLICK_ELEMENT`: Taps `decision.uiElementToClick` on the active screen.
 */
object SaathiActionExecutor {

    private val commonAppPackages = mapOf(
        "instagram" to listOf("com.instagram.android"),
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "play store" to listOf("com.android.vending"),
        "playstore" to listOf("com.android.vending"),
        "google play" to listOf("com.android.vending"),
        "youtube" to listOf("com.google.android.youtube"),
        "chrome" to listOf("com.android.chrome", "org.chromium.chrome"),
        "browser" to listOf("com.android.chrome"),
        "gmail" to listOf("com.google.android.gm"),
        "email" to listOf("com.google.android.gm"),
        "maps" to listOf("com.google.android.apps.maps"),
        "google maps" to listOf("com.google.android.apps.maps"),
        "messages" to listOf("com.google.android.apps.messaging", "com.android.mms"),
        "sms" to listOf("com.google.android.apps.messaging", "com.android.mms"),
        "phone" to listOf("com.google.android.dialer", "com.android.dialer"),
        "camera" to listOf("com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera"),
        "photos" to listOf(
            "com.google.android.apps.photos",
            "com.android.gallery3d",
            "com.android.gallery",
            "com.sec.android.gallery3d",
            "com.miui.gallery"
        ),
        "gallery" to listOf(
            "com.google.android.apps.photos",
            "com.android.gallery3d",
            "com.android.gallery",
            "com.sec.android.gallery3d",
            "com.miui.gallery",
            "com.coloros.gallery3d",
            "com.oneplus.gallery",
            "com.vivo.gallery"
        ),
        "google" to listOf("com.google.android.googlequicksearchbox", "com.android.chrome")
    )

    private val webFallbacks = mapOf(
        "instagram" to "https://www.instagram.com",
        "whatsapp" to "https://web.whatsapp.com",
        "play store" to "https://play.google.com/store",
        "playstore" to "https://play.google.com/store",
        "youtube" to "https://m.youtube.com",
        "gmail" to "https://mail.google.com",
        "maps" to "https://maps.google.com",
        "google" to "https://www.google.com"
    )

    fun getInstalledLauncherAppNames(context: Context): List<String> {
        return runCatching {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
                .mapNotNull { it.loadLabel(pm)?.toString()?.trim()?.takeIf(String::isNotBlank) }
                .distinct()
                .take(40)
        }.getOrDefault(emptyList())
    }

    fun executeDecisionAndUserCommand(
        context: Context,
        memoryStore: EncryptedMemoryStore,
        scope: CoroutineScope,
        decision: SaathiBrainDecision
    ): ActionExecutionOutcome {
        // STRICT CLOUD GATE: Never act locally if cloud AI did not succeed
        if (!decision.isLiveCloud) {
            return ActionExecutionOutcome(false, "Lost internet access.")
        }

        val action = decision.nextAction.trim().uppercase()
        val targetApp = decision.targetAppToOpen.trim()
        val cleanSearch = SaathiBrainClient.purifyQueryFromConversationalFiller(decision.cleanSearchQuery)
        val contactName = decision.contactOrPersonTarget.trim()
        val messageBody = decision.messageOrTextToType.trim()
        val clickTarget = decision.uiElementToClick.trim().ifBlank { decision.highlightTargetText.trim() }

        val liveSnap = SaathiAccessibilityService.instance?.captureLiveExternalSnapshotNow()
            ?: SaathiCoreStateBus.latestScreenSnapshot.value

        when (action) {
            "NONE" -> {
                return ActionExecutionOutcome(false, "")
            }

            "TYPE_TEXT" -> {
                if (messageBody.isNotBlank()) {
                    val typed = SaathiAccessibilityService.instance?.performTextInputOnScreen(
                        textToType = messageBody,
                        submitAfterTyping = true,
                        clickSendButtonAfter = false
                    ) ?: false
                    if (typed) {
                        val summary = "AI Brain typed '$messageBody'"
                        memoryStore.logEvent("ACTION_COMPLETED", summary, 4)
                        return ActionExecutionOutcome(true, summary)
                    }
                }
                return ActionExecutionOutcome(false, "")
            }

            "SEARCH_PLAY_STORE" -> {
                val launched = launchPlayStoreSearch(context, cleanSearch)
                if (launched) {
                    val wantsInstall = clickTarget.equals("Install", ignoreCase = true)
                    val summary = if (wantsInstall && cleanSearch.isNotBlank()) {
                        "AI Brain opened Play Store for '$cleanSearch' & tapping Install"
                    } else if (cleanSearch.isNotBlank()) {
                        "AI Brain opened Play Store search for '$cleanSearch'"
                    } else {
                        "AI Brain opened Play Store"
                    }
                    memoryStore.logEvent("ACTION_COMPLETED", summary, 5)

                    if (wantsInstall && cleanSearch.isNotBlank()) {
                        scope.launch(Dispatchers.Main) {
                            delay(2000)
                            val a11y = SaathiAccessibilityService.instance ?: return@launch
                            a11y.captureLiveExternalSnapshotNow()
                            val clickedInstall = a11y.performSafeNodeClick("Install")
                            if (!clickedInstall) {
                                a11y.performSafeNodeClick(cleanSearch)
                                delay(1600)
                                a11y.captureLiveExternalSnapshotNow()
                                a11y.performSafeNodeClick("Install")
                            }
                        }
                    }
                    return ActionExecutionOutcome(true, summary, "com.android.vending")
                }
                return ActionExecutionOutcome(false, "")
            }

            "SEARCH_YOUTUBE" -> {
                val query = cleanSearch.ifBlank { messageBody }
                if (query.isNotBlank() && launchYouTubeSearch(context, query)) {
                    val summary = "AI Brain opened YouTube and searched for '$query'"
                    memoryStore.logEvent("ACTION_COMPLETED", summary, 5)
                    return ActionExecutionOutcome(true, summary, "com.google.android.youtube")
                } else if (launchAppByNameOrPackage(context, "YouTube")) {
                    val summary = "AI Brain opened YouTube"
                    memoryStore.logEvent("ACTION_COMPLETED", summary, 4)
                    return ActionExecutionOutcome(true, summary, "com.google.android.youtube")
                }
                return ActionExecutionOutcome(false, "")
            }

            "SEARCH_WEB" -> {
                val query = cleanSearch.ifBlank { messageBody }
                if (query.isNotBlank() && launchWebSearch(context, query)) {
                    val summary = "AI Brain searched Google for '$query'"
                    memoryStore.logEvent("ACTION_COMPLETED", summary, 5)
                    scope.launch(Dispatchers.Main) {
                        delay(2100)
                        val a11y = SaathiAccessibilityService.instance ?: return@launch
                        a11y.captureLiveExternalSnapshotNow()
                        a11y.performSafeNodeClick(query)
                    }
                    return ActionExecutionOutcome(true, summary, targetApp.ifBlank { "Google" })
                } else if (targetApp.isNotBlank() && launchAppByNameOrPackage(context, targetApp)) {
                    val summary = "AI Brain opened $targetApp"
                    memoryStore.logEvent("ACTION_COMPLETED", summary, 4)
                    return ActionExecutionOutcome(true, summary, targetApp)
                }
                return ActionExecutionOutcome(false, "")
            }

            "SEND_MESSAGE" -> {
                val isWhatsApp = targetApp.contains("whatsapp", ignoreCase = true) ||
                    liveSnap?.packageName?.contains("whatsapp", ignoreCase = true) == true
                val isInstagram = targetApp.contains("instagram", ignoreCase = true) ||
                    liveSnap?.packageName?.contains("instagram", ignoreCase = true) == true

                val knownContactPhone = if (contactName.isNotBlank()) {
                    memoryStore.peopleFlow.value.firstOrNull {
                        it.name.contains(contactName, ignoreCase = true) ||
                            it.relation.contains(contactName, ignoreCase = true)
                    }?.phone?.replace(Regex("[^0-9+]"), "").orEmpty()
                } else {
                    ""
                }

                if (isWhatsApp && knownContactPhone.isNotBlank() && messageBody.isNotBlank()) {
                    if (launchWhatsAppDirectMessage(context, knownContactPhone, messageBody)) {
                        scope.launch(Dispatchers.Main) {
                            delay(1800)
                            SaathiAccessibilityService.instance?.clickSendMessageButtonOnScreen()
                        }
                        val summary = "AI Brain opened WhatsApp chat with $contactName and typed '$messageBody'"
                        memoryStore.logEvent("ACTION_COMPLETED", summary, 6)
                        return ActionExecutionOutcome(true, summary, "com.whatsapp")
                    }
                }

                val openedNewApp = if (targetApp.isNotBlank()) {
                    launchAppByNameOrPackage(context, targetApp)
                } else {
                    false
                }

                scope.launch(Dispatchers.Main) {
                    if (openedNewApp) delay(2100)
                    val a11y = SaathiAccessibilityService.instance ?: return@launch
                    a11y.captureLiveExternalSnapshotNow()

                    var openedChat = if (contactName.isNotBlank()) {
                        a11y.performSafeNodeClick(contactName)
                    } else {
                        false
                    }

                    if (!openedChat) {
                        if (isInstagram) {
                            a11y.clickMessengerOrDmIconOnScreen()
                            delay(1400)
                            a11y.captureLiveExternalSnapshotNow()
                        }

                        if (contactName.isNotBlank()) {
                            openedChat = a11y.performSafeNodeClick(contactName)
                            if (!openedChat) {
                                a11y.clickSearchIconOrBarOnScreen()
                                delay(750)
                                a11y.performTextInputOnScreen(
                                    textToType = contactName,
                                    fieldHint = "Search",
                                    submitAfterTyping = true
                                )
                                delay(1400)
                                a11y.captureLiveExternalSnapshotNow()
                                a11y.performSafeNodeClick(contactName)
                            }
                        } else if (!isInstagram) {
                            a11y.clickMessengerOrDmIconOnScreen()
                        }
                    }

                    if (messageBody.isNotBlank()) {
                        delay(1200)
                        a11y.captureLiveExternalSnapshotNow()
                        a11y.performSafeNodeClick("Message")
                        delay(650)
                        a11y.performTextInputOnScreen(
                            textToType = messageBody,
                            fieldHint = "Message",
                            submitAfterTyping = false,
                            clickSendButtonAfter = true
                        )
                    }
                }

                val summary = buildString {
                    if (targetApp.isNotBlank()) append("AI Brain opened $targetApp") else append("On current screen")
                    if (contactName.isNotBlank()) append(" → chat with '$contactName'")
                    if (messageBody.isNotBlank()) append(" → typed '$messageBody'")
                }
                memoryStore.logEvent("ACTION_COMPLETED", summary, 6)
                return ActionExecutionOutcome(true, summary, targetApp)
            }

            "OPEN_APP" -> {
                if (targetApp.isNotBlank()) {
                    val opened = launchAppByNameOrPackage(context, targetApp, searchQuery = cleanSearch)
                    if (opened) {
                        val summary = if (cleanSearch.isNotBlank()) {
                            "AI Brain opened $targetApp and searched '$cleanSearch'"
                        } else {
                            "AI Brain opened $targetApp"
                        }
                        memoryStore.logEvent("ACTION_COMPLETED", summary, 5)
                        if (cleanSearch.isNotBlank()) {
                            scope.launch(Dispatchers.Main) {
                                delay(1800)
                                val a11y = SaathiAccessibilityService.instance ?: return@launch
                                a11y.captureLiveExternalSnapshotNow()
                                a11y.clickSearchIconOrBarOnScreen()
                                delay(600)
                                a11y.performTextInputOnScreen(cleanSearch, "Search", submitAfterTyping = true)
                            }
                        }
                        return ActionExecutionOutcome(true, summary, targetApp)
                    }
                    return ActionExecutionOutcome(false, "App '$targetApp' was not found on this device.")
                }
                return ActionExecutionOutcome(false, "")
            }

            "CLICK_ELEMENT" -> {
                if (clickTarget.isNotBlank()) {
                    val clicked = SaathiAccessibilityService.instance?.performSafeNodeClick(clickTarget) ?: false
                    if (clicked) {
                        val summary = "AI Brain tapped '$clickTarget'"
                        memoryStore.logEvent("ACTION_COMPLETED", summary, 4)
                        return ActionExecutionOutcome(true, summary)
                    }
                }
                return ActionExecutionOutcome(false, "")
            }

            else -> {
                return ActionExecutionOutcome(false, "")
            }
        }
    }

    private fun launchWhatsAppDirectMessage(context: Context, phone: String, message: String): Boolean {
        val encodedMsg = Uri.encode(message)
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$phone&text=$encodedMsg")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchAppByNameOrPackage(context: Context, appNameOrPkg: String, searchQuery: String = ""): Boolean {
        val clean = appNameOrPkg.trim().lowercase()
        val pm = context.packageManager

        if (clean == "settings" || clean == "सेटिंग्स") {
            return runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }

        if (clean.contains("play store") || clean.contains("playstore") || clean == "com.android.vending") {
            return if (searchQuery.isNotBlank()) {
                launchPlayStoreSearch(context, searchQuery)
            } else {
                launchPackageOrFallbackUrl(context, listOf("com.android.vending"), "https://play.google.com/store")
            }
        }

        // System Gallery / Photos selector intent if user asked for Gallery or Photos
        if (clean == "gallery" || clean == "photos" || clean.contains("gallery") || clean.contains("photo")) {
            val candidatePkgs = commonAppPackages["gallery"].orEmpty()
            if (launchPackageOrFallbackUrl(context, candidatePkgs, "")) {
                return true
            }
            val selectorIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(selectorIntent); true }.getOrDefault(false)) {
                return true
            }
            val viewImagesIntent = Intent(Intent.ACTION_VIEW).apply {
                type = "image/*"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(viewImagesIntent); true }.getOrDefault(false)) {
                return true
            }
        }

        val candidatePackages = commonAppPackages.entries.firstOrNull { (key, _) ->
            clean == key || clean.contains(key)
        }?.value

        if (candidatePackages != null) {
            val fallbackUrl = webFallbacks.entries.firstOrNull { (key, _) -> clean.contains(key) }?.value.orEmpty()
            if (launchPackageOrFallbackUrl(context, candidatePackages, fallbackUrl)) {
                return true
            }
        }

        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = runCatching {
            pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        }.getOrDefault(emptyList())

        val matchedInfo = resolveInfos.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            val pkg = info.activityInfo.packageName.lowercase()
            label.contains(clean) || clean.contains(label) || pkg.contains(clean)
        }

        if (matchedInfo != null) {
            val launchIntent = pm.getLaunchIntentForPackage(matchedInfo.activityInfo.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching {
                    context.startActivity(launchIntent)
                    true
                }.getOrDefault(false)
            }
        }

        val webUrl = webFallbacks.entries.firstOrNull { (k, _) -> clean.contains(k) }?.value
        if (webUrl != null) {
            return runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        return false
    }

    private fun launchPackageOrFallbackUrl(
        context: Context,
        packages: List<String>,
        fallbackUrl: String
    ): Boolean {
        val pm = context.packageManager
        for (pkg in packages) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (ok) return true
            }
        }
        if (fallbackUrl.isNotBlank()) {
            return runCatching {
                val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(viewIntent)
                true
            }.getOrDefault(false)
        }
        return false
    }

    fun launchPlayStoreSearch(context: Context, query: String): Boolean {
        val cleanQuery = SaathiBrainClient.purifyQueryFromConversationalFiller(query)
        if (cleanQuery.isBlank()) {
            return launchPackageOrFallbackUrl(context, listOf("com.android.vending"), "https://play.google.com/store")
        }
        val encoded = Uri.encode(cleanQuery)
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded&c=apps")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedMarket = runCatching {
            context.startActivity(marketIntent)
            true
        }.getOrDefault(false)
        if (launchedMarket) return true

        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }

    private fun launchYouTubeSearch(context: Context, query: String): Boolean {
        val cleanQuery = SaathiBrainClient.purifyQueryFromConversationalFiller(query)
        val encoded = Uri.encode(cleanQuery)
        val ytSearchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(ytSearchIntent); true }.getOrDefault(false)) {
            return true
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://m.youtube.com/results?search_query=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(webIntent); true }.getOrDefault(false)
    }

    private fun launchWebSearch(context: Context, query: String): Boolean {
        val cleanQuery = SaathiBrainClient.purifyQueryFromConversationalFiller(query)
        val encoded = Uri.encode(cleanQuery)
        val url = "https://www.google.com/search?q=$encoded"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
