package au.iris.local.model

import android.content.Context
import android.os.StatFs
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
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference

enum class MoonshineVariant(
    val shortName: String,
    val displayName: String,
    val dirName: String,
    val archiveFileName: String,
    val downloadUrl: String,
    val estimatedArchiveBytes: Long,
    val minRequiredFreeBytes: Long,
    val approxSizeLabel: String,
) {
    BASE_EN(
        shortName = "Moonshine Base EN",
        displayName = "Moonshine Base EN (Recommended)",
        dirName = "moonshine-base-en-int8",
        archiveFileName = "sherpa-onnx-moonshine-base-en-int8.tar.bz2",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-moonshine-base-en-int8.tar.bz2",
        estimatedArchiveBytes = 120_000_000L,
        minRequiredFreeBytes = 450L * 1024L * 1024L,
        approxSizeLabel = "~288 MB",
    ),
    TINY_EN(
        shortName = "Moonshine Tiny EN",
        displayName = "Moonshine Tiny EN (Light)",
        dirName = "moonshine-tiny-en-int8",
        archiveFileName = "sherpa-onnx-moonshine-tiny-en-int8.tar.bz2",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-moonshine-tiny-en-int8.tar.bz2",
        estimatedArchiveBytes = 75_000_000L,
        minRequiredFreeBytes = 250L * 1024L * 1024L,
        approxSizeLabel = "~75 MB",
    ),
}

sealed interface VoiceModelStatus {
    data class NotDownloaded(
        val partialBytes: Long = 0L,
        val errorMessage: String? = null,
    ) : VoiceModelStatus

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : VoiceModelStatus

    data class Extracting(
        val extractedFiles: Int,
        val totalFiles: Int,
    ) : VoiceModelStatus

    data class Ready(
        val modelDir: String,
        val sizeBytes: Long,
        val variant: MoonshineVariant = MoonshineVariant.BASE_EN,
    ) : VoiceModelStatus
}

data class MoonshineModelPaths(
    val preprocessor: File,
    val encoder: File,
    val uncachedDecoder: File,
    val cachedDecoder: File,
    val tokens: File,
)

class VoiceModelManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadMutex = Mutex()
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)
    private var activeJob: Job? = null

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_VOICE, Context.MODE_PRIVATE)
    private val modelsRoot: File = File(context.filesDir, "models").apply { mkdirs() }

    private val _selectedVariant = MutableStateFlow(resolveInitialVariant())
    val selectedVariant: StateFlow<MoonshineVariant> = _selectedVariant.asStateFlow()

    val modelDir: File
        get() = modelDirFor(_selectedVariant.value)

    private fun modelDirFor(variant: MoonshineVariant): File = File(modelsRoot, variant.dirName)
    private fun stagingDirFor(variant: MoonshineVariant): File = File(modelsRoot, "${variant.dirName}.staging")
    private fun archivePartFileFor(variant: MoonshineVariant): File = File(modelsRoot, "${variant.archiveFileName}.part")

    private val _status = MutableStateFlow(initialStatus(_selectedVariant.value))
    val status: StateFlow<VoiceModelStatus> = _status.asStateFlow()

    val isReady: Boolean
        get() = _status.value is VoiceModelStatus.Ready

    private fun resolveInitialVariant(): MoonshineVariant {
        val savedName = prefs.getString(KEY_VOICE_VARIANT, null)
        if (savedName != null) {
            runCatching { MoonshineVariant.valueOf(savedName) }.getOrNull()?.let { return it }
        }
        if (hasRequiredFiles(modelDirFor(MoonshineVariant.BASE_EN))) {
            return MoonshineVariant.BASE_EN
        }
        if (hasRequiredFiles(modelDirFor(MoonshineVariant.TINY_EN))) {
            return MoonshineVariant.TINY_EN
        }
        return MoonshineVariant.BASE_EN
    }

    fun selectVariant(variant: MoonshineVariant) {
        if (variant == _selectedVariant.value) return
        activeJob?.cancel()
        activeConnection.getAndSet(null)?.disconnect()
        val prevStaging = stagingDirFor(_selectedVariant.value)
        if (prevStaging.exists()) {
            prevStaging.deleteRecursively()
        }
        prefs.edit().putString(KEY_VOICE_VARIANT, variant.name).apply()
        _selectedVariant.value = variant
        _status.value = initialStatus(variant)
    }

    fun resolveModelPaths(): MoonshineModelPaths? {
        val active = _selectedVariant.value
        val candidates = listOf(active) + MoonshineVariant.entries.filter { it != active }
        for (variant in candidates) {
            val dir = modelDirFor(variant)
            if (hasRequiredFiles(dir)) {
                return MoonshineModelPaths(
                    preprocessor = File(dir, FILE_PREPROCESS),
                    encoder = File(dir, FILE_ENCODE),
                    uncachedDecoder = File(dir, FILE_UNCACHED_DECODE),
                    cachedDecoder = File(dir, FILE_CACHED_DECODE),
                    tokens = File(dir, FILE_TOKENS),
                )
            }
        }
        return null
    }

    private fun initialStatus(variant: MoonshineVariant): VoiceModelStatus {
        val dir = modelDirFor(variant)
        val part = archivePartFileFor(variant)
        return if (hasRequiredFiles(dir)) {
            VoiceModelStatus.Ready(
                modelDir = dir.absolutePath,
                sizeBytes = directorySizeBytes(dir),
                variant = variant,
            )
        } else {
            val partial = if (part.exists()) part.length() else 0L
            VoiceModelStatus.NotDownloaded(partialBytes = partial)
        }
    }

    fun startDownload() {
        if (_status.value is VoiceModelStatus.Ready ||
            _status.value is VoiceModelStatus.Downloading ||
            _status.value is VoiceModelStatus.Extracting
        ) {
            return
        }
        val variant = _selectedVariant.value
        activeJob?.cancel()
        activeJob = scope.launch {
            downloadMutex.withLock {
                runDownloadAndExtract(variant)
            }
        }
    }

    fun cancelDownload() {
        activeJob?.cancel()
        activeConnection.getAndSet(null)?.disconnect()
        val variant = _selectedVariant.value
        val stagingDir = stagingDirFor(variant)
        val archivePartFile = archivePartFileFor(variant)
        if (stagingDir.exists()) {
            stagingDir.deleteRecursively()
        }
        val partial = if (archivePartFile.exists()) archivePartFile.length() else 0L
        _status.value = VoiceModelStatus.NotDownloaded(partialBytes = partial)
    }

    fun deleteVoiceModel() {
        activeJob?.cancel()
        activeConnection.getAndSet(null)?.disconnect()
        val variant = _selectedVariant.value
        val dir = modelDirFor(variant)
        val stagingDir = stagingDirFor(variant)
        val archivePartFile = archivePartFileFor(variant)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        if (stagingDir.exists()) {
            stagingDir.deleteRecursively()
        }
        if (archivePartFile.exists()) {
            archivePartFile.delete()
        }
        _status.value = VoiceModelStatus.NotDownloaded()
    }

    private suspend fun runDownloadAndExtract(variant: MoonshineVariant) {
        val dir = modelDirFor(variant)
        val stagingDir = stagingDirFor(variant)
        val archivePartFile = archivePartFileFor(variant)
        try {
            val stat = StatFs(modelsRoot.absolutePath)
            if (stat.availableBytes < variant.minRequiredFreeBytes) {
                val neededMb = (variant.minRequiredFreeBytes / (1024L * 1024L)).toInt()
                _status.value = VoiceModelStatus.NotDownloaded(
                    partialBytes = if (archivePartFile.exists()) archivePartFile.length() else 0L,
                    errorMessage = "Not enough free storage (need at least $neededMb MB free).",
                )
                return
            }

            val existingBytes = if (archivePartFile.exists()) archivePartFile.length() else 0L
            _status.value = VoiceModelStatus.Downloading(
                downloadedBytes = existingBytes,
                totalBytes = variant.estimatedArchiveBytes,
            )

            downloadArchiveWithResume(variant, archivePartFile, existingBytes)
            extractArchiveAtomically(variant, archivePartFile, stagingDir, dir)

            archivePartFile.delete()
            _status.value = VoiceModelStatus.Ready(
                modelDir = dir.absolutePath,
                sizeBytes = directorySizeBytes(dir),
                variant = variant,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val partial = if (archivePartFile.exists()) archivePartFile.length() else 0L
            _status.value = VoiceModelStatus.NotDownloaded(
                partialBytes = partial,
                errorMessage = e.message ?: "Could not download the offline voice model.",
            )
        } finally {
            activeConnection.set(null)
        }
    }

    private suspend fun downloadArchiveWithResume(
        variant: MoonshineVariant,
        archivePartFile: File,
        initialExistingBytes: Long,
    ) {
        var existingBytes = initialExistingBytes
        val conn = openHttpsFollowingRedirects(
            urlString = variant.downloadUrl,
            rangeStartBytes = existingBytes,
        )
        activeConnection.set(conn)

        val responseCode = conn.responseCode
        val append = when (responseCode) {
            HttpURLConnection.HTTP_PARTIAL -> true
            HttpURLConnection.HTTP_OK -> {
                existingBytes = 0L
                false
            }
            416 -> {
                // Range not satisfiable: restart cleanly
                conn.disconnect()
                archivePartFile.delete()
                existingBytes = 0L
                val freshConn = openHttpsFollowingRedirects(variant.downloadUrl, 0L)
                activeConnection.set(freshConn)
                if (freshConn.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("Server returned HTTP ${freshConn.responseCode}")
                }
                streamToPartFile(freshConn, variant, archivePartFile, 0L, append = false)
                return
            }
            else -> throw IOException("Download failed with HTTP $responseCode")
        }

        streamToPartFile(conn, variant, archivePartFile, existingBytes, append = append)
    }

    private suspend fun streamToPartFile(
        conn: HttpURLConnection,
        variant: MoonshineVariant,
        archivePartFile: File,
        initialBytes: Long,
        append: Boolean,
    ) {
        val contentLength = conn.contentLengthLong
        val totalBytes = when {
            contentLength > 0L && append -> initialBytes + contentLength
            contentLength > 0L -> contentLength
            else -> variant.estimatedArchiveBytes
        }

        var downloaded = initialBytes
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var lastEmitBytes = downloaded

        conn.inputStream.use { input ->
            FileOutputStream(archivePartFile, append).use { output ->
                while (true) {
                    if (!kotlinx.coroutines.currentCoroutineContext().isActive) {
                        throw CancellationException("Download cancelled")
                    }
                    val read = input.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    if (downloaded - lastEmitBytes >= PROGRESS_EMIT_STEP_BYTES) {
                        lastEmitBytes = downloaded
                        _status.value = VoiceModelStatus.Downloading(
                            downloadedBytes = downloaded,
                            totalBytes = totalBytes,
                        )
                    }
                }
                output.flush()
            }
        }
        _status.value = VoiceModelStatus.Downloading(
            downloadedBytes = downloaded,
            totalBytes = totalBytes,
        )
    }

    private fun extractArchiveAtomically(
        variant: MoonshineVariant,
        archivePartFile: File,
        stagingDir: File,
        targetModelDir: File,
    ) {
        if (stagingDir.exists()) {
            stagingDir.deleteRecursively()
        }
        stagingDir.mkdirs()

        var extractedCount = 0
        _status.value = VoiceModelStatus.Extracting(
            extractedFiles = 0,
            totalFiles = REQUIRED_FILES.size,
        )

        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        FileInputStream(archivePartFile).use { fis ->
            BufferedInputStream(fis).use { bis ->
                BZip2CompressorInputStream(bis).use { bzIn ->
                    TarArchiveInputStream(bzIn).use { tarIn ->
                        var entry = tarIn.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val fileName = File(entry.name).name
                                if (fileName in REQUIRED_FILES) {
                                    val targetFile = File(stagingDir, fileName)
                                    FileOutputStream(targetFile).use { out ->
                                        while (true) {
                                            val read = tarIn.read(buffer)
                                            if (read == -1) break
                                            out.write(buffer, 0, read)
                                        }
                                    }
                                    extractedCount++
                                    _status.value = VoiceModelStatus.Extracting(
                                        extractedFiles = extractedCount,
                                        totalFiles = REQUIRED_FILES.size,
                                    )
                                }
                            }
                            entry = tarIn.nextEntry
                        }
                    }
                }
            }
        }

        if (!hasRequiredFiles(stagingDir)) {
            stagingDir.deleteRecursively()
            throw IOException("Moonshine archive was missing one or more required model files.")
        }

        if (targetModelDir.exists()) {
            targetModelDir.deleteRecursively()
        }
        if (!stagingDir.renameTo(targetModelDir)) {
            throw IOException("Could not move extracted ${variant.displayName} model into place.")
        }
    }

    private fun openHttpsFollowingRedirects(
        urlString: String,
        rangeStartBytes: Long,
    ): HttpURLConnection {
        var currentUrl = urlString
        repeat(MAX_REDIRECTS) {
            require(currentUrl.startsWith("https://")) {
                "Refusing non-HTTPS voice model URL: $currentUrl"
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "IrisLocal/1.0")
                if (rangeStartBytes > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStartBytes-")
                }
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect missing Location header")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects while downloading Moonshine model")
    }

    private fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    companion object {
        const val MOONSHINE_DOWNLOAD_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-moonshine-base-en-int8.tar.bz2"
        const val MODEL_DIR_NAME = "moonshine-base-en-int8"
        const val ARCHIVE_FILE_NAME = "sherpa-onnx-moonshine-base-en-int8.tar.bz2"

        private const val PREFS_VOICE = "iris_voice_prefs"
        private const val KEY_VOICE_VARIANT = "selected_moonshine_variant"

        const val FILE_PREPROCESS = "preprocess.onnx"
        const val FILE_ENCODE = "encode.int8.onnx"
        const val FILE_UNCACHED_DECODE = "uncached_decode.int8.onnx"
        const val FILE_CACHED_DECODE = "cached_decode.int8.onnx"
        const val FILE_TOKENS = "tokens.txt"

        val REQUIRED_FILES: Set<String> = setOf(
            FILE_PREPROCESS,
            FILE_ENCODE,
            FILE_UNCACHED_DECODE,
            FILE_CACHED_DECODE,
            FILE_TOKENS,
        )

        private const val PROGRESS_EMIT_STEP_BYTES = 256 * 1024
        private const val DEFAULT_BUFFER_SIZE = 16 * 1024
        private const val MAX_REDIRECTS = 6

        fun validateMoonshineLayout(presentFileNames: Set<String>): Boolean {
            return REQUIRED_FILES.all { it in presentFileNames }
        }

        fun hasRequiredFiles(dir: File): Boolean {
            if (!dir.exists() || !dir.isDirectory) return false
            val present = dir.listFiles()
                ?.filter { it.isFile && it.length() > 0L }
                ?.map { it.name }
                ?.toSet()
                ?: return false
            return validateMoonshineLayout(present)
        }
    }
}
