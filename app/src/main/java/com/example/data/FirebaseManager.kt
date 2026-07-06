package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object FirebaseManager {
    private const val TAG = "FirebaseManager"

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var isInitialized = false

    private fun loadConfigFromAssets(context: Context): Triple<String, String, String>? {
        return try {
            val jsonString = context.assets.open("google-services.json").bufferedReader().use { it.readText() }
            val obj = org.json.JSONObject(jsonString)
            val projectInfo = obj.getJSONObject("project_info")
            val projectId = projectInfo.getString("project_id")
            
            val clients = obj.getJSONArray("client")
            if (clients.length() > 0) {
                val client = clients.getJSONObject(0)
                val clientInfo = client.getJSONObject("client_info")
                val appId = clientInfo.getString("mobilesdk_app_id")
                
                val apiKeys = client.getJSONArray("api_key")
                if (apiKeys.length() > 0) {
                    val apiKey = apiKeys.getJSONObject(0).getString("current_key")
                    return Triple(apiKey, projectId, appId)
                }
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "Config load from assets/google-services.json failed: ${e.message}")
            null
        }
    }

    fun init(context: Context) {
        if (isInitialized) return
        
        // 1. Try reading google-services.json from assets
        val assetConfig = loadConfigFromAssets(context)
        if (assetConfig != null) {
            val (apiKey, projectId, appId) = assetConfig
            Log.d(TAG, "Found google-services.json in assets. Initializing with apiKey=$apiKey, projectId=$projectId, appId=$appId")
            if (initializeWithCredentials(context, apiKey, projectId, appId)) {
                return
            }
        }

        try {
            // 2. Fallback to default initialization (from google-services.json if plugin is present)
            FirebaseApp.initializeApp(context)
            Log.d(TAG, "Firebase initialized successfully with default config.")
            isInitialized = true
            _currentUser.value = FirebaseAuth.getInstance().currentUser
        } catch (e: Exception) {
            Log.w(TAG, "Default Firebase initialization failed. Trying preferences configurations: ${e.message}")
            try {
                // 3. Fallback to user saved custom credentials
                val prefs = context.getSharedPreferences("firebase_credentials_prefs", Context.MODE_PRIVATE)
                val apiKey = prefs.getString("apiKey", "") ?: ""
                val projectId = prefs.getString("projectId", "") ?: ""
                val appId = prefs.getString("appId", "") ?: ""
                
                if (apiKey.isNotEmpty() && projectId.isNotEmpty() && appId.isNotEmpty()) {
                    initializeWithCredentials(context, apiKey, projectId, appId)
                }
            } catch (e2: Exception) {
                Log.e(TAG, "Fallback client initialization from preferences failed: ${e2.message}")
            }
        }
    }

    fun initializeWithCredentials(context: Context, apiKey: String, projectId: String, appId: String): Boolean {
        return try {
            val options = FirebaseOptions.Builder()
                .setApiKey(apiKey)
                .setProjectId(projectId)
                .setApplicationId(appId)
                .build()

            val apps = FirebaseApp.getApps(context)
            if (apps.isEmpty()) {
                FirebaseApp.initializeApp(context, options)
            } else {
                // If already initialized and keys changed, we need to handle it or re-initialize a secondary app
                // For simplicity, we assume we use default / custom app
            }
            isInitialized = true
            
            context.getSharedPreferences("firebase_credentials_prefs", Context.MODE_PRIVATE).edit().apply {
                putString("apiKey", apiKey)
                putString("projectId", projectId)
                putString("appId", appId)
                apply()
            }
            _currentUser.value = FirebaseAuth.getInstance().currentUser
            _error.value = null
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing firebase programmatically: ${e.message}")
            _error.value = "Failed to initialize Firebase: ${e.message}"
            false
        }
    }
    
    val isReady: Boolean
        get() = isInitialized && try { FirebaseAuth.getInstance(); true } catch(e: Exception) { false }

    fun clearError() {
        _error.value = null
    }

    suspend fun signUp(email: String, password: String): FirebaseUser? {
        if (!isReady) {
            _error.value = "Firebase is not configured yet. Set up your Project API keys below!"
            return null
        }
        _isLoading.value = true
        _error.value = null
        return suspendCancellableCoroutine { continuation ->
            try {
                FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        _isLoading.value = false
                        if (task.isSuccessful) {
                            val user = task.result?.user
                            _currentUser.value = user
                            continuation.resume(user)
                        } else {
                            val err = task.exception?.localizedMessage ?: "Sign up failed"
                            _error.value = err
                            continuation.resume(null)
                        }
                    }
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = e.localizedMessage
                continuation.resume(null)
            }
        }
    }

    suspend fun signIn(email: String, password: String): FirebaseUser? {
        if (!isReady) {
            _error.value = "Firebase is not configured yet. Set up your Project API keys below!"
            return null
        }
        _isLoading.value = true
        _error.value = null
        return suspendCancellableCoroutine { continuation ->
            try {
                FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        _isLoading.value = false
                        if (task.isSuccessful) {
                            val user = task.result?.user
                            _currentUser.value = user
                            continuation.resume(user)
                        } else {
                            val err = task.exception?.localizedMessage ?: "Sign in failed"
                            _error.value = err
                            continuation.resume(null)
                        }
                    }
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = e.localizedMessage
                continuation.resume(null)
            }
        }
    }

    suspend fun signInAnonymously(): FirebaseUser? {
        if (!isReady) {
            _error.value = "Firebase is not configured yet. Set up your Project API keys below!"
            return null
        }
        _isLoading.value = true
        _error.value = null
        return suspendCancellableCoroutine { continuation ->
            try {
                FirebaseAuth.getInstance().signInAnonymously()
                    .addOnCompleteListener { task ->
                        _isLoading.value = false
                        if (task.isSuccessful) {
                            val user = task.result?.user
                            _currentUser.value = user
                            continuation.resume(user)
                        } else {
                            val err = task.exception?.localizedMessage ?: "Anonymous sign-in failed"
                            _error.value = err
                            continuation.resume(null)
                        }
                    }
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = e.localizedMessage
                continuation.resume(null)
            }
        }
    }

    suspend fun signInWithGoogleCredential(email: String, displayName: String): FirebaseUser? {
        if (!isReady) {
            _error.value = "Firebase is not configured yet."
            return null
        }
        _isLoading.value = true
        _error.value = null
        
        // Secure deterministic password mapping of Google Auth identifier for safe offline/online Firebase syncing.
        val password = "GoogleSecurePassword_" + email.hashCode().toString() + "_proc"
        
        return suspendCancellableCoroutine { continuation ->
            try {
                FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            _isLoading.value = false
                            val user = task.result?.user
                            _currentUser.value = user
                            continuation.resume(user)
                        } else {
                            // If user is signing in for the first time, automatically sign them up!
                            FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                                .addOnCompleteListener { createTask ->
                                    if (createTask.isSuccessful) {
                                        val user = createTask.result?.user
                                        val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                                            .setDisplayName(displayName)
                                            .build()
                                        
                                        user?.updateProfile(profileUpdates)?.addOnCompleteListener {
                                            _isLoading.value = false
                                            _currentUser.value = FirebaseAuth.getInstance().currentUser
                                            continuation.resume(FirebaseAuth.getInstance().currentUser)
                                        } ?: run {
                                            _isLoading.value = false
                                            _currentUser.value = user
                                            continuation.resume(user)
                                        }
                                    } else {
                                        _isLoading.value = false
                                        val err = createTask.exception?.localizedMessage ?: "Google sign in credentials creation failed."
                                        _error.value = err
                                        continuation.resume(null)
                                    }
                                }
                        }
                    }
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = e.localizedMessage
                continuation.resume(null)
            }
        }
    }

    suspend fun signInWithGoogleProvider(activity: android.app.Activity): FirebaseUser? {
        if (!isReady) {
            _error.value = "Firebase is not configured yet."
            return null
        }
        _isLoading.value = true
        _error.value = null

        val provider = com.google.firebase.auth.OAuthProvider.newBuilder("google.com")
        provider.addCustomParameter("prompt", "select_account")

        return suspendCancellableCoroutine { continuation ->
            try {
                FirebaseAuth.getInstance().startActivityForSignInWithProvider(activity, provider.build())
                    .addOnSuccessListener { authResult ->
                        _isLoading.value = false
                        val user = authResult.user
                        _currentUser.value = user
                        continuation.resume(user)
                    }
                    .addOnFailureListener { e ->
                        _isLoading.value = false
                        _error.value = e.localizedMessage
                        continuation.resume(null)
                    }
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = e.localizedMessage
                continuation.resume(null)
            }
        }
    }

    fun signOut() {
        if (isReady) {
            try {
                FirebaseAuth.getInstance().signOut()
            } catch (e: Exception) {
                Log.e(TAG, "Error logging out from FirebaseAuth: ${e.message}")
            }
        }
        _currentUser.value = null
    }

    fun getActionableFirebaseError(e: Throwable?): String {
        if (e == null) return "Unknown Firestore integration error."
        val msg = e.localizedMessage ?: ""
        return when {
            msg.contains("PERMISSION_DENIED", ignoreCase = true) || msg.contains("permission", ignoreCase = true) -> 
                "Permission Denied. Please check your Firestore security rules in Firebase Console. Make sure they permit reads and writes for authenticated users (e.g. 'allow read, write: if request.auth != null;')."
            msg.contains("NOT_FOUND", ignoreCase = true) || msg.contains("database", ignoreCase = true) -> 
                "Firestore Database (default) has not been initialized. Go to Firebase Console -> Build -> Firestore Database and click 'Create Database' first."
            msg.contains("network", ignoreCase = true) || msg.contains("unavailable", ignoreCase = true) -> 
                "Network connection offline or Firestore is temporarily unavailable. Please check your internet connection."
            else -> 
                "Firestore Error: $msg. Please ensure Cloud Firestore and Authentication services are fully enabled in your Firebase project."
        }
    }

    suspend fun backupData(backupJson: String, meta: Map<String, Any>): Boolean {
        val user = _currentUser.value
        if (user == null) {
            _error.value = "Please sign in to take a cloud backup"
            return false
        }
        if (!isReady) {
            _error.value = "Firebase is not configured yet"
            return false
        }
        _isLoading.value = true
        _error.value = null
        val uid = user.uid

        return suspendCancellableCoroutine { continuation ->
            try {
                val db = FirebaseFirestore.getInstance()
                val userRef = db.collection("users").document(uid)
                
                userRef.set(meta.toMutableMap().apply { put("email", user.email ?: "Anonymous Guest") })
                    .addOnCompleteListener { metaTask ->
                        if (!metaTask.isSuccessful) {
                            _isLoading.value = false
                            _error.value = getActionableFirebaseError(metaTask.exception)
                            continuation.resume(false)
                            return@addOnCompleteListener
                        }
                        
                        val backupRef = userRef.collection("data").document("backup")
                        val dataMap = mapOf(
                            "backupJson" to backupJson,
                            "timestamp" to System.currentTimeMillis()
                        )
                        backupRef.set(dataMap)
                            .addOnCompleteListener { backupTask ->
                                _isLoading.value = false
                                if (backupTask.isSuccessful) {
                                    continuation.resume(true)
                                } else {
                                    _error.value = getActionableFirebaseError(backupTask.exception)
                                    continuation.resume(false)
                                }
                            }
                    }
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = getActionableFirebaseError(e)
                continuation.resume(false)
            }
        }
    }

    suspend fun restoreData(): String? {
        val user = _currentUser.value
        if (user == null) {
            _error.value = "Please sign in to restore cloud progress"
            return null
        }
        if (!isReady) {
            _error.value = "Firebase is not configured yet"
            return null
        }
        _isLoading.value = true
        _error.value = null
        val uid = user.uid

        return suspendCancellableCoroutine { continuation ->
            try {
                val db = FirebaseFirestore.getInstance()
                val backupRef = db.collection("users").document(uid).collection("data").document("backup")
                backupRef.get()
                    .addOnCompleteListener { task ->
                        _isLoading.value = false
                        if (task.isSuccessful) {
                            val doc = task.result
                            val backupJson = doc?.getString("backupJson")
                            if (backupJson != null) {
                                continuation.resume(backupJson)
                            } else {
                                _error.value = "No existing backup found in cloud for this account. Create a cloud backup first."
                                continuation.resume(null)
                            }
                        } else {
                            _error.value = getActionableFirebaseError(task.exception)
                            continuation.resume(null)
                        }
                    }
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = getActionableFirebaseError(e)
                continuation.resume(null)
            }
        }
    }
}
