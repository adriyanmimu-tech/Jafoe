package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGradientColors
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Flagship Obsidian Luxe launch entrance overlay for CineNova.
 * Plays over the live app shell on startup (~1.5s) and smoothly zooms/fades away
 * (or exits immediately when tapped) without blocking Home feed hydration underneath.
 */
@Composable
fun CineNovaLaunchSplash(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.62f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringProgress = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkOffsetY = remember { Animatable(24f) }
    val shimmerSweep = remember { Animatable(-0.6f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }
    var isExiting by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "SplashOrbit")
    val orbitRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OrbitAngle"
    )
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AuraPulse"
    )

    LaunchedEffect(isExiting) {
        if (!isExiting) {
            launch {
                logoAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.64f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                ringProgress.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
            }
            launch {
                delay(180)
                wordmarkAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            }
            launch {
                delay(180)
                wordmarkOffsetY.animateTo(0f, tween(480, easing = FastOutSlowInEasing))
            }
            launch {
                delay(420)
                shimmerSweep.animateTo(1.6f, tween(720, easing = FastOutSlowInEasing))
            }
            delay(1280)
            isExiting = true
        } else {
            launch {
                exitScale.animateTo(1.07f, tween(280, easing = FastOutSlowInEasing))
            }
            exitAlpha.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
            onFinished()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(ObsidianBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                isExiting = true
            },
        contentAlignment = Alignment.Center
    ) {
        // Ambient Solar Coral -> Amber radial cinema aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.45f)
            val baseRadius = size.minDimension * 0.44f * auraPulse * (0.4f + 0.6f * ringProgress.value)
            if (baseRadius > 1f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CinemaCoral.copy(alpha = 0.24f * logoAlpha.value),
                            CinemaAmber.copy(alpha = 0.11f * logoAlpha.value),
                            CinemaGold.copy(alpha = 0.04f * logoAlpha.value),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius
                    ),
                    radius = baseRadius,
                    center = center
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier.size(168.dp),
                contentAlignment = Alignment.Center
            ) {
                // Orbital Solar Prism aperture arcs
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(ringProgress.value)
                ) {
                    val strokePx = 2.4.dp.toPx()
                    val outerInset = strokePx * 1.5f
                    val arcSize = Size(size.width - outerInset * 2f, size.height - outerInset * 2f)
                    val topLeft = Offset(outerInset, outerInset)

                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = size.minDimension / 2f - outerInset,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                CinemaCoral.copy(alpha = 0.9f),
                                CinemaAmber,
                                CinemaGold,
                                Color.Transparent
                            )
                        ),
                        startAngle = orbitRotation,
                        sweepAngle = 215f * ringProgress.value,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    val innerInset = 11.dp.toPx()
                    drawArc(
                        color = CinemaPeach.copy(alpha = 0.38f),
                        startAngle = -orbitRotation * 0.7f + 45f,
                        sweepAngle = 110f * ringProgress.value,
                        useCenter = false,
                        topLeft = Offset(innerInset, innerInset),
                        size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                        style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Glowing Obsidian emblem badge with diagonal specular sweep
                Box(
                    modifier = Modifier
                        .size(118.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .clip(RoundedCornerShape(30.dp))
                        .background(ObsidianCard)
                        .border(
                            width = 1.25.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    CinemaGold.copy(alpha = 0.72f),
                                    CinemaCoral.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.14f)
                                )
                            ),
                            shape = RoundedCornerShape(30.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.cinenova_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sweepX = size.width * shimmerSweep.value
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.24f),
                                    Color.Transparent
                                ),
                                start = Offset(sweepX - size.width * 0.45f, 0f),
                                end = Offset(sweepX, size.height)
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkAlpha.value
                    translationY = wordmarkOffsetY.value
                }
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = TextStyle(
                        brush = Brush.linearGradient(colors = CinemaGradientColors),
                        fontFamily = MaterialTheme.typography.headlineLarge.fontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 34.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.app_tagline).uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = TextSecondary.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Minimal Solar Coral-Amber progress bar indicator
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    Box(
                        modifier = Modifier
                            .width(88.dp * ringProgress.value.coerceIn(0f, 1f))
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(CinemaGradientColors))
                    )
                }
            }
        }
    }
}
