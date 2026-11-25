package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.ui.theme.CinedorEmerald
import com.example.ui.theme.HotBadgeRed
import com.example.ui.theme.ObsidianCard

enum class CinedorNavDestination(val label: String, val tag: String) {
    HOME("Home", "nav_home"),
    EXPLORE("Explore", "nav_explore"),
    REELS("Shorts", "nav_reels"),
    DOWNLOADS("Downloads", "nav_downloads"),
    ME("Me", "nav_me")
}

// Hyper-Realistic Studio 3D Material Palettes (Emerald-Crystal Active + Brushed Titanium-Chrome Inactive)
private val Emerald3DSpecular = Color(0xFFD6FFE9)
private val Emerald3DBright = Color(0xFF4BFF9E)
private val Emerald3DCore = Color(0xFF00E676)
private val Emerald3DJade = Color(0xFF00A854)
private val Emerald3DShadow = Color(0xFF043D22)

private val Chrome3DSpecular = Color(0xFFF0F4FA)
private val Chrome3DLight = Color(0xFFC5CEDA)
private val Chrome3DMid = Color(0xFF7D8799)
private val Chrome3DDark = Color(0xFF424A59)
private val Chrome3DShadow = Color(0xFF10131B)

private val DockTopColor = Color(0xFF191D26)
private val DockMidColor = Color(0xFF12151C)
private val DockBottomColor = Color(0xFF0B0D12)

/**
 * Photorealistic Sculpted 3D Glossy Emerald-Glass Bottom Navigation Bar:
 * Studio-lit volumetric 3D icons with cast shadows, metallic/crystal bevels, glass lens reflections,
 * and a raised 3D crystal-domed SHORTS centerpiece orb.
 */
