package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ListeningViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.OfflineAmber
import com.example.ui.theme.SpeakingTeal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CoreVisualState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    OFFLINE
}

private const val TICK_COUNT = 36
private const val WAVE_COUNT = 32
private const val PARTICLE_COUNT = 10

private val TICK_COS = FloatArray(TICK_COUNT) { cos(it * (2.0 * PI / TICK_COUNT)).toFloat() }
private val TICK_SIN = FloatArray(TICK_COUNT) { sin(it * (2.0 * PI / TICK_COUNT)).toFloat() }
private val WAVE_ANGLES = FloatArray(WAVE_COUNT) { (it * 2.0 * PI / WAVE_COUNT).toFloat() }
private val WAVE_COS = FloatArray(WAVE_COUNT) { cos(WAVE_ANGLES[it]) }
private val WAVE_SIN = FloatArray(WAVE_COUNT) { sin(WAVE_ANGLES[it]) }

private val ARC_STROKE_OUTER = Stroke(width = 3.5f, cap = StrokeCap.Round)
private val ARC_STROKE_INNER = Stroke(width = 2.6f, cap = StrokeCap.Round)
private val ELLIPSE_STROKE_A = Stroke(width = 1.4f)
private val ELLIPSE_STROKE_B = Stroke(width = 1.3f)
private val RIM_STROKE = Stroke(width = 2.2f)

