package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import android.content.Context
import com.example.data.PresetSyllabusLoader
import com.example.ui.components.LightPillar
import com.example.ui.components.PngSequenceBackground
import com.example.ui.viewmodel.StudyViewModel
import com.example.ui.viewmodel.BackgroundConfig
import java.util.Locale
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.io.FileOutputStream
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    // Loaded tracked/mastered data from ViewModel
    val currentStreak by viewModel.currentStreak.collectAsState()
    val totalStudiedDays by viewModel.totalStudiedDays.collectAsState()
    val syllabusProgress by viewModel.syllabusProgress.collectAsState()
    val chapters by viewModel.chapters.collectAsState()
    val subjects by viewModel.subjects.collectAsState()

    var showWipeConfirmDialog by remember { mutableStateOf(false) }

    // Tab view state inside ProfileScreen: "STATS", "RAW_JSON", or "LIGHT_PILLAR"
    var screenSubTab by remember { mutableStateOf("STATS") }

    // Tasks json asset lists for Raw Files Tab
    var taskFiles by remember { mutableStateOf(PresetSyllabusLoader.getTaskFileNames(context)) }
    var editingFileName by remember { mutableStateOf<String?>(null) }
    var selectedFileName by remember { mutableStateOf("") }
    var fileToDelete by remember { mutableStateOf<String?>(null) }
    
    LaunchedEffect(taskFiles) {
        if (selectedFileName.isEmpty() || !taskFiles.contains(selectedFileName)) {
            selectedFileName = taskFiles.firstOrNull() ?: ""
        }
    }

    val rawJsonString = if (selectedFileName.isNotEmpty()) {
        PresetSyllabusLoader.loadJsonFromTaskFile(context, selectedFileName)
    } else {
        "{}"
    }

    val currentBg = viewModel.backgroundConfig.collectAsState().value

    // BG interactive playground controls state initialized from currently active config
    var topColorHex by remember { mutableStateOf(currentBg.topColorHex) }
    var bottomColorHex by remember { mutableStateOf(currentBg.bottomColorHex) }
    var intensity by remember { mutableStateOf(currentBg.intensity) }
    var rotationSpeed by remember { mutableStateOf(currentBg.rotationSpeed) }
    var interactive by remember { mutableStateOf(currentBg.interactive) }
    var glowAmount by remember { mutableStateOf(currentBg.glowAmount) }
    var pillarWidth by remember { mutableStateOf(currentBg.pillarWidth) }
    var pillarHeight by remember { mutableStateOf(currentBg.pillarHeight) }
    var noiseIntensity by remember { mutableStateOf(currentBg.noiseIntensity) }
    var mixBlendMode by remember { mutableStateOf(currentBg.mixBlendMode) }
    var pillarRotation by remember { mutableStateOf(currentBg.pillarRotation) }
    var quality by remember { mutableStateOf(currentBg.quality) }
    var useSequence by remember { mutableStateOf(currentBg.useSequence) }
    var sequenceFolder by remember { mutableStateOf(currentBg.sequenceFolder) }
    var sequenceFps by remember { mutableStateOf(currentBg.sequenceFps) }
    var sequenceOpacity by remember { mutableStateOf(currentBg.sequenceOpacity) }
    var refreshTrigger by remember { mutableStateOf(currentBg.refreshTrigger) }

    var customFramesCount by remember { mutableStateOf(0) }
    LaunchedEffect(useSequence, sequenceFolder) {
        val customDir = File(context.filesDir, "custom_background")
        if (customDir.exists()) {
            val list = customDir.list() ?: emptyArray()
            customFramesCount = list.filter {
                it.endsWith(".png", ignoreCase = true) ||
                it.endsWith(".jpg", ignoreCase = true) ||
                it.endsWith(".jpeg", ignoreCase = true) ||
                it.endsWith(".webp", ignoreCase = true)
            }.size
        } else {
            customFramesCount = 0
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var customPrefix by remember { mutableStateOf("custom_frame") }
    var customStartNum by remember { mutableStateOf("1") }
    var isProcessingImages by remember { mutableStateOf(false) }

    fun processAndSaveSequence(uris: List<Uri>, prefix: String, startNumStr: String) {
        isProcessingImages = true
        coroutineScope.launch {
            try {
                val startNum = startNumStr.toIntOrNull() ?: 1
                val customDir = File(context.filesDir, "custom_background")
                if (customDir.exists()) {
                    customDir.deleteRecursively()
                }
                customDir.mkdirs()

                uris.forEachIndexed { index, uri ->
                    val currentNum = startNum + index
                    val paddedNum = String.format(Locale.US, "%03d", currentNum)
                    val destFile = File(customDir, "${prefix}_$paddedNum.png")
                    
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        FileOutputStream(destFile).use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                }

                val list = customDir.list() ?: emptyArray()
                customFramesCount = list.filter {
                    it.endsWith(".png", ignoreCase = true) ||
                    it.endsWith(".jpg", ignoreCase = true) ||
                    it.endsWith(".jpeg", ignoreCase = true) ||
                    it.endsWith(".webp", ignoreCase = true)
                }.size

                selectedUris = emptyList()
                useSequence = true
                sequenceFolder = "custom_background"
                val newTrigger = System.currentTimeMillis()
                refreshTrigger = newTrigger

                // Toast.makeText(context, "Successfully imported $customFramesCount custom frames! Click 'Apply' to set as app background.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                e.printStackTrace()
                // Toast.makeText(context, "Error importing frames: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                isProcessingImages = false
            }
        }
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = uris
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val jsonBackup = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        viewModel.exportProgressBackup()
                    }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                            outputStream.write(jsonBackup.toByteArray(Charsets.UTF_8))
                        }
                    }
                    Toast.makeText(context, "Syllabus progress exported successfully!", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    e.printStackTrace()
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val jsonBackup = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            inputStream.reader().readText()
                        }
                    }
                    if (jsonBackup != null) {
                        val ok = viewModel.importProgressBackup(jsonBackup)
                        if (ok) {
                            Toast.makeText(context, "Syllabus progress restored successfully!", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "Import failed: Invalid backup file format.", Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    Toast.makeText(context, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Precalculate color variables securely from hex inputs
    val topColor = remember(topColorHex) { parseHexColor(topColorHex, Color(0xFF3B1ED4)) }
    val bottomColor = remember(bottomColorHex) { parseHexColor(bottomColorHex, Color(0xFF6F006B)) }

    if (editingFileName != null) {
        EditRawFilePage(
            fileName = editingFileName!!,
            modifier = modifier,
            onBack = { editingFileName = null },
            onSave = { updatedText ->
                val success = PresetSyllabusLoader.saveRawJsonFile(context, editingFileName!!, updatedText)
                if (success) {
                    viewModel.triggerSyncUpdate()
                    // Toast.makeText(context, "$editingFileName saved & localized syllabus synchronized automatically!", Toast.LENGTH_LONG).show()
                    taskFiles = PresetSyllabusLoader.getTaskFileNames(context)
                    editingFileName = null
                } else {
                    // Toast.makeText(context, "Failed to save file", Toast.LENGTH_SHORT).show()
                }
            }
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp)
                .testTag("profile_screen_column"),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.Start
        ) {
        // --- SCREEN ACTION HEADER ---
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "USER REPORT & SETTINGS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = Color.White.copy(alpha = 0.6f)
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Academic Profile",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            )
        }

        // --- SUB-TABS SELECTOR CAPSULED BAR ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Tab 1: Stats & Overview
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (screenSubTab == "STATS") Color.White.copy(alpha = 0.15f) else Color.Transparent)
                    .clickable { screenSubTab = "STATS" }
                    .padding(vertical = 10.dp)
                    .testTag("subtab_stats"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = if (screenSubTab == "STATS") Color.White else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Stats",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (screenSubTab == "STATS") Color.White else Color.White.copy(alpha = 0.5f)
                    )
                }
            }

            // Tab 2: Raw File Reader
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (screenSubTab == "RAW_JSON") Color.White.copy(alpha = 0.15f) else Color.Transparent)
                    .clickable { screenSubTab = "RAW_JSON" }
                    .padding(vertical = 10.dp)
                    .testTag("subtab_raw_json"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Code,
                        contentDescription = null,
                        tint = if (screenSubTab == "RAW_JSON") Color.White else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Raw Files",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (screenSubTab == "RAW_JSON") Color.White else Color.White.copy(alpha = 0.5f)
                    )
                }
            }

            // Tab 3: Light Pillar Theme Editor
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (screenSubTab == "LIGHT_PILLAR") Color.White.copy(alpha = 0.15f) else Color.Transparent)
                    .clickable { screenSubTab = "LIGHT_PILLAR" }
                    .padding(vertical = 10.dp)
                    .testTag("subtab_light_pillar"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WbSunny,
                        contentDescription = null,
                        tint = if (screenSubTab == "LIGHT_PILLAR") Color.White else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Background",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (screenSubTab == "LIGHT_PILLAR") Color.White else Color.White.copy(alpha = 0.5f)
                    )
                }
            }
        }

        // --- SUB-STATE RENDERERS ---
        Crossfade(targetState = screenSubTab, label = "profile_subtab_transition") { tab ->
            when (tab) {
                "STATS" -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // --- FIREBASE CREDENTIALS & AUTHENTICATION SECTION ---
                        val firebaseUser by viewModel.firebaseUser.collectAsState()
                        val firebaseIsLoading by viewModel.firebaseIsLoading.collectAsState()
                        val firebaseError by viewModel.firebaseError.collectAsState()
                        val isFirebaseReady by viewModel.isFirebaseReady.collectAsState()
                        val lastSyncTime by viewModel.lastSyncTime.collectAsState()

                        if (firebaseUser != null) {
                            // LOGGED IN STATE: SHOW PROFILE & FIRESTORE CONTROL CARD
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                                    .testTag("firebase_profile_card"),
                                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(Color(0xFF818CF8).copy(alpha = 0.2f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = null,
                                                    tint = Color(0xFF818CF8),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }

                                            Column {
                                                Text(
                                                    text = "Firebase Connected",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF34D399),
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = firebaseUser?.email ?: "Anonymous Guest",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                viewModel.firebaseSignOut()
                                                Toast.makeText(context, "Signed out successfully", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.testTag("btn_firebase_signout")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ExitToApp,
                                                contentDescription = "Sign Out",
                                                tint = Color(0xFFEF4444)
                                            )
                                        }
                                    }

                                    Divider(color = Color.White.copy(alpha = 0.15f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "CLOUD DATABASE SYNC",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color.White.copy(alpha = 0.5f)
                                        )
                                        Text(
                                            text = lastSyncTime?.let { ts ->
                                                val sdf = java.text.SimpleDateFormat("MMM dd, yyyy - hh:mm:ss a", java.util.Locale.getDefault())
                                                "Last Sync: " + sdf.format(java.util.Date(ts))
                                            } ?: "Last Sync: Pending...",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (lastSyncTime != null) Color(0xFF34D399) else Color(0xFFFBBF24),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    // Track active operation with remember state
                                    var activeOperation by remember { mutableStateOf<String?>(null) }

                                    if (firebaseIsLoading) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(color = Color(0xFF34D399), modifier = Modifier.size(32.dp))
                                            Text(
                                                text = when (activeOperation) {
                                                    "BACKUP" -> "Securing database backup to cloud..."
                                                    "RESTORE" -> "Loading progress matrices from cloud..."
                                                    else -> "Syncing data with Cloud Firestore..."
                                                },
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color.White.copy(alpha = 0.7f)
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Manual Cloud Backup Button
                                            Button(
                                                onClick = {
                                                    activeOperation = "BACKUP"
                                                    viewModel.backupProgressToFirestore { success ->
                                                        if (success) {
                                                            Toast.makeText(context, "Progress state backup successful!", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(context, "Backup failed: ${viewModel.firebaseError.value ?: "Please check Firestore initialization, internet connection, or security rules in your Firebase Console"}", Toast.LENGTH_LONG).show()
                                                        }
                                                        activeOperation = null
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).height(38.dp).testTag("btn_cloud_backup"),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)), // Beautiful Emerald green
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Cloud Backup", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                                            }

                                            // Cloud Restore Button
                                            Button(
                                                onClick = {
                                                    activeOperation = "RESTORE"
                                                    viewModel.restoreProgressFromFirestore { success ->
                                                        if (success) {
                                                            Toast.makeText(context, "Syllabus state restored from Cloud Firestore!", Toast.LENGTH_LONG).show()
                                                        } else {
                                                            Toast.makeText(context, "Restore failed: ${viewModel.firebaseError.value ?: "No Cloud Backup exists for this authenticated user account yet."}", Toast.LENGTH_LONG).show()
                                                        }
                                                        activeOperation = null
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).height(38.dp).testTag("btn_cloud_restore"),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Cloud Restore", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                                            }
                                        }
                                    }

                                    firebaseError?.let { err ->
                                        Text(
                                            text = err,
                                            color = Color(0xFFEF4444),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }



                        // --- MANUAL SYNC UPDATE ACTION ---
                        Button(
                            onClick = {
                                viewModel.triggerSyncUpdate()
                                // Toast.makeText(context, "Syllabus structures updated successfully!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_trigger_sync_update"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4F46E5), // Indigo 600
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sync Syllabus icon",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sync & Update Syllabus",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        // --- PERFORMANCE STATS DEEP SUMMARY ---
                        Text(
                            text = "PERFORMANCE INSIGHTS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.0.sp,
                                color = Color.White.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.padding(top = 10.dp)
                        )

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                // Metric 1: Tracked Tracks
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.School, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                                        Text("Active Tracked Subjects", fontSize = 14.sp, color = Color.White)
                                    }
                                    Text("${subjects.size} subjects", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }

                                Divider(color = Color.White.copy(alpha = 0.15f))

                                // Metric 2: Chapter Completions
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                                        Text("Chapters Mastered", fontSize = 14.sp, color = Color.White)
                                    }
                                    val mastered = chapters.count { it.status == "MASTERED" }
                                    val total = chapters.size
                                    Text("$mastered of $total", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }

                                Divider(color = Color.White.copy(alpha = 0.15f))

                                // Metric 3: Percentage Score
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.Info, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                                        Text("Total Mastery Completion", fontSize = 14.sp, color = Color.White)
                                    }
                                    val percent = (syllabusProgress * 100).toInt()
                                    Text("$percent%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }

                        // --- DATA PROGRESS MANAGEMENT: IMPORT / EXPORT BACKUPS ---
                        Text(
                            text = "DATA MANAGEMENT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.0.sp,
                                color = Color.White.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.padding(top = 10.dp)
                        )

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                .testTag("import_export_card"),
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Export or Import Progress Backup",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Export Button
                                    Button(
                                        onClick = {
                                            exportLauncher.launch("aegis_study_progress_backup.json")
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("btn_export_progress"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF6366F1), // Indigo 500
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share, 
                                            contentDescription = "Export backup", 
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Export Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }

                                    // Import Button
                                    Button(
                                        onClick = {
                                            importLauncher.launch("application/json")
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("btn_import_progress"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White.copy(alpha = 0.12f),
                                            contentColor = Color.White
                                        ),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowUpward, 
                                            contentDescription = "Import backup", 
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Import Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // --- ACCESSIBILITY AND DELETIONS -- RED FOR WARNINGS ONLY ---
                        Text(
                            text = "DANGER ZONE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.0.sp,
                                color = Color(0xFFEF4444)
                            ),
                            modifier = Modifier.padding(top = 10.dp)
                        )

                        Button(
                            onClick = { showWipeConfirmDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_wipe_data"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFEF2F2).copy(alpha = 0.15f),
                                contentColor = Color(0xFFEF4444)
                            ),
                            border = BorderStroke(1.dp, Color(0xFFEF4444)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = "Wipe Data icon", tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Wipe All Study and Log History", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
                "RAW_JSON" -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "SELECT CODE FILE TO EDIT & SAVE:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.6f),
                            letterSpacing = 1.sp
                        )

                        // Selector Files Vertical List
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            taskFiles.forEach { fileName ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = 1.dp,
                                            color = Color.White.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .background(Color.Black.copy(alpha = 0.3f))
                                        .clickable { editingFileName = fileName }
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                        .testTag("file_item_$fileName")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MenuBook,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.5f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = fileName,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit File Icon",
                                                tint = Color(0xFF818CF8),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            IconButton(
                                                onClick = { fileToDelete = fileName },
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .testTag("delete_file_$fileName")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = "Delete File Icon",
                                                    tint = Color(0xFFEF4444),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "LIGHT_PILLAR" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("light_pillar_playground_tab"),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Choose Background Engine Selectors
                        Text(
                            text = "BACKGROUND TYPE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.6f),
                            letterSpacing = 1.0.sp
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.5f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (!useSequence) Color.White.copy(alpha = 0.15f) else Color.Transparent)
                                    .clickable { useSequence = false }
                                    .padding(vertical = 10.dp)
                                    .testTag("tab_pillar_shaders"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Pillar Shaders", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (!useSequence) Color.White else Color.White.copy(alpha = 0.5f))
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (useSequence && sequenceFolder != "custom_background") Color.White.copy(alpha = 0.15f) else Color.Transparent)
                                    .clickable { 
                                        useSequence = true
                                        if (sequenceFolder == "custom_background") {
                                            sequenceFolder = "lightray_sequence"
                                        }
                                    }
                                    .padding(vertical = 10.dp)
                                    .testTag("tab_preset_sequences"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Preset PNGs", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (useSequence && sequenceFolder != "custom_background") Color.White else Color.White.copy(alpha = 0.5f))
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (useSequence && sequenceFolder == "custom_background") Color.White.copy(alpha = 0.15f) else Color.Transparent)
                                    .clickable { 
                                        useSequence = true
                                        sequenceFolder = "custom_background"
                                    }
                                    .padding(vertical = 10.dp)
                                    .testTag("tab_custom_sequence"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Custom PNGs", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (useSequence && sequenceFolder == "custom_background") Color.White else Color.White.copy(alpha = 0.5f))
                            }
                        }

                        // LightPillar or PngSequence View Container
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF090B10))
                                .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (useSequence) {
                                val seqFps = if (sequenceFolder == "custom_background") sequenceFps else rotationSpeed * 74.07f
                                val seqAlpha = if (sequenceFolder == "custom_background") sequenceOpacity else intensity.coerceIn(0f, 1f)
                                PngSequenceBackground(
                                    modifier = Modifier.fillMaxSize(),
                                    folderName = sequenceFolder,
                                    fps = seqFps,
                                    alpha = seqAlpha,
                                    refreshTrigger = refreshTrigger
                                )
                            } else {
                                LightPillar(
                                    topColor = topColor,
                                    bottomColor = bottomColor,
                                    intensity = intensity,
                                    rotationSpeed = rotationSpeed,
                                    interactive = interactive,
                                    glowAmount = glowAmount,
                                    pillarWidth = pillarWidth,
                                    pillarHeight = pillarHeight,
                                    noiseIntensity = noiseIntensity,
                                    mixBlendMode = mixBlendMode,
                                    pillarRotation = pillarRotation,
                                    quality = quality
                                )
                            }

                            // Status tags inside preview
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (useSequence) {
                                        if (sequenceFolder == "custom_background") "CUSTOM ANIMATION" else "PRESET PNG ANIMATION"
                                    } else if (interactive) {
                                        "DRAG CANVAS"
                                    } else {
                                        "LIVE RENDERING"
                                    },
                                    fontSize = 8.0.sp,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // Apply Background Button to save sandbox settings globally
                        Button(
                            onClick = {
                                viewModel.applyBackgroundConfig(
                                    BackgroundConfig(
                                        topColorHex = topColorHex,
                                        bottomColorHex = bottomColorHex,
                                        intensity = intensity,
                                        rotationSpeed = rotationSpeed,
                                        interactive = interactive,
                                        glowAmount = glowAmount,
                                        pillarWidth = pillarWidth,
                                        pillarHeight = pillarHeight,
                                        noiseIntensity = noiseIntensity,
                                        mixBlendMode = mixBlendMode,
                                        pillarRotation = pillarRotation,
                                        quality = quality,
                                        useSequence = useSequence,
                                        sequenceFolder = sequenceFolder,
                                        sequenceFps = sequenceFps,
                                        sequenceOpacity = sequenceOpacity,
                                        refreshTrigger = refreshTrigger
                                    )
                                )
                                // Toast.makeText(context, "Background style applied successfully!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_apply_background"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981), // Premium Emerald green
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Apply configuration symbol",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "APPLY BACKGROUND TO APP",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        // Detailed sub-controls depending on chosen back engine
                        if (!useSequence) {
                            // --- MODE 1: SHADER PILLARS ---
                            Text(
                                text = "PRESET CONFIGURATIONS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.6f),
                                letterSpacing = 1.0.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PresetThemeButton(
                                    label = "React Bits Defaults",
                                    active = !useSequence && topColorHex.uppercase() == "3B1ED4" && bottomColorHex.uppercase() == "6F006B"
                                ) {
                                    useSequence = false
                                    topColorHex = "3B1ED4"
                                    bottomColorHex = "6f006b"
                                    intensity = 1.3f
                                    rotationSpeed = 0.3f
                                    glowAmount = 0.005f
                                    pillarWidth = 4.8f
                                    pillarHeight = 0.4f
                                    noiseIntensity = 0.5f
                                    mixBlendMode = "srcOver"
                                }
                                PresetThemeButton(
                                    label = "Cosmic Aurora",
                                    active = !useSequence && topColorHex.uppercase() == "00FF87" && bottomColorHex.uppercase() == "60EFFF"
                                ) {
                                    useSequence = false
                                    topColorHex = "00FF87"
                                    bottomColorHex = "60EFFF"
                                    intensity = 1.5f
                                    rotationSpeed = 0.4f
                                    glowAmount = 0.007f
                                    pillarWidth = 5.2f
                                    pillarHeight = 0.3f
                                    noiseIntensity = 0.62f
                                    mixBlendMode = "srcOver"
                                }
                            }

                            Text(
                                text = "TUNING PARAMETERS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.6f),
                                letterSpacing = 1.0.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = "Intensity: ${String.format(Locale.US, "%.2f", intensity)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Slider(
                                            value = intensity,
                                            onValueChange = { intensity = it },
                                            valueRange = 0.1f..2.5f,
                                            modifier = Modifier.testTag("slider_intensity"),
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                            )
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = "Speed: ${String.format(Locale.US, "%.2f", rotationSpeed)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Slider(
                                            value = rotationSpeed,
                                            onValueChange = { rotationSpeed = it },
                                            valueRange = 0.0f..1.5f,
                                            modifier = Modifier.testTag("slider_rotation_speed"),
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                            )
                                        )
                                    }
                                }
                            }
                        } else if (sequenceFolder != "custom_background") {
                            // --- MODE 2: PRESET SEQUENCES ---
                            val currentSequenceFps = rotationSpeed * 74.07f
                            val currentOpacityPercent = intensity.coerceIn(0f, 1f) * 100f

                            Text(
                                text = "PRESET CONFIGURATIONS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.6f),
                                letterSpacing = 1.0.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PresetThemeButton(
                                    label = "Arctic Rays",
                                    active = useSequence && sequenceFolder == "lightray_sequence"
                                ) {
                                    useSequence = true
                                    sequenceFolder = "lightray_sequence"
                                }
                                PresetThemeButton(
                                    label = "Aether Pillars",
                                    active = useSequence && sequenceFolder == "lightpillar_sequence"
                                ) {
                                    useSequence = true
                                    sequenceFolder = "lightpillar_sequence"
                                }
                            }

                            Text(
                                text = "SEQUENCE TUNING PARAMETERS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.6f),
                                letterSpacing = 1.0.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = "Sequence Opacity (Fade): ${String.format(Locale.US, "%.0f%%", currentOpacityPercent)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Slider(
                                            value = intensity,
                                            onValueChange = { intensity = it.coerceIn(0f, 1.0f) },
                                            valueRange = 0.05f..1.0f,
                                            modifier = Modifier.testTag("slider_sequence_opacity"),
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                            )
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = "Playback Frame Rate: ${String.format(Locale.US, "%.1f FPS", currentSequenceFps)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Slider(
                                            value = rotationSpeed,
                                            onValueChange = { rotationSpeed = it },
                                            valueRange = 0.02f..0.8f,
                                            modifier = Modifier.testTag("slider_sequence_fps"),
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                            )
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    val frameRangeStr = if (sequenceFolder == "lightpillar_sequence") {
                                        "lightpillar_000.png to lightpillar_100.png"
                                    } else {
                                        "lightray_000.png to lightray_100.png"
                                    }
                                    Text(
                                        text = "Active Folder: '$sequenceFolder' ($frameRangeStr)",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.5f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            // --- MODE 3: CUSTOM UPLOAD SEQUENCES ---
                            Text(
                                text = "CUSTOM TUNING PARAMETERS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.6f),
                                letterSpacing = 1.0.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Custom Frame Rate Control (FPS Setting Slider: 10 to 60 FPS)
                                    Column {
                                        Text(
                                            text = "Frame Rate Control: ${String.format(Locale.US, "%.0f FPS", sequenceFps)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Slider(
                                            value = sequenceFps,
                                            onValueChange = { sequenceFps = it },
                                            valueRange = 10f..60f,
                                            modifier = Modifier.testTag("slider_custom_sequence_fps"),
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                            )
                                        )
                                    }

                                    // Custom Opacity Control Slider to adjust background visibility (0.0 to 1.0)
                                    Column {
                                        Text(
                                            text = "Opacity Control: ${String.format(Locale.US, "%.0f%%", sequenceOpacity * 100f)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Slider(
                                            value = sequenceOpacity,
                                            onValueChange = { sequenceOpacity = it },
                                            valueRange = 0.0f..1.0f,
                                            modifier = Modifier.testTag("slider_custom_sequence_opacity"),
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                            )
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Active Custom Frames: $customFramesCount frames loaded.",
                                        fontSize = 11.sp,
                                        color = if (customFramesCount > 0) Color(0xFF10B981) else Color(0xFFEF4444),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Trigger Picker button or show current setup progress
                            if (selectedUris.isEmpty()) {
                                Button(
                                    onClick = { pickerLauncher.launch("image/*") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("btn_select_custom_sequence_files"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White.copy(alpha = 0.15f),
                                        contentColor = Color.White
                                    ),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(imageVector = Icons.Filled.CloudUpload, contentDescription = "Upload trigger symbol", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("SELECT PNG BACKGROUND SEQUENCE", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                                }
                            } else {
                                // BATCH NAMING UTILITY FORM
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.4f), RoundedCornerShape(14.dp)), // Vibrant Gold styling for naming notification
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF78350F).copy(alpha = 0.25f)),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(imageVector = Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename Icon", tint = Color(0xFFFBBF24))
                                            Text(
                                                text = "Batch Naming & Import Utility",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFBBF24)
                                            )
                                        }

                                        Text(
                                            text = "We discovered ${selectedUris.size} PNG images. Define a sequence prefix and starting index to format and rename them correctly for sequential animation playback.",
                                            fontSize = 11.sp,
                                            color = Color.White.copy(alpha = 0.8f),
                                            lineHeight = 16.sp
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            // Batch Prefix
                                            OutlinedTextField(
                                                value = customPrefix,
                                                onValueChange = { customPrefix = it.filter { c -> c.isLetterOrDigit() || c == '_' } },
                                                label = { Text("File Prefix", fontSize = 11.sp) },
                                                textStyle = TextStyle(fontSize = 13.sp, color = Color.White),
                                                modifier = Modifier.weight(1.5f).testTag("input_batch_prefix"),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = Color(0xFFFBBF24),
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                                    focusedLabelColor = Color(0xFFFBBF24),
                                                    unfocusedLabelColor = Color.White.copy(alpha = 0.5f)
                                                ),
                                                singleLine = true
                                            )

                                            // Start range number
                                            OutlinedTextField(
                                                value = customStartNum,
                                                onValueChange = { customStartNum = it.filter { c -> c.isDigit() } },
                                                label = { Text("Start No.", fontSize = 11.sp) },
                                                textStyle = TextStyle(fontSize = 13.sp, color = Color.White),
                                                modifier = Modifier.weight(1f).testTag("input_batch_start_number"),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = Color(0xFFFBBF24),
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                                    focusedLabelColor = Color(0xFFFBBF24),
                                                    unfocusedLabelColor = Color.White.copy(alpha = 0.5f)
                                                ),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true
                                            )
                                        }

                                        // Range Calculation Display
                                        val startNumVal = customStartNum.toIntOrNull() ?: 1
                                        val endNumVal = startNumVal + selectedUris.size - 1
                                        val sampleStart = "${customPrefix}_${String.format(Locale.US, "%03d", startNumVal)}.png"
                                        val sampleEnd = "${customPrefix}_${String.format(Locale.US, "%03d", endNumVal)}.png"

                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.4f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "Sequence Range Definition:",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White.copy(alpha = 0.5f)
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "From $sampleStart to $sampleEnd",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = Color.White
                                                )
                                            }
                                        }

                                        // Form action rows
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            TextButton(
                                                onClick = { selectedUris = emptyList() },
                                                modifier = Modifier.weight(1f).testTag("btn_cancel_batch_copy")
                                            ) {
                                                Text("Cancel", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                            }

                                            Button(
                                                onClick = { 
                                                    focusManager.clearFocus()
                                                    processAndSaveSequence(selectedUris, customPrefix, customStartNum)
                                                },
                                                modifier = Modifier.weight(2f).testTag("btn_confirm_batch_copy"),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFFFBBF24),
                                                    contentColor = Color.Black
                                                ),
                                                shape = RoundedCornerShape(8.dp),
                                                enabled = !isProcessingImages
                                            ) {
                                                if (isProcessingImages) {
                                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                                                } else {
                                                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = "Play symbol", modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Format & Rename", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    } // End of else block wrapping main column

    // CONFIRM DANGEROUS WIPE DATA POPUP DIALOG
    if (showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showWipeConfirmDialog = false },
            title = { Text("Are you absolutely sure?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text("This action is permanent and completely irreversible. All subjects, chapters, topics, study days, streaks, notes, and revision records will be permanently deleted.", color = Color.White.copy(alpha = 0.8f))
            },
            confirmButton = {
                Button(
                    onClick = {
                        subjects.forEach { viewModel.deleteSubject(it) }
                        showWipeConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White),
                    modifier = Modifier.testTag("btn_confirm_wipe")
                ) {
                    Text("YES, WIPE EVERYTHING", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirmDialog = false }) {
                    Text("CANCEL", color = Color.White.copy(alpha = 0.5f))
                }
            },
            containerColor = Color(0xFF0C0E14),
            shape = RoundedCornerShape(16.dp)
        )
    }

    // CONFIRM DELETE FILE DIALOG
    if (fileToDelete != null) {
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            title = { Text("Delete JSON File?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to delete '${fileToDelete}'? This will remove this model/syllabus from your presets and workspace.", color = Color.White.copy(alpha = 0.8f))
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fileName = fileToDelete!!
                        val ok = PresetSyllabusLoader.deleteRawJsonFile(context, fileName)
                        if (ok) {
                            // Toast.makeText(context, "$fileName deleted successfully", Toast.LENGTH_SHORT).show()
                            taskFiles = PresetSyllabusLoader.getTaskFileNames(context)
                            viewModel.triggerSyncUpdate()
                        } else {
                            // Toast.makeText(context, "Could not delete $fileName", Toast.LENGTH_SHORT).show()
                        }
                        fileToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White),
                    modifier = Modifier.testTag("btn_confirm_delete_file")
                ) {
                    Text("DELETE", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToDelete = null }) {
                    Text("CANCEL", color = Color.White.copy(alpha = 0.5f))
                }
            },
            containerColor = Color(0xFF0C0E14),
            shape = RoundedCornerShape(16.dp)
        )
    }

    // FILE/BACKUP IMPORT REAL-TIME PROGRESS OVERLAY
    val importProgress by viewModel.importProgress.collectAsState()
    val importStatus by viewModel.importStatus.collectAsState()

    if (importProgress != null) {
        AlertDialog(
            onDismissRequest = {}, // Cannot dismiss while import is active
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp,
                        color = Color(0xFF34D399)
                    )
                    Text(
                        text = "Restoring Backup Progress",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = importStatus,
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    val progressValue = importProgress!!
                    LinearProgressIndicator(
                        progress = { progressValue },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = Color(0xFF34D399),
                        trackColor = Color.White.copy(alpha = 0.08f)
                    )
                    
                    Text(
                        text = "${(progressValue * 100).toInt()}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF34D399),
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {}, // No actions needed during import
            containerColor = Color(0xFF0F111A),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("backup_import_progress_overlay_dialog")
        )
    }
}

