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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun PlaybackScenePlanScreen(
    uiState: StudioUiState,
    onGoToStudio: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousScene: () -> Unit,
    onNextScene: () -> Unit,
    onReplay: () -> Unit,
    onSeek: (Float) -> Unit,
    onSelectScene: (Int, Boolean) -> Unit,
    onToggleLoop: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleSafeGuides: () -> Unit,
    onToggleSceneExpanded: (Int) -> Unit,
    onRegenerateScene: (Int) -> Unit,
    onCopySinglePrompt: (SceneShot) -> Unit,
    onCopyAllPrompts: (ScenePlan) -> Unit,
    onCopyJson: (ScenePlan) -> Unit,
    onSharePack: (ScenePlan) -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = uiState.scenePlan
    if (plan == null) {
        PlaybackEmptyState(onGoToStudio = onGoToStudio, modifier = modifier)
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 880.dp

        if (isTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1320.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimaticMonitorCard(
                        plan = plan,
                        activeShot = uiState.activeShot,
                        selectedSceneIndex = uiState.selectedSceneIndex,
                        frameUri = uiState.selectedFrameUri,
                        playbackPositionSec = uiState.playbackPositionSec,
                        isPlaying = uiState.isPlaying,
                        isLooping = uiState.isLooping,
                        playbackSpeed = uiState.playbackSpeed,
                        showSafeGuides = uiState.showSafeGuides,
                        onTogglePlayPause = onTogglePlayPause,
                        onPreviousScene = onPreviousScene,
                        onNextScene = onNextScene,
                        onReplay = onReplay,
                        onSeek = onSeek,
                        onSelectScene = { idx -> onSelectScene(idx, false) },
                        onToggleLoop = onToggleLoop,
                        onCycleSpeed = onCycleSpeed,
                        onToggleSafeGuides = onToggleSafeGuides
                    )
                    ExportActionBar(
                        copiedKey = uiState.copiedFeedbackKey,
                        onCopyAll = { onCopyAllPrompts(plan) },
                        onCopyJson = { onCopyJson(plan) },
                        onShare = { onSharePack(plan) }
                    )
                    DirectorOverviewCard(plan = plan)
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1.05f)
                        .testTag("scene_plan_list"),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "scenes_header") {
                        ScenesHeaderRow(count = plan.shots.size)
                    }
                    itemsIndexed(plan.shots, key = { _, shot -> shot.sceneNumber }) { idx, shot ->
                        SceneShotCard(
                            shot = shot,
                            isActive = idx == uiState.selectedSceneIndex,
                            isPlaying = uiState.isPlaying && idx == uiState.selectedSceneIndex,
                            isExpanded = uiState.expandedSceneNumber == shot.sceneNumber,
                            isCopied = uiState.copiedFeedbackKey == "shot_${shot.sceneNumber}",
                            onSelectAndPlay = { onSelectScene(idx, true) },
                            onToggleExpand = { onToggleSceneExpanded(shot.sceneNumber) },
                            onCopyPrompt = { onCopySinglePrompt(shot) },
                            onRegenerate = { onRegenerateScene(shot.sceneNumber) }
                        )
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .testTag("scene_plan_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "monitor") {
                        AnimaticMonitorCard(
                            plan = plan,
                            activeShot = uiState.activeShot,
                            selectedSceneIndex = uiState.selectedSceneIndex,
                            frameUri = uiState.selectedFrameUri,
                            playbackPositionSec = uiState.playbackPositionSec,
                            isPlaying = uiState.isPlaying,
                            isLooping = uiState.isLooping,
                            playbackSpeed = uiState.playbackSpeed,
                            showSafeGuides = uiState.showSafeGuides,
                            onTogglePlayPause = onTogglePlayPause,
                            onPreviousScene = onPreviousScene,
                            onNextScene = onNextScene,
                            onReplay = onReplay,
                            onSeek = onSeek,
                            onSelectScene = { idx -> onSelectScene(idx, false) },
                            onToggleLoop = onToggleLoop,
                            onCycleSpeed = onCycleSpeed,
                            onToggleSafeGuides = onToggleSafeGuides
                        )
                    }
                    item(key = "export") {
                        ExportActionBar(
                            copiedKey = uiState.copiedFeedbackKey,
                            onCopyAll = { onCopyAllPrompts(plan) },
                            onCopyJson = { onCopyJson(plan) },
                            onShare = { onSharePack(plan) }
                        )
                    }
                    item(key = "overview") {
                        DirectorOverviewCard(plan = plan)
                    }
                    item(key = "scenes_header") {
                        ScenesHeaderRow(count = plan.shots.size)
                    }
                    itemsIndexed(plan.shots, key = { _, shot -> shot.sceneNumber }) { idx, shot ->
                        SceneShotCard(
                            shot = shot,
                            isActive = idx == uiState.selectedSceneIndex,
                            isPlaying = uiState.isPlaying && idx == uiState.selectedSceneIndex,
                            isExpanded = uiState.expandedSceneNumber == shot.sceneNumber,
                            isCopied = uiState.copiedFeedbackKey == "shot_${shot.sceneNumber}",
                            onSelectAndPlay = { onSelectScene(idx, true) },
                            onToggleExpand = { onToggleSceneExpanded(shot.sceneNumber) },
                            onCopyPrompt = { onCopySinglePrompt(shot) },
                            onRegenerate = { onRegenerateScene(shot.sceneNumber) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackEmptyState(
    onGoToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val amber = MaterialTheme.colorScheme.primary
    val teal = MaterialTheme.colorScheme.tertiary
    val outline = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRoundRect(
                            color = outline.copy(alpha = 0.5f),
                            topLeft = Offset(8.dp.toPx(), 16.dp.toPx()),
                            size = Size(size.width - 16.dp.toPx(), size.height - 24.dp.toPx()),
                            cornerRadius = CornerRadius(14.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawLine(
                            color = amber,
                            start = Offset(14.dp.toPx(), 28.dp.toPx()),
                            end = Offset(size.width - 14.dp.toPx(), 28.dp.toPx()),
                            strokeWidth = 2.5.dp.toPx()
                        )
                        drawCircle(
                            color = teal.copy(alpha = 0.22f),
                            radius = 22.dp.toPx(),
                            center = Offset(size.width / 2f, size.height * 0.58f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Theaters,
                        contentDescription = null,
                        tint = amber,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.playback_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.playback_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onGoToStudio,
                    modifier = Modifier
                        .heightIn(min = 50.dp)
                        .testTag("empty_go_to_studio_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MovieFilter,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.action_go_to_studio))
                }
            }
        }
    }
}

@Composable
private fun ExportActionBar(
    copiedKey: String?,
    onCopyAll: () -> Unit,
    onCopyJson: () -> Unit,
    onShare: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val allCopied = copiedKey == "all_prompts"
        val jsonCopied = copiedKey == "json_pack"

        FilledTonalButton(
            onClick = onCopyAll,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("copy_all_prompts_button"),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = if (allCopied) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (allCopied) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        ) {
            Icon(
                imageVector = if (allCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(if (allCopied) R.string.action_copied else R.string.action_copy_all),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        FilledTonalButton(
            onClick = onCopyJson,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("copy_json_button"),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = if (jsonCopied) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (jsonCopied) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        ) {
            Icon(
                imageVector = if (jsonCopied) Icons.Rounded.Check else Icons.Rounded.Code,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(if (jsonCopied) R.string.action_copied else R.string.action_copy_json),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = onShare,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("share_pack_button"),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.action_share_pack),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DirectorOverviewCard(plan: ScenePlan) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("director_overview_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = plan.titleKu,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            if (plan.summaryKu.isNotBlank()) {
                Text(
                    text = plan.summaryKu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (plan.isFallback) {
                    MetaPill(
                        text = stringResource(R.string.overview_fallback_badge),
                        accent = MaterialTheme.colorScheme.primary
                    )
                }
                MetaPill(text = stringResource(plan.style.labelKuRes), accent = MaterialTheme.colorScheme.primary)
                MetaPill(text = stringResource(R.string.duration_seconds_label, plan.totalDurationSec), accent = MaterialTheme.colorScheme.tertiary)
                MetaPill(text = plan.aspectRatio.label, accent = MaterialTheme.colorScheme.onSurfaceVariant, forceLtr = true)
                MetaPill(text = plan.veoModel.modelId, accent = MaterialTheme.colorScheme.secondary, forceLtr = true)
            }

            if (plan.continuityNoteKu.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.overview_continuity_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = plan.continuityNoteKu,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.overview_palette_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    plan.paletteHex.forEach { hex ->
                        val color = parseHexColorOrFallback(hex, MaterialTheme.colorScheme.primary)
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                }
                Text(
                    text = if (plan.isFallback) {
                        stringResource(R.string.overview_planned_locally)
                    } else {
                        stringResource(R.string.overview_planned_by, plan.usedAiModel)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (plan.isFallback) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp).padding(top = 2.dp)
                )
                Text(
                    text = stringResource(R.string.overview_veo_note, plan.veoModel.modelId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    accent: Color,
    forceLtr: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        val label = @Composable {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = if (forceLtr) FontFamily.Monospace else FontFamily.SansSerif
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        if (forceLtr) LtrScope { label() } else label()
    }
}

@Composable
private fun ScenesHeaderRow(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.scenes_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = stringResource(R.string.scenes_count_badge, count),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneShotCard(
    shot: SceneShot,
    isActive: Boolean,
    isPlaying: Boolean,
    isExpanded: Boolean,
    isCopied: Boolean,
    onSelectAndPlay: () -> Unit,
    onToggleExpand: () -> Unit,
    onCopyPrompt: () -> Unit,
    onRegenerate: () -> Unit
) {
    val border by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(180),
        label = "shot_border_${shot.sceneNumber}"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scene_card_${shot.sceneNumber}"),
        shape = MaterialTheme.shapes.large,
        color = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(if (isActive) 1.6.dp else 1.dp, border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LtrScope {
                            Text(
                                text = "%02d".format(java.util.Locale.US, shot.sceneNumber),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = shot.titleKu,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isPlaying) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.scene_badge_live),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    LtrScope {
                        Text(
                            text = "${formatTimecode(shot.startSec.toFloat())} – ${formatTimecode(shot.endSec.toFloat())}  (${shot.durationSec}s)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(
                        if (isExpanded) R.string.action_collapse_prompt else R.string.action_expand_prompt
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (shot.actionKu.isNotBlank()) {
                Text(
                    text = shot.actionKu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShotCueTag(icon = Icons.Rounded.Videocam, text = shot.cameraMoveKu, tint = MaterialTheme.colorScheme.tertiary)
                ShotCueTag(icon = Icons.Rounded.SwapHoriz, text = shot.transition, tint = MaterialTheme.colorScheme.primary)
                if (shot.moodKu.isNotBlank()) {
                    ShotCueTag(icon = Icons.Rounded.WbTwilight, text = shot.moodKu, tint = MaterialTheme.colorScheme.secondary)
                }
                if (shot.soundCueKu.isNotBlank()) {
                    ShotCueTag(icon = Icons.Rounded.GraphicEq, text = shot.soundCueKu, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.scene_veo_prompt_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LtrScope {
                                Text(
                                    text = shot.veoPrompt,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (shot.negativePrompt.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.scene_negative_prompt_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                LtrScope {
                                    Text(
                                        text = shot.negativePrompt,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onSelectAndPlay,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("play_scene_${shot.sceneNumber}_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_play_scene),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onCopyPrompt,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("copy_scene_${shot.sceneNumber}_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isCopied) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isCopied) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                ) {
                    Icon(
                        imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(if (isCopied) R.string.action_copied else R.string.action_copy_prompt),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onRegenerate,
                    enabled = !shot.isRegenerating,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reroll_scene_${shot.sceneNumber}_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    if (shot.isRegenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_reroll_scene),
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShotCueTag(
    icon: ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