@Composable
fun CinedorPremium3DNavBar(
    currentDestination: CinedorNavDestination,
    shortsThumbUrl: String?,
    activeDownloadCount: Int = 0,
    onSelectDestination: (CinedorNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Beveled 3D Obsidian-Glass Dock with Top Specular Rim Reflection
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    ambientColor = CinedorEmerald.copy(alpha = 0.18f),
                    spotColor = Color.Black
                )
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(DockTopColor, DockMidColor, DockBottomColor)
                    )
                )
                .border(
                    width = 0.9.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.08f),
                            Color.White.copy(alpha = 0.18f),
                            CinedorEmerald.copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.18f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    ),
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                )
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Realistic3DNavSlot(
                    destination = CinedorNavDestination.HOME,
                    selected = currentDestination == CinedorNavDestination.HOME,
                    badgeText = null,
                    showRubyGem = false,
                    onClick = { onSelectDestination(CinedorNavDestination.HOME) },
                    modifier = Modifier.weight(1f)
                )
                Realistic3DNavSlot(
                    destination = CinedorNavDestination.EXPLORE,
                    selected = currentDestination == CinedorNavDestination.EXPLORE,
                    badgeText = "HOT",
                    showRubyGem = false,
                    onClick = { onSelectDestination(CinedorNavDestination.EXPLORE) },
                    modifier = Modifier.weight(1f)
                )
                // Center stage for raised 3D crystal-domed SHORTS orb
                Spacer(modifier = Modifier.weight(1.16f))
                Realistic3DNavSlot(
                    destination = CinedorNavDestination.DOWNLOADS,
                    selected = currentDestination == CinedorNavDestination.DOWNLOADS,
                    badgeText = if (activeDownloadCount > 0) activeDownloadCount.toString() else null,
                    showRubyGem = false,
                    onClick = { onSelectDestination(CinedorNavDestination.DOWNLOADS) },
                    modifier = Modifier.weight(1f)
                )
                Realistic3DNavSlot(
                    destination = CinedorNavDestination.ME,
                    selected = currentDestination == CinedorNavDestination.ME,
                    badgeText = null,
                    showRubyGem = true,
                    onClick = { onSelectDestination(CinedorNavDestination.ME) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Raised Centerpiece: Photorealistic 3D Crystal-Domed "SHORTS" Orb
        ShortsRealistic3DOrb(
            selected = currentDestination == CinedorNavDestination.REELS,
            thumbUrl = shortsThumbUrl,
            onClick = { onSelectDestination(CinedorNavDestination.REELS) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        )
    }
}

@Composable
private fun Realistic3DNavSlot(
    destination: CinedorNavDestination,
    selected: Boolean,
    badgeText: String?,
    showRubyGem: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.13f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "r3d_scale_${destination.name}"
    )
    val liftOffset by animateDpAsState(
        targetValue = if (selected) (-2.5).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "r3d_lift_${destination.name}"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) Color.White else Color(0xFF9AA3B2),
        label = "r3d_label_${destination.name}"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = CinedorEmerald.copy(alpha = 0.24f)),
                onClick = onClick
            )
            .testTag(destination.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(y = liftOffset)
                .size(width = 48.dp, height = 34.dp)
        ) {
            // Soft Volumetric Emerald Halo Glow under Active 3D Icon
            if (selected) {
                Canvas(modifier = Modifier.size(44.dp)) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CinedorEmerald.copy(alpha = 0.42f),
                                Emerald3DJade.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.56f
                        )
                    )
                }
            }

            // Sculpted Volumetric 3D Canvas Icon
            Canvas(
                modifier = Modifier
                    .size(30.dp)
                    .scale(iconScale)
            ) {
                when (destination) {
                    CinedorNavDestination.HOME -> drawRealisticHome3D(selected)
                    CinedorNavDestination.EXPLORE -> drawRealisticExplore3D(selected)
                    CinedorNavDestination.DOWNLOADS -> drawRealisticDownloads3D(selected)
                    CinedorNavDestination.ME -> drawRealisticMe3D(selected)
                    CinedorNavDestination.REELS -> Unit
                }
            }

            // 3D Glossy Pill Badge ("HOT" ruby gem or emerald download counter)
            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(6.dp),
                            ambientColor = if (badgeText == "HOT") HotBadgeRed else CinedorEmerald,
                            spotColor = Color.Black
                        )
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.verticalGradient(
                                if (badgeText == "HOT") {
                                    listOf(Color(0xFFFF6B7A), HotBadgeRed, Color(0xFFC81D33))
                                } else {
                                    listOf(Emerald3DBright, Emerald3DCore, Emerald3DJade)
                                }
                            )
                        )
                        .border(
                            width = 0.75.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.75f), Color.Transparent)
                            ),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 4.5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 7.5.sp,
                            lineHeight = 9.sp,
                            letterSpacing = 0.25.sp
                        ),
                        color = if (badgeText == "HOT") Color.White else Color(0xFF071A10)
                    )
                }
            } else if (showRubyGem) {
                // Realistic 3D Ruby Sphere Notification Gem with Specular Pinpoint
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-6).dp, y = 0.dp)
                        .size(10.dp)
                ) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(HotBadgeRed.copy(alpha = 0.5f), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.65f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFF9AA4), HotBadgeRed, Color(0xFF9B1224)),
                            center = Offset(size.width * 0.34f, size.height * 0.30f),
                            radius = size.minDimension * 0.45f
                        ),
                        radius = size.minDimension * 0.38f
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.90f),
                        radius = size.minDimension * 0.11f,
                        center = Offset(size.width * 0.35f, size.height * 0.30f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.5.sp,
                letterSpacing = if (selected) 0.15.sp else 0.sp
            ),
            color = labelColor,
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(2.5.dp))

        // Luminous 3D Emerald Floor Glow Bar under Active Tab
        Box(
            modifier = Modifier
                .width(if (selected) 18.dp else 0.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Emerald3DJade, Emerald3DBright, Emerald3DJade)
                    )
                )
        )
    }
}

