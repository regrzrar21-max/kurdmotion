package com.example.kurdimotion

import android.net.Uri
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R

@Composable
fun StudioCreateScreen(
    uiState: StudioUiState,
    onPickFrame: () -> Unit,
    onRemoveFrame: () -> Unit,
    onPromptChanged: (String) -> Unit,
    onApplySample: (String) -> Unit,
    onClearPrompt: () -> Unit,
    onEnhancePrompt: () -> Unit,
    onSelectStyle: (AnimationStyle) -> Unit,
    onSelectDuration: (DurationPreset) -> Unit,
    onSelectAspectRatio: (AspectRatioPreset) -> Unit,
    onSelectVeoModel: (VeoModel) -> Unit,
    onGeneratePlan: () -> Unit,
    onCancelGeneration: () -> Unit,
    onOpenPlayback: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoColumn = maxWidth >= 860.dp

        if (isTwoColumn) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1280.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    StartingFrameSection(
                        frameUri = uiState.selectedFrameUri,
                        resolution = uiState.selectedFrameResolution,
                        aspectRatio = uiState.selectedAspectRatio,
                        onPickFrame = onPickFrame,
                        onRemoveFrame = onRemoveFrame
                    )
                    PromptInputSection(
                        prompt = uiState.motionPromptKu,
                        isEnhancing = uiState.isEnhancingPrompt,
                        isBusy = uiState.isBusy,
                        onPromptChanged = onPromptChanged,
                        onApplySample = onApplySample,
                        onClearPrompt = onClearPrompt,
                        onEnhancePrompt = onEnhancePrompt
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    StylePresetSection(
                        selectedStyle = uiState.selectedStyle,
                        onSelectStyle = onSelectStyle
                    )
                    DurationPresetSection(
                        selectedDuration = uiState.selectedDuration,
                        onSelectDuration = onSelectDuration
                    )
                    AspectRatioSection(
                        selectedRatio = uiState.selectedAspectRatio,
                        onSelectRatio = onSelectAspectRatio
                    )
                    VeoModelSection(
                        selectedModel = uiState.selectedVeoModel,
                        onSelectModel = onSelectVeoModel
                    )
                    GenerateActionSection(
                        uiState = uiState,
                        onGeneratePlan = onGeneratePlan,
                        onCancelGeneration = onCancelGeneration,
                        onOpenPlayback = onOpenPlayback
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .testTag("studio_create_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    item(key = "frame") {
                        StartingFrameSection(
                            frameUri = uiState.selectedFrameUri,
                            resolution = uiState.selectedFrameResolution,
                            aspectRatio = uiState.selectedAspectRatio,
                            onPickFrame = onPickFrame,
                            onRemoveFrame = onRemoveFrame
                        )
                    }
                    item(key = "prompt") {
                        PromptInputSection(
                            prompt = uiState.motionPromptKu,
                            isEnhancing = uiState.isEnhancingPrompt,
                            isBusy = uiState.isBusy,
                            onPromptChanged = onPromptChanged,
                            onApplySample = onApplySample,
                            onClearPrompt = onClearPrompt,
                            onEnhancePrompt = onEnhancePrompt
                        )
                    }
                    item(key = "style") {
                        StylePresetSection(
                            selectedStyle = uiState.selectedStyle,
                            onSelectStyle = onSelectStyle
                        )
                    }
                    item(key = "duration") {
                        DurationPresetSection(
                            selectedDuration = uiState.selectedDuration,
                            onSelectDuration = onSelectDuration
                        )
                    }
                    item(key = "ratio") {
                        AspectRatioSection(
                            selectedRatio = uiState.selectedAspectRatio,
                            onSelectRatio = onSelectAspectRatio
                        )
                    }
                    item(key = "model") {
                        VeoModelSection(
                            selectedModel = uiState.selectedVeoModel,
                            onSelectModel = onSelectVeoModel
                        )
                    }
                    item(key = "generate") {
                        GenerateActionSection(
                            uiState = uiState,
                            onGeneratePlan = onGeneratePlan,
                            onCancelGeneration = onCancelGeneration,
                            onOpenPlayback = onOpenPlayback
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StartingFrameSection(
    frameUri: Uri?,
    resolution: String?,
    aspectRatio: AspectRatioPreset,
    onPickFrame: () -> Unit,
    onRemoveFrame: () -> Unit
) {
    val hasFrame = frameUri != null

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioSectionHeader(
            stepNumber = "01",
            title = stringResource(R.string.section_frame_title),
            icon = Icons.Rounded.Image,
            trailing = {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (hasFrame) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        1.dp,
                        if (hasFrame) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Text(
                        text = stringResource(
                            if (hasFrame) R.string.section_frame_badge_ready
                            else R.string.section_frame_badge_optional
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasFrame) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (hasFrame) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RegistrationPegStrip()

                if (hasFrame) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    ) {
                        AsyncImage(
                            model = frameUri,
                            contentDescription = stringResource(R.string.cd_selected_frame),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        FrameCropGuideOverlay(
                            aspectRatio = aspectRatio.ratio,
                            modifier = Modifier.fillMaxSize()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.scrim
                            ) {
                                Text(
                                    text = stringResource(R.string.frame_tag_starting),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (!resolution.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.scrim
                                ) {
                                    LtrScope {
                                        Text(
                                            text = resolution,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.scrim
                        ) {
                            Text(
                                text = stringResource(R.string.frame_tag_guide_label, aspectRatio.label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onPickFrame,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("change_frame_button"),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = stringResource(R.string.cd_change_frame),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.action_change_frame))
                        }
                        OutlinedButton(
                            onClick = onRemoveFrame,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("remove_frame_button"),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.secondary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_remove_frame),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.action_remove_frame))
                        }
                    }
                } else {
                    EmptyFramePickerStage(onPickFrame = onPickFrame)
                }
            }
        }
    }
}

@Composable
private fun EmptyFramePickerStage(onPickFrame: () -> Unit) {
    val amber = MaterialTheme.colorScheme.primary
    val teal = MaterialTheme.colorScheme.tertiary
    val outline = MaterialTheme.colorScheme.outline

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 188.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.90f)
                    )
                )
            )
            .clickable(role = Role.Button, onClick = onPickFrame)
            .testTag("pick_frame_stage"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val inset = 8.dp.toPx()
            drawRoundRect(
                color = outline.copy(alpha = 0.7f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(
                    width = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                )
            )
            val tick = 16.dp.toPx()
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            // Corner registration marks
            drawLine(amber, Offset(inset, inset + tick), Offset(inset, inset), stroke.width, StrokeCap.Round)
            drawLine(amber, Offset(inset, inset), Offset(inset + tick, inset), stroke.width, StrokeCap.Round)
            drawLine(teal, Offset(size.width - inset - tick, inset), Offset(size.width - inset, inset), stroke.width, StrokeCap.Round)
            drawLine(teal, Offset(size.width - inset, inset), Offset(size.width - inset, inset + tick), stroke.width, StrokeCap.Round)
            drawLine(teal, Offset(inset, size.height - inset - tick), Offset(inset, size.height - inset), stroke.width, StrokeCap.Round)
            drawLine(teal, Offset(inset, size.height - inset), Offset(inset + tick, size.height - inset), stroke.width, StrokeCap.Round)
            drawLine(amber, Offset(size.width - inset - tick, size.height - inset), Offset(size.width - inset, size.height - inset), stroke.width, StrokeCap.Round)
            drawLine(amber, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - tick), stroke.width, StrokeCap.Round)
        }

        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, amber.copy(alpha = 0.5f)),
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        tint = amber,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.frame_empty_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.frame_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            FilledTonalButton(
                onClick = onPickFrame,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pick_frame_button"),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.action_pick_frame))
            }
        }
    }
}

