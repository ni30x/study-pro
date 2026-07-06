package com.example.data

import android.content.Context
import org.json.JSONObject

data class AppConfig(
    val showNavHome: Boolean = true,
    val showNavSyllabus: Boolean = true,
    val showNavPresets: Boolean = true,
    val showNavProfile: Boolean = true,
    val showRevisionSection: Boolean = true,
    val showRevisionButtons: Boolean = true,
    val showSyllabusMasteryCard: Boolean = true,
    val showTopicsAnalyticsCard: Boolean = true,
    val showAddSubjectButton: Boolean = true,
    val showAddChapterButton: Boolean = true,
    val showAddTopicButton: Boolean = true,
    val showImportSyllabusButton: Boolean = true,
    val showDeleteSubjectButton: Boolean = true,
    val showDeleteChapterButton: Boolean = true,
    val showDeleteTopicButton: Boolean = true,
    val showTopicDoneCheckbox: Boolean = true,
    val showTopicStatusToggle: Boolean = true,
    val showAllTasksButton: Boolean = true,
    val showCustomBackground: Boolean = true
)

object AppConfigLoader {
    private var cachedConfig: AppConfig = AppConfig()
    private var lastRawJson: String = ""

    /**
     * Loads, parses, and returns the AppConfig from "app_config.json" in the assets folder.
     * Retains cached fallback defaults if any exception or parsing failure occurs.
     */
    fun loadConfig(context: Context): AppConfig {
        try {
            val rawJson = context.assets.open("app_config.json").use { inputStream ->
                val size = inputStream.available()
                val buffer = ByteArray(size)
                inputStream.read(buffer)
                String(buffer, Charsets.UTF_8)
            }

            if (rawJson == lastRawJson) {
                return cachedConfig
            }
            lastRawJson = rawJson

            val json = JSONObject(rawJson)
            val config = AppConfig(
                showNavHome = json.optBoolean("showNavHome", true),
                showNavSyllabus = json.optBoolean("showNavSyllabus", true),
                showNavPresets = json.optBoolean("showNavPresets", true),
                showNavProfile = json.optBoolean("showNavProfile", true),
                showRevisionSection = json.optBoolean("showRevisionSection", true),
                showRevisionButtons = json.optBoolean("showRevisionButtons", true),
                showSyllabusMasteryCard = json.optBoolean("showSyllabusMasteryCard", true),
                showTopicsAnalyticsCard = json.optBoolean("showTopicsAnalyticsCard", true),
                showAddSubjectButton = json.optBoolean("showAddSubjectButton", true),
                showAddChapterButton = json.optBoolean("showAddChapterButton", true),
                showAddTopicButton = json.optBoolean("showAddTopicButton", true),
                showImportSyllabusButton = json.optBoolean("showImportSyllabusButton", true),
                showDeleteSubjectButton = json.optBoolean("showDeleteSubjectButton", true),
                showDeleteChapterButton = json.optBoolean("showDeleteChapterButton", true),
                showDeleteTopicButton = json.optBoolean("showDeleteTopicButton", true),
                showTopicDoneCheckbox = json.optBoolean("showTopicDoneCheckbox", true),
                showTopicStatusToggle = json.optBoolean("showTopicStatusToggle", true),
                showAllTasksButton = json.optBoolean("showAllTasksButton", true),
                showCustomBackground = json.optBoolean("showCustomBackground", true)
            )
            cachedConfig = config
            return config
        } catch (e: Exception) {
            e.printStackTrace()
            // Return cached or default configuration
            return cachedConfig
        }
    }
}
