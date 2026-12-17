package com.example.kurdimotion

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

private const val VEO_TAG = "VeoVideoRepo"
private const val GEMINI_HOST = "generativelanguage.googleapis.com"
private const val VEO_API_BASE = "https://$GEMINI_HOST/v1beta"
private const val CLIPS_DIR_NAME = "veo_clips"
private const val MAX_FRAME_DIM = 1280
private const val FRAME_JPEG_QUALITY = 88
private const val POLL_INTERVAL_MS = 6_000L
private const val MAX_POLL_ATTEMPTS = 60
private const val MAX_DOWNLOAD_REDIRECTS = 5

private val VEO_JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

class MissingApiKeyException : Exception("GEMINI_API_KEY is missing or unset.")

class VeoApiException(
    val statusCode: Int? = null,
    val isSafetyFiltered: Boolean = false,
    val isTimedOut: Boolean = false,
    override val message: String
) : Exception(message)

sealed interface VeoRenderProgress {
    data object Submitting : VeoRenderProgress
    data class Polling(val elapsedSec: Int, val attempt: Int) : VeoRenderProgress
    data object Downloading : VeoRenderProgress
}

data class VeoVideoResult(
    val filePath: String,
    val fileSizeBytes: Long
)

private sealed interface ExtractedVideoPayload {
    data class RemoteUri(val uri: String) : ExtractedVideoPayload
    data class InlineBase64(val base64: String) : ExtractedVideoPayload
}

interface VeoVideoRepository {
    val hasApiKey: Boolean

    suspend fun generateSceneVideo(
        planId: String,
        sceneNumber: Int,
        veoModel: VeoModel,
        promptEn: String,
        negativePrompt: String,
        aspectRatio: AspectRatioPreset,
        durationSeconds: Int,
        startingImageUri: Uri?,
        previousVideoPath: String?,
        onProgress: (VeoRenderProgress) -> Unit
    ): VeoVideoResult

    fun deleteClipIfExists(filePath: String?)
    fun clearAllClips()
}

/**
 * Calls the Gemini Veo 3.1 REST API (:predictLongRunning), polls the long-running operation
 * until video bytes or a downloadable URI are ready, and persists the resulting MP4 locally
 * under app-private internal storage (filesDir/veo_clips).
 */
