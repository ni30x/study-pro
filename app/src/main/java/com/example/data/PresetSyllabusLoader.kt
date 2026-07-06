package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class JsonSubject(
    val name: String,
    val code: String,
    val description: String,
    val features: Map<String, Boolean> = emptyMap(),
    val chapters: List<JsonChapter>,
    val category: String = "11th"
)

data class JsonChapter(
    val name: String,
    val status: String,
    val revisionCount: Int,
    val features: Map<String, Boolean> = emptyMap(),
    val topics: List<JsonTopic>
)

data class JsonTopic(
    val name: String,
    val features: Map<String, Boolean> = emptyMap()
)

object PresetSyllabusLoader {

    fun getDeletedFiles(context: Context): Set<String> {
        val prefs = context.getSharedPreferences("deleted_files_prefs", Context.MODE_PRIVATE)
        return prefs.getStringSet("deleted_file_names", emptySet()) ?: emptySet()
    }

    fun addDeletedFile(context: Context, fileName: String) {
        val prefs = context.getSharedPreferences("deleted_files_prefs", Context.MODE_PRIVATE)
        val currentSet = prefs.getStringSet("deleted_file_names", emptySet()) ?: emptySet()
        val newSet = currentSet.toMutableSet()
        newSet.add(fileName)
        prefs.edit().putStringSet("deleted_file_names", newSet).apply()
    }

    fun removeDeletedFile(context: Context, fileName: String) {
        val prefs = context.getSharedPreferences("deleted_files_prefs", Context.MODE_PRIVATE)
        val currentSet = prefs.getStringSet("deleted_file_names", emptySet()) ?: emptySet()
        if (currentSet.contains(fileName)) {
            val newSet = currentSet.toMutableSet()
            newSet.remove(fileName)
            prefs.edit().putStringSet("deleted_file_names", newSet).apply()
        }
    }

