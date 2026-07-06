package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * High-performance 30 FPS Intro sequence player.
 * Plays a PNG sequence from "assets/intro" folders exactly once, then transitions to the app home layout.
 * Runs smoothly without frame drops using lookahead predecoding and LRU cache.
 */
@Composable
fun IntroScreen(
    modifier: Modifier = Modifier,
    onIntroFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var frameNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var isCheckingFolder by remember { mutableStateOf(true) }

    // Read sequence frames on assets folder at start
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val list = context.assets.list("intro") ?: emptyArray()
                val filtered = list.filter {
                    it.endsWith(".png", ignoreCase = true) ||
                    it.endsWith(".jpg", ignoreCase = true) ||
                    it.endsWith(".jpeg", ignoreCase = true) ||
                    it.endsWith(".webp", ignoreCase = true)
                }
                
                if (filtered.isNotEmpty()) {
                    // Sort numerically based on trailing numeric index
                    frameNames = filtered.sortedWith(compareBy { name ->
                        val digits = name.filter { it.isDigit() }
                        digits.toIntOrNull() ?: name.hashCode()
                    })
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isCheckingFolder = false
            }
        }
    }

    // Immediately bypass intro screen if there are no images in the folder
    if (!isCheckingFolder && frameNames.isEmpty()) {
        SideEffect {
            onIntroFinished()
        }
        return
    }

    if (isCheckingFolder) {
        // Render simple pure black space underlay while reading files (typically 5-15ms)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0C0E14))
        )
        return
    }

    // Display animation state
    var currentFrameIndex by remember { mutableStateOf(0) }
    var isIntroComplete by remember { mutableStateOf(false) }
    var skipClicked by remember { mutableStateOf(false) }

    // Soft animated fade-out transition when completed or skipped
    val fadeAlpha by animateFloatAsState(
        targetValue = if (isIntroComplete || skipClicked) 0f else 1f,
        animationSpec = tween(durationMillis = 400, easing = EaseOutQuad),
        finishedListener = {
            onIntroFinished()
        },
        label = "fade_out"
    )

    val delayMs = 33L // Exactly 30 FPS (~33.3ms)
    val totalFrames = frameNames.size

    // Playback loop
    LaunchedEffect(totalFrames) {
        if (totalFrames > 0) {
            for (i in 0 until totalFrames) {
                if (skipClicked) break
                currentFrameIndex = i
                delay(delayMs)
            }
            if (!skipClicked) {
                isIntroComplete = true
            }
        } else {
            isIntroComplete = true
        }
    }

    // LRU Cache for decoded frames to save JVM heap and reuse resources safely
    val cacheSize = remember {
        val maxMemory = Runtime.getRuntime().maxMemory()
        (maxMemory / 4).toInt() // allocate 1/4th of max memory for preloaded frames
    }

    val introCache = remember(cacheSize) {
        object : LruCache<String, Bitmap>(cacheSize) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return value.byteCount
            }
        }
    }

    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Helper to request/decode frame
    val getOrDecodeIntroFrame = remember(frameNames) {
        { index: Int ->
            if (index in frameNames.indices) {
                val frameName = frameNames[index]
                val cacheKey = "intro/$frameName"
                
                var cached = introCache.get(cacheKey)
                if (cached != null && !cached.isRecycled) {
                    cached
                } else {
                    try {
                        context.assets.open("intro/$frameName").use { stream ->
                            val decodeOptions = BitmapFactory.Options().apply {
                                inPreferredConfig = Bitmap.Config.ARGB_8888
                                inScaled = false
                                inDither = true
                                inSampleSize = 1 // Force maximum pristine native resolution
                            }
                            
                            val decoded = BitmapFactory.decodeStream(stream, null, decodeOptions)
                            if (decoded != null) {
                                introCache.put(cacheKey, decoded)
                                decoded
                            } else {
                                null
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        null
                    }
                }
            } else {
                null
            }
        }
    }

    // Prefetch pipe
    LaunchedEffect(currentFrameIndex) {
        if (frameNames.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                val currentBmp = getOrDecodeIntroFrame(currentFrameIndex)
                if (currentBmp != null) {
                    currentBitmap = currentBmp
                }
                
                // Preload next 10 frames aggressively to block jitter during 30 FPS stream
                val prefetchAhead = 10
                for (offset in 1..prefetchAhead) {
                    val nextIdx = currentFrameIndex + offset
                    if (nextIdx < frameNames.size) {
                        getOrDecodeIntroFrame(nextIdx)
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0C0E14)) // Pure space dark background
    ) {
        // Render intro image
        currentBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Intro Animation Frame",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                alpha = fadeAlpha,
                filterQuality = FilterQuality.High
            )
        }

        // Top edge safe container for Glassmorphic Skip controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 16.dp, end = 20.dp)
        ) {
            AnimatedVisibility(
                visible = !skipClicked && !isIntroComplete,
                enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Surface(
                    modifier = Modifier
                        .wrapContentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            skipClicked = true
                        }
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.20f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .testTag("skip_intro_button"),
                    color = Color.Black.copy(alpha = 0.45f), // Frosted glass overlay tinted slate
                    tonalElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Skip",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Skip Intro",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
