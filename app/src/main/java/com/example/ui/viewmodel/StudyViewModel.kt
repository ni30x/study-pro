package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class BackgroundConfig(
    val topColorHex: String = "3B1ED4",
    val bottomColorHex: String = "6F006B",
    val intensity: Float = 0.9f,
    val rotationSpeed: Float = 0.15f,
    val interactive: Boolean = true,
    val glowAmount: Float = 0.006f,
    val pillarWidth: Float = 4.2f,
    val pillarHeight: Float = 0.35f,
    val noiseIntensity: Float = 0.2f,
    val mixBlendMode: String = "srcOver",
    val pillarRotation: Float = 20f,
    val quality: String = "medium",
    val useSequence: Boolean = false,
    val sequenceFolder: String = "lightray_sequence",
    val sequenceFps: Float = 24.0f,
    val sequenceOpacity: Float = 1.0f,
    val refreshTrigger: Long = 0L
)

data class RemoteSyllabusFile(
    val name: String,
    val folder: String, // "Class 11", "Class 12", "JEE"
    val downloadUrl: String
)

class StudyViewModel(private val repository: StudyRepository, private val context: android.content.Context) : ViewModel() {

    companion object {
        fun calculateTopicsProgress(topicList: List<Topic>): Float {
            if (topicList.isEmpty()) return 0f
            var sumContribution = 0f
            for (topic in topicList) {
                if (topic.completed) {
                    val isMastered = topic.status == "MASTERED"
                    val hasRevision = topic.revisionCount >= 1
                    val contribution = when {
                        isMastered && hasRevision -> 1.00f
                        isMastered || hasRevision -> 0.99f
                        else -> 0.98f
                    }
                    sumContribution += contribution
                }
            }
            return sumContribution / topicList.size
        }
    }

    private val prefs = context.getSharedPreferences("bg_config_prefs", android.content.Context.MODE_PRIVATE)

    // GLOBAL BACKGROUND CONFIGURATION
    private val _backgroundConfig = MutableStateFlow(
        BackgroundConfig(
            topColorHex = prefs.getString("topColorHex", "3B1ED4") ?: "3B1ED4",
            bottomColorHex = prefs.getString("bottomColorHex", "6F006B") ?: "6F006B",
            intensity = prefs.getFloat("intensity", 0.9f),
            rotationSpeed = prefs.getFloat("rotationSpeed", 0.15f),
            interactive = prefs.getBoolean("interactive", true),
            glowAmount = prefs.getFloat("glowAmount", 0.006f),
            pillarWidth = prefs.getFloat("pillarWidth", 4.2f),
            pillarHeight = prefs.getFloat("pillarHeight", 0.35f),
            noiseIntensity = prefs.getFloat("noiseIntensity", 0.2f),
            mixBlendMode = prefs.getString("mixBlendMode", "srcOver") ?: "srcOver",
            pillarRotation = prefs.getFloat("pillarRotation", 20f),
            quality = prefs.getString("quality", "medium") ?: "medium",
            useSequence = prefs.getBoolean("useSequence", false),
            sequenceFolder = prefs.getString("sequenceFolder", "lightray_sequence") ?: "lightray_sequence",
            sequenceFps = prefs.getFloat("sequenceFps", 24.0f),
            sequenceOpacity = prefs.getFloat("sequenceOpacity", 1.0f),
            refreshTrigger = prefs.getLong("refreshTrigger", 0L)
        )
    )
    val backgroundConfig: StateFlow<BackgroundConfig> = _backgroundConfig.asStateFlow()

    fun applyBackgroundConfig(config: BackgroundConfig) {
        _backgroundConfig.value = config
        prefs.edit().apply {
            putString("topColorHex", config.topColorHex)
            putString("bottomColorHex", config.bottomColorHex)
            putFloat("intensity", config.intensity)
            putFloat("rotationSpeed", config.rotationSpeed)
            putBoolean("interactive", config.interactive)
            putFloat("glowAmount", config.glowAmount)
            putFloat("pillarWidth", config.pillarWidth)
            putFloat("pillarHeight", config.pillarHeight)
            putFloat("noiseIntensity", config.noiseIntensity)
            putString("mixBlendMode", config.mixBlendMode)
            putFloat("pillarRotation", config.pillarRotation)
            putString("quality", config.quality)
            putBoolean("useSequence", config.useSequence)
            putString("sequenceFolder", config.sequenceFolder)
            putFloat("sequenceFps", config.sequenceFps)
            putFloat("sequenceOpacity", config.sequenceOpacity)
            putLong("refreshTrigger", config.refreshTrigger)
            apply()
        }
    }

    // RAW FLOWS FROM REPOSITORY
    val subjects: StateFlow<List<Subject>> = repository.allSubjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chapters: StateFlow<List<Chapter>> = repository.allChapters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val topics: StateFlow<List<Topic>> = repository.allTopics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyDays: StateFlow<List<StudyDay>> = repository.allStudyDays
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // NAVIGATION & INTERACTION STATES
    private val _importProgress = MutableStateFlow<Float?>(null)
    val importProgress: StateFlow<Float?> = _importProgress.asStateFlow()

    private val _importStatus = MutableStateFlow<String>("")
    val importStatus: StateFlow<String> = _importStatus.asStateFlow()

    private val _remoteSyllabusFiles = MutableStateFlow<List<RemoteSyllabusFile>>(emptyList())
    val remoteSyllabusFiles: StateFlow<List<RemoteSyllabusFile>> = _remoteSyllabusFiles.asStateFlow()

    private val _isRefreshingRemoteFiles = MutableStateFlow(false)
    val isRefreshingRemoteFiles: StateFlow<Boolean> = _isRefreshingRemoteFiles.asStateFlow()

    private val _remoteRefreshError = MutableStateFlow<String?>(null)
    val remoteRefreshError: StateFlow<String?> = _remoteRefreshError.asStateFlow()

    private val _selectedSubjectId = MutableStateFlow<Int?>(null)
    val selectedSubjectId: StateFlow<Int?> = _selectedSubjectId.asStateFlow()

    private val _selectedChapterId = MutableStateFlow<Int?>(null)
    val selectedChapterId: StateFlow<Int?> = _selectedChapterId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    enum class CreateWorkflow {
        NONE,
        AWAITING_CHAPTER,
        AWAITING_TOPIC,
        AWAITING_SUBTOPIC
    }

    private val _createWorkflowState = MutableStateFlow(CreateWorkflow.NONE)
    val createWorkflowState: StateFlow<CreateWorkflow> = _createWorkflowState.asStateFlow()

    var workflowChapterName: String = ""
    var workflowChapterId: Int = -1
    var workflowTopicName: String = ""
    var workflowTopicId: Int = -1

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(listOf(
        ChatMessage(
            sender = Sender.AI,
            text = "Welcome to Aegis Offline Assistant! ⚡\n\nI can help you search, tick off, or add tasks to your Backlog without any risk of internet failures or external service crashes.\n\nTry typing things like:\n• \"completed Coulomb's Law\"\n• \"Electric field is wrong/incomplete\"\n• \"show backlog\" to view your wrong items"
        )
    ))
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    fun addChatMessage(message: ChatMessage) {
        _chatMessages.value = _chatMessages.value + message
    }