@Composable
private fun ShortsRealistic3DOrb(
    selected: Boolean,
    thumbUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val orbScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shorts_r3d_scale"
    )

    Box(
        modifier = modifier
            .size(74.dp)
            .scale(orbScale),
        contentAlignment = Alignment.Center
    ) {
        // Ambient Studio Aura Halo
        Canvas(modifier = Modifier.size(74.dp)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (selected) {
                        listOf(
                            CinedorEmerald.copy(alpha = 0.55f),
                            Emerald3DJade.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            HotBadgeRed.copy(alpha = 0.44f),
                            Color(0xFF941B29).copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    },
                    center = center,
                    radius = size.minDimension * 0.52f
                )
            )
        }

        // Physical 3D Beveled Metallic-Glass Outer Ring + Domed Crystal Sphere
        Box(
            modifier = Modifier
                .size(65.dp)
                .shadow(
                    elevation = if (selected) 18.dp else 12.dp,
                    shape = CircleShape,
                    ambientColor = if (selected) CinedorEmerald else HotBadgeRed,
                    spotColor = Color.Black
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = if (selected) {
                            listOf(Emerald3DSpecular, Emerald3DBright, Emerald3DCore, Emerald3DJade, Emerald3DShadow)
                        } else {
                            listOf(Color(0xFFFFB3BC), Color(0xFFFF4D5E), Color(0xFFD92638), Color(0xFF6B0F1A))
                        },
                        start = Offset(0f, 0f),
                        end = Offset(190f, 190f)
                    )
                )
                .padding(2.6.dp)
                .clip(CircleShape)
                .background(ObsidianCard)
                .clickable(onClick = onClick)
                .testTag(CinedorNavDestination.REELS.tag),
            contentAlignment = Alignment.Center
        ) {
            if (!thumbUrl.isNullOrBlank()) {
                val context = LocalContext.current
                val orbRequest = remember(thumbUrl) {
                    ImageRequest.Builder(context)
                        .data(thumbUrl)
                        .memoryCacheKey(thumbUrl)
                        .diskCacheKey(thumbUrl)
                        .size(160, 160)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .allowHardware(true)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                }
                AsyncImage(
                    model = orbRequest,
                    contentDescription = "Shorts",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF144230), Color(0xFF0A1016))
                            )
                        )
                )
            }

            // Cinema Depth Gradient Scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.08f),
                                Color.Black.copy(alpha = 0.24f),
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
            )

            // 3D Convex Crystal Glass Lens Specular Reflection + Sculpted 3D Play Gem
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Curved glass dome specular reflection across top hemisphere
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.44f),
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        startY = h * 0.02f,
                        endY = h * 0.40f
                    ),
                    topLeft = Offset(w * 0.14f, h * 0.04f),
                    size = Size(w * 0.72f, h * 0.35f)
                )

                // Inner crystal rim bounce-light
                drawCircle(
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.55f),
                            Color.Transparent,
                            (if (selected) Emerald3DBright else Color(0xFFFF7A85)).copy(alpha = 0.42f)
                        )
                    ),
                    radius = (w / 2f) - 1.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx())
                )

                val gemCenter = Offset(w * 0.50f, h * 0.43f)
                val gemR = w * 0.23f

                // Cast shadow under 3D play orb
                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = gemR,
                    center = gemCenter + Offset(0f, 2.2.dp.toPx())
                )

                // Sculpted 3D glossy play sphere
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (selected) {
                            listOf(Emerald3DSpecular, Emerald3DBright, Emerald3DCore, Emerald3DJade)
                        } else {
                            listOf(Color.White.copy(alpha = 0.48f), Color(0xFF282C36).copy(alpha = 0.85f), Color(0xFF0E1016).copy(alpha = 0.92f))
                        },
                        center = gemCenter + Offset(-gemR * 0.30f, -gemR * 0.34f),
                        radius = gemR * 1.48f
                    ),
                    radius = gemR,
                    center = gemCenter
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.18f))
                    ),
                    radius = gemR,
                    center = gemCenter,
                    style = Stroke(width = 1.1.dp.toPx())
                )

                // Sculpted 3D white play triangle with drop shadow
                val triSize = gemR * 0.62f
                val shadowTri = Path().apply {
                    moveTo(gemCenter.x - triSize * 0.38f, gemCenter.y - triSize * 0.66f + 1.2.dp.toPx())
                    lineTo(gemCenter.x + triSize * 0.78f, gemCenter.y + 1.2.dp.toPx())
                    lineTo(gemCenter.x - triSize * 0.38f, gemCenter.y + triSize * 0.66f + 1.2.dp.toPx())
                    close()
                }
                val triPath = Path().apply {
                    moveTo(gemCenter.x - triSize * 0.38f, gemCenter.y - triSize * 0.66f)
                    lineTo(gemCenter.x + triSize * 0.78f, gemCenter.y)
                    lineTo(gemCenter.x - triSize * 0.38f, gemCenter.y + triSize * 0.66f)
                    close()
                }
                drawPath(shadowTri, color = Color.Black.copy(alpha = 0.45f))
                drawPath(
                    path = triPath,
                    brush = Brush.linearGradient(listOf(Color.White, Emerald3DSpecular))
                )
            }

            Text(
                text = "SHORTS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.45.sp
                ),
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
            )
        }
    }
}

