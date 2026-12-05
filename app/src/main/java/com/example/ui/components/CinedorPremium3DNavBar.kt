package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CinemaCoral
import com.example.ui.theme.CinemaGradientColors
import com.example.ui.theme.CinemaPeach
import com.example.ui.theme.CinemaTintedSurface
import com.example.ui.theme.CinedorIcons
import com.example.ui.theme.GlassHairline
import com.example.ui.theme.GlassNavSurface
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

enum class CinedorNavDestination(val labelRes: Int, val tag: String) {
    HOME(R.string.nav_home, "nav_home"),
    EXPLORE(R.string.nav_explore, "nav_explore"),
    REELS(R.string.nav_reels, "nav_reels"),
    DOWNLOADS(R.string.nav_downloads, "nav_downloads"),
    ME(R.string.nav_me, "nav_me")
}

/**
 * CineNova Velvet Aurora Studio Floating Dock:
 * - Sleek frosted glass capsule with luminous hairline top border & Aurora aura
 * - Animated capsule glow + top light-bar indicator on active tab
 * - Center Shorts prism button with Aurora gradient fill
 */
@Composable
fun CinedorPremium3DNavBar(
    currentDestination: CinedorNavDestination,
    shortsThumbUrl: String?,
    activeDownloadCount: Int = 0,
    onSelectDestination: (CinedorNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_VARIABLE")
    val unusedThumb = shortsThumbUrl

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ObsidianBackground.copy(alpha = 0.72f),
                        ObsidianBackground.copy(alpha = 0.98f)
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
                .height(68.dp)
                .shadow(
                    elevation = 28.dp,
                    shape = RoundedCornerShape(34.dp),
                    ambientColor = CinemaCoral.copy(alpha = 0.24f),
                    spotColor = Color.Black
                )
                .clip(RoundedCornerShape(34.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianCard.copy(alpha = 0.96f),
                            GlassNavSurface
                        )
                    )
                )
                .border(
                    width = 0.95.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            GlassHairline,
                            Color.White.copy(alpha = 0.05f)
                        )
                    ),
                    shape = RoundedCornerShape(34.dp)
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            NavSlotItem(
                destination = CinedorNavDestination.HOME,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
                selected = currentDestination == CinedorNavDestination.HOME,
                badgeCount = 0,
                onClick = { onSelectDestination(CinedorNavDestination.HOME) },
                modifier = Modifier.weight(1f)
            )

            NavSlotItem(
                destination = CinedorNavDestination.EXPLORE,
                selectedIcon = CinedorIcons.Explore,
                unselectedIcon = CinedorIcons.ExploreOutlined,
                selected = currentDestination == CinedorNavDestination.EXPLORE,
                badgeCount = 0,
                onClick = { onSelectDestination(CinedorNavDestination.EXPLORE) },
                modifier = Modifier.weight(1f)
            )

            ShortsCenterSlot(
                selected = currentDestination == CinedorNavDestination.REELS,
                onClick = { onSelectDestination(CinedorNavDestination.REELS) },
                modifier = Modifier.weight(1f)
            )

            NavSlotItem(
                destination = CinedorNavDestination.DOWNLOADS,
                selectedIcon = CinedorIcons.DownloadForOffline,
                unselectedIcon = CinedorIcons.DownloadForOfflineOutlined,
                selected = currentDestination == CinedorNavDestination.DOWNLOADS,
                badgeCount = activeDownloadCount,
                onClick = { onSelectDestination(CinedorNavDestination.DOWNLOADS) },
                modifier = Modifier.weight(1f)
            )

            NavSlotItem(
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
private fun NavSlotItem(
    destination: CinedorNavDestination,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(destination.labelRes)
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.1f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "nav_scale_${destination.name}"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 22.dp else 0.dp,
        label = "nav_bar_${destination.name}"
    )
    val tintColor by animateColorAsState(
        targetValue = if (selected) CinemaPeach else TextMuted,
        label = "nav_tint_${destination.name}"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) TextPrimary else TextMuted,
        label = "nav_label_${destination.name}"
    )

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (selected) CinemaTintedSurface.copy(alpha = 0.72f) else Color.Transparent
            )
            .then(
                if (selected) {
                    Modifier.border(
                        width = 0.75.dp,
                        color = CinemaCoral.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(24.dp)
                    )
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = CinemaPeach),
                onClick = onClick
            )
            .padding(vertical = 3.dp)
            .testTag(destination.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(indicatorWidth)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(CinemaGradientColors))
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = tintColor,
                modifier = Modifier
                    .size(21.dp)
                    .scale(iconScale)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-3).dp)
                        .clip(CircleShape)
                        .background(LiveEmerald)
                        .border(1.dp, ObsidianBackground, CircleShape)
                        .padding(horizontal = 4.dp, vertical = 0.5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 9.5.sp
                        ),
                        color = ObsidianBackground
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShortsCenterSlot(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(R.string.nav_reels)
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "shorts_nav_scale"
    )

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (selected) {
                    Brush.horizontalGradient(CinemaGradientColors)
                } else {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.08f),
                            Color.White.copy(alpha = 0.03f)
                        )
                    )
                }
            )
            .border(
                width = 0.85.dp,
                color = if (selected) CinemaPeach.copy(alpha = 0.85f) else GlassHairline,
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = CinemaPeach),
                onClick = onClick
            )
            .padding(vertical = 4.dp)
            .testTag(CinedorNavDestination.REELS.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) CinedorIcons.PlayCircle else CinedorIcons.PlayCircleOutlined,
            contentDescription = label,
            tint = if (selected) TextPrimary else CinemaPeach,
            modifier = Modifier
                .size(22.dp)
                .scale(scale)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
