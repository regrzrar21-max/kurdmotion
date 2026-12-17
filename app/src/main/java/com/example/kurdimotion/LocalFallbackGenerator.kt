package com.example.kurdimotion

import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private const val LOCAL_FALLBACK_MODEL_LABEL = "Local Fallback"
private const val DEFAULT_NEGATIVE_PROMPT =
    "3D CGI, photorealistic render, plastic shading, blurry faces, frame jitter, flicker, watermark, text overlay, extra limbs"

private data class BeatTemplate(
    val titleKu: String,
    val actionTemplateKu: String,
    val cameraMove: String,
    val cameraMoveKu: String,
    val transition: String,
    val moodKu: String,
    val soundCueKu: String,
    val motionDirection: MotionDirection,
    val framingEn: String,
    val fastActionEn: String,
    val standardActionEn: String
)

private val BEAT_TEMPLATES = listOf(
    BeatTemplate(
        titleKu = "کردنەوەی دیمەن و جێگیرکردن",
        actionTemplateKu = "دیمەنەکە بە هێمنی لەسەر «%s» دەکرێتەوە؛ کەسایەتی و پاشبنەماکە بە وردی دەردەکەون و یەکەم هەناسەی جووڵە دەست پێدەکات.",
        cameraMove = "Slow push-in",
        cameraMoveKu = "نزیکبوونەوەی هێواش",
        transition = "Cross dissolve",
        moodKu = "ڕووناکی کردنەوەی گەرم",
        soundCueKu = "بای هێمن و کەشی سەرەتا",
        motionDirection = MotionDirection.ZOOM_IN,
        framingEn = "wide establishing shot",
        fastActionEn = "gentle opening breath of motion with subtle wind moving fabric and distant clouds",
        standardActionEn = "gradual layered parallax entry, delicate drifting dust motes and soft breeze swaying hair, cloth, and distant painted foliage"
    ),
    BeatTemplate(
        titleKu = "بەئاگاهاتنی وردەکارییەکان",
        actionTemplateKu = "کامێرا بە لایەکدا دەخشێت بۆ نیشاندانی جووڵەی بچووکی دەوروبەر، ڕووناکی، و کاریگەری هەوا لەسەر دیمەنەکە.",
        cameraMove = "Parallax pan right",
        cameraMoveKu = "گەڕانی پارالاکس بۆ ڕاست",
        transition = "Cut on action",
        moodKu = "سێبەری قووڵ و نەرم",
        soundCueKu = "دەنگی وردی ژینگە",
        motionDirection = MotionDirection.PAN_RIGHT,
        framingEn = "medium-wide tracking frame",
        fastActionEn = "smooth horizontal pan revealing environmental props and crisp shifting light",
        standardActionEn = "multi-plane 2D parallax pan with crisp foreground silhouettes gliding past sunlit midground details and animated drifting embers or mist"
    ),
    BeatTemplate(
        titleKu = "فۆکەس لەسەر کەسایەتی",
        actionTemplateKu = "دیمەنەکە نزیک دەبێتەوە لە دەربڕینی ڕوخسار و هەڵوێستی کەسایەتی سەرەکی کاتێک ئامادەکاری بۆ جووڵەی داهاتوو دەکات.",
        cameraMove = "Gentle push to close-up",
        cameraMoveKu = "نزیکبوونەوە بۆ ڕوخسار",
        transition = "Match cut",
        moodKu = "ڕووناکی لێواری زێڕین",
        soundCueKu = "هەناسەی قووڵ و بێدەنگی کورت",
        motionDirection = MotionDirection.ZOOM_IN,
        framingEn = "expressive medium close-up",
        fastActionEn = "clear eye blink, subtle head turn, and focused expression animated cleanly on twos",
        standardActionEn = "expressive hand-drawn eye blink, slight posture shift, shimmering warm rim light tracing ink outlines, and gentle secondary hair sway"
    ),
    BeatTemplate(
        titleKu = "جووڵەی سەرەکی",
        actionTemplateKu = "چالاکی سەرەکی لە ناو «%s» بە ڕێتمێکی ڕوون و وزەیەکی سینەمایی ٢دی بەرەو پێش دەڕوات.",
        cameraMove = "Dynamic tracking pan left",
        cameraMoveKu = "شوێنکەوتنی خێرا بۆ چەپ",
        transition = "Cut on action",
        moodKu = "کۆنتراستی ڕوون و زیندوو",
        soundCueKu = "شەپۆلی جووڵە و ڕێتمی خێراتر",
        motionDirection = MotionDirection.PAN_LEFT,
        framingEn = "dynamic three-quarter action shot",
        fastActionEn = "decisive forward movement with clean smear frames and readable silhouette",
        standardActionEn = "fluid sakuga-inspired 2D character motion animated on ones and twos, flowing cape or clothing arcs, subtle painted speed accents, and grounded contact shadows"
    ),
    BeatTemplate(
        titleKu = "بەرزبوونەوەی گۆشە",
        actionTemplateKu = "کامێرا بەرەو سەرەوە هەڵدەکێشێت تا بەرزیی ئاسمان، تەلارسازی یان سروشتی دیمەنەکە بە تەواوی ببێتە بەشێک لە چیرۆکەکە.",
        cameraMove = "Sweeping tilt up",
        cameraMoveKu = "بەرزبوونەوەی کامێرا بۆ سەرەوە",
        transition = "Whip fade",
        moodKu = "تیشکی ئاسمانی درەوشاوە",
        soundCueKu = "بەرزبوونەوەی ئاوازی کەش",
        motionDirection = MotionDirection.TILT_UP,
        framingEn = "low-angle heroic composition",
        fastActionEn = "steady upward tilt revealing sky glow and rising particles",
        standardActionEn = "sweeping low-angle upward tilt drawing focus past foreground arches or silhouettes toward glowing painterly clouds and rising glowing sparks"
    ),
    BeatTemplate(
        titleKu = "چرکەساتی کاردانەوە",
        actionTemplateKu = "وەستانێکی هونەری کورت بۆ گواستنەوەی هەست و کاردانەوەی دەستبەجێ بەرامبەر ڕووداوە سەرەکییەکە.",
        cameraMove = "Subtle locked hold",
        cameraMoveKu = "ڕاگرتنی هێمن و جێگیر",
        transition = "Match cut",
        moodKu = "ڕەنگی هاوسەنگ و هەستبزوێن",
        soundCueKu = "دەنگێکی ناسکی زەنگ یان ژینگە",
        motionDirection = MotionDirection.STATIC,
        framingEn = "intimate tightly framed shot",
        fastActionEn = "calm held frame with subtle breathing, blinking, and flickering ambient light",
        standardActionEn = "composed theatrical hold with living boiled-line energy, gentle flickering light reflection in the eyes, and subtle fluttering shadow edges"
    ),
    BeatTemplate(
        titleKu = "لوتکەی جووڵە و ڕووناکی",
        actionTemplateKu = "بەهێزترین چرکەی دیمەنەکە؛ تیشک و ڕەنگەکان گەش دەبنەوە و هەموو توخمەکان بەیەکەوە دەگەنە لوتکە.",
        cameraMove = "Dramatic pull-back",
        cameraMoveKu = "گەڕانەوەی دراماتیکی کامێرا",
        transition = "Cross dissolve",
        moodKu = "ڕووناکی دراماتیک و پڕوزە",
        soundCueKu = "لوتکەی دەنگی سینەمایی",
        motionDirection = MotionDirection.ZOOM_OUT,
        framingEn = "sweeping dramatic wide shot",
        fastActionEn = "energetic pull-back unveiling full subject motion in bright contrasting light",
        standardActionEn = "theatrical pull-back unveiling the entire animated tableau, dramatic volumetric 2D light rays, cascading sparkles or rain streaks, and crisp silhouette separation"
    ),
    BeatTemplate(
        titleKu = "دەرکەوتنی قووڵایی ژینگە",
        actionTemplateKu = "کامێرا بە نەرمی بەرەو خوارەوە دادەبەزێت و پەیوەندی نێوان کەسایەتی و شوێنەکە بە ڕەنگدانەوە و سێبەر پیشان دەدات.",
        cameraMove = "Soft tilt down",
        cameraMoveKu = "دابەزینی نەرم بۆ خوارەوە",
        transition = "Cross dissolve",
        moodKu = "ڕەنگدانەوەی تەڕ و قووڵ",
        soundCueKu = "دەنگی هێواشی دڵۆپە یان هەنگاو",
        motionDirection = MotionDirection.TILT_DOWN,
        framingEn = "elevated atmospheric shot",
        fastActionEn = "smooth downward tilt catching subtle reflections and gentle ground motion",
        standardActionEn = "graceful downward tilt drifting from warm canopy or lanterns onto painterly reflective surfaces with rippling highlights and drifting shadows"
    ),
    BeatTemplate(
        titleKu = "ئارامبوونەوە و هەناسەدان",
        actionTemplateKu = "خێرایی جووڵە هێور دەبێتەوە؛ پاشماوەی گەردیلەکان و بای ئێوارە هەستێکی یادگاری بە دیمەنەکە دەدەن.",
        cameraMove = "Gentle drift pan right",
        cameraMoveKu = "جووڵەی هێواش بۆ ڕاست",
        transition = "Cross dissolve",
        moodKu = "ئارام و شاعیرانە",
        soundCueKu = "کەمبوونەوەی دەنگەکان بۆ هێمنی",
        motionDirection = MotionDirection.PAN_RIGHT,
        framingEn = "balanced cinematic medium shot",
        fastActionEn = "relaxed drift pan as motion settles gracefully with soft breeze",
        standardActionEn = "unhurried poetic drift pan as floating petals, steam, or sparks slowly settle through soft evening backlighting"
    ),
    BeatTemplate(
        titleKu = "کۆتاییهێنان و دیمەنی یادگار",
        actionTemplateKu = "دوا دیمەن لەسەر وێنەیەکی فراوان و هێمنی «%s» دەکشێتەوە و تا کاڵبوونەوەی کۆتایی دەمێنێتەوە.",
        cameraMove = "Slow closing pull-out",
        cameraMoveKu = "کشاندنەوەی هێواشی کۆتایی",
        transition = "Fade out",
        moodKu = "ڕووناکی خۆرئاوابوون و کۆتایی",
        soundCueKu = "کاڵبوونەوەی نەرمی کەش و دەنگ",
        motionDirection = MotionDirection.ZOOM_OUT,
        framingEn = "expansive closing wide shot",
        fastActionEn = "gentle pull-out resolving into a clean iconic silhouette before fade out",
        standardActionEn = "lingering theatrical pull-out uniting character and painterly horizon in an iconic silhouette, soft drifting ambient glow tapering smoothly to a fade out"
    )
)

