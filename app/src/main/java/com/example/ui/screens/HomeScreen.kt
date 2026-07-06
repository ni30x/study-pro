package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import com.example.data.StudyDay
import com.example.ui.components.MonthlyStreakTracker
import com.example.ui.viewmodel.StudyViewModel
import java.text.SimpleDateFormat
import java.util.*

data class PieSlice(
    val subjectName: String,
    val shortLabel: String,
    val weight: Float,
    val completedTopics: Int,
    val totalTopics: Int,
    val percentage: Float,
    val sweepAngle: Float,
    val color: Color
)

data class SubjectTopicStat(
    val subjectName: String,
    val subjectCode: String,
    val shortLabel: String,
    val totalTopics: Int,
    val completedTopics: Int,
    val completionRate: Float
)

fun getSubjectShortLabel(name: String, code: String): String {
    if (code.isNotBlank()) {
        return code.trim()
    }
    val trimmed = name.trim()
    val words = trimmed.split(Regex("\\s+"))
    if (words.size > 1) {
        val initials = words.map { word ->
            word.firstOrNull { it.isLetter() } ?: ""
        }.joinToString("").uppercase(Locale.US)
        if (initials.isNotEmpty()) return initials.take(5)
    }
    return trimmed.take(4).uppercase(Locale.US)
}