/**
 * 1) Photorealistic 3D Sculpted Cinema Home Icon
 */
private fun DrawScope.drawRealisticHome3D(selected: Boolean) {
    val w = size.width
    val h = size.height
    val depth = w * 0.058f
    val shadowColor = if (selected) Emerald3DShadow else Chrome3DShadow

    val bodyGradient = if (selected) {
        Brush.linearGradient(
            colors = listOf(Emerald3DBright, Emerald3DCore, Emerald3DJade),
            start = Offset(w * 0.14f, h * 0.18f),
            end = Offset(w * 0.88f, h * 0.92f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Chrome3DLight, Chrome3DMid, Chrome3DDark),
            start = Offset(w * 0.14f, h * 0.18f),
            end = Offset(w * 0.88f, h * 0.92f)
        )
    }

    val roofGradient = if (selected) {
        Brush.linearGradient(
            colors = listOf(Emerald3DSpecular, Emerald3DBright, Emerald3DCore, Emerald3DJade),
            start = Offset(w * 0.08f, h * 0.08f),
            end = Offset(w * 0.92f, h * 0.56f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Chrome3DSpecular, Chrome3DLight, Chrome3DMid, Chrome3DDark),
            start = Offset(w * 0.08f, h * 0.08f),
            end = Offset(w * 0.92f, h * 0.56f)
        )
    }

    fun bodyPath(dx: Float, dy: Float) = Path().apply {
        val left = w * 0.19f + dx
        val right = w * 0.81f + dx
        val top = h * 0.42f + dy
        val bottom = h * 0.88f + dy
        val r = w * 0.12f
        moveTo(left, top)
        lineTo(w * 0.50f + dx, h * 0.19f + dy)
        lineTo(right, top)
        lineTo(right, bottom - r)
        quadraticTo(right, bottom, right - r, bottom)
        lineTo(left + r, bottom)
        quadraticTo(left, bottom, left, bottom - r)
        close()
    }

    // Cast ambient shadow + 3D extrusion
    drawPath(bodyPath(depth * 0.9f, depth * 1.25f), color = shadowColor)
    drawPath(bodyPath(0f, 0f), brush = bodyGradient)

    // Under-eave cast shadow
    val eaveShadow = Path().apply {
        moveTo(w * 0.19f, h * 0.46f)
        lineTo(w * 0.50f, h * 0.24f)
        lineTo(w * 0.81f, h * 0.46f)
        lineTo(w * 0.81f, h * 0.54f)
        lineTo(w * 0.50f, h * 0.31f)
        lineTo(w * 0.19f, h * 0.54f)
        close()
    }
    drawPath(eaveShadow, color = Color.Black.copy(alpha = 0.28f))

    // 3D Sculpted Roof Ridge + Gloss Specular Edge
    fun roofPath(dx: Float, dy: Float) = Path().apply {
        moveTo(w * 0.10f + dx, h * 0.47f + dy)
        lineTo(w * 0.46f + dx, h * 0.14f + dy)
        quadraticTo(w * 0.50f + dx, h * 0.10f + dy, w * 0.54f + dx, h * 0.14f + dy)
        lineTo(w * 0.90f + dx, h * 0.47f + dy)
    }
    drawPath(
        path = roofPath(depth * 0.65f, depth * 0.95f),
        color = shadowColor.copy(alpha = 0.88f),
        style = Stroke(width = w * 0.145f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = roofPath(0f, 0f),
        brush = roofGradient,
        style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Top-left specular glass reflection line along roof
    val roofGloss = Path().apply {
        moveTo(w * 0.14f, h * 0.42f)
        lineTo(w * 0.48f, h * 0.13f)
    }
    drawPath(
        path = roofGloss,
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = if (selected) 0.88f else 0.62f), Color.Transparent)
        ),
        style = Stroke(width = w * 0.042f, cap = StrokeCap.Round)
    )

    // Recessed Luminous Arch Doorway
    val doorW = w * 0.22f
    val doorH = h * 0.30f
    val doorLeft = (w - doorW) / 2f
    val doorTop = h * 0.58f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(doorLeft + w * 0.015f, doorTop + h * 0.02f),
        size = Size(doorW, doorH),
        cornerRadius = CornerRadius(doorW * 0.48f, doorW * 0.48f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (selected) {
                listOf(Color.White, Emerald3DSpecular)
            } else {
                listOf(Color(0xFF202532), Color(0xFF11151E))
            }
        ),
        topLeft = Offset(doorLeft, doorTop),
        size = Size(doorW, doorH),
        cornerRadius = CornerRadius(doorW * 0.48f, doorW * 0.48f)
    )
    // Left wall specular highlight
    drawLine(
        color = Color.White.copy(alpha = if (selected) 0.46f else 0.26f),
        start = Offset(w * 0.23f, h * 0.52f),
        end = Offset(w * 0.23f, h * 0.78f),
        strokeWidth = w * 0.034f,
        cap = StrokeCap.Round
    )
}

