package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinedorGradientColors
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.CinedorPink
import com.example.ui.theme.HotBadgeRed
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

enum class CinedorNavDestination(val label: String, val tag: String) {
    HOME("Home", "nav_home"),
    EXPLORE("Explore", "nav_explore"),
    REELS("Shorts", "nav_reels"),
    DOWNLOADS("Vault", "nav_downloads"),
    ME("Me", "nav_me")
}

/**
 * Flagship Floating Frosted-Glass Capsule Bottom Navigation Bar:
 * - Sculpted translucent smoked-velvet pill hovering cleanly above system navigation insets
 * - Crisp hairline specular glass rim & warm Solar-Amber active pill glow
 * - Harmonized center Shorts Cinema Pill with live poster preview & glowing play emblem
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
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ObsidianBackground.copy(alpha = 0.72f),
                        ObsidianBackground.copy(alpha = 0.96f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = 22.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = CinemaCoral.copy(alpha = 0.16f),
                    spotColor = Color.Black
                )
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xF0171B27),
                            Color(0xF50F121B)
                        )
                    )
                )
                .border(
                    width = 0.9.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.18f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    ),
                    shape = RoundedCornerShape(30.dp)
                )
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            GlassNavSlot(
                destination = CinedorNavDestination.HOME,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
                selected = currentDestination == CinedorNavDestination.HOME,
                badgeCount = 0,
                onClick = { onSelectDestination(CinedorNavDestination.HOME) },
                modifier = Modifier.weight(1f)
            )

            GlassNavSlot(
                destination = CinedorNavDestination.EXPLORE,
                selectedIcon = CinedorIcons.Explore,
                unselectedIcon = CinedorIcons.ExploreOutlined,
                selected = currentDestination == CinedorNavDestination.EXPLORE,
                badgeCount = 0,
                onClick = { onSelectDestination(CinedorNavDestination.EXPLORE) },
                modifier = Modifier.weight(1f)
            )

            // Centerpiece Sleek Cinema Shorts Capsule Button
            ShortsCinemaPill(
                selected = currentDestination == CinedorNavDestination.REELS,
                thumbUrl = shortsThumbUrl,
                onClick = { onSelectDestination(CinedorNavDestination.REELS) },
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            GlassNavSlot(
                destination = CinedorNavDestination.DOWNLOADS,
                selectedIcon = CinedorIcons.DownloadForOffline,
                unselectedIcon = CinedorIcons.DownloadForOfflineOutlined,
                selected = currentDestination == CinedorNavDestination.DOWNLOADS,
                badgeCount = activeDownloadCount,
                onClick = { onSelectDestination(CinedorNavDestination.DOWNLOADS) },
                modifier = Modifier.weight(1f)
            )

            GlassNavSlot(
                destination = CinedorNavDestination.ME,
                selectedIcon = Icons.Rounded.Person,
                unselectedIcon = Icons.Outlined.Person,
                selected = currentDestination == CinedorNavDestination.ME,
                badgeCount = 0,
                onClick = { onSelectDestination(CinedorNavDestination.ME) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GlassNavSlot(
    destination: CinedorNavDestination,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_scale_${destination.name}"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) CinedorPink else TextMuted,
        label = "nav_color_${destination.name}"
    )
    val pillBgColor by animateColorAsState(
        targetValue = if (selected) CinemaCoral.copy(alpha = 0.16f) else Color.Transparent,
        label = "nav_pill_${destination.name}"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(pillBgColor)
            .then(
                if (selected) {
                    Modifier.border(
                        width = 0.7.dp,
                        color = CinemaCoral.copy(alpha = 0.34f),
                        shape = RoundedCornerShape(22.dp)
                    )
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = CinemaCoral.copy(alpha = 0.25f)),
                onClick = onClick
            )
            .testTag(destination.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = destination.label,
                tint = contentColor,
                modifier = Modifier
                    .size(23.dp)
                    .scale(iconScale)
            )

            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-5).dp)
                        .clip(CircleShape)
                        .background(LiveEmerald)
                        .border(1.2.dp, ObsidianBackground, CircleShape)
                        .padding(horizontal = 4.5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.5.sp,
                            lineHeight = 9.sp
                        ),
                        color = ObsidianBackground
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp,
                letterSpacing = if (selected) 0.15.sp else 0.sp
            ),
            color = if (selected) TextPrimary else TextMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun ShortsCinemaPill(
    selected: Boolean,
    thumbUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shorts_pill_scale"
    )

    Box(
        modifier = modifier
            .scale(pillScale)
            .size(width = 58.dp, height = 46.dp)
            .shadow(
                elevation = if (selected) 14.dp else 8.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = CinemaCoral.copy(alpha = 0.55f),
                spotColor = CinemaCoral.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(CinedorGradientColors))
            .padding(1.6.dp)
            .clip(RoundedCornerShape(18.5.dp))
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
                    .size(160, 120)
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = if (selected) 0.28f else 0.44f),
                                Color.Black.copy(alpha = if (selected) 0.52f else 0.72f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(CinedorGradientColors))
            )
        }

        // Crisp Glowing Play Icon Badge
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    if (selected) {
                        Brush.linearGradient(CinedorGradientColors)
                    } else {
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.26f),
                                Color.White.copy(alpha = 0.14f)
                            )
                        )
                    }
                )
                .border(
                    width = 0.9.dp,
                    color = if (selected) Color.White.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.45f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Shorts",
                tint = if (selected) ObsidianBackground else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }

        // Tiny live coral dot at top-right when not selected
        if (!selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(HotBadgeRed)
            )
        }
    }
}
