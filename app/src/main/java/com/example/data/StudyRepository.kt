package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class StudyRepository(private val database: StudyDatabase) {

    private val syncMutex = Mutex()

    private val subjectDao = database.subjectDao()
    private val chapterDao = database.chapterDao()
    private val topicDao = database.topicDao()
    private val studyDayDao = database.studyDayDao()

    // Flow Outputs
    val allSubjects: Flow<List<Subject>> = subjectDao.getAllSubjects()
    val allChapters: Flow<List<Chapter>> = chapterDao.getAllChapters()
    val allTopics: Flow<List<Topic>> = topicDao.getAllTopics()
    val allStudyDays: Flow<List<StudyDay>> = studyDayDao.getAllStudyDays()

    suspend fun getAllSubjectsSync(): List<Subject> {
        return subjectDao.getAllSubjectsSync()
    }

    suspend fun getAllChaptersSync(): List<Chapter> {
        return chapterDao.getAllChaptersSync()
    }

    suspend fun getAllTopicsSync(): List<Topic> {
        return topicDao.getAllTopicsSync()
    }

    suspend fun getAllStudyDaysSync(): List<StudyDay> {
        return studyDayDao.getAllStudyDaysSync()
    }

    fun getChaptersForSubject(subjectId: Int): Flow<List<Chapter>> {
        return chapterDao.getChaptersForSubject(subjectId)
    }

    fun getTopicsForChapter(chapterId: Int): Flow<List<Topic>> {
        return topicDao.getTopicsForChapter(chapterId)
    }

    // Insert Actions
    suspend fun insertSubject(subject: Subject): Long {
        return subjectDao.insertSubject(subject)
    }

    suspend fun updateSubject(subject: Subject) {
        subjectDao.updateSubject(subject)
    }

    suspend fun deleteSubject(subject: Subject) {
        subjectDao.deleteSubject(subject)
    }

    suspend fun insertChapter(chapter: Chapter): Long {
        return chapterDao.insertChapter(chapter)
    }

    suspend fun updateChapter(chapter: Chapter) {
        chapterDao.updateChapter(chapter)
    }

    suspend fun deleteChapter(chapter: Chapter) {
        chapterDao.deleteChapter(chapter)
    }

    suspend fun getChapterById(id: Int): Chapter? {
        return chapterDao.getChapterById(id)
    }

    suspend fun getSubjectById(id: Int): Subject? {
        return subjectDao.getSubjectById(id)
    }

    suspend fun getTopicsForChapterSync(chapterId: Int): List<Topic> {
        return topicDao.getTopicsForChapterSync(chapterId)
    }

    suspend fun getChaptersForSubjectSync(subjectId: Int): List<Chapter> {
        return chapterDao.getChaptersForSubjectSync(subjectId)
    }

    suspend fun insertTopic(topic: Topic): Long {
        return topicDao.insertTopic(topic)
    }

    suspend fun updateTopic(topic: Topic) {
        topicDao.updateTopic(topic)
    }

    suspend fun deleteTopic(topic: Topic) {
        topicDao.deleteTopic(topic)
    }

    suspend fun getStudyDay(date: String): StudyDay? {
        return studyDayDao.getStudyDay(date)
    }

    suspend fun setStudyDay(date: String, studied: Boolean, notes: String = "") {
        if (!studied && notes.isEmpty()) {
            studyDayDao.deleteStudyDay(date)
        } else {
            studyDayDao.insertStudyDay(StudyDay(date, studied, notes))
        }
    }

    // Synchronize database with the assets and internal storage JSON files
    suspend fun syncDatabaseWithJsons(context: android.content.Context, onProgress: ((Float, String) -> Unit)? = null) {
        syncMutex.withLock {
            try {
                onProgress?.invoke(0.05f, "Finding preset files...")
                val presets = PresetSyllabusLoader.loadAllPresetSubjects(context)
                val existingSubjects = getAllSubjectsSync()
                val existingNames = existingSubjects.map { it.name }.toSet()
                val presetNames = presets.map { it.name }.toSet()

                onProgress?.invoke(0.12f, "Cleaning up obsolete records...")
                // 1. Delete subjects from DB if they have no corresponding JSON file
                existingSubjects.forEach { dbSubject ->
                    if (!presetNames.contains(dbSubject.name)) {
                        deleteSubject(dbSubject)
                    }
                }

                // 2. Insert or update parsed JSON books
                val totalPresets = presets.size
                presets.forEachIndexed { presetIndex, jsonSubject ->
                    val category = jsonSubject.category
                    val baseProgress = 0.15f + (presetIndex.toFloat() / totalPresets) * 0.80f
                    val bookTitle = jsonSubject.name
                    onProgress?.invoke(baseProgress, "Syncing book [${presetIndex + 1}/$totalPresets]: $bookTitle")

                    val dbSubject = existingSubjects.firstOrNull { it.name == jsonSubject.name }
                    val subjectId = if (dbSubject == null) {
                        insertSubject(
                            Subject(
                                name = jsonSubject.name,
                                code = jsonSubject.code,
                                description = jsonSubject.description,
                                category = category
                            )
                        ).toInt()
                    } else {
                        // Update meta fields if changed in JSON file
                        if (dbSubject.code != jsonSubject.code || dbSubject.description != jsonSubject.description || dbSubject.category != category) {
                            updateSubject(dbSubject.copy(code = jsonSubject.code, description = jsonSubject.description, category = category))
                        }
                        dbSubject.id
                    }

                    // Sync chapters for this subject
                    val dbChapters = getChaptersForSubjectSync(subjectId)
                    val jsonChapterNames = jsonSubject.chapters.map { it.name }.toSet()

                    // Delete chapters no longer in JSON
                    dbChapters.forEach { dbChapter ->
                        if (!jsonChapterNames.contains(dbChapter.name)) {
                            deleteChapter(dbChapter)
                        }
                    }

                    val totalChapters = jsonSubject.chapters.size
                    jsonSubject.chapters.forEachIndexed { chIndex, jsonChapter ->
                        val chProgress = baseProgress + (chIndex.toFloat() / totalChapters) * (0.80f / totalPresets)
                        onProgress?.invoke(chProgress, "Processing [${chIndex + 1}/$totalChapters]: ${jsonChapter.name}")

                        val dbChapter = dbChapters.firstOrNull { it.name == jsonChapter.name }
                        val chapterId = if (dbChapter == null) {
                            insertChapter(
                                Chapter(
                                    subjectId = subjectId,
                                    name = jsonChapter.name,
                                    status = jsonChapter.status,
                                    revisionCount = jsonChapter.revisionCount
                                )
                            ).toInt()
                        } else {
                            if (dbChapter.status != jsonChapter.status || dbChapter.revisionCount != jsonChapter.revisionCount) {
                                updateChapter(dbChapter.copy(status = jsonChapter.status, revisionCount = jsonChapter.revisionCount))
                            }
                            dbChapter.id
                        }

                        // Sync topics for this chapter
                        val dbTopics = getTopicsForChapterSync(chapterId)
                        val jsonTopicNames = jsonChapter.topics.map { it.name }.toSet()

                        // Delete topics not in JSON for this chapter
                        dbTopics.forEach { dbTopic ->
                            if (!jsonTopicNames.contains(dbTopic.name)) {
                                deleteTopic(dbTopic)
                            }
                        }

                        jsonChapter.topics.forEach { jsonTopic ->
                            val isCompleted = jsonTopic.features["completed"] == true || jsonTopic.features["master"] == true
                            val status = when {
                                jsonTopic.features["backlog"] == true -> "BACKLOG"
                                isCompleted -> "MASTERED"
                                else -> "NOT_STARTED"
                            }
                            val dbTopic = dbTopics.firstOrNull { it.name == jsonTopic.name }
                            if (dbTopic == null) {
                                insertTopic(
                                    Topic(
                                        chapterId = chapterId,
                                        name = jsonTopic.name,
                                        completed = isCompleted,
                                        revisionCount = 0,
                                        status = status
                                    )
                                )
                            } else {
                                if (dbTopic.completed != isCompleted || dbTopic.status != status) {
                                    updateTopic(dbTopic.copy(completed = isCompleted, status = status))
                                }
                            }
                        }
                    }
                }
                onProgress?.invoke(1.0f, "Database synchronization complete!")
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