/**
 * Validates whether a BuildConfig GEMINI_API_KEY represents a real user-supplied key
 * rather than an empty string or .env.example placeholder.
 */
fun isUsableGeminiApiKey(rawKey: String?): Boolean {
    val trimmed = rawKey?.trim().orEmpty()
    if (trimmed.length < 10) return false
    val upper = trimmed.uppercase(Locale.US)
    if (upper == "NULL" || upper == "NONE" || upper == "MY_GEMINI_API_KEY" || upper == "YOUR_GEMINI_API_KEY") {
        return false
    }
    if (upper.startsWith("MY_") || upper.startsWith("YOUR_") || upper.startsWith("REPLACE_")) {
        return false
    }
    return true
}

/**
 * Deterministic offline scene-plan and Veo prompt generator used when no GEMINI_API_KEY is configured.
 * Output is always clearly tagged with isFallback = true.
 */
object LocalFallbackScenePlanGenerator {

    fun generatePlan(
        promptKu: String,
        style: AnimationStyle,
        duration: DurationPreset,
        aspectRatio: AspectRatioPreset,
        veoModel: VeoModel,
        hasStartingFrame: Boolean
    ): ScenePlan {
        val cleaned = promptKu.trim()
        val shortTopic = buildShortTopic(cleaned)
        val shotCount = duration.targetShotCount
        val selectedTemplates = pickTemplatesForCount(shotCount)
        val rawWeights = selectedTemplates.mapIndexed { idx, _ ->
            when {
                idx == 0 || idx == shotCount - 1 -> 6
                idx == shotCount / 2 -> 7
                else -> 5
            }
        }
        val durations = normalizeDurations(rawWeights, duration.seconds)

        var cursor = 0
        val shots = selectedTemplates.mapIndexed { index, beat ->
            val len = durations[index]
            val shot = buildShotFromBeat(
                beat = beat,
                sceneNumber = index + 1,
                startSec = cursor,
                endSec = cursor + len,
                promptKu = cleaned,
                shortTopic = shortTopic,
                style = style,
                aspectRatio = aspectRatio,
                veoModel = veoModel,
                isOpeningFrame = index == 0 && hasStartingFrame,
                hasStartingFrame = hasStartingFrame
            )
            cursor += len
            shot
        }

        val frameNoteKu = if (hasStartingFrame) {
            "دیمەنی یەکەم بە تەواوی لەسەر فریمی دەستپێکی هەڵبژێردراو دادەمەزرێت و ڕەنگ، جلوبەرگ و هێڵکاری لە هەموو دیمەنەکاندا دەپارێزرێن."
        } else {
            "هێڵکاری دەستکێشراو، دیزاینی کەسایەتی، ئاڕاستەی ڕووناکی و پالێتی ڕەنگ لە دیمەنی یەکەمەوە تا کۆتایی بە یەکگرتوویی دەپارێزرێن."
        }

        return ScenePlan(
            id = UUID.randomUUID().toString(),
            titleKu = shortTopic,
            summaryKu = "پلانی $shotCount دیمەنی بۆ ماوەی ${duration.seconds} چرکە بە ڕێژەی ${aspectRatio.label}، ئامادەکراو بۆ مۆدێلی ${veoModel.modelId}. (بە شێوەی خۆجێیی بێ کلیلی Gemini دروست کراوە.)",
            continuityNoteKu = frameNoteKu,
            paletteHex = paletteForStyle(style),
            style = style,
            duration = duration,
            aspectRatio = aspectRatio,
            veoModel = veoModel,
            sourcePromptKu = cleaned,
            hasStartingFrame = hasStartingFrame,
            usedAiModel = LOCAL_FALLBACK_MODEL_LABEL,
            isFallback = true,
            shots = shots,
            createdAtMillis = System.currentTimeMillis()
        )
    }

