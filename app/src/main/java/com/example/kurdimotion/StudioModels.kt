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
    @StringRes val labelKuRes: Int
) {
    RATIO_16_9(label = "16:9", ratio = 16f / 9f, labelKuRes = R.string.ratio_16_9_ku),
    RATIO_9_16(label = "9:16", ratio = 9f / 16f, labelKuRes = R.string.ratio_9_16_ku),
    RATIO_4_5(label = "4:5", ratio = 4f / 5f, labelKuRes = R.string.ratio_4_5_ku),
    RATIO_1_1(label = "1:1", ratio = 1f, labelKuRes = R.string.ratio_1_1_ku),
    RATIO_4_3(label = "4:3", ratio = 4f / 3f, labelKuRes = R.string.ratio_4_3_ku)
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

data class StatusBanner(
    val id: Long,
    val tone: BannerTone,
    val message: String,
    val showRetry: Boolean = false
)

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
    val isRegenerating: Boolean = false
) {
    val durationSec: Int
        get() = (endSec - startSec).coerceAtLeast(1)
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
    val scenePlan: ScenePlan? = null,
    val banner: StatusBanner? = null,
    val selectedSceneIndex: Int = 0,
    val isPlaying: Boolean = false,
    val playbackPositionSec: Float = 0f,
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