/**
 * 2) Photorealistic 3D Luxury Compass Jewel Icon (Explore)
 */
private fun DrawScope.drawRealisticExplore3D(selected: Boolean) {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.49f, h * 0.50f)
    val outerR = w * 0.42f
    val innerR = w * 0.30f
    val depth = w * 0.056f

    val rimGradient = if (selected) {
        Brush.linearGradient(
            colors = listOf(Emerald3DSpecular, Emerald3DBright, Emerald3DCore, Emerald3DJade, Emerald3DShadow),
            start = Offset(w * 0.08f, h * 0.08f),
            end = Offset(w * 0.92f, h * 0.94f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Chrome3DSpecular, Chrome3DLight, Chrome3DMid, Chrome3DDark),
            start = Offset(w * 0.08f, h * 0.08f),
            end = Offset(w * 0.92f, h * 0.94f)
        )
    }

    drawCircle(
        color = if (selected) Emerald3DShadow else Chrome3DShadow,
        radius = outerR,
        center = c + Offset(depth * 0.85f, depth * 1.15f)
    )
    drawCircle(brush = rimGradient, radius = outerR, center = c)

    // Recessed glossy sapphire-obsidian watch dial
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (selected) {
                listOf(Color(0xFF0A3321), Color(0xFF061E14), Color(0xFF030E09))
            } else {
                listOf(Color(0xFF232938), Color(0xFF141822), Color(0xFF0B0E15))
            },
            center = c + Offset(innerR * 0.20f, innerR * 0.22f),
            radius = innerR * 1.32f
        ),
        radius = innerR,
        center = c
    )

    // 4 Cardinal micro-jewel ticks
    val tickColor = if (selected) Emerald3DSpecular.copy(alpha = 0.78f) else Chrome3DLight.copy(alpha = 0.52f)
    val tickDist = innerR * 0.78f
    val tickR = w * 0.024f
    drawCircle(tickColor, tickR, c + Offset(0f, -tickDist))
    drawCircle(tickColor, tickR, c + Offset(0f, tickDist))
    drawCircle(tickColor, tickR, c + Offset(-tickDist, 0f))
    drawCircle(tickColor, tickR, c + Offset(tickDist, 0f))

    // Faceted 3D Diamond Compass Needle
    val tipNE = c + Offset(innerR * 0.64f, -innerR * 0.64f)
    val tipSW = c + Offset(-innerR * 0.64f, innerR * 0.64f)
    val sideNW = c + Offset(-innerR * 0.22f, -innerR * 0.22f)
    val sideSE = c + Offset(innerR * 0.22f, innerR * 0.22f)

    val needleShadow = Path().apply {
        moveTo(tipNE.x + 1.dp.toPx(), tipNE.y + 1.5.dp.toPx())
        lineTo(sideSE.x + 1.dp.toPx(), sideSE.y + 1.5.dp.toPx())
        lineTo(tipSW.x + 1.dp.toPx(), tipSW.y + 1.5.dp.toPx())
        lineTo(sideNW.x + 1.dp.toPx(), sideNW.y + 1.5.dp.toPx())
        close()
    }
    drawPath(needleShadow, color = Color.Black.copy(alpha = 0.58f))

    val northBlade = Path().apply {
        moveTo(tipNE.x, tipNE.y)
        lineTo(sideSE.x, sideSE.y)
        lineTo(sideNW.x, sideNW.y)
        close()
    }
    drawPath(
        northBlade,
        brush = Brush.linearGradient(
            colors = if (selected) listOf(Color.White, Emerald3DBright) else listOf(Chrome3DSpecular, Chrome3DLight),
            start = tipNE,
            end = c
        )
    )

    val southBlade = Path().apply {
        moveTo(tipSW.x, tipSW.y)
        lineTo(sideNW.x, sideNW.y)
        lineTo(sideSE.x, sideSE.y)
        close()
    }
    drawPath(
        southBlade,
        brush = Brush.linearGradient(
            colors = if (selected) listOf(Emerald3DJade, Emerald3DShadow) else listOf(Chrome3DMid, Chrome3DDark),
            start = c,
            end = tipSW
        )
    )

    // Center crystal pivot pin
    drawCircle(color = Color.White, radius = w * 0.056f, center = c)

    // Curved specular bezel arc highlight
    drawArc(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = if (selected) 0.90f else 0.62f), Color.Transparent)
        ),
        startAngle = 200f,
        sweepAngle = 82f,
        useCenter = false,
        topLeft = Offset(c.x - outerR + w * 0.03f, c.y - outerR + w * 0.03f),
        size = Size((outerR - w * 0.03f) * 2f, (outerR - w * 0.03f) * 2f),
        style = Stroke(width = w * 0.044f, cap = StrokeCap.Round)
    )
}

