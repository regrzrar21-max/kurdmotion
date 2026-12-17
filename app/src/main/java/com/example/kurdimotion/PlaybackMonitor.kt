package com.example.kurdimotion

import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.R
import java.io.File
import kotlinx.coroutines.delay

@Composable
fun AnimaticMonitorCard(
    plan: ScenePlan,
    activeShot: SceneShot?,
    selectedSceneIndex: Int,
    frameUri: Uri?,
    playbackPositionSec: Float,
    isPlaying: Boolean,
    isMuted: Boolean,
    isLooping: Boolean,
    playbackSpeed: Float,
    showSafeGuides: Boolean,
    seekRequestToken: Long,
    seekTargetMs: Long,
    onTogglePlayPause: () -> Unit,
    onPreviousScene: () -> Unit,
    onNextScene: () -> Unit,
    onReplay: () -> Unit,
    onSeek: (Float) -> Unit,
    onSelectScene: (Int) -> Unit,
    onToggleLoop: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleSafeGuides: () -> Unit,
    onToggleMute: () -> Unit,
    onClipEnded: () -> Unit,
    onVideoPositionTick: (Float) -> Unit,
    onVideoPlaybackError: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val activeVideoPath = remember(activeShot?.localVideoPath) {
        activeShot?.localVideoPath?.takeIf { File(it).exists() }
    }
    val hasRealVideo = activeVideoPath != null
    val isActiveShotRendering = activeShot?.videoState?.isActiveRequest == true

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context.applicationContext).build()
    }

    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var videoPixelRatio by remember { mutableFloatStateOf(1f) }
    var loadedPath by remember { mutableStateOf<String?>(null) }
    var handledSeekToken by remember { mutableLongStateOf(0L) }

    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestOnTogglePlayPause by rememberUpdatedState(onTogglePlayPause)
    val latestOnClipEnded by rememberUpdatedState(onClipEnded)
    val latestOnVideoPositionTick by rememberUpdatedState(onVideoPositionTick)
    val latestOnVideoPlaybackError by rememberUpdatedState(onVideoPlaybackError)
    val latestActiveShot by rememberUpdatedState(activeShot)

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
                videoPixelRatio = videoSize.pixelWidthHeightRatio
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED &&
                    latestIsPlaying &&
                    exoPlayer.mediaItemCount > 0
                ) {
                    latestOnClipEnded()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val detail = error.errorCodeName.ifBlank { error.localizedMessage }
                latestOnVideoPlaybackError(detail)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                exoPlayer.pause()
                if (latestIsPlaying) {
                    latestOnTogglePlayPause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(activeVideoPath, seekRequestToken) {
        if (activeVideoPath == null) {
            if (loadedPath != null || exoPlayer.mediaItemCount > 0) {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                loadedPath = null
                videoWidth = 0
                videoHeight = 0
                videoPixelRatio = 1f
            }
            handledSeekToken = seekRequestToken
        } else if (loadedPath != activeVideoPath) {
            val file = File(activeVideoPath)
            val initialPosMs = if (seekRequestToken != handledSeekToken) {
                seekTargetMs.coerceAtLeast(0L)
            } else {
                val shot = latestActiveShot
                if (shot != null) {
                    ((playbackPositionSec - shot.startSec) * 1000f).toLong().coerceAtLeast(0L)
                } else {
                    0L
                }
            }
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)), initialPosMs)
            exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
            exoPlayer.volume = if (isMuted) 0f else 1f
            exoPlayer.playWhenReady = isPlaying
            exoPlayer.prepare()
            loadedPath = activeVideoPath
            handledSeekToken = seekRequestToken
        } else if (seekRequestToken != handledSeekToken) {
            val durationMs = exoPlayer.duration
            val safeTargetMs = if (durationMs > 0L) {
                seekTargetMs.coerceIn(0L, (durationMs - 10L).coerceAtLeast(0L))
            } else {
                seekTargetMs.coerceAtLeast(0L)
            }
            exoPlayer.seekTo(safeTargetMs)
            if (exoPlayer.playbackState == Player.STATE_ENDED && isPlaying) {
                exoPlayer.playWhenReady = true
            }
            handledSeekToken = seekRequestToken
        }
    }

    LaunchedEffect(isPlaying, hasRealVideo) {
        if (hasRealVideo) {
            exoPlayer.playWhenReady = isPlaying
        } else {
            exoPlayer.playWhenReady = false
        }
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isPlaying, activeVideoPath) {
        if (isPlaying && activeVideoPath != null) {
            while (true) {
                val shot = latestActiveShot
                if (shot != null && loadedPath == activeVideoPath) {
                    val posSec = shot.startSec + (exoPlayer.currentPosition.coerceAtLeast(0L) / 1000f)
                    latestOnVideoPositionTick(posSec)
                }
                delay(50L)
            }
        }
    }

    val totalSec = plan.totalDurationSec.toFloat().coerceAtLeast(1f)
    val shotProgress = if (activeShot != null) {
        ((playbackPositionSec - activeShot.startSec) / activeShot.durationSec.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("animatic_monitor_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cinema letterbox stage honoring the plan's aspect ratio
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(238.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.Center
            ) {
                val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 16f / 9f
                val targetRatio = plan.aspectRatio.ratio
                val frameModifier = if (targetRatio >= containerRatio) {
                    Modifier.fillMaxWidth().aspectRatio(targetRatio)
                } else {
                    Modifier.fillMaxHeight().aspectRatio(targetRatio)
                }

                Box(
                    modifier = frameModifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    if (hasRealVideo) {
                        val sizeState by rememberUpdatedState(Triple(videoWidth, videoHeight, videoPixelRatio))
                        AndroidView(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("veo_video_surface"),
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    isOpaque = false
                                    keepScreenOn = isPlaying
                                    addOnLayoutChangeListener(
                                        View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                                            val tv = view as TextureView
                                            val (w, h, pr) = sizeState
                                            applyCenterCropTransform(tv, w, h, pr)
                                        }
                                    )
                                    exoPlayer.setVideoTextureView(this)
                                }
                            },
                            update = { tv ->
                                tv.keepScreenOn = isPlaying
                                applyCenterCropTransform(tv, videoWidth, videoHeight, videoPixelRatio)
                            },
                            onRelease = { tv ->
                                tv.keepScreenOn = false
                                exoPlayer.clearVideoTextureView(tv)
                            }
                        )
                    } else if (frameUri != null && activeShot != null) {
                        val (scale, tx, ty) = computeMotionTransform(
                            direction = activeShot.motionDirection,
                            progress = shotProgress
                        )
                        AsyncImage(
                            model = frameUri,
                            contentDescription = stringResource(R.string.cd_selected_frame),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = tx * size.width
                                    translationY = ty * size.height
                                }
                        )
                        val tintHex = plan.paletteHex.getOrNull(selectedSceneIndex % plan.paletteHex.size)
                        val tintColor = tintHex?.let {
                            parseHexColorOrFallback(it, Color.Transparent)
                        } ?: Color.Transparent
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tintColor.copy(alpha = 0.14f))
                        )
                    } else {
                        AnimatedStoryboardSlate(
                            plan = plan,
                            shotIndex = selectedSceneIndex,
                            direction = activeShot?.motionDirection ?: MotionDirection.ZOOM_IN,
                            progress = shotProgress,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (showSafeGuides) {
                        SafeAreaReticleOverlay(modifier = Modifier.fillMaxSize())
                    }

                    if (isActiveShotRendering && activeShot != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f))
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(34.dp),
                                    strokeWidth = 3.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = shotVideoStateLabel(activeShot.videoState),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Top monitor HUD overlays
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.scrim
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val dotColor = when {
                                isActiveShotRendering -> MaterialTheme.colorScheme.primary
                                isPlaying -> MaterialTheme.colorScheme.secondary
                                hasRealVideo -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val badgeText = when {
                                isActiveShotRendering -> stringResource(R.string.monitor_badge_rendering)
                                hasRealVideo -> stringResource(R.string.monitor_badge_veo_video)
                                frameUri != null -> stringResource(R.string.monitor_badge_animatic)
                                else -> stringResource(R.string.monitor_badge_slate)
                            }
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = if (hasRealVideo && !isActiveShotRendering) {
                                        FontFamily.Monospace
                                    } else {
                                        FontFamily.SansSerif
                                    },
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (hasRealVideo && !isActiveShotRendering) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }

                    LtrScope {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.scrim
                        ) {
                            Text(
                                text = "${formatTimecode(playbackPositionSec)} / ${formatTimecode(totalSec)} · S${selectedSceneIndex + 1}/${plan.shots.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Bottom active shot title & camera cue scrim
                if (activeShot != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, MaterialTheme.colorScheme.scrim)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeShot.sceneNumber}. ${activeShot.titleKu}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = activeShot.cameraMoveKu,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            LtrScope {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                                ) {
                                    Text(
                                        text = plan.aspectRatio.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Proportional shot track + LTR scrubber (media timelines run left-to-right per bidi UX)
            LtrScope {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val segmentColors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.secondary
                        )
                        plan.shots.forEachIndexed { idx, shot ->
                            val isActive = idx == selectedSceneIndex
                            val isReady = shot.videoState is ShotVideoState.Ready
                            val baseColor = segmentColors[idx % segmentColors.size]
                            val fill by animateColorAsState(
                                targetValue = when {
                                    isActive -> baseColor
                                    isReady -> baseColor.copy(alpha = 0.68f)
                                    else -> baseColor.copy(alpha = 0.28f)
                                },
                                animationSpec = tween(160),
                                label = "seg_color_$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(shot.durationSec.toFloat().coerceAtLeast(1f))
                                    .fillMaxHeight()
                                    .clickable(role = Role.Button) { onSelectScene(idx) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (isActive) 14.dp else 10.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(fill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isReady) {
                                        Box(
                                            modifier = Modifier
                                                .size(if (isActive) 5.dp else 4.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.onPrimary)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val sliderCd = stringResource(R.string.cd_timeline_slider)
                    Slider(
                        value = playbackPositionSec.coerceIn(0f, totalSec),
                        onValueChange = onSeek,
                        valueRange = 0f..totalSec,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = sliderCd }
                            .testTag("timeline_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                // Primary transport controls row (symmetrical, comfortably fits narrow phones)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleLoop,
                        modifier = Modifier.testTag("toggle_loop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = stringResource(R.string.cd_toggle_loop),
                            tint = if (isLooping) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(
                        onClick = onPreviousScene,
                        enabled = selectedSceneIndex > 0,
                        modifier = Modifier.testTag("prev_scene_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_prev_scene),
                            tint = if (selectedSceneIndex > 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                        )
                    }

                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("play_pause_button"),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = onNextScene,
                        enabled = selectedSceneIndex < plan.shots.lastIndex,
                        modifier = Modifier.testTag("next_scene_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_scene),
                            tint = if (selectedSceneIndex < plan.shots.lastIndex) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                        )
                    }

                    IconButton(
                        onClick = onReplay,
                        modifier = Modifier.testTag("replay_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = stringResource(R.string.cd_replay),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Secondary utility controls row (speed, mute, safe guides, target Veo model)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onCycleSpeed)
                                .testTag("cycle_speed_button"),
                            color = Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.speed_label,
                                            formatSpeedLabel(playbackSpeed)
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("toggle_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = stringResource(R.string.cd_toggle_mute),
                                tint = if (isMuted) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        IconButton(
                            onClick = onToggleSafeGuides,
                            modifier = Modifier.testTag("toggle_guides_button")
                        ) {
                            Icon(
                                imageVector = if (showSafeGuides) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                                contentDescription = stringResource(R.string.cd_toggle_guides),
                                tint = if (showSafeGuides) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = plan.veoModel.modelId,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun applyCenterCropTransform(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int,
    pixelWidthHeightRatio: Float
) {
    val viewWidth = textureView.width.toFloat()
    val viewHeight = textureView.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) {
        return
    }
    val adjustedVideoWidth = videoWidth * pixelWidthHeightRatio.coerceAtLeast(0.01f)
    val videoAspect = adjustedVideoWidth / videoHeight.toFloat()
    val viewAspect = viewWidth / viewHeight
    val scaleX: Float
    val scaleY: Float
    if (videoAspect > viewAspect) {
        scaleX = videoAspect / viewAspect
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewAspect / videoAspect
    }
    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}

private fun computeMotionTransform(
    direction: MotionDirection,
    progress: Float
): Triple<Float, Float, Float> {
    val t = progress.coerceIn(0f, 1f)
    return when (direction) {
        MotionDirection.ZOOM_IN -> Triple(1.00f + 0.16f * t, 0f, 0f)
        MotionDirection.ZOOM_OUT -> Triple(1.16f - 0.16f * t, 0f, 0f)
        MotionDirection.PAN_LEFT -> Triple(1.14f, 0.055f - 0.11f * t, 0f)
        MotionDirection.PAN_RIGHT -> Triple(1.14f, -0.055f + 0.11f * t, 0f)
        MotionDirection.TILT_UP -> Triple(1.14f, 0f, 0.05f - 0.10f * t)
        MotionDirection.TILT_DOWN -> Triple(1.14f, 0f, -0.05f + 0.10f * t)
        MotionDirection.STATIC -> Triple(1.02f + 0.01f * t, 0f, 0f)
    }
}

@Composable
private fun AnimatedStoryboardSlate(
    plan: ScenePlan,
    shotIndex: Int,
    direction: MotionDirection,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val palette = plan.paletteHex.mapIndexed { idx, hex ->
        val fallback = when (idx % 3) {
            0 -> MaterialTheme.colorScheme.primary
            1 -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.secondary
        }
        parseHexColorOrFallback(hex, fallback)
    }
    val c1 = palette.getOrElse(shotIndex % palette.size) { MaterialTheme.colorScheme.primary }
    val c2 = palette.getOrElse((shotIndex + 1) % palette.size) { MaterialTheme.colorScheme.tertiary }
    val c3 = palette.getOrElse((shotIndex + 2) % palette.size) { MaterialTheme.colorScheme.secondary }
    val (scale, tx, ty) = computeMotionTransform(direction, progress)

    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(c1.copy(alpha = 0.42f), c2.copy(alpha = 0.30f), c3.copy(alpha = 0.36f)),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        )
        val cx = size.width * (0.5f + tx * 2.2f)
        val cy = size.height * (0.48f + ty * 2.2f)
        val baseRadius = size.minDimension * 0.28f * scale

        drawCircle(
            color = c1.copy(alpha = 0.28f),
            radius = baseRadius * 1.45f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = c2.copy(alpha = 0.55f),
            radius = baseRadius,
            center = Offset(cx - tx * size.width * 0.8f, cy),
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = c3.copy(alpha = 0.65f),
            radius = baseRadius * 0.42f,
            center = Offset(cx + baseRadius * 0.55f, cy - baseRadius * 0.38f)
        )
        val horizonY = size.height * (0.68f + ty * 0.8f)
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(0f, horizonY),
            end = Offset(size.width, horizonY),
            strokeWidth = 1.4.dp.toPx()
        )
        val arrowLen = 28.dp.toPx()
        val endOffset = when (direction) {
            MotionDirection.PAN_LEFT -> Offset(cx - arrowLen, cy)
            MotionDirection.PAN_RIGHT -> Offset(cx + arrowLen, cy)
            MotionDirection.TILT_UP -> Offset(cx, cy - arrowLen)
            MotionDirection.TILT_DOWN -> Offset(cx, cy + arrowLen)
            MotionDirection.ZOOM_IN -> Offset(cx, cy - 2f)
            MotionDirection.ZOOM_OUT -> Offset(cx, cy + 2f)
            MotionDirection.STATIC -> Offset(cx, cy)
        }
        drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = Offset(cx, cy),
            end = endOffset,
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun SafeAreaReticleOverlay(modifier: Modifier = Modifier) {
    val lineColor = Color.White.copy(alpha = 0.22f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), 1.dp.toPx())
        drawLine(lineColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), 1.dp.toPx())
        drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), 1.dp.toPx())
        drawLine(lineColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), 1.dp.toPx())
        val mx = w * 0.05f
        val my = h * 0.05f
        drawRect(
            color = lineColor,
            topLeft = Offset(mx, my),
            size = Size(w - mx * 2f, h - my * 2f),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