@Composable
fun TopicPieChart(
    slices: List<PieSlice>,
    totalCompleted: Int,
    modifier: Modifier = Modifier,
    onChartClick: () -> Unit = {}
) {
    var animatedAngle by remember { mutableStateOf(0f) }
    var selectedSliceIndex by remember(slices) { mutableIntStateOf(0) }

    // Animated entry for slices
    LaunchedEffect(slices) {
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
        ) { value, _ ->
            animatedAngle = value
        }
    }

    val activeSlice = if (slices.isNotEmpty()) {
        slices.getOrNull(selectedSliceIndex % slices.size)
    } else {
        null
    }

    Box(
        modifier = modifier
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                if (slices.isNotEmpty()) {
                    selectedSliceIndex = (selectedSliceIndex + 1) % slices.size
                }
                onChartClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val margin = 16.dp.toPx()
            val baseRadius = (size.minDimension / 2f) - margin
            val thickWidth = 26.dp.toPx()
            val thinWidth = 6.dp.toPx()

            val thickRadius = baseRadius - (thickWidth / 2f)
            val thinRadius = baseRadius - (thinWidth / 2f)

            val sizeThick = Size(thickRadius * 2f, thickRadius * 2f)
            val topLeftThick = Offset(center.x - thickRadius, center.y - thickRadius)

            val sizeThin = Size(thinRadius * 2f, thinRadius * 2f)
            val topLeftThin = Offset(center.x - thinRadius, center.y - thinRadius)

            var startAngle = -90f
            slices.forEachIndexed { index, slice ->
                val sweep = slice.sweepAngle * animatedAngle
                if (sweep > 0f) {
                    val desiredGap = if (slices.size > 1) 3f else 0f

                    val thickShrinkAngle = desiredGap / 2f
                    val thinShrinkAngle = desiredGap / 2f

                    val thickSweep = (sweep - (2f * thickShrinkAngle)).coerceAtLeast(1f)
                    val thinSweep = (sweep - (2f * thinShrinkAngle)).coerceAtLeast(1f)

                    val thickStart = startAngle + thickShrinkAngle
                    val thinStart = startAngle + thinShrinkAngle

                    // 1. Soft glowing background (translucent and wider) with flat ends
                    drawArc(
                        color = slice.color.copy(alpha = 0.32f),
                        startAngle = thickStart,
                        sweepAngle = thickSweep,
                        useCenter = false,
                        topLeft = topLeftThick,
                        size = sizeThick,
                        style = Stroke(width = thickWidth, cap = StrokeCap.Butt)
                    )

                    // 2. Pure color outer thin arc with flat ends aligned to outer edge
                    drawArc(
                        color = slice.color,
                        startAngle = thinStart,
                        sweepAngle = thinSweep,
                        useCenter = false,
                        topLeft = topLeftThin,
                        size = sizeThin,
                        style = Stroke(width = thinWidth, cap = StrokeCap.Butt)
                    )

                    startAngle += sweep
                }
            }

            // Draw center helper circle when no slices or empty
            if (slices.isEmpty()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.1f),
                    radius = baseRadius - 10.dp.toPx(),
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
                )
            }
        }

        // Center labels styled EXACTLY like the user image - bolder, cleaner, and larger
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            if (activeSlice != null) {
                Text(
                    text = activeSlice.subjectName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 145.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(activeSlice.color)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${activeSlice.completedTopics} [${activeSlice.percentage.toInt()}%]",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            } else {
                Text(
                    text = "Total Completed",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$totalCompleted Done",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier,
    onNavigateToSyllabus: () -> Unit = {}
) {
    val syllabusProgress by viewModel.syllabusProgress.collectAsState()
    val subjects by viewModel.subjects.collectAsState()
    val chapters by viewModel.chapters.collectAsState()
    val topics by viewModel.topics.collectAsState()
    val appConfig by viewModel.appConfig.collectAsState()

    val displayFormat = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()) }
    val todayDisplayStr = remember { displayFormat.format(Date()) }
    var showCapsules by remember { mutableStateOf(false) }

    // Map each chapter to its parent Subject entity
    val chapterToSubject = remember(chapters, subjects) {
        chapters.associate { ch ->
            val sub = subjects.find { it.id == ch.subjectId }
            ch.id to sub
        }
    }

    val totalTopicsCount = topics.size
    val totalCompletedTopics = topics.count { it.completed }

    val subjectTopicAnalytics = remember(topics, chapters, chapterToSubject) {
        val grouped = topics.groupBy { chapterToSubject[it.chapterId] }
        grouped.map { (subject, topicList) ->
            val subjectName = subject?.name ?: "Unknown Subject"
            val subjectCode = subject?.code ?: ""
            val shortLabel = getSubjectShortLabel(subjectName, subjectCode)
            val total = topicList.size
            val completed = topicList.count { it.completed }
            
            val completionRate = StudyViewModel.calculateTopicsProgress(topicList)
            
            SubjectTopicStat(
                subjectName = subjectName,
                subjectCode = subjectCode,
                shortLabel = shortLabel,
                totalTopics = total,
                completedTopics = completed,
                completionRate = completionRate
            )
        }.sortedByDescending { it.completedTopics }
    }

    // Pro designer palettes directly matched from "Fiery Ocean", "Olive Garden Feast", "Fresh Greens", "Ocean Sunset", and "Ocean Blue Serenity"
    // mixing rich muted shades, earthy greens, soft warm ambers, dark teals, and tranquil blues for a cohesive luxury look.
    val graphColors = remember {
        listOf(
            Color(0xFF6B9AC4), // Muted Ice Blue (Fiery Ocean)
            Color(0xFFB22222), // Deep Brick Red (Fiery Ocean)
            Color(0xFF6B7A49), // Herb Sage Olive (Olive Garden Feast)
            Color(0xFFD49E6A), // Sandy Camel Gold (Olive Garden Feast)
            Color(0xFF1B858F), // Deep Oceanic Teal (Ocean Sunset)
            Color(0xFFE5D5B3), // Warm Sand Linen (Ocean Sunset)
            Color(0xFFFAF0DD), // Delicate Cream Vanilla (Fresh Greens)
            Color(0xFF0F3A5F), // Abyssal Navy Blue (Fiery Ocean)
            Color(0xFFCE5D12), // sunset Clay Amber (Ocean Sunset)
            Color(0xFF5E8C5A), // Fresh Leaf Green (Fresh Greens)
            Color(0xFF0B7ABB), // Deep Sky Blue (Ocean Blue Serenity)
            Color(0xFF72DCEB), // Soft Pastel Turquoise (Ocean Blue Serenity)
            Color(0xFFA0522D), // Siena Burnished Clay (Fresh Greens)
            Color(0xFFA8311B)  // Rust Earthy Crimson (Ocean Sunset)
        )
    }

    // Dynamic generation of pie chart slices reflecting relative weights of completed topics (or all topics if zero completed)
    val slices = remember(subjectTopicAnalytics, totalCompletedTopics, totalTopicsCount, graphColors) {
        val totalWeight = if (totalCompletedTopics > 0) {
            totalCompletedTopics.toFloat()
        } else {
            totalTopicsCount.toFloat()
        }

        subjectTopicAnalytics.mapIndexed { index, stat ->
            val weight = if (totalCompletedTopics > 0) stat.completedTopics.toFloat() else stat.totalTopics.toFloat()
            val rawPercentage = if (totalWeight > 0) weight / totalWeight else 0f
            val sweepAngle = rawPercentage * 360f
            
            // Completion rate percentage of tasks inside this specific subject
            val completionRatePercent = if (stat.totalTopics > 0) {
                (stat.completedTopics.toFloat() / stat.totalTopics.toFloat()) * 100f
            } else {
                0f
            }
            
            val sliceColor = graphColors[index % graphColors.size]
            PieSlice(
                subjectName = stat.subjectName,
                shortLabel = stat.shortLabel,
                weight = weight,
                completedTopics = stat.completedTopics,
                totalTopics = stat.totalTopics,
                percentage = completionRatePercent,
                sweepAngle = sweepAngle,
                color = sliceColor
            )
        }.filter { it.sweepAngle > 0f }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .testTag("home_screen_column"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // --- HEADER ---
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = todayDisplayStr.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Honest Accountability",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                )
            }
        }

        // --- MONTHLY STREAK TRACKER ---
        item {
            MonthlyStreakTracker(
                viewModel = viewModel,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // --- TOPIC ANALYTICS & COMPLEX PIE CHART ---
        if (appConfig.showTopicsAnalyticsCard) {
            item {
                Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                    .testTag("topics_analytics_card"),
                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column {
                        Text(
                            text = "Syllabus Weight & Completion",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }

                    if (subjectTopicAnalytics.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.4f),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "No syllabus topics imported yet.",
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tap on 'Syllabus' below to load or paste a syllabus!",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.4f)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TopicPieChart(
                                slices = slices,
                                totalCompleted = totalCompletedTopics,
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .testTag("topics_pie_chart"),
                                onChartClick = {
                                    if (appConfig.showAllTasksButton) {
                                        showCapsules = !showCapsules
                                    }
                                }
                            )

                            // Glassmorphic toggle hint button below the graph for superior UX
                            if (appConfig.showAllTasksButton) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .clickable { showCapsules = !showCapsules }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                        .testTag("toggle_capsules_hint"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                 ) {
                                    Text(
                                        text = if (showCapsules) "Tap graph to hide detailed tasks" else "Tap graph to expand detailed tasks",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = if (showCapsules) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            if (appConfig.showAllTasksButton) {
                                AnimatedVisibility(
                                    visible = showCapsules,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Divider(color = Color.White.copy(alpha = 0.1f))

                                    Text(
                                        text = "SUBJECT COMPLETED STATUS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            color = Color.White.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    subjectTopicAnalytics.forEachIndexed { index, stat ->
                                        val sliceColor = graphColors[index % graphColors.size]
                                        val rankLabel = when (index) {
                                            0 -> "🏆 #1 Most Done"
                                            1 -> "🥈 #2"
                                            2 -> "🥉 #3"
                                            else -> "🏅 #${index + 1}"
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(12.dp))
                                                .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
                                                .padding(14.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f, fill = false)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(sliceColor)
                                                    )
                                                    Text(
                                                        text = if (stat.subjectCode.isNotBlank()) "${stat.subjectCode} - ${stat.subjectName}" else stat.subjectName,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(sliceColor.copy(alpha = 0.15f))
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = rankLabel,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = sliceColor
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${stat.completedTopics} of ${stat.totalTopics} tasks completed",
                                                    fontSize = 11.sp,
                                                    color = Color.White.copy(alpha = 0.7f)
                                                )
                                                Text(
                                                    text = "%.0f%% subject done".format(Locale.US, stat.completionRate * 100f),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))

                                            LinearProgressIndicator(
                                                progress = { stat.completionRate },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp),

                                                color = sliceColor,
                                                trackColor = Color.White.copy(alpha = 0.08f)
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

        // --- SYLLABUS OVERALL MASTERY RADIAL / LINEAR PROGRESS ---
        if (appConfig.showSyllabusMasteryCard) {
            item {
                Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                    .testTag("progress_card"),
                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Syllabus Mastery",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = Color.White)
                            )
                        }
                        val percentage = (syllabusProgress * 100).toInt()
                        Text(
                            text = "$percentage%",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LinearProgressIndicator(
                        progress = { syllabusProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .testTag("overall_progress_bar"),
                        color = Color(0xFF818CF8), // beautiful indigo glow indicator
                        trackColor = Color.White.copy(alpha = 0.15f) // transparent track
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    val masteredCount = chapters.count { it.status == "MASTERED" }
                    val totalChapters = chapters.size

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$masteredCount / $totalChapters Chapters Mastered",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "View details →",
                            fontSize = 13.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { onNavigateToSyllabus() }
                                .testTag("btn_go_to_syllabus")
                        )
                    }
                }
            }
        }
    }
    }
}