/**
 * 3) Photorealistic 3D Glossy Emerald-Cushion Downloads Tile
 */
private fun DrawScope.drawRealisticDownloads3D(selected: Boolean) {
    val w = size.width
    val h = size.height
    val depth = w * 0.055f
    val shadowColor = if (selected) Emerald3DShadow else Chrome3DShadow

    val frameTop = h * 0.13f
    val frameLeft = w * 0.13f
    val frameW = w * 0.74f
    val frameH = h * 0.74f
    val corner = CornerRadius(w * 0.24f, w * 0.24f)

    // Extruded 3D Drop Shadow
    drawRoundRect(
        color = shadowColor,
        topLeft = Offset(frameLeft + depth * 0.85f, frameTop + depth * 1.15f),
        size = Size(frameW, frameH),
        cornerRadius = corner
    )

    // Thick Volumetric 3D Cushion Bevel
    drawRoundRect(
        brush = if (selected) {
            Brush.linearGradient(
                colors = listOf(Emerald3DSpecular, Emerald3DBright, Emerald3DCore, Emerald3DJade),
                start = Offset(frameLeft, frameTop),
                end = Offset(frameLeft + frameW, frameTop + frameH)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(Chrome3DSpecular, Chrome3DLight, Chrome3DMid, Chrome3DDark),
                start = Offset(frameLeft, frameTop),
                end = Offset(frameLeft + frameW, frameTop + frameH)
            )
        },
        topLeft = Offset(frameLeft, frameTop),
        size = Size(frameW, frameH),
        cornerRadius = corner
    )

    // Recessed Dark Glossy Inner Well (shows vibrant emerald crystal core when active!)
    val inset = w * 0.095f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = if (selected) {
                listOf(Color(0xFF0B3522), Color(0xFF061E13))
            } else {
                listOf(Color(0xFF1F2430), Color(0xFF11151E))
            }
        ),
        topLeft = Offset(frameLeft + inset, frameTop + inset),
        size = Size(frameW - inset * 2f, frameH - inset * 2f),
        cornerRadius = CornerRadius(w * 0.15f, w * 0.15f)
    )

    // Embossed 3D Downward Arrow with subtle drop shadow
    val cx = w * 0.50f
    val arrowTop = h * 0.29f
    val arrowTip = h * 0.62f
    val wingW = w * 0.165f
    val arrowColor = if (selected) Emerald3DBright else Color(0xFFE2E8F2)

    drawLine(
        color = Color.Black.copy(alpha = 0.45f),
        start = Offset(cx, arrowTop + 1.2.dp.toPx()),
        end = Offset(cx, arrowTip - w * 0.03f + 1.2.dp.toPx()),
        strokeWidth = w * 0.095f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = arrowColor,
        start = Offset(cx, arrowTop),
        end = Offset(cx, arrowTip - w * 0.04f),
        strokeWidth = w * 0.095f,
        cap = StrokeCap.Round
    )
    val chevron = Path().apply {
        moveTo(cx - wingW, arrowTip - wingW * 0.85f)
        lineTo(cx, arrowTip)
        lineTo(cx + wingW, arrowTip - wingW * 0.85f)
    }
    drawPath(
        path = chevron,
        color = arrowColor,
        style = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Glowing bottom tray bar
    drawLine(
        color = if (selected) Color.White else Chrome3DLight,
        start = Offset(w * 0.34f, h * 0.72f),
        end = Offset(w * 0.66f, h * 0.72f),
        strokeWidth = w * 0.068f,
        cap = StrokeCap.Round
    )

    // Top glass bevel specular sheen
    drawLine(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = if (selected) 0.90f else 0.58f), Color.Transparent)
        ),
        start = Offset(w * 0.25f, h * 0.168f),
        end = Offset(w * 0.66f, h * 0.168f),
        strokeWidth = w * 0.038f,
        cap = StrokeCap.Round
    )
}