    fun updateChatMessage(id: String, block: (ChatMessage) -> ChatMessage) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == id) block(msg) else msg
        }
    }

    fun setAiLoading(loading: Boolean) {
        _isAiLoading.value = loading
    }

    private data class FeatureMapEntry(val phrases: List<String>, val keys: List<String>, val name: String)

    private fun executeFeatureToggle(
        targetKeys: List<String>,
        featureFriendlyName: String,
        itemQuery: String,
        valueToSet: Boolean
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val currentJsons = _jsonSubjects.value.values.toList()
                if (currentJsons.isEmpty()) {
                    addChatMessage(
                        ChatMessage(
                            sender = Sender.AI,
                            text = "My database configuration seems empty or uninitialized. Please load or create a syllabus book first before configuring button features!"
                        )
                    )
                    setAiLoading(false)
                    return@launch
                }

                // Locate matching items (books/subjects, chapters/lectures, topics/subtopics)
                data class MatchResult(
                    val subject: JsonSubject,
                    val chapter: JsonChapter? = null,
                    val topic: JsonTopic? = null,
                    val matchType: String // "SUBJECT", "CHAPTER", "TOPIC"
                )

                val matches = mutableListOf<MatchResult>()

                if (itemQuery.isNotEmpty()) {
                    val inputText = itemQuery.lowercase().trim()

                    // 1. Precise exact Topic Name check first
                    var foundExactTopic = false
                    val exactTopicMatches = mutableListOf<MatchResult>()
                    for (subj in currentJsons) {
                        for (ch in subj.chapters) {
                            for (top in ch.topics) {
                                if (top.name.trim().lowercase() == inputText) {
                                    exactTopicMatches.add(MatchResult(subj, chapter = ch, topic = top, matchType = "TOPIC"))
                                    foundExactTopic = true
                                }
                            }
                        }
                    }

                    if (foundExactTopic) {
                        matches.addAll(exactTopicMatches)
                    } else {
                        // 2. Precise exact Chapter Name check second
                        var foundExactChapter = false
                        val exactChapterMatches = mutableListOf<MatchResult>()
                        for (subj in currentJsons) {
                            for (ch in subj.chapters) {
                                if (ch.name.trim().lowercase() == inputText) {
                                    exactChapterMatches.add(MatchResult(subj, chapter = ch, matchType = "CHAPTER"))
                                    foundExactChapter = true
                                }
                            }
                        }

                        if (foundExactChapter) {
                            matches.addAll(exactChapterMatches)
                        } else {
                            // 3. Precise exact Subject Name / Code check third
                            var foundExactSubject = false
                            val exactSubjectMatches = mutableListOf<MatchResult>()
                            for (subj in currentJsons) {
                                val subjNameClean = subj.name.trim().lowercase()
                                val subjCodeClean = subj.code.trim().lowercase()
                                if (subjNameClean == inputText || (subjCodeClean.isNotEmpty() && subjCodeClean == inputText)) {
                                    exactSubjectMatches.add(MatchResult(subj, matchType = "SUBJECT"))
                                    foundExactSubject = true
                                }
                            }

                            if (foundExactSubject) {
                                matches.addAll(exactSubjectMatches)
                            } else {
                                // 4. Fallback to broad substring fuzzy mapping
                                for (subj in currentJsons) {
                                    val subjNameClean = subj.name.lowercase()
                                    val subjCodeClean = subj.code.lowercase()

                                    val isSubjectMatched = (
                                        (subjCodeClean.isNotEmpty() && (inputText.contains("\\b$subjCodeClean\\b".toRegex()) || inputText.contains(subjCodeClean) || subjCodeClean.contains(inputText))) ||
                                        inputText.contains(subjNameClean) || 
                                        subjNameClean.contains(inputText)
                                    )
                                    if (isSubjectMatched) {
                                        matches.add(MatchResult(subj, matchType = "SUBJECT"))
                                    }

                                    for (ch in subj.chapters) {
                                        val chNameClean = ch.name.lowercase()
                                        val isChapterMatched = (
                                            chNameClean.contains(inputText) || 
                                            inputText.contains(chNameClean)
                                        )
                                        if (isChapterMatched) {
                                            matches.add(MatchResult(subj, chapter = ch, matchType = "CHAPTER"))
                                        }

                                        for (top in ch.topics) {
                                            val topNameClean = top.name.lowercase()
                                            val coreTopicName = if (topNameClean.contains(":")) topNameClean.substringBefore(":") else topNameClean
                                            val trimmedCore = coreTopicName.trim()

                                            val isTopicMatched = (
                                                (trimmedCore.length >= 3 && (trimmedCore.contains(inputText) || inputText.contains(trimmedCore))) ||
                                                topNameClean.contains(inputText) || 
                                                inputText.contains(topNameClean)
                                            )
                                            if (isTopicMatched) {
                                                matches.add(MatchResult(subj, chapter = ch, topic = top, matchType = "TOPIC"))
                                            }
                                        }
                                    }
                                }

                                // 5. Ultimate overlaps word fallback
                                if (matches.isEmpty()) {
                                    val stopWords = setOf(
                                        "and", "the", "for", "with", "from", "your", "this", "that", "their", "about", 
                                        "on", "at", "to", "by", "is", "a", "an", "concepts", "theory", "basic", "introduction"
                                    )
                                    val inputWords = inputText.replace(Regex("[^a-z0-9\\s]"), " ").split("\\s+".toRegex()).filter { it.length > 3 && !stopWords.contains(it) }
                                    if (inputWords.isNotEmpty()) {
                                        var bestOverlap = 0
                                        val overlaps = mutableListOf<MatchResult>()
                                        for (subj in currentJsons) {
                                            for (ch in subj.chapters) {
                                                for (top in ch.topics) {
                                                    val topWords = top.name.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").split("\\s+".toRegex()).filter { it.length > 3 && !stopWords.contains(it) }
                                                    val overlapCount = inputWords.intersect(topWords.toSet()).size
                                                    if (overlapCount > bestOverlap) {
                                                        bestOverlap = overlapCount
                                                        overlaps.clear()
                                                        overlaps.add(MatchResult(subj, chapter = ch, topic = top, matchType = "TOPIC"))
                                                    } else if (overlapCount == bestOverlap && bestOverlap > 0) {
                                                        overlaps.add(MatchResult(subj, chapter = ch, topic = top, matchType = "TOPIC"))
                                                    }
                                                }
                                            }
                                        }
                                        if (bestOverlap >= 1) {
                                            matches.addAll(overlaps)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val matchesBySubject = matches.groupBy { it.subject.name }

                if (matchesBySubject.isNotEmpty()) {
                    for ((subjName, subjMatches) in matchesBySubject) {
                        var currentSubject = currentJsons.first { it.name == subjName }

                        val topicMatches = subjMatches.filter { it.matchType == "TOPIC" }
                        val chapterMatches = subjMatches.filter { it.matchType == "CHAPTER" }
                        val subjectMatches = subjMatches.filter { it.matchType == "SUBJECT" }

                        if (topicMatches.isNotEmpty()) {
                            val updatedChapters = currentSubject.chapters.map { ch ->
                                val matchingTopNames = topicMatches.filter { it.chapter?.name == ch.name }.map { it.topic?.name }
                                if (matchingTopNames.isNotEmpty()) {
                                    val updatedTopics = ch.topics.map { top ->
                                        if (top.name in matchingTopNames) {
                                            val newFeatures = top.features.toMutableMap()
                                            targetKeys.forEach { key -> newFeatures[key] = valueToSet }
                                            top.copy(features = newFeatures)
                                        } else {
                                            top
                                        }
                                    }
                                    ch.copy(topics = updatedTopics)
                                } else {
                                    ch
                                }
                            }
                            currentSubject = currentSubject.copy(chapters = updatedChapters)
                        } else if (chapterMatches.isNotEmpty()) {
                            val matchingChNames = chapterMatches.map { it.chapter?.name }
                            val updatedChapters = currentSubject.chapters.map { ch ->
                                if (ch.name in matchingChNames) {
                                    val newFeatures = ch.features.toMutableMap()
                                    targetKeys.forEach { key -> newFeatures[key] = valueToSet }
                                    ch.copy(features = newFeatures)
                                } else {
                                    ch
                                }
                            }
                            currentSubject = currentSubject.copy(chapters = updatedChapters)
                        } else {
                            val newFeatures = currentSubject.features.toMutableMap()
                            targetKeys.forEach { key -> newFeatures[key] = valueToSet }
                            currentSubject = currentSubject.copy(features = newFeatures)
                        }

                        val jsonStr = PresetSyllabusLoader.serializeSubjectToJson(currentSubject)
                        PresetSyllabusLoader.saveJsonToInternalStorage(context, currentSubject.name, jsonStr)

                        try {
                            val sanitized = currentSubject.name.replace(Regex("[^a-zA-Z0-9_.-]"), "_").lowercase()
                            val assetsDir1 = java.io.File("/app/src/main/assets/task")
                            if (assetsDir1.exists()) {
                                java.io.File(assetsDir1, "$sanitized.json").writeText(jsonStr, Charsets.UTF_8)
                            }
                            val assetsDir2 = java.io.File("/app/src/main/assets/Tasks")
                            if (assetsDir2.exists()) {
                                java.io.File(assetsDir2, "$sanitized.json").writeText(jsonStr, Charsets.UTF_8)
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    reloadJsonSubjects()

                    val statusStr = if (valueToSet) "ENABLED" else "DISABLED"
                    val prefixSymbol = if (valueToSet) "✓" else "✗"

                    val changedItemsList = matches.map { match ->
                        when (match.matchType) {
                            "TOPIC" -> "Topic '${match.topic?.name?.substringBefore(":")}' inside chapter '${match.chapter?.name}' of the book '${match.subject.name}'"
                            "CHAPTER" -> "Chapter '${match.chapter?.name}' of the book '${match.subject.name}'"
                            else -> "Book '${match.subject.name}'"
                        }
                    }.distinct()

                    val itemsFormatted = changedItemsList.joinToString("\n") { "• $it" }

                    addChatMessage(
                        ChatMessage(
                            sender = Sender.SYSTEM,
                            text = "$prefixSymbol Feature configuration updated for specified hierarchy levels."
                        )
                    )
                    addChatMessage(
                        ChatMessage(
                            sender = Sender.AI,
                            text = "I have successfully modified your dynamic JSON configurations! ⚙️\n\n• **Feature:** $featureFriendlyName\n• **New State:** **$statusStr**\n\n**Modified Syllabus Traversal:**\n$itemsFormatted\n\nThe UI has refreshed reactively. Happy studying! 🚀"
                        )
                    )

                } else {
                    // Global Fallback behavior if no items matched
                    for (jsonSub in currentJsons) {
                        val updatedFeatures = jsonSub.features.toMutableMap()
                        targetKeys.forEach { key ->
                            updatedFeatures[key] = valueToSet
                        }
                        val updatedSubject = jsonSub.copy(features = updatedFeatures)
                        val jsonStr = PresetSyllabusLoader.serializeSubjectToJson(updatedSubject)

                        PresetSyllabusLoader.saveJsonToInternalStorage(context, updatedSubject.name, jsonStr)

                        try {
                            val sanitized = updatedSubject.name.replace(Regex("[^a-zA-Z0-9_.-]"), "_").lowercase()
                            val assetsDir1 = java.io.File("/app/src/main/assets/task")
                            if (assetsDir1.exists()) {
                                java.io.File(assetsDir1, "$sanitized.json").writeText(jsonStr, Charsets.UTF_8)
                            }
                            val assetsDir2 = java.io.File("/app/src/main/assets/Tasks")
                            if (assetsDir2.exists()) {
                                java.io.File(assetsDir2, "$sanitized.json").writeText(jsonStr, Charsets.UTF_8)
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    reloadJsonSubjects()

                    val statusStr = if (valueToSet) "ENABLED" else "DISABLED"
                    val prefixSymbol = if (valueToSet) "✓" else "✗"

                    addChatMessage(
                        ChatMessage(
                            sender = Sender.SYSTEM,
                            text = "$prefixSymbol Global feature config updated: '$featureFriendlyName' is now $statusStr."
                        )
                    )
                    addChatMessage(
                        ChatMessage(
                            sender = Sender.AI,
                            text = "No specific item was recognized, so I have applied the custom dynamic rules globally! ⚙️\n\n• **Feature:** $featureFriendlyName\n• **New State:** **$statusStr**\n\nThe UI buttons and navigation tabs have updated reactively across all loaded syllabus books! 🚀"
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
                addChatMessage(
                    ChatMessage(
                        sender = Sender.AI,
                        text = "I encountered an error while writing config features to disk: ${e.message}",
                        isError = true
                    )
                )
            } finally {
                setAiLoading(false)
            }
        }
    }

    fun tryParseFeatureConfigCommand(input: String): Boolean {
        val cleaned = input.lowercase().trim()

        // Match enable/disable intents using robust token matching to prevent "disable" matching "enable"
        val tokens = cleaned.replace("@", "").split(Regex("\\s+")).filter { it.isNotEmpty() }
        val isDisable = tokens.contains("disable") || 
                        tokens.contains("deactivate") || 
                        tokens.contains("disallow") || 
                        tokens.contains("remove") || 
                        tokens.contains("hide") || 
                        cleaned.contains("turn off") || 
                        cleaned.contains("force off") || 
                        cleaned.contains("turn_off") || 
                        cleaned.endsWith("off")

        val isEnable = !isDisable && (
                        tokens.contains("enable") || 
                        tokens.contains("activate") || 
                        tokens.contains("allow") || 
                        tokens.contains("show") || 
                        tokens.contains("display") || 
                        cleaned.contains("turn on") || 
                        cleaned.contains("force on") || 
                        cleaned.contains("turn_on") || 
                        cleaned.endsWith("on")
                       )

        if (!isEnable && !isDisable) {
            return false
        }

        val valueToSet = isEnable
        val targetKeys = mutableListOf<String>()
        var featureFriendlyName = ""

        when {
            cleaned.contains("delete button") || cleaned.contains("delete allowance") || cleaned.contains("delete subject") || cleaned.contains("delete chapter") || cleaned.contains("delete topic") || cleaned.contains("deleting") || cleaned.contains("showdeletesubjectbutton") || cleaned.contains("showdeletechapterbutton") || cleaned.contains("showdeletetopicbutton") -> {
                targetKeys.addAll(listOf("showDeleteSubjectButton", "showDeleteChapterButton", "showDeleteTopicButton", "deleteAllowance"))
                featureFriendlyName = "Delete Action Buttons"
            }
            cleaned.contains("revision section") || cleaned.contains("revision button") || cleaned.contains("revision count") || cleaned.contains("revisions") || cleaned.contains("revision panels") || cleaned.contains("revision tracking") || cleaned.contains("showrevisionsection") || cleaned.contains("showrevisionbuttons") -> {
                targetKeys.addAll(listOf("showRevisionSection", "showRevisionButtons", "revisionCount"))
                featureFriendlyName = "Revision Tracking Panel and Buttons"
            }
            cleaned.contains("done checkbox") || cleaned.contains("complete checkbox") || cleaned.contains("checkbox") || cleaned.contains("done check") || cleaned.contains("completed checkbox") || cleaned.contains("showtopicdonecheckbox") -> {
                targetKeys.addAll(listOf("showTopicDoneCheckbox"))
                featureFriendlyName = "Topic Completed Checkbox"
            }
            cleaned.contains("backlog toggle") || cleaned.contains("status toggle") || cleaned.contains("backlog button") || cleaned.contains("backlog") || cleaned.contains("difficult") || cleaned.contains("showtopicstatustoggle") -> {
                targetKeys.addAll(listOf("showTopicStatusToggle", "backlog"))
                featureFriendlyName = "Backlog/Wrong Item Toggles"
            }
            cleaned.contains("add subject") || cleaned.contains("add book") || cleaned.contains("create subject") || cleaned.contains("create book") || cleaned.contains("showaddsubjectbutton") -> {
                targetKeys.addAll(listOf("showAddSubjectButton"))
                featureFriendlyName = "Add Book Button"
            }
            cleaned.contains("add chapter") || cleaned.contains("create chapter") || cleaned.contains("showaddchapterbutton") -> {
                targetKeys.addAll(listOf("showAddChapterButton"))
                featureFriendlyName = "Add Chapter Button"
            }
            cleaned.contains("add topic") || cleaned.contains("add task") || cleaned.contains("create topic") || cleaned.contains("create task") || cleaned.contains("showaddtopicbutton") -> {
                targetKeys.addAll(listOf("showAddTopicButton"))
                featureFriendlyName = "Add Topic/Task Button"
            }
            cleaned.contains("import button") || cleaned.contains("import syllabus") || cleaned.contains("showimportsyllabusbutton") -> {
                targetKeys.addAll(listOf("showImportSyllabusButton"))
                featureFriendlyName = "Import Syllabus Button"
            }
            cleaned.contains("home tab") || cleaned.contains("home screen") || cleaned.contains("nav home") || cleaned.contains("shownavhome") -> {
                targetKeys.addAll(listOf("showNavHome"))
                featureFriendlyName = "Home Navigation Tab"
            }
            cleaned.contains("syllabus tab") || cleaned.contains("syllabus screen") || cleaned.contains("nav syllabus") || cleaned.contains("shownavsyllabus") -> {
                targetKeys.addAll(listOf("showNavSyllabus"))
                featureFriendlyName = "Syllabus Navigation Tab"
            }
            cleaned.contains("preset tab") || cleaned.contains("presets") || cleaned.contains("nav presets") || cleaned.contains("shownavpresets") -> {
                targetKeys.addAll(listOf("showNavPresets"))
                featureFriendlyName = "Presets / Templates Navigation Tab"
            }
            cleaned.contains("profile screen") || cleaned.contains("profile tab") || cleaned.contains("nav profile") || cleaned.contains("analytics") || cleaned.contains("shownavprofile") -> {
                targetKeys.addAll(listOf("showNavProfile", "showTopicsAnalyticsCard", "showSyllabusMasteryCard"))
                featureFriendlyName = "Profile and Analytics Tab"
            }
            cleaned.contains("mastery card") || cleaned.contains("mastery") || cleaned.contains("showsyllabusmasterycard") -> {
                targetKeys.addAll(listOf("showSyllabusMasteryCard"))
                featureFriendlyName = "Syllabus Mastery Card"
            }
            cleaned.contains("all tasks") || cleaned.contains("all task button") || cleaned.contains("showalltasksbutton") -> {
                targetKeys.addAll(listOf("showAllTasksButton"))
                featureFriendlyName = "All Tasks Button"
            }
            cleaned.contains("custom background") || cleaned.contains("background") || cleaned.contains("showcustombackground") -> {
                targetKeys.addAll(listOf("showCustomBackground"))
                featureFriendlyName = "Aesthetic Custom Background"
            }
        }

        if (targetKeys.isEmpty()) {
            // Default interactive features
            targetKeys.addAll(listOf("backlog", "showTopicStatusToggle", "deleteAllowance", "showDeleteSubjectButton", "showDeleteChapterButton", "showDeleteTopicButton", "revisionCount", "showRevisionSection", "showRevisionButtons", "showTopicDoneCheckbox"))
            featureFriendlyName = "Interactive Features"
        }

        val itemQuery: String = run {
            var text = cleaned.replace("@", "").trim()
            val actionPhrases = listOf(
                "turn on", "turn off", "turn_on", "turn_off", "force on", "force off",
                "enable", "disable", "show", "hide", "activate", "deactivate", "allow", "disallow", "display", "remove"
            )
            var prevText: String
            do {
                prevText = text
                for (phrase in actionPhrases) {
                    text = text.replace(phrase, "").trim()
                }
            } while (text != prevText)

            val featurePhrases = listOf(
                "delete button", "delete allowance", "delete subject", "delete chapter", "delete topic", "deleting", "delete",
                "revision section", "revision tracker", "revision tracking", "revision button", "revision count", "revisions", "revision panels", "revision",
                "completed checkbox", "done checkbox", "complete checkbox", "checkbox", "done check",
                "backlog toggle", "status toggle", "backlog button", "backlog", "difficult",
                "add subject", "add book", "create subject", "create book",
                "add chapter", "create chapter",
                "add topic", "add task", "create topic", "create task",
                "import button", "import syllabus", "import",
                "home tab", "home screen", "nav home", "home",
                "syllabus tab", "syllabus screen", "nav syllabus", "syllabus",
                "preset tab", "presets", "nav presets", "preset",
                "profile screen", "profile tab", "nav profile", "profile", "analytics",
                "mastery card", "mastery", "all tasks", "all task button",
                "custom background", "background"
            )
            do {
                prevText = text
                for (phrase in featurePhrases) {
                    text = text.replace(phrase, "").trim()
                }
            } while (text != prevText)

            val prepositions = listOf("on", "for", "in", "at", "to", "by", "of", "and", "the", "with", "from", "inside")
            val words = text.split("\\s+".toRegex()).filter { it.isNotEmpty() && !prepositions.contains(it) }
            words.joinToString(" ").trim()
        }

        executeFeatureToggle(targetKeys, featureFriendlyName, itemQuery, valueToSet)
        return true
    }

    fun tryParseToggleCommand(input: String): Boolean {
        val cleaned = input.trim()
        val commandContent = if (cleaned.startsWith("@")) cleaned.removePrefix("@").trim() else cleaned
        val lowerContent = commandContent.lowercase()

        val isBacklogToggle = lowerContent.startsWith("backlog-toggle ") || lowerContent == "backlog-toggle"
        val isMasterToggle = lowerContent.startsWith("master-toggle ") || lowerContent == "master-toggle"
        val isToggle = lowerContent.startsWith("toggle ") || lowerContent == "toggle"

        if (!isBacklogToggle && !isMasterToggle && !isToggle) return false

        val actionName = when {
            isBacklogToggle -> "backlog-toggle"
            isMasterToggle -> "master-toggle"
            else -> "toggle"
        }

        val rawQuery = when {
            isBacklogToggle -> {
                if (commandContent.length > 14) commandContent.substring(14).trim() else ""
            }
            isMasterToggle -> {
                if (commandContent.length > 13) commandContent.substring(13).trim() else ""
            }
            else -> {
                if (commandContent.length > 6) commandContent.substring(6).trim() else ""
            }
        }

        // Check for 'on' or 'off' suffix at the end
        val words = rawQuery.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size < 1 || (actionName == "toggle" && words.size < 2)) {
            val formatExplanation = when (actionName) {
                "backlog-toggle" -> "Use **@$actionName [bookname/subject] [chaptername/class] [topic] on/off** to toggle the visibility and functional scope of the backlog button."
                "master-toggle" -> "Use **@$actionName [bookname/subject] [chaptername/class] [topic] on/off** to toggle the visibility and functional scope of the master/complete checkbox."
                else -> "Use **@toggle [button_name] [bookname/subject] [chaptername/class] [topic] on/off** to toggle any button/feature in the app."
            }
            addChatMessage(ChatMessage(
                sender = Sender.AI,
                text = "💡 **Toggle Command Required Suffix/Format**:\n$formatExplanation\n\n" +
                       "Examples:\n" +
                       "• `@backlog-toggle Physics on`\n" +
                       "• `@master-toggle Physics Thermodynamics off`\n" +
                       "• `@toggle delete button Chemistry on`"
            ))
            setAiLoading(false)
            return true
        }

        val lastWord = words.last().lowercase()
        if (lastWord != "on" && lastWord != "off") {
            addChatMessage(ChatMessage(
                sender = Sender.AI,
                text = "💡 **Toggle Command Required Suffix**:\nThe command `@$actionName` requires **on** or **off** as the final word of the message.\n" +
                       "Examples:\n" +
                       "• `@$actionName Physics on`\n" +
                       "• `@$actionName Physics Thermodynamics off`\n" +
                       "• `@toggle delete button Chemistry on`"
            ))
            setAiLoading(false)
            return true
        }

        val valueToSet = (lastWord == "on")
        val middleStr = words.dropLast(1).joinToString(" ").trim()

        val targetKeys = mutableListOf<String>()
        var featureFriendlyName = ""
        var hierarchyQuery = ""

        if (isBacklogToggle) {
            targetKeys.addAll(listOf("showTopicStatusToggle", "backlog"))
            featureFriendlyName = "Backlog/Wrong Item Toggles"
            hierarchyQuery = middleStr
        } else if (isMasterToggle) {
            targetKeys.addAll(listOf("showTopicDoneCheckbox"))
            featureFriendlyName = "Topic Completed Checkbox"
            hierarchyQuery = middleStr
        } else {
            val lowerMiddle = middleStr.lowercase()
            val featureMaps = listOf(
                FeatureMapEntry(listOf("delete button", "delete allowance", "delete subject", "delete chapter", "delete topic", "deleting", "delete"), listOf("showDeleteSubjectButton", "showDeleteChapterButton", "showDeleteTopicButton", "deleteAllowance"), "Delete Action Buttons"),
                FeatureMapEntry(listOf("revision section", "revision tracker", "revision tracking", "revision button", "revision count", "revisions", "revision panels", "showrevisionsection", "showrevisionbuttons", "revision"), listOf("showRevisionSection", "showRevisionButtons", "revisionCount"), "Revision Tracking Panel and Buttons"),
                FeatureMapEntry(listOf("done checkbox", "complete checkbox", "checkbox", "done check", "completed checkbox", "showtopicdonecheckbox"), listOf("showTopicDoneCheckbox"), "Topic Completed Checkbox"),
                FeatureMapEntry(listOf("backlog toggle", "status toggle", "backlog button", "backlog", "difficult", "showtopicstatustoggle"), listOf("showTopicStatusToggle", "backlog"), "Backlog/Wrong Item Toggles"),
                FeatureMapEntry(listOf("add subject", "add book", "create subject", "create book", "showaddsubjectbutton"), listOf("showAddSubjectButton"), "Add Book Button"),
                FeatureMapEntry(listOf("add chapter", "create chapter", "showaddchapterbutton"), listOf("showAddChapterButton"), "Add Chapter Button"),
                FeatureMapEntry(listOf("add topic", "add task", "create topic", "create task", "showaddtopicbutton"), listOf("showAddTopicButton"), "Add Topic/Task Button"),
                FeatureMapEntry(listOf("import button", "import syllabus", "showimportsyllabusbutton"), listOf("showImportSyllabusButton"), "Import Syllabus Button"),
                FeatureMapEntry(listOf("home tab", "home screen", "nav home", "shownavhome", "home"), listOf("showNavHome"), "Home Navigation Tab"),
                FeatureMapEntry(listOf("syllabus tab", "syllabus screen", "nav syllabus", "shownavsyllabus", "syllabus"), listOf("showNavSyllabus"), "Syllabus Navigation Tab"),
                FeatureMapEntry(listOf("preset tab", "presets", "nav presets", "shownavpresets", "preset"), listOf("showNavPresets"), "Presets / Templates Navigation Tab"),
                FeatureMapEntry(listOf("profile screen", "profile tab", "nav profile", "analytics", "shownavprofile", "profile"), listOf("showNavProfile", "showTopicsAnalyticsCard", "showSyllabusMasteryCard"), "Profile and Analytics Tab"),
                FeatureMapEntry(listOf("all tasks", "all task button", "showalltasksbutton"), listOf("showAllTasksButton"), "All Tasks Button"),
                FeatureMapEntry(listOf("custom background", "background", "showcustombackground"), listOf("showCustomBackground"), "Aesthetic Custom Background")
            )

            var matchedEntry: FeatureMapEntry? = null
            var matchedPhrase: String = ""
            for (entry in featureMaps) {
                for (phrase in entry.phrases) {
                    val phraseWithSpace = "$phrase "
                    if (lowerMiddle.startsWith(phraseWithSpace) || lowerMiddle == phrase) {
                        matchedEntry = entry
                        matchedPhrase = phrase
                        break
                    }
                }
                if (matchedEntry != null) break
            }

            if (matchedEntry != null) {
                targetKeys.addAll(matchedEntry.keys)
                featureFriendlyName = matchedEntry.name
                hierarchyQuery = if (lowerMiddle.startsWith("$matchedPhrase ")) {
                    middleStr.substring(matchedPhrase.length + 1).trim()
                } else {
                    ""
                }
            } else {
                targetKeys.addAll(listOf("backlog", "showTopicStatusToggle", "deleteAllowance", "showDeleteSubjectButton", "showDeleteChapterButton", "showDeleteTopicButton", "revisionCount", "showRevisionSection", "showRevisionButtons", "showTopicDoneCheckbox"))
                featureFriendlyName = "Interactive Features"
                hierarchyQuery = middleStr
            }
        }

        executeFeatureToggle(targetKeys, featureFriendlyName, hierarchyQuery, valueToSet)
        return true
    }

    fun tryParseAddCommand(input: String): Boolean {
        val cleaned = input.trim()
        val commandContent = if (cleaned.startsWith("@")) cleaned.removePrefix("@").trim() else cleaned
        val lowerContent = commandContent.lowercase()

        val isAdd = lowerContent.startsWith("add ") || lowerContent == "add" || 
                    lowerContent.startsWith("create ") || lowerContent == "create"
        if (!isAdd) return false

        val actionName = if (lowerContent.startsWith("create")) "create" else "add"
        val query = commandContent.substring(actionName.length).trim()

        if (query.isEmpty()) {
            addChatMessage(ChatMessage(
                sender = Sender.AI,
                text = "💡 **Command Instructions**:\n" +
                       "Create items hierarchically with: **@$actionName [bookname/subject] [chaptername/class] [topic/in-class covered topic]**\n\n" +
                       "If parts are missing, it handles it accordingly:\n" +
                       "• **Book only**: `@$actionName Physics` - creates a book/subject.\n" +
                       "• **Book and Chapter**: `@$actionName Physics Thermodynamics` - creates the chapter under that book.\n" +
                       "• **Book, Chapter, Topic**: `@$actionName Physics Thermodynamics Entropy` - creates the topic under that chapter (auto-creating parent components if missing)."
            ))
            setAiLoading(false)
            return true
        }

        val lowerQuery = query.lowercase()
        val isLegacyBook = lowerQuery.startsWith("book ") || lowerQuery.startsWith("subject ")
        val isLegacyChapter = lowerQuery.startsWith("chapter ")
        val isLegacyTopic = lowerQuery.startsWith("topic ") || lowerQuery.startsWith("task ")

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val dbSubjects = repository.getAllSubjectsSync()

                if (isLegacyBook) {
                    val prefixPattern = Regex("(?i)^(book|subject)\\s+")
                    val bookName = query.replace(prefixPattern, "").trim()
                    
                    if (bookName.isEmpty()) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Please specify a name for the book! E.g. `@add book Physics`"))
                        return@launch
                    }

                    val code = bookName.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "BOOK" }
                    val description = "Created dynamically via command toolkit"
                    val genId = repository.insertSubject(Subject(name = bookName, code = code, description = description, category = "11th"))
                    exportSubjectToFiles(genId.toInt())
                    reloadJsonSubjects()

                    addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "✓ Created Book '$bookName' ($code)."))
                    addChatMessage(ChatMessage(
                        sender = Sender.AI,
                        text = "Successfully created new study book: **$bookName** ($code)! 📚"
                    ))
                } else if (isLegacyChapter) {
                    val prefixPattern = Regex("(?i)^chapter\\s+")
                    val chapterRest = query.replace(prefixPattern, "").trim()
                    
                    if (chapterRest.isEmpty()) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Please specify a chapter name! E.g. `@add chapter Thermodynamics to Physics`"))
                        return@launch
                    }

                    var chapterName = chapterRest
                    var targetSubjectName = ""
                    
                    val toIndex = chapterRest.lastIndexOf(" to ", ignoreCase = true)
                    if (toIndex != -1) {
                        chapterName = chapterRest.substring(0, toIndex).trim()
                        targetSubjectName = chapterRest.substring(toIndex + 4).trim()
                    }

                    if (dbSubjects.isEmpty()) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "No subjects exist yet! Please create a subject (book) first using `@add book <Name>`."))
                        return@launch
                    }

                    val targetSubject = if (targetSubjectName.isNotEmpty()) {
                        dbSubjects.find { it.name.contains(targetSubjectName, ignoreCase = true) || it.code.contains(targetSubjectName, ignoreCase = true) }
                    } else {
                        dbSubjects.firstOrNull { it.id == _selectedSubjectId.value } ?: dbSubjects.first()
                    }

                    if (targetSubject == null) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find a book matching '$targetSubjectName'. Available books: ${dbSubjects.joinToString { it.name }}"))
                        return@launch
                    }

                    repository.insertChapter(Chapter(subjectId = targetSubject.id, name = chapterName, status = "NOT_STARTED", revisionCount = 0))
                    exportSubjectToFiles(targetSubject.id)
                    reloadJsonSubjects()

                    addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "✓ Created Chapter '$chapterName' under '${targetSubject.name}'."))
                    addChatMessage(ChatMessage(
                        sender = Sender.AI,
                        text = "Successfully added chapter **$chapterName** to book **${targetSubject.name}**! 📑"
                    ))
                } else if (isLegacyTopic) {
                    val prefixPattern = Regex("(?i)^(topic|task)\\s+")
                    val topicRest = query.replace(prefixPattern, "").trim()

                    if (topicRest.isEmpty()) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Please specify a topic name! E.g. `@add topic Entropy to Thermodynamics`"))
                        return@launch
                    }

                    var topicName = topicRest
                    var targetChapterName = ""

                    val toIndex = topicRest.lastIndexOf(" to ", ignoreCase = true)
                    if (toIndex != -1) {
                        topicName = topicRest.substring(0, toIndex).trim()
                        targetChapterName = topicRest.substring(toIndex + 4).trim()
                    }

                    val allChaps = repository.getAllChaptersSync()
                    if (allChaps.isEmpty()) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "No chapters exist yet! Please create a chapter first to hold your topic using `@add chapter <ChapterName>`."))
                        return@launch
                    }

                    val targetChapter = if (targetChapterName.isNotEmpty()) {
                        allChaps.find { it.name.contains(targetChapterName, ignoreCase = true) }
                    } else {
                        allChaps.firstOrNull { it.id == _selectedChapterId.value } ?: allChaps.first()
                    }

                    if (targetChapter == null) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find a chapter matching '$targetChapterName'. Available chapters: ${allChaps.joinToString { it.name }}"))
                        return@launch
                    }

                    repository.insertTopic(Topic(chapterId = targetChapter.id, name = topicName, completed = false, revisionCount = 0, status = "NOT_STARTED"))
                    updateChapterStatusBasedOnTopics(targetChapter.id)
                    exportSubjectToFiles(targetChapter.subjectId)
                    reloadJsonSubjects()

                    addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "✓ Created Topic '$topicName' under '${targetChapter.name}'."))
                    addChatMessage(ChatMessage(
                        sender = Sender.AI,
                        text = "Successfully added topic **$topicName** inside chapter **${targetChapter.name}**! 🎯"
                    ))
                } else {
                    val parts = segmentCommandQuery(query, dbSubjects)
                    if (parts.isEmpty()) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Invalid input query."))
                        return@launch
                    }

                    if (parts.size == 1) {
                        val bookName = parts[0]
                        val existing = dbSubjects.find { it.name.equals(bookName, ignoreCase = true) }
                        if (existing != null) {
                            addChatMessage(ChatMessage(sender = Sender.AI, text = "Book '$bookName' already exists!"))
                            return@launch
                        }
                        val code = bookName.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "BOOK" }
                        val description = "Created dynamically via command toolkit"
                        val genId = repository.insertSubject(Subject(name = bookName, code = code, description = description, category = "11th"))
                        exportSubjectToFiles(genId.toInt())
                        reloadJsonSubjects()

                        addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "✓ Created Book '$bookName' ($code)."))
                        addChatMessage(ChatMessage(
                            sender = Sender.AI,
                            text = "Successfully created new study book: **$bookName** (code: **$code**)! 📚"
                        ))
                    } else if (parts.size == 2) {
                        val bookName = parts[0]
                        val chapterName = parts[1]

                        var targetSubject = dbSubjects.find { it.name.equals(bookName, ignoreCase = true) }
                        if (targetSubject == null) {
                            val code = bookName.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "BOOK" }
                            val description = "Created dynamically via command toolkit"
                            val genId = repository.insertSubject(Subject(name = bookName, code = code, description = description, category = "11th"))
                            targetSubject = repository.getAllSubjectsSync().find { it.id == genId.toInt() }
                        }

                        if (targetSubject == null) {
                            addChatMessage(ChatMessage(sender = Sender.AI, text = "Failed to locate/create book '$bookName'."))
                            return@launch
                        }

                        val dbChapters = repository.getChaptersForSubjectSync(targetSubject.id)
                        val existingChap = dbChapters.find { it.name.equals(chapterName, ignoreCase = true) }
                        if (existingChap != null) {
                            addChatMessage(ChatMessage(sender = Sender.AI, text = "Chapter '$chapterName' already exists under Book '${targetSubject.name}'."))
                            return@launch
                        }

                        repository.insertChapter(Chapter(subjectId = targetSubject.id, name = chapterName, status = "NOT_STARTED", revisionCount = 0))
                        exportSubjectToFiles(targetSubject.id)
                        reloadJsonSubjects()

                        addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "✓ Created Chapter '$chapterName' under '${targetSubject.name}'."))
                        addChatMessage(ChatMessage(
                            sender = Sender.AI,
                            text = "Successfully added chapter **$chapterName** to book **${targetSubject.name}**! 📑"
                        ))
                    } else {
                        val bookName = parts[0]
                        val chapterName = parts[1]
                        val topicName = parts.drop(2).joinToString(".")

                        var targetSubject = dbSubjects.find { it.name.equals(bookName, ignoreCase = true) }
                        if (targetSubject == null) {
                            val code = bookName.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "BOOK" }
                            val description = "Created dynamically via command toolkit"
                            val genId = repository.insertSubject(Subject(name = bookName, code = code, description = description, category = "11th"))
                            targetSubject = repository.getAllSubjectsSync().find { it.id == genId.toInt() }
                        }

                        if (targetSubject == null) {
                            addChatMessage(ChatMessage(sender = Sender.AI, text = "Failed to locate/create book '$bookName'."))
                            return@launch
                        }

                        val dbChapters = repository.getChaptersForSubjectSync(targetSubject.id)
                        var targetChapter = dbChapters.find { it.name.equals(chapterName, ignoreCase = true) }
                        if (targetChapter == null) {
                            val resId = repository.insertChapter(Chapter(subjectId = targetSubject.id, name = chapterName, status = "NOT_STARTED", revisionCount = 0))
                            targetChapter = repository.getChaptersForSubjectSync(targetSubject.id).find { it.id == resId.toInt() }
                        }

                        if (targetChapter == null) {
                            addChatMessage(ChatMessage(sender = Sender.AI, text = "Failed to locate/create chapter '$chapterName' under '${targetSubject.name}'."))
                            return@launch
                        }

                        val dbTopics = repository.getTopicsForChapterSync(targetChapter.id)
                        val existingTopic = dbTopics.find { it.name.equals(topicName, ignoreCase = true) }
                        if (existingTopic != null) {
                            addChatMessage(ChatMessage(sender = Sender.AI, text = "Topic '$topicName' already exists under Chapter '${targetChapter.name}'."))
                            return@launch
                        }

                        repository.insertTopic(Topic(chapterId = targetChapter.id, name = topicName, completed = false, revisionCount = 0, status = "NOT_STARTED"))
                        updateChapterStatusBasedOnTopics(targetChapter.id)
                        exportSubjectToFiles(targetSubject.id)
                        reloadJsonSubjects()

                        addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "✓ Created Topic '$topicName' under '${targetChapter.name}' in '${targetSubject.name}'."))
                        addChatMessage(ChatMessage(
                            sender = Sender.AI,
                            text = "Successfully added topic **$topicName** inside chapter **${targetChapter.name}** under book **${targetSubject.name}**! 🎯"
                        ))
                    }
                }
            } catch (e: Exception) {
                addChatMessage(ChatMessage(sender = Sender.AI, text = "Error executing add command: ${e.message}", isError = true))
            } finally {
                setAiLoading(false)
            }
        }
        return true
    }

    private suspend fun segmentCommandQuery(query: String, allSubjects: List<com.example.data.Subject>): List<String> {
        if (query.contains(".")) {
            return query.split(".").map { it.trim() }.filter { it.isNotEmpty() }
        }

        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val sortedSubjects = allSubjects.sortedByDescending { it.name.length }
        var matchedSubject: com.example.data.Subject? = null
        for (subj in sortedSubjects) {
            val nameWithSpace = subj.name + " "
            if (trimmed.equals(subj.name, ignoreCase = true) || trimmed.startsWith(nameWithSpace, ignoreCase = true)) {
                matchedSubject = subj
                break
            }
        }

        if (matchedSubject == null) {
            return listOf(trimmed)
        }

        val subjectPart = matchedSubject.name
        val remainder1 = trimmed.substring(subjectPart.length).trim()
        if (remainder1.isEmpty()) {
            return listOf(subjectPart)
        }

        val subjectChapters = repository.getChaptersForSubjectSync(matchedSubject.id)
        val sortedChapters = subjectChapters.sortedByDescending { it.name.length }
        var matchedChapter: com.example.data.Chapter? = null
        for (chap in sortedChapters) {
            val nameWithSpace = chap.name + " "
            if (remainder1.equals(chap.name, ignoreCase = true) || remainder1.startsWith(nameWithSpace, ignoreCase = true)) {
                matchedChapter = chap
                break
            }
        }

        if (matchedChapter == null) {
            return listOf(subjectPart, remainder1)
        }

        val chapterPart = matchedChapter.name
        val remainder2 = remainder1.substring(chapterPart.length).trim()
        if (remainder2.isEmpty()) {
            return listOf(subjectPart, chapterPart)
        }

        return listOf(subjectPart, chapterPart, remainder2)
    }

    fun tryParseTaskActionCommand(input: String): Boolean {
        val trimmed = input.trim()
        val lower = trimmed.lowercase()

        // 1. Check if it's "show backlog"
        val isShowBacklog = lower == "show backlog" || lower == "@show backlog" || lower == "/show backlog"
        if (isShowBacklog) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val allTopics = repository.getAllTopicsSync()
                    val backlogTopics = allTopics.filter { it.status == "BACKLOG" }
                    if (backlogTopics.isEmpty()) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Great news! You have **0 items** in your wrong/backlog study list right now. Keep it up! 🏆"))
                    } else {
                        val details = backlogTopics.joinToString("\n") { "• **${it.name.trim()}**" }
                        addChatMessage(ChatMessage(
                            sender = Sender.AI,
                            text = "Here is your customized **Syllabus Backlog List** (wrong/difficult topics):\n\n$details\n\nYou can click these topics in your Syllabus tracks to revise them!"
                        ))
                    }
                } catch (e: Exception) {
                    addChatMessage(ChatMessage(sender = Sender.AI, text = "Error fetching backlog: ${e.message}", isError = true))
                } finally {
                    setAiLoading(false)
                }
            }
            return true
        }

        // 2. Classify if it's a Complete or Backlog action and extract the target item name
        var isCompleteAction: Boolean? = null
        var targetQuery: String = ""

        // Completion prefixes / suffixes
        val completePrefixes = listOf(
            "@complete ", "@completed ", "@done ", "@master ", "@mastered ",
            "complete ", "completed ", "done ", "master ", "mastered ",
            "mark ", "mark completed ", "mark done "
        )
        val completeSuffixes = listOf(
            " is done", " is completed", " is finished", " is complete", " is mastered", " done", " completed"
        )

        // Backlog prefixes / suffixes
        val backlogPrefixes = listOf(
            "@backlog ", "@backlogged ", "@wrong ", "@incomplete ", "@difficult ",
            "backlog ", "backlogged ", "wrong ", "incomplete ", "difficult ",
            "mark backlog ", "mark wrong ", "mark incomplete "
        )
        val backlogSuffixes = listOf(
            " is wrong", " is backlog", " is backlogged", " is incomplete", " is difficult", " wrong", " backlog", " incomplete"
        )

        // Check Backlog prefixes first
        for (pref in backlogPrefixes) {
            if (lower.startsWith(pref)) {
                isCompleteAction = false
                targetQuery = trimmed.substring(pref.length).trim()
                if (targetQuery.startsWith("as ")) {
                    targetQuery = targetQuery.substring(3).trim()
                }
                break
            }
        }

        // Check Backlog suffixes
        if (isCompleteAction == null) {
            for (suff in backlogSuffixes) {
                if (lower.endsWith(suff)) {
                    isCompleteAction = false
                    targetQuery = trimmed.substring(0, trimmed.length - suff.length).trim()
                    break
                }
            }
        }

        // Check Completion prefixes
        if (isCompleteAction == null) {
            for (pref in completePrefixes) {
                if (lower.startsWith(pref)) {
                    isCompleteAction = true
                    targetQuery = trimmed.substring(pref.length).trim()
                    if (targetQuery.startsWith("as ")) {
                        targetQuery = targetQuery.substring(3).trim()
                    }
                    if (targetQuery.startsWith("to ")) {
                        targetQuery = targetQuery.substring(3).trim()
                    }
                    break
                }
            }
        }

        // Check Completion suffixes
        if (isCompleteAction == null) {
            for (suff in completeSuffixes) {
                if (lower.endsWith(suff)) {
                    isCompleteAction = true
                    targetQuery = trimmed.substring(0, trimmed.length - suff.length).trim()
                    break
                }
            }
        }

        // Clean query of extra symbols
        if (targetQuery.startsWith("@") || targetQuery.startsWith("/")) {
            targetQuery = targetQuery.drop(1).trim()
        }

        if (isCompleteAction == null || targetQuery.isEmpty()) {
            return false // Not recognized as a task status action command
        }

        val finalIsComplete = isCompleteAction
        val query = targetQuery

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val allSubjectsList = repository.getAllSubjectsSync()
                val allChaptersList = repository.getAllChaptersSync()
                val allTopicsList = repository.getAllTopicsSync()

                // Try to find if query points directly to a topic (best fit)
                val directTopic = allTopicsList.find { it.name.equals(query, ignoreCase = true) }
                    ?: allTopicsList.find { it.name.contains(query, ignoreCase = true) }
                    ?: allTopicsList.find { query.contains(it.name, ignoreCase = true) }

                if (directTopic != null) {
                    val parentChapter = allChaptersList.find { it.id == directTopic.chapterId }
                    val parentSubject = parentChapter?.let { ch -> allSubjectsList.find { it.id == ch.subjectId } }
                    
                    if (parentChapter != null && parentSubject != null) {
                        val wasCompleted = directTopic.completed
                        val newStatus = if (finalIsComplete) "MASTERED" else "BACKLOG"
                        val newCompleted = finalIsComplete
                        
                        repository.updateTopic(directTopic.copy(status = newStatus, completed = newCompleted))
                        updateChapterStatusBasedOnTopics(parentChapter.id)
                        exportSubjectToFilesSuspend(parentSubject.id) // Ensure synchronous export so changes hit disk immediately!
                        
                        val change = if (finalIsComplete && !wasCompleted) 1 else if (!finalIsComplete && wasCompleted) -1 else 0
                        logTodayActivityChange(change)
                        
                        val statusEmoji = if (finalIsComplete) "🎯" else "⚠️"
                        val commandName = if (finalIsComplete) "Completed" else "Backlog"
                        val messagePrefix = if (finalIsComplete) "✓" else "✗"
                        
                        addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "$messagePrefix Marked Topic '${directTopic.name}' as $commandName."))
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Successfully marked Topic **'${directTopic.name}'** (under '${parentChapter.name}' inside '${parentSubject.name}') as $commandName! $statusEmoji"))
                        return@launch
                    }
                }

                // If not topic, try to find if query matches a chapter
                val directChapter = allChaptersList.find { it.name.equals(query, ignoreCase = true) }
                    ?: allChaptersList.find { it.name.contains(query, ignoreCase = true) }
                    ?: allChaptersList.find { query.contains(it.name, ignoreCase = true) }

                if (directChapter != null) {
                    val parentSubject = allSubjectsList.find { it.id == directChapter.subjectId }
                    if (parentSubject != null) {
                        val topicsOfChapter = repository.getTopicsForChapterSync(directChapter.id)
                        val newStatus = if (finalIsComplete) "MASTERED" else "BACKLOG"
                        val newCompleted = finalIsComplete
                        
                        for (topic in topicsOfChapter) {
                            repository.updateTopic(topic.copy(status = newStatus, completed = newCompleted))
                        }
                        repository.updateChapter(directChapter.copy(status = newStatus))
                        exportSubjectToFilesSuspend(parentSubject.id)
                        
                        val statusEmoji = if (finalIsComplete) "🎯" else "⚠️"
                        val commandName = if (finalIsComplete) "Completed" else "Backlog"
                        val messagePrefix = if (finalIsComplete) "✓" else "✗"
                        
                        addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "$messagePrefix Marked Chapter '${directChapter.name}' as $commandName."))
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Successfully marked Chapter **'${directChapter.name}'** (in '${parentSubject.name}') and all its tasks as $commandName! $statusEmoji"))
                        return@launch
                    }
                }

                // If not chapter, try to find if query matches a subject (book)
                val directSubject = allSubjectsList.find { it.name.equals(query, ignoreCase = true) }
                    ?: allSubjectsList.find { it.name.contains(query, ignoreCase = true) }
                    ?: allSubjectsList.find { query.contains(it.name, ignoreCase = true) }

                if (directSubject != null) {
                    val chaptersOfSubject = repository.getChaptersForSubjectSync(directSubject.id)
                    val newStatus = if (finalIsComplete) "MASTERED" else "BACKLOG"
                    val newCompleted = finalIsComplete
                    
                    for (ch in chaptersOfSubject) {
                        val topicsOfChapter = repository.getTopicsForChapterSync(ch.id)
                        for (topic in topicsOfChapter) {
                            repository.updateTopic(topic.copy(status = newStatus, completed = newCompleted))
                        }
                        repository.updateChapter(ch.copy(status = newStatus))
                    }
                    exportSubjectToFilesSuspend(directSubject.id)
                    
                    val statusEmoji = if (finalIsComplete) "🎯" else "⚠️"
                    val commandName = if (finalIsComplete) "Completed" else "Backlog"
                    val messagePrefix = if (finalIsComplete) "✓" else "✗"
                    
                    addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "$messagePrefix Marked Book '${directSubject.name}' and all its assets as $commandName."))
                    addChatMessage(ChatMessage(sender = Sender.AI, text = "Successfully marked Book **'${directSubject.name}'** and all its nested chapters & topics as $commandName! $statusEmoji"))
                    return@launch
                }

                // Fallback to segmentCommandQuery for legacy or hierarchical paths
                val parts = segmentCommandQuery(query, allSubjectsList)
                if (parts.isEmpty()) {
                    addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find any study book, study chapter, or study topic matching '$query'."))
                    return@launch
                }

                if (parts.size == 1) {
                    val bookNameQuery = parts[0]
                    val matchedSubject = allSubjectsList.find { 
                        it.name.equals(bookNameQuery, ignoreCase = true) 
                    } ?: allSubjectsList.find {
                        it.name.contains(bookNameQuery, ignoreCase = true) || bookNameQuery.contains(it.name, ignoreCase = true)
                    }

                    if (matchedSubject == null) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find any Book/Subject matching '$bookNameQuery' in your current syllabus tracks."))
                        return@launch
                    }

                    val chaptersOfSubject = repository.getChaptersForSubjectSync(matchedSubject.id)
                    val newStatus = if (finalIsComplete) "MASTERED" else "BACKLOG"
                    val newCompleted = finalIsComplete

                    for (ch in chaptersOfSubject) {
                        val topicsOfChapter = repository.getTopicsForChapterSync(ch.id)
                        for (topic in topicsOfChapter) {
                            repository.updateTopic(topic.copy(status = newStatus, completed = newCompleted))
                        }
                        repository.updateChapter(ch.copy(status = newStatus))
                    }
                    exportSubjectToFilesSuspend(matchedSubject.id)

                    val statusEmoji = if (finalIsComplete) "🎯" else "⚠️"
                    val commandName = if (finalIsComplete) "Completed" else "Backlog"
                    val messagePrefix = if (finalIsComplete) "✓" else "✗"

                    addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "$messagePrefix Marked Book '${matchedSubject.name}' as $commandName."))
                    addChatMessage(ChatMessage(sender = Sender.AI, text = "Successfully marked Book **'${matchedSubject.name}'** and all its nested chapters & topics as $commandName! $statusEmoji"))
                } else if (parts.size == 2) {
                    val bookNameQuery = parts[0]
                    val chapterNameQuery = parts[1]

                    val matchedSubject = allSubjectsList.find { 
                        it.name.equals(bookNameQuery, ignoreCase = true) 
                    } ?: allSubjectsList.find {
                        it.name.contains(bookNameQuery, ignoreCase = true) || bookNameQuery.contains(it.name, ignoreCase = true)
                    }

                    if (matchedSubject == null) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find any Book/Subject matching '$bookNameQuery'."))
                        return@launch
                    }

                    val chaptersOfSubject = repository.getChaptersForSubjectSync(matchedSubject.id)
                    val matchedChapter = chaptersOfSubject.find {
                        it.name.equals(chapterNameQuery, ignoreCase = true)
                    } ?: chaptersOfSubject.find {
                        it.name.contains(chapterNameQuery, ignoreCase = true) || chapterNameQuery.contains(it.name, ignoreCase = true)
                    }

                    if (matchedChapter == null) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find any Chapter matching '$chapterNameQuery' inside Book '${matchedSubject.name}'."))
                        return@launch
                    }

                    val topicsOfChapter = repository.getTopicsForChapterSync(matchedChapter.id)
                    val newStatus = if (finalIsComplete) "MASTERED" else "BACKLOG"
                    val newCompleted = finalIsComplete

                    for (topic in topicsOfChapter) {
                        repository.updateTopic(topic.copy(status = newStatus, completed = newCompleted))
                    }
                    repository.updateChapter(matchedChapter.copy(status = newStatus))
                    exportSubjectToFilesSuspend(matchedSubject.id)

                    val statusEmoji = if (finalIsComplete) "🎯" else "⚠️"
                    val commandName = if (finalIsComplete) "Completed" else "Backlog"
                    val messagePrefix = if (finalIsComplete) "✓" else "✗"

                    addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "$messagePrefix Marked Chapter '${matchedChapter.name}' as $commandName."))
                    addChatMessage(ChatMessage(sender = Sender.AI, text = "Successfully marked Chapter **'${matchedChapter.name}'** (in '${matchedSubject.name}') and all its tasks as $commandName! $statusEmoji"))
                } else {
                    val bookNameQuery = parts[0]
                    val chapterNameQuery = parts[1]
                    val topicNameQuery = parts.drop(2).joinToString(".")

                    val matchedSubject = allSubjectsList.find { 
                        it.name.equals(bookNameQuery, ignoreCase = true) 
                    } ?: allSubjectsList.find {
                        it.name.contains(bookNameQuery, ignoreCase = true) || bookNameQuery.contains(it.name, ignoreCase = true)
                    }

                    if (matchedSubject == null) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find any Book/Subject matching '$bookNameQuery'."))
                        return@launch
                    }

                    val chaptersOfSubject = repository.getChaptersForSubjectSync(matchedSubject.id)
                    val matchedChapter = chaptersOfSubject.find {
                        it.name.equals(chapterNameQuery, ignoreCase = true)
                    } ?: chaptersOfSubject.find {
                        it.name.contains(chapterNameQuery, ignoreCase = true) || chapterNameQuery.contains(it.name, ignoreCase = true)
                    }

                    if (matchedChapter == null) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find any Chapter matching '$chapterNameQuery' inside Book '${matchedSubject.name}'."))
                        return@launch
                    }

                    val topicsOfChapter = repository.getTopicsForChapterSync(matchedChapter.id)
                    val matchedTopic = topicsOfChapter.find {
                        it.name.equals(topicNameQuery, ignoreCase = true)
                    } ?: topicsOfChapter.find {
                        it.name.contains(topicNameQuery, ignoreCase = true) || topicNameQuery.contains(it.name, ignoreCase = true)
                    }

                    if (matchedTopic == null) {
                        addChatMessage(ChatMessage(sender = Sender.AI, text = "Could not find any Topic matching '$topicNameQuery' under Chapter '${matchedChapter.name}' of Book '${matchedSubject.name}'."))
                        return@launch
                    }

                    val wasCompleted = matchedTopic.completed
                    val newStatus = if (finalIsComplete) "MASTERED" else "BACKLOG"
                    val newCompleted = finalIsComplete

                    repository.updateTopic(matchedTopic.copy(status = newStatus, completed = newCompleted))
                    updateChapterStatusBasedOnTopics(matchedChapter.id)
                    exportSubjectToFilesSuspend(matchedSubject.id)

                    val change = if (finalIsComplete && !wasCompleted) 1 else if (!finalIsComplete && wasCompleted) -1 else 0
                    logTodayActivityChange(change)

                    val statusEmoji = if (finalIsComplete) "🎯" else "⚠️"
                    val commandName = if (finalIsComplete) "Completed" else "Backlog"
                    val messagePrefix = if (finalIsComplete) "✓" else "✗"

                    addChatMessage(ChatMessage(sender = Sender.SYSTEM, text = "$messagePrefix Marked Topic '${matchedTopic.name}' as $commandName."))
                    addChatMessage(ChatMessage(sender = Sender.AI, text = "Successfully marked Topic **'${matchedTopic.name}'** (under '${matchedChapter.name}' inside '${matchedSubject.name}') as $commandName! $statusEmoji"))
                }
            } catch (e: Exception) {
                addChatMessage(ChatMessage(sender = Sender.AI, text = "Error executing command: ${e.message}", isError = true))
            } finally {
                setAiLoading(false)
            }
        }
        return true
    }

    fun sendChatMessageToAi(userInput: String) {
        val trimmedInput = userInput.trim()
        if (trimmedInput.isEmpty()) return

        // 1. Add user message
        addChatMessage(ChatMessage(sender = Sender.USER, text = trimmedInput))

        // 2. Set AI Loader
        setAiLoading(true)

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                // Check task action commands (@backlog, @complete, @show backlog) first
                if (tryParseTaskActionCommand(trimmedInput)) {
                    return@launch
                }

                // Check toggle commands (@backlog-toggle, @master-toggle, @toggle)
                if (tryParseToggleCommand(trimmedInput)) {
                    return@launch
                }

                // Check add commands
                if (tryParseAddCommand(trimmedInput)) {
                    return@launch
                }

                // Check feature configuration commands
                if (tryParseFeatureConfigCommand(trimmedInput)) {
                    return@launch
                }

                // Simulate typing delay for natural feel
                kotlinx.coroutines.delay(600)

                val activeTopics = topics.value
                val activeChapters = chapters.value
                val activeSubjects = subjects.value

                val cleanedInput = trimmedInput.lowercase()

                // Check cancel/exit
                if (_createWorkflowState.value != CreateWorkflow.NONE && (cleanedInput == "cancel" || cleanedInput == "exit")) {
                    _createWorkflowState.value = CreateWorkflow.NONE
                    addChatMessage(
                        ChatMessage(
                            sender = Sender.AI,
                            text = "Workflow cancelled. What would you like to do next?"
                        )
                    )
                    return@launch
                }

                // Intercept if workflow state is active
                when (_createWorkflowState.value) {
                    CreateWorkflow.AWAITING_CHAPTER -> {
                        val matchingChapter = activeChapters.find { ch ->
                            ch.name.equals(trimmedInput, ignoreCase = true)
                        } ?: activeChapters.find { ch ->
                            val chName = ch.name.lowercase()
                            val userIn = trimmedInput.lowercase()
                            chName.contains(userIn) || userIn.contains(chName)
                        }

                        if (matchingChapter != null) {
                            workflowChapterId = matchingChapter.id
                            workflowChapterName = matchingChapter.name
                            _createWorkflowState.value = CreateWorkflow.AWAITING_TOPIC
                            addChatMessage(
                                ChatMessage(
                                    sender = Sender.AI,
                                    text = "Great! I found the chapter **'${matchingChapter.name}'** in your database.\n\n**Step 2:** Now, please enter the name of the **Topic (or task)** you would like to create under this chapter:"
                                )
                            )
                        } else {
                            // Offer choice to create using interactive buttons
                            val selSubId = _selectedSubjectId.value ?: activeSubjects.firstOrNull()?.id
                            if (selSubId != null) {
                                addChatMessage(
                                    ChatMessage(
                                        sender = Sender.AI,
                                        text = "I couldn't find an existing chapter named **'$trimmedInput'**.\n\nWould you like to **create a new chapter** named '$trimmedInput'?",
                                        pendingAction = PendingAction(
                                            actionType = "WORKFLOW_CONFIRM_CREATE_CHAPTER",
                                            topicId = selSubId,
                                            topicName = trimmedInput
                                        )
                                    )
                                )
                            } else {
                                addChatMessage(
                                    ChatMessage(
                                        sender = Sender.AI,
                                        text = "I couldn't find a chapter named **'$trimmedInput'**, and you don't have any subjects yet. Please create a subject first!"
                                    )
                                )
                            }
                        }
                        return@launch
                    }
                    CreateWorkflow.AWAITING_TOPIC -> {
                        if (trimmedInput.isBlank()) {
                            addChatMessage(
                                ChatMessage(
                                    sender = Sender.AI,
                                    text = "The topic name cannot be blank. Please enter the **Topic (or task) name**:"
                                )
                            )
                            return@launch
                        }

                        val topicId = repository.insertTopic(
                            Topic(
                                chapterId = workflowChapterId,
                                name = trimmedInput,
                                completed = false,
                                revisionCount = 0,
                                status = "NOT_STARTED"
                            )
                        ).toInt()
                        
                        workflowTopicId = topicId
                        workflowTopicName = trimmedInput
                        _createWorkflowState.value = CreateWorkflow.AWAITING_SUBTOPIC
                        
                        val chapter = repository.getChapterById(workflowChapterId)
                        if (chapter != null) {
                            exportSubjectToFiles(chapter.subjectId)
                        }
                        
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.SYSTEM,
                                text = "✓ Task '$trimmedInput' successfully added!"
                            )
                        )
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "✓ Topic **'$trimmedInput'** successfully added under chapter '$workflowChapterName'!\n\n**Step 3:** Would you like to add any **subtopics (subtasks)** under '$trimmedInput'? Enter them now (separate by commas if you have multiple), or type 'none' / 'skip' to finish!"
                            )
                        )
                        return@launch
                    }
                    CreateWorkflow.AWAITING_SUBTOPIC -> {
                        val isSkip = cleanedInput == "none" || cleanedInput == "skip" || cleanedInput == "no"
                        if (isSkip || trimmedInput.isBlank()) {
                            _createWorkflowState.value = CreateWorkflow.NONE
                            addChatMessage(
                                ChatMessage(
                                    sender = Sender.AI,
                                    text = "✓ Creation complete! Added topic **'$workflowTopicName'** under chapter **'$workflowChapterName'**. Happy studying! 🚀"
                                )
                            )
                        } else {
                            val subList = trimmedInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            subList.forEach { subName ->
                                repository.insertTopic(
                                    Topic(
                                        chapterId = workflowChapterId,
                                        name = "  └─ $subName",
                                        completed = false,
                                        revisionCount = 0,
                                        status = "NOT_STARTED"
                                    )
                                )
                            }
                            _createWorkflowState.value = CreateWorkflow.NONE
                            
                            val chapter = repository.getChapterById(workflowChapterId)
                            if (chapter != null) {
                                exportSubjectToFiles(chapter.subjectId)
                            }
                            
                            val subtasksDetails = subList.joinToString("\n") { "  - $it" }
                            addChatMessage(
                                ChatMessage(
                                    sender = Sender.AI,
                                    text = "✓ Creation complete! Configured syllabus items:\n\n• **Chapter**: $workflowChapterName\n• **Topic**: $workflowTopicName\n• **Subtasks (Subtopics)**:\n$subtasksDetails\n\nEverything is set in your study database! 🚀"
                                )
                            )
                        }
                        return@launch
                    }
                    else -> {}
                }

                val isCreateBook = cleanedInput.startsWith("create book") || 
                                   cleanedInput.startsWith("add book") || 
                                   cleanedInput.startsWith("add new book") || 
                                   cleanedInput.startsWith("new book") || 
                                   cleanedInput.startsWith("create subject") || 
                                   cleanedInput.startsWith("add subject") ||
                                   cleanedInput.contains("create a book") || 
                                   cleanedInput.contains("add a new subject")

                if (isCreateBook) {
                    var extractedBookName = ""
                    val prefixes = listOf(
                        "add new book", "create a book", "add a new subject", "create book", "add book", "new book", "create subject", "add subject"
                    )
                    var foundPrefix = false
                    for (p in prefixes) {
                        if (cleanedInput.startsWith(p)) {
                            extractedBookName = trimmedInput.substring(p.length).trim('"', '\'', ' ')
                            foundPrefix = true
                            break
                        }
                    }
                    if (!foundPrefix || extractedBookName.isBlank()) {
                        val pattern = Regex("(?i:create|add|new|make)\\s+(?:book|subject)\\s+(.+)")
                        val match = pattern.find(trimmedInput)
                        if (match != null) {
                            extractedBookName = match.groupValues[1].trim('"', '\'', ' ')
                        }
                    }

                    if (extractedBookName.isBlank()) {
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "Sure! Let's add a new book (subject). What is the name of the book or subject?"
                            )
                        )
                    } else {
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "Ready to create the new book **'$extractedBookName'** in your database with the dynamic syllabus configuration. Click Accept to confirm:",
                                pendingAction = PendingAction(
                                    actionType = "CONFIRM_CREATE_BOOK",
                                    topicId = 0,
                                    topicName = extractedBookName
                                )
                            )
                        )
                    }
                    return@launch
                }

                val isExplicitCreate = cleanedInput.startsWith("create") || 
                                       cleanedInput.startsWith("add new") || 
                                       cleanedInput.startsWith("new task") || 
                                       cleanedInput.startsWith("new subtask") || 
                                       cleanedInput.startsWith("new topic") || 
                                       cleanedInput.contains("create task") || 
                                       cleanedInput.contains("create subtask") || 
                                       cleanedInput.contains("create topic") || 
                                       cleanedInput.contains("add task") || 
                                       cleanedInput.contains("add subtask") || 
                                       cleanedInput.contains("add topic") ||
                                       cleanedInput.contains("add subtopic")

                if (isExplicitCreate) {
                    _createWorkflowState.value = CreateWorkflow.AWAITING_CHAPTER
                    addChatMessage(
                        ChatMessage(
                            sender = Sender.AI,
                            text = "Let's create a new task / syllabus item together! 📝\n\n**Step 1:** What is the **name of the Chapter** you would like to place this under?\n\n*(Type 'cancel' at any time to exit)*"
                        )
                    )
                    return@launch
                }

                val chaptersMap = activeChapters.associateBy { it.id }
                val subjectsMap = activeSubjects.associateBy { it.id }
                val syllabusContext = activeTopics.joinToString("\n") { t ->
                    val ch = chaptersMap[t.chapterId]
                    val sub = ch?.let { subjectsMap[it.subjectId] }
                    val compLabel = if (t.completed) "COMPLETED" else "INCOMPLETE"
                    "• Book: \"${sub?.name ?: "N/A"}\" | Chapter: \"${ch?.name ?: "N/A"}\" | Topic: \"${t.name}\" | State: $compLabel"
                }

                val aiResponsePayload = queryGeminiAI(trimmedInput, syllabusContext)
                if (aiResponsePayload != null) {
                    val formattedProposedTopics = aiResponsePayload.proposedTopics?.mapIndexed { index, prop ->
                        com.example.data.ProposedTopicJson(
                            id = index + 100000,
                            name = prop.name,
                            preselected = prop.preselected
                        )
                    } ?: emptyList()

                    addChatMessage(
                        ChatMessage(
                            sender = Sender.AI,
                            text = aiResponsePayload.reply,
                            pendingAction = if (formattedProposedTopics.isEmpty()) null else PendingAction(
                                actionType = "SUGGEST_ITEMS",
                                proposedTopics = formattedProposedTopics
                            )
                        )
                    )
                    setAiLoading(false)
                    return@launch
                }

                if (activeTopics.isEmpty()) {
                    addChatMessage(
                        ChatMessage(
                            sender = Sender.AI,
                            text = "Aegis Assistant is ready, but your database is currently empty. Please create / load subjects & chapters first, or say \"add task\" to start conversationally!"
                        )
                    )
                    return@launch
                }

                val inputWords = cleanedInput.replace(Regex("[^a-z0-9\\s]"), " ").trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }

                // Determine Intent (Complete vs Backlog/Wrong/Incomplete list checks)
                val backlogKeywords = listOf("backlog", "wrong", "incomplete", "unfinished", "failed", "fail", "missed", "not done", "incorrect", "redo", "bad", "errors", "error", "difficult")
                val negativeIndicators = listOf("not", "never", "un", "no", "isn't", "aren't", "didn't", "haven't", "won't")
                val completionWords = listOf("complete", "completed", "finish", "finished", "master", "mastered", "done", "pass", "passed", "ok", "yes", "tick", "ticked")
                
                var isBacklogIntent = backlogKeywords.any { keyword -> cleanedInput.contains(keyword) }
                if (!isBacklogIntent) {
                    val containsNegative = negativeIndicators.any { neg -> cleanedInput.contains(neg) }
                    val containsCompletion = completionWords.any { comp -> cleanedInput.contains(comp) }
                    if (containsNegative && containsCompletion) {
                        isBacklogIntent = true
                    }
                }

                // Special command checks
                if (cleanedInput == "show backlog" || cleanedInput == "list backlog" || cleanedInput == "backlog") {
                    val backlogTopics = activeTopics.filter { it.status == "BACKLOG" }
                    if (backlogTopics.isEmpty()) {
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "You have no items in your Backlog right now! Keep up the brilliant study work! ✨"
                            )
                        )
                    } else {
                        val listStr = backlogTopics.joinToString("\n") { "• ${it.name}" }
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "Here are your current Backlog (wrong or incomplete) units:\n\n$listStr"
                            )
                        )
                    }
                    return@launch
                }

                if (cleanedInput == "show completed" || cleanedInput == "list completed" || cleanedInput == "completed" || cleanedInput == "show done") {
                    val completedTopics = activeTopics.filter { it.completed }
                    if (completedTopics.isEmpty()) {
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "You haven't completed any topics yet. Start scanning your syllabus tasks to tick them off!"
                            )
                        )
                    } else {
                        val listStr = completedTopics.joinToString("\n") { "• ${it.name}" }
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "Here are the topics you have completed:\n\n$listStr"
                            )
                        )
                    }
                    return@launch
                }

                // Match subject, chapter, and topic names hierarchically with high accuracy
                val matchedTopics = mutableListOf<com.example.data.Topic>()
                val stopWords = setOf(
                    "and", "the", "for", "with", "from", "your", "this", "that", "their", "about", 
                    "study", "topic", "chapter", "subject", "task", "subtask", "law", "of", "in", 
                    "on", "at", "to", "by", "is", "a", "an", "concepts", "theory", "basic", "introduction"
                )

                val coreQuery = cleanedInput
                    .replace(Regex("(?i)\\b(completed|complete|finished|finish|done|mastered|master|mark|add|create|make|wrong|incomplete|unfinished|failed|fail|missed|not|done|incorrect|redo|bad|errors|error|difficult|backlog|tasks|task|subtasks|subtask|chapter|chapters|subject|subjects|book|books|i|have|am|with|the|of|in|to|on)\\b"), " ")
                    .replace(Regex("[^a-z0-9\\s]"), " ")
                    .trim()
                    .replace(Regex("\\s+"), " ")

                val coreWords = coreQuery.split(" ").filter { it.length >= 3 && !stopWords.contains(it) }

                // Check if user specifically requested a Chapter, Book/Subject, or Topic.
                val mentionsChapter = cleanedInput.contains("chapter")
                val mentionsSubject = cleanedInput.contains("subject") || cleanedInput.contains("book")

                // Step A: First attempt direct Topic substring matching using the core query
                if (coreQuery.isNotEmpty() && coreQuery.length >= 3 && !mentionsChapter && !mentionsSubject) {
                    for (topic in activeTopics) {
                        val topicNameClean = topic.name.lowercase().replace(Regex("[^a-z0-9\\s]"), " ")
                        if (topicNameClean.contains(coreQuery) || coreQuery.contains(topicNameClean)) {
                            matchedTopics.add(topic)
                        }
                    }
                }

                // Step B: If no direct substring match, try matching by word overlaps on topics
                if (matchedTopics.isEmpty() && coreWords.isNotEmpty() && !mentionsChapter && !mentionsSubject) {
                    for (topic in activeTopics) {
                        val topicNameClean = topic.name.lowercase().replace(Regex("[^a-z0-9\\s]"), " ")
                        val topicWords = topicNameClean.split("\\s+".toRegex()).filter { it.isNotEmpty() }.toSet()
                        val overlapCount = coreWords.count { topicWords.contains(it) }
                        if (overlapCount > 0 && (overlapCount >= coreWords.size || overlapCount >= 3 || (coreWords.size == 1 && overlapCount == 1))) {
                            matchedTopics.add(topic)
                        }
                    }
                }

                // Step C: Map Subject/Chapter hierarchy as fallback or upon explicit mention
                if (matchedTopics.isEmpty()) {
                    val matchedSubjectIds = mutableSetOf<Int>()
                    if (mentionsSubject || mentionsChapter || matchedTopics.isEmpty()) {
                        for (subj in activeSubjects) {
                            val cleanedName = subj.name.lowercase().replace(Regex("[^a-z0-9\\s]"), " ")
                            val wordList = cleanedName.split("\\s+".toRegex()).filter { it.isNotEmpty() }
                            val isSub = cleanedInput.contains(cleanedName) || (cleanedName.length > 5 && cleanedName.contains(cleanedInput))
                            val hasOverlap = wordList.any { w ->
                                w.length >= 3 && !stopWords.contains(w) && (inputWords.contains(w) || cleanedInput.contains(w))
                            }
                            if (isSub || (hasOverlap && mentionsSubject)) {
                                matchedSubjectIds.add(subj.id)
                            }
                        }
                    }

                    val matchedChapterIds = mutableSetOf<Int>()
                    for (ch in activeChapters) {
                        if (ch.subjectId in matchedSubjectIds) {
                            matchedChapterIds.add(ch.id)
                            continue
                        }
                        val cleanedName = ch.name.lowercase().replace(Regex("[^a-z0-9\\s]"), " ")
                        val wordList = cleanedName.split("\\s+".toRegex()).filter { it.isNotEmpty() }
                        val isSub = cleanedInput.contains(cleanedName) || (cleanedName.length > 5 && cleanedName.contains(cleanedInput))
                        val hasOverlap = wordList.any { w ->
                            w.length >= 3 && !stopWords.contains(w) && (inputWords.contains(w) || cleanedInput.contains(w))
                        }
                        if (isSub || (hasOverlap && mentionsChapter)) {
                            matchedChapterIds.add(ch.id)
                        }
                    }

                    val topicsFromChapters = activeTopics.filter { it.chapterId in matchedChapterIds }
                    matchedTopics.addAll(topicsFromChapters)

                    // Final fallback to general tag search on activeTopics
                    if (matchedTopics.isEmpty() && coreWords.isNotEmpty()) {
                        for (topic in activeTopics) {
                            val topicNameClean = topic.name.lowercase().replace(Regex("[^a-z0-9\\s]"), " ")
                            val isSub = topicNameClean.contains(coreQuery) || coreQuery.contains(topicNameClean)
                            val hasOverlap = coreWords.any { w -> topicNameClean.contains(w) }
                            if (isSub || hasOverlap) {
                                matchedTopics.add(topic)
                            }
                        }
                    }
                }

                if (matchedTopics.isNotEmpty()) {
                    val proposedList = matchedTopics.map { topic ->
                        com.example.data.ProposedTopicJson(
                            id = topic.id,
                            name = topic.name,
                            preselected = true
                        )
                    }

                    val actionType = if (isBacklogIntent) "CONFIRM_BACKLOG" else "CONFIRM_COMPLETE"
                    val promptReply = if (isBacklogIntent) {
                        "I identified ${matchedTopics.size} topic(s) related to your message. Click 'Accept' to add these items to your Backlog (wrong or incomplete marker):"
                    } else {
                        "I identified ${matchedTopics.size} topic(s) related to your message. Click 'Accept' to mark them as completed:"
                    }

                    addChatMessage(
                        ChatMessage(
                            sender = Sender.AI,
                            text = promptReply,
                            pendingAction = PendingAction(
                                actionType = actionType,
                                proposedTopics = proposedList
                            )
                        )
                    )
                } else {
                    val impliedTaskName = trimmedInput
                        .replace(Regex("(?i)^finished\\s+|^completed\\s+|^done\\s+|^study\\s+|^add\\s+|^mark\\s+|^create\\s+|^make\\s+"), "")
                        .trim('"', '\'', ' ')

                    val selChId = _selectedChapterId.value
                    val currentCh = activeChapters.find { it.id == selChId } ?: activeChapters.firstOrNull()

                    if (impliedTaskName.length in 2..60 && currentCh != null) {
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "I couldn't find an existing topic matching '$impliedTaskName' in your syllabus.\n\nWould you like to create it as a new task under Chapter '${currentCh.name}'?",
                                pendingAction = PendingAction(
                                    actionType = "CONFIRM_CREATE_TOPIC",
                                    topicId = currentCh.id,
                                    topicName = impliedTaskName
                                )
                            )
                        )
                    } else {
                        // Fallback suggest general instructions & search hints
                        addChatMessage(
                            ChatMessage(
                                sender = Sender.AI,
                                text = "I couldn't find a direct topic matching your text.\n\nYou can say things like:\n" +
                                       "• \"I finished Coulomb's Law\"\n" +
                                       "• \"Electric field is wrong/incomplete\"\n" +
                                       "• \"show backlog\" to view your backlog list\n\n" +
                                       "Here are a few quick topics in your syllabus you might search:\n" +
                                       activeTopics.take(4).joinToString("\n") { "• \"${it.name}\"" }
                            )
                        )
                    }
                }

            } catch (e: Throwable) {
                val errorMsg = e.localizedMessage ?: e.message ?: e.toString()
                addChatMessage(
                    ChatMessage(
                        sender = Sender.AI,
                        text = "Local system error: $errorMsg",
                        isError = true
                    )
                )
            } finally {
                setAiLoading(false)
            }
        }
    }

    fun clearChatHistory() {
        _chatMessages.value = listOf(
            ChatMessage(
                sender = Sender.AI,
                text = "Welcome to Aegis Offline Assistant! ⚡\n\nI can help you search, tick off, or add tasks to your Backlog without any risk of internet failures or external service crashes.\n\nTry typing things like:\n• \"completed Coulomb's Law\"\n• \"Electric field is wrong/incomplete\"\n• \"show backlog\" to view your wrong items"
            )
        )
    }

    // Dynamic cache of parsed JSON templates
    private val _jsonSubjects = MutableStateFlow<Map<String, JsonSubject>>(emptyMap())
    val jsonSubjects: StateFlow<Map<String, JsonSubject>> = _jsonSubjects.asStateFlow()

    fun reloadJsonSubjects() {
        val loaded = PresetSyllabusLoader.loadAllPresetSubjects(context)
        _jsonSubjects.value = loaded.associateBy { it.name }
    }

    /**
     * Serializes a subject's current database state and writes it back to raw files and internal storage.
     */
    suspend fun exportSubjectToFilesSuspend(subjectId: Int, shouldReload: Boolean = true) {
        try {
            val subject = repository.getSubjectById(subjectId) ?: return
            val chapters = repository.getChaptersForSubjectSync(subjectId)
            
            val jsonChapters = chapters.map { chapter ->
                val topics = repository.getTopicsForChapterSync(chapter.id)
                val jsonTopics = topics.map { topic ->
                    val topicFeatures = mutableMapOf<String, Boolean>()
                    if (topic.completed) {
                        topicFeatures["completed"] = true
                    }
                    if (topic.status == "BACKLOG") {
                        topicFeatures["backlog"] = true
                    }
                    JsonTopic(
                        name = topic.name,
                        features = topicFeatures
                    )
                }
                val chFeatures = mutableMapOf<String, Boolean>()
                if (chapter.status == "MASTERED") {
                    chFeatures["master"] = true
                }
                JsonChapter(
                    name = chapter.name,
                    status = chapter.status,
                    revisionCount = chapter.revisionCount,
                    features = chFeatures,
                    topics = jsonTopics
                )
            }

            val originalJsonSubject = _jsonSubjects.value[subject.name]
            val globalFeatures = originalJsonSubject?.features ?: mapOf(
                "backlog" to true,
                "master" to true,
                "revisionCount" to true,
                "deleteAllowance" to true
            )

            val jsonSubject = JsonSubject(
                name = subject.name,
                code = subject.code,
                description = subject.description,
                features = globalFeatures,
                chapters = jsonChapters,
                category = subject.category
            )

            val jsonString = PresetSyllabusLoader.serializeSubjectToJson(jsonSubject)
            
            // 1. Save to Device internal files directory
            PresetSyllabusLoader.saveJsonToInternalStorage(context, subject.name, jsonString)
            
            // 2. Also write to Assets folders directly if they exist and are writable
            try {
                val sanitized = subject.name.replace(Regex("[^a-zA-Z0-9_.-]"), "_").lowercase()
                val assetsDir1 = java.io.File("/app/src/main/assets/task")
                if (!assetsDir1.exists()) {
                    assetsDir1.mkdirs()
                }
                val assetFile1 = java.io.File(assetsDir1, "$sanitized.json")
                assetFile1.writeText(jsonString, Charsets.UTF_8)
                
                val assetsDir2 = java.io.File("/app/src/main/assets/Tasks")
                if (!assetsDir2.exists()) {
                    assetsDir2.mkdirs()
                }
                val assetFile2 = java.io.File(assetsDir2, "$sanitized.json")
                assetFile2.writeText(jsonString, Charsets.UTF_8)
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // Force UI state mapping and dynamic features cache refresh
            if (shouldReload) {
                reloadJsonSubjects()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun exportSubjectToFiles(subjectId: Int) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            exportSubjectToFilesSuspend(subjectId)
        }
    }

    // UNIVERSAL APP CONFIGURATION FLOW - dynamically derived from current selected subject JSON hierarchy
    val appConfig: StateFlow<AppConfig> = combine(
        _selectedSubjectId,
        subjects,
        _jsonSubjects
    ) { selId, subs, jsons ->
        val currentSub = subs.firstOrNull { it.id == selId } ?: subs.firstOrNull()
        if (currentSub != null) {
            val jsonSub = jsons[currentSub.name]
            if (jsonSub != null) {
                AppConfig(
                    showNavHome = jsonSub.features["showNavHome"] ?: true,
                    showNavSyllabus = jsonSub.features["showNavSyllabus"] ?: true,
                    showNavPresets = jsonSub.features["showNavPresets"] ?: true,
                    showNavProfile = jsonSub.features["showNavProfile"] ?: true,
                    showRevisionSection = jsonSub.features["showRevisionSection"] ?: true,
                    showRevisionButtons = jsonSub.features["showRevisionButtons"] ?: true,
                    showSyllabusMasteryCard = jsonSub.features["showSyllabusMasteryCard"] ?: true,
                    showTopicsAnalyticsCard = jsonSub.features["showTopicsAnalyticsCard"] ?: true,
                    showAddSubjectButton = jsonSub.features["showAddSubjectButton"] ?: true,
                    showAddChapterButton = jsonSub.features["showAddChapterButton"] ?: true,
                    showAddTopicButton = jsonSub.features["showAddTopicButton"] ?: true,
                    showImportSyllabusButton = jsonSub.features["showImportSyllabusButton"] ?: true,
                    showDeleteSubjectButton = jsonSub.features["showDeleteSubjectButton"] ?: true,
                    showDeleteChapterButton = jsonSub.features["showDeleteChapterButton"] ?: true,
                    showDeleteTopicButton = jsonSub.features["showDeleteTopicButton"] ?: true,
                    showTopicDoneCheckbox = jsonSub.features["showTopicDoneCheckbox"] ?: true,
                    showTopicStatusToggle = jsonSub.features["showTopicStatusToggle"] ?: true,
                    showAllTasksButton = jsonSub.features["showAllTasksButton"] ?: true,
                    showCustomBackground = jsonSub.features["showCustomBackground"] ?: true
                )
            } else {
                AppConfig()
            }
        } else {
            AppConfig()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppConfig())

    /**
     * Resolves toggles recursively/hierarchically across the topic, chapter, book levels.
     */
    fun isFeatureEnabled(
        featureKey: String,
        subjectId: Int? = null,
        chapterId: Int? = null,
        topicId: Int? = null
    ): Boolean {
        val subId = subjectId ?: _selectedSubjectId.value
        val dbSubject = if (subId != null) {
            subjects.value.firstOrNull { it.id == subId }
        } else {
            val list = subjects.value
            if (list.isNotEmpty()) list.first() else null
        }
        val subjectName = dbSubject?.name ?: return true
        val jsonSub = _jsonSubjects.value[subjectName] ?: return true

        val chName = if (chapterId != null) {
            chapters.value.firstOrNull { it.id == chapterId }?.name
        } else {
            _selectedChapterId.value?.let { chId ->
                chapters.value.firstOrNull { it.id == chId }?.name
            }
        }

        val topName = if (topicId != null) {
            topics.value.firstOrNull { it.id == topicId }?.name
        } else null

        return PresetSyllabusLoader.resolveFeature(jsonSub, chName, topName, featureKey)
    }

    init {
        // Parse and cash templates
        reloadJsonSubjects()
        
        // Sync structures offline on boot
        viewModelScope.launch {
            repository.syncDatabaseWithJsons(context)
            reloadJsonSubjects()
        }

        // Live Auto-Save to Firebase Cloud Firestore when progress / syllabus / study days / user login state update
        viewModelScope.launch {
            try {
                combine(
                    subjects,
                    chapters,
                    topics,
                    studyDays,
                    com.example.data.FirebaseManager.currentUser
                ) { s, c, t, sd, user ->
                    if (s.isEmpty() && c.isEmpty() && t.isEmpty() && sd.isEmpty()) {
                        null
                    } else {
                        // Create a composite hash fingerprint to detect structural and state data changes
                        val hashSum = s.sumOf { it.hashCode() } + c.sumOf { it.hashCode() } + t.sumOf { it.hashCode() } + sd.sumOf { it.hashCode() } + (user?.uid?.hashCode() ?: 0)
                        Pair(hashSum, user)
                    }
                }
                .filterNotNull()
                .distinctUntilChanged()
                .collectLatest { (fingerprint, user) ->
                    // Debounce manually/safely using delay to ensure we capture bulk updates
                    kotlinx.coroutines.delay(2000)
                    
                    if (user != null && com.example.data.FirebaseManager.isReady) {
                        try {
                            val backupJson = exportProgressBackup()
                            val totalStudied = totalStudiedDays.value
                            val streak = currentStreak.value
                            val progressVal = syllabusProgress.value
                            val subjsCount = subjects.value.size
                            val chsCount = chapters.value.size
                            val chsMastered = chapters.value.count { it.status == "MASTERED" }

                            val meta = mapOf(
                                "totalStudiedDays" to totalStudied,
                                "currentStreak" to streak,
                                "syllabusProgress" to progressVal.toDouble(),
                                "subjectsCount" to subjsCount,
                                "chaptersCount" to chsCount,
                                "chaptersMastered" to chsMastered,
                                "lastSyncTime" to System.currentTimeMillis(),
                                "autoSynced" to true,
                                "fingerprint" to fingerprint
                            )
                            val done = com.example.data.FirebaseManager.backupData(backupJson, meta)
                            if (done) {
                                updateLastSyncTime(System.currentTimeMillis())
                                android.util.Log.d("StudyViewModel", "Success: Auto-sync saved all progress updates to Firebase Cloud!")
                            } else {
                                android.util.Log.w("StudyViewModel", "Auto-sync failed: ${com.example.data.FirebaseManager.error.value}")
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("StudyViewModel", "Auto-sync to Cloud Firestore failed with exception: ${e.message}")
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("StudyViewModel", "Auto-sync initialization flow failed: ${e.message}")
            }
        }
    }

    fun refreshAppConfig() {
        reloadJsonSubjects()
    }

    fun triggerSyncUpdate() {
        viewModelScope.launch {
            repository.syncDatabaseWithJsons(context)
            reloadJsonSubjects()
        }
    }

    // DERIVED ANALYTICS STATEFLOWS (REACTIVE STATE)
    val currentStreak: StateFlow<Int> = studyDays.map { days ->
        calculateStreak(days)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalStudiedDays: StateFlow<Int> = studyDays.map { days ->
        days.count { it.studied }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val syllabusProgress: StateFlow<Float> = topics.map { topicList ->
        calculateTopicsProgress(topicList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    // STREAK COMPUTATION LOGIC
    private fun calculateStreak(days: List<StudyDay>): Int {
        if (days.isEmpty()) return 0
        
        // Filter only studied days and parse dates
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val studiedDatesStr = days.filter { it.studied }.map { it.date }.toSet()
        if (studiedDatesStr.isEmpty()) return 0

        val calendar = Calendar.getInstance()
        val todayStr = sdf.format(calendar.time)
        
        // Check if studied today or yesterday as the start point
        calendar.add(Calendar.DATE, -1)
        val yesterdayStr = sdf.format(calendar.time)

        var currentStartStr = when {
            studiedDatesStr.contains(todayStr) -> todayStr
            studiedDatesStr.contains(yesterdayStr) -> yesterdayStr
            else -> return 0 // Streak broken if neither today nor yesterday is studied
        }

        var streak = 0
        try {
            val date = sdf.parse(currentStartStr) ?: return 0
            calendar.time = date
            
            while (true) {
                val checkDateStr = sdf.format(calendar.time)
                if (studiedDatesStr.contains(checkDateStr)) {
                    streak++
                    calendar.add(Calendar.DATE, -1) // check previous day
                } else {
                    break
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return streak
    }

    // ACTIONS: SELECTIONS
    fun selectSubject(subjectId: Int?) {
        _selectedSubjectId.value = subjectId
        // Automatically default selectedChapterId if clearing subject or switching
        _selectedChapterId.value = null
    }

    fun selectChapter(chapterId: Int?) {
        _selectedChapterId.value = chapterId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // ACTIONS: SUBJECTS
    fun addSubject(name: String, code: String, description: String, category: String = "11th") {
        viewModelScope.launch {
            val genId = repository.insertSubject(Subject(name = name, code = code, description = description, category = category))
            exportSubjectToFiles(genId.toInt())
        }
    }

    fun importSuggestedItem(fullName: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val dbSubjects = repository.getAllSubjectsSync()
                val parts = fullName.split(Regex("[.|]")).map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.isEmpty()) return@launch

                if (parts.size == 1) {
                    val bookName = parts[0]
                    val existing = dbSubjects.find { it.name.equals(bookName, ignoreCase = true) }
                    if (existing == null) {
                        val code = bookName.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "BOOK" }
                        val description = "Created dynamically via AI suggestion"
                        val genId = repository.insertSubject(Subject(name = bookName, code = code, description = description, category = "11th"))
                        exportSubjectToFiles(genId.toInt())
                        reloadJsonSubjects()
                    }
                } else if (parts.size == 2) {
                    val bookName = parts[0]
                    val chapterName = parts[1]

                    var targetSubject = dbSubjects.find { it.name.equals(bookName, ignoreCase = true) }
                    if (targetSubject == null) {
                        val code = bookName.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "BOOK" }
                        val description = "Created dynamically via AI suggestion"
                        val genId = repository.insertSubject(Subject(name = bookName, code = code, description = description, category = "11th"))
                        targetSubject = repository.getAllSubjectsSync().find { it.id == genId.toInt() }
                    }

                    if (targetSubject != null) {
                        val dbChapters = repository.getChaptersForSubjectSync(targetSubject.id)
                        val existingChap = dbChapters.find { it.name.equals(chapterName, ignoreCase = true) }
                        if (existingChap == null) {
                            repository.insertChapter(Chapter(subjectId = targetSubject.id, name = chapterName, status = "NOT_STARTED", revisionCount = 0))
                            exportSubjectToFiles(targetSubject.id)
                            reloadJsonSubjects()
                        }
                    }
                } else {
                    val bookName = parts[0]
                    val chapterName = parts[1]
                    val topicName = parts.drop(2).joinToString(".")

                    var targetSubject = dbSubjects.find { it.name.equals(bookName, ignoreCase = true) }
                    if (targetSubject == null) {
                        val code = bookName.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "BOOK" }
                        val description = "Created dynamically via AI suggestion"
                        val genId = repository.insertSubject(Subject(name = bookName, code = code, description = description, category = "11th"))
                        targetSubject = repository.getAllSubjectsSync().find { it.id == genId.toInt() }
                    }

                    if (targetSubject != null) {
                        val dbChapters = repository.getChaptersForSubjectSync(targetSubject.id)
                        var targetChapter = dbChapters.find { it.name.equals(chapterName, ignoreCase = true) }
                        if (targetChapter == null) {
                            val resId = repository.insertChapter(Chapter(subjectId = targetSubject.id, name = chapterName, status = "NOT_STARTED", revisionCount = 0))
                            targetChapter = repository.getChaptersForSubjectSync(targetSubject.id).find { it.id == resId.toInt() }
                        }

                        if (targetChapter != null) {
                            val dbTopics = repository.getTopicsForChapterSync(targetChapter.id)
                            val existingTopic = dbTopics.find { it.name.equals(topicName, ignoreCase = true) }
                            if (existingTopic == null) {
                                repository.insertTopic(Topic(chapterId = targetChapter.id, name = topicName, completed = false, revisionCount = 0, status = "NOT_STARTED"))
                                updateChapterStatusBasedOnTopics(targetChapter.id)
                                exportSubjectToFiles(targetSubject.id)
                                reloadJsonSubjects()
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("StudyViewModel", "Error importing suggested item", e)
            }
        }
    }

    fun generateOfflineAiResponse(userInput: String, syllabusContext: String): com.example.data.GeminiResponsePayload {
        val lower = userInput.lowercase()
        val proposed = mutableListOf<com.example.data.ProposedTopicJson>()

        val reply = when {
            lower.contains("physics") -> {
                proposed.add(com.example.data.ProposedTopicJson(1, "Physics | Mechanics | Newton's Laws of Motion", true))
                proposed.add(com.example.data.ProposedTopicJson(2, "Physics | Electromagnetism | Coulomb's Law", true))
                proposed.add(com.example.data.ProposedTopicJson(3, "Physics | Thermodynamics | Entropy", true))
                "💡 **Offline Copilot Suggested Science Topics**:\n" +
                "I detected you are asking about **Physics**! Since we are currently operating offline, here are some recommended units you can import directly:\n\n" +
                "1. **Newton's Laws of Motion** (under Mechanics)\n" +
                "2. **Coulomb's Law** (under Electromagnetism)\n" +
                "3. **Entropy** (under Thermodynamics)"
            }
            lower.contains("chemistry") -> {
                proposed.add(com.example.data.ProposedTopicJson(1, "Chemistry | Organic Chemistry | Alkanes & Alkenes", true))
                proposed.add(com.example.data.ProposedTopicJson(2, "Chemistry | Physical Chemistry | Chemical Equilibrium", true))
                proposed.add(com.example.data.ProposedTopicJson(3, "Chemistry | Inorganic Chemistry | Block Elements", true))
                "🧪 **Offline Copilot Suggested Chemistry Topics**:\n" +
                "It looks like you're studying **Chemistry**! Import these curated focus items:\n\n" +
                "1. **Alkanes & Alkenes** (under Organic Chemistry)\n" +
                "2. **Chemical Equilibrium** (under Physical Chemistry)\n" +
                "3. **Block Elements** (under Inorganic Chemistry)"
            }
            lower.contains("math") || lower.contains("algebra") || lower.contains("calculus") -> {
                proposed.add(com.example.data.ProposedTopicJson(1, "Mathematics | Calculus | Limits and Continuity", true))
                proposed.add(com.example.data.ProposedTopicJson(2, "Mathematics | Calculus | Derivatives & Integration", true))
                proposed.add(com.example.data.ProposedTopicJson(3, "Mathematics | Algebra | Matrices & Determinants", true))
                "🧮 **Offline Copilot Suggested Math Topics**:\n" +
                "Working on **Mathematics**? Here is a strong framework for math classes:\n\n" +
                "1. **Limits and Continuity** (under Calculus)\n" +
                "2. **Derivatives & Integration** (under Calculus)\n" +
                "3. **Matrices & Determinants** (under Algebra)"
            }
            lower.contains("biology") -> {
                proposed.add(com.example.data.ProposedTopicJson(1, "Biology | Genetics | DNA Structure & Replication", true))
                proposed.add(com.example.data.ProposedTopicJson(2, "Biology | Human Physiology | Circulatory System", true))
                "🧬 **Offline Copilot Suggested Biology Topics**:\n" +
                "Reviewing **Biology** essentials offline. You can click to import:\n\n" +
                "1. **DNA Structure & Replication** (under Genetics)\n" +
                "2. **Circulatory System** (under Human Physiology)"
            }
            lower.contains("history") || lower.contains("civics") || lower.contains("pol") -> {
                proposed.add(com.example.data.ProposedTopicJson(1, "History | Modern History | World War WWII Overview", true))
                proposed.add(com.example.data.ProposedTopicJson(2, "Civics | Constitution | Fundamental Rights", true))
                "📜 **Offline Copilot Suggested Social Studies**:\n" +
                "Studying history or political science? Import these reference guides:\n\n" +
                "1. **World War II Overview** (under Modern History)\n" +
                "2. **Fundamental Rights** (under Constitution)"
            }
            lower.contains("recommend") || lower.contains("suggest") || lower.contains("what should") || lower.contains("learn") -> {
                proposed.add(com.example.data.ProposedTopicJson(1, "Syllabus | Study Tips | Active Recall Methods", true))
                proposed.add(com.example.data.ProposedTopicJson(2, "Syllabus | Study Tips | Pomodoro Interval Planning", true))
                "⚡ **Aegis Local Suggestion Engine**:\n" +
                "Since you want general recommendations, I've prepared some helpful study-method milestones:\n\n" +
                "1. **Active Recall Methods**\n" +
                "2. **Pomodoro Interval Planning**\n\n" +
                "Click below to import these as customizable tasks!"
            }
            else -> {
                "Hello! Aegis Study Assistant is running in **Offline Mode** 🔌.\n\nWhile offline, I can process commands like `@backlog` with auto-complete to configure and track book, chapter, and topic states with local database synchronization!\n\nPro-Tip: Try typing `@backlog ` to browse your subjects, chapters, and topics, or type a subject like 'physics' or 'chemistry' to get instant chapter suggestions offline!"
            }
        }

        return com.example.data.GeminiResponsePayload(
            reply = reply,
            actionType = "SUGGEST_ITEMS",
            proposedTopics = if (proposed.isEmpty()) null else proposed
        )
    }

    suspend fun queryGeminiAI(userInput: String, syllabusContext: String): GeminiResponsePayload? {
        val apiKey = com.example.BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            android.util.Log.d("StudyViewModel", "Gemini API key is not set or placeholder.")
            return generateOfflineAiResponse(userInput, syllabusContext)
        }

        try {
            val systemPrompt = """
                You are Aegis Study Assistant, a syllabus-coached learning copilot.
                Your task is to respond conversationally to the user's message, and ALWAYS identify if the user is asking to suggest/recommend study topics, chapters, or books, OR if their query implies learning suggestions. 
                
                You MUST respond strictly with a JSON object following this exact schema:
                {
                  "reply": "Your conversational reply text. Present formatting with markdown bullet points if appropriate.",
                  "actionType": "SUGGEST_ITEMS",
                  "proposedTopics": [
                     {
                       "id": 1,
                       "name": "BookName | ChapterName | TopicName",
                       "preselected": true
                     }
                  ]
                }
                
                Guidelines:
                1. If the user asks for suggestions or writes about a study topic, generate 3 to 6 highly relevant, specific items. 
                2. Follow the hierarchy format "BookName | ChapterName | TopicName" or "BookName | ChapterName" or "BookName" for proposed topics names. Use vertical bars (|) to split layers.
                3. The user can import these suggestions into their database. So make the names realistic and well-categorized!
                4. If the message does not request or imply any new syllabus items, keep proposedTopics empty or null.
                
                Current Syllabus context of the user's database:
                ${syllabusContext.ifEmpty { "Empty database." }}
            """.trimIndent()

            val request = GeminiRequest(
                contents = listOf(
                    GeminiContent(
                        parts = listOf(GeminiPart(text = userInput))
                    )
                ),
                generationConfig = GeminiGenerationConfig(
                    responseMimeType = "application/json",
                    temperature = 0.7f
                ),
                systemInstruction = GeminiInstruction(
                    parts = listOf(GeminiPart(text = systemPrompt))
                )
            )

            val apiResponse = GeminiRetrofitClient.service.generateContent(apiKey, request)
            val jsonText = apiResponse.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (!jsonText.isNullOrBlank()) {
                return GeminiRetrofitClient.responsePayloadAdapter.fromJson(jsonText)
            }
        } catch (e: Exception) {
            android.util.Log.e("StudyViewModel", "Gemini API call failed", e)
        }
        return generateOfflineAiResponse(userInput, syllabusContext)
    }

    fun refreshRemoteSyllabusFiles() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _isRefreshingRemoteFiles.value = true
            _remoteRefreshError.value = null
            val client = okhttp3.OkHttpClient()
            val folders = listOf("Class 11", "Class 12", "Jee", "JEE")
            val tempFilesList = mutableListOf<RemoteSyllabusFile>()
            
            var anySuccess = false
            var errorMessage: String? = null
            
            for (folder in folders) {
                try {
                    val encodedFolder = java.net.URLEncoder.encode(folder, "UTF-8").replace("+", "%20")
                    val url = "https://api.github.com/repos/ni30x/Study-pro-material/contents/$encodedFolder"
                    val request = okhttp3.Request.Builder()
                        .url(url)
                        .header("User-Agent", "StudyPro-Android-Applet")
                        .header("Accept", "application/vnd.github.v3+json")
                        .build()
                    
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            anySuccess = true
                            val bodyString = response.body?.string()
                            if (!bodyString.isNullOrEmpty()) {
                                val jsonArray = org.json.JSONArray(bodyString)
                                for (i in 0 until jsonArray.length()) {
                                    val obj = jsonArray.getJSONObject(i)
                                    val type = obj.optString("type", "")
                                    val name = obj.optString("name", "")
                                    val downloadUrl = obj.optString("download_url", "")
                                    if (type == "file" && name.endsWith(".json") && downloadUrl.isNotEmpty()) {
                                        val normalizedFolder = if (folder.equals("Jee", ignoreCase = true)) "JEE" else folder
                                        if (tempFilesList.none { it.downloadUrl == downloadUrl }) {
                                            tempFilesList.add(
                                                RemoteSyllabusFile(
                                                    name = name,
                                                    folder = normalizedFolder,
                                                    downloadUrl = downloadUrl
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            android.util.Log.e("StudyViewModel", "GitHub API error $folder: ${response.code}")
                            errorMessage = "GitHub API returned code ${response.code} for $folder"
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("StudyViewModel", "Error fetching from GitHub for folder $folder", e)
                    errorMessage = e.message ?: "Connection error"
                }
            }
            
            _isRefreshingRemoteFiles.value = false
            if (anySuccess) {
                _remoteSyllabusFiles.value = tempFilesList
            } else {
                _remoteRefreshError.value = errorMessage ?: "Failed to reach GitHub repository"
            }
        }
    }

    fun importSyllabusFromJson(jsonSubject: JsonSubject, category: String = "11th") {
        viewModelScope.launch {
            _importProgress.value = 0.0f
            _importStatus.value = "Preparing syllabus: ${jsonSubject.name}"
            val updatedSubject = jsonSubject.copy(category = category)
            val jsonString = PresetSyllabusLoader.serializeSubjectToJson(updatedSubject)
            PresetSyllabusLoader.saveJsonToInternalStorage(context, updatedSubject.name, jsonString)
            _importProgress.value = 0.10f
            _importStatus.value = "Starting database integration..."
            repository.syncDatabaseWithJsons(context) { progress, status ->
                _importProgress.value = 0.10f + (progress * 0.80f)
                _importStatus.value = status
            }
            _importProgress.value = 0.95f
            _importStatus.value = "Reloading syllabus tracks..."
            reloadJsonSubjects()
            _importProgress.value = 1.0f
            _importStatus.value = "Successfully imported '${jsonSubject.name}'!"
            kotlinx.coroutines.delay(1000)
            _importProgress.value = null
        }
    }

    fun importMultipleSyllabiFromJson(jsonSubjects: List<JsonSubject>, category: String = "11th") {
        viewModelScope.launch {
            _importProgress.value = 0.0f
            _importStatus.value = "Preparing ${jsonSubjects.size} files..."
            jsonSubjects.forEachIndexed { index, jsonSubject ->
                val progressVal = (index.toFloat() / jsonSubjects.size) * 0.15f
                _importProgress.value = progressVal
                _importStatus.value = "Saving [${index + 1}/${jsonSubjects.size}] ${jsonSubject.name}..."
                val updatedSubject = jsonSubject.copy(category = category)
                val jsonString = PresetSyllabusLoader.serializeSubjectToJson(updatedSubject)
                PresetSyllabusLoader.saveJsonToInternalStorage(context, updatedSubject.name, jsonString)
            }
            _importProgress.value = 0.15f
            _importStatus.value = "Starting database integration..."
            repository.syncDatabaseWithJsons(context) { progress, status ->
                _importProgress.value = 0.15f + (progress * 0.75f)
                _importStatus.value = status
            }
            _importProgress.value = 0.90f
            _importStatus.value = "Reloading syllabus tracks..."
            reloadJsonSubjects()
            _importProgress.value = 1.0f
            _importStatus.value = "Imported ${jsonSubjects.size} files successfully!"
            kotlinx.coroutines.delay(1000)
            _importProgress.value = null
        }
    }

    fun updateSubject(subject: Subject) {
        viewModelScope.launch {
            repository.updateSubject(subject)
            exportSubjectToFiles(subject.id)
        }
    }

    fun deleteSubject(subject: Subject) {
        viewModelScope.launch {
            try {
                val safeName = subject.name.replace(Regex("[^a-zA-Z0-9_.-]"), "_")
                val folders = listOf("Tasks", "task")
                for (folder in folders) {
                    val file = java.io.File(java.io.File(context.filesDir, folder), "$safeName.json")
                    if (file.exists()) {
                        file.delete()
                    }
                }
                // ALSO delete from assets directories to keep them in sync
                val p1 = java.io.File("/app/src/main/assets/task/$safeName.json")
                if (p1.exists()) p1.delete()
                val p1_low = java.io.File("/app/src/main/assets/task/${safeName.lowercase()}.json")
                if (p1_low.exists()) p1_low.delete()
                
                val p2 = java.io.File("/app/src/main/assets/Tasks/$safeName.json")
                if (p2.exists()) p2.delete()
                val p2_low = java.io.File("/app/src/main/assets/Tasks/${safeName.lowercase()}.json")
                if (p2_low.exists()) p2_low.delete()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            repository.deleteSubject(subject)
            if (_selectedSubjectId.value == subject.id) {
                _selectedSubjectId.value = null
                _selectedChapterId.value = null
            }
            repository.syncDatabaseWithJsons(context)
            reloadJsonSubjects()
        }
    }

    // ACTIONS: CHAPTERS
    fun addChapter(subjectId: Int, name: String) {
        viewModelScope.launch {
            repository.insertChapter(Chapter(subjectId = subjectId, name = name, status = "NOT_STARTED", revisionCount = 0))
            exportSubjectToFiles(subjectId)
        }
    }

    fun createChapterInWorkflow(subjectId: Int, name: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val childId = repository.insertChapter(Chapter(subjectId = subjectId, name = name, status = "NOT_STARTED", revisionCount = 0)).toInt()
            workflowChapterId = childId
            workflowChapterName = name
            _createWorkflowState.value = CreateWorkflow.AWAITING_TOPIC
            exportSubjectToFiles(subjectId)
            addChatMessage(
                ChatMessage(
                    sender = Sender.SYSTEM,
                    text = "✓ Chapter '$name' successfully created and added to subject!"
                )
            )
            addChatMessage(
                ChatMessage(
                    sender = Sender.AI,
                    text = "Great! We are on **Step 2:** Now, please enter the **Topic (or task) name** you want to add under the chapter '$name':"
                )
            )
        }
    }

    fun createBookInWorkflow(name: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val code = if (name.length >= 4) name.substring(0, 4).uppercase() else name.uppercase()
            val subId = repository.insertSubject(
                Subject(
                    name = name,
                    code = code,
                    description = "Book created via AI Offline Assistant",
                    category = "11th"
                )
            ).toInt()
            
            exportSubjectToFiles(subId)
            
            addChatMessage(
                ChatMessage(
                    sender = Sender.SYSTEM,
                    text = "✓ Book '$name' successfully created and saved!"
                )
            )
            addChatMessage(
                ChatMessage(
                    sender = Sender.AI,
                    text = "Syllabus book **'$name'** is now created! 🎉\n\nWould you like to add details or chapters? You can say: \"create chapter [Chapter Name] in $name\" to start adding contents!"
                )
            )
        }
    }

    fun declineWorkflowCreateChapter() {
        _createWorkflowState.value = CreateWorkflow.AWAITING_CHAPTER
        addChatMessage(
            ChatMessage(
                sender = Sender.AI,
                text = "No problem! Let's try again.\n\nPlease type the name of the existing **Chapter** you want to use, or type 'cancel' to exit this workflow:"
            )
        )
    }

    fun updateChapterStatus(chapter: Chapter, newStatus: String) {
        viewModelScope.launch {
            val statusToSet = if (chapter.status == newStatus) "NOT_STARTED" else newStatus
            val revisionCountToSet = if (statusToSet == "BACKLOG") {
                0
            } else {
                chapter.revisionCount
            }
            repository.updateChapter(chapter.copy(status = statusToSet, revisionCount = revisionCountToSet))
            
            // Bidirectional: Sync all topics inside this chapter to match the chapter's new status/completion state
            val topicsOfChapter = repository.getTopicsForChapterSync(chapter.id)
            var change = 0
            topicsOfChapter.forEach { topic ->
                val topicCompleted = (statusToSet == "MASTERED")
                val topicRevisionToSet = if (statusToSet == "BACKLOG") {
                    0
                } else {
                    topic.revisionCount
                }
                
                if (topicCompleted && !topic.completed) {
                    change++
                } else if (!topicCompleted && topic.completed) {
                    change--
                }
                
                repository.updateTopic(topic.copy(status = statusToSet, completed = topicCompleted, revisionCount = topicRevisionToSet))
            }
            logTodayActivityChange(change)
            exportSubjectToFiles(chapter.subjectId)
        }
    }

    fun incrementChapterRevision(chapter: Chapter) {
        viewModelScope.launch {
            val newRev = chapter.revisionCount + 1
            repository.updateChapter(chapter.copy(revisionCount = newRev))
            
            // Bidirectional: increment all topics inside this chapter and mark as completed
            val topicsOfChapter = repository.getTopicsForChapterSync(chapter.id)
            var change = 0
            topicsOfChapter.forEach { topic ->
                if (!topic.completed) {
                    change++
                }
                repository.updateTopic(topic.copy(revisionCount = topic.revisionCount + 1, completed = true))
            }
            logTodayActivityChange(change)
            exportSubjectToFiles(chapter.subjectId)
        }
    }

    fun deleteChapter(chapter: Chapter) {
        viewModelScope.launch {
            repository.deleteChapter(chapter)
            if (_selectedChapterId.value == chapter.id) {
                _selectedChapterId.value = null
            }
            exportSubjectToFiles(chapter.subjectId)
        }
    }

    // ACTIONS: TOPICS
    fun addTopic(chapterId: Int, name: String) {
        viewModelScope.launch {
            repository.insertTopic(Topic(chapterId = chapterId, name = name, completed = false, revisionCount = 0, status = "NOT_STARTED"))
            updateChapterStatusBasedOnTopics(chapterId)
            val chapter = repository.getChapterById(chapterId)
            if (chapter != null) {
                exportSubjectToFiles(chapter.subjectId)
            }
        }
    }

    fun toggleTopicCompleted(topic: Topic) {
        viewModelScope.launch {
            val newlyCompleted = !topic.completed
            val newStatus = if (newlyCompleted) {
                if (topic.status == "NOT_STARTED") "IN_PROGRESS" else topic.status
            } else {
                if (topic.status == "MASTERED") "IN_PROGRESS" else topic.status
            }
            repository.updateTopic(topic.copy(completed = newlyCompleted, status = newStatus))
            updateChapterStatusBasedOnTopics(topic.chapterId)
            
            val change = if (newlyCompleted) 1 else -1
            logTodayActivityChange(change)
            
            val chapter = repository.getChapterById(topic.chapterId)
            if (chapter != null) {
                exportSubjectToFiles(chapter.subjectId)
            }
        }
    }

    fun markTopicCompleted(topicId: Int, completed: Boolean) {
        viewModelScope.launch {
            val topic = topics.value.firstOrNull { it.id == topicId } ?: return@launch
            if (topic.completed == completed) return@launch
            val newStatus = if (completed) {
                if (topic.status == "NOT_STARTED") "IN_PROGRESS" else topic.status
            } else {
                if (topic.status == "MASTERED") "IN_PROGRESS" else topic.status
            }
            repository.updateTopic(topic.copy(completed = completed, status = newStatus))
            updateChapterStatusBasedOnTopics(topic.chapterId)
            
            val change = if (completed) 1 else -1
            logTodayActivityChange(change)
            
            val chapter = repository.getChapterById(topic.chapterId)
            if (chapter != null) {
                exportSubjectToFiles(chapter.subjectId)
            }
        }
    }

    fun markTopicBacklog(topicId: Int, backlog: Boolean) {
        viewModelScope.launch {
            val topic = topics.value.firstOrNull { it.id == topicId } ?: return@launch
            val newStatus = if (backlog) "BACKLOG" else "NOT_STARTED"
            val wasCompleted = topic.completed
            val completed = if (backlog) false else topic.completed
            repository.updateTopic(topic.copy(completed = completed, status = newStatus))
            updateChapterStatusBasedOnTopics(topic.chapterId)
            
            if (wasCompleted && !completed) {
                logTodayActivityChange(-1)
            }
            
            val chapter = repository.getChapterById(topic.chapterId)
            if (chapter != null) {
                exportSubjectToFiles(chapter.subjectId)
            }
        }
    }

    fun updateTopicStatus(topic: Topic, newStatus: String) {
        viewModelScope.launch {
            val statusToSet = if (topic.status == newStatus) "NOT_STARTED" else newStatus
            val completed = (statusToSet == "MASTERED")
            val revisionCountToSet = if (statusToSet == "BACKLOG") {
                0
            } else {
                topic.revisionCount
            }
            
            val wasCompleted = topic.completed || topic.status == "MASTERED"
            val isCompleted = completed
            
            repository.updateTopic(topic.copy(status = statusToSet, completed = completed, revisionCount = revisionCountToSet))
            updateChapterStatusBasedOnTopics(topic.chapterId)
            
            val change = if (isCompleted && !wasCompleted) {
                1
            } else if (!isCompleted && wasCompleted) {
                -1
            } else {
                0
            }
            logTodayActivityChange(change)
            
            val chapter = repository.getChapterById(topic.chapterId)
            if (chapter != null) {
                exportSubjectToFiles(chapter.subjectId)
            }
        }
    }

    fun incrementTopicRevision(topic: Topic) {
        viewModelScope.launch {
            val change = if (!topic.completed) 1 else 0
            repository.updateTopic(topic.copy(revisionCount = topic.revisionCount + 1, completed = true))
            updateChapterStatusBasedOnTopics(topic.chapterId)
            
            logTodayActivityChange(change)
            
            val chapter = repository.getChapterById(topic.chapterId)
            if (chapter != null) {
                exportSubjectToFiles(chapter.subjectId)
            }
        }
    }

    fun deleteTopic(topic: Topic) {
        viewModelScope.launch {
            repository.deleteTopic(topic)
            updateChapterStatusBasedOnTopics(topic.chapterId)
            if (topic.completed) {
                logTodayActivityChange(-1)
            }
            val chapter = repository.getChapterById(topic.chapterId)
            if (chapter != null) {
                exportSubjectToFiles(chapter.subjectId)
            }
        }
    }

    private suspend fun logTodayActivityChange(change: Int) {
        if (change == 0) return
        try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val todayStr = sdf.format(Date())
            val currentDay = repository.getStudyDay(todayStr)
            val currentCount = currentDay?.notes?.toIntOrNull() ?: 0
            
            val newCount = (currentCount + change).coerceAtLeast(0)
            val studied = newCount > 0
            repository.setStudyDay(todayStr, studied, newCount.toString())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // PRIVATE HELPERS FOR SYNCING
    private suspend fun updateChapterStatusBasedOnTopics(chapterId: Int) {
        val chapter = repository.getChapterById(chapterId) ?: return
        val topicsOfChapter = repository.getTopicsForChapterSync(chapterId)
        if (topicsOfChapter.isEmpty()) return

        val allCompleted = topicsOfChapter.all { it.completed }
        val anyBacklog = topicsOfChapter.any { it.status == "BACKLOG" }
        val anyCompletedOrStudying = topicsOfChapter.any { it.completed || it.status == "REVISION" || it.status == "BACKLOG" || it.status == "MASTERED" }

        val currentStatus = chapter.status
        val newStatus = when {
            anyBacklog -> "BACKLOG"
            allCompleted -> {
                if (currentStatus == "MASTERED") "MASTERED" else "IN_PROGRESS"
            }
            anyCompletedOrStudying -> {
                if (currentStatus == "NOT_STARTED" || currentStatus == "MASTERED") "IN_PROGRESS" else currentStatus
            }
            else -> currentStatus
        }

        if (newStatus != currentStatus) {
            val chRevisionCount = if (newStatus == "BACKLOG") 0 else chapter.revisionCount
            repository.updateChapter(chapter.copy(status = newStatus, revisionCount = chRevisionCount))
        }
    }

    // ACTIONS: STUDY DAYS
    fun logStudyState(date: String, studied: Boolean, notes: String = "") {
        viewModelScope.launch {
            repository.setStudyDay(date, studied, notes)
        }
    }

    suspend fun exportProgressBackup(): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val root = org.json.JSONObject()
        root.put("backupVersion", 1)
        root.put("backupTime", System.currentTimeMillis())

        val subjectsArr = org.json.JSONArray()
        val allSubjectsList = repository.getAllSubjectsSync()
        val allChaptersList = repository.getAllChaptersSync()
        val allTopicsList = repository.getAllTopicsSync()

        for (subj in allSubjectsList) {
            val subjObj = org.json.JSONObject()
            subjObj.put("name", subj.name)
            subjObj.put("code", subj.code)
            subjObj.put("description", subj.description)
            subjObj.put("category", subj.category)

            val chaptersArr = org.json.JSONArray()
            val mChapters = allChaptersList.filter { it.subjectId == subj.id }
            for (chap in mChapters) {
                val chapObj = org.json.JSONObject()
                chapObj.put("name", chap.name)
                chapObj.put("status", chap.status)
                chapObj.put("revisionCount", chap.revisionCount)

                val topicsArr = org.json.JSONArray()
                val mTopics = allTopicsList.filter { it.chapterId == chap.id }
                for (top in mTopics) {
                    val topObj = org.json.JSONObject()
                    topObj.put("name", top.name)
                    topObj.put("completed", top.completed)
                    topObj.put("status", top.status)
                    topObj.put("revisionCount", top.revisionCount)
                    topicsArr.put(topObj)
                }
                chapObj.put("topics", topicsArr)
                chaptersArr.put(chapObj)
            }
            subjObj.put("chapters", chaptersArr)
            subjectsArr.put(subjObj)
        }
        root.put("subjects", subjectsArr)

        val studyDaysArr = org.json.JSONArray()
        val allStudyDaysList = repository.getAllStudyDaysSync()
        for (day in allStudyDaysList) {
            val dayObj = org.json.JSONObject()
            dayObj.put("date", day.date)
            dayObj.put("studied", day.studied)
            dayObj.put("notes", day.notes)
            studyDaysArr.put(dayObj)
        }
        root.put("studyDays", studyDaysArr)

        root.toString(4)
    }

    private suspend fun insertSingleSubjectFromJson(subjObj: org.json.JSONObject) {
        val subjName = when {
            subjObj.has("name") -> subjObj.getString("name")
            subjObj.has("subject") -> subjObj.getString("subject")
            subjObj.has("title") -> subjObj.getString("title")
            subjObj.has("book") -> subjObj.getString("book")
            else -> "Imported Book"
        }
        val subjCode = when {
            subjObj.has("code") -> subjObj.getString("code")
            subjObj.has("subjectCode") -> subjObj.getString("subjectCode")
            else -> ""
        }
        val subjDesc = when {
            subjObj.has("description") -> subjObj.getString("description")
            subjObj.has("desc") -> subjObj.getString("desc")
            else -> ""
        }
        val subjCat = when {
            subjObj.has("category") -> subjObj.getString("category")
            subjObj.has("cat") -> subjObj.getString("cat")
            else -> "11th"
        }

        // Overwrite if subject with the same name exists
        val existing = repository.getAllSubjectsSync().find { it.name.trim().lowercase() == subjName.trim().lowercase() }
        if (existing != null) {
            repository.deleteSubject(existing)
        }

        val subjId = repository.insertSubject(
            Subject(
                name = subjName,
                code = subjCode,
                description = subjDesc,
                category = subjCat
            )
        ).toInt()

        // Create temporary simple subject profile for cache alignment
        try {
            val simpleSubObj = JsonSubject(
                name = subjName,
                code = subjCode,
                description = subjDesc,
                features = emptyMap(),
                chapters = emptyList(),
                category = subjCat
            )
            val simpleJsonStr = PresetSyllabusLoader.serializeSubjectToJson(simpleSubObj)
            PresetSyllabusLoader.saveJsonToInternalStorage(context, subjName, simpleJsonStr)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val chaptersArr = when {
            subjObj.has("chapters") -> subjObj.optJSONArray("chapters")
            subjObj.has("classes") -> subjObj.optJSONArray("classes")
            subjObj.has("lectures") -> subjObj.optJSONArray("lectures")
            subjObj.has("units") -> subjObj.optJSONArray("units")
            else -> null
        } ?: org.json.JSONArray()

        for (j in 0 until chaptersArr.length()) {
            val chapObj = chaptersArr.getJSONObject(j)
            val chapName = when {
                chapObj.has("name") -> chapObj.getString("name")
                chapObj.has("chapterName") -> chapObj.getString("chapterName")
                chapObj.has("title") -> chapObj.getString("title")
                else -> "Chapter ${j + 1}"
            }
            val chapStatus = when {
                chapObj.has("status") -> chapObj.getString("status")
                else -> "NOT_STARTED"
            }
            val chapRev = when {
                chapObj.has("revisionCount") -> chapObj.optInt("revisionCount", 0)
                chapObj.has("revisions") -> chapObj.optInt("revisions", 0)
                else -> 0
            }

            val chapId = repository.insertChapter(
                Chapter(
                    subjectId = subjId,
                    name = chapName,
                    status = chapStatus,
                    revisionCount = chapRev
                )
            ).toInt()

            val topicsArr = when {
                chapObj.has("topics") -> chapObj.optJSONArray("topics")
                chapObj.has("tasks") -> chapObj.optJSONArray("tasks")
                chapObj.has("subtopics") -> chapObj.optJSONArray("subtopics")
                chapObj.has("sections") -> chapObj.optJSONArray("sections")
                else -> null
            } ?: org.json.JSONArray()

            for (k in 0 until topicsArr.length()) {
                val topObj = topicsArr.getJSONObject(k)
                val topName = when {
                    topObj.has("name") -> topObj.getString("name")
                    topObj.has("topicName") -> topObj.getString("topicName")
                    topObj.has("title") -> topObj.getString("title")
                    else -> "Topic ${k + 1}"
                }
                val topCompleted = when {
                    topObj.has("completed") -> topObj.optBoolean("completed", false)
                    topObj.has("done") -> topObj.optBoolean("done", false)
                    topObj.has("isCompleted") -> topObj.optBoolean("isCompleted", false)
                    topObj.has("finished") -> topObj.optBoolean("finished", false)
                    else -> false
                }
                val topStatus = when {
                    topObj.has("status") -> topObj.getString("status")
                    else -> "NOT_STARTED"
                }
                val topRev = when {
                    topObj.has("revisionCount") -> topObj.optInt("revisionCount", 0)
                    topObj.has("revisions") -> topObj.optInt("revisions", 0)
                    else -> 0
                }

                repository.insertTopic(
                    Topic(
                        chapterId = chapId,
                        name = topName,
                        completed = topCompleted,
                        revisionCount = topRev,
                        status = topStatus
                    )
                )
            }
        }

        // Export back to raw JSON format files so syncing works perfectly
        exportSubjectToFilesSuspend(subjId, shouldReload = false)
    }

    suspend fun importProgressBackup(backupJsonString: String): Boolean {
        _importProgress.value = 0.0f
        _importStatus.value = "Preparing backup restoration..."
        val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val trimmed = backupJsonString.trim()
                if (trimmed.startsWith("[")) {
                    // Root is a JSON Array of Subjects
                    val rootArr = org.json.JSONArray(trimmed)
                    val total = rootArr.length()
                    for (i in 0 until total) {
                        _importProgress.value = (i.toFloat() / total) * 0.4f
                        val subjObj = rootArr.getJSONObject(i)
                        _importStatus.value = "Restoring subject [${i+1}/$total]: ${subjObj.optString("name", "Subject")}"
                        insertSingleSubjectFromJson(subjObj)
                    }
                } else {
                    // Root is a JSON Object
                    val root = org.json.JSONObject(trimmed)
                    if (root.has("subjects")) {
                        // 1. Full system backup format
                        val subjectsArr = root.optJSONArray("subjects") ?: org.json.JSONArray()
                        val studyDaysArr = root.optJSONArray("studyDays") ?: org.json.JSONArray()

                        // Wipe entire database for full system restore
                        _importStatus.value = "Cleaning database for clean restore..."
                        _importProgress.value = 0.1f
                        val existingSubjects = repository.getAllSubjectsSync()
                        existingSubjects.forEach {
                            repository.deleteSubject(it)
                        }
                        val existingStudyDays = repository.getAllStudyDaysSync()
                        existingStudyDays.forEach {
                            repository.setStudyDay(it.date, false, "")
                        }

                        // Insert subjects
                        val totalSub = subjectsArr.length()
                        for (i in 0 until totalSub) {
                            _importProgress.value = 0.1f + (i.toFloat() / totalSub) * 0.4f
                            val subjObj = subjectsArr.getJSONObject(i)
                            _importStatus.value = "Restoring subject [${i+1}/$totalSub]: ${subjObj.optString("name", "Subject")}"
                            insertSingleSubjectFromJson(subjObj)
                        }

                        // Insert study days
                        val totalDays = studyDaysArr.length()
                        for (i in 0 until totalDays) {
                            val dayObj = studyDaysArr.getJSONObject(i)
                            val date = dayObj.getString("date")
                            val studied = dayObj.getBoolean("studied")
                            val notes = dayObj.optString("notes", "")
                            _importStatus.value = "Restoring study log: $date"
                            repository.setStudyDay(date, studied, notes)
                        }
                    } else if (root.has("name") || root.has("subject") || root.has("title") || root.has("book")) {
                        // 2. Single subject format
                        insertSingleSubjectFromJson(root)
                    } else {
                        // Unknown format
                        _importProgress.value = null
                        return@withContext false
                    }
                }

                // Force full reload and sync of JSON representations
                _importProgress.value = 0.6f
                _importStatus.value = "Synchronizing database tracks..."
                try {
                    repository.syncDatabaseWithJsons(context) { p, s ->
                        _importProgress.value = 0.6f + (p * 0.35f)
                        _importStatus.value = s
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                _importProgress.value = 0.95f
                _importStatus.value = "Reloading syllabus tracks..."
                reloadJsonSubjects()
                _importProgress.value = 1.0f
                _importStatus.value = "Successfully restored backup progress!"
                kotlinx.coroutines.delay(1000)
                _importProgress.value = null
                true
            } catch (e: Exception) {
                e.printStackTrace()
                _importProgress.value = null
                false
            }
        }
        return result
    }

    // --- FIREBASE BRIDGE METHODS & FIELDS ---
    private val _lastSyncTime = MutableStateFlow<Long?>(
        if (context.getSharedPreferences("firebase_credentials_prefs", android.content.Context.MODE_PRIVATE).contains("lastSyncTime"))
            context.getSharedPreferences("firebase_credentials_prefs", android.content.Context.MODE_PRIVATE).getLong("lastSyncTime", 0L)
        else null
    )
    val lastSyncTime: StateFlow<Long?> = _lastSyncTime.asStateFlow()

    fun updateLastSyncTime(timestamp: Long) {
        _lastSyncTime.value = timestamp
        context.getSharedPreferences("firebase_credentials_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .putLong("lastSyncTime", timestamp)
            .apply()
    }

    val firebaseUser = com.example.data.FirebaseManager.currentUser
    val firebaseIsLoading = com.example.data.FirebaseManager.isLoading
    val firebaseError = com.example.data.FirebaseManager.error
    
    private val _isFirebaseReady = MutableStateFlow(com.example.data.FirebaseManager.isReady)
    val isFirebaseReady: StateFlow<Boolean> = _isFirebaseReady.asStateFlow()

    fun triggerFirebaseConfigUpdate() {
        _isFirebaseReady.value = com.example.data.FirebaseManager.isReady
    }

    fun configureFirebaseProgrammatically(apiKey: String, projectId: String, appId: String): Boolean {
        val success = com.example.data.FirebaseManager.initializeWithCredentials(context, apiKey, projectId, appId)
        triggerFirebaseConfigUpdate()
        return success
    }

    fun firebaseClearError() {
        com.example.data.FirebaseManager.clearError()
    }

    fun firebaseSignUp(email: String, password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val user = com.example.data.FirebaseManager.signUp(email, password)
            onResult(user != null)
        }
    }

    fun firebaseSignIn(email: String, password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val user = com.example.data.FirebaseManager.signIn(email, password)
            onResult(user != null)
        }
    }

    fun firebaseSignInAnonymously(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val user = com.example.data.FirebaseManager.signInAnonymously()
            onResult(user != null)
        }
    }

    fun firebaseSignInWithGoogle(activity: android.app.Activity, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val user = com.example.data.FirebaseManager.signInWithGoogleProvider(activity)
            if (user != null) {
                updateLastSyncTime(System.currentTimeMillis())
                // Automatically restore syllabus and tasks if cloud backup is present
                restoreProgressFromFirestore { restored ->
                    android.util.Log.d("StudyViewModel", "Google Sign-In automatic progress restore successful: $restored")
                }
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun firebaseSignInWithGoogle(email: String, displayName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val user = com.example.data.FirebaseManager.signInWithGoogleCredential(email, displayName)
            if (user != null) {
                val prefs = context.getSharedPreferences("firebase_credentials_prefs", android.content.Context.MODE_PRIVATE)
                val currentSet = prefs.getStringSet("google_saved_accounts_list", emptySet())?.toMutableSet() ?: mutableSetOf()
                currentSet.add("$email|$displayName")
                prefs.edit()
                    .putString("last_google_email", email)
                    .putString("last_google_name", displayName)
                    .putStringSet("google_saved_accounts_list", currentSet)
                    .apply()
                updateLastSyncTime(System.currentTimeMillis())
                // Automatically restore syllabus and tasks if cloud backup is present
                restoreProgressFromFirestore { restored ->
                    android.util.Log.d("StudyViewModel", "Google Sign-In credential automatic progress restore: $restored")
                }
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun firebaseSignOut() {
        com.example.data.FirebaseManager.signOut()
    }

    fun backupProgressToFirestore(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val backupJson = exportProgressBackup()
            
            val totalStudied = totalStudiedDays.value
            val streak = currentStreak.value
            val progressVal = syllabusProgress.value
            val subjsCount = subjects.value.size
            val chsCount = chapters.value.size
            val chsMastered = chapters.value.count { it.status == "MASTERED" }

            val meta = mapOf(
                "totalStudiedDays" to totalStudied,
                "currentStreak" to streak,
                "syllabusProgress" to progressVal.toDouble(),
                "subjectsCount" to subjsCount,
                "chaptersCount" to chsCount,
                "chaptersMastered" to chsMastered,
                "lastSyncTime" to System.currentTimeMillis()
            )

            val success = com.example.data.FirebaseManager.backupData(backupJson, meta)
            if (success) {
                updateLastSyncTime(System.currentTimeMillis())
            }
            onResult(success)
        }
    }

    fun restoreProgressFromFirestore(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val backupJson = com.example.data.FirebaseManager.restoreData()
            if (backupJson != null) {
                val success = importProgressBackup(backupJson)
                if (success) {
                    updateLastSyncTime(System.currentTimeMillis())
                }
                onResult(success)
            } else {
                onResult(false)
            }
        }
    }
}

class StudyViewModelFactory(private val repository: StudyRepository, private val context: android.content.Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StudyViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return StudyViewModel(repository, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
