package com.example.ui.screens
import kotlinx.coroutines.launch

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.example.data.PresetSyllabusLoader
import com.example.data.Subject
import com.example.data.Chapter
import com.example.data.Topic
import com.example.data.JsonSubject
import com.example.ui.viewmodel.StudyViewModel

@Composable
fun Modifier.bounceClickable(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bounce_clickable_scale"
    )
    return this
        .scale(scale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
fun StatusActionButton(
    onClick: () -> Unit,
    isSelected: Boolean,
    selectedBgColor: Color,
    selectedBorderColor: Color,
    selectedIconColor: Color,
    unselectedBgColor: Color = Color.Transparent,
    unselectedBorderColor: Color = Color.Transparent,
    unselectedIconColor: Color = Color.White.copy(alpha = 0.35f),
    icon: ImageVector,
    contentDescription: String,
    size: Dp = 28.dp,
    iconSize: Dp = 13.dp,
    testTag: String = ""
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.82f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "status_btn_pushed_scale"
    )

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(if (isSelected) selectedBgColor else unselectedBgColor)
            .border(1.dp, if (isSelected) selectedBorderColor else unselectedBorderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isSelected) selectedIconColor else unselectedIconColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SyllabusScreen(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier
) {
    val subjects by viewModel.subjects.collectAsState()
    val chapters by viewModel.chapters.collectAsState()
    val topics by viewModel.topics.collectAsState()
    val appConfig by viewModel.appConfig.collectAsState()
    val selectedSubjectId by viewModel.selectedSubjectId.collectAsState()
    val selectedChapterId by viewModel.selectedChapterId.collectAsState()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Dialog state controllers
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var showAddChapterDialog by remember { mutableStateOf(false) }
    var showAddTopicDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var importCategory by remember { mutableStateOf("11th") } // "11th", "12th", "JEE"
    var selectedTabCategory by remember { mutableStateOf("11th") } // "11th", "12th", "JEE"

    // Forms temp state
    var newSubjectName by remember { mutableStateOf("") }
    var newSubjectCode by remember { mutableStateOf("") }
    var newSubjectDesc by remember { mutableStateOf("") }
    var newSubjectCategory by remember { mutableStateOf("11th") } // "11th", "12th", "JEE"
    var newChapterName by remember { mutableStateOf("") }
    var newTopicName by remember { mutableStateOf("") }

    // Find active subject for detail page
    val activeSubject = remember(subjects, selectedSubjectId) {
        subjects.find { it.id == selectedSubjectId }
    }

    Crossfade(
        targetState = selectedSubjectId,
        label = "syllabus_screen_transitions",
        modifier = modifier.fillMaxSize().background(Color.Transparent)
    ) { currentSubjectId ->
        if (currentSubjectId == null) {
            // --- STATE A: SUBJECTS LIST DIRECTORY WITH 3 COLUMNS (11th, 12th, JEE) ---
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("syllabus_directory_list")
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp)
            ) {
                // Header Details Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SYLLABUS PLANNER",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = Color.White.copy(alpha = 0.5f)
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Course Tracks",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (appConfig.showImportSyllabusButton) {
                            Button(
                                onClick = { showImportJsonDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF008B8B), contentColor = Color.White),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("btn_import_json")
                            ) {
                                Icon(Icons.Filled.FileUpload, contentDescription = "Import File", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Import", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }


                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Three class selective tabs under the main heading
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("11th", "12th", "JEE").forEach { cat ->
                        val isSelected = selectedTabCategory == cat
                        val catLabel = when (cat) {
                            "11th" -> "11"
                            "12th" -> "12"
                            else -> "JEE"
                        }
                        val selectedBgColor = when (cat) {
                            "11th" -> Color(0xFF9E003A) // Cranberry
                            "12th" -> Color(0xFF008B8B) // Dark Cyan
                            else -> Color(0xFFA68C00) // Dark Gold
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) selectedBgColor else Color.Transparent)
                                .clickable { selectedTabCategory = cat }
                                .padding(vertical = 12.dp)
                                .testTag("syllabus_tab_button_$cat"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = catLabel,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.61f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Active selective column showing the syllabus fully
                Crossfade(
                    targetState = selectedTabCategory,
                    label = "syllabus_category_transition",
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { targetCat ->
                    when (targetCat) {
                        "11th" -> {
                            SyllabusColumn(
                                title = "Class 11 Subjects",
                                subtitle = "Class 11 syllabus prep - Books & Tasks",
                                categoryBadge = "11th",
                                badgeColor = Color(0xFF9E003A), // Cranberry
                                subjects = subjects.filter { it.category == "11th" },
                                chapters = chapters,
                                topics = topics,
                                onSubjectClick = { sId -> viewModel.selectSubject(sId) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        "12th" -> {
                            SyllabusColumn(
                                title = "Class 12 Subjects",
                                subtitle = "Class 12 syllabus prep - Books & Tasks",
                                categoryBadge = "12th",
                                badgeColor = Color(0xFF008B8B), // Dark Cyan
                                subjects = subjects.filter { it.category == "12th" },
                                chapters = chapters,
                                topics = topics,
                                onSubjectClick = { sId -> viewModel.selectSubject(sId) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            SyllabusColumn(
                                title = "JEE Target Track",
                                subtitle = "JEE target preparation - Books & Tasks",
                                categoryBadge = "JEE",
                                badgeColor = Color(0xFFA68C00), // Dark Gold
                                subjects = subjects.filter { it.category == "JEE" },
                                chapters = chapters,
                                topics = topics,
                                onSubjectClick = { sId -> viewModel.selectSubject(sId) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        } else {
            // --- STATE B: SUBJECT DETAIL PAGE ("NEW PAGE") ---
            if (activeSubject != null) {
                val subject = activeSubject
                val chaptersForThisSubject = chapters.filter { it.subjectId == subject.id }
                val totalCh = chaptersForThisSubject.size
                val masteredCh = chaptersForThisSubject.count { it.status == "MASTERED" }
                
                val topicsForThisSubject = topics.filter { t -> chaptersForThisSubject.any { c -> c.id == t.chapterId } }
                val progressPercent = StudyViewModel.calculateTopicsProgress(topicsForThisSubject)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("subject_detail_page_${subject.id}"),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Back and delete actions toolbar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { viewModel.selectSubject(null) },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.testTag("btn_back_to_subjects")
                            ) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Back to Subjects", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }

                            if (appConfig.showDeleteSubjectButton) {
                                IconButton(
                                    onClick = { viewModel.deleteSubject(subject) },
                                    modifier = Modifier.size(32.dp).testTag("btn_delete_subject_detail")
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete Subject", tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }

                    // Card Title and detailed metadata
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (subject.code.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.White.copy(alpha = 0.15f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(subject.code, fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = subject.name,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Progress Overview Card
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = if (progressPercent >= 1f && totalCh > 0) Color(0xFF10B981).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (progressPercent >= 1f && totalCh > 0) Color(0xFF10B981).copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Syllabus Completed", fontSize = 13.sp, color = Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Bold)
                                    Text(
                                        "${(progressPercent * 100).toInt()}%",
                                        fontSize = 16.sp,
                                        color = if (progressPercent >= 1f && totalCh > 0) Color(0xFF34D399) else Color.White,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { progressPercent },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),

                                    color = if (progressPercent >= 1f && totalCh > 0) Color(0xFF10B981) else Color(0xFF818CF8),
                                    trackColor = Color.White.copy(alpha = 0.15f)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (progressPercent >= 1f && totalCh > 0) "All $totalCh chapters/modules fully completed! You are excellent! 🏆" else "$masteredCh of $totalCh modules mastered and checkmarked.",
                                    fontSize = 12.sp,
                                    color = if (progressPercent >= 1f && totalCh > 0) Color(0xFF34D399) else Color.White.copy(alpha = 0.7f),
                                    fontWeight = if (progressPercent >= 1f && totalCh > 0) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    // Celebration banner when 100% complete
                    if (progressPercent >= 1f && totalCh > 0) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF10B981).copy(alpha = 0.15f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stars,
                                        contentDescription = "Completed Track",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "COURSE TRACK FULLY COMPLETED!",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            color = Color(0xFF34D399)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Congratulations! You have completed all chapters and mastered this syllabus track fully! 🏆",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section Divider & New Chapter trigger
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CHAPTERS & TOPICS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp,
                                    color = Color.White.copy(alpha = 0.6f)
                                )
                            )

                            if (appConfig.showAddChapterButton) {
                                Button(
                                    onClick = { showAddChapterDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f), contentColor = Color.White),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(28.dp).testTag("btn_add_chapter_trigger")
                                ) {
                                    Text("+ Add Chapter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // If Chapters empty
                    if (chaptersForThisSubject.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No chapters inside subject. Click '+ Add Chapter'",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.5f)
                                )
                            }
                        }
                    } else {
                        // Nested list of chapters inside this page!
                        items(chaptersForThisSubject, key = { it.id }) { chapter ->
                            val isChapterExpanded = selectedChapterId == chapter.id
                            val topicsForThisChapter = topics.filter { it.chapterId == chapter.id }
                            val parentSubject = remember(subjects, chapter.subjectId) { subjects.find { it.id == chapter.subjectId } }
                            val shortLabel = parentSubject?.let { getSubjectShortLabel(it.name, it.code) } ?: ""

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                                    .testTag("chapter_item_${chapter.id}"),
                                color = Color.Black.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    // CHAPTER ROW
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { 
                                                    if (isChapterExpanded) viewModel.selectChapter(null) 
                                                    else viewModel.selectChapter(chapter.id)
                                                }
                                                .testTag("chapter_title_click_${chapter.id}")
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = chapter.name,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = if (isChapterExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = "Expand Chapter Topics",
                                                    tint = Color.White.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                // Status Badge Indicator
                                                val badgeBg = when (chapter.status) {
                                                    "MASTERED" -> Color(0xFF10B981).copy(alpha = 0.2f)
                                                    "REVISION" -> Color(0xFFF59E0B).copy(alpha = 0.2f)
                                                    "BACKLOG" -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                                    "IN_PROGRESS" -> Color(0xFF6366F1).copy(alpha = 0.2f)
                                                    else -> Color(0xFF94A3B8).copy(alpha = 0.2f)
                                                }
                                                val badgeFg = when (chapter.status) {
                                                    "MASTERED" -> Color(0xFF34D399)
                                                    "REVISION" -> Color(0xFFFBBF24)
                                                    "BACKLOG" -> Color(0xFFFCA5A5)
                                                    "IN_PROGRESS" -> Color(0xFF818CF8)
                                                    else -> Color(0xFFCBD5E1)
                                                }
                                                
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(badgeBg)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                        .testTag("chapter_status_badge_${chapter.id}")
                                                ) {
                                                    Text(
                                                        text = if (chapter.status == "BACKLOG") "DELAY" else chapter.status.replace("_", " "),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = badgeFg
                                                    )
                                                }
                                            }
                                        }

                                        // Action items on chapter - 'Backlog', 'Revision', and 'Master' buttons!
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (viewModel.isFeatureEnabled("showTopicStatusToggle", selectedSubjectId, chapter.id)) {
                                                // Backlog Status Button
                                                StatusActionButton(
                                                    onClick = { viewModel.updateChapterStatus(chapter, "BACKLOG") },
                                                    isSelected = chapter.status == "BACKLOG",
                                                    selectedBgColor = Color(0xFFEF4444).copy(alpha = 0.35f),
                                                    selectedBorderColor = Color(0xFFEF4444),
                                                    selectedIconColor = Color(0xFFFCA5A5),
                                                    icon = Icons.Filled.Warning,
                                                    contentDescription = "Mark Chapter Backlog",
                                                    testTag = "btn_chapter_backlog_${chapter.id}"
                                                )

                                                // Master Status Button
                                                if (viewModel.isFeatureEnabled("master", selectedSubjectId, chapter.id)) {
                                                    StatusActionButton(
                                                        onClick = { viewModel.updateChapterStatus(chapter, "MASTERED") },
                                                        isSelected = chapter.status == "MASTERED",
                                                        selectedBgColor = Color(0xFF10B981).copy(alpha = 0.35f),
                                                        selectedBorderColor = Color(0xFF10B981),
                                                        selectedIconColor = Color(0xFF34D399),
                                                        icon = Icons.Filled.Stars,
                                                        contentDescription = "Mark Chapter Mastered",
                                                        testTag = "btn_chapter_mastered_${chapter.id}"
                                                    )
                                                }
                                            }

                                            if (viewModel.isFeatureEnabled("showRevisionSection", selectedSubjectId, chapter.id)) {
                                                // Revision counter feature pill (click to increment)
                                                val chRevInteraction = remember { MutableInteractionSource() }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(Color.White.copy(alpha = 0.08f))
                                                        .bounceClickable(
                                                            interactionSource = chRevInteraction,
                                                            enabled = viewModel.isFeatureEnabled("showRevisionButtons", selectedSubjectId, chapter.id),
                                                            onClick = { viewModel.incrementChapterRevision(chapter) }
                                                        )
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                        .testTag("chapter_rev_pill_${chapter.id}")
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        if (viewModel.isFeatureEnabled("showRevisionButtons", selectedSubjectId, chapter.id)) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Cached,
                                                                contentDescription = "Increment chapter revision",
                                                                tint = Color.White.copy(alpha = 0.7f),
                                                                modifier = Modifier.size(11.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = "${chapter.revisionCount}",
                                                            fontSize = 11.sp,
                                                            color = Color.White.copy(alpha = 0.8f),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }

                                            // Delete Chapter Button
                                            if (viewModel.isFeatureEnabled("showDeleteChapterButton", selectedSubjectId, chapter.id)) {
                                                val delChapterInteraction = remember { MutableInteractionSource() }
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Transparent)
                                                        .bounceClickable(
                                                            interactionSource = delChapterInteraction,
                                                            onClick = { viewModel.deleteChapter(chapter) }
                                                        )
                                                        .testTag("btn_delete_chapter_${chapter.id}"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete Chapter", tint = Color(0xFFEF4444).copy(alpha = 0.8f), modifier = Modifier.size(15.dp))
                                                }
                                            }
                                        }
                                    }

                                    // TOPICS LIST - INSIDE DEEP ACCORDION (Phase 2 core layout)
                                    AnimatedVisibility(
                                        visible = isChapterExpanded,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Divider(modifier = Modifier.padding(vertical = 8.dp), color = Color.White.copy(alpha = 0.15f))
                                            
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("DEEP TOPICS / TASKS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.5f))
                                                if (viewModel.isFeatureEnabled("showAddTopicButton", selectedSubjectId, chapter.id)) {
                                                    Text(
                                                        "+ New Topic", 
                                                        fontSize = 11.sp, 
                                                        fontWeight = FontWeight.Bold, 
                                                        color = Color.White,
                                                        modifier = Modifier
                                                            .clickable { showAddTopicDialog = true }
                                                            .testTag("btn_add_topic_trigger")
                                                    )
                                                }
                                            }

                                            if (topicsForThisChapter.isEmpty()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    "No topics registered yet inside chapter.",
                                                    fontSize = 11.sp,
                                                    color = Color.White.copy(alpha = 0.5f),
                                                    modifier = Modifier.padding(vertical = 6.dp)
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                topicsForThisChapter.forEach { topic ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 4.dp)
                                                            .testTag("topic_item_${topic.id}"),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            if (viewModel.isFeatureEnabled("showTopicDoneCheckbox", selectedSubjectId, chapter.id, topic.id)) {
                                                                Checkbox(
                                                                    checked = topic.completed,
                                                                    onCheckedChange = { viewModel.toggleTopicCompleted(topic) },
                                                                    colors = CheckboxDefaults.colors(
                                                                        checkedColor = Color(0xFF10B981), // Emerald green to denote mastered/completed
                                                                        checkmarkColor = Color.White
                                                                    ),
                                                                    modifier = Modifier.size(24.dp).testTag("check_topic_${topic.id}")
                                                                )
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                            }
                                                            Text(
                                                                text = topic.name,
                                                                fontSize = 13.sp,
                                                                textDecoration = if (topic.completed) TextDecoration.LineThrough else TextDecoration.None,
                                                                color = if (topic.completed) Color.White.copy(alpha = 0.4f) else Color.White
                                                            )
                                                        }

                                                        // Action symbols row: Backlog, Revision, Mastered, and click-to-increment counter
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            if (viewModel.isFeatureEnabled("showTopicStatusToggle", selectedSubjectId, chapter.id, topic.id)) {
                                                                // Topic Backlog toggle symbol
                                                                StatusActionButton(
                                                                    onClick = { viewModel.updateTopicStatus(topic, "BACKLOG") },
                                                                    isSelected = topic.status == "BACKLOG",
                                                                    selectedBgColor = Color(0xFFEF4444).copy(alpha = 0.3f),
                                                                    selectedBorderColor = Color(0xFFEF4444),
                                                                    selectedIconColor = Color(0xFFFCA5A5),
                                                                    unselectedBgColor = Color.Transparent,
                                                                    unselectedIconColor = Color.White.copy(alpha = 0.25f),
                                                                    icon = Icons.Filled.Warning,
                                                                    contentDescription = "Mark Topic Backlog",
                                                                    size = 24.dp,
                                                                    iconSize = 11.dp,
                                                                    testTag = "btn_topic_backlog_${topic.id}"
                                                                )

                                                                // Topic Master toggle symbol
                                                                if (viewModel.isFeatureEnabled("master", selectedSubjectId, chapter.id, topic.id)) {
                                                                    StatusActionButton(
                                                                        onClick = { viewModel.updateTopicStatus(topic, "MASTERED") },
                                                                        isSelected = topic.status == "MASTERED",
                                                                        selectedBgColor = Color(0xFF10B981).copy(alpha = 0.3f),
                                                                        selectedBorderColor = Color(0xFF10B981),
                                                                        selectedIconColor = Color(0xFF34D399),
                                                                        unselectedBgColor = Color.Transparent,
                                                                        unselectedIconColor = Color.White.copy(alpha = 0.25f),
                                                                        icon = Icons.Filled.Stars,
                                                                        contentDescription = "Mark Topic Mastered",
                                                                        size = 24.dp,
                                                                        iconSize = 11.dp,
                                                                        testTag = "btn_topic_mastered_${topic.id}"
                                                                    )
                                                                }
                                                            }

                                                            if (viewModel.isFeatureEnabled("showRevisionSection", selectedSubjectId, chapter.id, topic.id)) {
                                                                // Topic Revision Count pill indicator (click-to-increment)
                                                                val tpRevInteraction = remember { MutableInteractionSource() }
                                                                Box(
                                                                    modifier = Modifier
                                                                        .clip(RoundedCornerShape(6.dp))
                                                                        .background(Color.White.copy(alpha = 0.08f))
                                                                        .bounceClickable(
                                                                            interactionSource = tpRevInteraction,
                                                                            enabled = viewModel.isFeatureEnabled("showRevisionButtons", selectedSubjectId, chapter.id, topic.id),
                                                                            onClick = { viewModel.incrementTopicRevision(topic) }
                                                                        )
                                                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                                                        .testTag("topic_rev_pill_${topic.id}")
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                                    ) {
                                                                        if (viewModel.isFeatureEnabled("showRevisionButtons", selectedSubjectId, chapter.id, topic.id)) {
                                                                            Icon(
                                                                                imageVector = Icons.Filled.Cached,
                                                                                contentDescription = "Increment topic revision count",
                                                                                tint = Color.White.copy(alpha = 0.6f),
                                                                                modifier = Modifier.size(10.dp)
                                                                            )
                                                                        }
                                                                        Text(
                                                                            text = "${topic.revisionCount}",
                                                                            fontSize = 10.sp,
                                                                            color = Color.White.copy(alpha = 0.8f),
                                                                            fontWeight = FontWeight.Bold
                                                                        )
                                                                    }
                                                                }
                                                            }

                                                            if (viewModel.isFeatureEnabled("showDeleteTopicButton", selectedSubjectId, chapter.id, topic.id)) {
                                                                // Delete topic action
                                                                val delTopicInteraction = remember { MutableInteractionSource() }
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(20.dp)
                                                                        .clip(CircleShape)
                                                                        .bounceClickable(
                                                                            interactionSource = delTopicInteraction,
                                                                            onClick = { viewModel.deleteTopic(topic) }
                                                                        )
                                                                        .testTag("btn_delete_topic_${topic.id}"),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Close, 
                                                                        contentDescription = "Delete Topic", 
                                                                        tint = Color(0xFFEF4444).copy(alpha = 0.8f), 
                                                                        modifier = Modifier.size(12.dp)
                                                                    )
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
                }
            }
        }
    }

    // --- POPUP DIALOGS FOR ADDING DATA ---

    // 1. ADD SUBJECT DIALOG
    if (showAddSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showAddSubjectDialog = false },
            title = { Text("Add New Subject Track", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newSubjectName,
                        onValueChange = { newSubjectName = it },
                        label = { Text("Subject Name") },
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            focusedLabelColor = Color.White.copy(alpha = 0.8f),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.5f),
                            focusedIndicatorColor = Color(0xFF818CF8),
                            unfocusedIndicatorColor = Color.White.copy(alpha = 0.15f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("add_subject_name")
                    )
                    OutlinedTextField(
                        value = newSubjectCode,
                        onValueChange = { newSubjectCode = it },
                        label = { Text("Subject Code / Acronym (Optional)") },
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            focusedLabelColor = Color.White.copy(alpha = 0.8f),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.5f),
                            focusedIndicatorColor = Color(0xFF818CF8),
                            unfocusedIndicatorColor = Color.White.copy(alpha = 0.15f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("add_subject_code")
                    )
                    OutlinedTextField(
                        value = newSubjectDesc,
                        onValueChange = { newSubjectDesc = it },
                        label = { Text("Brief Objectives (Optional)") },
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            focusedLabelColor = Color.White.copy(alpha = 0.8f),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.5f),
                            focusedIndicatorColor = Color(0xFF818CF8),
                            unfocusedIndicatorColor = Color.White.copy(alpha = 0.15f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("add_subject_desc")
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Classification Lanes",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("11th", "12th", "JEE").forEach { cat ->
                            val isSelected = newSubjectCategory == cat
                            val catColor = when (cat) {
                                "11th" -> Color(0xFF9E003A)
                                "12th" -> Color(0xFF008B8B)
                                else -> Color(0xFFA68C00)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) catColor else Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .clickable { newSubjectCategory = cat }
                                    .padding(vertical = 10.dp)
                                    .testTag("add_subject_category_$cat"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (cat == "11th") "Class 11" else if (cat == "12th") "Class 12" else "JEE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newSubjectName.isNotBlank()) {
                            viewModel.addSubject(newSubjectName, newSubjectCode, newSubjectDesc, newSubjectCategory)
                            newSubjectName = ""
                            newSubjectCode = ""
                            newSubjectDesc = ""
                            showAddSubjectDialog = false
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_add_subject")
                ) {
                    Text("ADD SUBJECT", color = Color(0xFF818CF8), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSubjectDialog = false }) {
                    Text("CANCEL", color = Color.White.copy(alpha = 0.5f))
                }
            },
            containerColor = Color(0xFF0C0E14),
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 2. ADD CHAPTER DIALOG
    if (showAddChapterDialog && selectedSubjectId != null) {
        AlertDialog(
            onDismissRequest = { showAddChapterDialog = false },
            title = { Text("Add Subject Chapter", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newChapterName,
                        onValueChange = { newChapterName = it },
                        label = { Text("Chapter Title") },
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            focusedLabelColor = Color.White.copy(alpha = 0.8f),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.5f),
                            focusedIndicatorColor = Color(0xFF818CF8),
                            unfocusedIndicatorColor = Color.White.copy(alpha = 0.15f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("add_chapter_name")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newChapterName.isNotBlank() && selectedSubjectId != null) {
                            viewModel.addChapter(selectedSubjectId!!, newChapterName)
                            newChapterName = ""
                            showAddChapterDialog = false
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_add_chapter")
                ) {
                    Text("ADD CHAPTER", color = Color(0xFF818CF8), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddChapterDialog = false }) {
                    Text("CANCEL", color = Color.White.copy(alpha = 0.5f))
                }
            },
            containerColor = Color(0xFF0C0E14),
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 3. ADD TOPIC DIALOG
    if (showAddTopicDialog && selectedChapterId != null) {
        AlertDialog(
            onDismissRequest = { showAddTopicDialog = false },
            title = { Text("Add Chapter Sub-Topic", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newTopicName,
                        onValueChange = { newTopicName = it },
                        label = { Text("Topic or Concept Name") },
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            focusedLabelColor = Color.White.copy(alpha = 0.8f),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.5f),
                            focusedIndicatorColor = Color(0xFF818CF8),
                            unfocusedIndicatorColor = Color.White.copy(alpha = 0.15f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("add_topic_name")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newTopicName.isNotBlank() && selectedChapterId != null) {
                            viewModel.addTopic(selectedChapterId!!, newTopicName)
                            newTopicName = ""
                            showAddTopicDialog = false
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_add_topic")
                ) {
                    Text("ADD TOPIC", color = Color(0xFF818CF8), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTopicDialog = false }) {
                    Text("CANCEL", color = Color.White.copy(alpha = 0.5f))
                }
            },
            containerColor = Color(0xFF0C0E14),
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 4. IMPORT JSON DIALOG
    if (showImportJsonDialog) {
        val filePickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetMultipleContents()
        ) { uris ->
            if (!uris.isNullOrEmpty()) {
                val parsedSubjects = mutableListOf<JsonSubject>()
                uris.forEach { uri ->
                    try {
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            val jsonString = inputStream.bufferedReader().use { it.readText() }
                            val parsed = PresetSyllabusLoader.parseSingleSubjectJson(jsonString)
                            if (parsed != null) {
                                parsedSubjects.add(parsed)
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                if (parsedSubjects.isNotEmpty()) {
                    viewModel.importMultipleSyllabiFromJson(parsedSubjects, importCategory)
                    Toast.makeText(context, "Successfully imported ${parsedSubjects.size} syllabus files!", Toast.LENGTH_SHORT).show()
                    showImportJsonDialog = false
                } else {
                    Toast.makeText(context, "Invalid files or formatting mismatch", Toast.LENGTH_SHORT).show()
                }
            }
        }

        var selectedRemoteFileForImport by remember { mutableStateOf<com.example.ui.viewmodel.RemoteSyllabusFile?>(null) }

        val isLoadingRemotePreview = remember { mutableStateOf(false) }
        val remoteParsedPreviewState = remember { mutableStateOf<JsonSubject?>(null) }

        LaunchedEffect(selectedRemoteFileForImport) {
            if (selectedRemoteFileForImport != null) {
                isLoadingRemotePreview.value = true
                remoteParsedPreviewState.value = null
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        val client = okhttp3.OkHttpClient()
                        val request = okhttp3.Request.Builder()
                            .url(selectedRemoteFileForImport!!.downloadUrl)
                            .header("User-Agent", "StudyPro-Android-Applet")
                            .build()
                        client.newCall(request).execute().use { response ->
                            if (response.isSuccessful) {
                                val bodyString = response.body?.string()
                                if (!bodyString.isNullOrEmpty()) {
                                    val parsed = PresetSyllabusLoader.parseSingleSubjectJson(bodyString)
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        remoteParsedPreviewState.value = parsed
                                        isLoadingRemotePreview.value = false
                                    }
                                } else {
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        isLoadingRemotePreview.value = false
                                    }
                                }
                            } else {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    isLoadingRemotePreview.value = false
                                }
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            isLoadingRemotePreview.value = false
                        }
                    }
                }
            } else {
                remoteParsedPreviewState.value = null
                isLoadingRemotePreview.value = false
            }
        }

        var customJsonInput by remember { mutableStateOf("") }
        // Tab index: 0 = Preset Books, 1 = Upload File / Custom Paste
        var importDialogTab by remember { mutableStateOf(0) }

        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.FileUpload, contentDescription = null, tint = Color(0xFF34D399))
                    Text("Import Course from File", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Dialog Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (importDialogTab == 0) Color.White.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable { importDialogTab = 0 }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Online Tracks", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (importDialogTab == 0) Color.White else Color.White.copy(alpha = 0.5f))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.5f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (importDialogTab == 1) Color.White.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable { importDialogTab = 1 }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Upload / Paste File Content", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (importDialogTab == 1) Color.White else Color.White.copy(alpha = 0.5f))
                        }
                    }

                    if (importDialogTab == 0) {
                        // Presets view from internal Tasks list and Online Repository
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Select a syllabus book file:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.6f))
                                
                                val isRefreshingRemoteFiles by viewModel.isRefreshingRemoteFiles.collectAsState()
                                
                                IconButton(
                                    onClick = { viewModel.refreshRemoteSyllabusFiles() },
                                    modifier = Modifier.size(28.dp).testTag("btn_refresh_remote_syllabus"),
                                    enabled = !isRefreshingRemoteFiles
                                ) {
                                    if (isRefreshingRemoteFiles) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 1.5.dp,
                                            color = Color(0xFF34D399)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "Refresh from GitHub",
                                            tint = Color(0xFF34D399),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            
                            val remoteSyllabusFiles by viewModel.remoteSyllabusFiles.collectAsState()
                            val remoteRefreshError by viewModel.remoteRefreshError.collectAsState()

                            // Scrollable list of files
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("ONLINE REPOSITORY (ni30x/Study-pro-material)", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.4f), letterSpacing = 1.sp)
                                
                                if (remoteSyllabusFiles.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.15f))
                                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                                            .padding(12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (remoteRefreshError != null) "Error: $remoteRefreshError" else "Tap Refresh (↻) above to fetch JEE, Class 11 & 12 syllabus tracks.",
                                            fontSize = 11.sp,
                                            color = if (remoteRefreshError != null) Color.Red.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.5f),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    remoteSyllabusFiles.forEach { remoteFile ->
                                        val isSelected = selectedRemoteFileForImport == remoteFile
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(
                                                    width = 1.dp,
                                                    color = if (isSelected) Color(0xFF34D399) else Color.White.copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .background(if (isSelected) Color(0xFF34D399).copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.3f))
                                                .clickable { 
                                                    selectedRemoteFileForImport = remoteFile
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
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
                                                        imageVector = Icons.Filled.CloudDownload,
                                                        contentDescription = null,
                                                        tint = if (isSelected) Color(0xFF34D399) else Color.White.copy(alpha = 0.5f),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Column {
                                                        Text(
                                                            text = remoteFile.name,
                                                            fontSize = 12.sp,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.8f)
                                                        )
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(
                                                                    when (remoteFile.folder) {
                                                                        "Class 11" -> Color(0xFF9E003A).copy(alpha = 0.35f)
                                                                        "Class 12" -> Color(0xFF008B8B).copy(alpha = 0.35f)
                                                                        else -> Color(0xFFA68C00).copy(alpha = 0.35f)
                                                                    }
                                                                )
                                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                                        ) {
                                                            Text(
                                                                text = remoteFile.folder,
                                                                fontSize = 8.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White
                                                            )
                                                        }
                                                    }
                                                }
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = "Selected",
                                                        tint = Color(0xFF34D399),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Preview Area for Selected Remote Syllabus
                            val activePreviewSubject = remoteParsedPreviewState.value

                            if (isLoadingRemotePreview.value) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.3f))
                                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF34D399)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Fetching course preview metadata...", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                                }
                            } else {
                                activePreviewSubject?.let { subject ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.3f))
                                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                            .padding(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color.White.copy(alpha = 0.15f))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            ) {
                                                Text(subject.code, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(subject.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("${subject.chapters.size} chapters • ${subject.chapters.flatMap { it.topics }.size} topics", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF34D399))
                                    }
                                }
                            }
                        }
                    } else if (importDialogTab == 1) {
                        // Custom Upload / Paste Tab
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // File picker launch card
                            Card(
                                onClick = { filePickerLauncher.launch("*/*") },
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("Select files from device", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        Text("Accepts multiple custom syllabus files", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                                    }
                                }
                            }

                            Text("Or paste raw syllabus file content directly:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.6f))
                            OutlinedTextField(
                                value = customJsonInput,
                                onValueChange = { customJsonInput = it },
                                placeholder = { Text("{\n  \"name\": \"Custom Course\",\n  \"code\": \"CC-101\",\n  \"description\": \"...\",\n  \"chapters\": []\n}", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color.White.copy(alpha = 0.4f)) },
                                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .testTag("custom_json_input"),
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                                    unfocusedContainerColor = Color.Black.copy(alpha = 0.3f),
                                    focusedIndicatorColor = Color(0xFF34D399),
                                    unfocusedIndicatorColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Select target column for imported course:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("11th", "12th", "JEE").forEach { cat ->
                            val isSelected = importCategory == cat
                            val catColor = when (cat) {
                                "11th" -> Color(0xFF9E003A) // Cranberry
                                "12th" -> Color(0xFF008B8B) // Dark Cyan
                                else -> Color(0xFFA68C00) // Dark Gold
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) catColor else Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .clickable { importCategory = cat }
                                    .padding(vertical = 10.dp)
                                    .testTag("import_category_selector_$cat"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (cat == "11th") "Class 11" else if (cat == "12th") "Class 12" else "JEE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (importDialogTab == 0) {
                            if (selectedRemoteFileForImport != null && remoteParsedPreviewState.value != null) {
                                // Import Selected Remote GitHub Book
                                viewModel.importSyllabusFromJson(remoteParsedPreviewState.value!!, importCategory)
                                showImportJsonDialog = false
                            }
                        } else if (importDialogTab == 1 && customJsonInput.isNotBlank()) {
                            // Import Pasted Custom JSON
                            val parsed = PresetSyllabusLoader.parseSingleSubjectJson(customJsonInput)
                            if (parsed != null) {
                                viewModel.importSyllabusFromJson(parsed, importCategory)
                                // Toast.makeText(context, "Successfully imported custom '${parsed.name}' syllabus to " + (if(importCategory == "11th") "Class 11" else if(importCategory == "12th") "Class 12" else "JEE") + "!", Toast.LENGTH_SHORT).show()
                                showImportJsonDialog = false
                            } else {
                                // Toast.makeText(context, "Format parsing failed. Please ensure standard syllabus file formatting.", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_import_json")
                ) {
                    Text("IMPORT SYLLABUS", color = Color(0xFF34D399), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) {
                    Text("CANCEL", color = Color.White.copy(alpha = 0.5f))
                }
            },
            containerColor = Color(0xFF0C0E14),
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 5. FILE IMPORT REAL-TIME PROGRESS OVERLAY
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
                        text = "Importing Syllabus",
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
            modifier = Modifier.testTag("import_progress_overlay_dialog")
        )
    }
}

@Composable
fun SyllabusColumn(
    title: String,
    subtitle: String,
    categoryBadge: String,
    badgeColor: Color,
    subjects: List<Subject>,
    chapters: List<Chapter>,
    topics: List<Topic>,
    onSubjectClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("syllabus_column_$categoryBadge")
    ) {
        // Header info
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            
            // Count Badge
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${subjects.size}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.4f)
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // Items list Column
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (subjects.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.15f))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tracks loaded.\nUse button below to add.",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.4f),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                subjects.forEach { subject ->
                    val chaptersForThisSubject = chapters.filter { it.subjectId == subject.id }
                    val totalCh = chaptersForThisSubject.size
                    val masteredCh = chaptersForThisSubject.count { it.status == "MASTERED" }
                    
                    val topicsForThisSubject = topics.filter { t -> chaptersForThisSubject.any { c -> c.id == t.chapterId } }
                    val progressVal = StudyViewModel.calculateTopicsProgress(topicsForThisSubject)
                    val bookComplete = progressVal >= 1f && totalCh > 0
                    
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (bookComplete) Color(0xFF10B981).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSubjectClick(subject.id) }
                            .testTag("subject_card_${subject.id}"),
                        colors = CardDefaults.cardColors(
                            containerColor = if (bookComplete) Color(0xFF10B981).copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (subject.code.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (bookComplete) Color(0xFF10B981).copy(alpha = 0.20f) else badgeColor.copy(alpha = 0.2f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = subject.code,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (bookComplete) Color(0xFF34D399) else badgeColor
                                        )
                                    }
                                } else {
                                    Box(modifier = Modifier.size(1.dp))
                                }
                                
                                Text(
                                    text = if (bookComplete) "Completed 🏆" else "$masteredCh/$totalCh Mastered",
                                    fontSize = 10.sp,
                                    color = if (bookComplete) Color(0xFF34D399) else Color.White.copy(alpha = 0.7f),
                                    fontWeight = if (bookComplete) FontWeight.Black else FontWeight.SemiBold
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            Text(
                                text = subject.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            LinearProgressIndicator(
                                progress = { progressVal },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),

                                color = if (bookComplete) Color(0xFF10B981) else badgeColor,
                                trackColor = Color.White.copy(alpha = 0.08f)
                            )
                        }
                    }
                }
            }
        }
    }
}
