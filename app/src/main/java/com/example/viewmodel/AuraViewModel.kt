package com.example.viewmodel

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.notification.AffirmationNotifier
import com.example.notification.NotificationScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

class AuraViewModel(
    private val repository: AuraRepository,
    private val context: Context,
    private val scheduler: NotificationScheduler
) : ViewModel(), TextToSpeech.OnInitListener {

    private val notifier = AffirmationNotifier(context.applicationContext)


    // TTS engine
    private var tts: TextToSpeech? = null
    val ttsReady = MutableStateFlow(false)
    val isSpeaking = MutableStateFlow(false)

    // Voice selection
    data class VoiceOption(val id: String, val label: String, val gender: String)
    val availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val selectedVoiceId = MutableStateFlow<String?>(null)

    // UI States observed by Compose
    val favoritesState = repository.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val reflectionsState = repository.reflections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val streakDaysState = repository.streakDays.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val remindersState = repository.reminders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settingsState = repository.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Direct configuration states
    val userName = MutableStateFlow("Aura Soul")
    val currentTheme = MutableStateFlow("Dusk") // "Dusk" or "Dawn"
    val isOnboarded = MutableStateFlow(true) // will be updated from DB
    val activeCategories = MutableStateFlow(listOf("Confidence", "Gratitude", "Calm"))
    val hapticsEnabled = MutableStateFlow(true)

    // Current screen route
    val currentRoute = MutableStateFlow("home") // "onboarding", "home", "explore", "favorites", "streak", "settings"

    // Affirmation Feed Deck
    val currentDeck = MutableStateFlow<List<Affirmation>>(emptyList())
    val deckIndex = MutableStateFlow(0)

    // Pending pin from notification tap; consumed by generatePersonalizedDeck on first emission
    private val pendingPin = MutableStateFlow<Pair<String, String>?>(null)

    // One-shot UI events (snackbar text)
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    // Test Notification Overlay State
    val testNotification = MutableStateFlow<TestNotificationData?>(null)

    data class TestNotificationData(
        val title: String,
        val body: String,
        val category: String,
        val showTime: String
    )

    init {
        // Initialize TTS safely with application context
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e("AuraViewModel", "Failed to construct TextToSpeech engine: ${e.message}", e)
            ttsReady.value = false
        }

        viewModelScope.launch {
            // Seed check
            repository.checkAndSeedData()

            // Reconcile reminders with WorkManager on every cold start
            reconcileReminders()

            // Observe settings and load them into memory
            repository.settingsFlow.collect { settings ->
                val onboardedVal = settings.find { it.key == "onboarded" }?.value ?: "false"
                isOnboarded.value = onboardedVal == "true"

                val themeVal = settings.find { it.key == "theme" }?.value ?: "Dusk"
                currentTheme.value = themeVal

                val nameVal = settings.find { it.key == "user_name" }?.value ?: "Aura Soul"
                userName.value = nameVal

                val hapticsVal = settings.find { it.key == "haptics_enabled" }?.value ?: "true"
                hapticsEnabled.value = hapticsVal == "true"

                val catVal = settings.find { it.key == "active_categories" }?.value ?: "Confidence,Gratitude,Calm"
                activeCategories.value = catVal.split(",").filter { it.isNotBlank() }.distinct()

                val voiceVal = settings.find { it.key == "tts_voice_id" }?.value
                if (!voiceVal.isNullOrBlank() && voiceVal != selectedVoiceId.value) {
                    selectedVoiceId.value = voiceVal
                    applyVoice(voiceVal)
                }

                // Once settings are loaded, generate the personalized deck!
                generatePersonalizedDeck()

                // If not onboarded, route to onboarding!
                if (!isOnboarded.value && (currentRoute.value == "home" || currentRoute.value == "onboarding")) {
                    currentRoute.value = "onboarding"
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            try {
                tts?.language = Locale.US
                loadVoices()
                tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        isSpeaking.value = false
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        isSpeaking.value = false
                    }
                })
                ttsReady.value = true
            } catch (e: Exception) {
                Log.e("AuraViewModel", "Failed to set UtteranceProgressListener: ${e.message}", e)
                ttsReady.value = true
            }
        } else {
            Log.e("AuraViewModel", "TTS Initialization failed")
        }
    }

    private fun loadVoices() {
        try {
            val all = tts?.voices ?: return
            // Filter to English voices to keep list tight
            val englishVoices = all.filter { v ->
                v.locale?.language?.startsWith("en") == true &&
                !v.isNetworkConnectionRequired &&
                v.features?.contains("notInstalled") != true
            }
            val options = englishVoices.map { v ->
                val lower = v.name.lowercase()
                val gender = when {
                    lower.contains("female") || lower.contains("-f-") || lower.contains("woman") -> "female"
                    lower.contains("male") || lower.contains("-m-") || lower.contains("man") -> "male"
                    // Google TTS naming convention heuristic: -x-iol/iom/iog suffix pattern
                    Regex("-x-[a-z]{3}\\b").find(lower)?.let { match ->
                        val code = match.value.takeLast(3)
                        when (code) {
                            "iom", "iog", "iod" -> "male"
                            "iol", "iof", "ioc" -> "female"
                            else -> null
                        }
                    } != null -> {
                        val match = Regex("-x-([a-z]{3})\\b").find(lower)!!.groupValues[1]
                        if (match in listOf("iom", "iog", "iod")) "male" else "female"
                    }
                    else -> "neutral"
                }
                val label = when (gender) {
                    "female" -> "Female"
                    "male" -> "Male"
                    else -> v.name.take(20)
                }
                VoiceOption(id = v.name, label = label, gender = gender)
            }
            // Dedupe: at most 1 female + 1 male + a few neutrals
            val firstFemale = options.firstOrNull { it.gender == "female" }
            val firstMale = options.firstOrNull { it.gender == "male" }
            val deduped = listOfNotNull(firstFemale, firstMale) + options.filter { it.gender == "neutral" }.take(2)
            availableVoices.value = deduped

            // Apply persisted selection
            val savedId = selectedVoiceId.value
            if (savedId != null) {
                applyVoice(savedId)
            }
        } catch (e: Exception) {
            Log.e("AuraViewModel", "loadVoices failed: ${e.message}", e)
        }
    }

    private fun applyVoice(voiceId: String) {
        try {
            val voice = tts?.voices?.firstOrNull { it.name == voiceId } ?: return
            tts?.voice = voice
        } catch (e: Exception) {
            Log.e("AuraViewModel", "applyVoice failed: ${e.message}", e)
        }
    }

    fun setVoice(voiceId: String) {
        viewModelScope.launch {
            repository.saveSetting("tts_voice_id", voiceId)
            selectedVoiceId.value = voiceId
            applyVoice(voiceId)
        }
    }

    fun speakAffirmation(text: String) {
        if (!ttsReady.value) {
            Toast.makeText(context, "Voice synthesis not ready", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val formattedText = text.replace("[Name]", userName.value)
            if (isSpeaking.value) {
                try {
                    tts?.stop()
                } catch (e: Exception) {
                    Log.e("AuraViewModel", "TTS Stop failed: ${e.message}")
                }
                isSpeaking.value = false
            } else {
                val params = android.os.Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "aura_tts")
                }
                isSpeaking.value = true
                val result = tts?.speak(formattedText, TextToSpeech.QUEUE_FLUSH, params, "aura_tts")
                if (result == TextToSpeech.ERROR) {
                    Log.e("AuraViewModel", "TTS speak returned ERROR")
                    isSpeaking.value = false
                    return
                }
            }
        } catch (e: Exception) {
            Log.e("AuraViewModel", "TTS execution failed: ${e.message}")
            isSpeaking.value = false
        }
    }

    fun generatePersonalizedDeck() {
        val active = activeCategories.value
        val allAffirmations = AffirmationLibrary.affirmations

        // Exclude the most recent streak check-in to prevent consecutive-day repeats
        val lastCheckedAffirmationText = streakDaysState.value.firstOrNull()?.text

        val activePool = allAffirmations.filter { 
            it.category in active && it.text != lastCheckedAffirmationText 
        }.shuffled()

        val explorationPool = allAffirmations.filter { 
            it.category !in active && it.text != lastCheckedAffirmationText 
        }.shuffled()

        val personalDeck = mutableListOf<Affirmation>()
        val addedTexts = mutableSetOf<String>()
        lastCheckedAffirmationText?.let { addedTexts.add(it) }

        var activeIdx = 0
        var exploreIdx = 0

        // Interleave ~70% active and ~30% explore with strict uniqueness check
        val targetSize = 30
        var attempts = 0
        while (personalDeck.size < targetSize && attempts < 100) {
            attempts++
            if (activeIdx >= activePool.size && exploreIdx >= explorationPool.size) break

            val pickActive = Random.nextFloat() < 0.70f
            if (pickActive && activeIdx < activePool.size) {
                val candidate = activePool[activeIdx]
                activeIdx++
                if (!addedTexts.contains(candidate.text)) {
                    personalDeck.add(candidate)
                    addedTexts.add(candidate.text)
                }
            } else if (exploreIdx < explorationPool.size) {
                val candidate = explorationPool[exploreIdx]
                exploreIdx++
                if (!addedTexts.contains(candidate.text)) {
                    personalDeck.add(candidate)
                    addedTexts.add(candidate.text)
                }
            } else if (activeIdx < activePool.size) {
                val candidate = activePool[activeIdx]
                activeIdx++
                if (!addedTexts.contains(candidate.text)) {
                    personalDeck.add(candidate)
                    addedTexts.add(candidate.text)
                }
            }
        }

        // Pin the "Affirmation of the Day" at index 0 from user's top category, avoiding last checked-in text
        if (personalDeck.isNotEmpty()) {
            val topCategory = active.firstOrNull() ?: "Confidence"
            val dailyOption = allAffirmations.filter { 
                it.category == topCategory && it.text != lastCheckedAffirmationText 
            }.shuffled().firstOrNull()
            if (dailyOption != null) {
                personalDeck.remove(dailyOption)
                personalDeck.add(0, dailyOption)
            }
        }

        currentDeck.value = personalDeck
        deckIndex.value = 0
        applyPendingPin()
    }

    fun appendToDeck() {
        val current = currentDeck.value
        if (current.isEmpty()) {
            generatePersonalizedDeck()
            return
        }
        val existingTexts = current.map { it.text }.toSet()
        val active = activeCategories.value
        val pool = AffirmationLibrary.affirmations
            .filter { it.text !in existingTexts }
            .shuffled()

        val activePool = pool.filter { it.category in active }
        val explorePool = pool.filter { it.category !in active }

        val toAppend = mutableListOf<Affirmation>()
        val targetAdd = 15
        var aIdx = 0
        var eIdx = 0
        while (toAppend.size < targetAdd) {
            if (aIdx >= activePool.size && eIdx >= explorePool.size) break
            val pickActive = Random.nextFloat() < 0.70f
            when {
                pickActive && aIdx < activePool.size -> toAppend.add(activePool[aIdx++])
                eIdx < explorePool.size -> toAppend.add(explorePool[eIdx++])
                aIdx < activePool.size -> toAppend.add(activePool[aIdx++])
            }
        }

        if (toAppend.isEmpty()) {
            // Library exhausted — full regen but preserve user's position
            val savedIdx = deckIndex.value
            generatePersonalizedDeck()
            deckIndex.value = savedIdx.coerceAtMost((currentDeck.value.size - 1).coerceAtLeast(0))
            return
        }

        currentDeck.value = current + toAppend
        // deckIndex untouched — user stays on current card
    }

    private fun applyPendingPin() {
        val pin = pendingPin.value ?: return
        val deck = currentDeck.value.toMutableList()
        if (deck.isEmpty()) return  // generatePersonalizedDeck will retry once seeded
        val idx = deck.indexOfFirst { it.text == pin.first }
        val pinned = if (idx >= 0) {
            deck.removeAt(idx)
        } else {
            val match = AffirmationLibrary.affirmations.firstOrNull { it.text == pin.first }
            val grad = AffirmationLibrary.categoryGradients[pin.second] ?: ("#654EA3" to "#EAAFC8")
            match ?: Affirmation(
                id = "pinned_${System.currentTimeMillis()}",
                text = pin.first,
                category = pin.second,
                gradientStart = grad.first,
                gradientEnd = grad.second
            )
        }
        deck.add(0, pinned)
        currentDeck.value = deck
        deckIndex.value = 0
        pendingPin.value = null
    }

    // Toggle heart favorite
    fun toggleFavorite(affirmation: Affirmation) {
        viewModelScope.launch {
            val isFav = favoritesState.value.any { it.text == affirmation.text }
            if (isFav) {
                repository.removeFavoriteByText(affirmation.text)
            } else {
                repository.addFavorite(
                    AffirmationFavorite(
                        text = affirmation.text,
                        category = affirmation.category
                    )
                )
            }
            triggerStreakAction()
        }
    }

    // Direct removal of favorited text across collections
    fun removeFavoriteByText(text: String) {
        viewModelScope.launch {
            repository.removeFavoriteByText(text)
        }
    }

    // Double tap favorite
    fun doubleTapFavorite(affirmation: Affirmation) {
        viewModelScope.launch {
            val isFav = favoritesState.value.any { it.text == affirmation.text }
            if (!isFav) {
                repository.addFavorite(
                    AffirmationFavorite(
                        text = affirmation.text,
                        category = affirmation.category
                    )
                )
                triggerStreakAction()
            }
        }
    }

    fun addFavoriteWithCollection(text: String, category: String, collection: String) {
        viewModelScope.launch {
            repository.addFavorite(
                AffirmationFavorite(
                    text = text,
                    category = category,
                    collectionName = collection
                )
            )
            triggerStreakAction()
        }
    }

    // Record streak action on opening, favorites or reflections.
    // First-of-day semantics: skips if today already logged → "Recently Saved" preserves curated daily card.
    fun triggerStreakAction() {
        viewModelScope.launch {
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            if (repository.hasStreakForToday(todayStr)) return@launch
            val currentQuote = currentDeck.value.getOrNull(deckIndex.value)
            repository.addStreakDay(
                dateStr = todayStr,
                text = currentQuote?.text ?: "Mindful breathing",
                category = currentQuote?.category ?: "Calm"
            )
            _events.tryEmit("Saved to today's streak ✓")
        }
    }

    fun completeOnboarding(name: String, categories: List<String>, hour: Int, minute: Int) {
        // Name required — silently refuse if blank (UI should gate, defense-in-depth here)
        if (name.trim().isEmpty()) return
        viewModelScope.launch {
            repository.saveSetting("user_name", name.trim())
            repository.saveSetting("onboarded", "true")
            repository.saveSetting("active_categories", categories.joinToString(","))
            repository.saveSetting("selected_categories", categories.joinToString(","))

            // Add reminder + schedule
            val cat = categories.firstOrNull() ?: "Any"
            val newId = repository.addReminder(hour = hour, minute = minute, category = cat).toInt()
            scheduler.schedule(newId, hour, minute, cat)

            // Mark streak day for onboarding completion
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            repository.addStreakDay(todayStr, "Began cosmic path with Aura", "Calm")

            isOnboarded.value = true
            userName.value = name.ifBlank { "Aura Soul" }
            activeCategories.value = categories
            currentRoute.value = "home"
        }
    }

    fun updateTheme(themeName: String) {
        viewModelScope.launch {
            repository.saveSetting("theme", themeName)
            currentTheme.value = themeName
        }
    }

    fun updateUserName(name: String) {
        viewModelScope.launch {
            repository.saveSetting("user_name", name)
            userName.value = name
        }
    }

    fun updateActiveCategories(categories: List<String>) {
        viewModelScope.launch {
            val catStr = categories.joinToString(",")
            repository.saveSetting("active_categories", catStr)
            activeCategories.value = categories
            generatePersonalizedDeck()
        }
    }

    fun toggleHaptics(enabled: Boolean) {
        viewModelScope.launch {
            repository.saveSetting("haptics_enabled", enabled.toString())
            hapticsEnabled.value = enabled
        }
    }

    fun addReminderFromView(hour: Int, minute: Int, category: String) {
        viewModelScope.launch {
            val newId = repository.addReminder(hour, minute, category).toInt()
            scheduler.schedule(newId, hour, minute, category)
        }
    }

    fun deleteReminderFromView(id: Int) {
        viewModelScope.launch {
            scheduler.cancel(id)
            repository.deleteReminder(id)
        }
    }

    fun editReminderFromView(id: Int, hour: Int, minute: Int, category: String) {
        viewModelScope.launch {
            // Cancel old alarm first (uses any cached PI under reminderId)
            scheduler.cancel(id)
            // Persist new fields
            repository.updateReminder(id, hour, minute, category)
            // Reschedule only if reminder is still enabled
            val r = repository.getReminderById(id) ?: return@launch
            if (r.enabled) {
                scheduler.schedule(id, hour, minute, category)
            }
        }
    }

    fun toggleReminderFromView(id: Int, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleReminder(id, enabled)
            val r = repository.getReminderById(id) ?: return@launch
            if (enabled) {
                scheduler.schedule(r.id, r.hour, r.minute, r.category)
            } else {
                scheduler.cancel(r.id)
            }
        }
    }

    private suspend fun reconcileReminders() {
        val reminders = repository.reminders.first()
        for (r in reminders) {
            if (r.enabled) {
                scheduler.schedule(r.id, r.hour, r.minute, r.category)
            } else {
                scheduler.cancel(r.id)
            }
        }
    }

    // Pin a specific affirmation to deck[0] so HomeScreen shows it.
    // Survives cold-start race — pendingPin replayed inside generatePersonalizedDeck.
    fun pinAffirmation(text: String, category: String) {
        if (text.isBlank()) return
        pendingPin.value = text to category
        applyPendingPin()
        currentRoute.value = "home"
    }

    fun resetProfile() {
        viewModelScope.launch {
            // Cancel every scheduled alarm before wiping rows
            val reminders = repository.reminders.first()
            reminders.forEach { scheduler.cancel(it.id) }

            // Wipe DB
            repository.resetAll()

            // Reset in-memory state to defaults so UI matches fresh install
            isOnboarded.value = false
            userName.value = "Aura Soul"
            currentTheme.value = "Dusk"
            activeCategories.value = listOf("Confidence", "Gratitude", "Calm")
            hapticsEnabled.value = true
            currentDeck.value = emptyList()
            deckIndex.value = 0
            pendingPin.value = null
            testNotification.value = null
            currentRoute.value = "onboarding"

            // Re-seed defaults so checkAndSeedData re-runs cleanly on next init logic
            repository.checkAndSeedData()
        }
    }

    fun fireRealTestNotification() {
        viewModelScope.launch {
            if (!hasNotifPermission()) {
                _events.tryEmit("Notifications blocked — enable in Settings")
                return@launch
            }
            val name = userName.value
            val cat = activeCategories.value.firstOrNull() ?: "Any"
            val pick = notifier.pickAffirmation(cat, name)
            notifier.show(reminderId = TEST_NOTIF_ID, affirmation = pick, userName = name)
            _events.tryEmit("Test notification sent")
        }
    }

    private fun hasNotifPermission(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    companion object {
        // Reserved notification ID for "Send test" — never collides with real reminder rowIds
        const val TEST_NOTIF_ID = Int.MAX_VALUE
    }

    fun addReflectionFromView(text: String, category: String, note: String, collection: String?) {
        viewModelScope.launch {
            repository.addReflection(text, category, note, collection ?: "All Favorites")
            triggerStreakAction()
        }
    }

    fun removeReflectionFromView(id: Int) {
        viewModelScope.launch {
            repository.deleteReflection(id)
        }
    }

    fun changeFavoriteCollection(favId: Int, collName: String) {
        viewModelScope.launch {
            repository.updateFavoriteCollection(favId, collName)
        }
    }

    // Slide down in-app simulated notification banner
    fun triggerSimulatedNotification(customQuote: String? = null, customCategory: String? = null) {
        val userNameStr = userName.value
        val greetings = listOf(
            "Good morning, $userNameStr! 🌅 Here's your Aura boost:",
            "Take a deep breath, $userNameStr. ✨ Your mind is clear:",
            "Greetings, $userNameStr. Warm guidance for you:",
            "A cosmic nudge, $userNameStr. Tune in to this:"
        )
        val selectedGreet = greetings.random()
        val quote = customQuote ?: currentDeck.value.getOrNull(deckIndex.value)?.text ?: "I am aligned with peace and abundance."
        val cat = customCategory ?: currentDeck.value.getOrNull(deckIndex.value)?.category ?: "Calm"

        val sdf = SimpleDateFormat("h:mm a", Locale.US)
        val showTimeStr = sdf.format(Date())

        testNotification.value = TestNotificationData(
            title = selectedGreet,
            body = quote.replace("[Name]", userNameStr),
            category = cat,
            showTime = showTimeStr
        )
    }

    fun dismissSimulatedNotification() {
        testNotification.value = null
    }

    // Core cleanup
    override fun onCleared() {
        tts?.stop()
        tts?.shutdown()
        super.onCleared()
    }
}

class AuraViewModelFactory(
    private val repository: AuraRepository,
    private val context: Context,
    private val scheduler: NotificationScheduler
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuraViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AuraViewModel(repository, context, scheduler) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
