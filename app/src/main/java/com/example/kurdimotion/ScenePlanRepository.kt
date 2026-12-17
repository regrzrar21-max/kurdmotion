package com.example.kurdimotion

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val REPO_TAG = "ScenePlanRepo"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_IMAGE_DIM = 1024

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

private val DEFAULT_PALETTE = listOf("#0C0F1A", "#F7B733", "#36D6C3", "#FF6B5B", "#2A3554")

class EmptyAiResponseException : Exception("Model returned an empty response.")

data class GenerationOutcome<T>(
    val value: T,
    val usedModelName: String
)

interface ScenePlanRepository {
    suspend fun generateScenePlan(
        promptKu: String,
        style: AnimationStyle,
        duration: DurationPreset,
        aspectRatio: AspectRatioPreset,
        veoModel: VeoModel,
        startingFrameUri: Uri?,
        onStageChanged: (GenerationStage) -> Unit
    ): ScenePlan

    suspend fun regenerateSingleScene(
        plan: ScenePlan,
        sceneIndex: Int
    ): SceneShot

    suspend fun enhanceKurdishPrompt(
        rawPromptKu: String,
        style: AnimationStyle
    ): String

    suspend fun readImageResolution(uri: Uri): String?
}

enum class GenerationStage {
    PREPARING_FRAME,
    CALLING_GEMINI,
    PARSING_PLAN
}

