package com.example.kurdimotion

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val VM_TAG = "StudioViewModel"
private val SPEED_STEPS = listOf(0.5f, 1f, 1.5f, 2f)
private const val PLAYBACK_TICK_MS = 33L

class StudioViewModel(
    private val repository: ScenePlanRepository,
    private val videoRepository: VeoVideoRepository,
    context: Context
) : ViewModel() {

    private val appContext = context.applicationContext
    private val bannerIdCounter = AtomicLong(1L)
    private val seekTokenCounter = AtomicLong(1L)

    private val _uiState = MutableStateFlow(
        StudioUiState(hasApiKey = repository.hasApiKey && videoRepository.hasApiKey)
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null
    private var videoRenderJob: Job? = null
    private var enhanceJob: Job? = null
    private var playbackJob: Job? = null
    private var copiedResetJob: Job? = null

    fun selectTab(tab: StudioTab) {
        if (tab != StudioTab.PLAYBACK) {
            pausePlayback()
        }
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun onFramePicked(uri: Uri?) {
        if (uri == null) return
        _uiState.update {
            it.copy(
                selectedFrameUri = uri,
                selectedFrameResolution = null
            )
        }
        showBanner(BannerTone.SUCCESS, str(R.string.banner_frame_selected))
        viewModelScope.launch {
            val resolution = repository.readImageResolution(uri)
            _uiState.update { state ->
                if (state.selectedFrameUri == uri) {
                    state.copy(selectedFrameResolution = resolution)
                } else {
                    state
                }
            }
        }
    }

    fun removeSelectedFrame() {
        _uiState.update {
            it.copy(selectedFrameUri = null, selectedFrameResolution = null)
        }
        showBanner(BannerTone.INFO, str(R.string.banner_frame_removed))
    }

    fun onPromptChanged(value: String) {
        _uiState.update { it.copy(motionPromptKu = value) }
    }

    fun applySamplePrompt(sampleText: String) {
        _uiState.update { it.copy(motionPromptKu = sampleText, banner = null) }
    }

    fun clearPrompt() {
        _uiState.update { it.copy(motionPromptKu = "") }
    }

    fun selectStyle(style: AnimationStyle) {
        _uiState.update { it.copy(selectedStyle = style) }
    }

    fun selectDuration(duration: DurationPreset) {
        _uiState.update { it.copy(selectedDuration = duration) }
    }

    fun selectAspectRatio(ratio: AspectRatioPreset) {
        _uiState.update { it.copy(selectedAspectRatio = ratio) }
    }

    fun selectVeoModel(model: VeoModel) {
        _uiState.update { it.copy(selectedVeoModel = model) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun onBannerRetry() {
        val action = _uiState.value.banner?.retryAction ?: BannerRetryAction.NONE
        dismissBanner()
        when (action) {
            BannerRetryAction.GENERATE_PLAN -> generateScenePlan()
            BannerRetryAction.RENDER_VIDEOS -> renderRemainingVideos()
            BannerRetryAction.NONE -> Unit
        }
    }

    fun enhancePrompt() {
        val snapshot = _uiState.value
        val raw = snapshot.motionPromptKu.trim()
        if (raw.isBlank()) {
            showBanner(BannerTone.WARNING, str(R.string.banner_prompt_required_enhance))
            return
        }
        if (snapshot.isBusy) return

        enhanceJob?.cancel()
        enhanceJob = viewModelScope.launch {
            _uiState.update { it.copy(isEnhancingPrompt = true, banner = null) }
            try {
                val outcome = repository.enhanceKurdishPrompt(raw, snapshot.selectedStyle)
                _uiState.update {
                    it.copy(motionPromptKu = outcome.value, isEnhancingPrompt = false)
                }
                if (outcome.isFallback) {
                    showBanner(BannerTone.INFO, str(R.string.banner_prompt_enhanced_local))
                } else {
                    showBanner(BannerTone.SUCCESS, str(R.string.banner_prompt_enhanced))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Prompt enhancement timed out", e)
                _uiState.update { it.copy(isEnhancingPrompt = false) }
                showBanner(BannerTone.ERROR, str(R.string.banner_error_timeout))
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isEnhancingPrompt = false) }
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Prompt enhancement failed", e)
                _uiState.update { it.copy(isEnhancingPrompt = false) }
                showBanner(
                    BannerTone.ERROR,
                    mapErrorMessage(e) { detail -> str(R.string.banner_error_enhance, detail) }
                )
            }
        }
    }

    fun generateScenePlan() {
        val snapshot = _uiState.value
        val prompt = snapshot.motionPromptKu.trim()
        if (prompt.isBlank()) {
            showBanner(BannerTone.WARNING, str(R.string.banner_prompt_required))
            return
        }
        if (snapshot.isGenerating) return

        pausePlayback()
        stopVideoRenderJobInternal(resetInProgressToIdle = true)
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    generationStatusMessage = str(R.string.status_calling_gemini),
                    banner = null
                )
            }
            try {
                val plan = repository.generateScenePlan(
                    promptKu = prompt,
                    style = snapshot.selectedStyle,
                    duration = snapshot.selectedDuration,
                    aspectRatio = snapshot.selectedAspectRatio,
                    veoModel = snapshot.selectedVeoModel,
                    startingFrameUri = snapshot.selectedFrameUri,
                    onStageChanged = { stage ->
                        val messageRes = when (stage) {
                            GenerationStage.PREPARING_FRAME -> R.string.status_preparing_frame
                            GenerationStage.CALLING_GEMINI -> R.string.status_calling_gemini
                            GenerationStage.GENERATING_LOCAL -> R.string.status_generating_local
                            GenerationStage.PARSING_PLAN -> R.string.status_parsing_plan
                        }
                        _uiState.update { it.copy(generationStatusMessage = str(messageRes)) }
                    }
                )
                withContext(Dispatchers.IO) {
                    videoRepository.clearAllClips()
                }
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationStatusMessage = "",
                        isRenderingVideos = false,
                        videoRenderStatusMessage = "",
                        scenePlan = plan,
                        selectedSceneIndex = 0,
                        playbackPositionSec = 0f,
                        seekRequestToken = nextSeekToken(),
                        seekTargetMs = 0L,
                        isPlaying = false,
                        expandedSceneNumber = plan.shots.firstOrNull()?.sceneNumber,
                        activeTab = StudioTab.PLAYBACK
                    )
                }
                if (!plan.isFallback && videoRepository.hasApiKey) {
                    showBanner(
                        BannerTone.INFO,
                        str(R.string.banner_veo_starting, plan.veoModel.modelId)
                    )
                    renderRemainingVideos()
                } else {
                    showBanner(
                        BannerTone.ERROR,
                        str(R.string.banner_veo_plan_local_no_key, plan.shots.size),
                        retryAction = BannerRetryAction.NONE
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Scene plan generation timed out", e)
                _uiState.update { it.copy(isGenerating = false, generationStatusMessage = "") }
                showBanner(
                    BannerTone.ERROR,
                    str(R.string.banner_error_timeout),
                    retryAction = BannerRetryAction.GENERATE_PLAN
                )
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGenerating = false, generationStatusMessage = "") }
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Scene plan generation failed", e)
                _uiState.update { it.copy(isGenerating = false, generationStatusMessage = "") }
                showBanner(
                    BannerTone.ERROR,
                    mapErrorMessage(e) { detail -> str(R.string.banner_error_generic, detail) },
                    retryAction = BannerRetryAction.GENERATE_PLAN
                )
            }
        }
    }

    fun cancelGeneration() {
        val wasRunning = generationJob?.isActive == true
        generationJob?.cancel()
        generationJob = null
        _uiState.update { it.copy(isGenerating = false, generationStatusMessage = "") }
        if (wasRunning) {
            showBanner(BannerTone.INFO, str(R.string.banner_plan_cancelled))
        }
    }

    fun renderRemainingVideos() {
        val plan = _uiState.value.scenePlan ?: return
        if (_uiState.value.isGenerating) return
        if (_uiState.value.isRenderingVideos) return
        if (!videoRepository.hasApiKey) {
            showBanner(BannerTone.ERROR, str(R.string.banner_veo_missing_key))
            return
        }
        val indices = plan.shots.mapIndexedNotNull { idx, shot ->
            if (shot.videoState !is ShotVideoState.Ready) idx else null
        }
        if (indices.isEmpty()) return

        val indexSet = indices.toSet()
        _uiState.update { state ->
            val current = state.scenePlan
            if (current == null || current.id != plan.id) {
                state
            } else {
                val updated = current.shots.mapIndexed { idx, shot ->
                    if (idx in indexSet) shot.copy(videoState = ShotVideoState.Queued) else shot
                }
                state.copy(scenePlan = current.copy(shots = updated))
            }
        }
        launchVideoRenderQueue(planId = plan.id, indices = indices, isSingle = false)
    }

    fun renderSingleSceneVideo(sceneNumber: Int) {
        val plan = _uiState.value.scenePlan ?: return
        if (_uiState.value.isGenerating) return
        if (!videoRepository.hasApiKey) {
            showBanner(BannerTone.ERROR, str(R.string.banner_veo_missing_key))
            return
        }
        val index = plan.shots.indexOfFirst { it.sceneNumber == sceneNumber }
        if (index == -1) return
        if (plan.shots[index].isRegenerating) return

        stopVideoRenderJobInternal(resetInProgressToIdle = true)
        updateShotAt(plan.id, index) { it.copy(videoState = ShotVideoState.Queued) }
        launchVideoRenderQueue(planId = plan.id, indices = listOf(index), isSingle = true)
    }

    fun cancelVideoRendering() {
        val wasRunning = videoRenderJob?.isActive == true || _uiState.value.isRenderingVideos
        stopVideoRenderJobInternal(resetInProgressToIdle = true)
        if (wasRunning) {
            showBanner(BannerTone.INFO, str(R.string.banner_veo_cancelled))
        }
    }

    private fun launchVideoRenderQueue(planId: String, indices: List<Int>, isSingle: Boolean) {
        var launchedJob: Job? = null
        launchedJob = viewModelScope.launch {
            _uiState.update { it.copy(isRenderingVideos = true) }
            try {
                for (pos in indices.indices) {
                    val idx = indices[pos]
                    val state = _uiState.value
                    val currentPlan = state.scenePlan
                    if (currentPlan == null || currentPlan.id != planId) break
                    val shot = currentPlan.shots.getOrNull(idx) ?: continue
                    val totalShots = currentPlan.shots.size

                    val priorClipPath = shot.localVideoPath
                    if (priorClipPath != null) {
                        if (state.selectedSceneIndex == idx && state.isPlaying) {
                            pausePlayback()
                        }
                        withContext(Dispatchers.IO) {
                            videoRepository.deleteClipIfExists(priorClipPath)
                        }
                    }

                    val previousVideoPath = currentPlan.shots.getOrNull(idx - 1)?.localVideoPath
                    val startingImageUri = state.selectedFrameUri

                    try {
                        val result = videoRepository.generateSceneVideo(
                            planId = planId,
                            sceneNumber = shot.sceneNumber,
                            veoModel = currentPlan.veoModel,
                            promptEn = shot.veoPrompt,
                            negativePrompt = shot.negativePrompt,
                            aspectRatio = currentPlan.aspectRatio,
                            durationSeconds = shot.veoDurationSeconds,
                            startingImageUri = startingImageUri,
                            previousVideoPath = previousVideoPath,
                            onProgress = { progress ->
                                val (shotState, statusText) = when (progress) {
                                    VeoRenderProgress.Submitting -> {
                                        ShotVideoState.Submitting to str(
                                            R.string.status_veo_submitting,
                                            shot.sceneNumber,
                                            currentPlan.veoModel.modelId
                                        )
                                    }
                                    is VeoRenderProgress.Polling -> {
                                        ShotVideoState.Polling(progress.elapsedSec, progress.attempt) to str(
                                            R.string.status_veo_polling,
                                            shot.sceneNumber,
                                            totalShots,
                                            progress.elapsedSec
                                        )
                                    }
                                    VeoRenderProgress.Downloading -> {
                                        ShotVideoState.Downloading to str(
                                            R.string.status_veo_downloading,
                                            shot.sceneNumber
                                        )
                                    }
                                }
                                updateShotAt(planId, idx) { it.copy(videoState = shotState) }
                                _uiState.update { latest ->
                                    if (latest.scenePlan?.id == planId && latest.isRenderingVideos) {
                                        latest.copy(videoRenderStatusMessage = statusText)
                                    } else {
                                        latest
                                    }
                                }
                            }
                        )

                        val readyState = ShotVideoState.Ready(
                            filePath = result.filePath,
                            fileSizeBytes = result.fileSizeBytes
                        )
                        updateShotAt(planId, idx) { it.copy(videoState = readyState) }

                        val updatedPlan = _uiState.value.scenePlan
                        if (updatedPlan != null && updatedPlan.id == planId) {
                            if (idx == _uiState.value.selectedSceneIndex) {
                                _uiState.update { latest ->
                                    latest.copy(
                                        playbackPositionSec = shot.startSec.toFloat(),
                                        seekRequestToken = nextSeekToken(),
                                        seekTargetMs = 0L
                                    )
                                }
                            } else if (isSingle) {
                                selectScene(idx, autoPlay = false)
                            }

                            val allReady = updatedPlan.renderedVideoCount == updatedPlan.shots.size
                            if (allReady) {
                                showBanner(
                                    BannerTone.SUCCESS,
                                    str(R.string.banner_veo_all_ready, updatedPlan.shots.size)
                                )
                            } else if (isSingle || updatedPlan.renderedVideoCount == 1) {
                                showBanner(
                                    BannerTone.SUCCESS,
                                    str(R.string.banner_veo_scene_ready, shot.sceneNumber)
                                )
                            }
                        }
                    } catch (e: MissingApiKeyException) {
                        Log.e(VM_TAG, "Missing API key during Veo video render", e)
                        val msg = str(R.string.banner_veo_missing_key)
                        markShotFailedAndClearRemainingQueue(planId, idx, msg)
                        showBanner(BannerTone.ERROR, msg, retryAction = BannerRetryAction.NONE)
                        break
                    } catch (e: CancellationException) {
                        resetInProgressShotsToIdle()
                        throw e
                    } catch (e: Exception) {
                        Log.e(VM_TAG, "Veo video render failed for scene ${shot.sceneNumber}", e)
                        val msg = mapVeoErrorMessage(e, shot.sceneNumber)
                        markShotFailedAndClearRemainingQueue(planId, idx, msg)
                        showBanner(
                            BannerTone.ERROR,
                            msg,
                            retryAction = BannerRetryAction.RENDER_VIDEOS
                        )
                        break
                    }
                }
            } finally {
                if (videoRenderJob === launchedJob) {
                    videoRenderJob = null
                    _uiState.update {
                        it.copy(isRenderingVideos = false, videoRenderStatusMessage = "")
                    }
                }
            }
        }
        videoRenderJob = launchedJob
    }

    private fun stopVideoRenderJobInternal(resetInProgressToIdle: Boolean) {
        val job = videoRenderJob
        videoRenderJob = null
        job?.cancel()
        if (resetInProgressToIdle) {
            resetInProgressShotsToIdle()
        }
        _uiState.update {
            it.copy(isRenderingVideos = false, videoRenderStatusMessage = "")
        }
    }

    private fun resetInProgressShotsToIdle() {
        _uiState.update { state ->
            val current = state.scenePlan ?: return@update state
            val hasActive = current.shots.any { it.videoState.isInProgress }
            if (!hasActive) return@update state
            val updated = current.shots.map { shot ->
                if (shot.videoState.isInProgress) shot.copy(videoState = ShotVideoState.Idle) else shot
            }
            state.copy(scenePlan = current.copy(shots = updated))
        }
    }

    private fun markShotFailedAndClearRemainingQueue(planId: String, failedIdx: Int, message: String) {
        _uiState.update { state ->
            val current = state.scenePlan
            if (current == null || current.id != planId) {
                state
            } else {
                val updated = current.shots.mapIndexed { idx, shot ->
                    when {
                        idx == failedIdx -> shot.copy(videoState = ShotVideoState.Failed(message))
                        shot.videoState.isInProgress -> shot.copy(videoState = ShotVideoState.Idle)
                        else -> shot
                    }
                }
                state.copy(scenePlan = current.copy(shots = updated))
            }
        }
    }

    fun regenerateScene(sceneNumber: Int) {
        val plan = _uiState.value.scenePlan ?: return
        val index = plan.shots.indexOfFirst { it.sceneNumber == sceneNumber }
        if (index == -1) return
        val existingShot = plan.shots[index]
        if (existingShot.isRegenerating || existingShot.videoState.isInProgress || _uiState.value.isGenerating) {
            return
        }

        viewModelScope.launch {
            updateShotAt(plan.id, index) { it.copy(isRegenerating = true) }
            try {
                val outcome = repository.regenerateSingleScene(plan, index)
                val oldClip = _uiState.value.scenePlan
                    ?.takeIf { it.id == plan.id }
                    ?.shots
                    ?.getOrNull(index)
                    ?.localVideoPath
                if (oldClip != null) {
                    if (_uiState.value.selectedSceneIndex == index && _uiState.value.isPlaying) {
                        pausePlayback()
                    }
                    withContext(Dispatchers.IO) {
                        videoRepository.deleteClipIfExists(oldClip)
                    }
                }
                updateShotAt(plan.id, index) {
                    outcome.value.copy(isRegenerating = false, videoState = ShotVideoState.Idle)
                }
                _uiState.update { it.copy(expandedSceneNumber = sceneNumber) }
                if (outcome.isFallback) {
                    showBanner(BannerTone.INFO, str(R.string.banner_scene_regenerated_local, sceneNumber))
                } else {
                    showBanner(BannerTone.SUCCESS, str(R.string.banner_scene_regenerated, sceneNumber))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Regenerating scene $sceneNumber timed out", e)
                updateShotAt(plan.id, index) { it.copy(isRegenerating = false) }
                showBanner(BannerTone.ERROR, str(R.string.banner_error_timeout))
            } catch (e: CancellationException) {
                updateShotAt(plan.id, index) { it.copy(isRegenerating = false) }
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Regenerating scene $sceneNumber failed", e)
                updateShotAt(plan.id, index) { it.copy(isRegenerating = false) }
                showBanner(
                    BannerTone.ERROR,
                    mapErrorMessage(e) { detail ->
                        str(R.string.banner_error_scene_regen, sceneNumber, detail)
                    }
                )
            }
        }
    }

    fun toggleSceneExpanded(sceneNumber: Int) {
        _uiState.update { state ->
            val next = if (state.expandedSceneNumber == sceneNumber) null else sceneNumber
            state.copy(expandedSceneNumber = next)
        }
    }

    fun togglePlayPause() {
        val plan = _uiState.value.scenePlan ?: return
        if (plan.shots.isEmpty()) return
        if (_uiState.value.isPlaying) {
            pausePlayback()
        } else {
            startPlayback()
        }
    }

    fun replayFromStart() {
        val plan = _uiState.value.scenePlan ?: return
        if (plan.shots.isEmpty()) return
        _uiState.update {
            it.copy(
                playbackPositionSec = 0f,
                selectedSceneIndex = 0,
                seekRequestToken = nextSeekToken(),
                seekTargetMs = 0L
            )
        }
        startPlayback()
    }

    fun selectScene(index: Int, autoPlay: Boolean = false) {
        val plan = _uiState.value.scenePlan ?: return
        val shot = plan.shots.getOrNull(index) ?: return
        _uiState.update {
            it.copy(
                selectedSceneIndex = index,
                playbackPositionSec = shot.startSec.toFloat(),
                seekRequestToken = nextSeekToken(),
                seekTargetMs = 0L,
                expandedSceneNumber = shot.sceneNumber
            )
        }
        if (autoPlay) {
            startPlayback()
        }
    }

    fun previousScene() {
        val plan = _uiState.value.scenePlan ?: return
        if (plan.shots.isEmpty()) return
        val current = _uiState.value.selectedSceneIndex
        val target = (current - 1).coerceAtLeast(0)
        selectScene(target, autoPlay = _uiState.value.isPlaying)
    }

    fun nextScene() {
        val plan = _uiState.value.scenePlan ?: return
        if (plan.shots.isEmpty()) return
        val current = _uiState.value.selectedSceneIndex
        val target = (current + 1).coerceAtMost(plan.shots.lastIndex)
        selectScene(target, autoPlay = _uiState.value.isPlaying)
    }

    fun seekTo(positionSec: Float) {
        val plan = _uiState.value.scenePlan ?: return
        val total = plan.totalDurationSec.toFloat()
        val clamped = positionSec.coerceIn(0f, total)
        val shotIndex = findShotIndex(plan, clamped)
        val shot = plan.shots.getOrNull(shotIndex)
        val offsetMs = if (shot != null) {
            ((clamped - shot.startSec) * 1000f).toLong().coerceAtLeast(0L)
        } else {
            0L
        }
        _uiState.update {
            it.copy(
                playbackPositionSec = clamped,
                selectedSceneIndex = shotIndex,
                seekRequestToken = nextSeekToken(),
                seekTargetMs = offsetMs
            )
        }
    }

    fun toggleMute() {
        _uiState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun onVideoPositionTick(positionSec: Float) {
        _uiState.update { state ->
            if (!state.isPlaying) return@update state
            val shot = state.scenePlan?.shots?.getOrNull(state.selectedSceneIndex) ?: return@update state
            if (shot.localVideoPath == null) return@update state
            val clamped = positionSec.coerceIn(shot.startSec.toFloat(), shot.endSec.toFloat())
            state.copy(playbackPositionSec = clamped)
        }
    }

    fun onClipEnded() {
        var shouldPause = false
        _uiState.update { state ->
            if (!state.isPlaying) return@update state
            val plan = state.scenePlan ?: return@update state
            if (plan.shots.isEmpty()) return@update state
            if (state.selectedSceneIndex < plan.shots.lastIndex) {
                val nextIdx = state.selectedSceneIndex + 1
                val nextShot = plan.shots[nextIdx]
                state.copy(
                    selectedSceneIndex = nextIdx,
                    playbackPositionSec = nextShot.startSec.toFloat(),
                    seekRequestToken = nextSeekToken(),
                    seekTargetMs = 0L
                )
            } else if (state.isLooping) {
                state.copy(
                    selectedSceneIndex = 0,
                    playbackPositionSec = 0f,
                    seekRequestToken = nextSeekToken(),
                    seekTargetMs = 0L,
                    isPlaying = true
                )
            } else {
                shouldPause = true
                state.copy(
                    playbackPositionSec = plan.totalDurationSec.toFloat(),
                    selectedSceneIndex = plan.shots.lastIndex,
                    isPlaying = false
                )
            }
        }
        if (shouldPause) {
            playbackJob?.cancel()
            playbackJob = null
        }
    }

    fun onVideoPlaybackError(detail: String?) {
        pausePlayback()
        val info = detail?.takeIf { it.isNotBlank() } ?: "Playback error"
        showBanner(BannerTone.ERROR, str(R.string.banner_video_playback_error, info))
    }

    fun toggleLoop() {
        _uiState.update { it.copy(isLooping = !it.isLooping) }
    }

    fun cyclePlaybackSpeed() {
        _uiState.update { state ->
            val currentIdx = SPEED_STEPS.indexOf(state.playbackSpeed).takeIf { it >= 0 } ?: 1
            val nextSpeed = SPEED_STEPS[(currentIdx + 1) % SPEED_STEPS.size]
            state.copy(playbackSpeed = nextSpeed)
        }
    }

    fun toggleSafeGuides() {
        _uiState.update { it.copy(showSafeGuides = !it.showSafeGuides) }
    }

    fun notifyCopied(feedbackKey: String, message: String) {
        _uiState.update { it.copy(copiedFeedbackKey = feedbackKey) }
        showBanner(BannerTone.SUCCESS, message)
        copiedResetJob?.cancel()
        copiedResetJob = viewModelScope.launch {
            delay(1800L)
            _uiState.update { state ->
                if (state.copiedFeedbackKey == feedbackKey) {
                    state.copy(copiedFeedbackKey = null)
                } else {
                    state
                }
            }
        }
    }

    fun resetStudio() {
        generationJob?.cancel()
        stopVideoRenderJobInternal(resetInProgressToIdle = false)
        enhanceJob?.cancel()
        pausePlayback()
        viewModelScope.launch(Dispatchers.IO) {
            videoRepository.clearAllClips()
        }
        _uiState.value = StudioUiState(
            hasApiKey = repository.hasApiKey && videoRepository.hasApiKey,
            banner = StatusBanner(
                id = bannerIdCounter.getAndIncrement(),
                tone = BannerTone.INFO,
                message = str(R.string.banner_studio_reset)
            )
        )
    }

    private fun startPlayback() {
        val plan = _uiState.value.scenePlan ?: return
        val total = plan.totalDurationSec.toFloat()
        if (_uiState.value.playbackPositionSec >= total - 0.05f) {
            _uiState.update {
                it.copy(
                    playbackPositionSec = 0f,
                    selectedSceneIndex = 0,
                    seekRequestToken = nextSeekToken(),
                    seekTargetMs = 0L
                )
            }
        }
        playbackJob?.cancel()
        _uiState.update { it.copy(isPlaying = true) }
        playbackJob = viewModelScope.launch {
            var lastTimeMs = System.nanoTime() / 1_000_000L
            while (isActive) {
                delay(PLAYBACK_TICK_MS)
                val nowMs = System.nanoTime() / 1_000_000L
                val deltaSec = ((nowMs - lastTimeMs).coerceIn(1L, 120L) / 1000f)
                lastTimeMs = nowMs

                var shouldStop = false
                _uiState.update { state ->
                    val activePlan = state.scenePlan
                    if (!state.isPlaying || activePlan == null || activePlan.shots.isEmpty()) {
                        shouldStop = true
                        return@update state.copy(isPlaying = false)
                    }
                    // When the active shot has a rendered local MP4, ExoPlayer drives the playback clock.
                    if (activePlan.shots.getOrNull(state.selectedSceneIndex)?.localVideoPath != null) {
                        return@update state
                    }
                    val maxSec = activePlan.totalDurationSec.toFloat()
                    val advanced = state.playbackPositionSec + deltaSec * state.playbackSpeed
                    if (advanced >= maxSec) {
                        if (state.isLooping) {
                            state.copy(
                                playbackPositionSec = 0f,
                                selectedSceneIndex = 0,
                                seekRequestToken = nextSeekToken(),
                                seekTargetMs = 0L
                            )
                        } else {
                            shouldStop = true
                            state.copy(
                                playbackPositionSec = maxSec,
                                selectedSceneIndex = activePlan.shots.lastIndex,
                                isPlaying = false
                            )
                        }
                    } else {
                        val idx = findShotIndex(activePlan, advanced)
                        if (idx != state.selectedSceneIndex) {
                            val nextShot = activePlan.shots[idx]
                            state.copy(
                                playbackPositionSec = advanced,
                                selectedSceneIndex = idx,
                                seekRequestToken = nextSeekToken(),
                                seekTargetMs = ((advanced - nextShot.startSec) * 1000f)
                                    .toLong()
                                    .coerceAtLeast(0L)
                            )
                        } else {
                            state.copy(playbackPositionSec = advanced, selectedSceneIndex = idx)
                        }
                    }
                }
                if (shouldStop) break
            }
        }
    }

    private fun pausePlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { if (it.isPlaying) it.copy(isPlaying = false) else it }
    }

    private fun nextSeekToken(): Long = seekTokenCounter.getAndIncrement()

    private fun findShotIndex(plan: ScenePlan, positionSec: Float): Int {
        val index = plan.shots.indexOfFirst { positionSec >= it.startSec && positionSec < it.endSec }
        return if (index >= 0) index else plan.shots.lastIndex.coerceAtLeast(0)
    }

    private fun updateShotAt(planId: String, index: Int, transform: (SceneShot) -> SceneShot) {
        _uiState.update { state ->
            val currentPlan = state.scenePlan
            if (currentPlan == null || currentPlan.id != planId || index !in currentPlan.shots.indices) {
                state
            } else {
                val updatedShots = currentPlan.shots.toMutableList()
                updatedShots[index] = transform(updatedShots[index])
                state.copy(scenePlan = currentPlan.copy(shots = updatedShots))
            }
        }
    }

    private fun showBanner(
        tone: BannerTone,
        message: String,
        retryAction: BannerRetryAction = BannerRetryAction.NONE
    ) {
        _uiState.update {
            it.copy(
                banner = StatusBanner(
                    id = bannerIdCounter.getAndIncrement(),
                    tone = tone,
                    message = message,
                    retryAction = retryAction
                )
            )
        }
    }

    private fun mapVeoErrorMessage(e: Exception, sceneNumber: Int): String {
        if (e is VeoApiException) {
            if (e.statusCode == 401 || e.statusCode == 403) {
                return str(R.string.banner_error_api_key, e.statusCode)
            }
            if (e.isSafetyFiltered) {
                return str(R.string.banner_veo_safety_filtered, sceneNumber, e.message)
            }
            if (e.isTimedOut) {
                return str(R.string.banner_veo_timeout, sceneNumber)
            }
            return str(R.string.banner_veo_failed, sceneNumber, e.message)
        }
        if (e is SocketTimeoutException || e is TimeoutCancellationException) {
            return str(R.string.banner_veo_timeout, sceneNumber)
        }
        if (e is IOException) {
            return str(R.string.banner_error_network)
        }
        val raw = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
        return str(R.string.banner_veo_failed, sceneNumber, raw)
    }

    private fun mapErrorMessage(e: Exception, fallbackFormatter: (String) -> String): String {
        if (e is EmptyAiResponseException) {
            return str(R.string.banner_error_empty)
        }
        if (e is SocketTimeoutException) {
            return str(R.string.banner_error_timeout)
        }
        if (e is GeminiHttpException && (e.statusCode == 401 || e.statusCode == 403)) {
            return str(R.string.banner_error_api_key, e.statusCode)
        }
        if (e is IOException) {
            return str(R.string.banner_error_network)
        }
        val raw = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
        return fallbackFormatter(raw)
    }

    private fun str(@StringRes resId: Int, vararg args: Any): String {
        return appContext.getString(resId, *args)
    }

    override fun onCleared() {
        super.onCleared()
        generationJob?.cancel()
        videoRenderJob?.cancel()
        enhanceJob?.cancel()
        playbackJob?.cancel()
        copiedResetJob?.cancel()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(StudioViewModel::class.java)) {
                val appContext = context.applicationContext
                return StudioViewModel(
                    repository = GeminiRestScenePlanRepository(appContext),
                    videoRepository = GeminiVeoVideoRepository(appContext),
                    context = appContext
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
