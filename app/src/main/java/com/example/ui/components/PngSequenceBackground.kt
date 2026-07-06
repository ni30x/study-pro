package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin


private var bitmapCacheGlobal: LruCache<String, Bitmap>? = null

private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
    val height = options.outHeight
    val width = options.outWidth
    var inSampleSize = 1

    if (height > reqHeight || width > reqWidth) {
        val halfHeight = height / 2
        val halfWidth = width / 2

        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

/**
 * Ultra-high-performance, double-buffered PNG sequence playing background.
 * Uses an JVM-level memory-capped LRU Cache and proactive lookahead background
 * preloading thread pools with full ARGB_8888 quality & high bicubic filtering to
 * completely eliminate jitter, memory thrashing, and dark area banding.
 */
@Composable
fun PngSequenceBackground(
    modifier: Modifier = Modifier,
    folderName: String = "lightray_sequence",
    fps: Float = 11.11f,
    alpha: Float = 1f,
    refreshTrigger: Long = 0L
) {
    val context = LocalContext.current
    val delayMs = remember(fps) { if (fps > 0f) (1000f / fps).toLong() else 0L }

    // Discover sequence frames inside the specified folder
    var frameNames by remember(folderName, refreshTrigger) { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(folderName, refreshTrigger) {
        withContext(Dispatchers.IO) {
            try {
                // Clear old stale cache entries immediately when background refreshes or changes
                bitmapCacheGlobal?.let { globalCache ->
                    synchronized(globalCache) {
                        globalCache.evictAll()
                    }
                }
                val isCustom = folderName == "custom_background" || folderName.startsWith("custom")
                val list = if (isCustom) {
                    val customDir = java.io.File(context.filesDir, folderName)
                    if (customDir.exists()) {
                        customDir.list() ?: emptyArray()
                    } else {
                        emptyArray()
                    }
                } else {
                    context.assets.list(folderName) ?: emptyArray()
                }
                // Target formats (png, jpg, webp)
                val filtered = list.filter {
                    it.endsWith(".png", ignoreCase = true) ||
                    it.endsWith(".jpg", ignoreCase = true) ||
                    it.endsWith(".jpeg", ignoreCase = true) ||
                    it.endsWith(".webp", ignoreCase = true)
                }
                if (filtered.isNotEmpty()) {
                    // Filter out empty or 0-byte placeholder files
                    val validFrames = filtered.filter { name ->
                        try {
                            if (isCustom) {
                                val file = java.io.File(java.io.File(context.filesDir, folderName), name)
                                file.exists() && file.length() > 0
                            } else {
                                context.assets.open("$folderName/$name").use { stream ->
                                    stream.read() != -1
                                }
                            }
                        } catch (e: Exception) {
                            false
                        }
                    }
                    if (validFrames.isNotEmpty()) {
                        // Intelligent numerical sorting: e.g., lightray_000 should come in order
                        frameNames = validFrames.sortedWith(compareBy { name ->
                            val digits = name.filter { it.isDigit() }
                            digits.toIntOrNull() ?: name.hashCode()
                        })
                    } else {
                        frameNames = emptyList()
                    }
                } else {
                    frameNames = emptyList()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                frameNames = emptyList()
            }
        }
    }

    // Animation runner & frame indexer
    var currentFrameIndex by remember { mutableStateOf(0) }
    val totalFrames = frameNames.size

    // Reset current index to 0 when folderName/refreshTrigger updates to avoid OutOfBounds
    LaunchedEffect(folderName, refreshTrigger) {
        currentFrameIndex = 0
    }

    LaunchedEffect(totalFrames, delayMs) {
        if (totalFrames > 1 && delayMs > 0) {
            while (true) {
                delay(delayMs)
                currentFrameIndex = (currentFrameIndex + 1) % totalFrames
            }
        }
    }

    // High performance memory-sensitive LRU Bitmap Cache (defined as static for global cache reuse)
    val cacheSize = remember {
        // App's available memory. Use up to 1/4th of available heap for smooth background experience
        val maxMemory = Runtime.getRuntime().maxMemory()
        (maxMemory / 4).toInt()
    }

    val bitmapCache = remember(cacheSize) {
        bitmapCacheGlobal ?: object : LruCache<String, Bitmap>(cacheSize) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return value.byteCount
            }
        }.also { bitmapCacheGlobal = it }
    }

    // UI state for the current rendered Frame Bitmap
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Helper functions to fetch / predecode bitmaps
    val getOrDecodeBitmap = remember(frameNames, folderName, refreshTrigger) {
        { index: Int ->
            if (frameNames.isNotEmpty()) {
                val circularIndex = index % frameNames.size
                val frameName = frameNames[circularIndex]
                val cacheKey = "$folderName/$refreshTrigger/$frameName"

                var cached: Bitmap? = null
                synchronized(bitmapCache) {
                    cached = bitmapCache.get(cacheKey)
                }

                if (cached != null && !cached!!.isRecycled) {
                    cached
                } else {
                    try {
                        val isCustom = folderName == "custom_background" || folderName.startsWith("custom")
                        
                        // Smart downsampling check - read bounds first to get dimensions without memory alloc
                        val sizeOptions = BitmapFactory.Options().apply {
                            inJustDecodeBounds = true
                        }
                        var sizeStream = if (isCustom) {
                            val f = java.io.File(java.io.File(context.filesDir, folderName), frameName)
                            java.io.FileInputStream(f)
                        } else {
                            context.assets.open("$folderName/$frameName")
                        }
                        sizeStream.use { stream ->
                            BitmapFactory.decodeStream(stream, null, sizeOptions)
                        }

                        // Target downsampled size max dimension 1080px to completely avoid frame drop and memory lags
                        val sampleSize = calculateInSampleSize(sizeOptions, 1080, 1080)

                        val inputStream = if (isCustom) {
                            val f = java.io.File(java.io.File(context.filesDir, folderName), frameName)
                            java.io.FileInputStream(f)
                        } else {
                            context.assets.open("$folderName/$frameName")
                        }
                        inputStream.use { stream ->
                            val options = BitmapFactory.Options().apply {
                                // Full 32-bit color depth prevents color banding/solarization in blacks/dark gradients
                                inPreferredConfig = Bitmap.Config.ARGB_8888
                                inSampleSize = sampleSize
                            }
                            val decoded = BitmapFactory.decodeStream(stream, null, options)
                            if (decoded != null) {
                                synchronized(bitmapCache) {
                                    bitmapCache.put(cacheKey, decoded)
                                }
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

    // Double-buffered display update & lookahead proactive prefetching pipeline
    LaunchedEffect(currentFrameIndex, frameNames) {
        if (frameNames.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                // Fetch/Decode the current frame immediately
                val currentBmp = getOrDecodeBitmap(currentFrameIndex)
                if (currentBmp != null) {
                    currentBitmap = currentBmp
                }

                // Proactively preload the next 6 frames in background threads
                // This eliminates any disk I/O latency when currentFrameIndex increments
                val lookaheadCount = 6
                for (i in 1..lookaheadCount) {
                    val nextIndex = (currentFrameIndex + i) % frameNames.size
                    getOrDecodeBitmap(nextIndex)
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (folderName == "lightray_sequence") {
            // Procedural ultra-high-fidelity LightRay animation
            val transition = rememberInfiniteTransition(label = "light_ray_anim")
            val timeFlow by transition.animateFloat(
                initialValue = 0f,
                targetValue = 20000f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 35000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "time"
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                if (width == 0f || height == 0f) return@Canvas

                val speedFactor = if (fps > 0f) (fps / 11.11f) else 1.0f
                val animTime = timeFlow * 0.03f * speedFactor

                // Elegant ambient underlay to match dark theme
                drawRect(color = Color(0xFF07090E))

                // Radiant focal center point located at the top center
                val originX = width / 2f
                val originY = -height * 0.12f

                // Large radial ambient purple background glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1E3A8A).copy(alpha = 0.35f * alpha),
                            Color(0xFF2E1045).copy(alpha = 0.08f * alpha),
                            Color.Transparent
                        ),
                        center = Offset(originX, originY),
                        radius = height * 0.9f
                    )
                )

                // 12 glowing segments radiating outward downwards
                val numRays = 12
                val rayLength = height * 1.6f

                for (i in 0 until numRays) {
                    // Spread angles evenly from 15deg to 165deg
                    val baseAngleDeg = 15f + i * (150f / (numRays - 1))
                    
                    // Sway each ray independently using phase differences
                    val phaseOffset = i * 2.3f
                    val swayMovement = sin(animTime * 0.04f + phaseOffset) * 5.5f
                    val currentAngleDeg = baseAngleDeg + swayMovement
                    
                    val angleRad = Math.toRadians(currentAngleDeg.toDouble()).toFloat()
                    
                    // Modulate ray thickness (breathing effect)
                    val rayHalfThicknessDeg = 4.2f + cos(animTime * 0.06f + phaseOffset) * 1.2f
                    val halfThicknessRad = Math.toRadians(rayHalfThicknessDeg.toDouble()).toFloat()

                    val x1 = originX + cos(angleRad - halfThicknessRad) * rayLength
                    val y1 = originY + sin(angleRad - halfThicknessRad) * rayLength

                    val x2 = originX + cos(angleRad + halfThicknessRad) * rayLength
                    val y2 = originY + sin(angleRad + halfThicknessRad) * rayLength

                    // Generate smooth radial colors matching premium cyber-synth hues
                    val color1 = when (i % 3) {
                        0 -> Color(0xFF60EFFF).copy(alpha = 0.32f * alpha) // Neon Turquoise/Cyan
                        1 -> Color(0xFF3B82F6).copy(alpha = 0.24f * alpha) // Radiant Arctic Blue
                        else -> Color(0xFF818CF8).copy(alpha = 0.20f * alpha) // Ambient Indigo
                    }
                    val color2 = when (i % 2) {
                        0 -> Color(0xFF6366F1).copy(alpha = 0.05f * alpha)
                        else -> Color(0xFF8B5CF6).copy(alpha = 0.01f * alpha)
                    }

                    val rayBrush = Brush.linearGradient(
                        colors = listOf(color1, color2, Color.Transparent),
                        start = Offset(originX, originY),
                        end = Offset((x1 + x2) / 2f, (y1 + y2) / 2f)
                    )

                    val rayPath = Path().apply {
                        moveTo(originX, originY)
                        lineTo(x1, y1)
                        lineTo(x2, y2)
                        close()
                    }

                    // Plus blend mode creates intense and beautiful light intersections
                    drawPath(
                        path = rayPath,
                        brush = rayBrush,
                        blendMode = BlendMode.Plus
                    )
                }

                // Smooth ambient dust specs floating in light (increases visual value and interest)
                val random = java.util.Random(99)
                for (p in 0 until 35) {
                    val startX = random.nextFloat() * width
                    val startY = random.nextFloat() * height
                    
                    val verticalDrift = -(animTime * (4f + random.nextFloat() * 12f)) % height
                    val dry = (startY + verticalDrift + height) % height
                    val sway = sin(animTime * 0.03f + p) * 12f
                    val drx = (startX + sway + width) % width

                    val sizePx = (1.2f + random.nextFloat() * 2.5f).dp.toPx()
                    val particleAlpha = (0.05f + random.nextFloat() * 0.15f) * alpha
                    
                    drawCircle(
                        color = Color.White.copy(alpha = particleAlpha),
                        radius = sizePx,
                        center = Offset(drx, dry),
                        blendMode = BlendMode.Screen
                    )
                }
            }
        } else if (folderName == "lightpillar_sequence") {
            // Procedural ultra-high-fidelity LightPillar animation
            val transition = rememberInfiniteTransition(label = "light_pillar_anim")
            val timeFlow by transition.animateFloat(
                initialValue = 0f,
                targetValue = 20000f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 35000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "time"
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                if (width == 0f || height == 0f) return@Canvas

                val speedFactor = if (fps > 0f) (fps / 11.11f) else 1.0f
                val animTime = timeFlow * 0.03f * speedFactor

                // Deep premium space underlay
                drawRect(color = Color(0xFF040509))

                // Atmospheric background radial glows
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0F172A).copy(alpha = 0.5f * alpha),
                            Color(0xFF1E1B4B).copy(alpha = 0.15f * alpha),
                            Color.Transparent
                        ),
                        center = Offset(width / 2f, height / 2f),
                        radius = height * 0.8f
                    )
                )

                // Render 3 flowing vertical light pillars with inner core + outer neon glow
                val pillars = listOf(
                    // (xFrac, widthMult, pulseSpeed, phase, topColor, bottomColor)
                    PillarConfig(0.50f, 1.2f, 0.04f, 0.0f, Color(0xFF00F5D4), Color(0xFF7B2CBF)), // Main cyan to purple pillar
                    PillarConfig(0.25f, 0.7f, 0.06f, 1.5f, Color(0xFF00BBFF), Color(0xFF9D4EDD)), // Left blue to violet
                    PillarConfig(0.75f, 0.7f, 0.05f, 3.1f, Color(0xFF38BDF8), Color(0xFFC77DFF))  // Right light-blue to lavender
                )

                pillars.forEach { pillar ->
                    val baseX = width * pillar.xFrac
                    // Horizontal slow swaying drift
                    val swayX = sin(animTime * 0.02f + pillar.phase) * (width * 0.04f)
                    val currentX = baseX + swayX

                    // Breathing width factor
                    val widthPulse = 0.85f + cos(animTime * pillar.pulseSpeed + pillar.phase) * 0.15f
                    val beamWidth = 45.dp.toPx() * pillar.widthMult * widthPulse

                    // --- DRAW OUTER GLOW ---
                    val outerGlowWidth = beamWidth * 2.2f
                    val outerGlowAlpha = (0.28f * alpha * (0.8f + sin(animTime * 0.05f + pillar.phase) * 0.15f)).coerceIn(0f, 1f)
                    
                    val outerBrush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            pillar.topColor.copy(alpha = outerGlowAlpha),
                            pillar.bottomColor.copy(alpha = outerGlowAlpha * 0.4f),
                            Color.Transparent
                        ),
                        start = Offset(currentX - outerGlowWidth / 2f, 0f),
                        end = Offset(currentX + outerGlowWidth / 2f, 0f)
                    )

                    drawRect(
                        brush = outerBrush,
                        topLeft = Offset(currentX - outerGlowWidth / 2f, 0f),
                        size = Size(outerGlowWidth, height),
                        blendMode = BlendMode.Plus
                    )

                    // --- DRAW INNER CORE ---
                    val coreWidth = beamWidth * 0.35f
                    val coreAlpha = (0.75f * alpha * (0.9f + cos(animTime * 0.07f + pillar.phase) * 0.1f)).coerceIn(0f, 1f)
                    
                    val coreBrush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = coreAlpha),
                            pillar.topColor.copy(alpha = coreAlpha * 0.8f),
                            Color.Transparent
                        ),
                        start = Offset(currentX - coreWidth / 2f, 0f),
                        end = Offset(currentX + coreWidth / 2f, 0f)
                    )

                    drawRect(
                        brush = coreBrush,
                        topLeft = Offset(currentX - coreWidth / 2f, 0f),
                        size = Size(coreWidth, height),
                        blendMode = BlendMode.Plus
                    )
                }

                // Smooth ambient dust specs floating upward (simulating moving light sparkles)
                val random = java.util.Random(42)
                for (p in 0 until 40) {
                    val startX = random.nextFloat() * width
                    val startY = random.nextFloat() * height
                    
                    // Drifting upward
                    val verticalDrift = -(animTime * (5f + random.nextFloat() * 10f)) % height
                    val dry = (startY + verticalDrift + height) % height
                    
                    // Sway side to side
                    val sway = sin(animTime * 0.035f + p) * 15f
                    val drx = (startX + sway + width) % width

                    val sizePx = (1.2f + random.nextFloat() * 3.0f).dp.toPx()
                    val particleAlpha = (0.06f + random.nextFloat() * 0.18f) * alpha
                    
                    // Choose sparkling colors
                    val pColor = when (p % 3) {
                        0 -> Color(0xFF00F5D4)
                        1 -> Color(0xFF38BDF8)
                        else -> Color.White
                    }

                    drawCircle(
                        color = pColor.copy(alpha = particleAlpha),
                        radius = sizePx,
                        center = Offset(drx, dry),
                        blendMode = BlendMode.Screen
                    )
                }
            }
        } else {
            // Draw regular PNG Sequence frames
            currentBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Live Ambient Animation Frame",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = alpha,
                    filterQuality = FilterQuality.High // High quality Bicubic filtering avoids pixelation during movement
                )
            }
        }
    }
}

private data class PillarConfig(
    val xFrac: Float,
    val widthMult: Float,
    val pulseSpeed: Float,
    val phase: Float,
    val topColor: Color,
    val bottomColor: Color
)