    fun regenerateShot(
        plan: ScenePlan,
        sceneIndex: Int,
        variantCounter: Int
    ): SceneShot {
        val current = plan.shots[sceneIndex]
        val candidates = BEAT_TEMPLATES.filter { it.titleKu != current.titleKu }
        val pool = candidates.ifEmpty { BEAT_TEMPLATES }
        val beat = pool[(sceneIndex + variantCounter).mod(pool.size)]
        return buildShotFromBeat(
            beat = beat,
            sceneNumber = current.sceneNumber,
            startSec = current.startSec,
            endSec = current.endSec,
            promptKu = plan.sourcePromptKu,
            shortTopic = buildShortTopic(plan.sourcePromptKu),
            style = plan.style,
            aspectRatio = plan.aspectRatio,
            veoModel = plan.veoModel,
            isOpeningFrame = sceneIndex == 0 && plan.hasStartingFrame,
            hasStartingFrame = plan.hasStartingFrame
        )
    }

    fun enhancePrompt(rawPromptKu: String, style: AnimationStyle): String {
        val cleaned = rawPromptKu.trim().trimEnd('.', '،', '؛')
        val styleAddition = when (style) {
            AnimationStyle.HAND_DRAWN_ANIME ->
                "بە شێوازی ئەنیمی ٢دی دەستکێشراو، هێڵی ناسک و سێبەری گەرم، گەردیلەی ڕووناکی لە هەوادا دەفڕن و کامێرا بە هێواشی بەرەو کەسایەتییەکە نزیک دەبێتەوە."
            AnimationStyle.CLASSIC_CEL ->
                "بە شێوازی کارتۆنی سێلی کلاسیک، هێڵی مەرەکەبی تۆخ و ڕەنگی گەش، جووڵەی سووک و نەرمی جلوبەرگ و گەڕانێکی ڕوونی کامێرا لەگەڵ سێبەری ڕوون."
            AnimationStyle.STORYBOOK_2D ->
                "بە شێوازی چیرۆککتێبی ٢دی و هەستی ئاوڕەنگ لەسەر کاغەز، قووڵایی چینچینی پارالاکس، ڕووناکی خەیاڵی نەرم و هەناسەیەکی هێمنی با بە ناو دیمەنەکەدا."
            AnimationStyle.STUDIO_CINEMATIC ->
                "بە شێوازی سینەمایی ستۆدیۆی ٢دی، ڕووناکی لێواری دراماتیک، چینەکانی پاشبنەمای قووڵ و جووڵەیەکی فراوانی کامێرا کە کەشێکی فیلمی دروست دەکات."
        }
        return if (cleaned.contains("کامێرا") && cleaned.length > 140) {
            "$cleaned."
        } else {
            "$cleaned. $styleAddition"
        }
    }

