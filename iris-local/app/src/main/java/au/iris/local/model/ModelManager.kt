package au.iris.local.model

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference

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

    data class ChecksumMismatchConfirmationRequired(
        val fileName: String,
        val sizeBytes: Long,
        val expectedSha256: String,
        val actualSha256: String,
        val upstreamSha256: String? = null,
    ) : ModelStatus

    data class Ready(
        val modelPath: String,
        val fileName: String,
        val sizeBytes: Long,
        val sha256: String,
        val checksumVerified: Boolean,
        val userConfirmedOverride: Boolean = false,
    ) : ModelStatus
}

class ModelManager(
    private val context: Context,
    val spec: ModelSpec = ModelSpec.GEMMA_4_E2B_IT,
) {
    private data class RedirectConnection(
        val connection: HttpURLConnection,
        val upstreamSha256: String?,
        val upstreamSizeBytes: Long?,
    )

    private data class RemoteMetadata(
        val totalBytes: Long,
        val upstreamSha256: String?,
    )

    internal enum class DownloadOutcome {
        SUCCESS,
        TRANSIENT_FAILURE,
        PERMANENT_FAILURE,
    }

    private class PermanentDownloadException(message: String) : IOException(message)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadMutex = Mutex()
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)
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
            val userConfirmed = !verified && metaPrefs.getBoolean(KEY_USER_CONFIRMED, false)
            return ModelStatus.Ready(
                modelPath = existing.absolutePath,
                fileName = existing.name,
                sizeBytes = existing.length(),
                sha256 = savedSha.ifBlank { "verified-on-setup" },
                checksumVerified = verified,
                userConfirmedOverride = userConfirmed,
            )
        }
        val partial = if (partFile.exists()) partFile.length() else 0L
        if (partial > 0L) {
            val pendingSha = metaPrefs.getString(KEY_PENDING_SHA256, "") ?: ""
            val pendingSize = metaPrefs.getLong(KEY_PENDING_SIZE, -1L)
            if (Sha256Verifier.isValidHex(pendingSha) && pendingSize == partial) {
                val pendingUpstream = metaPrefs.getString(KEY_PENDING_UPSTREAM_SHA256, null)
                return ModelStatus.ChecksumMismatchConfirmationRequired(
                    fileName = spec.fileName,
                    sizeBytes = partial,
                    expectedSha256 = spec.expectedSha256,
                    actualSha256 = pendingSha,
                    upstreamSha256 = pendingUpstream?.takeIf { Sha256Verifier.isValidHex(it) },
                )
            }
            return ModelStatus.Paused(partial, spec.expectedSizeBytes)
        }
        return ModelStatus.NotInstalled(0L)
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
        val jobToCancel = activeJob
        activeJob = null
        jobToCancel?.cancel()
        activeConnection.getAndSet(null)?.disconnect()
        scope.launch {
            jobToCancel?.join()
            downloadMutex.withLock {
                val partial = if (partFile.exists()) partFile.length() else 0L
                _status.value = if (partial > 0L) {
                    ModelStatus.Paused(partial, spec.expectedSizeBytes)
                } else {
                    ModelStatus.NotInstalled(0L)
                }
            }
        }
    }

    fun cancelDownload() {
        WorkManager.getInstance(context).cancelUniqueWork(WIFI_WORK_NAME)
        val jobToCancel = activeJob
        activeJob = null
        jobToCancel?.cancel()
        activeConnection.getAndSet(null)?.disconnect()
        scope.launch {
            jobToCancel?.join()
            downloadMutex.withLock {
                clearPendingMismatchMeta()
                if (partFile.exists()) {
                    partFile.delete()
                }
                _status.value = ModelStatus.NotInstalled(0L)
            }
        }
    }

    fun deleteInstalledModel() {
        WorkManager.getInstance(context).cancelUniqueWork(WIFI_WORK_NAME)
        val jobToCancel = activeJob
        activeJob = null
        jobToCancel?.cancel()
        activeConnection.getAndSet(null)?.disconnect()
        scope.launch {
            jobToCancel?.join()
            downloadMutex.withLock {
                modelsDir.listFiles()?.forEach { file ->
                    if (file.isFile) file.delete()
                }
                metaPrefs.edit().clear().apply()
                _status.value = ModelStatus.NotInstalled(0L)
            }
        }
    }

    fun confirmMismatchedDownload() {
        if (activeJob?.isActive == true) return
        activeJob = scope.launch {
            downloadMutex.withLock {
                try {
                    if (!partFile.exists() || partFile.length() < 1_000_000L) {
                        clearPendingMismatchMeta()
                        _status.value = ModelStatus.NotInstalled(
                            partialBytes = 0L,
                            errorMessage = "Downloaded model file is no longer available. Please download again.",
                        )
                        return@withLock
                    }
                    val partLen = partFile.length()
                    val pendingSha = metaPrefs.getString(KEY_PENDING_SHA256, "") ?: ""
                    val pendingSize = metaPrefs.getLong(KEY_PENDING_SIZE, -1L)
                    val resolvedSha = if (Sha256Verifier.isValidHex(pendingSha) && pendingSize == partLen) {
                        pendingSha
                    } else {
                        _status.value = ModelStatus.Verifying(0L, partLen)
                        var lastEmit = 0L
                        Sha256Verifier.computeSha256(partFile) { read ->
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 200L) {
                                lastEmit = now
                                _status.value = ModelStatus.Verifying(read, partLen)
                            }
                        }
                    }
                    promotePartToReady(
                        sourcePart = partFile,
                        finalFileName = spec.fileName,
                        actualSha = resolvedSha,
                        matchesDefault = false,
                        userConfirmedOverride = true,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    clearPendingMismatchMeta()
                    _status.value = ModelStatus.NotInstalled(
                        partialBytes = if (partFile.exists()) partFile.length() else 0L,
                        errorMessage = "Could not activate downloaded model: ${e.message ?: "storage error"}",
                    )
                }
            }
        }
    }

    fun rejectMismatchedDownload() {
        val jobToCancel = activeJob
        activeJob = null
        jobToCancel?.cancel()
        activeConnection.getAndSet(null)?.disconnect()
        scope.launch {
            jobToCancel?.join()
            downloadMutex.withLock {
                clearPendingMismatchMeta()
                if (partFile.exists()) {
                    partFile.delete()
                }
                _status.value = ModelStatus.NotInstalled(
                    partialBytes = 0L,
                    errorMessage = "Discarded downloaded file whose SHA-256 did not match the pinned checksum.",
                )
            }
        }
    }

    fun importFromUri(uri: Uri) {
        if (activeJob?.isActive == true) return
        activeJob = scope.launch {
            downloadMutex.withLock {
                runImport(uri)
            }
        }
    }

    internal suspend fun runResumableDownload(): DownloadOutcome = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
            modelsDir.mkdirs()
            clearPendingMismatchMeta()
            var existingBytes = if (partFile.exists()) partFile.length() else 0L
            val neededBytes = (spec.expectedSizeBytes - existingBytes).coerceAtLeast(0L) + MIN_FREE_SPACE_BUFFER_BYTES
            val availableBytes = StatFs(modelsDir.absolutePath).availableBytes
            if (availableBytes < neededBytes) {
                val neededMb = (neededBytes / (1024L * 1024L)).coerceAtLeast(1L)
                val availMb = availableBytes / (1024L * 1024L)
                _status.value = ModelStatus.NotInstalled(
                    partialBytes = existingBytes,
                    errorMessage = "Not enough storage space to download model (need ~${neededMb} MB free, only ${availMb} MB available).",
                )
                return@withLock DownloadOutcome.PERMANENT_FAILURE
            }

            var connection: HttpURLConnection? = null
            try {
                var redirect = openConnectionWithRedirects(spec.downloadUrl, existingBytes)
                connection = redirect.connection
                activeConnection.set(connection)
                var code = connection.responseCode

                if (code == 416) {
                    // Local .part size exceeds or equals remote range; verify or reset
                    activeConnection.compareAndSet(connection, null)
                    connection.disconnect()
                    connection = null
                    val upstreamSize = redirect.upstreamSizeBytes
                    val remoteMeta = if (upstreamSize != null && upstreamSize > 0L) {
                        RemoteMetadata(upstreamSize, redirect.upstreamSha256)
                    } else {
                        queryRemoteMetadata(spec.downloadUrl)
                    }
                    if (remoteMeta.totalBytes > 0L && existingBytes == remoteMeta.totalBytes) {
                        val ok = verifyAndPromotePart(
                            sourcePart = partFile,
                            finalFileName = spec.fileName,
                            strictChecksum = true,
                            expectedRemoteSizeBytes = remoteMeta.totalBytes,
                            upstreamSha256 = remoteMeta.upstreamSha256,
                        )
                        return@withLock if (ok) DownloadOutcome.SUCCESS else DownloadOutcome.PERMANENT_FAILURE
                    }
                    if (partFile.exists()) partFile.delete()
                    existingBytes = 0L
                    redirect = openConnectionWithRedirects(spec.downloadUrl, 0L)
                    connection = redirect.connection
                    activeConnection.set(connection)
                    code = connection.responseCode
                }

                if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                    val isPermanentHttp = code in 400..499 && code != 408 && code != 429
                    if (isPermanentHttp) {
                        throw PermanentDownloadException("Server returned HTTP $code while downloading model.")
                    }
                    throw IOException("Server returned HTTP $code while downloading model.")
                }

                val append = code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L
                if (!append && existingBytes > 0L) {
                    existingBytes = 0L
                }

                val exactRemoteTotal = parseExactTotalBytes(connection, existingBytes, redirect.upstreamSizeBytes)
                val reportedTotal = exactRemoteTotal ?: spec.expectedSizeBytes
                _status.value = ModelStatus.Downloading(existingBytes, reportedTotal)

                var finalDownloaded = existingBytes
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
                        finalDownloaded = downloaded
                        if (!isActive) {
                            _status.value = ModelStatus.Paused(downloaded, maxOf(reportedTotal, downloaded))
                            return@withLock DownloadOutcome.TRANSIENT_FAILURE
                        }
                        _status.value = ModelStatus.Downloading(downloaded, maxOf(reportedTotal, downloaded))
                    }
                }

                if (exactRemoteTotal != null && finalDownloaded < exactRemoteTotal) {
                    _status.value = ModelStatus.Paused(finalDownloaded, exactRemoteTotal)
                    return@withLock DownloadOutcome.TRANSIENT_FAILURE
                }

                val verified = verifyAndPromotePart(
                    sourcePart = partFile,
                    finalFileName = spec.fileName,
                    strictChecksum = true,
                    expectedRemoteSizeBytes = exactRemoteTotal,
                    upstreamSha256 = redirect.upstreamSha256,
                )
                return@withLock if (verified) DownloadOutcome.SUCCESS else DownloadOutcome.PERMANENT_FAILURE
            } catch (ce: CancellationException) {
                val currentBytes = if (partFile.exists()) partFile.length() else 0L
                _status.value = if (currentBytes > 0L) {
                    ModelStatus.Paused(currentBytes, spec.expectedSizeBytes)
                } else {
                    ModelStatus.NotInstalled(0L)
                }
                throw ce
            } catch (e: PermanentDownloadException) {
                val currentBytes = if (partFile.exists()) partFile.length() else 0L
                _status.value = ModelStatus.NotInstalled(
                    partialBytes = currentBytes,
                    errorMessage = e.message ?: "Model download failed.",
                )
                return@withLock DownloadOutcome.PERMANENT_FAILURE
            } catch (e: IllegalArgumentException) {
                val currentBytes = if (partFile.exists()) partFile.length() else 0L
                _status.value = ModelStatus.NotInstalled(
                    partialBytes = currentBytes,
                    errorMessage = e.message ?: "Invalid model download URL.",
                )
                return@withLock DownloadOutcome.PERMANENT_FAILURE
            } catch (e: Exception) {
                val currentBytes = if (partFile.exists()) partFile.length() else 0L
                _status.value = ModelStatus.NotInstalled(
                    partialBytes = currentBytes,
                    errorMessage = "Download paused: ${e.message ?: "check Wi-Fi connection"}",
                )
                return@withLock DownloadOutcome.TRANSIENT_FAILURE
            } finally {
                activeConnection.getAndSet(null)?.disconnect()
                connection?.disconnect()
            }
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
        val neededBytes = (if (reportedSize > 0L) reportedSize else spec.expectedSizeBytes) + MIN_FREE_SPACE_BUFFER_BYTES
        val availableBytes = StatFs(modelsDir.absolutePath).availableBytes
        if (availableBytes < neededBytes) {
            val neededMb = (neededBytes / (1024L * 1024L)).coerceAtLeast(1L)
            val availMb = availableBytes / (1024L * 1024L)
            _status.value = ModelStatus.NotInstalled(
                partialBytes = if (partFile.exists()) partFile.length() else 0L,
                errorMessage = "Not enough storage space to import model (need ~${neededMb} MB free, only ${availMb} MB available).",
            )
            return@withContext
        }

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
        expectedRemoteSizeBytes: Long? = null,
        upstreamSha256: String? = null,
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
            val outcome = Sha256Verifier.evaluateDownloadChecksum(
                actualSha256 = actualSha,
                pinnedSha256 = spec.expectedSha256,
                fileSizeBytes = total,
                expectedRemoteSizeBytes = expectedRemoteSizeBytes,
                upstreamSha256 = upstreamSha256,
            )
            if (outcome == ChecksumOutcome.REQUIRES_USER_CONFIRMATION) {
                val editor = metaPrefs.edit()
                    .putString(KEY_PENDING_SHA256, actualSha)
                    .putLong(KEY_PENDING_SIZE, total)
                if (upstreamSha256 != null) {
                    editor.putString(KEY_PENDING_UPSTREAM_SHA256, upstreamSha256)
                } else {
                    editor.remove(KEY_PENDING_UPSTREAM_SHA256)
                }
                editor.apply()

                _status.value = ModelStatus.ChecksumMismatchConfirmationRequired(
                    fileName = finalFileName,
                    sizeBytes = total,
                    expectedSha256 = spec.expectedSha256,
                    actualSha256 = actualSha,
                    upstreamSha256 = upstreamSha256,
                )
                return true
            }
            clearPendingMismatchMeta()
            sourcePart.delete()
            _status.value = ModelStatus.NotInstalled(
                partialBytes = 0L,
                errorMessage = "SHA-256 verification failed. Expected ${spec.expectedSha256.take(12)}..., got ${actualSha.take(12)}...",
            )
            return false
        }

        promotePartToReady(
            sourcePart = sourcePart,
            finalFileName = finalFileName,
            actualSha = actualSha,
            matchesDefault = matchesDefault,
            userConfirmedOverride = false,
        )
        return true
    }

    private fun promotePartToReady(
        sourcePart: File,
        finalFileName: String,
        actualSha: String,
        matchesDefault: Boolean,
        userConfirmedOverride: Boolean,
    ) {
        // Clean older model bundles and stale .part files so internal storage holds only the active model
        modelsDir.listFiles()?.forEach { existing ->
            if (existing.isFile &&
                existing != sourcePart &&
                (existing.name.endsWith(".litertlm", ignoreCase = true) ||
                    existing.name.endsWith(".part", ignoreCase = true))
            ) {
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
            .putBoolean(KEY_USER_CONFIRMED, userConfirmedOverride)
            .remove(KEY_PENDING_SHA256)
            .remove(KEY_PENDING_UPSTREAM_SHA256)
            .remove(KEY_PENDING_SIZE)
            .apply()

        _status.value = ModelStatus.Ready(
            modelPath = destination.absolutePath,
            fileName = destination.name,
            sizeBytes = destination.length(),
            sha256 = actualSha,
            checksumVerified = matchesDefault,
            userConfirmedOverride = userConfirmedOverride,
        )
    }

    private fun clearPendingMismatchMeta() {
        metaPrefs.edit()
            .remove(KEY_PENDING_SHA256)
            .remove(KEY_PENDING_UPSTREAM_SHA256)
            .remove(KEY_PENDING_SIZE)
            .apply()
    }

    private fun openConnectionWithRedirects(urlString: String, rangeStart: Long): RedirectConnection {
        var currentUrl = urlString
        val initialHost = URL(urlString).host
        var upstreamSha256: String? = null
        var upstreamSizeBytes: Long? = null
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
            if (parsed.host.equals(initialHost, ignoreCase = true)) {
                val etagHeader = conn.getHeaderField("X-Linked-ETag") ?: conn.getHeaderField("ETag")
                Sha256Verifier.parseEtagSha256(etagHeader)?.let { upstreamSha256 = it }
                conn.getHeaderField("X-Linked-Size")
                    ?.trim()
                    ?.toLongOrNull()
                    ?.takeIf { it > 0L }
                    ?.let { upstreamSizeBytes = it }
            }
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect ($code) without Location header.")
                }
                currentUrl = URL(parsed, location).toString()
                continue
            }
            return RedirectConnection(
                connection = conn,
                upstreamSha256 = upstreamSha256,
                upstreamSizeBytes = upstreamSizeBytes,
            )
        }
        throw IOException("Too many redirects while downloading model.")
    }

    private fun queryRemoteMetadata(urlString: String): RemoteMetadata {
        return try {
            val result = openConnectionWithRedirects(urlString, 0L)
            try {
                val total = result.upstreamSizeBytes ?: result.connection.contentLengthLong
                RemoteMetadata(
                    totalBytes = total,
                    upstreamSha256 = result.upstreamSha256,
                )
            } finally {
                result.connection.disconnect()
            }
        } catch (_: Exception) {
            RemoteMetadata(totalBytes = -1L, upstreamSha256 = null)
        }
    }

    private fun parseExactTotalBytes(
        conn: HttpURLConnection,
        existingBytes: Long,
        upstreamSizeBytes: Long?,
    ): Long? {
        val contentRange = conn.getHeaderField("Content-Range")
        if (!contentRange.isNullOrBlank()) {
            val slashIdx = contentRange.lastIndexOf('/')
            if (slashIdx >= 0) {
                val total = contentRange.substring(slashIdx + 1).trim().toLongOrNull()
                if (total != null && total > 0L) return total
            }
        }
        val contentLength = conn.contentLengthLong
        if (contentLength > 0L) return existingBytes + contentLength
        return upstreamSizeBytes?.takeIf { it > 0L }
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
        private const val KEY_USER_CONFIRMED = "model_user_confirmed"
        private const val KEY_PENDING_SHA256 = "model_pending_sha256"
        private const val KEY_PENDING_UPSTREAM_SHA256 = "model_pending_upstream_sha256"
        private const val KEY_PENDING_SIZE = "model_pending_size"
        private const val WIFI_WORK_NAME = "iris_local_gemma4_wifi_download"
        private const val MIN_FREE_SPACE_BUFFER_BYTES = 64L * 1024L * 1024L

        @Volatile
        private var instance: ModelManager? = null

        fun getInstance(context: Context): ModelManager {
            return instance ?: synchronized(this) {
                instance ?: ModelManager(context.applicationContext).also { instance = it }
            }
        }
    }
}

class ModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        try {
            setForeground(createForegroundInfo())
        } catch (_: Exception) {
            // Proceed even if foreground promotion is rejected by OS background restrictions
        }
        val manager = ModelManager.getInstance(applicationContext)
        return when (manager.runResumableDownload()) {
            ModelManager.DownloadOutcome.SUCCESS -> Result.success()
            ModelManager.DownloadOutcome.PERMANENT_FAILURE -> Result.failure()
            ModelManager.DownloadOutcome.TRANSIENT_FAILURE -> Result.retry()
        }
    }

    private fun createForegroundInfo(): ForegroundInfo {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Model downloads",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Background download progress for on-device Gemma 4 model weights."
                }
                nm.createNotificationChannel(channel)
            }
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Downloading Gemma 4 E2B")
            .setContentText("Downloading on-device AI model over Wi-Fi…")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "iris_model_download"
        private const val NOTIFICATION_ID = 4001
    }
}