class FirebaseScenePlanRepository(
    context: Context
) : ScenePlanRepository {

    private val appContext = context.applicationContext

    private val motionDirectionSchema = Schema.enumeration(
        values = MotionDirection.entries.map { it.name },
        description = "Dominant camera motion direction for 2D animatic preview."
    )

    private val shotSchema = Schema.obj(
        properties = mapOf(
            "durationSec" to Schema.integer(description = "Shot length in seconds, typically 4 to 8."),
            "titleKu" to Schema.string(description = "Short shot title in natural Central Kurdish (Sorani, Arabic script)."),
            "actionKu" to Schema.string(description = "Concise 1-2 sentence Central Kurdish (Sorani) description of the 2D character/environment motion."),
            "cameraMove" to Schema.string(description = "Short English camera move term, e.g. Slow push-in, Parallax pan right."),
            "cameraMoveKu" to Schema.string(description = "Short Central Kurdish (Sorani) translation of the camera move."),
            "transition" to Schema.string(description = "Short English transition to next shot, e.g. Match cut, Cross dissolve, Cut on action, Fade out."),
            "moodKu" to Schema.string(description = "Short Central Kurdish (Sorani) phrase for lighting and mood."),
            "soundCueKu" to Schema.string(description = "Short Central Kurdish (Sorani) ambient sound or SFX cue."),
            "veoPrompt" to Schema.string(description = "Detailed English video-generation prompt optimized for the requested Veo 3.1 model, aspect ratio, and 2D animation style."),
            "negativePrompt" to Schema.string(description = "Concise comma-separated English negative prompt avoiding 3D CGI drift, photorealism, flicker, and watermarks."),
            "motionDirection" to motionDirectionSchema
        )
    )

    private val scenePlanSchema = Schema.obj(
        properties = mapOf(
            "titleKu" to Schema.string(description = "Evocative project title in Central Kurdish (Sorani)."),
            "summaryKu" to Schema.string(description = "Concise 2-sentence director summary in Central Kurdish (Sorani)."),
            "continuityNoteKu" to Schema.string(description = "Short Central Kurdish (Sorani) note on character, outfit, lighting, and color continuity across shots."),
            "paletteHex" to Schema.array(
                items = Schema.string(description = "6-digit hex color like #F7B733"),
                description = "Exactly 5 cohesive hex colors describing the 2D animation palette."
            ),
            "shots" to Schema.array(
                items = shotSchema,
                description = "Ordered sequential shots covering the entire requested duration."
            )
        )
    )

    private val enhancedPromptSchema = Schema.obj(
        properties = mapOf(
            "enhancedPromptKu" to Schema.string(description = "Vivid, camera-aware 2-3 sentence 2D animation motion prompt in natural Central Kurdish (Sorani, Arabic script).")
        )
    )

    private val directorSystemInstruction = content {
        text(
            "You are a senior 2D cel-animation director and Veo prompt supervisor at KurdiMotion 2D Studio. " +
                "You write all fields ending with 'Ku' in fluent, natural, grammatical Central Kurdish (Sorani) using standard Kurdish Arabic script (ک، گ، چ، پ، ژ، ڤ، ڕ، ڵ، ێ، ۆ، ە). " +
                "You write all 'veoPrompt', 'negativePrompt', 'cameraMove', and 'transition' fields in crisp, production-ready English strictly adhering to true 2D animation aesthetics (never 3D CGI or photorealism unless requested)."
        )
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = directorSystemInstruction
    )

    // Lazy initialization ensures configureAppCheck() always runs before Firebase.ai is touched.
    private val primaryPlanModel by lazy {
        buildModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, scenePlanSchema, 8192)
    }
    private val fallbackPlanModel by lazy {
        buildModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, scenePlanSchema, 8192)
    }

    private val primaryShotModel by lazy {
        buildModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, shotSchema, 4096)
    }
    private val fallbackShotModel by lazy {
        buildModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, shotSchema, 4096)
    }

    private val primaryEnhanceModel by lazy {
        buildModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, enhancedPromptSchema, 2048)
    }
    private val fallbackEnhanceModel by lazy {
        buildModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, enhancedPromptSchema, 2048)
    }

    override suspend fun generateScenePlan(
        promptKu: String,
        style: AnimationStyle,
        duration: DurationPreset,
        aspectRatio: AspectRatioPreset,
        veoModel: VeoModel,
        startingFrameUri: Uri?,
        onStageChanged: (GenerationStage) -> Unit
    ): ScenePlan {
        val frameBitmap: Bitmap? = if (startingFrameUri != null) {
            onStageChanged(GenerationStage.PREPARING_FRAME)
            decodeScaledBitmap(startingFrameUri)
        } else {
            null
        }

        onStageChanged(GenerationStage.CALLING_GEMINI)

        val requestText = buildString {
            appendLine("Create a cohesive 2D animation scene plan and Veo-ready prompts.")
            appendLine("User Kurdish (Sorani) motion prompt: ${promptKu.trim()}")
            appendLine("2D animation style: ${style.englishDirective}")
            appendLine("Total duration: ${duration.seconds} seconds across exactly ${duration.targetShotCount} sequential shots.")
            appendLine("Aspect ratio: ${aspectRatio.label}")
            appendLine("Target Veo model ID: ${veoModel.modelId}")
            appendLine("Model-specific prompt rule: ${veoModel.promptGuidance}")
            if (frameBitmap != null) {
                appendLine(
                    "A starting 2D frame image is attached. Anchor Shot 1 directly to the exact subject, pose, costume, line style, color palette, and setting visible in this starting frame, and keep strict visual continuity across all subsequent shots. Reflect the attached frame's real palette in paletteHex."
                )
            } else {
                appendLine(
                    "No starting frame was attached; design a striking, consistent opening 2D keyframe in Shot 1 and maintain visual continuity across every shot."
                )
            }
            appendLine("Include composition framing cues suitable for ${aspectRatio.label} and ensure shot durations sum to ${duration.seconds} seconds.")
        }

        val inputContent: Content = content {
            if (frameBitmap != null) {
                image(frameBitmap)
            }
            text(requestText)
        }

        val outcome = streamJsonWithFallback(
            primary = primaryPlanModel,
            fallback = fallbackPlanModel,
            input = inputContent
        )

        onStageChanged(GenerationStage.PARSING_PLAN)
        return parseScenePlan(
            jsonString = outcome.value,
            style = style,
            duration = duration,
            aspectRatio = aspectRatio,
            veoModel = veoModel,
            sourcePromptKu = promptKu.trim(),
            hasStartingFrame = frameBitmap != null,
            usedAiModel = outcome.usedModelName
        )
    }

    override suspend fun regenerateSingleScene(
        plan: ScenePlan,
        sceneIndex: Int
    ): SceneShot {
        val current = plan.shots[sceneIndex]
        val previous = plan.shots.getOrNull(sceneIndex - 1)
        val next = plan.shots.getOrNull(sceneIndex + 1)

        val requestText = buildString {
            appendLine("Rewrite and refresh ONLY Shot ${current.sceneNumber} of ${plan.shots.size} in this 2D animation plan.")
            appendLine("Project title (Kurdish): ${plan.titleKu}")
            appendLine("Original Kurdish concept: ${plan.sourcePromptKu}")
            appendLine("Continuity rule: ${plan.continuityNoteKu}")
            appendLine("Style: ${plan.style.englishDirective}")
            appendLine("Aspect ratio: ${plan.aspectRatio.label}")
            appendLine("Target Veo model: ${plan.veoModel.modelId}")
            appendLine("Model prompt rule: ${plan.veoModel.promptGuidance}")
            appendLine("Keep durationSec equal to ${current.durationSec}.")
            if (previous != null) {
                appendLine("Previous shot (${previous.sceneNumber}): ${previous.veoPrompt}")
            }
            appendLine("Current shot to improve (offer a fresh, stronger visual angle/motion): ${current.veoPrompt}")
            if (next != null) {
                appendLine("Next shot (${next.sceneNumber}): ${next.veoPrompt}")
            }
        }

        val outcome = streamJsonWithFallback(
            primary = primaryShotModel,
            fallback = fallbackShotModel,
            input = content { text(requestText) }
        )

        val obj = JSONObject(outcome.value)
        return parseShot(obj, sceneNumber = current.sceneNumber, startSec = current.startSec, endSec = current.endSec)
    }

    override suspend fun enhanceKurdishPrompt(
        rawPromptKu: String,
        style: AnimationStyle
    ): String {
        val requestText = buildString {
            appendLine("Expand and refine this short Central Kurdish (Sorani) 2D animation idea into a vivid, kinetic 2-3 sentence prompt in fluent Central Kurdish (Sorani).")
            appendLine("Preserve the user's original intent and cultural setting, adding clear subject action, secondary environmental movement (wind, light, particles), mood, and a subtle camera move.")
            appendLine("Style context: ${style.englishDirective}")
            appendLine("Original idea: ${rawPromptKu.trim()}")
        }

        val outcome = streamJsonWithFallback(
            primary = primaryEnhanceModel,
            fallback = fallbackEnhanceModel,
            input = content { text(requestText) }
        )

        val enhanced = JSONObject(outcome.value).optString("enhancedPromptKu", "").trim()
        if (enhanced.isBlank()) {
            throw EmptyAiResponseException()
        }
        return enhanced
    }

    override suspend fun readImageResolution(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            if (options.outWidth > 0 && options.outHeight > 0) {
                "${options.outWidth} × ${options.outHeight}"
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(REPO_TAG, "Unable to inspect selected image bounds", e)
            null
        }
    }

    private suspend fun decodeScaledBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    val longest = max(width, height)
                    if (longest > MAX_INLINE_IMAGE_DIM) {
                        val scale = MAX_INLINE_IMAGE_DIM.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (width * scale).roundToInt().coerceAtLeast(1),
                            (height * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sampleSize = 1
                while (longest / sampleSize > MAX_INLINE_IMAGE_DIM) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }
        } catch (e: Exception) {
            Log.e(REPO_TAG, "Failed to decode selected frame bitmap", e)
            null
        }
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        input: Content
    ): GenerationOutcome<String> {
        suspend fun execute(model: GenerativeModel, modelName: String): GenerationOutcome<String> {
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            val result = buffer.toString().trim()
            if (result.isBlank()) {
                throw EmptyAiResponseException()
            }
            return GenerationOutcome(result, modelName)
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { execute(primary, PRIMARY_MODEL_NAME) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(REPO_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(REPO_TAG, "Primary model hit transient error; falling back", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallback, FALLBACK_MODEL_NAME) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun parseScenePlan(
        jsonString: String,
        style: AnimationStyle,
        duration: DurationPreset,
        aspectRatio: AspectRatioPreset,
        veoModel: VeoModel,
        sourcePromptKu: String,
        hasStartingFrame: Boolean,
        usedAiModel: String
    ): ScenePlan {
        val root = JSONObject(jsonString)
        val rawShots = root.optJSONArray("shots") ?: JSONArray()
        if (rawShots.length() == 0) {
            throw EmptyAiResponseException()
        }

        val shotObjects = (0 until rawShots.length()).map { rawShots.getJSONObject(it) }
        val normalizedDurations = normalizeDurations(
            rawDurations = shotObjects.map { it.optInt("durationSec", 6).coerceIn(2, 12) },
            totalTargetSec = duration.seconds
        )

        var cursor = 0
        val shots = shotObjects.mapIndexed { index, obj ->
            val len = normalizedDurations[index]
            val shot = parseShot(
                obj = obj,
                sceneNumber = index + 1,
                startSec = cursor,
                endSec = cursor + len
            )
            cursor += len
            shot
        }

        val rawPalette = root.optJSONArray("paletteHex")
        val palette = buildList {
            if (rawPalette != null) {
                for (i in 0 until rawPalette.length()) {
                    val value = rawPalette.optString(i, "").trim()
                    if (value.matches(Regex("^#?[0-9A-Fa-f]{6}$"))) {
                        add(if (value.startsWith("#")) value.uppercase() else "#${value.uppercase()}")
                    }
                }
            }
        }.ifEmpty { DEFAULT_PALETTE }.take(5)

        return ScenePlan(
            id = UUID.randomUUID().toString(),
            titleKu = root.optString("titleKu", "").trim().ifBlank { sourcePromptKu.take(40) },
            summaryKu = root.optString("summaryKu", "").trim(),
            continuityNoteKu = root.optString("continuityNoteKu", "").trim(),
            paletteHex = palette,
            style = style,
            duration = duration,
            aspectRatio = aspectRatio,
            veoModel = veoModel,
            sourcePromptKu = sourcePromptKu,
            hasStartingFrame = hasStartingFrame,
            usedAiModel = usedAiModel,
            shots = shots,
            createdAtMillis = System.currentTimeMillis()
        )
    }

    private fun parseShot(
        obj: JSONObject,
        sceneNumber: Int,
        startSec: Int,
        endSec: Int
    ): SceneShot {
        return SceneShot(
            sceneNumber = sceneNumber,
            startSec = startSec,
            endSec = endSec,
            titleKu = obj.optString("titleKu", "").trim().ifBlank { "دیمەنی $sceneNumber" },
            actionKu = obj.optString("actionKu", "").trim(),
            cameraMove = obj.optString("cameraMove", "Slow push-in").trim().ifBlank { "Slow push-in" },
            cameraMoveKu = obj.optString("cameraMoveKu", "نزیکبوونەوەی هێواش").trim().ifBlank { "جووڵەی هێواش" },
            transition = obj.optString("transition", "Cut on action").trim().ifBlank { "Cut on action" },
            moodKu = obj.optString("moodKu", "").trim(),
            soundCueKu = obj.optString("soundCueKu", "").trim(),
            veoPrompt = obj.optString("veoPrompt", "").trim(),
            negativePrompt = obj.optString(
                "negativePrompt",
                "3D CGI, photorealistic, blurry frames, jitter, watermark, distorted hands, text overlay"
            ).trim(),
            motionDirection = MotionDirection.fromRaw(obj.optString("motionDirection"))
        )
    }
}

/**
 * Normalizes model-proposed shot durations so they are strictly contiguous and sum to totalTargetSec.
 */
internal fun normalizeDurations(rawDurations: List<Int>, totalTargetSec: Int): List<Int> {
    if (rawDurations.isEmpty()) return emptyList()
    val count = rawDurations.size
    val minPerShot = 2.coerceAtMost(totalTargetSec / count).coerceAtLeast(1)
    val rawSum = rawDurations.sum().coerceAtLeast(1)

    val scaled = rawDurations.map { value ->
        ((value.toDouble() / rawSum.toDouble()) * totalTargetSec).roundToInt().coerceAtLeast(minPerShot)
    }.toMutableList()

    var diff = totalTargetSec - scaled.sum()
    var guard = 0
    while (diff != 0 && guard < 200) {
        if (diff > 0) {
            val idx = scaled.indices.minByOrNull { scaled[it] } ?: 0
            scaled[idx] += 1
            diff -= 1
        } else {
            val idx = scaled.indices.maxByOrNull { scaled[it] } ?: 0
            if (scaled[idx] > minPerShot) {
                scaled[idx] -= 1
                diff += 1
            } else {
                break
            }
        }
        guard += 1
    }
    return scaled
}

fun buildVeoExportJson(plan: ScenePlan): String {
    val root = JSONObject().apply {
        put("studio", "KurdiMotion 2D Studio")
        put("titleKu", plan.titleKu)
        put("summaryKu", plan.summaryKu)
        put("continuityNoteKu", plan.continuityNoteKu)
        put("veoModel", plan.veoModel.modelId)
        put("styleId", plan.style.id)
        put("aspectRatio", plan.aspectRatio.label)
        put("totalDurationSec", plan.totalDurationSec)
        put("hasStartingFrame", plan.hasStartingFrame)
        put("paletteHex", JSONArray(plan.paletteHex))
        put("shots", JSONArray().apply {
            plan.shots.forEach { shot ->
                put(JSONObject().apply {
                    put("sceneNumber", shot.sceneNumber)
                    put("startSec", shot.startSec)
                    put("endSec", shot.endSec)
                    put("durationSec", shot.durationSec)
                    put("titleKu", shot.titleKu)
                    put("cameraMove", shot.cameraMove)
                    put("motionDirection", shot.motionDirection.name)
                    put("transition", shot.transition)
                    put("prompt", shot.veoPrompt)
                    put("negativePrompt", shot.negativePrompt)
                })
            }
        })
    }
    return root.toString(2)
}

fun buildVeoExportText(plan: ScenePlan): String = buildString {
    appendLine("KurdiMotion 2D Studio — ${plan.titleKu}")
    appendLine("Model: ${plan.veoModel.modelId} | Ratio: ${plan.aspectRatio.label} | Duration: ${plan.totalDurationSec}s")
    appendLine()
    plan.shots.forEach { shot ->
        val range = "${formatTimecode(shot.startSec.toFloat())} - ${formatTimecode(shot.endSec.toFloat())}"
        appendLine("[Scene ${shot.sceneNumber} | $range | ${shot.cameraMove}] ${shot.titleKu}")
        appendLine("Prompt: ${shot.veoPrompt}")
        if (shot.negativePrompt.isNotBlank()) {
            appendLine("Negative: ${shot.negativePrompt}")
        }
        appendLine()
    }
}