    private fun buildShotFromBeat(
        beat: BeatTemplate,
        sceneNumber: Int,
        startSec: Int,
        endSec: Int,
        promptKu: String,
        shortTopic: String,
        style: AnimationStyle,
        aspectRatio: AspectRatioPreset,
        veoModel: VeoModel,
        isOpeningFrame: Boolean,
        hasStartingFrame: Boolean
    ): SceneShot {
        val actionKu = if (beat.actionTemplateKu.contains("%s")) {
            beat.actionTemplateKu.format(shortTopic)
        } else {
            beat.actionTemplateKu
        }
        val ratioCue = when (aspectRatio) {
            AspectRatioPreset.RATIO_16_9 -> "16:9 widescreen theatrical framing"
            AspectRatioPreset.RATIO_9_16 -> "9:16 vertical full-height framing"
            AspectRatioPreset.RATIO_4_5 -> "4:5 tall portrait framing"
            AspectRatioPreset.RATIO_1_1 -> "1:1 balanced square framing"
            AspectRatioPreset.RATIO_4_3 -> "4:3 classic academy framing"
        }
        val anchorCue = when {
            isOpeningFrame ->
                "Start directly from the exact uploaded starting 2D frame, preserving the character pose, outfit, ink line weight, and palette."
            hasStartingFrame ->
                "Maintain strict character, costume, ink linework, and color continuity with the uploaded starting 2D frame."
            else ->
                "Maintain consistent character design, ink line weight, and painted palette across the sequence."
        }
        val motionBody = if (veoModel == VeoModel.VEO_3_1_FAST) {
            beat.fastActionEn
        } else {
            beat.standardActionEn
        }
        val veoPrompt = buildString {
            append("${style.englishDirective}. ")
            append("Shot $sceneNumber (${endSec - startSec}s), ${beat.framingEn}, $ratioCue. ")
            append("Camera: ${beat.cameraMove}. ")
            append("Core Kurdish (Sorani) story direction: \"$promptKu\". ")
            append("Action: $motionBody. ")
            append(anchorCue)
        }

        return SceneShot(
            sceneNumber = sceneNumber,
            startSec = startSec,
            endSec = endSec,
            titleKu = beat.titleKu,
            actionKu = actionKu,
            cameraMove = beat.cameraMove,
            cameraMoveKu = beat.cameraMoveKu,
            transition = beat.transition,
            moodKu = beat.moodKu,
            soundCueKu = beat.soundCueKu,
            veoPrompt = veoPrompt,
            negativePrompt = DEFAULT_NEGATIVE_PROMPT,
            motionDirection = beat.motionDirection
        )
    }

