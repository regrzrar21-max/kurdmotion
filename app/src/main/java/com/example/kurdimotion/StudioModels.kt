package com.example.kurdimotion

import android.net.Uri
import androidx.annotation.StringRes
import com.example.R

enum class StudioTab {
    STUDIO,
    PLAYBACK
}

enum class AnimationStyle(
    val id: String,
    @StringRes val labelKuRes: Int,
    @StringRes val labelEnRes: Int,
    @StringRes val descriptionKuRes: Int,
    val englishDirective: String
) {
    HAND_DRAWN_ANIME(
        id = "hand_drawn_2d_anime",
        labelKuRes = R.string.style_anime_ku,
        labelEnRes = R.string.style_anime_en,
        descriptionKuRes = R.string.style_anime_desc,
        englishDirective = "Hand-Drawn 2D Anime style, expressive clean ink linework, warm painted gouache backgrounds, fluid sakuga-inspired 2D character motion, soft atmospheric bloom, NO 3D CGI"
    ),
    CLASSIC_CEL(
        id = "classic_cel_cartoon",
        labelKuRes = R.string.style_cel_ku,
        labelEnRes = R.string.style_cel_en,
        descriptionKuRes = R.string.style_cel_desc,
        englishDirective = "Classic Cel Cartoon 2D animation, crisp dark ink outlines, vibrant flat cel shading, playful squash-and-stretch timing on twos, subtle vintage acetate cel grain, NO 3D CGI"
    ),
    STORYBOOK_2D(
        id = "storybook_2d",
        labelKuRes = R.string.style_storybook_ku,
        labelEnRes = R.string.style_storybook_en,
        descriptionKuRes = R.string.style_storybook_desc,
        englishDirective = "Storybook 2D illustrated animation, rich watercolor and colored-pencil paper texture, gentle multi-plane cutout parallax depth, whimsical warm lighting, NO 3D CGI"
    ),
    STUDIO_CINEMATIC(
        id = "studio_cinematic_2d",
        labelKuRes = R.string.style_cinematic_ku,
        labelEnRes = R.string.style_cinematic_en,
        descriptionKuRes = R.string.style_cinematic_desc,
        englishDirective = "Studio Cinematic 2D feature-film animation, dramatic rim lighting, deep layered parallax camera moves, sweeping painterly backgrounds, refined theatrical cel shading, NO 3D CGI"
    )
}

enum class DurationPreset(
    val seconds: Int,
    val targetShotCount: Int
) {
    SEC_30(seconds = 30, targetShotCount = 5),
    SEC_45(seconds = 45, targetShotCount = 7),
    SEC_60(seconds = 60, targetShotCount = 10)
}

enum class AspectRatioPreset(
    val label: String,
    val ratio: Float,
    val veoApiRatio: String,
    @StringRes val labelKuRes: Int
) {
    RATIO_16_9(label = "16:9", ratio = 16f / 9f, veoApiRatio = "16:9", labelKuRes = R.string.ratio_16_9_ku),
    RATIO_9_16(label = "9:16", ratio = 9f / 16f, veoApiRatio = "9:16", labelKuRes = R.string.ratio_9_16_ku),
    RATIO_4_5(label = "4:5", ratio = 4f / 5f, veoApiRatio = "9:16", labelKuRes = R.string.ratio_4_5_ku),
    RATIO_1_1(label = "1:1", ratio = 1f, veoApiRatio = "16:9", labelKuRes = R.string.ratio_1_1_ku),
    RATIO_4_3(label = "4:3", ratio = 4f / 3f, veoApiRatio = "16:9", labelKuRes = R.string.ratio_4_3_ku);

    val requiresRatioMapping: Boolean
        get() = label != veoApiRatio
}

enum class VeoModel(
    val modelId: String,
    @StringRes val titleKuRes: Int,
    @StringRes val badgeKuRes: Int,
    @StringRes val descriptionKuRes: Int,
    val promptGuidance: String
) {
    VEO_3_1_FAST(
        modelId = "veo-3.1-fast-generate-001",
        titleKuRes = R.string.model_veo_fast_title,
        badgeKuRes = R.string.model_veo_fast_badge,
        descriptionKuRes = R.string.model_veo_fast_desc,
        promptGuidance = "Write crisp, punchy, uncluttered Veo 3.1 Fast prompts focused on one clear primary subject motion, one clean camera move, and immediate style cues so fast generation stays temporally stable."
    ),
    VEO_3_1_STANDARD(
        modelId = "veo-3.1-generate-001",
        titleKuRes = R.string.model_veo_std_title,
        badgeKuRes = R.string.model_veo_std_badge,
        descriptionKuRes = R.string.model_veo_std_desc,
        promptGuidance = "Write rich, theatrical Veo 3.1 Standard prompts with nuanced secondary motion (fabric, hair, drifting particles, shadows), layered foreground-midground-background parallax, precise lighting direction, and expressive 2D animation timing."
    )
}

enum class MotionDirection {
    ZOOM_IN,
    ZOOM_OUT,
    PAN_LEFT,
    PAN_RIGHT,
    TILT_UP,
    TILT_DOWN,
    STATIC;

