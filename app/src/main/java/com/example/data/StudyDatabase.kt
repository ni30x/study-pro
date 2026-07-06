package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- ENTITIES ---

@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val code: String = "",
    val description: String = "",
    val category: String = "11th" // "11th", "12th", "JEE"
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["subjectId"])]
)
data class Chapter(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subjectId: Int,
    val name: String,
    val status: String = "NOT_STARTED", // NOT_STARTED, IN_PROGRESS, MASTERED
    val revisionCount: Int = 0
)

@Entity(
    tableName = "topics",
    foreignKeys = [
        ForeignKey(
            entity = Chapter::class,
            parentColumns = ["id"],
            childColumns = ["chapterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["chapterId"])]
)
data class Topic(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val chapterId: Int,
    val name: String,
    val completed: Boolean = false,
    val revisionCount: Int = 0,
    val status: String = "NOT_STARTED" // "NOT_STARTED", "BACKLOG", "REVISION", "MASTERED"
)

@Entity(tableName = "study_days")
data class StudyDay(
    @PrimaryKey val date: String, // Format: YYYY-MM-DD
    val studied: Boolean,
    val notes: String = ""
)

// --- DAOS ---

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY id ASC")
    fun getAllSubjects(): Flow<List<Subject>>

    @Query("SELECT * FROM subjects ORDER BY id ASC")
    suspend fun getAllSubjectsSync(): List<Subject>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: Subject): Long

    @Update
    suspend fun updateSubject(subject: Subject)

    @Delete
    suspend fun deleteSubject(subject: Subject)

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    suspend fun getSubjectById(id: Int): Subject?
}

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapters ORDER BY id ASC")
    fun getAllChapters(): Flow<List<Chapter>>

    @Query("SELECT * FROM chapters ORDER BY id ASC")
    suspend fun getAllChaptersSync(): List<Chapter>

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId ORDER BY id ASC")
    fun getChaptersForSubject(subjectId: Int): Flow<List<Chapter>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapter(chapter: Chapter): Long

    @Update
    suspend fun updateChapter(chapter: Chapter)

    @Delete
    suspend fun deleteChapter(chapter: Chapter)

    @Query("SELECT * FROM chapters WHERE id = :id LIMIT 1")
    suspend fun getChapterById(id: Int): Chapter?

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId")
    suspend fun getChaptersForSubjectSync(subjectId: Int): List<Chapter>
}

@Dao
interface TopicDao {
    @Query("SELECT * FROM topics ORDER BY id ASC")
    fun getAllTopics(): Flow<List<Topic>>

    @Query("SELECT * FROM topics ORDER BY id ASC")
    suspend fun getAllTopicsSync(): List<Topic>

    @Query("SELECT * FROM topics WHERE chapterId = :chapterId ORDER BY id ASC")
    fun getTopicsForChapter(chapterId: Int): Flow<List<Topic>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopic(topic: Topic): Long

    @Update
    suspend fun updateTopic(topic: Topic)

    @Query("SELECT * FROM topics WHERE chapterId = :chapterId")
    suspend fun getTopicsForChapterSync(chapterId: Int): List<Topic>

    @Delete
    suspend fun deleteTopic(topic: Topic)
}

@Dao
interface StudyDayDao {
    @Query("SELECT * FROM study_days ORDER BY date DESC")
    fun getAllStudyDays(): Flow<List<StudyDay>>

    @Query("SELECT * FROM study_days ORDER BY date DESC")
    suspend fun getAllStudyDaysSync(): List<StudyDay>

    @Query("SELECT * FROM study_days WHERE date = :date LIMIT 1")
    suspend fun getStudyDay(date: String): StudyDay?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyDay(studyDay: StudyDay)

    @Query("DELETE FROM study_days WHERE date = :date")
    suspend fun deleteStudyDay(date: String)
}

// --- DATABASE ---

@Database(
    entities = [Subject::class, Chapter::class, Topic::class, StudyDay::class],
    version = 3,
    exportSchema = false
)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun chapterDao(): ChapterDao
    abstract fun topicDao(): TopicDao
    abstract fun studyDayDao(): StudyDayDao
}
