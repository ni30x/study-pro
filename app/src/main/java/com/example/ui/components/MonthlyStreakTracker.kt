package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudyDay
import com.example.ui.viewmodel.StudyViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun MonthlyStreakTracker(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val studyDays by viewModel.studyDays.collectAsState()
    val currentStreak by viewModel.currentStreak.collectAsState()

    // Calendar navigation state
    var calendarOffset by remember { mutableStateOf(0) }

    // Selected month calculations
    val selectedCalendar = remember(calendarOffset) {
        Calendar.getInstance().apply {
            add(Calendar.MONTH, calendarOffset)
        }
    }

    val year = selectedCalendar.get(Calendar.YEAR)
    val month = selectedCalendar.get(Calendar.MONTH)
    val monthName = remember(selectedCalendar) {
        selectedCalendar.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault()) ?: ""
    }
    
    val daysInMonth = selectedCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)

    // Generate consecutive sequential days of the month to build a premium clean grid
    val daysList = remember(year, month, daysInMonth, studyDays) {
        (1..daysInMonth).map { day ->
            val dateStr = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
            val dbDay = studyDays.find { it.date == dateStr }
            
            val todayCal = Calendar.getInstance()
            val isFuture = if (year > todayCal.get(Calendar.YEAR)) {
                true
            } else if (year == todayCal.get(Calendar.YEAR) && month > todayCal.get(Calendar.MONTH)) {
                true
            } else if (year == todayCal.get(Calendar.YEAR) && month == todayCal.get(Calendar.MONTH)) {
                day > todayCal.get(Calendar.DAY_OF_MONTH)
            } else {
                false
            }

            Triple(day, dateStr, if (isFuture) "FUTURE" else dbDay)
        }
    }

    // Studied days count for progress bar & metrics
    val studiedDaysInMonthCount = remember(daysList) {
        daysList.count { (_, _, state) ->
            if (state is StudyDay) state.studied else false
        }
    }

    val completionRate = remember(studiedDaysInMonthCount, daysInMonth) {
        if (daysInMonth > 0) {
            (studiedDaysInMonthCount.toFloat() / daysInMonth.toFloat() * 100).toInt()
        } else {
            0
        }
    }

    // Active streak dates to draw the glowing rings around
    val activeStreakDates = remember(studyDays, currentStreak) {
        getActiveStreakDatesHelper(studyDays, currentStreak)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .testTag("monthly_streak_tracker_card"),
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. UNIFIED COMPACT SYMMETRIC HEADER: Navigation + Metrics + Streak Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left nav button (fully transparent, native click animation)
                IconButton(
                    onClick = { calendarOffset -= 1 },
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("btn_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Previous Month",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Center Column holds Month Year & Sub-Metrics (Prevents overlapping/cut-off)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$monthName $year".uppercase(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.testTag("month_name_title")
                    )
                    
                    Spacer(modifier = Modifier.height(2.dp))
                    
                    // Unified compact metrics line
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$studiedDaysInMonthCount/$daysInMonth DAYS",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.testTag("days_studied_fraction")
                        )
                        Text(
                            text = "•",
                            fontSize = 8.sp,
                            color = Color.White.copy(alpha = 0.3f)
                        )
                        Text(
                            text = "$completionRate% COMPLETED",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.testTag("completion_rate_percentage")
                        )
                        if (currentStreak > 0) {
                            Text(
                                text = "•",
                                fontSize = 8.sp,
                                color = Color.White.copy(alpha = 0.3f)
                            )
                            Text(
                                text = "🔥 $currentStreak ${if (currentStreak == 1) "DAY" else "DAYS"}",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFF9F0A),
                                modifier = Modifier.testTag("streak_count_hero")
                            )
                        }
                    }
                }

                // Right nav button (fully transparent, native click animation)
                IconButton(
                    onClick = { calendarOffset += 1 },
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("btn_next_month")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Next Month",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. MINIMALIST DOT GRAPH (Continuous chronological layout of the monthly days)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Render dots grouped in rows of 11 for highly compact visual density
                val dotsPerRow = 11
                val rows = daysList.chunked(dotsPerRow)

                rows.forEach { rowDays ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowDays.forEach { (dayNum, dateStr, state) ->
                            val isActiveStreak = activeStreakDates.contains(dateStr)

                            val studyLevel = when (state) {
                                "FUTURE" -> -1
                                is StudyDay -> {
                                    if (state.studied) {
                                        val level = state.notes.toIntOrNull() ?: 1
                                        if (level >= 3) 3 else if (level <= 1) 1 else level
                                    } else {
                                        0
                                    }
                                }
                                else -> 0
                            }

                            val dotColor = when (studyLevel) {
                                -1 -> Color(0xFF2E2E32) // Future day: medium/dark gray
                                0 -> Color(0xFF141416)  // Missed day: very dark gray
                                1 -> Color(0xFF52525B)  // Low activity: gray
                                2 -> Color(0xFFA1A1AA)  // Medium activity: light gray
                                3 -> Color(0xFFFFFFFF)  // High activity: bright white
                                else -> Color(0xFF141416)
                            }

                            // Circular visual representing one day
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(18.dp) // High density compact area
                                    .clickable(enabled = studyLevel != -1) {
                                        val nextLevel = when (studyLevel) {
                                            0 -> 1
                                            1 -> 2
                                            2 -> 3
                                            else -> 0
                                        }

                                        viewModel.logStudyState(
                                            date = dateStr,
                                            studied = nextLevel > 0,
                                            notes = nextLevel.toString()
                                        )

                                        val desc = when (nextLevel) {
                                            0 -> "Missed study day logged"
                                            1 -> "Low activity study logged"
                                            2 -> "Medium activity study logged"
                                            else -> "High study session completed! 🏆"
                                        }
                                        // Toast.makeText(context, "Day $dayNum: $desc", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                // Subtle active streak halo highlight container
                                Box(
                                    modifier = Modifier
                                        .size(if (isActiveStreak) 14.dp else 10.dp)
                                        .clip(CircleShape)
                                        .background(if (isActiveStreak) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                        .border(
                                            width = if (isActiveStreak) 1.dp else 0.dp,
                                            color = if (isActiveStreak) Color.White.copy(alpha = 0.5f) else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Visual filled dot (The core node of activity graph)
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                            }
                        }
                        
                        // Pad out the last row to maintain symmetry if it doesn't have 11 elements
                        if (rowDays.size < dotsPerRow) {
                            val paddingNeeded = dotsPerRow - rowDays.size
                            repeat(paddingNeeded) {
                                Spacer(modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getActiveStreakDatesHelper(days: List<StudyDay>, streakCount: Int): Set<String> {
    if (streakCount <= 0) return emptySet()
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val studiedDatesStr = days.filter { it.studied }.map { it.date }.toSet()
    
    val calendar = Calendar.getInstance()
    val todayStr = sdf.format(calendar.time)
    calendar.add(Calendar.DATE, -1)
    val yesterdayStr = sdf.format(calendar.time)
    
    val startStr = when {
        studiedDatesStr.contains(todayStr) -> todayStr
        studiedDatesStr.contains(yesterdayStr) -> yesterdayStr
        else -> return emptySet()
    }
    
    val streakDates = mutableSetOf<String>()
    try {
        val date = sdf.parse(startStr) ?: return emptySet()
        calendar.time = date
        for (i in 0 until streakCount) {
            val dStr = sdf.format(calendar.time)
            if (studiedDatesStr.contains(dStr)) {
                streakDates.add(dStr)
                calendar.add(Calendar.DATE, -1)
            } else {
                break
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return streakDates
}
