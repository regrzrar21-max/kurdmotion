package com.example.kurdimotion

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

private const val REPO_TAG = "GeminiSceneRepo"
private const val GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_THINKING_LEVEL = "LOW"
private const val FALLBACK_THINKING_LEVEL = "MINIMAL"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_IMAGE_DIM = 1024
private const val JPEG_QUALITY = 85

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val TRANSIENT_HTTP_CODES = setOf(429, 500, 503, 504)
private val DEFAULT_PALETTE = listOf("#0C0F1A", "#F7B733", "#36D6C3", "#FF6B5B", "#2A3554")

private const val DIRECTOR_SYSTEM_PROMPT =
    "You are a senior 2D cel-animation director and Veo prompt supervisor at KurdiMotion 2D Studio. " +
        "Write every field ending with 'Ku' in fluent, natural, grammatical Central Kurdish (Sorani) using standard Kurdish Arabic script (ک، گ، چ، پ، ژ، ڤ، ڕ، ڵ، ێ، ۆ، ە). " +
        "Write every 'veoPrompt', 'negativePrompt', 'cameraMove', and 'transition' field in crisp, production-ready English strictly adhering to true 2D animation aesthetics (never 3D CGI or photorealism unless requested)."

class EmptyAiResponseException : Exception("Model returned an empty response.")

class GeminiHttpException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

data class GenerationOutcome<T>(
    val value: T,
    val usedModelName: String,
    val isFallback: Boolean
)

enum class GenerationStage {
    PREPARING_FRAME,
    CALLING_GEMINI,
    GENERATING_LOCAL,
    PARSING_PLAN
}

interface ScenePlanRepository {
    val hasApiKey: Boolean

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
    ): GenerationOutcome<SceneShot>

    suspend fun enhanceKurdishPrompt(
        rawPromptKu: String,
        style: AnimationStyle
    ): GenerationOutcome<String>

    suspend fun readImageResolution(uri: Uri): String?
}

/**
 * Calls the Gemini REST API (v1beta generateContent) directly using BuildConfig.GEMINI_API_KEY
 * via the x-goog-api-key header, with no Firebase dependency. When no API key is configured,
 * delegates cleanly to LocalFallbackScenePlanGenerator.
 */