@Composable
private fun FrameCropGuideOverlay(
    aspectRatio: Float,
    modifier: Modifier = Modifier
) {
    val guideColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
    Canvas(modifier = modifier) {
        val pad = 16.dp.toPx()
        val availW = (size.width - pad * 2).coerceAtLeast(1f)
        val availH = (size.height - pad * 2).coerceAtLeast(1f)
        val (boxW, boxH) = if (availW / availH > aspectRatio) {
            (availH * aspectRatio) to availH
        } else {
            availW to (availW / aspectRatio)
        }
        val left = (size.width - boxW) / 2f
        val top = (size.height - boxH) / 2f
        drawRect(
            color = guideColor,
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            style = Stroke(
                width = 1.3.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
        )
    }
}

@Composable
private fun PromptInputSection(
    prompt: String,
    isEnhancing: Boolean,
    isBusy: Boolean,
    onPromptChanged: (String) -> Unit,
    onApplySample: (String) -> Unit,
    onClearPrompt: () -> Unit,
    onEnhancePrompt: () -> Unit
) {
    val sample1 = stringResource(R.string.prompt_sample_1_text)
    val sample2 = stringResource(R.string.prompt_sample_2_text)
    val sample3 = stringResource(R.string.prompt_sample_3_text)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioSectionHeader(
            stepNumber = "02",
            title = stringResource(R.string.section_prompt_title),
            icon = Icons.Rounded.EditNote,
            trailing = {
                Text(
                    text = stringResource(R.string.prompt_char_count, prompt.length),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = onPromptChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 124.dp)
                        .testTag("kurdish_prompt_input"),
                    enabled = !isBusy,
                    label = { Text(text = stringResource(R.string.prompt_label)) },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.prompt_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    minLines = 3,
                    maxLines = 6,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    trailingIcon = {
                        if (prompt.isNotEmpty() && !isBusy) {
                            IconButton(
                                onClick = onClearPrompt,
                                modifier = Modifier.testTag("clear_prompt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_clear_prompt),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.prompt_samples_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onEnhancePrompt,
                        enabled = !isBusy,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("enhance_prompt_button"),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.tertiary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        if (isEnhancing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_enhancing_prompt),
                                style = MaterialTheme.typography.labelMedium
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_enhance_prompt),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val samples = listOf(
                        Triple("sample_1", stringResource(R.string.prompt_sample_1_title), sample1),
                        Triple("sample_2", stringResource(R.string.prompt_sample_2_title), sample2),
                        Triple("sample_3", stringResource(R.string.prompt_sample_3_title), sample3)
                    )
                    samples.forEach { (key, title, body) ->
                        FilterChip(
                            selected = prompt.trim() == body.trim(),
                            onClick = { onApplySample(body) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("prompt_chip_$key"),
                            label = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !isBusy,
                                selected = prompt.trim() == body.trim(),
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StylePresetSection(
    selectedStyle: AnimationStyle,
    onSelectStyle: (AnimationStyle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioSectionHeader(
            stepNumber = "03",
            title = stringResource(R.string.section_style_title),
            icon = Icons.Rounded.Palette
        )
        val rows = AnimationStyle.entries.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { style ->
                        StylePresetCard(
                            style = style,
                            selected = style == selectedStyle,
                            onClick = { onSelectStyle(style) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationPresetSection(
    selectedDuration: DurationPreset,
    onSelectDuration: (DurationPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioSectionHeader(
            stepNumber = "04",
            title = stringResource(R.string.section_duration_title),
            icon = Icons.Rounded.Schedule
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DurationPreset.entries.forEach { preset ->
                val selected = preset == selectedDuration
                val border by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    tween(160),
                    label = "dur_border"
                )
                val bg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    tween(160),
                    label = "dur_bg"
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 68.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.RadioButton) { onSelectDuration(preset) }
                        .testTag("duration_preset_${preset.seconds}s"),
                    shape = MaterialTheme.shapes.medium,
                    color = bg,
                    border = BorderStroke(if (selected) 1.6.dp else 1.dp, border)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        LtrScope {
                            Text(
                                text = stringResource(R.string.duration_short_tag, preset.seconds),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        Text(
                            text = stringResource(R.string.duration_shots_hint, preset.targetShotCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AspectRatioSection(
    selectedRatio: AspectRatioPreset,
    onSelectRatio: (AspectRatioPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioSectionHeader(
            stepNumber = "05",
            title = stringResource(R.string.section_ratio_title),
            icon = Icons.Rounded.AspectRatio,
            trailing = {
                LtrScope {
                    Text(
                        text = selectedRatio.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                val selected = preset == selectedRatio
                val border by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    tween(160),
                    label = "ratio_border"
                )
                val bg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    tween(160),
                    label = "ratio_bg"
                )
                Surface(
                    modifier = Modifier
                        .widthIn(min = 78.dp)
                        .heightIn(min = 78.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.RadioButton) { onSelectRatio(preset) }
                        .testTag("aspect_ratio_${preset.label.replace(':', '_')}"),
                    shape = MaterialTheme.shapes.medium,
                    color = bg,
                    border = BorderStroke(if (selected) 1.6.dp else 1.dp, border)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AspectRatioPreviewGlyph(ratio = preset.ratio, selected = selected)
                        LtrScope {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        Text(
                            text = stringResource(preset.labelKuRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VeoModelSection(
    selectedModel: VeoModel,
    onSelectModel: (VeoModel) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioSectionHeader(
            stepNumber = "06",
            title = stringResource(R.string.section_model_title),
            icon = Icons.Rounded.Memory
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            VeoModel.entries.forEach { model ->
                val selected = model == selectedModel
                val accent = if (model == VeoModel.VEO_3_1_FAST) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                }
                val icon = if (model == VeoModel.VEO_3_1_FAST) {
                    Icons.Rounded.Bolt
                } else {
                    Icons.Rounded.HighQuality
                }
                val border by animateColorAsState(
                    if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                    tween(160),
                    label = "model_border"
                )
                val bg by animateColorAsState(
                    if (selected) accent.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    tween(160),
                    label = "model_bg"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 76.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.RadioButton) { onSelectModel(model) }
                        .testTag("veo_model_${model.modelId}"),
                    shape = MaterialTheme.shapes.medium,
                    color = bg,
                    border = BorderStroke(if (selected) 1.6.dp else 1.dp, border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.18f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(model.titleKuRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = accent.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = stringResource(model.badgeKuRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            LtrScope {
                                Text(
                                    text = model.modelId,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = accent.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = stringResource(model.descriptionKuRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenerateActionSection(
    uiState: StudioUiState,
    onGeneratePlan: () -> Unit,
    onCancelGeneration: () -> Unit,
    onOpenPlayback: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimatedVisibility(
            visible = uiState.isGenerating,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generation_progress_card"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.4.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = uiState.generationStatusMessage.ifBlank {
                                stringResource(R.string.status_calling_gemini)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    OutlinedButton(
                        onClick = onCancelGeneration,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("cancel_generation_button"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                }
            }
        }

        if (!uiState.isGenerating) {
            if (!uiState.hasApiKey) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_no_key_hint"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp)
                        )
                        Text(
                            text = stringResource(R.string.studio_no_key_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Button(
                onClick = onGeneratePlan,
                enabled = !uiState.isEnhancingPrompt,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("generate_plan_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f)
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (uiState.scenePlan == null) R.string.action_generate_plan
                        else R.string.action_regenerate_plan
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        val existingPlan = uiState.scenePlan
        if (existingPlan != null && !uiState.isGenerating) {
            FilledTonalButton(
                onClick = onOpenPlayback,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_playback_button"),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Theaters,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.tertiary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.action_open_playback, existingPlan.shots.size))
            }
        }
    }
}
