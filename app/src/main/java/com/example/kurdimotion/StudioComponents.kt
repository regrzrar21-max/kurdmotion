package com.example.kurdimotion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * Forces LTR rendering strictly around technical IDs, ratios, timecodes, or English Veo prompts
 * inside the RTL Central Kurdish (Sorani) studio layout.
 */
@Composable
fun LtrScope(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
}

/**
 * Atmospheric dark cel-studio drafting backdrop with subtle radial spotlights and peg-table dot grid.
 */
@Composable
fun CelStudioBackdrop(modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.background
    val amber = MaterialTheme.colorScheme.primary
    val teal = MaterialTheme.colorScheme.tertiary
    val coral = MaterialTheme.colorScheme.secondary
    val dotColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    Canvas(modifier = modifier.fillMaxSize().background(bg)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(amber.copy(alpha = 0.09f), Color.Transparent),
                center = Offset(size.width * 0.14f, size.height * 0.08f),
                radius = size.minDimension * 0.72f
            ),
            radius = size.minDimension * 0.72f,
            center = Offset(size.width * 0.14f, size.height * 0.08f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(teal.copy(alpha = 0.07f), Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.28f),
                radius = size.minDimension * 0.65f
            ),
            radius = size.minDimension * 0.65f,
            center = Offset(size.width * 0.90f, size.height * 0.28f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(coral.copy(alpha = 0.05f), Color.Transparent),
                center = Offset(size.width * 0.52f, size.height * 0.96f),
                radius = size.minDimension * 0.60f
            ),
            radius = size.minDimension * 0.60f,
            center = Offset(size.width * 0.52f, size.height * 0.96f)
        )

        val spacing = 28.dp.toPx()
        var y = spacing
        while (y < size.height) {
            var x = spacing
            while (x < size.width) {
                drawCircle(color = dotColor, radius = 1.dp.toPx(), center = Offset(x, y))
                x += spacing
            }
            y += spacing
        }
    }
}

@Composable
fun KurdiMotionEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val amber = MaterialTheme.colorScheme.primary
    val teal = MaterialTheme.colorScheme.tertiary
    val coral = MaterialTheme.colorScheme.secondary
    val elevated = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(12.dp),
        color = elevated,
        border = BorderStroke(1.dp, amber.copy(alpha = 0.45f))
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
            val w = this.size.width
            val h = this.size.height
            drawRoundRect(
                color = amber.copy(alpha = 0.9f),
                topLeft = Offset(w * 0.14f, h * 0.08f),
                size = Size(w * 0.78f, h * 0.84f),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(width = 2.dp.toPx())
            )
            val playPath = Path().apply {
                moveTo(w * 0.30f, h * 0.24f)
                lineTo(w * 0.80f, h * 0.50f)
                lineTo(w * 0.30f, h * 0.76f)
                close()
            }
            drawPath(path = playPath, color = amber)
            drawArc(
                color = teal,
                startAngle = 115f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(w * 0.02f, h * 0.36f),
                size = Size(w * 0.62f, h * 0.48f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(
                color = coral,
                radius = 2.4.dp.toPx(),
                center = Offset(w * 0.36f, h * 0.31f)
            )
        }
    }
}

