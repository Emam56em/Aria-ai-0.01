package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CoreOrbState
import com.example.ui.theme.AegisTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Modifier.aegisAtmosphere(): Modifier {
    val bg = MaterialTheme.colorScheme.background
    val cyan = MaterialTheme.colorScheme.primary
    val violet = AegisTheme.extended.violet
    val blue = AegisTheme.extended.neuralBlue
    return this.drawBehind {
        drawRect(color = bg)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cyan.copy(alpha = 0.13f), blue.copy(alpha = 0.05f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.20f),
                radius = size.maxDimension * 0.60f,
            ),
            radius = size.maxDimension * 0.60f,
            center = Offset(size.width * 0.5f, size.height * 0.20f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(violet.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.82f),
                radius = size.maxDimension * 0.52f,
            ),
            radius = size.maxDimension * 0.52f,
            center = Offset(size.width * 0.88f, size.height * 0.82f),
        )
    }
}

@Composable
fun HolographicCore(
    state: CoreOrbState,
    amplitude: Float,
    modifier: Modifier = Modifier,
    size: Dp = 208.dp,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentDescriptionText: String = "Aegis neural core",
) {
    val extended = AegisTheme.extended
    val primaryAccent by animateColorAsState(
        targetValue = when (state) {
            CoreOrbState.IDLE -> MaterialTheme.colorScheme.primary
            CoreOrbState.LISTENING -> extended.cyanGlow
            CoreOrbState.THINKING -> extended.gold
            CoreOrbState.STREAMING -> MaterialTheme.colorScheme.primary
            CoreOrbState.SPEAKING -> extended.goldBright
            CoreOrbState.ERROR -> extended.crimson
        },
        animationSpec = tween(360),
        label = "corePrimaryAccent",
    )
    val secondaryAccent by animateColorAsState(
        targetValue = when (state) {
            CoreOrbState.THINKING, CoreOrbState.SPEAKING -> MaterialTheme.colorScheme.primary
            CoreOrbState.ERROR -> extended.crimson.copy(alpha = 0.5f)
            else -> extended.gold
        },
        animationSpec = tween(360),
        label = "coreSecondaryAccent",
    )

    val infinite = rememberInfiniteTransition(label = "aegisCoreOrbit")
    val slowAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == CoreOrbState.THINKING || state == CoreOrbState.STREAMING) 4_200 else 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "slowAngle",
    )
    val reverseAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == CoreOrbState.LISTENING || state == CoreOrbState.SPEAKING) 3_600 else 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "reverseAngle",
    )
    val breath by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "coreBreath",
    )
    val smoothAmp by animateFloatAsState(
        targetValue = when (state) {
            CoreOrbState.LISTENING -> amplitude.coerceIn(0.05f, 1f)
            CoreOrbState.SPEAKING -> amplitude.coerceIn(0.14f, 1f).coerceAtLeast(0.20f * breath)
            else -> 0f
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "smoothAmp",
    )

    val bg = MaterialTheme.colorScheme.background
    val baseModifier = modifier
        .size(size)
        .clip(CircleShape)
        .semantics { contentDescription = contentDescriptionText }
        .let { m ->
            if (onClick != null) {
                m.clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = primaryAccent),
                    onClick = onClick,
                )
            } else {
                m
            }
        }

    Box(
        modifier = baseModifier,
        contentAlignment = Alignment.Center,
    ) {
        val coreScale = if (compact) 1f else (breath * (1f + smoothAmp * 0.08f))
        Image(
            painter = painterResource(id = R.drawable.img_aegis_nexus_1797029180144),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size * (if (compact) 0.84f else 0.78f))
                .scale(coreScale)
                .clip(CircleShape),
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerR = minDim * 0.47f

            // Feather edge so artwork blends invisibly into the obsidian background
            drawCircle(
                brush = Brush.radialGradient(
                    0.50f to Color.Transparent,
                    0.78f to bg.copy(alpha = 0.58f),
                    0.96f to bg.copy(alpha = 0.92f),
                    center = center,
                    radius = minDim * 0.50f,
                ),
                radius = minDim * 0.50f,
                center = center,
            )

            // Subtle luminous halo responding to state & real voice RMS
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = if (compact) 0.18f else 0.16f + smoothAmp * 0.22f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = outerR * (1.02f + smoothAmp * 0.14f),
                ),
                radius = outerR * (1.02f + smoothAmp * 0.14f),
                center = center,
            )

            val strokeThin = if (compact) 1.2.dp.toPx() else 1.4.dp.toPx()
            val strokeBold = if (compact) 1.8.dp.toPx() else 2.6.dp.toPx()

            // Outer ambient hairline circle
            drawCircle(
                color = primaryAccent.copy(alpha = 0.24f),
                radius = outerR,
                center = center,
                style = Stroke(width = strokeThin),
            )

            // Precision azimuth ticks (hero mode)
            if (!compact) {
                val tickCount = 36
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360f / tickCount) + slowAngle * 0.25f) * (PI / 180.0)
                    val major = i % 9 == 0
                    val innerTick = outerR - (if (major) 8.dp.toPx() else 3.5.dp.toPx())
                    val cosA = cos(angleRad).toFloat()
                    val sinA = sin(angleRad).toFloat()
                    drawLine(
                        color = if (major) secondaryAccent.copy(alpha = 0.72f) else primaryAccent.copy(alpha = 0.25f),
                        start = Offset(center.x + innerTick * cosA, center.y + innerTick * sinA),
                        end = Offset(center.x + outerR * cosA, center.y + outerR * sinA),
                        strokeWidth = if (major) 1.5.dp.toPx() else 0.9.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Primary rotating dual gyroscopic arcs
            rotate(degrees = slowAngle, pivot = center) {
                val r = outerR * (if (compact) 0.96f else 0.92f)
                val arcSize = Size(r * 2f, r * 2f)
                val topLeft = Offset(center.x - r, center.y - r)
                drawArc(
                    color = primaryAccent.copy(alpha = 0.88f),
                    startAngle = -35f,
                    sweepAngle = 92f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeBold, cap = StrokeCap.Round),
                )
                drawArc(
                    color = primaryAccent.copy(alpha = 0.45f),
                    startAngle = 145f,
                    sweepAngle = 78f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeThin, cap = StrokeCap.Round),
                )
            }

            // Counter-rotating champagne gold calibration arc
            rotate(degrees = reverseAngle, pivot = center) {
                val r = outerR * (if (compact) 0.78f else 0.81f) * (1f + smoothAmp * 0.05f)
                val arcSize = Size(r * 2f, r * 2f)
                val topLeft = Offset(center.x - r, center.y - r)
                drawArc(
                    color = secondaryAccent.copy(alpha = 0.80f),
                    startAngle = 30f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeThin * 1.25f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = secondaryAccent.copy(alpha = 0.52f),
                    startAngle = 212f,
                    sweepAngle = 58f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeThin, cap = StrokeCap.Round),
                )
            }

            // Dynamic voice expansion ring while actively listening or speaking
            if (!compact && smoothAmp > 0.04f) {
                val pulseR = outerR * (0.64f + smoothAmp * 0.34f)
                drawCircle(
                    color = primaryAccent.copy(alpha = (0.55f * (1f - smoothAmp * 0.35f)).coerceIn(0.15f, 0.6f)),
                    radius = pulseR,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }
    }
}

@Composable
fun AegisGlassCard(
    modifier: Modifier = Modifier,
    accentBorder: Color = MaterialTheme.colorScheme.outline,
    containerColor: Color = AegisTheme.extended.glassCard.copy(alpha = 0.88f),
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(0.9.dp, accentBorder),
        ) {
            androidx.compose.foundation.layout.Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(0.9.dp, accentBorder),
        ) {
            androidx.compose.foundation.layout.Column(content = content)
        }
    }
}

@Composable
fun TelemetryArcGauge(
    percent: Int,
    valueLabel: String,
    caption: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = percent.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (clamped / 100f) * 240f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "gaugeSweep",
    )
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

    Box(
        modifier = modifier.size(92.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = 150f,
                sweepAngle = animatedSweep.coerceAtLeast(4f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.material3.Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            androidx.compose.material3.Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
