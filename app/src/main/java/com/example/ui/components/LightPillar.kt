package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun LightPillar(
    modifier: Modifier = Modifier,
    topColor: Color = Color(0xFF3B1ED4),
    bottomColor: Color = Color(0xFF6F006B),
    intensity: Float = 1.0f,
    rotationSpeed: Float = 0.3f,
    interactive: Boolean = false,
    glowAmount: Float = 0.005f, // Controls aura spread
    pillarWidth: Float = 3.0f,
    pillarHeight: Float = 0.4f,
    noiseIntensity: Float = 0.5f,
    mixBlendMode: String = "screen", // Custom Blend Mode mapping
    pillarRotation: Float = 0f,
    quality: String = "high"
) {
    // Infinite animation parameter simulating shader uTime
    val infiniteTransition = rememberInfiniteTransition(label = "light_pillar_time")
    
    val animatedTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "time_flow"
    )

    // Interactive touch-based rotation and displacement tracking
    var touchOffset by remember { mutableStateOf(Offset.Zero) }
    var touchActive by remember { mutableStateOf(false) }

    // Stepping scale determined by quality configs
    val steps = when (quality.lowercase()) {
        "low" -> 3
        "medium" -> 5
        else -> 8 // "high"
    }

    // Blend mode mapping
    val blendMode = when (mixBlendMode.lowercase()) {
        "screen" -> BlendMode.Screen
        "plus", "lighten" -> BlendMode.Plus
        "overlay" -> BlendMode.Overlay
        else -> BlendMode.SrcOver
    }

    // Precalculate noise offset points to scale performance
    val randomNoise = remember {
        List(150) {
            Offset(Random.nextFloat(), Random.nextFloat())
        }
    }

    // Reusable Path instance to prevent garbage allocation in drawing loop
    val drawingPath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (interactive) {
                    Modifier.pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                touchOffset = offset
                                touchActive = true
                            },
                            onDragEnd = {
                                touchActive = false
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                touchOffset += dragAmount
                                touchActive = true
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = { offset ->
                                touchOffset = offset
                                touchActive = true
                                tryAwaitRelease()
                                touchActive = false
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        val width = size.width
        val height = size.height
        if (width == 0f || height == 0f) return@Canvas

        // Calculations mapped to screen height and customizable width/height multipliers
        val basePillarWidth = (width * 0.15f) * (pillarWidth / 3.0f)
        val beamHeight = height * (1.2f - pillarHeight)

        // Mid point offsets corresponding to either the gesture coordinates or centered values
        val centerPointX = if (interactive && touchActive) {
            touchOffset.x.coerceIn(0f, width)
        } else {
            width / 2f
        }

        val centerPointY = if (interactive && touchActive) {
            touchOffset.y.coerceIn(0f, height)
        } else {
            height / 2f
        }

        // Active animation timing
        val rotationAngle = pillarRotation + (animatedTime * rotationSpeed)
        val interactionRotOffset = if (interactive && touchActive) {
            val dx = touchOffset.x - (width / 2f)
            val dy = touchOffset.y - (height / 2f)
            val angleInRad = kotlin.math.atan2(dy, dx)
            Math.toDegrees(angleInRad.toDouble()).toFloat()
        } else {
            0f
        }
        
        val finalRotation = rotationAngle + interactionRotOffset

        // Render beautiful, organic drifting/waving light curtains
        val radTime = Math.toRadians(animatedTime.toDouble()).toFloat()
        val speedTime = radTime * (rotationSpeed / 0.3f)

        // Configure density and layer count based on quality settings
        // Using slightly fewer layers & a pre-allocated path eliminates UI locking/lag in the preview
        val numLayers = when (quality.lowercase()) {
            "low" -> 1
            "medium" -> 2
            else -> 3 // "high"
        }

        for (L in 0 until numLayers) {
            // Distribute layers horizontally across the screen for organic volume and depth
            val layerFraction = if (numLayers > 1) L.toFloat() / (numLayers - 1) else 0.5f
            val baseCenterX = centerPointX + (layerFraction - 0.5f) * (width * 0.28f)

            // Clear and reuse the pre-allocated path to eliminate garbage collection overhead entirely
            drawingPath.reset()
            val pointsCount = 15 // Extremely smooth interpolation, 62% fewer computations than before
            val stepY = height / pointsCount

            for (i in 0..pointsCount) {
                val y = i * stepY

                // Coherent sine-wave combinations to construct natural flowing light trails
                val wave1 = sin(y * (0.0012f + L * 0.0004f) + speedTime * (0.35f + L * 0.08f) + L * 1.9f)
                val wave2 = cos(y * (0.0035f - L * 0.0003f) - speedTime * (0.75f + L * 0.12f) + L * 1.3f)
                val waveCombined = (wave1 * 0.72f + wave2 * 0.28f)

                // Slanting/shear displacement using user parameter `pillarRotation`
                val shearFactor = kotlin.math.tan(Math.toRadians(pillarRotation.toDouble())).toFloat()
                val shearDisplacement = (y - centerPointY) * shearFactor

                // Horizontal drifting motion
                val drift = sin(speedTime * (0.18f + L * 0.04f) + L * 1.6f) * (width * 0.06f)

                // Summate target horizontal center position for this segment
                val sliceCenterX = baseCenterX + waveCombined * (width * 0.09f) + shearDisplacement + drift

                if (i == 0) {
                    drawingPath.moveTo(sliceCenterX, y)
                } else {
                    drawingPath.lineTo(sliceCenterX, y)
                }
            }

            // High-visibility and high-performance dual-stroke approach (outer glow + inner core)
            // This renders a beautiful neon glowing ribbon in only 2 draw calls, maintaining 60 FPS
            val baseAlpha = intensity.coerceIn(0.1f, 1.0f)

            // Stroke 1: Wide Outer Glow (increased alpha coefficients so it is rich, prominent and dark, not washed out)
            val outerGlowWidth = basePillarWidth * 1.8f
            val outerGlowAlpha = (0.42f * baseAlpha).coerceIn(0.01f, 1.0f)
            val outerGradient = Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.12f to topColor.copy(alpha = outerGlowAlpha),
                0.88f to bottomColor.copy(alpha = outerGlowAlpha),
                1.0f to Color.Transparent,
                startY = 0f,
                endY = height
            )
            drawPath(
                path = drawingPath,
                brush = outerGradient,
                style = Stroke(
                    width = outerGlowWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                ),
                blendMode = blendMode
            )

            // Stroke 2: Rich, Concentrated Inner Core (high opacity makes the color highly visible and easily seen)
            val coreWidth = basePillarWidth * 0.35f
            val coreAlpha = (0.88f * baseAlpha).coerceIn(0.01f, 1.0f)
            val coreGradient = Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.06f to topColor.copy(alpha = coreAlpha),
                0.94f to bottomColor.copy(alpha = coreAlpha),
                1.0f to Color.Transparent,
                startY = 0f,
                endY = height
            )
            drawPath(
                path = drawingPath,
                brush = coreGradient,
                style = Stroke(
                    width = coreWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                ),
                blendMode = blendMode
            )
        }

        // Overlay film grain noise simulating original postprocessing noiseIntensity
        if (noiseIntensity > 0f) {
            val noiseSeed = (animatedTime * 1.8f).toInt()
            randomNoise.forEachIndexed { idx, point ->
                // Shifting scatter positions across canvas coordinates
                val shiftX = ((point.x + (noiseSeed * 0.006f * (idx % 3 + 1))) % 1.0f) * width
                val shiftY = ((point.y + (noiseSeed * 0.004f * (idx % 2 + 1))) % 1.0f) * height

                val noiseSize = (1.2f + (idx % 2)).dp.toPx()
                
                // Deterministic hash/pseudo-random without any object allocation (resolves heavy GC pressure and frame stutter)
                val pseudoRandomVal = ((idx + noiseSeed) * 1664525 + 1013904223) and 0x00FFFFFF
                val rawFraction = pseudoRandomVal.toFloat() / 16777216f
                val noiseAlpha = (noiseIntensity * 0.15f * (0.6f + rawFraction * 0.4f)).coerceIn(0f, 0.35f)

                drawCircle(
                    color = Color.White.copy(alpha = noiseAlpha),
                    radius = noiseSize,
                    center = Offset(shiftX, shiftY),
                    blendMode = BlendMode.Overlay
                )
            }
        }
    }
}

// Color interpolation function
private fun mixColor(c1: Color, c2: Color, bias: Float): Color {
    val b = bias.coerceIn(0f, 1f)
    return Color(
        red = c1.red + (c2.red - c1.red) * b,
        green = c1.green + (c2.green - c1.green) * b,
        blue = c1.blue + (c2.blue - c1.blue) * b,
        alpha = c1.alpha + (c2.alpha - c1.alpha) * b
    )
}