class GeminiVeoVideoRepository(
    context: Context,
    private val apiKeyProvider: () -> String = { BuildConfig.GEMINI_API_KEY }
) : VeoVideoRepository {

    private val appContext = context.applicationContext

    private val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    // Manual redirect handling guarantees x-goog-api-key is never leaked to cross-host storage URLs.
    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    override val hasApiKey: Boolean
        get() = isUsableGeminiApiKey(apiKeyProvider())

    override suspend fun generateSceneVideo(
        planId: String,
        sceneNumber: Int,
        veoModel: VeoModel,
        promptEn: String,
        negativePrompt: String,
        aspectRatio: AspectRatioPreset,
        durationSeconds: Int,
        startingImageUri: Uri?,
        previousVideoPath: String?,
        onProgress: (VeoRenderProgress) -> Unit
    ): VeoVideoResult {
        val apiKey = apiKeyProvider().trim()
        if (!isUsableGeminiApiKey(apiKey)) {
            throw MissingApiKeyException()
        }

        val cleanedPrompt = promptEn.trim()
        if (cleanedPrompt.isBlank()) {
            throw VeoApiException(message = "Scene prompt is empty.")
        }

        onProgress(VeoRenderProgress.Submitting)

        // Prefer the last frame of the previous rendered clip for visual continuity;
        // otherwise use the user's selected starting 2D image.
        val seedImageBase64 = resolveSeedFrameBase64(
            previousVideoPath = previousVideoPath,
            startingImageUri = startingImageUri
        )

        val operationName = submitPrediction(
            apiKey = apiKey,
            modelId = veoModel.modelId,
            promptEn = cleanedPrompt,
            negativePrompt = negativePrompt.trim(),
            aspectRatio = aspectRatio.veoApiRatio,
            durationSeconds = durationSeconds,
            seedImageBase64 = seedImageBase64
        )

        val startedAtMs = System.currentTimeMillis()
        var attempt = 0
        var completedPayload: ExtractedVideoPayload? = null

        while (attempt < MAX_POLL_ATTEMPTS) {
            attempt += 1
            val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt()
            onProgress(VeoRenderProgress.Polling(elapsedSec = elapsedSec, attempt = attempt))

            delay(if (attempt == 1) 4_000L else POLL_INTERVAL_MS)

            val operationJson = pollOperation(apiKey = apiKey, operationName = operationName)
            checkOperationError(operationJson)

            if (operationJson.optBoolean("done", false)) {
                completedPayload = extractVideoPayload(operationJson)
                break
            }
        }

        val payload = completedPayload ?: throw VeoApiException(
            isTimedOut = true,
            message = "Veo operation timed out before returning a video."
        )

        onProgress(VeoRenderProgress.Downloading)

        val safePlanId = planId.replace(Regex("[^A-Za-z0-9_-]"), "").take(24).ifBlank { "plan" }
        val outputFile = File(ensureClipsDir(), "${safePlanId}_scene_${sceneNumber}_${System.currentTimeMillis()}.mp4")
        val savedFile = when (payload) {
            is ExtractedVideoPayload.InlineBase64 -> writeBase64Video(payload.base64, outputFile)
            is ExtractedVideoPayload.RemoteUri -> downloadVideo(payload.uri, apiKey, outputFile)
        }

        return VeoVideoResult(
            filePath = savedFile.absolutePath,
            fileSizeBytes = savedFile.length()
        )
    }

    override fun deleteClipIfExists(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        try {
            val file = File(filePath)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            Log.w(VEO_TAG, "Failed to delete clip file", e)
        }
    }

    override fun clearAllClips() {
        try {
            val dir = File(appContext.filesDir, CLIPS_DIR_NAME)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        } catch (e: Exception) {
            Log.w(VEO_TAG, "Failed to clear clip cache", e)
        }
    }

    private suspend fun submitPrediction(
        apiKey: String,
        modelId: String,
        promptEn: String,
        negativePrompt: String,
        aspectRatio: String,
        durationSeconds: Int,
        seedImageBase64: String?
    ): String {
        val instance = JSONObject().apply {
            put("prompt", promptEn)
            if (!seedImageBase64.isNullOrBlank()) {
                put("image", JSONObject().apply {
                    put("bytesBase64Encoded", seedImageBase64)
                    put("mimeType", "image/jpeg")
                })
            }
        }

        val parameters = JSONObject().apply {
            put("aspectRatio", aspectRatio)
            put("durationSeconds", durationSeconds)
            put("resolution", "720p")
            if (negativePrompt.isNotBlank()) {
                put("negativePrompt", negativePrompt)
            }
        }

        val bodyJson = JSONObject().apply {
            put("instances", JSONArray().put(instance))
            put("parameters", parameters)
        }

        val request = Request.Builder()
            .url("$VEO_API_BASE/models/$modelId:predictLongRunning")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json; charset=utf-8")
            .post(bodyJson.toString().toRequestBody(VEO_JSON_MEDIA))
            .build()

        val raw = executeTextRequest(request)
        val json = JSONObject(raw)
        val opName = json.optString("name", "").trim()
        if (opName.isBlank()) {
            throw VeoApiException(message = "Veo API did not return an operation name.")
        }
        return opName
    }

    private suspend fun pollOperation(apiKey: String, operationName: String): JSONObject {
        val pollUrl = if (operationName.startsWith("https://")) {
            val parsed = operationName.toHttpUrlOrNull()
                ?: throw VeoApiException(message = "Invalid operation URL returned by Veo.")
            if (!isGeminiHost(parsed)) {
                throw VeoApiException(message = "Unexpected operation host: ${parsed.host}")
            }
            parsed.toString()
        } else {
            val normalizedOp = operationName.trimStart('/').removePrefix("v1beta/")
            "$VEO_API_BASE/$normalizedOp"
        }

        val request = Request.Builder()
            .url(pollUrl)
            .header("x-goog-api-key", apiKey)
            .get()
            .build()

        return JSONObject(executeTextRequest(request))
    }

    private fun checkOperationError(opJson: JSONObject) {
        val err = opJson.optJSONObject("error") ?: return
        val code = err.optInt("code", -1).takeIf { it > 0 }
        val message = err.optString("message", "").trim().ifBlank { "Veo operation failed." }
        throw VeoApiException(statusCode = code, message = if (code != null) "HTTP $code: $message" else message)
    }

    private fun extractVideoPayload(opJson: JSONObject): ExtractedVideoPayload {
        val response = opJson.optJSONObject("response")
            ?: throw VeoApiException(message = "Veo operation completed without a response payload.")

        val genVideoResp = response.optJSONObject("generateVideoResponse")
        val filteredReasons = extractFilteredReasons(genVideoResp)
            ?: extractFilteredReasons(response)
            ?: extractFilteredReasons(opJson)

        val candidates = listOfNotNull(
            genVideoResp?.optJSONArray("generatedSamples")?.optJSONObject(0)?.optJSONObject("video"),
            genVideoResp?.optJSONArray("generatedSamples")?.optJSONObject(0),
            genVideoResp?.optJSONArray("generatedVideos")?.optJSONObject(0)?.optJSONObject("video"),
            response.optJSONArray("generatedVideos")?.optJSONObject(0)?.optJSONObject("video"),
            response.optJSONArray("generatedVideos")?.optJSONObject(0),
            response.optJSONArray("videos")?.optJSONObject(0),
            response.optJSONArray("predictions")?.optJSONObject(0)
        )

        for (node in candidates) {
            val b64 = node.optString("bytesBase64Encoded", "").trim()
            if (b64.isNotBlank()) {
                return ExtractedVideoPayload.InlineBase64(b64)
            }
            val uri = node.optString("uri", "").trim()
                .ifBlank { node.optString("videoUri", "").trim() }
                .ifBlank { node.optString("downloadUri", "").trim() }
            if (uri.isNotBlank()) {
                return ExtractedVideoPayload.RemoteUri(normalizeDownloadUri(uri))
            }
        }

        if (!filteredReasons.isNullOrBlank()) {
            throw VeoApiException(isSafetyFiltered = true, message = filteredReasons)
        }

        val filteredCount = genVideoResp?.optInt("raiMediaFilteredCount", 0)
            ?: response.optInt("raiMediaFilteredCount", 0)
        if (filteredCount > 0) {
            throw VeoApiException(
                isSafetyFiltered = true,
                message = "Generated video was filtered by Veo safety policies."
            )
        }

        throw VeoApiException(message = "Veo completed without returning video bytes or a download URI.")
    }

    private fun extractFilteredReasons(container: JSONObject?): String? {
        val arr = container?.optJSONArray("raiMediaFilteredReasons") ?: return null
        val reasons = (0 until arr.length())
            .map { arr.optString(it, "").trim() }
            .filter { it.isNotBlank() }
        return reasons.takeIf { it.isNotEmpty() }?.joinToString("; ")
    }

    private fun normalizeDownloadUri(rawUri: String): String {
        val trimmed = rawUri.trim()
        if (trimmed.startsWith("https://$GEMINI_HOST/") &&
            !trimmed.contains("alt=media") &&
            trimmed.contains("/files/")
        ) {
            return if (trimmed.contains(":download")) {
                "$trimmed?alt=media"
            } else {
                "$trimmed:download?alt=media"
            }
        }
        return trimmed
    }

    private suspend fun writeBase64Video(base64: String, outputFile: File): File =
        withContext(Dispatchers.IO) {
            val cleaned = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            if (bytes.isEmpty()) {
                throw VeoApiException(message = "Decoded video bytes were empty.")
            }
            val tempFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
            try {
                FileOutputStream(tempFile).use { it.write(bytes) }
                if (!tempFile.renameTo(outputFile)) {
                    tempFile.copyTo(outputFile, overwrite = true)
                    tempFile.delete()
                }
                outputFile
            } catch (e: Exception) {
                tempFile.delete()
                outputFile.delete()
                throw e
            }
        }

    private suspend fun downloadVideo(uri: String, apiKey: String, outputFile: File): File =
        withContext(Dispatchers.IO) {
            var currentUrl = uri.toHttpUrlOrNull()
                ?: throw VeoApiException(message = "Invalid video download URI.")
            if (currentUrl.scheme != "https") {
                throw VeoApiException(message = "Refusing insecure non-HTTPS video download URI.")
            }

            var hops = 0
            while (hops <= MAX_DOWNLOAD_REDIRECTS) {
                val builder = Request.Builder().url(currentUrl).get()
                if (isGeminiHost(currentUrl)) {
                    builder.header("x-goog-api-key", apiKey)
                }

                val response = awaitResponse(downloadClient, builder.build())
                response.use { res ->
                    if (res.code in listOf(301, 302, 303, 307, 308)) {
                        val location = res.header("Location")?.trim().orEmpty()
                        if (location.isBlank()) {
                            throw VeoApiException(statusCode = res.code, message = "Video download redirect missing Location header.")
                        }
                        val nextUrl = currentUrl.resolve(location)
                            ?: throw VeoApiException(message = "Invalid redirect URL while downloading video.")
                        if (nextUrl.scheme != "https") {
                            throw VeoApiException(message = "Refusing insecure redirect while downloading video.")
                        }
                        currentUrl = nextUrl
                        hops += 1
                    } else if (!res.isSuccessful) {
                        val errText = try {
                            res.body?.string().orEmpty()
                        } catch (_: Exception) {
                            ""
                        }
                        throw VeoApiException(
                            statusCode = res.code,
                            message = parseApiError(errText, res.code)
                        )
                    } else {
                        val body = res.body ?: throw VeoApiException(message = "Empty video download body.")
                        val tempFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
                        try {
                            body.byteStream().use { input ->
                                FileOutputStream(tempFile).use { output ->
                                    val buffer = ByteArray(16 * 1024)
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read == -1) break
                                        output.write(buffer, 0, read)
                                    }
                                }
                            }
                            if (tempFile.length() == 0L) {
                                throw VeoApiException(message = "Downloaded video file was empty.")
                            }
                            if (!tempFile.renameTo(outputFile)) {
                                tempFile.copyTo(outputFile, overwrite = true)
                                tempFile.delete()
                            }
                            return@withContext outputFile
                        } catch (e: CancellationException) {
                            tempFile.delete()
                            outputFile.delete()
                            throw e
                        } catch (e: Exception) {
                            tempFile.delete()
                            outputFile.delete()
                            throw e
                        }
                    }
                }
            }

            throw VeoApiException(message = "Too many redirects while downloading generated video.")
        }

    private suspend fun executeTextRequest(request: Request): String = withContext(Dispatchers.IO) {
        val response = awaitResponse(apiClient, request)
        response.use { res ->
            val bodyString = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw VeoApiException(
                    statusCode = res.code,
                    message = parseApiError(bodyString, res.code)
                )
            }
            bodyString
        }
    }

    private suspend fun awaitResponse(client: OkHttpClient, request: Request): Response =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resume(response)
                    } else {
                        response.close()
                    }
                }
            })
        }

    private suspend fun resolveSeedFrameBase64(
        previousVideoPath: String?,
        startingImageUri: Uri?
    ): String? = withContext(Dispatchers.IO) {
        if (!previousVideoPath.isNullOrBlank() && File(previousVideoPath).exists()) {
            val tailBitmap = extractLastVideoFrame(previousVideoPath)
            if (tailBitmap != null) {
                return@withContext compressBitmapToBase64(tailBitmap)
            }
        }
        if (startingImageUri != null) {
            val startBitmap = decodeScaledUriBitmap(startingImageUri)
            if (startBitmap != null) {
                return@withContext compressBitmapToBase64(startBitmap)
            }
        }
        null
    }

    private fun extractLastVideoFrame(videoPath: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val targetUs = ((durationMs - 150L).coerceAtLeast(0L)) * 1000L
            val frame = retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            frame?.let { scaleDownIfNeeded(it) }
        } catch (e: Exception) {
            Log.w(VEO_TAG, "Unable to extract continuity tail frame from previous clip", e)
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun decodeScaledUriBitmap(uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > MAX_FRAME_DIM) {
                        val scale = MAX_FRAME_DIM.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sampleSize = 1
                while (longest / sampleSize > MAX_FRAME_DIM) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                appContext.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
        } catch (e: Exception) {
            Log.e(VEO_TAG, "Failed to decode starting image for Veo", e)
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= MAX_FRAME_DIM) return bitmap
        val scale = MAX_FRAME_DIM.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).roundToInt().coerceAtLeast(1),
            (bitmap.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    }

    private fun compressBitmapToBase64(bitmap: Bitmap): String? {
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, FRAME_JPEG_QUALITY, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(VEO_TAG, "Failed to JPEG-encode frame for Veo", e)
            null
        }
    }

    private fun parseApiError(bodyString: String, code: Int): String {
        return try {
            val err = JSONObject(bodyString).optJSONObject("error")
            val msg = err?.optString("message", "").orEmpty().trim()
            if (msg.isNotBlank()) "HTTP $code: $msg" else "HTTP $code"
        } catch (_: Exception) {
            "HTTP $code"
        }
    }

    private fun isGeminiHost(url: HttpUrl): Boolean {
        val host = url.host.lowercase()
        return host == GEMINI_HOST || host.endsWith(".$GEMINI_HOST")
    }

    private fun ensureClipsDir(): File {
        val dir = File(appContext.filesDir, CLIPS_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}