@Composable
private fun PresetThemeButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
            .background(if (active) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.3f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) Color.White else Color.White.copy(alpha = 0.6f)
        )
    }
}

private fun parseHexColor(hex: String, default: Color): Color {
    return try {
        val clean = hex.trim().replace("#", "")
        if (clean.length == 6) {
            Color(android.graphics.Color.parseColor("#FF$clean"))
        } else if (clean.length == 8) {
            Color(android.graphics.Color.parseColor("#$clean"))
        } else {
            default
        }
    } catch (e: Exception) {
        default
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditRawFilePage(
    fileName: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onSave: (String) -> Unit
) {
    val context = LocalContext.current
    var jsonText by remember { 
        mutableStateOf(PresetSyllabusLoader.loadJsonFromTaskFile(context, fileName))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top navigation / action row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("btn_edit_json_back")
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Go back",
                        tint = Color.White
                    )
                }
                Text(
                    text = "Edit: $fileName",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
            }
            
            Button(
                onClick = { onSave(jsonText) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF10B981), // Emerald 500
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("btn_edit_json_save")
            ) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = "Save icon",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Full Screen Text Editor Container
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            TextField(
                value = jsonText,
                onValueChange = { jsonText = it },
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Color.White,
                    lineHeight = 16.sp
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Color(0xFF818CF8)
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .testTag("raw_json_text_editor")
            )
        }
    }
}