@Composable
fun HolographicCore(
    state: CoreVisualState,
    modifier: Modifier = Modifier,
    coreSize: Dp = 240.dp,
    amplitude: Float = 0f,
    animate: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    // Hold State<Float> objects instead of delegated properties so reads stay inside draw phase
    // and trigger zero recompositions per animation frame. When animate=false (e.g., cold-start frame 1),
    // skip creating infinite transitions so SurfaceSyncGroup finishes promptly.
    val primaryRotationState: State<Float>
    val secondaryRotationState: State<Float>
    val pulseState: State<Float>
    val wavePhaseState: State<Float>

    if (animate) {
        val infiniteTransition = rememberInfiniteTransition(label = "holo_core")
        primaryRotationState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        CoreVisualState.THINKING -> 4200
                        CoreVisualState.LISTENING -> 6500
                        CoreVisualState.SPEAKING -> 5000
                        CoreVisualState.OFFLINE -> 24000
                        CoreVisualState.IDLE -> 16000
                    },
                    easing = LinearEasing
                )
            ),
            label = "primary_rot"
        )
        secondaryRotationState = infiniteTransition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        CoreVisualState.THINKING -> 3200
                        CoreVisualState.SPEAKING -> 4000
                        CoreVisualState.LISTENING -> 5200
                        else -> 20000
                    },
                    easing = LinearEasing
                )
            ),
            label = "secondary_rot"
        )
        pulseState = infiniteTransition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.10f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        CoreVisualState.LISTENING -> 700
                        CoreVisualState.SPEAKING -> 480
                        CoreVisualState.THINKING -> 900
                        else -> 2200
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        wavePhaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == CoreVisualState.SPEAKING || state == CoreVisualState.LISTENING) 1100 else 3200,
                    easing = LinearEasing
                )
            ),
            label = "wave_phase"
        )
    } else {
        primaryRotationState = remember { mutableFloatStateOf(0f) }
        secondaryRotationState = remember { mutableFloatStateOf(0f) }
        pulseState = remember { mutableFloatStateOf(1f) }
        wavePhaseState = remember { mutableFloatStateOf(0f) }
    }

    val accentPrimary = when (state) {
        CoreVisualState.LISTENING -> ListeningViolet
        CoreVisualState.SPEAKING -> SpeakingTeal
        CoreVisualState.THINKING -> IceCyan
        CoreVisualState.OFFLINE -> OfflineAmber
        CoreVisualState.IDLE -> NeonCyan
    }

    val accentSecondary = when (state) {
        CoreVisualState.LISTENING -> NeonCyan
        CoreVisualState.SPEAKING -> ElectricBlue
        CoreVisualState.THINKING -> ElectricBlue
        CoreVisualState.OFFLINE -> Color(0xFFFF7A00)
        CoreVisualState.IDLE -> ElectricBlue
    }

    val surfaceColor = MaterialTheme.colorScheme.background
    val effectiveAmplitude = amplitude.coerceIn(0f, 1f)

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = false, radius = coreSize / 2),
            role = Role.Button,
            onClick = onClick
        )
    } else Modifier

    val stateLabel = when (state) {
        CoreVisualState.IDLE -> "Sushma AI core idle. Tap to activate voice assistant."
        CoreVisualState.LISTENING -> "Sushma AI is listening. Tap to stop."
        CoreVisualState.THINKING -> "Sushma AI is thinking."
        CoreVisualState.SPEAKING -> "Sushma AI is speaking. Tap to interrupt."
        CoreVisualState.OFFLINE -> "Sushma AI offline mode."
    }

    Box(
        modifier = modifier
            .size(coreSize)
            .semantics { contentDescription = stateLabel }
            .then(clickModifier)
            .drawWithCache {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                val sphereBaseR = maxR * 0.43f

                // Pre-allocated radial gradient shaders cached by layout size & accent colors
                val haloBrush = Brush.radialGradient(
                    colors = listOf(
                        accentPrimary.copy(alpha = 0.24f),
                        accentSecondary.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                )
                val sphereBrush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        accentPrimary.copy(alpha = 0.78f),
                        accentSecondary.copy(alpha = 0.52f),
                        surfaceColor.copy(alpha = 0.92f)
                    ),
                    center = Offset(center.x - sphereBaseR * 0.25f, center.y - sphereBaseR * 0.25f),
                    radius = sphereBaseR * 1.45f
                )
                val nucleusBrush = Brush.radialGradient(
                    colors = listOf(Color.White, accentPrimary.copy(alpha = 0.7f), Color.Transparent),
                    center = center,
                    radius = sphereBaseR * 0.46f
                )

                val outerArcR = maxR * 0.77f
                val outerTopLeft = Offset(center.x - outerArcR, center.y - outerArcR)
                val outerArcSize = Size(outerArcR * 2f, outerArcR * 2f)

                val innerArcR = maxR * 0.66f
                val innerTopLeft = Offset(center.x - innerArcR, center.y - innerArcR)
                val innerArcSize = Size(innerArcR * 2f, innerArcR * 2f)

                val tickRadius = maxR * 0.88f
                val waveBaseR = maxR * 0.50f
                val orbitRadius = maxR * 0.72f

                onDrawBehind {
                    val primaryRotation = primaryRotationState.value
                    val secondaryRotation = secondaryRotationState.value
                    val pulse = pulseState.value
                    val wavePhase = wavePhaseState.value

                    val dynamicBoost = when (state) {
                        CoreVisualState.LISTENING -> 0.25f + effectiveAmplitude * 0.75f
                        CoreVisualState.SPEAKING -> 0.45f + (sin(wavePhase * 3f) * 0.25f + 0.25f)
                        CoreVisualState.THINKING -> 0.35f
                        else -> 0.08f
                    }

                    // 1. Atmospheric Halo Glow
                    drawCircle(brush = haloBrush, radius = maxR * (0.94f + 0.06f * pulse), center = center)

                    // 2. Outer Telemetry Tick Ring (using precomputed trig tables)
                    rotate(degrees = primaryRotation * 0.35f, pivot = center) {
                        for (i in 0 until TICK_COUNT) {
                            val isMajor = i % 6 == 0
                            val innerR = tickRadius - (if (isMajor) maxR * 0.065f else maxR * 0.03f)
                            val cx = TICK_COS[i]
                            val cy = TICK_SIN[i]
                            drawLine(
                                color = if (isMajor) accentPrimary.copy(alpha = 0.8f) else accentSecondary.copy(alpha = 0.35f),
                                start = Offset(center.x + cx * innerR, center.y + cy * innerR),
                                end = Offset(center.x + cx * tickRadius, center.y + cy * tickRadius),
                                strokeWidth = if (isMajor) 2.2f else 1.2f,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // 3. Outer Segmented Holographic Arcs
                    rotate(degrees = primaryRotation, pivot = center) {
                        drawArc(accentPrimary.copy(alpha = 0.85f), 0f, 68f, false, outerTopLeft, outerArcSize, style = ARC_STROKE_OUTER)
                        drawArc(accentSecondary.copy(alpha = 0.6f), 115f, 82f, false, outerTopLeft, outerArcSize, style = ARC_STROKE_OUTER)
                        drawArc(accentPrimary.copy(alpha = 0.7f), 235f, 55f, false, outerTopLeft, outerArcSize, style = ARC_STROKE_OUTER)
                    }

                    // 4. Counter-Rotating Secondary Energy Ring
                    rotate(degrees = secondaryRotation, pivot = center) {
                        drawArc(accentSecondary.copy(alpha = 0.9f), 20f, 110f, false, innerTopLeft, innerArcSize, style = ARC_STROKE_INNER)
                        drawArc(IceCyan.copy(alpha = 0.65f), 170f, 95f, false, innerTopLeft, innerArcSize, style = ARC_STROKE_INNER)
                        drawArc(accentPrimary.copy(alpha = 0.45f), 295f, 40f, false, innerTopLeft, innerArcSize, style = ARC_STROKE_INNER)
                    }

                    // 5. Floating Orbital Particles
                    drawOrbitParticles(
                        center = center,
                        orbitRadius = orbitRadius,
                        phase = primaryRotation * (PI.toFloat() / 180f),
                        primary = accentPrimary,
                        secondary = accentSecondary
                    )

                    // 6. Voice-Reactive Radial Sound Wave Bars
                    for (i in 0 until WAVE_COUNT) {
                        val angle = WAVE_ANGLES[i]
                        val harmonic = (sin(angle * 4f + wavePhase * 2f) * 0.5f + 0.5f) *
                            (cos(angle * 3f - wavePhase) * 0.4f + 0.6f)
                        val barLen = maxR * (0.04f + dynamicBoost * 0.14f * harmonic)
                        val wx = WAVE_COS[i]
                        val wy = WAVE_SIN[i]
                        drawLine(
                            color = accentPrimary.copy(alpha = 0.35f + 0.55f * harmonic),
                            start = Offset(center.x + wx * waveBaseR, center.y + wy * waveBaseR),
                            end = Offset(center.x + wx * (waveBaseR + barLen), center.y + wy * (waveBaseR + barLen)),
                            strokeWidth = 2.6f,
                            cap = StrokeCap.Round
                        )
                    }

                    // 7. 3D Holographic Inner Sphere
                    val sphereR = sphereBaseR * (0.95f + 0.05f * pulse + dynamicBoost * 0.04f)
                    drawCircle(brush = sphereBrush, radius = sphereR, center = center)

                    // 8. 3D Latitude / Longitude Ellipses inside the Sphere
                    rotate(degrees = primaryRotation * 0.5f, pivot = center) {
                        drawOval(
                            color = Color.White.copy(alpha = 0.45f),
                            topLeft = Offset(center.x - sphereR * 0.92f, center.y - sphereR * 0.32f),
                            size = Size(sphereR * 1.84f, sphereR * 0.64f),
                            style = ELLIPSE_STROKE_A
                        )
                    }
                    rotate(degrees = secondaryRotation * 0.7f + 60f, pivot = center) {
                        drawOval(
                            color = IceCyan.copy(alpha = 0.45f),
                            topLeft = Offset(center.x - sphereR * 0.88f, center.y - sphereR * 0.38f),
                            size = Size(sphereR * 1.76f, sphereR * 0.76f),
                            style = ELLIPSE_STROKE_B
                        )
                    }

                    // 9. Luminous Specular Rim
                    drawCircle(
                        color = accentPrimary.copy(alpha = 0.9f),
                        radius = sphereR,
                        center = center,
                        style = RIM_STROKE
                    )

                    // 10. Bright Diamond Nucleus Core
                    val nucleusR = sphereR * 0.20f * pulse
                    drawCircle(brush = nucleusBrush, radius = sphereBaseR * 0.44f, center = center)
                    drawCircle(color = Color.White, radius = nucleusR * 0.65f, center = center)
                }
            },
        contentAlignment = Alignment.Center
    ) {}
}

private fun DrawScope.drawOrbitParticles(
    center: Offset,
    orbitRadius: Float,
    phase: Float,
    primary: Color,
    secondary: Color
) {
    for (i in 0 until PARTICLE_COUNT) {
        val angle = phase * (if (i % 2 == 0) 1f else -1.2f) + (i * (2f * PI.toFloat() / PARTICLE_COUNT))
        val radialOffset = orbitRadius + sin(phase * 2f + i) * 12f
        val pos = Offset(
            center.x + cos(angle) * radialOffset,
            center.y + sin(angle) * radialOffset
        )
        drawCircle(
            color = if (i % 2 == 0) primary.copy(alpha = 0.85f) else secondary.copy(alpha = 0.75f),
            radius = if (i % 3 == 0) 4.0f else 2.5f,
            center = pos
        )
    }
}

@Composable
fun SoundWaveVisualizer(
    active: Boolean,
    amplitude: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 24,
    barColor: Color = NeonCyan
) {
    val transition = rememberInfiniteTransition(label = "sound_wave")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing)
        ),
        label = "sw_phase"
    )

    Canvas(modifier = modifier) {
        val phase = phaseState.value
        val spacing = size.width / barCount
        val centerY = size.height / 2f
        val amp = if (active) amplitude.coerceIn(0.2f, 1f) else 0.08f
        for (i in 0 until barCount) {
            val wave = sin(phase * 2f + i * 0.55f) * 0.5f + 0.5f
            val centerBias = 1f - kotlin.math.abs((i - barCount / 2f) / (barCount / 2f)) * 0.55f
            val halfH = (size.height * 0.44f * amp * (0.28f + 0.72f * wave) * centerBias).coerceAtLeast(3f)
            val x = i * spacing + spacing / 2f
            drawLine(
                color = barColor.copy(alpha = if (active) 0.55f + 0.45f * wave else 0.25f),
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = (spacing * 0.46f).coerceIn(3f, 8f),
                cap = StrokeCap.Round
            )
        }
    }
}