/**
 * 4) Photorealistic 3D Crystal-Sphere Avatar Bust Icon (Me)
 */
private fun DrawScope.drawRealisticMe3D(selected: Boolean) {
    val w = size.width
    val h = size.height
    val depth = w * 0.055f
    val shadowColor = if (selected) Emerald3DShadow else Chrome3DShadow

    fun shouldersPath(dx: Float, dy: Float) = Path().apply {
        val left = w * 0.14f + dx
        val right = w * 0.86f + dx
        val top = h * 0.55f + dy
        val bottom = h * 0.88f + dy
        val r = w * 0.14f
        moveTo(left, bottom - r * 0.7f)
        quadraticTo(left, top, w * 0.50f + dx, top)
        quadraticTo(right, top, right, bottom - r * 0.7f)
        quadraticTo(right, bottom, right - r, bottom)
        lineTo(left + r, bottom)
        quadraticTo(left, bottom, left, bottom - r * 0.7f)
        close()
    }

    drawPath(shouldersPath(depth * 0.9f, depth * 1.15f), color = shadowColor)
    drawPath(
        path = shouldersPath(0f, 0f),
        brush = if (selected) {
            Brush.linearGradient(
                colors = listOf(Emerald3DBright, Emerald3DCore, Emerald3DJade),
                start = Offset(w * 0.14f, h * 0.54f),
                end = Offset(w * 0.88f, h * 0.92f)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(Chrome3DLight, Chrome3DMid, Chrome3DDark),
                start = Offset(w * 0.14f, h * 0.54f),
                end = Offset(w * 0.88f, h * 0.92f)
            )
        }
    )

    // Curved specular gloss along left shoulder
    val shoulderGloss = Path().apply {
        moveTo(w * 0.21f, h * 0.73f)
        quadraticTo(w * 0.24f, h * 0.60f, w * 0.45f, h * 0.58f)
    }
    drawPath(
        path = shoulderGloss,
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = if (selected) 0.82f else 0.54f), Color.Transparent)
        ),
        style = Stroke(width = w * 0.044f, cap = StrokeCap.Round)
    )

    // Volumetric 3D Shaded Sphere Head with Studio Key-Light
    val headCenter = Offset(w * 0.50f, h * 0.30f)
    val headR = w * 0.215f

    drawCircle(
        color = shadowColor.copy(alpha = 0.88f),
        radius = headR,
        center = headCenter + Offset(depth * 0.75f, depth * 1.18f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (selected) {
                listOf(Color.White, Emerald3DSpecular, Emerald3DBright, Emerald3DCore, Emerald3DJade)
            } else {
                listOf(Chrome3DSpecular, Chrome3DLight, Chrome3DMid, Chrome3DDark, Chrome3DShadow)
            },
            center = headCenter + Offset(-headR * 0.34f, -headR * 0.34f),
            radius = headR * 1.55f
        ),
        radius = headR,
        center = headCenter
    )
    drawOval(
        color = Color.White.copy(alpha = if (selected) 0.88f else 0.62f),
        topLeft = Offset(headCenter.x - headR * 0.56f, headCenter.y - headR * 0.58f),
        size = Size(headR * 0.46f, headR * 0.28f)
    )
}