    companion object {
        fun fromRaw(raw: String?): MotionDirection {
            val normalized = raw.orEmpty().trim().uppercase().replace('-', '_').replace(' ', '_')
            return entries.firstOrNull { it.name == normalized } ?: ZOOM_IN
        }
    }
}

enum class BannerTone {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

enum class BannerRetryAction {
    NONE,
    GENERATE_PLAN,
    RENDER_VIDEOS
}

data class StatusBanner(
    val id: Long,
    val tone: BannerTone,
    val message: String,
    val retryAction: BannerRetryAction = BannerRetryAction.NONE
) {
    val showRetry: Boolean
        get() = retryAction != BannerRetryAction.NONE
}

sealed interface ShotVideoState {
    data object Idle : ShotVideoState
    data object Queued : ShotVideoState
    data object Submitting : ShotVideoState
    data class Polling(val elapsedSec: Int, val attempt: Int) : ShotVideoState
    data object Downloading : ShotVideoState
    data class Ready(val filePath: String, val fileSizeBytes: Long) : ShotVideoState
    data class Failed(val message: String) : ShotVideoState

    val isInProgress: Boolean
        get() = this is Queued || this is Submitting || this is Polling || this is Downloading

    val isActiveRequest: Boolean
        get() = this is Submitting || this is Polling || this is Downloading
}

data class SceneShot(
    val sceneNumber: Int,
    val startSec: Int,
    val endSec: Int,
    val titleKu: String,
    val actionKu: String,
    val cameraMove: String,
    val cameraMoveKu: String,
    val transition: String,
    val moodKu: String,
    val soundCueKu: String,
    val veoPrompt: String,
    val negativePrompt: String,
    val motionDirection: MotionDirection,
    val isRegenerating: Boolean = false,
    val videoState: ShotVideoState = ShotVideoState.Idle
) {
    val durationSec: Int
        get() = (endSec - startSec).coerceAtLeast(1)

    /**
     * Veo 3.1 natively supports 4, 6, or 8 second clip durations.
     */
    val veoDurationSeconds: Int
        get() = when {
            durationSec <= 5 -> 4
            durationSec <= 7 -> 6
            else -> 8
        }

    val localVideoPath: String?
        get() = (videoState as? ShotVideoState.Ready)?.filePath
}

data class ScenePlan(
    val id: String,
    val titleKu: String,
    val summaryKu: String,
    val continuityNoteKu: String,
    val paletteHex: List<String>,
    val style: AnimationStyle,
    val duration: DurationPreset,
    val aspectRatio: AspectRatioPreset,
    val veoModel: VeoModel,
    val sourcePromptKu: String,
    val hasStartingFrame: Boolean,
    val usedAiModel: String,
    val isFallback: Boolean = false,
    val shots: List<SceneShot>,
    val createdAtMillis: Long
) {
    val totalDurationSec: Int
        get() = shots.lastOrNull()?.endSec?.coerceAtLeast(1) ?: duration.seconds

    val renderedVideoCount: Int
        get() = shots.count { it.videoState is ShotVideoState.Ready }
}

data class StudioUiState(
    val activeTab: StudioTab = StudioTab.STUDIO,
    val hasApiKey: Boolean = false,
    val selectedFrameUri: Uri? = null,
    val selectedFrameResolution: String? = null,
    val motionPromptKu: String = "",
    val selectedStyle: AnimationStyle = AnimationStyle.HAND_DRAWN_ANIME,
    val selectedDuration: DurationPreset = DurationPreset.SEC_30,
    val selectedAspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_16_9,
    val selectedVeoModel: VeoModel = VeoModel.VEO_3_1_FAST,
    val isGenerating: Boolean = false,
    val generationStatusMessage: String = "",
    val isEnhancingPrompt: Boolean = false,
    val isRenderingVideos: Boolean = false,
    val videoRenderStatusMessage: String = "",
    val scenePlan: ScenePlan? = null,
    val banner: StatusBanner? = null,
    val selectedSceneIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val playbackPositionSec: Float = 0f,
    val seekRequestToken: Long = 0L,
    val seekTargetMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val isLooping: Boolean = true,
    val showSafeGuides: Boolean = true,
    val expandedSceneNumber: Int? = 1,
    val copiedFeedbackKey: String? = null
) {
    val activeShot: SceneShot?
        get() = scenePlan?.shots?.getOrNull(selectedSceneIndex)

    val isBusy: Boolean
        get() = isGenerating || isEnhancingPrompt
}

fun formatTimecode(seconds: Float): String {
    val clamped = seconds.coerceAtLeast(0f).toInt()
    val mins = clamped / 60
    val secs = clamped % 60
    return "%02d:%02d".format(java.util.Locale.US, mins, secs)
}

fun formatSpeedLabel(speed: Float): String {
    return if (speed % 1f == 0f) {
        speed.toInt().toString()
    } else {
        speed.toString()
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.0f KB".format(java.util.Locale.US, kb)
    val mb = kb / 1024.0
    return "%.1f MB".format(java.util.Locale.US, mb)
}
