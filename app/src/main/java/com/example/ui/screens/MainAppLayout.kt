package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LightPillar
import com.example.ui.components.PngSequenceBackground
import com.example.ui.viewmodel.StudyViewModel

// Tab identifiers
enum class AppTab {
    HOME,
    SYLLABUS,
    AI,
    PROFILE
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MainAppLayout(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    val tabHistory = remember { mutableStateListOf<AppTab>() }

    val onTabSelected: (AppTab) -> Unit = { targetTab ->
        if (activeTab != targetTab) {
            if (tabHistory.lastOrNull() != activeTab) {
                tabHistory.add(activeTab)
            }
            activeTab = targetTab
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var lastBackPressTime by remember { mutableStateOf(0L) }

    BackHandler(enabled = true) {
        if (tabHistory.isNotEmpty()) {
            val prevTab = tabHistory.removeAt(tabHistory.size - 1)
            activeTab = prevTab
        } else if (activeTab != AppTab.HOME) {
            tabHistory.clear()
            activeTab = AppTab.HOME
        } else {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastBackPressTime < 2000L) {
                (context as? android.app.Activity)?.finish()
            } else {
                lastBackPressTime = currentTime
            }
        }
    }

    val bgConfig by viewModel.backgroundConfig.collectAsState()
    val appConfig by viewModel.appConfig.collectAsState()

    val topColor = remember(bgConfig.topColorHex) { parseHexColor(bgConfig.topColorHex, Color(0xFF3B1ED4)) }
    val bottomColor = remember(bgConfig.bottomColorHex) { parseHexColor(bgConfig.bottomColorHex, Color(0xFF6F006B)) }

    // Auto-fallback activeTab if its visibility configuration is set to false in the JSON config
    LaunchedEffect(appConfig) {
        if (!appConfig.showNavHome && activeTab == AppTab.HOME) {
            activeTab = when {
                appConfig.showNavSyllabus -> AppTab.SYLLABUS
                appConfig.showNavPresets -> AppTab.AI
                appConfig.showNavProfile -> AppTab.PROFILE
                else -> AppTab.HOME
            }
        } else if (!appConfig.showNavSyllabus && activeTab == AppTab.SYLLABUS) {
            activeTab = when {
                appConfig.showNavHome -> AppTab.HOME
                appConfig.showNavPresets -> AppTab.AI
                appConfig.showNavProfile -> AppTab.PROFILE
                else -> AppTab.SYLLABUS
            }
        } else if (!appConfig.showNavPresets && activeTab == AppTab.AI) {
            activeTab = when {
                appConfig.showNavHome -> AppTab.HOME
                appConfig.showNavSyllabus -> AppTab.SYLLABUS
                appConfig.showNavProfile -> AppTab.PROFILE
                else -> AppTab.AI
            }
        } else if (!appConfig.showNavProfile && activeTab == AppTab.PROFILE) {
            activeTab = when {
                appConfig.showNavHome -> AppTab.HOME
                appConfig.showNavSyllabus -> AppTab.SYLLABUS
                appConfig.showNavPresets -> AppTab.AI
                else -> AppTab.PROFILE
            }
        }
    }

    var showIntro by remember { mutableStateOf(true) }

    if (showIntro) {
        IntroScreen(
            modifier = modifier,
            onIntroFinished = { showIntro = false }
        )
        return
    }

    val firebaseUser by viewModel.firebaseUser.collectAsState()

    if (firebaseUser == null) {
        GoogleSignInGate(
            viewModel = viewModel,
            modifier = modifier
        )
        return
    }

    // Root layout using Box to allow absolute bottom placement of floating capsule
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0C0E14)) // Elegant space background underlay
    ) {
        // --- LIVE AMBIENT BACKGROUND ---
        if (appConfig.showCustomBackground) {
            if (bgConfig.useSequence) {
                val seqFps = if (bgConfig.sequenceFolder == "custom_background") bgConfig.sequenceFps else bgConfig.rotationSpeed * 74.07f
                val seqAlpha = if (bgConfig.sequenceFolder == "custom_background") bgConfig.sequenceOpacity else bgConfig.intensity.coerceIn(0f, 1f)
                PngSequenceBackground(
                    modifier = Modifier.fillMaxSize(),
                    folderName = bgConfig.sequenceFolder,
                    fps = seqFps,
                    alpha = seqAlpha,
                    refreshTrigger = bgConfig.refreshTrigger
                )
            } else {
                LightPillar(
                    modifier = Modifier.fillMaxSize(),
                    topColor = topColor,
                    bottomColor = bottomColor,
                    intensity = bgConfig.intensity,
                    rotationSpeed = bgConfig.rotationSpeed,
                    interactive = bgConfig.interactive,
                    glowAmount = bgConfig.glowAmount,
                    pillarWidth = bgConfig.pillarWidth,
                    pillarHeight = bgConfig.pillarHeight,
                    noiseIntensity = bgConfig.noiseIntensity,
                    mixBlendMode = bgConfig.mixBlendMode,
                    pillarRotation = bgConfig.pillarRotation,
                    quality = bgConfig.quality
                )
            }
        }
        
        // --- CONTENT SWITCHER ---
        Crossfade(
            targetState = activeTab,
            label = "tab_crossfade",
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding() // Protects active screens/buttons from overlaying with status bar/notch while letting the background bleed edge-to-edge
        ) { tab ->
            when (tab) {
                AppTab.HOME -> HomeScreen(
                    viewModel = viewModel,
                    onNavigateToSyllabus = { onTabSelected(AppTab.SYLLABUS) }
                )
                AppTab.SYLLABUS -> SyllabusScreen(
                    viewModel = viewModel
                )
                AppTab.AI -> AiScreen(
                    viewModel = viewModel
                )
                AppTab.PROFILE -> ProfileScreen(
                    viewModel = viewModel
                )
            }
        }

        // --- 2D CAPSULE GLASSMORPHIC BOTTOM NAVIGATION BAR ---
        // Aligned absolute bottom center, fixed padding, safe draw preventing clipping
        val isKeyboardVisible = WindowInsets.isImeVisible
        if (!isKeyboardVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding() // Protects virtual software gesture navigation bar
                    .padding(bottom = 16.dp, start = 18.dp, end = 18.dp)
                    .fillMaxWidth()
                    .wrapContentHeight(),
                contentAlignment = Alignment.Center
            ) {
                // Capsule Frame
                Surface(
                    modifier = Modifier
                        .wrapContentSize()
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(28.dp),
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.5f),
                            spotColor = Color.Black.copy(alpha = 0.6f)
                        )
                        .background(
                            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xE61E212E), // Premium 90% opacity frosted glass look
                                    Color(0xF20C0E14)  // Premium 95% opacity deep glass base
                                )
                            ),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .border(
                            width = 1.2.dp,
                            color = Color.White.copy(alpha = 0.22f), // Beautiful thin glossy highlight on glass edge
                            shape = RoundedCornerShape(28.dp)
                        )
                        .testTag("glassmorphic_navigation_bar"),
                    color = Color.Transparent, // Let the custom background brush shine through
                    shape = RoundedCornerShape(28.dp),
                    tonalElevation = 0.dp
                ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .wrapContentWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tab 1: HOME
                    CapsuleNavItem(
                        selected = activeTab == AppTab.HOME,
                        onClick = { onTabSelected(AppTab.HOME) },
                        activeIcon = Icons.Filled.Home,
                        inactiveIcon = Icons.Outlined.Home,
                        label = "Home",
                        tag = "tab_home"
                    )

                    // Tab 2: SYLLABUS
                    CapsuleNavItem(
                        selected = activeTab == AppTab.SYLLABUS,
                        onClick = { onTabSelected(AppTab.SYLLABUS) },
                        activeIcon = Icons.Filled.Book,
                        inactiveIcon = Icons.Outlined.Book,
                        label = "Syllabus",
                        tag = "tab_syllabus"
                    )

                    // Tab 3: AI
                    CapsuleNavItem(
                        selected = activeTab == AppTab.AI,
                        onClick = { onTabSelected(AppTab.AI) },
                        activeIcon = Icons.Filled.AutoAwesome,
                        inactiveIcon = Icons.Outlined.AutoAwesome,
                        label = "AI",
                        tag = "tab_ai"
                    )

                    // Tab 4: PROFILE
                    CapsuleNavItem(
                        selected = activeTab == AppTab.PROFILE,
                        onClick = { onTabSelected(AppTab.PROFILE) },
                        activeIcon = Icons.Filled.Person,
                        inactiveIcon = Icons.Outlined.Person,
                        label = "Profile",
                        tag = "tab_profile"
                    )
                }
            }
        }
    }
    }
}

@Composable
fun CapsuleNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    label: String,
    tag: String
) {
    // Selected indicator styling: glassmorphic white highlighted capsule
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (selected) activeIcon else inactiveIcon,
                contentDescription = label,
                tint = if (selected) Color.White else Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
            
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally()
            ) {
                Row {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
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
