package au.iris.local.model

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface ModelStatus {
    data class NotInstalled(
        val partialBytes: Long = 0L,
        val errorMessage: String? = null,
    ) : ModelStatus

    data class CellularWarningRequired(
        val partialBytes: Long,
        val isResume: Boolean,
    ) : ModelStatus

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ModelStatus

    data class Paused(
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ModelStatus

    data class Importing(
        val copiedBytes: Long,
        val totalBytes: Long,
        val fileName: String,
    ) : ModelStatus

    data class Verifying(
        val verifiedBytes: Long,
        val totalBytes: Long,
    ) : ModelStatus

    data class Ready(
        val modelPath: String,
        val fileName: String,
        val sizeBytes: Long,
        val sha256: String,
        val checksumVerified: Boolean,
    ) : ModelStatus
}

class ModelManager(
    private val context: Context,
    val spec: ModelSpec = ModelSpec.GEMMA_4_E2B_IT,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }
    val modelFile: File get() = File(modelsDir, spec.fileName)
    private val partFile: File get() = File(modelsDir, "${spec.fileName}.part")
    private val metaPrefs = context.getSharedPreferences("iris_model_meta", Context.MODE_PRIVATE)

    private val _status = MutableStateFlow<ModelStatus>(initialStatus())
    val status: StateFlow<ModelStatus> = _status.asStateFlow()

    private fun initialStatus(): ModelStatus {
        val existing = findReadyModelFile()
        if (existing != null) {
            val savedSha = metaPrefs.getString(KEY_SHA256, "") ?: ""
            val verified = Sha256Verifier.verifyHex(savedSha, spec.expectedSha256)
            return ModelStatus.Ready(
                modelPath = existing.absolutePath,
                fileName = existing.name,
                sizeBytes = existing.length(),
                sha256 = savedSha.ifBlank { "verified-on-setup" },
                checksumVerified = verified,
            )
        }
        val partial = if (partFile.exists()) partFile.length() else 0L
        return if (partial > 0L) {
            ModelStatus.Paused(partial, spec.expectedSizeBytes)
        } else {
            ModelStatus.NotInstalled(0L)
        }
    }

    fun findReadyModelFile(): File? {
        if (modelFile.exists() && modelFile.length() > 1_000_000L) {
            return modelFile
        }
        val custom = modelsDir.listFiles()
            ?.firstOrNull { it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) && it.length() > 1_000_000L }
        return custom
    }

    fun isMeteredOrCellular(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasWifiOrEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val hasCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        return cm.isActiveNetworkMetered || (hasCellular && !hasWifiOrEthernet)
    }

    fun startOrResumeDownload(allowCellular: Boolean = false) {
        if (activeJob?.isActive == true) return
        val existingPartial = if (partFile.exists()) partFile.length() else 0L
        if (!allowCellular && isMeteredOrCellular()) {
            _status.value = ModelStatus.CellularWarningRequired(
                partialBytes = existingPartial,
                isResume = existingPartial > 0L,
            )
            return
        }

        activeJob = scope.launch {
            runResumableDownload()
        }
    }

    fun scheduleWifiBackgroundDownload() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .setRequiresStorageNotLow(true)
            .build()
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WIFI_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun dismissCellularWarning() {
        val partial = if (partFile.exists()) partFile.length() else 0L
        _status.value = if (partial > 0L) {
            ModelStatus.Paused(partial, spec.expectedSizeBytes)
        } else {
            ModelStatus.NotInstalled(0L)
        }
    }

    fun pauseDownload() {
        activeJob?.cancel()
        activeJob = null
        val partial = if (partFile.exists()) partFile.length() else 0L
        _status.value = if (partial > 0L) {
            ModelStatus.Paused(partial, spec.expectedSizeBytes)
        } else {
            ModelStatus.NotInstalled(0L)
        }
    }

    fun cancelDownload() {
        activeJob?.cancel()
        activeJob = null
        WorkManager.getInstance(context).cancelUniqueWork(WIFI_WORK_NAME)
        if (partFile.exists()) {
            partFile.delete()
        }
        _status.value = ModelStatus.NotInstalled(0L)
    }

    fun deleteInstalledModel() {
        activeJob?.cancel()
        activeJob = null
        modelsDir.listFiles()?.forEach { file ->
            if (file.isFile) file.delete()
        }
        metaPrefs.edit().clear().apply()
        _status.value = ModelStatus.NotInstalled(0L)
    }

    fun importFromUri(uri: Uri) {
        if (activeJob?.isActive == true) return
        activeJob = scope.launch {
            runImport(uri)
        }
    }

    internal suspend fun runResumableDownload(): Boolean = withContext(Dispatchers.IO) {
        modelsDir.mkdirs()
        var existingBytes = if (partFile.exists()) partFile.length() else 0L
        var connection: HttpURLConnection? = null
        try {
            connection = openConnectionWithRedirects(spec.downloadUrl, existingBytes)
            var code = connection.responseCode

            if (code == 416) {
                // Local .part size exceeds or equals remote range; verify or reset
                connection.disconnect()
                val totalOnServer = queryContentLength(spec.downloadUrl)
                if (totalOnServer > 0L && existingBytes == totalOnServer) {
                    return@withContext verifyAndPromotePart(partFile, spec.fileName, strictChecksum = true)
                }
                if (partFile.exists()) partFile.delete()
                existingBytes = 0L
                connection = openConnectionWithRedirects(spec.downloadUrl, 0L)
                code = connection.responseCode
            }

            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                throw IOException("Server returned HTTP $code while downloading model.")
            }

            val append = code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L
            if (!append && existingBytes > 0L) {
                existingBytes = 0L
            }

            val reportedTotal = parseTotalBytes(connection, existingBytes, spec.expectedSizeBytes)
            _status.value = ModelStatus.Downloading(existingBytes, reportedTotal)

            connection.inputStream.use { input ->
                FileOutputStream(partFile, append).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = existingBytes
                    var lastEmitTime = 0L
                    while (isActive) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 200L) {
                            lastEmitTime = now
                            _status.value = ModelStatus.Downloading(downloaded, maxOf(reportedTotal, downloaded))
                        }
                    }
                    output.flush()
                    if (!isActive) {
                        _status.value = ModelStatus.Paused(downloaded, maxOf(reportedTotal, downloaded))
                        return@withContext false
                    }
                    _status.value = ModelStatus.Downloading(downloaded, maxOf(reportedTotal, downloaded))
                }
            }

            return@withContext verifyAndPromotePart(partFile, spec.fileName, strictChecksum = true)
        } catch (ce: CancellationException) {
            val currentBytes = if (partFile.exists()) partFile.length() else 0L
            _status.value = if (currentBytes > 0L) {
                ModelStatus.Paused(currentBytes, spec.expectedSizeBytes)
            } else {
                ModelStatus.NotInstalled(0L)
            }
            throw ce
        } catch (e: Exception) {
            val currentBytes = if (partFile.exists()) partFile.length() else 0L
            _status.value = ModelStatus.NotInstalled(
                partialBytes = currentBytes,
                errorMessage = "Download paused: ${e.message ?: "check Wi-Fi connection"}",
            )
            return@withContext false
        } finally {
            connection?.disconnect()
        }
    }

    private suspend fun runImport(uri: Uri) = withContext(Dispatchers.IO) {
        modelsDir.mkdirs()
        val displayName = resolveFileName(uri) ?: spec.fileName
        if (!displayName.endsWith(".litertlm", ignoreCase = true)) {
            _status.value = ModelStatus.NotInstalled(
                partialBytes = if (partFile.exists()) partFile.length() else 0L,
                errorMessage = "Please choose a .litertlm model bundle.",
            )
            return@withContext
        }

        val targetName = if (displayName.equals(spec.fileName, ignoreCase = true)) {
            spec.fileName
        } else {
            displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        }
        val importPart = File(modelsDir, "$targetName.import.part")
        val reportedSize = resolveFileSize(uri)

        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Could not open selected file.")
            stream.use { input ->
                FileOutputStream(importPart, false).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    var lastEmit = 0L
                    while (isActive) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        copied += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 200L) {
                            lastEmit = now
                            _status.value = ModelStatus.Importing(copied, maxOf(reportedSize, copied), targetName)
                        }
                    }
                    output.flush()
                    if (!isActive) {
                        importPart.delete()
                        _status.value = initialStatus()
                        return@withContext
                    }
                }
            }
            if (importPart.length() < 1_000_000L) {
                importPart.delete()
                throw IOException("Selected .litertlm file appears incomplete or empty.")
            }
            verifyAndPromotePart(importPart, targetName, strictChecksum = false)
        } catch (ce: CancellationException) {
            importPart.delete()
            _status.value = initialStatus()
            throw ce
        } catch (e: Exception) {
            importPart.delete()
            _status.value = ModelStatus.NotInstalled(
                partialBytes = if (partFile.exists()) partFile.length() else 0L,
                errorMessage = "Import failed: ${e.message ?: "unable to read file"}",
            )
        }
    }

    private fun verifyAndPromotePart(
        sourcePart: File,
        finalFileName: String,
        strictChecksum: Boolean,
    ): Boolean {
        val total = sourcePart.length()
        _status.value = ModelStatus.Verifying(0L, total)
        var lastEmit = 0L
        val actualSha = Sha256Verifier.computeSha256(sourcePart) { read ->
            val now = System.currentTimeMillis()
            if (now - lastEmit >= 200L) {
                lastEmit = now
                _status.value = ModelStatus.Verifying(read, total)
            }
        }
        val matchesDefault = Sha256Verifier.verifyHex(actualSha, spec.expectedSha256)
        if (strictChecksum && !matchesDefault) {
            sourcePart.delete()
            _status.value = ModelStatus.NotInstalled(
                partialBytes = 0L,
                errorMessage = "SHA-256 verification failed. Expected ${spec.expectedSha256.take(12)}..., got ${actualSha.take(12)}...",
            )
            return false
        }

        // Clean older model bundles so internal storage holds only the active model
        modelsDir.listFiles()?.forEach { existing ->
            if (existing.isFile && existing != sourcePart && existing.name.endsWith(".litertlm", ignoreCase = true)) {
                existing.delete()
            }
        }

        val destination = File(modelsDir, finalFileName)
        if (destination.exists()) destination.delete()
        if (!sourcePart.renameTo(destination)) {
            sourcePart.copyTo(destination, overwrite = true)
            sourcePart.delete()
        }

        metaPrefs.edit()
            .putString(KEY_SHA256, actualSha)
            .putBoolean(KEY_VERIFIED, matchesDefault)
            .apply()

        _status.value = ModelStatus.Ready(
            modelPath = destination.absolutePath,
            fileName = destination.name,
            sizeBytes = destination.length(),
            sha256 = actualSha,
            checksumVerified = matchesDefault,
        )
        return true
    }

    private fun openConnectionWithRedirects(urlString: String, rangeStart: Long): HttpURLConnection {
        var currentUrl = urlString
        for (hop in 0 until 8) {
            val parsed = URL(currentUrl)
            require(parsed.protocol.equals("https", ignoreCase = true)) {
                "Only HTTPS model URLs are permitted."
            }
            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "IrisLocal/1.0.0-alpha1 (Android)")
                if (rangeStart > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStart-")
                }
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect ($code) without Location header.")
                }
                currentUrl = URL(parsed, location).toString()
                continue
            }
            return conn
        }
        throw IOException("Too many redirects while downloading model.")
    }

    private fun queryContentLength(urlString: String): Long {
        return try {
            val conn = openConnectionWithRedirects(urlString, 0L)
            try {
                conn.contentLengthLong
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun parseTotalBytes(conn: HttpURLConnection, existingBytes: Long, fallback: Long): Long {
        val contentRange = conn.getHeaderField("Content-Range")
        if (!contentRange.isNullOrBlank()) {
            val slashIdx = contentRange.lastIndexOf('/')
            if (slashIdx >= 0) {
                val total = contentRange.substring(slashIdx + 1).trim().toLongOrNull()
                if (total != null && total > 0L) return total
            }
        }
        val contentLength = conn.contentLengthLong
        return if (contentLength > 0L) existingBytes + contentLength else fallback
    }

    private fun resolveFileName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun resolveFileSize(uri: Uri): Long {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) return cursor.getLong(idx)
            }
        }
        return spec.expectedSizeBytes
    }

    companion object {
        private const val KEY_SHA256 = "model_sha256"
        private const val KEY_VERIFIED = "model_verified"
        private const val WIFI_WORK_NAME = "iris_local_gemma4_wifi_download"
    }
}

class ModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val manager = ModelManager(applicationContext)
        return if (manager.runResumableDownload()) {
            Result.success()
        } else {
            Result.retry()
        }
    }
}
