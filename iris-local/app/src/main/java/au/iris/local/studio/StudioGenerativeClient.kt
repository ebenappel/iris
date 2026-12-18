package au.iris.local.studio

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import au.iris.local.MainActivity
import au.iris.local.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

enum class GenerativeRoute(val displayName: String) {
    HF_ZEROGPU("Hugging Face ZeroGPU Space"),
    POLLINATIONS("Pollinations.ai"),
    GEMINI_APP_HANDOFF("Gemini app"),
}

/**
 * Pure-Kotlin router deciding which generative backend to use based on user configuration.
 */
fun selectGenerativeRoute(
    hfSpaceUrl: String,
    pollinationsKey: String,
): GenerativeRoute = when {
    hfSpaceUrl.trim().isNotEmpty() -> GenerativeRoute.HF_ZEROGPU
    pollinationsKey.trim().isNotEmpty() -> GenerativeRoute.POLLINATIONS
    else -> GenerativeRoute.GEMINI_APP_HANDOFF
}

object StudioGenerativeClient {
    private const val POLLINATIONS_ENDPOINT = "https://gen.pollinations.ai/v1/images/generations"
    private const val CHANNEL_ID = "iris_studio_updates"
    private const val CHANNEL_NAME = "Iris Studio Updates"
    private const val NOTIFICATION_ID = 7401

    suspend fun generateWithPollinations(
        apiKey: String,
        prompt: String,
        sourceBitmap: Bitmap? = null,
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineContext.ensureActive()
            val trimmedKey = apiKey.trim()
            require(trimmedKey.isNotEmpty()) { "No Pollinations API key configured." }

            val payload = JSONObject().apply {
                put("prompt", prompt.trim())
                put("model", "flux")
                put("width", 1024)
                put("height", 1024)
                if (sourceBitmap != null) {
                    put("image", encodeBitmapAsBase64Jpeg(sourceBitmap))
                }
            }.toString()

            val connection = (URL(POLLINATIONS_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 90_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $trimmedKey")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json, image/*")
            }

            try {
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                coroutineContext.ensureActive()
                val status = connection.responseCode
                val bytes = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.use { it.readBytes() }
                    ?: ByteArray(0)
                if (status !in 200..299) {
                    val detail = bytes.toString(Charsets.UTF_8).take(160)
                    throw IllegalStateException("Pollinations returned HTTP $status${if (detail.isNotBlank()) ": $detail" else "."}")
                }
                decodeImageResponse(bytes, connection.contentType)
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun generateWithHfZeroGpu(
        spaceUrl: String,
        prompt: String,
        sourceBitmap: Bitmap? = null,
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineContext.ensureActive()
            val cleanBase = spaceUrl.trim().trimEnd('/')
            require(cleanBase.startsWith("https://")) {
                "Hugging Face Space URL must start with https://"
            }

            val endpoint = "$cleanBase/api/predict"
            val dataArray = JSONArray().apply {
                put(prompt.trim())
                if (sourceBitmap != null) {
                    put("data:image/jpeg;base64,${encodeBitmapAsBase64Jpeg(sourceBitmap)}")
                }
            }
            val payload = JSONObject().put("data", dataArray).toString()

            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 120_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json, image/*")
            }

            try {
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                coroutineContext.ensureActive()
                val status = connection.responseCode
                val bytes = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.use { it.readBytes() }
                    ?: ByteArray(0)
                if (status !in 200..299) {
                    val detail = bytes.toString(Charsets.UTF_8).take(160)
                    throw IllegalStateException("Hugging Face Space returned HTTP $status${if (detail.isNotBlank()) ": $detail" else "."}")
                }
                decodeImageResponse(bytes, connection.contentType)
            } finally {
                connection.disconnect()
            }
        }
    }

    fun postStudioReadyNotification(
        context: Context,
        title: String,
        message: String,
    ) {
        val appContext = context.applicationContext
        ensureChannel(appContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Notifies you when an Iris Studio image generation finishes."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun decodeImageResponse(bytes: ByteArray, contentType: String?): Bitmap {
        if (contentType != null && contentType.startsWith("image/", ignoreCase = true)) {
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalStateException("Could not decode the generated image.")
        }

        val rawText = bytes.toString(Charsets.UTF_8).trim()
        val json = runCatching { JSONObject(rawText) }.getOrNull()
        if (json != null) {
            val dataArray = json.optJSONArray("data")
            if (dataArray != null && dataArray.length() > 0) {
                val firstObj = dataArray.optJSONObject(0)
                val b64 = firstObj?.optString("b64_json").orEmpty()
                if (b64.isNotBlank()) {
                    val decoded = Base64.decode(b64, Base64.DEFAULT)
                    return BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
                        ?: throw IllegalStateException("Could not decode base64 image.")
                }
                val url = firstObj?.optString("url").orEmpty()
                if (url.startsWith("https://")) {
                    return downloadBitmapFromHttps(url)
                }
                val firstStr = dataArray.optString(0).orEmpty()
                if (firstStr.startsWith("data:image")) {
                    val commaIdx = firstStr.indexOf(',')
                    if (commaIdx > 0) {
                        val decoded = Base64.decode(firstStr.substring(commaIdx + 1), Base64.DEFAULT)
                        return BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
                            ?: throw IllegalStateException("Could not decode Space image.")
                    }
                } else if (firstStr.startsWith("https://")) {
                    return downloadBitmapFromHttps(firstStr)
                }
            }
        }

        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("The service did not return a valid image.")
    }

    private fun downloadBitmapFromHttps(url: String): Bitmap {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 45_000
        }
        return try {
            val bytes = conn.inputStream.use { it.readBytes() }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalStateException("Could not decode downloaded image.")
        } finally {
            conn.disconnect()
        }
    }

    private fun encodeBitmapAsBase64Jpeg(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }
}
