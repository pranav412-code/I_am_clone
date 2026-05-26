package com.example.data

import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AuraRepository(private val dao: AuraDao) {

    // Exposure of Flows
    val favorites: Flow<List<AffirmationFavorite>> = dao.getFavorites()
    val reflections: Flow<List<Reflection>> = dao.getReflections()
    val streakDays: Flow<List<StreakDay>> = dao.getStreakDays()
    val reminders: Flow<List<Reminder>> = dao.getReminders()
    val settingsFlow: Flow<List<Setting>> = dao.getAllSettings()

    suspend fun getSetting(key: String): String? {
        return dao.getSettingValue(key)
    }

    suspend fun saveSetting(key: String, value: String) {
        dao.saveSetting(Setting(key, value))
    }

    suspend fun addFavorite(favorite: AffirmationFavorite) {
        dao.insertFavorite(favorite)
    }

    suspend fun removeFavoriteByText(text: String) {
        dao.deleteFavoriteByText(text)
    }

    suspend fun removeFavoriteById(id: Int) {
        dao.deleteFavoriteById(id)
    }

    suspend fun updateFavoriteCollection(id: Int, collection: String) {
        dao.updateFavoriteCollection(id, collection)
    }

    suspend fun addReflection(text: String, category: String, note: String, collection: String? = null) {
        dao.insertReflection(Reflection(text = text, category = category, note = note, collectionName = collection))
    }

    suspend fun deleteReflection(id: Int) {
        dao.deleteReflectionById(id)
    }

    suspend fun addStreakDay(dateStr: String, text: String?, category: String?) {
        dao.insertStreakDay(StreakDay(dateStr, text, category))
    }

    suspend fun hasStreakForToday(dateStr: String): Boolean {
        return dao.getStreakDay(dateStr) != null
    }

    // Wipes all user state. Caller must cancel scheduled alarms separately.
    suspend fun resetAll() {
        dao.clearReminders()
        dao.clearStreakDays()
        dao.clearReflections()
        dao.clearFavorites()
        dao.clearSettings()
    }

    suspend fun addReminder(hour: Int, minute: Int, category: String): Long {
        return dao.insertReminder(Reminder(hour = hour, minute = minute, category = category))
    }

    suspend fun getReminderById(id: Int): Reminder? = dao.getReminderById(id)

    suspend fun deleteReminder(id: Int) {
        dao.deleteReminderById(id)
    }

    suspend fun toggleReminder(id: Int, enabled: Boolean) {
        dao.updateReminderStatus(id, enabled)
    }

    suspend fun updateReminder(id: Int, hour: Int, minute: Int, category: String) {
        dao.updateReminderFields(id, hour, minute, category)
    }

    private fun formatDateStr(offsetDays: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offsetDays)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(cal.time)
    }

    suspend fun checkAndSeedData() {
        val alreadySeeded = dao.getSettingValue("seeded_data")
        if (alreadySeeded == "true") return

        // 1. Seed initial settings
        dao.saveSetting(Setting("onboarded", "false"))
        dao.saveSetting(Setting("user_name", "Aura Soul"))
        dao.saveSetting(Setting("theme", "Dusk"))
        dao.saveSetting(Setting("selected_categories", "Confidence,Gratitude,Calm"))
        dao.saveSetting(Setting("active_categories", "Confidence,Gratitude,Calm"))
        dao.saveSetting(Setting("haptics_enabled", "true"))

        // 2. Seed sample Reminders
        dao.insertReminder(Reminder(hour = 8, minute = 0, enabled = true, category = "Any"))
        dao.insertReminder(Reminder(hour = 21, minute = 30, enabled = true, category = "Calm"))

        // 3. Seed sample 5-day streak (today and 4 past days)
        val sampleQuotes = listOf(
            "My mind is as quiet and clear as a mountain lake." to "Calm",
            "I trust my intuition and let my authentic self shine." to "Confidence",
            "I am grateful for this fresh breath and this new day." to "Gratitude",
            "My body is a temple of vitality, vigor, and deep health." to "Health",
            "I cultivate a gentle and loving relationship with myself." to "Love"
        )
        for (i in 0..4) {
            val dateStr = formatDateStr(i)
            val quote = sampleQuotes[i % sampleQuotes.size]
            dao.insertStreakDay(StreakDay(dateStr = dateStr, text = quote.first, category = quote.second))
        }

        // 4. Seed default Favorites
        dao.insertFavorite(
            AffirmationFavorite(
                text = "My mind is as quiet and clear as a mountain lake.",
                category = "Calm",
                collectionName = "Morning Boost",
                timestamp = System.currentTimeMillis() - 86400000 * 2
            )
        )
        dao.insertFavorite(
            AffirmationFavorite(
                text = "I trust my intuition and let my authentic self shine.",
                category = "Confidence",
                collectionName = "All Favorites",
                timestamp = System.currentTimeMillis() - 86400000
            )
        )

        // 5. Seed some past journal reflections
        dao.insertReflection(
            Reflection(
                text = "I release all expectations and accept this moment as it is.",
                category = "Calm",
                note = "Had a tense morning but sat down to read this and felt an immediate weight lift off my chest. Breathing slowly helped.",
                collectionName = "Morning Boost",
                timestamp = System.currentTimeMillis() - 86400000 * 3
            )
        )
        dao.insertReflection(
            Reflection(
                text = "My potential is limitless, and I stand tall in my truth.",
                category = "Confidence",
                note = "Read this right before my big presentation. Feeling incredibly proud of my preparation, regardless of the feedback.",
                collectionName = "Before Interviews",
                timestamp = System.currentTimeMillis() - 86400000
            )
        )

        dao.saveSetting(Setting("seeded_data", "true"))
    }
}
