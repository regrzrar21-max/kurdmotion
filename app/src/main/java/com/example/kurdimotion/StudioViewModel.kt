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
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val VM_TAG = "StudioViewModel"
private val SPEED_STEPS = listOf(0.5f, 1f, 1.5f, 2f)
private const val PLAYBACK_TICK_MS = 33L

class StudioViewModel(
    private val repository: ScenePlanRepository,
    context: Context
) : ViewModel() {

    private val appContext = context.applicationContext
    private val bannerIdCounter = AtomicLong(1L)

    private val _uiState = MutableStateFlow(StudioUiState(hasApiKey = repository.hasApiKey))
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null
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
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationStatusMessage = "",
                        scenePlan = plan,
                        selectedSceneIndex = 0,
                        playbackPositionSec = 0f,
                        isPlaying = false,
                        expandedSceneNumber = plan.shots.firstOrNull()?.sceneNumber,
                        activeTab = StudioTab.PLAYBACK
                    )
                }
                if (plan.isFallback) {
                    showBanner(
                        BannerTone.WARNING,
                        str(R.string.banner_plan_generated_local, plan.shots.size, plan.totalDurationSec)
                    )
                } else {
                    showBanner(
                        BannerTone.SUCCESS,
                        str(R.string.banner_plan_generated, plan.shots.size, plan.totalDurationSec)
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Scene plan generation timed out", e)
                _uiState.update { it.copy(isGenerating = false, generationStatusMessage = "") }
                showBanner(BannerTone.ERROR, str(R.string.banner_error_timeout), showRetry = true)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGenerating = false, generationStatusMessage = "") }
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Scene plan generation failed", e)
                _uiState.update { it.copy(isGenerating = false, generationStatusMessage = "") }
                showBanner(
                    BannerTone.ERROR,
                    mapErrorMessage(e) { detail -> str(R.string.banner_error_generic, detail) },
                    showRetry = true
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

    fun regenerateScene(sceneNumber: Int) {
        val plan = _uiState.value.scenePlan ?: return
        val index = plan.shots.indexOfFirst { it.sceneNumber == sceneNumber }
        if (index == -1) return
        if (plan.shots[index].isRegenerating || _uiState.value.isGenerating) return

        viewModelScope.launch {
            updateShotAt(plan.id, index) { it.copy(isRegenerating = true) }
            try {
                val outcome = repository.regenerateSingleScene(plan, index)
                updateShotAt(plan.id, index) { outcome.value.copy(isRegenerating = false) }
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
            it.copy(playbackPositionSec = 0f, selectedSceneIndex = 0)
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
        _uiState.update {
            it.copy(playbackPositionSec = clamped, selectedSceneIndex = shotIndex)
        }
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
        enhanceJob?.cancel()
        pausePlayback()
        _uiState.value = StudioUiState(
            hasApiKey = repository.hasApiKey,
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
            _uiState.update { it.copy(playbackPositionSec = 0f, selectedSceneIndex = 0) }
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
                    val maxSec = activePlan.totalDurationSec.toFloat()
                    val advanced = state.playbackPositionSec + deltaSec * state.playbackSpeed
                    if (advanced >= maxSec) {
                        if (state.isLooping) {
                            state.copy(playbackPositionSec = 0f, selectedSceneIndex = 0)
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
                        state.copy(playbackPositionSec = advanced, selectedSceneIndex = idx)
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

    private fun showBanner(tone: BannerTone, message: String, showRetry: Boolean = false) {
        _uiState.update {
            it.copy(
                banner = StatusBanner(
                    id = bannerIdCounter.getAndIncrement(),
                    tone = tone,
                    message = message,
                    showRetry = showRetry
                )
            )
        }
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
                    context = appContext
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