@Composable
fun KurdiMotionTopBar(
    hasApiKey: Boolean,
    hasResettableContent: Boolean,
    isBusy: Boolean,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    KurdiMotionEmblem()
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        LtrScope {
                            Text(
                                text = "KurdiMotion",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = stringResource(R.string.studio_brand_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val badgeAccent = if (hasApiKey) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    val badgeContainer = if (hasApiKey) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                    }
                    Surface(
                        modifier = Modifier.testTag("api_mode_badge"),
                        shape = RoundedCornerShape(999.dp),
                        color = badgeContainer,
                        border = BorderStroke(
                            width = 1.dp,
                            color = badgeAccent.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(badgeAccent)
                            )
                            Text(
                                text = stringResource(
                                    if (hasApiKey) R.string.studio_badge_gemini_ready
                                    else R.string.studio_badge_local_mode
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeAccent,
                                maxLines = 1
                            )
                        }
                    }

                    if (hasResettableContent) {
                        IconButton(
                            onClick = onResetClick,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("reset_studio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = stringResource(R.string.action_reset_studio),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
fun StudioStatusBanner(
    banner: StatusBanner?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(180)),
        modifier = modifier
    ) {
        if (banner == null) return@AnimatedVisibility
        val (accent, container, icon) = when (banner.tone) {
            BannerTone.ERROR -> Triple(
                MaterialTheme.colorScheme.secondary,
                MaterialTheme.colorScheme.secondaryContainer,
                Icons.Rounded.ErrorOutline
            )
            BannerTone.WARNING -> Triple(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.primaryContainer,
                Icons.Rounded.WarningAmber
            )
            BannerTone.SUCCESS -> Triple(
                MaterialTheme.colorScheme.tertiary,
                MaterialTheme.colorScheme.tertiaryContainer,
                Icons.Rounded.CheckCircle
            )
            BannerTone.INFO -> Triple(
                MaterialTheme.colorScheme.tertiary,
                MaterialTheme.colorScheme.surfaceContainerHigh,
                Icons.Rounded.Info
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("status_banner"),
            shape = MaterialTheme.shapes.medium,
            color = container,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = banner.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (banner.showRetry) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("banner_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = accent
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_retry),
                            color = accent,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("banner_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_dismiss_banner),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun KurdiMotionBottomBar(
    activeTab: StudioTab,
    sceneCount: Int,
    onSelectTab: (StudioTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
        ) {
            NavigationBarItem(
                selected = activeTab == StudioTab.STUDIO,
                onClick = { onSelectTab(StudioTab.STUDIO) },
                modifier = Modifier.testTag("nav_tab_studio"),
                icon = {
                    Icon(
                        imageVector = if (activeTab == StudioTab.STUDIO) {
                            Icons.Rounded.MovieFilter
                        } else {
                            Icons.Outlined.MovieFilter
                        },
                        contentDescription = stringResource(R.string.cd_nav_studio)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_studio),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            NavigationBarItem(
                selected = activeTab == StudioTab.PLAYBACK,
                onClick = { onSelectTab(StudioTab.PLAYBACK) },
                modifier = Modifier.testTag("nav_tab_playback"),
                icon = {
                    BadgedBox(
                        badge = {
                            if (sceneCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ) {
                                    Text(text = sceneCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (activeTab == StudioTab.PLAYBACK) {
                                Icons.Rounded.Theaters
                            } else {
                                Icons.Outlined.AutoAwesomeMosaic
                            },
                            contentDescription = stringResource(R.string.cd_nav_playback)
                        )
                    }
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_playback),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
fun KurdiMotionNavRail(
    activeTab: StudioTab,
    sceneCount: Int,
    onSelectTab: (StudioTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(vertical = 12.dp)
        ) {
            KurdiMotionEmblem(size = 42.dp)
            Spacer(modifier = Modifier.height(24.dp))
            NavigationRailItem(
                selected = activeTab == StudioTab.STUDIO,
                onClick = { onSelectTab(StudioTab.STUDIO) },
                modifier = Modifier.testTag("nav_rail_studio"),
                icon = {
                    Icon(
                        imageVector = if (activeTab == StudioTab.STUDIO) {
                            Icons.Rounded.MovieFilter
                        } else {
                            Icons.Outlined.MovieFilter
                        },
                        contentDescription = stringResource(R.string.cd_nav_studio)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_studio),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Spacer(modifier = Modifier.height(12.dp))
            NavigationRailItem(
                selected = activeTab == StudioTab.PLAYBACK,
                onClick = { onSelectTab(StudioTab.PLAYBACK) },
                modifier = Modifier.testTag("nav_rail_playback"),
                icon = {
                    BadgedBox(
                        badge = {
                            if (sceneCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ) {
                                    Text(text = sceneCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (activeTab == StudioTab.PLAYBACK) {
                                Icons.Rounded.Theaters
                            } else {
                                Icons.Outlined.AutoAwesomeMosaic
                            },
                            contentDescription = stringResource(R.string.cd_nav_playback)
                        )
                    }
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_playback),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
fun StudioSectionHeader(
    stepNumber: String,
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                LtrScope {
                    Text(
                        text = stepNumber,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun RegistrationPegStrip(modifier: Modifier = Modifier) {
    val holeColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val midY = size.height / 2f
        val cx = size.width / 2f
        drawCircle(color = holeColor, radius = 3.dp.toPx(), center = Offset(cx, midY))
        val slotW = 16.dp.toPx()
        val slotH = 5.dp.toPx()
        val offset = 42.dp.toPx()
        drawRoundRect(
            color = holeColor,
            topLeft = Offset(cx - offset - slotW, midY - slotH / 2f),
            size = Size(slotW, slotH),
            cornerRadius = CornerRadius(slotH / 2f)
        )
        drawRoundRect(
            color = holeColor,
            topLeft = Offset(cx + offset, midY - slotH / 2f),
            size = Size(slotW, slotH),
            cornerRadius = CornerRadius(slotH / 2f)
        )
    }
}

@Composable
fun AspectRatioPreviewGlyph(
    ratio: Float,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val strokeColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val fillColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    } else {
        Color.Transparent
    }

    Canvas(modifier = modifier.size(28.dp)) {
        val maxBox = size.minDimension * 0.84f
        val (rectW, rectH) = if (ratio >= 1f) {
            maxBox to (maxBox / ratio)
        } else {
            (maxBox * ratio) to maxBox
        }
        val left = (size.width - rectW) / 2f
        val top = (size.height - rectH) / 2f
        drawRoundRect(
            color = fillColor,
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
            cornerRadius = CornerRadius(3.dp.toPx())
        )
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(width = 1.8.dp.toPx())
        )
    }
}

@Composable
fun StylePresetCard(
    style: AnimationStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (style) {
        AnimationStyle.HAND_DRAWN_ANIME -> MaterialTheme.colorScheme.primary
        AnimationStyle.CLASSIC_CEL -> MaterialTheme.colorScheme.secondary
        AnimationStyle.STORYBOOK_2D -> MaterialTheme.colorScheme.tertiary
        AnimationStyle.STUDIO_CINEMATIC -> MaterialTheme.colorScheme.primary
    }
    val icon = when (style) {
        AnimationStyle.HAND_DRAWN_ANIME -> Icons.Rounded.AutoAwesome
        AnimationStyle.CLASSIC_CEL -> Icons.Rounded.Palette
        AnimationStyle.STORYBOOK_2D -> Icons.Rounded.AutoStories
        AnimationStyle.STUDIO_CINEMATIC -> Icons.Rounded.Movie
    }
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "style_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            accent.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(180),
        label = "style_bg"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag("style_preset_${style.id}"),
        shape = MaterialTheme.shapes.medium,
        color = bgColor,
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.18f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Brush,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(style.labelKuRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                LtrScope {
                    Text(
                        text = stringResource(style.labelEnRes),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace
                        ),
                        color = accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(style.descriptionKuRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
