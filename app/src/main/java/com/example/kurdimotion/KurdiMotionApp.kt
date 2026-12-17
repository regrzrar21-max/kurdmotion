package com.example.kurdimotion

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R

@Composable
fun KurdiMotionApp(viewModel: StudioViewModel) {
    KurdiMotionTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val context = LocalContext.current

        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                viewModel.onFramePicked(uri)
            }
        }

        val launchFramePicker: () -> Unit = {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        BackHandler(enabled = uiState.activeTab != StudioTab.STUDIO) {
            viewModel.selectTab(StudioTab.STUDIO)
        }

        val sceneCount = uiState.scenePlan?.shots?.size ?: 0
        val hasResettable = uiState.selectedFrameUri != null ||
            uiState.motionPromptKu.isNotBlank() ||
            uiState.scenePlan != null

        val shareChooserTitle = stringResource(R.string.share_chooser_title)

        Box(modifier = Modifier.fillMaxSize()) {
            CelStudioBackdrop()

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 720.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        KurdiMotionNavRail(
                            activeTab = uiState.activeTab,
                            sceneCount = sceneCount,
                            onSelectTab = viewModel::selectTab
                        )
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            KurdiMotionTopBar(
                                hasApiKey = uiState.hasApiKey,
                                hasResettableContent = hasResettable,
                                isBusy = uiState.isBusy,
                                onResetClick = viewModel::resetStudio
                            )
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                KurdiMotionBottomBar(
                                    activeTab = uiState.activeTab,
                                    sceneCount = sceneCount,
                                    onSelectTab = viewModel::selectTab
                                )
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .then(if (useNavRail) Modifier.navigationBarsPadding() else Modifier)
                                .imePadding()
                        ) {
                            StudioStatusBanner(
                                banner = uiState.banner,
                                onDismiss = viewModel::dismissBanner,
                                onRetry = viewModel::onBannerRetry
                            )

                            Crossfade(
                                targetState = uiState.activeTab,
                                animationSpec = tween(220),
                                label = "studio_tab_crossfade",
                                modifier = Modifier.weight(1f)
                            ) { tab ->
                                when (tab) {
                                    StudioTab.STUDIO -> StudioCreateScreen(
                                        uiState = uiState,
                                        onPickFrame = launchFramePicker,
                                        onRemoveFrame = viewModel::removeSelectedFrame,
                                        onPromptChanged = viewModel::onPromptChanged,
                                        onApplySample = viewModel::applySamplePrompt,
                                        onClearPrompt = viewModel::clearPrompt,
                                        onEnhancePrompt = viewModel::enhancePrompt,
                                        onSelectStyle = viewModel::selectStyle,
                                        onSelectDuration = viewModel::selectDuration,
                                        onSelectAspectRatio = viewModel::selectAspectRatio,
                                        onSelectVeoModel = viewModel::selectVeoModel,
                                        onGeneratePlan = viewModel::generateScenePlan,
                                        onCancelGeneration = viewModel::cancelGeneration,
                                        onOpenPlayback = { viewModel.selectTab(StudioTab.PLAYBACK) }
                                    )

                                    StudioTab.PLAYBACK -> PlaybackScenePlanScreen(
                                        uiState = uiState,
                                        onGoToStudio = { viewModel.selectTab(StudioTab.STUDIO) },
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onPreviousScene = viewModel::previousScene,
                                        onNextScene = viewModel::nextScene,
                                        onReplay = viewModel::replayFromStart,
                                        onSeek = viewModel::seekTo,
                                        onSelectScene = viewModel::selectScene,
                                        onToggleLoop = viewModel::toggleLoop,
                                        onCycleSpeed = viewModel::cyclePlaybackSpeed,
                                        onToggleSafeGuides = viewModel::toggleSafeGuides,
                                        onToggleMute = viewModel::toggleMute,
                                        onClipEnded = viewModel::onClipEnded,
                                        onVideoPositionTick = viewModel::onVideoPositionTick,
                                        onVideoPlaybackError = viewModel::onVideoPlaybackError,
                                        onRenderAllVideos = viewModel::renderRemainingVideos,
                                        onRenderSceneVideo = viewModel::renderSingleSceneVideo,
                                        onCancelVideoRendering = viewModel::cancelVideoRendering,
                                        onToggleSceneExpanded = viewModel::toggleSceneExpanded,
                                        onRegenerateScene = viewModel::regenerateScene,
                                        onCopySinglePrompt = { shot ->
                                            val text = if (shot.negativePrompt.isNotBlank()) {
                                                "${shot.veoPrompt}\n\nNegative: ${shot.negativePrompt}"
                                            } else {
                                                shot.veoPrompt
                                            }
                                            copyToClipboard(context, "Veo Scene ${shot.sceneNumber}", text)
                                            viewModel.notifyCopied(
                                                feedbackKey = "shot_${shot.sceneNumber}",
                                                message = context.getString(R.string.banner_copied_prompt, shot.sceneNumber)
                                            )
                                        },
                                        onCopyAllPrompts = { plan ->
                                            copyToClipboard(context, "KurdiMotion Prompts", buildVeoExportText(plan))
                                            viewModel.notifyCopied(
                                                feedbackKey = "all_prompts",
                                                message = context.getString(R.string.banner_copied_all)
                                            )
                                        },
                                        onCopyJson = { plan ->
                                            copyToClipboard(context, "KurdiMotion JSON", buildVeoExportJson(plan))
                                            viewModel.notifyCopied(
                                                feedbackKey = "json_pack",
                                                message = context.getString(R.string.banner_copied_json)
                                            )
                                        },
                                        onSharePack = { plan ->
                                            val payload = buildVeoExportText(plan)
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "KurdiMotion — ${plan.titleKu}")
                                                putExtra(Intent.EXTRA_TEXT, payload)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(sendIntent, shareChooserTitle)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    manager?.setPrimaryClip(ClipData.newPlainText(label, text))
}