    private fun pickTemplatesForCount(count: Int): List<BeatTemplate> {
        if (count >= BEAT_TEMPLATES.size) return BEAT_TEMPLATES
        if (count <= 1) return listOf(BEAT_TEMPLATES.first())
        val lastIdx = BEAT_TEMPLATES.lastIndex
        return (0 until count).map { i ->
            val mapped = (i.toDouble() * lastIdx / (count - 1).toDouble()).roundToInt()
            BEAT_TEMPLATES[mapped.coerceIn(0, lastIdx)]
        }
    }

    private fun buildShortTopic(promptKu: String): String {
        val firstClause = promptKu.split('،', '.', '؟', '!', '\n').firstOrNull().orEmpty().trim()
        val candidate = if (firstClause.length >= 6) firstClause else promptKu
        val words = candidate.split(Regex("\\s+")).filter { it.isNotBlank() }
        val joined = words.take(6).joinToString(" ")
        return if (joined.length > 44) joined.take(43).trimEnd() + "…" else joined
    }

    private fun paletteForStyle(style: AnimationStyle): List<String> = when (style) {
        AnimationStyle.HAND_DRAWN_ANIME -> listOf("#0C0F1A", "#F7B733", "#36D6C3", "#FF6B5B", "#3B4A78")
        AnimationStyle.CLASSIC_CEL -> listOf("#141929", "#FF6B5B", "#F7B733", "#36D6C3", "#F4E9CD")
        AnimationStyle.STORYBOOK_2D -> listOf("#1B2236", "#E9C46A", "#2A9D8F", "#E76F51", "#F2E2BA")
        AnimationStyle.STUDIO_CINEMATIC -> listOf("#0C0F1A", "#1F2A44", "#F7B733", "#36D6C3", "#C84B31")
    }
}