class GeminiRestScenePlanRepository(
    context: Context,
    private val apiKeyProvider: () -> String = { BuildConfig.GEMINI_API_KEY }
) : ScenePlanRepository {

    private val appContext = context.applicationContext
    private val fallbackVariantCounter = AtomicInteger(1)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    override val hasApiKey: Boolean
        get() = isUsableGeminiApiKey(apiKeyProvider())

    override suspend fun generateScenePlan(
        promptKu: String,
        style: AnimationStyle,
        duration: DurationPreset,
        aspectRatio: AspectRatioPreset,
        veoModel: VeoModel,
        startingFrameUri: Uri?,
        onStageChanged: (GenerationStage) -> Unit
    ): ScenePlan {
        val apiKey = apiKeyProvider().trim()
        if (!isUsableGeminiApiKey(apiKey)) {
            onStageChanged(GenerationStage.GENERATING_LOCAL)
            return LocalFallbackScenePlanGenerator.generatePlan(
                promptKu = promptKu,
                style = style,
                duration = duration,
                aspectRatio = aspectRatio,
                veoModel = veoModel,
                hasStartingFrame = startingFrameUri != null
            )
        }

        val frameBase64: String? = if (startingFrameUri != null) {
            onStageChanged(GenerationStage.PREPARING_FRAME)
            encodeFrameAsJpegBase64(startingFrameUri)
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
            if (frameBase64 != null) {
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

        val parts = JSONArray().apply {
            if (frameBase64 != null) {
                put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", frameBase64)
                    })
                })
            }
            put(JSONObject().put("text", requestText))
        }

        val outcome = requestStructuredJsonWithFallback(
            apiKey = apiKey,
            parts = parts,
            responseSchema = buildScenePlanSchema(),
            maxOutputTokens = 8192
        )

        onStageChanged(GenerationStage.PARSING_PLAN)
        return parseScenePlan(
            jsonString = outcome.value,
            style = style,
            duration = duration,
            aspectRatio = aspectRatio,
            veoModel = veoModel,
            sourcePromptKu = promptKu.trim(),
            hasStartingFrame = frameBase64 != null,
            usedAiModel = outcome.usedModelName
        )
    }

    override suspend fun regenerateSingleScene(
        plan: ScenePlan,
        sceneIndex: Int
    ): GenerationOutcome<SceneShot> {
        val apiKey = apiKeyProvider().trim()
        if (!isUsableGeminiApiKey(apiKey)) {
            val shot = LocalFallbackScenePlanGenerator.regenerateShot(
                plan = plan,
                sceneIndex = sceneIndex,
                variantCounter = fallbackVariantCounter.getAndIncrement()
            )
            return GenerationOutcome(shot, "Local Fallback", isFallback = true)
        }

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

        val parts = JSONArray().put(JSONObject().put("text", requestText))
        val outcome = requestStructuredJsonWithFallback(
            apiKey = apiKey,
            parts = parts,
            responseSchema = buildShotSchema(),
            maxOutputTokens = 4096
        )

        val obj = JSONObject(outcome.value)
        val parsed = parseShot(
            obj = obj,
            sceneNumber = current.sceneNumber,
            startSec = current.startSec,
            endSec = current.endSec
        )
        return GenerationOutcome(parsed, outcome.usedModelName, isFallback = false)
    }

    override suspend fun enhanceKurdishPrompt(
        rawPromptKu: String,
        style: AnimationStyle
    ): GenerationOutcome<String> {
        val apiKey = apiKeyProvider().trim()
        if (!isUsableGeminiApiKey(apiKey)) {
            val improved = LocalFallbackScenePlanGenerator.enhancePrompt(rawPromptKu, style)
            return GenerationOutcome(improved, "Local Fallback", isFallback = true)
        }

        val requestText = buildString {
            appendLine("Expand and refine this short Central Kurdish (Sorani) 2D animation idea into a vivid, kinetic 2-3 sentence prompt in fluent Central Kurdish (Sorani).")
            appendLine("Preserve the user's original intent and cultural setting, adding clear subject action, secondary environmental movement (wind, light, particles), mood, and a subtle camera move.")
            appendLine("Style context: ${style.englishDirective}")
            appendLine("Original idea: ${rawPromptKu.trim()}")
        }

        val parts = JSONArray().put(JSONObject().put("text", requestText))
        val outcome = requestStructuredJsonWithFallback(
            apiKey = apiKey,
            parts = parts,
            responseSchema = buildEnhanceSchema(),
            maxOutputTokens = 2048
        )

        val enhanced = JSONObject(outcome.value).optString("enhancedPromptKu", "").trim()
        if (enhanced.isBlank()) {
            throw EmptyAiResponseException()
        }
        return GenerationOutcome(enhanced, outcome.usedModelName, isFallback = false)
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

    private suspend fun requestStructuredJsonWithFallback(
        apiKey: String,
        parts: JSONArray,
        responseSchema: JSONObject,
        maxOutputTokens: Int
    ): GenerationOutcome<String> {
        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                executeGenerateContent(
                    apiKey = apiKey,
                    modelName = PRIMARY_MODEL_NAME,
                    thinkingLevel = PRIMARY_THINKING_LEVEL,
                    parts = parts,
                    responseSchema = responseSchema,
                    maxOutputTokens = maxOutputTokens
                )
            }
            return GenerationOutcome(text, PRIMARY_MODEL_NAME, isFallback = false)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(REPO_TAG, "Primary model $PRIMARY_MODEL_NAME timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientError(e)) throw e
            Log.w(REPO_TAG, "Primary model $PRIMARY_MODEL_NAME hit transient error; falling back", e)
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
            executeGenerateContent(
                apiKey = apiKey,
                modelName = FALLBACK_MODEL_NAME,
                thinkingLevel = FALLBACK_THINKING_LEVEL,
                parts = parts,
                responseSchema = responseSchema,
                maxOutputTokens = maxOutputTokens
            )
        }
        return GenerationOutcome(fallbackText, FALLBACK_MODEL_NAME, isFallback = false)
    }

    private suspend fun executeGenerateContent(
        apiKey: String,
        modelName: String,
        thinkingLevel: String,
        parts: JSONArray,
        responseSchema: JSONObject,
        maxOutputTokens: Int
    ): String {
        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", DIRECTOR_SYSTEM_PROMPT)))
            })
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", parts)
            }))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("responseSchema", responseSchema)
                put("maxOutputTokens", maxOutputTokens)
                put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
            })
        }

        val request = Request.Builder()
            .url("$GEMINI_API_BASE/$modelName:generateContent")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json; charset=utf-8")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val rawBody = executeCall(request)
        return extractResponseJsonText(rawBody)
    }

    private suspend fun executeCall(request: Request): String = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            val call = httpClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val bodyString = try {
                            res.body?.string().orEmpty()
                        } catch (e: IOException) {
                            if (continuation.isActive) continuation.resumeWithException(e)
                            return
                        }
                        if (!res.isSuccessful) {
                            val detail = parseGeminiErrorMessage(bodyString, res.code)
                            if (continuation.isActive) {
                                continuation.resumeWithException(GeminiHttpException(res.code, detail))
                            }
                            return
                        }
                        if (continuation.isActive) {
                            continuation.resume(bodyString)
                        }
                    }
                }
            })
        }
    }

    private fun extractResponseJsonText(rawBody: String): String {
        val root = JSONObject(rawBody)
        val candidates = root.optJSONArray("candidates") ?: throw EmptyAiResponseException()
        if (candidates.length() == 0) throw EmptyAiResponseException()
        val first = candidates.getJSONObject(0)
        val contentObj = first.optJSONObject("content") ?: throw EmptyAiResponseException()
        val parts = contentObj.optJSONArray("parts") ?: throw EmptyAiResponseException()

        val buffer = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) buffer.append(text)
        }
        val result = buffer.toString().trim()
        if (result.isBlank()) throw EmptyAiResponseException()
        return result
    }

    private fun parseGeminiErrorMessage(bodyString: String, code: Int): String {
        return try {
            val err = JSONObject(bodyString).optJSONObject("error")
            val msg = err?.optString("message", "").orEmpty().trim()
            if (msg.isNotBlank()) "HTTP $code: $msg" else "HTTP $code"
        } catch (_: Exception) {
            "HTTP $code"
        }
    }

    private fun isTransientError(e: Exception): Boolean {
        if (e is SocketTimeoutException) return true
        if (e is GeminiHttpException) return e.statusCode in TRANSIENT_HTTP_CODES
        return false
    }

    private suspend fun encodeFrameAsJpegBase64(uri: Uri): String? = withContext(Dispatchers.IO) {
        val bitmap = decodeScaledBitmap(uri) ?: return@withContext null
        try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(REPO_TAG, "Failed to JPEG-encode frame bitmap", e)
            null
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap? {
        return try {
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

    private fun buildShotSchema(): JSONObject {
        val props = JSONObject().apply {
            put("durationSec", schemaField("INTEGER", "Shot length in seconds, typically 4 to 8."))
            put("titleKu", schemaField("STRING", "Short shot title in natural Central Kurdish (Sorani, Arabic script)."))
            put("actionKu", schemaField("STRING", "Concise 1-2 sentence Central Kurdish (Sorani) description of the 2D motion."))
            put("cameraMove", schemaField("STRING", "Short English camera move term, e.g. Slow push-in."))
            put("cameraMoveKu", schemaField("STRING", "Short Central Kurdish (Sorani) translation of the camera move."))
            put("transition", schemaField("STRING", "Short English transition, e.g. Match cut, Cross dissolve, Fade out."))
            put("moodKu", schemaField("STRING", "Short Central Kurdish (Sorani) phrase for lighting and mood."))
            put("soundCueKu", schemaField("STRING", "Short Central Kurdish (Sorani) ambient sound or SFX cue."))
            put("veoPrompt", schemaField("STRING", "Detailed English prompt optimized for the requested Veo 3.1 model, aspect ratio, and 2D style."))
            put("negativePrompt", schemaField("STRING", "Concise comma-separated English negative prompt avoiding 3D CGI, flicker, and watermarks."))
            put("motionDirection", JSONObject().apply {
                put("type", "STRING")
                put("enum", JSONArray(MotionDirection.entries.map { it.name }))
                put("description", "Dominant camera motion direction for 2D animatic preview.")
            })
        }
        return JSONObject().apply {
            put("type", "OBJECT")
            put("properties", props)
            put("required", JSONArray(listOf(
                "durationSec", "titleKu", "actionKu", "cameraMove", "cameraMoveKu",
                "transition", "moodKu", "soundCueKu", "veoPrompt", "negativePrompt", "motionDirection"
            )))
        }
    }

    private fun buildScenePlanSchema(): JSONObject {
        val props = JSONObject().apply {
            put("titleKu", schemaField("STRING", "Evocative project title in Central Kurdish (Sorani)."))
            put("summaryKu", schemaField("STRING", "Concise 2-sentence director summary in Central Kurdish (Sorani)."))
            put("continuityNoteKu", schemaField("STRING", "Short Central Kurdish (Sorani) continuity note."))
            put("paletteHex", JSONObject().apply {
                put("type", "ARRAY")
                put("items", schemaField("STRING", "6-digit hex color like #F7B733"))
                put("description", "Exactly 5 cohesive hex colors describing the 2D animation palette.")
            })
            put("shots", JSONObject().apply {
                put("type", "ARRAY")
                put("items", buildShotSchema())
                put("description", "Ordered sequential shots covering the entire requested duration.")
            })
        }
        return JSONObject().apply {
            put("type", "OBJECT")
            put("properties", props)
            put("required", JSONArray(listOf("titleKu", "summaryKu", "continuityNoteKu", "paletteHex", "shots")))
        }
    }

    private fun buildEnhanceSchema(): JSONObject {
        val props = JSONObject().apply {
            put(
                "enhancedPromptKu",
                schemaField(
                    "STRING",
                    "Vivid, camera-aware 2-3 sentence 2D animation motion prompt in natural Central Kurdish (Sorani)."
                )
            )
        }
        return JSONObject().apply {
            put("type", "OBJECT")
            put("properties", props)
            put("required", JSONArray(listOf("enhancedPromptKu")))
        }
    }

    private fun schemaField(type: String, description: String): JSONObject =
        JSONObject().put("type", type).put("description", description)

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
            isFallback = false,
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
        put("source", if (plan.isFallback) "local_fallback" else plan.usedAiModel)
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
    if (plan.isFallback) {
        appendLine("Source: Local Fallback Generator (no GEMINI_API_KEY configured)")
    }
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