    fun deleteRawJsonFile(context: Context, fileName: String): Boolean {
        addDeletedFile(context, fileName)
        var deletedAny = false
        val folders = listOf("Tasks", "task")
        for (folder in folders) {
            try {
                val dir = File(context.filesDir, folder)
                if (dir.exists() && dir.isDirectory) {
                    val file = File(dir, fileName)
                    if (file.exists() && file.isFile) {
                        if (file.delete()) {
                            deletedAny = true
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return true
    }
    
    /**
     * Loads and parses all JSON files from both the "Tasks" / "task" assets directories
     * and the internal files "Tasks" / "task" directories.
     */
    fun loadAllPresetSubjects(context: Context): List<JsonSubject> {
        val subjectsList = mutableListOf<JsonSubject>()
        val folders = listOf("Tasks", "task")
        val deletedSet = getDeletedFiles(context)
        
        // 1. Load from internal files storage (filesDir/Tasks and filesDir/task)
        for (folder in folders) {
            try {
                val tasksDir = File(context.filesDir, folder)
                if (tasksDir.exists() && tasksDir.isDirectory) {
                    val files = tasksDir.listFiles()
                    if (files != null) {
                        for (file in files) {
                            if (file.isFile && file.name.endsWith(".json")) {
                                if (deletedSet.contains(file.name)) continue
                                val rawJson = file.readText(Charsets.UTF_8)
                                val parsed = parseSingleSubjectJson(rawJson)
                                if (parsed != null) {
                                    if (subjectsList.none { it.name == parsed.name }) {
                                        subjectsList.add(parsed)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        // 2. Load from assets/Tasks and assets/task
        for (folder in folders) {
            try {
                val fileNames = context.assets.list(folder) ?: emptyArray()
                for (fileName in fileNames) {
                    if (fileName.endsWith(".json")) {
                        if (deletedSet.contains(fileName)) continue
                        val rawJson = loadJsonFromAssets(context, folder, fileName)
                        val parsed = parseSingleSubjectJson(rawJson)
                        if (parsed != null) {
                            if (subjectsList.none { it.name == parsed.name }) {
                                subjectsList.add(parsed)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // Ignore or log error
            }
        }
        
        return subjectsList
    }

    /**
     * Writes imported JSON to internal files location "task/<sanitized_name>.json"
     */
    fun saveJsonToInternalStorage(context: Context, name: String, jsonString: String): Boolean {
        return try {
            val folders = listOf("Tasks", "task")
            val sanitized = name.replace(Regex("[^a-zA-Z0-9_.-]"), "_")
            removeDeletedFile(context, "$sanitized.json")
            for (folder in folders) {
                val tasksDir = File(context.filesDir, folder)
                if (!tasksDir.exists()) {
                    tasksDir.mkdirs()
                }
                val file = File(tasksDir, "$sanitized.json")
                file.writeText(jsonString, Charsets.UTF_8)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Overwrites or creates a raw task JSON file in internal space inside both folders to ensure consistency.
     */
    fun saveRawJsonFile(context: Context, fileName: String, jsonString: String): Boolean {
        return try {
            removeDeletedFile(context, fileName)
            val folders = listOf("Tasks", "task")
            for (folder in folders) {
                val dir = File(context.filesDir, folder)
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                val file = File(dir, fileName)
                file.writeText(jsonString, Charsets.UTF_8)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Serializes a JsonSubject back into standardized JSON text format.
     */
    fun serializeSubjectToJson(subject: JsonSubject): String {
        val root = JSONObject()
        root.put("name", subject.name)
        root.put("code", subject.code)
        root.put("description", subject.description)
        root.put("category", subject.category)
        
        val featuresObj = JSONObject()
        subject.features.forEach { (k, v) -> featuresObj.put(k, v) }
        root.put("features", featuresObj)
        
        val chaptersArr = JSONArray()
        subject.chapters.forEach { chapter ->
            val chObj = JSONObject()
            chObj.put("name", chapter.name)
            chObj.put("status", chapter.status)
            chObj.put("revisionCount", chapter.revisionCount)
            
            val chFeaturesObj = JSONObject()
            chapter.features.forEach { (k, v) -> chFeaturesObj.put(k, v) }
            chObj.put("features", chFeaturesObj)
            
            val topicsArr = JSONArray()
            chapter.topics.forEach { topic ->
                val topicObj = JSONObject()
                topicObj.put("name", topic.name)
                val topicFeaturesObj = JSONObject()
                topic.features.forEach { (k, v) -> topicFeaturesObj.put(k, v) }
                topicObj.put("features", topicFeaturesObj)
                topicsArr.put(topicObj)
            }
            chObj.put("topics", topicsArr)
            chaptersArr.put(chObj)
        }
        root.put("chapters", chaptersArr)
        return root.toString(2)
    }

    /**
     * Backward-compatible helper to load JSON string from default Assets folder (Tasks).
     */
    fun loadJsonFromAssets(context: Context, fileName: String): String {
        return loadJsonFromAssets(context, "Tasks", fileName)
    }

    /**
     * Helper to load JSON string from Assets under specific folder name.
     */
    fun loadJsonFromAssets(context: Context, folder: String, fileName: String): String {
        return try {
            context.assets.open("$folder/$fileName").use { inputStream ->
                val size = inputStream.available()
                val buffer = ByteArray(size)
                inputStream.read(buffer)
                String(buffer, Charsets.UTF_8)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            "{}"
        }
    }

    /**
     * Loads a specific JSON file under "Tasks" or "task" folder (checking assets first, then internal files).
     */
    fun loadJsonFromTaskFile(context: Context, fileName: String): String {
        val folders = listOf("Tasks", "task")
        // Try internal files first
        for (folder in folders) {
            try {
                val tasksDir = File(context.filesDir, folder)
                val file = File(tasksDir, fileName)
                if (file.exists() && file.isFile) {
                    return file.readText(Charsets.UTF_8)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        // Try assets
        for (folder in folders) {
            try {
                context.assets.open("$folder/$fileName").close()
                return loadJsonFromAssets(context, folder, fileName)
            } catch (e: Exception) {
                // Ignore and continue
            }
        }
        return "{}"
    }

    /**
     * Returns a sorted list of all task JSON file names from both assets and internal files.
     */
    fun getTaskFileNames(context: Context): List<String> {
        val deletedSet = getDeletedFiles(context)
        val namesSet = mutableSetOf<String>()
        val folders = listOf("Tasks", "task")
        for (folder in folders) {
            try {
                val list = context.assets.list(folder) ?: emptyArray()
                namesSet.addAll(list.filter { it.endsWith(".json") && !deletedSet.contains(it) })
            } catch (e: Exception) {
                // Ignore
            }
            try {
                val tasksDir = File(context.filesDir, folder)
                if (tasksDir.exists() && tasksDir.isDirectory) {
                    val files = tasksDir.listFiles() ?: emptyArray()
                    namesSet.addAll(files.filter { it.isFile && it.name.endsWith(".json") && !deletedSet.contains(it.name) }.map { it.name })
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return namesSet.sorted()
    }

    /**
     * Parses features JSON block.
     */
    private fun parseFeatures(jsonObj: JSONObject, alternativeKey: String = "features"): Map<String, Boolean> {
        val map = mutableMapOf<String, Boolean>()
        val featuresObj = jsonObj.optJSONObject(alternativeKey) ?: jsonObj.optJSONObject("features")
        if (featuresObj != null) {
            val keys = featuresObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                map[key] = featuresObj.optBoolean(key, true)
            }
        }
        return map
    }

    /**
     * Parses a single Subject JSON object, supporting nested features dynamic trees.
     */
    fun parseSingleSubjectJson(jsonString: String): JsonSubject? {
        try {
            val subObj = JSONObject(jsonString)
            val chaptersList = mutableListOf<JsonChapter>()
            
            // Map Atomic Habits specific keys or standard keys
            val bookName = subObj.optString("bookName", subObj.optString("name", ""))
            if (bookName.isEmpty()) return null
            
            val shortName = subObj.optString("shortName", subObj.optString("code", ""))
            val description = subObj.optString("description", "")
            val parsedCategory = subObj.optString("category", "").ifBlank {
                when (bookName) {
                    "Artificial Intelligence" -> "11th"
                    "Cloud Architecture & Deploys" -> "12th"
                    "Next-Gen Data Science" -> "JEE"
                    "Full-Stack Web Engineering" -> "11th"
                    else -> "11th"
                }
            }
            
            val featuresMap = mutableMapOf<String, Boolean>()
            val customGlobal = subObj.optJSONObject("globalFeatures")
            if (customGlobal != null) {
                val backlog = customGlobal.optBoolean("backlog", true)
                val master = customGlobal.optBoolean("master", true)
                val revisionCount = customGlobal.optBoolean("revisionCount", true)
                val deleteAllowance = customGlobal.optBoolean("deleteAllowance", true)
                
                featuresMap["showTopicStatusToggle"] = backlog
                featuresMap["showTopicDoneCheckbox"] = customGlobal.optBoolean("showTopicDoneCheckbox", true)
                featuresMap["showRevisionSection"] = revisionCount
                featuresMap["showRevisionButtons"] = revisionCount
                featuresMap["showDeleteSubjectButton"] = deleteAllowance
                featuresMap["showDeleteChapterButton"] = deleteAllowance
                featuresMap["showDeleteTopicButton"] = deleteAllowance
                
                featuresMap["backlog"] = backlog
                featuresMap["master"] = master
                featuresMap["revisionCount"] = revisionCount
                featuresMap["deleteAllowance"] = deleteAllowance
            } else {
                featuresMap.putAll(parseFeatures(subObj, "features"))
            }
            
            val chaptersArray = subObj.optJSONArray("chapters")
            if (chaptersArray != null) {
                for (j in 0 until chaptersArray.length()) {
                    val chObj = chaptersArray.getJSONObject(j)
                    val jsonTopicsList = mutableListOf<JsonTopic>()
                    
                    val chapterName = chObj.optString("chapterName", chObj.optString("name", ""))
                    
                    val chFeaturesMap = mutableMapOf<String, Boolean>()
                    val cf = chObj.optJSONObject("features")
                    if (cf != null) {
                        val keys = cf.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            chFeaturesMap[key] = cf.optBoolean(key, true)
                        }
                        
                        if (cf.has("backlog")) {
                            val backlog = cf.optBoolean("backlog", true)
                            chFeaturesMap["showTopicStatusToggle"] = backlog
                        }
                        if (cf.has("showTopicDoneCheckbox")) {
                            chFeaturesMap["showTopicDoneCheckbox"] = cf.optBoolean("showTopicDoneCheckbox", true)
                        }
                        if (cf.has("revisionCount")) {
                            val rev = cf.optBoolean("revisionCount", true)
                            chFeaturesMap["showRevisionSection"] = rev
                            chFeaturesMap["showRevisionButtons"] = rev
                        }
                        if (cf.has("deleteAllowance")) {
                            val del = cf.optBoolean("deleteAllowance", true)
                            chFeaturesMap["showDeleteSubjectButton"] = del
                            chFeaturesMap["showDeleteChapterButton"] = del
                            chFeaturesMap["showDeleteTopicButton"] = del
                        }
                    }
                    
                    val topicsArray = chObj.optJSONArray("topics")
                    if (topicsArray != null) {
                        for (k in 0 until topicsArray.length()) {
                            val item = topicsArray.get(k)
                            if (item is JSONObject) {
                                val topicName = item.optString("name", "")
                                val topicFeaturesMap = mutableMapOf<String, Boolean>()
                                val tf = item.optJSONObject("features")
                                if (tf != null) {
                                    val keys = tf.keys()
                                    while (keys.hasNext()) {
                                        val key = keys.next()
                                        topicFeaturesMap[key] = tf.optBoolean(key, true)
                                    }
                                    if (tf.has("backlog")) {
                                        val backlog = tf.optBoolean("backlog", true)
                                        topicFeaturesMap["showTopicStatusToggle"] = backlog
                                    }
                                    if (tf.has("showTopicDoneCheckbox")) {
                                        topicFeaturesMap["showTopicDoneCheckbox"] = tf.optBoolean("showTopicDoneCheckbox", true)
                                    }
                                    if (tf.has("revisionCount")) {
                                        val rev = tf.optBoolean("revisionCount", true)
                                        topicFeaturesMap["showRevisionSection"] = rev
                                        topicFeaturesMap["showRevisionButtons"] = rev
                                    }
                                    if (tf.has("deleteAllowance")) {
                                        val del = tf.optBoolean("deleteAllowance", true)
                                        topicFeaturesMap["showDeleteSubjectButton"] = del
                                        topicFeaturesMap["showDeleteChapterButton"] = del
                                        topicFeaturesMap["showDeleteTopicButton"] = del
                                    }
                                }
                                
                                // Direct mapping of topic progress and status
                                val isComp = item.optBoolean("completed", false) || 
                                             item.optBoolean("done", false) || 
                                             item.optBoolean("isCompleted", false) || 
                                             item.optBoolean("finished", false)
                                if (isComp) {
                                    topicFeaturesMap["completed"] = true
                                    topicFeaturesMap["master"] = true
                                }
                                val statusStr = item.optString("status", "")
                                if (statusStr.isNotEmpty()) {
                                    if (statusStr == "MASTERED" || statusStr == "COMPLETED") {
                                        topicFeaturesMap["completed"] = true
                                        topicFeaturesMap["master"] = true
                                    } else if (statusStr == "BACKLOG") {
                                        topicFeaturesMap["backlog"] = true
                                    }
                                }
                                
                                jsonTopicsList.add(JsonTopic(name = topicName, features = topicFeaturesMap))
                            } else if (item is String) {
                                jsonTopicsList.add(JsonTopic(name = item, features = emptyMap()))
                            }
                        }
                    }
                    
                    chaptersList.add(
                        JsonChapter(
                            name = chapterName,
                            status = chObj.optString("status", "NOT_STARTED"),
                            revisionCount = chObj.optInt("revisionCount", 0),
                            features = chFeaturesMap,
                            topics = jsonTopicsList
                        )
                    )
                }
            }
            
            return JsonSubject(
                name = bookName,
                code = shortName,
                description = description,
                features = featuresMap,
                chapters = chaptersList,
                category = parsedCategory
            )
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    /**
     * Resolves the boolean state of a feature flag across the topic, chapter, subject hierarchical levels.
     */
    fun resolveFeature(
        subject: JsonSubject?,
        chapterName: String?,
        topicName: String?,
        featureKey: String
    ): Boolean {
        if (subject == null) return true
        
        // Helper mapping for featureKeys to support both styles
        val keysToCheck = when (featureKey) {
            "showTopicStatusToggle" -> listOf("showTopicStatusToggle", "backlog")
            "showTopicDoneCheckbox" -> listOf("showTopicDoneCheckbox")
            "showRevisionSection" -> listOf("showRevisionSection", "revisionCount")
            "showRevisionButtons" -> listOf("showRevisionButtons", "revisionCount")
            "showDeleteSubjectButton" -> listOf("showDeleteSubjectButton", "deleteAllowance")
            "showDeleteChapterButton" -> listOf("showDeleteChapterButton", "deleteAllowance")
            "showDeleteTopicButton" -> listOf("showDeleteTopicButton", "deleteAllowance")
            "backlog" -> listOf("backlog", "showTopicStatusToggle")
            "master" -> listOf("master")
            "revisionCount" -> listOf("revisionCount", "showRevisionSection", "showRevisionButtons")
            "deleteAllowance" -> listOf("deleteAllowance", "showDeleteSubjectButton", "showDeleteChapterButton", "showDeleteTopicButton")
            else -> listOf(featureKey)
        }

        // Helper to check if a features map is explicitly disabled
        fun isExplicitlyFalse(features: Map<String, *>): Boolean {
            keysToCheck.forEach { key ->
                if (features.containsKey(key)) {
                    val value = features[key]
                    if (value == false || value?.toString()?.trim()?.lowercase() == "false") {
                        return true
                    }
                }
            }
            return false
        }

        // Helper to check if a features map is explicitly enabled
        fun getExplicitValue(features: Map<String, *>): Boolean? {
            keysToCheck.forEach { key ->
                if (features.containsKey(key)) {
                    val value = features[key]
                    if (value == false || value?.toString()?.trim()?.lowercase() == "false") {
                        return false
                    }
                    if (value == true || value?.toString()?.trim()?.lowercase() == "true") {
                        return true
                    }
                }
            }
            return null
        }

        val chapter = if (chapterName != null) {
            subject.chapters.firstOrNull { it.name.trim().lowercase() == chapterName.trim().lowercase() }
        } else null
        
        val topic = if (chapter != null && topicName != null) {
            chapter.topics.firstOrNull { it.name.trim().lowercase() == topicName.trim().lowercase() }
        } else null

        // 1. If explicitly disabled (false / "false") at ANY of the three levels in hierarchy, return false immediately
        if (topic != null && isExplicitlyFalse(topic.features)) {
            return false
        }
        if (chapter != null && isExplicitlyFalse(chapter.features)) {
            return false
        }
        if (isExplicitlyFalse(subject.features)) {
            return false
        }

        // 2. Otherwise, check for child-to-parent explicit values
        if (topic != null) {
            val v = getExplicitValue(topic.features)
            if (v != null) return v
        }
        if (chapter != null) {
            val v = getExplicitValue(chapter.features)
            if (v != null) return v
        }
        val v = getExplicitValue(subject.features)
        if (v != null) return v

        // 3. Global standard fallback default is true
        return true
    }
}
