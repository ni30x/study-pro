package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.StudyDatabase
import com.example.data.StudyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StudyApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob())

    val database by lazy {
        Room.databaseBuilder(
            applicationContext,
            StudyDatabase::class.java,
            "study_prep_tracker_db"
        )
        // Since database migrations are omitted during initial prototyping, fallback to destructive migration is highly robust.
        .fallbackToDestructiveMigration()
        .build()
    }

    val repository by lazy {
        StudyRepository(database)
    }

    override fun onCreate() {
        super.onCreate()
        // Initialize Firebase managers
        com.example.data.FirebaseManager.init(this)
        
        // Prepopulate the local Room database and synchronize offline on background thread on launch!
        applicationScope.launch {
            repository.syncDatabaseWithJsons(applicationContext)
        }
    }
}
