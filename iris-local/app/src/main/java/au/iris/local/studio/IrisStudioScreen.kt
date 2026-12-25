package au.iris.local.studio

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import au.iris.local.ui.theme.isKitLookActive
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import au.iris.local.ui.theme.IrisThemedButton as Button
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import au.iris.local.ui.theme.IrisThemedSecondaryButton as FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import au.iris.local.ui.PendingStudioGenerativeRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

@Composable
fun IrisStudioScreen(
    originalBitmap: Bitmap?,
    currentBitmap: Bitmap?,
    editSummary: String?,
    selectedPreset: StudioFilterPreset,
    selectedStrength: StyleStrength,
    isProcessing: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    showKeepReview: Boolean,
    stripLocationData: Boolean,
    smartResultTitle: String?,
    smartResult: String?,
    hfZeroGpuSpaceUrl: String,
    hasPollinationsKey: Boolean,
    pendingGenerativeConsent: PendingStudioGenerativeRequest?,
    generativeProgressLabel: String?,
    accessibilityPreviewMode: AccessibilityPreviewMode,
    savedPresets: List<StudioSavedPreset>,
    albumCleanCandidates: List<AlbumCleanCandidate>,
    slideshowSlides: List<StudioSlideshowSlide>,
    onPickPhoto: (Uri) -> Unit,
    onScanDocument: (Uri) -> Unit,
    onAutoEnhance: () -> Unit,
    onCutoutSubject: () -> Unit,
    onBlurBackground: () -> Unit,
    onApplyPrivacyBlur: (RectF) -> Unit,
    onApplyMagicEraser: (RectF) -> Unit,
    onUpscaleAndRestore: () -> Unit,
    onApplyPassportCrop: () -> Unit,
    onCreateCollage: (List<Uri>, Boolean) -> Unit,
    onApplyCardFrame: (StudioCardTemplate, String, String) -> Unit,
    onSelectAccessibilityPreview: (AccessibilityPreviewMode) -> Unit,
    onSavePreset: (String) -> Unit,
    onApplySavedPreset: (StudioSavedPreset) -> Unit,
    onScanAlbumCleanup: (List<Uri>) -> Unit,
    onArchiveCandidate: (AlbumCleanCandidate) -> Unit,
    onDismissAlbumCleanup: () -> Unit,
    onStartSlideshow: (List<Uri>, String) -> Unit,
    onSpeakSlideshowCaption: (String) -> Unit,
    onStopSlideshowSpeech: () -> Unit,
    onCloseSlideshow: () -> Unit,
    onSelectPreset: (StudioFilterPreset, StyleStrength) -> Unit,
    onSelectStrength: (StyleStrength) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetToOriginal: () -> Unit,
    onKeepEdit: () -> Unit,
    onTryAgain: () -> Unit,
    onRunCommand: (String) -> Unit,
    onSmartSuggestion: () -> Unit,
    onDescribeAloud: () -> Unit,
    onDismissSmartResult: () -> Unit,
    onToggleStripLocationData: (Boolean) -> Unit,
    onSaveToStudio: () -> Unit,
    onSharePhoto: ((Uri, String) -> Unit) -> Unit,
    onSaveGenerativeSettings: (String, String) -> Unit,
    onClearPollinationsKey: () -> Unit,
    onRequestGenerative: (String, Boolean) -> Unit,
    onResolveGenerativeConsent: (Boolean, Boolean) -> Unit,
    onCancelGenerativeJob: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenMlPacks: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scrollState = rememberScrollState()

    var sliderPosition by remember { mutableFloatStateOf(0.5f) }
    var showFilmLooks by remember { mutableStateOf(true) }
    var showArtStyles by remember { mutableStateOf(false) }
    var privacyBlurMode by remember { mutableStateOf(false) }
    var magicEraserMode by remember { mutableStateOf(false) }
    var privacyRect by remember { mutableStateOf(RectF(0.30f, 0.25f, 0.70f, 0.55f)) }
    var eraserRect by remember { mutableStateOf(RectF(0.32f, 0.32f, 0.68f, 0.68f)) }
    var commandText by remember { mutableStateOf("") }
    var generativePrompt by remember { mutableStateOf("") }
    var showGenerativeSettings by remember { mutableStateOf(false) }
    var hfUrlDraft by remember(hfZeroGpuSpaceUrl) { mutableStateOf(hfZeroGpuSpaceUrl) }
    var pollinationsKeyDraft by remember { mutableStateOf("") }
    var passportGuideMode by remember { mutableStateOf(false) }
    var showAccessibilityPanel by remember { mutableStateOf(false) }
    var showPresetsPanel by remember { mutableStateOf(false) }
    var showCollageCardPanel by remember { mutableStateOf(false) }
    var presetNameDraft by remember { mutableStateOf("") }
    var selectedCardTemplate by remember { mutableStateOf(StudioCardTemplate.CAPTION_FRAME) }
    var cardTitleDraft by remember { mutableStateOf("") }
    var cardMessageDraft by remember { mutableStateOf("") }
    var slideshowCaptionDraft by remember { mutableStateOf("") }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickPhoto(uri)
            sliderPosition = 0.5f
            privacyBlurMode = false
            magicEraserMode = false
            passportGuideMode = false
        }
    }

    val collageTwoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 2),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onCreateCollage(uris, false)
        }
    }

    val collageFourLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onCreateCollage(uris, true)
        }
    }

    val albumCleanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onScanAlbumCleanup(uris)
        }
    }

    val slideshowLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onStartSlideshow(uris, slideshowCaptionDraft)
        }
    }

    val scanDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pageUri = scanResult?.pages?.firstOrNull()?.imageUri
            if (pageUri != null) {
                onScanDocument(pageUri)
                sliderPosition = 0.5f
                privacyBlurMode = false
                magicEraserMode = false
            } else {
                onShowMessage("No scanned page was returned.")
            }
        }
    }

    val launchDocumentScanner: () -> Unit = {
        val activity = context.findActivity()
        if (activity == null) {
            onShowMessage("Document scanner requires an active screen.")
        } else {
            val options = GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(1)
                .setResultFormats(
                    GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                    GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                )
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
            GmsDocumentScanning.getClient(options)
                .getStartScanIntent(activity)
                .addOnSuccessListener { intentSender ->
                    scanDocumentLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                }
                .addOnFailureListener { err ->
                    onShowMessage(err.message ?: "Could not open the document scanner.")
                }
                .let { }
        }
    }

    val stackKitButtons = isKitLookActive()

    if (pendingGenerativeConsent != null) {
        val serviceName = pendingGenerativeConsent.route.displayName
        val actionLabel = if (pendingGenerativeConsent.isEdit) "photo and instruction" else "text description"
        AlertDialog(
            onDismissRequest = { onResolveGenerativeConsent(false, false) },
            title = { Text("Online Service Consent") },
            text = {
                Text(
                    "To complete this request, your $actionLabel will be sent off this phone to $serviceName. " +
                        "All other Iris Studio edits stay 100% offline.",
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { onResolveGenerativeConsent(true, false) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Allow once")
                    }
                    Button(
                        onClick = { onResolveGenerativeConsent(false, true) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Always allow")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onResolveGenerativeConsent(false, false) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Iris Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Offline, non-destructive photo studio. Originals are never overwritten.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        pickPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(if (currentBitmap == null) "Pick Photo" else "Change Photo")
                }
            }
            OutlinedButton(
                onClick = onOpenMlPacks,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Optional ML Packs & Benchmarks")
            }
        }

        if (generativeProgressLabel != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = generativeProgressLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = onCancelGenerativeJob,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }

        if (slideshowSlides.isNotEmpty()) {
            IrisStudioSlideshowCard(
                slides = slideshowSlides,
                onSpeakCaption = onSpeakSlideshowCaption,
                onStopSpeaking = onStopSlideshowSpeech,
                onClose = onCloseSlideshow,
            )
        }

        if (albumCleanCandidates.isNotEmpty()) {
            AlbumCleanUpReviewCard(
                candidates = albumCleanCandidates,
                onArchiveCandidate = onArchiveCandidate,
                onDismiss = onDismissAlbumCleanup,
            )
        }

        if (originalBitmap == null || currentBitmap == null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Choose a photo or scan a document",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Auto-enhance, erase clutter with Magic Eraser, make collages, check passport framing, or clean up duplicates — all 100% offline on this phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (stackKitButtons) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    pickPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Pick Photo", maxLines = 1, softWrap = false)
                            }
                            FilledTonalButton(
                                onClick = launchDocumentScanner,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Scan Document / Receipt", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    collageTwoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("2-Photo Collage", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    collageFourLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("2×2 Collage", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    albumCleanLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Album Clean-Up", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    slideshowLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Memory Slideshow", maxLines = 1, softWrap = false)
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    pickPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("Pick Photo")
                            }
                            FilledTonalButton(
                                onClick = launchDocumentScanner,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("Scan Document / Receipt")
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    collageTwoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("2-Photo Collage")
                            }
                            OutlinedButton(
                                onClick = {
                                    collageFourLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("2×2 Collage")
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    albumCleanLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("Album Clean-Up")
                            }
                            OutlinedButton(
                                onClick = {
                                    slideshowLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("Memory Slideshow")
                            }
                        }
                    }
                }
            }
            HybridGenerativeStudioCard(
                hasCurrentBitmap = false,
                isProcessing = isProcessing,
                generativePrompt = generativePrompt,
                onPromptChange = { generativePrompt = it },
                showSettings = showGenerativeSettings,
                onToggleSettings = { showGenerativeSettings = !showGenerativeSettings },
                hfUrlDraft = hfUrlDraft,
                onHfUrlChange = { hfUrlDraft = it },
                pollinationsKeyDraft = pollinationsKeyDraft,
                onPollinationsKeyChange = { pollinationsKeyDraft = it },
                hasPollinationsKey = hasPollinationsKey,
                onSaveSettings = {
                    onSaveGenerativeSettings(hfUrlDraft, pollinationsKeyDraft)
                    pollinationsKeyDraft = ""
                },
                onClearPollinationsKey = onClearPollinationsKey,
                onRequestGenerative = onRequestGenerative,
                onOpenInGeminiApp = { promptText ->
                    openInGeminiApp(context, clipboard, promptText, onShowMessage)
                },
            )
            return@Column
        }

        // Before / After Comparison Canvas
        val aspectRatio = (currentBitmap.width.toFloat() / currentBitmap.height.toFloat())
            .coerceIn(0.6f, 1.8f)
        val originalImageBitmap = remember(originalBitmap) { originalBitmap.asImageBitmap() }
        val currentImageBitmap = remember(currentBitmap) { currentBitmap.asImageBitmap() }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.08f))
                        .pointerInput(privacyBlurMode, magicEraserMode) {
                            if (privacyBlurMode) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val cx = (change.position.x / w).coerceIn(0.12f, 0.88f)
                                    val cy = (change.position.y / h).coerceIn(0.12f, 0.88f)
                                    privacyRect = RectF(cx - 0.14f, cy - 0.12f, cx + 0.14f, cy + 0.12f)
                                }
                            } else if (magicEraserMode) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val cx = (change.position.x / w).coerceIn(0.12f, 0.88f)
                                    val cy = (change.position.y / h).coerceIn(0.12f, 0.88f)
                                    eraserRect = RectF(cx - 0.14f, cy - 0.12f, cx + 0.14f, cy + 0.12f)
                                }
                            } else {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    sliderPosition = (change.position.x / w).coerceIn(0f, 1f)
                                }
                            }
                        },
                ) {
                    Image(
                        bitmap = originalImageBitmap,
                        contentDescription = "Original photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Image(
                        bitmap = currentImageBitmap,
                        contentDescription = "Edited photo",
                        contentScale = ContentScale.Fit,
                        colorFilter = StudioAccessibilityPreview.colorFilterFor(accessibilityPreviewMode),
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                clipRect(left = 0f, top = 0f, right = size.width * sliderPosition, bottom = size.height) {
                                    this@drawWithContent.drawContent()
                                }
                            },
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val splitX = size.width * sliderPosition
                        drawLine(
                            color = Color.White,
                            start = Offset(splitX, 0f),
                            end = Offset(splitX, size.height),
                            strokeWidth = 3.dp.toPx(),
                        )
                        if (passportGuideMode) {
                            val targetRatio = 35f / 45f
                            val viewRatio = size.width / size.height.coerceAtLeast(1f)
                            val frameW: Float
                            val frameH: Float
                            if (viewRatio > targetRatio) {
                                frameH = size.height * 0.92f
                                frameW = frameH * targetRatio
                            } else {
                                frameW = size.width * 0.88f
                                frameH = frameW / targetRatio
                            }
                            val fLeft = (size.width - frameW) / 2f
                            val fTop = (size.height - frameH) / 2f
                            drawRect(
                                color = Color(0xFF4FC3F7),
                                topLeft = Offset(fLeft, fTop),
                                size = Size(frameW, frameH),
                                style = Stroke(width = 2.5.dp.toPx()),
                            )
                            // Crown (top ~12% of 45mm) and chin (bottom ~12% -> 32-36mm head height)
                            val crownY = fTop + frameH * 0.11f
                            val chinY = fTop + frameH * 0.85f
                            val eyeY = fTop + frameH * 0.44f
                            drawLine(
                                color = Color(0xFF81C784),
                                start = Offset(fLeft, crownY),
                                end = Offset(fLeft + frameW, crownY),
                                strokeWidth = 1.8.dp.toPx(),
                            )
                            drawLine(
                                color = Color(0xFFFFD54F),
                                start = Offset(fLeft, eyeY),
                                end = Offset(fLeft + frameW, eyeY),
                                strokeWidth = 1.4.dp.toPx(),
                            )
                            drawLine(
                                color = Color(0xFF81C784),
                                start = Offset(fLeft, chinY),
                                end = Offset(fLeft + frameW, chinY),
                                strokeWidth = 1.8.dp.toPx(),
                            )
                        }
                        if (privacyBlurMode) {
                            val rLeft = privacyRect.left * size.width
                            val rTop = privacyRect.top * size.height
                            val rWidth = (privacyRect.right - privacyRect.left) * size.width
                            val rHeight = (privacyRect.bottom - privacyRect.top) * size.height
                            drawRect(
                                color = Color.Yellow.copy(alpha = 0.25f),
                                topLeft = Offset(rLeft, rTop),
                                size = Size(rWidth, rHeight),
                            )
                            drawRect(
                                color = Color.Yellow,
                                topLeft = Offset(rLeft, rTop),
                                size = Size(rWidth, rHeight),
                                style = Stroke(width = 2.5.dp.toPx()),
                            )
                        }
                        if (magicEraserMode) {
                            val rLeft = eraserRect.left * size.width
                            val rTop = eraserRect.top * size.height
                            val rWidth = (eraserRect.right - eraserRect.left) * size.width
                            val rHeight = (eraserRect.bottom - eraserRect.top) * size.height
                            drawRect(
                                color = Color.Cyan.copy(alpha = 0.22f),
                                topLeft = Offset(rLeft, rTop),
                                size = Size(rWidth, rHeight),
                            )
                            drawRect(
                                color = Color.Cyan,
                                topLeft = Offset(rLeft, rTop),
                                size = Size(rWidth, rHeight),
                                style = Stroke(width = 2.5.dp.toPx()),
                            )
                        }
                    }

                    if (isProcessing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Edited", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = sliderPosition,
                        onValueChange = { sliderPosition = it },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = "Before and after comparison slider" },
                    )
                    Text("Original", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // One-sentence "What I changed" banner + Keep / Try again / Different style
        if (!editSummary.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "What I changed: $editSummary",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    if (showKeepReview) {
                        if (stackKitButtons) {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onKeepEdit,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Text("Keep", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = onTryAgain,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Text("Try again", maxLines = 1, softWrap = false)
                                }
                                FilledTonalButton(
                                    onClick = { showFilmLooks = true },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Text("Different style", maxLines = 1, softWrap = false)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onKeepEdit,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                ) {
                                    Text("Keep", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onTryAgain,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                ) {
                                    Text("Try again", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { showFilmLooks = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                ) {
                                    Text("Different style", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Undo / Redo / Back to original
        if (stackKitButtons) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onUndo,
                    enabled = canUndo && !isProcessing,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Undo", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onRedo,
                    enabled = canRedo && !isProcessing,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Redo", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onResetToOriginal,
                    enabled = canUndo && !isProcessing,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Back to original", maxLines = 1, softWrap = false)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onUndo,
                    enabled = canUndo && !isProcessing,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Undo", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRedo,
                    enabled = canRedo && !isProcessing,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Redo", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onResetToOriginal,
                    enabled = canUndo && !isProcessing,
                    modifier = Modifier
                        .weight(1.2f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Back to original", maxLines = 1)
                }
            }
        }

        // Quick action chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = onAutoEnhance,
                enabled = !isProcessing,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Auto-Enhance")
            }
            FilledTonalButton(
                onClick = onCutoutSubject,
                enabled = !isProcessing,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Cut out subject")
            }
            FilledTonalButton(
                onClick = onBlurBackground,
                enabled = !isProcessing,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Blur background")
            }
            FilterChip(
                selected = privacyBlurMode,
                onClick = {
                    privacyBlurMode = !privacyBlurMode
                    if (privacyBlurMode) magicEraserMode = false
                },
                label = { Text("Privacy blur") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilterChip(
                selected = magicEraserMode,
                onClick = {
                    magicEraserMode = !magicEraserMode
                    if (magicEraserMode) privacyBlurMode = false
                },
                label = { Text("Magic Eraser") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilterChip(
                selected = showFilmLooks,
                onClick = { showFilmLooks = !showFilmLooks },
                label = { Text("Film looks") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilterChip(
                selected = showArtStyles,
                onClick = { showArtStyles = !showArtStyles },
                label = { Text("Art styles") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilledTonalButton(
                onClick = launchDocumentScanner,
                enabled = !isProcessing,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Scan Document / Receipt")
            }
            FilledTonalButton(
                onClick = onUpscaleAndRestore,
                enabled = !isProcessing,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Upscale & Restore")
            }
            FilterChip(
                selected = passportGuideMode,
                onClick = { passportGuideMode = !passportGuideMode },
                label = { Text("Passport Guide") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilterChip(
                selected = showAccessibilityPanel,
                onClick = { showAccessibilityPanel = !showAccessibilityPanel },
                label = { Text("Accessibility Preview") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilterChip(
                selected = showPresetsPanel,
                onClick = { showPresetsPanel = !showPresetsPanel },
                label = { Text("My Presets") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilterChip(
                selected = showCollageCardPanel,
                onClick = { showCollageCardPanel = !showCollageCardPanel },
                label = { Text("Collage / Card") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilledTonalButton(
                onClick = {
                    albumCleanLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                enabled = !isProcessing,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Album Clean-Up")
            }
            FilledTonalButton(
                onClick = {
                    slideshowLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                enabled = !isProcessing,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Memory Slideshow")
            }
        }

        if (passportGuideMode) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Australian Passport / ID Framing Guide",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = StudioPassportHelper.DFAT_COMPLIANCE_NOTE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            onApplyPassportCrop()
                            passportGuideMode = false
                        },
                        enabled = !isProcessing,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Crop 35:45 (Unedited)")
                    }
                }
            }
        }

        if (showAccessibilityPanel) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Accessibility Preview (non-destructive)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AccessibilityPreviewMode.entries.forEach { mode ->
                            FilterChip(
                                selected = accessibilityPreviewMode == mode,
                                onClick = { onSelectAccessibilityPreview(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            )
                        }
                    }
                }
            }
        }

        if (showPresetsPanel) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "My Presets (\"My Favourite Look\")",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = presetNameDraft,
                            onValueChange = { presetNameDraft = it },
                            placeholder = { Text("Preset name (e.g. Warm Sunset)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                onSavePreset(presetNameDraft)
                                presetNameDraft = ""
                            },
                            enabled = presetNameDraft.isNotBlank() && !isProcessing,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Text("Save as Preset")
                        }
                    }
                    if (savedPresets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            savedPresets.forEach { saved ->
                                FilledTonalButton(
                                    onClick = { onApplySavedPreset(saved) },
                                    enabled = !isProcessing,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Text(saved.name)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCollageCardPanel) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Collages, Cards & Captioned Frames",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    if (stackKitButtons) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    collageTwoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                enabled = !isProcessing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("2-Photo Collage", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    collageFourLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                enabled = !isProcessing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("2×2 Collage", maxLines = 1, softWrap = false)
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    collageTwoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                enabled = !isProcessing,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("2-Photo Collage")
                            }
                            OutlinedButton(
                                onClick = {
                                    collageFourLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                enabled = !isProcessing,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("2×2 Collage")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StudioCardTemplate.entries.forEach { template ->
                            FilterChip(
                                selected = selectedCardTemplate == template,
                                onClick = { selectedCardTemplate = template },
                                label = { Text(template.label) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = cardTitleDraft,
                        onValueChange = { cardTitleDraft = it },
                        label = { Text("Card title (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = cardMessageDraft,
                        onValueChange = { cardMessageDraft = it },
                        label = { Text("Caption or message (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            onApplyCardFrame(selectedCardTemplate, cardTitleDraft, cardMessageDraft)
                        },
                        enabled = !isProcessing,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Apply Card / Frame")
                    }
                }
            }
        }

        // Offline Gemma 4 smart helpers
        if (stackKitButtons) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onSmartSuggestion,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Smart Suggestion", maxLines = 1, softWrap = false)
                }
                FilledTonalButton(
                    onClick = onDescribeAloud,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Describe Aloud", maxLines = 1, softWrap = false)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onSmartSuggestion,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Smart Suggestion", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onDescribeAloud,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Describe Aloud", maxLines = 1)
                }
            }
        }

        if (!smartResult.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = smartResultTitle ?: "Smart Helper",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = smartResult,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(smartResult))
                                onShowMessage("Copied to clipboard.")
                            },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Text("Copy")
                        }
                        TextButton(
                            onClick = onDismissSmartResult,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }

        if (magicEraserMode) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Drag on the photo to place the eraser box over clutter, bins, or spots.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onApplyMagicEraser(eraserRect)
                            magicEraserMode = false
                        },
                        enabled = !isProcessing,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Erase Area")
                    }
                }
            }
        }

        if (privacyBlurMode) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Drag on the photo to position the blur box over a face or number plate.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onApplyPrivacyBlur(privacyRect)
                            privacyBlurMode = false
                        },
                        enabled = !isProcessing,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Apply Blur")
                    }
                }
            }
        }

        // Film looks & Strength pills
        if (showFilmLooks) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Film looks",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val presets = listOf(
                            StudioFilterPreset.WARM_FILM_35MM,
                            StudioFilterPreset.POLAROID,
                            StudioFilterPreset.NOIR_BW,
                            StudioFilterPreset.SEPIA,
                            StudioFilterPreset.CRISP_HDR,
                            StudioFilterPreset.GENTLE_NATURAL,
                        )
                        presets.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = { onSelectPreset(preset, selectedStrength) },
                                enabled = !isProcessing,
                                label = { Text(preset.label) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Strength:", style = MaterialTheme.typography.labelMedium)
                        StyleStrength.entries.forEach { strength ->
                            FilterChip(
                                selected = selectedStrength == strength,
                                onClick = {
                                    onSelectStrength(strength)
                                    if (selectedPreset != StudioFilterPreset.NONE &&
                                        selectedPreset != StudioFilterPreset.AUTO_ENHANCE
                                    ) {
                                        onSelectPreset(selectedPreset, strength)
                                    }
                                },
                                enabled = !isProcessing,
                                label = { Text(strength.label) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            )
                        }
                    }
                }
            }
        }

        // Art styles & Strength pills
        if (showArtStyles) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Art styles (100% offline)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StudioFilterPreset.entries
                            .filter { it.isArtStyle }
                            .forEach { preset ->
                                FilterChip(
                                    selected = selectedPreset == preset,
                                    onClick = { onSelectPreset(preset, selectedStrength) },
                                    enabled = !isProcessing,
                                    label = { Text(preset.label) },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                )
                            }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Strength:", style = MaterialTheme.typography.labelMedium)
                        StyleStrength.entries.forEach { strength ->
                            FilterChip(
                                selected = selectedStrength == strength,
                                onClick = {
                                    onSelectStrength(strength)
                                    if (selectedPreset.isArtStyle) {
                                        onSelectPreset(selectedPreset, strength)
                                    }
                                },
                                enabled = !isProcessing,
                                label = { Text(strength.label) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            )
                        }
                    }
                }
            }
        }

        // Voice / text command bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                placeholder = { Text("Try \"warm film a little\" or \"blur the background\"") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val cmd = commandText.trim()
                    if (cmd.isNotEmpty()) {
                        onRunCommand(cmd)
                        commandText = ""
                    }
                },
                enabled = commandText.isNotBlank() && !isProcessing,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Apply")
            }
        }

        // Privacy toggle + Save / Share
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(14.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Remove location data (EXIF/GPS)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Saves a new copy in Pictures/Iris Studio without camera location tags.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = stripLocationData,
                        onCheckedChange = onToggleStripLocationData,
                    )
                }

                if (stackKitButtons) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onSaveToStudio,
                            enabled = !isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save to Iris Studio", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                onSharePhoto { uri, mime ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = mime
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Iris Studio photo"))
                                }
                            },
                            enabled = !isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Share", maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onSaveToStudio,
                            enabled = !isProcessing,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Text("Save to Iris Studio")
                        }
                        OutlinedButton(
                            onClick = {
                                onSharePhoto { uri, mime ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = mime
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Iris Studio photo"))
                                }
                            },
                            enabled = !isProcessing,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Text("Share")
                        }
                    }
                }
            }
        }

        HybridGenerativeStudioCard(
            hasCurrentBitmap = true,
            isProcessing = isProcessing,
            generativePrompt = generativePrompt,
            onPromptChange = { generativePrompt = it },
            showSettings = showGenerativeSettings,
            onToggleSettings = { showGenerativeSettings = !showGenerativeSettings },
            hfUrlDraft = hfUrlDraft,
            onHfUrlChange = { hfUrlDraft = it },
            pollinationsKeyDraft = pollinationsKeyDraft,
            onPollinationsKeyChange = { pollinationsKeyDraft = it },
            hasPollinationsKey = hasPollinationsKey,
            onSaveSettings = {
                onSaveGenerativeSettings(hfUrlDraft, pollinationsKeyDraft)
                pollinationsKeyDraft = ""
            },
            onClearPollinationsKey = onClearPollinationsKey,
            onRequestGenerative = onRequestGenerative,
            onOpenInGeminiApp = { promptText ->
                openInGeminiApp(context, clipboard, promptText, onShowMessage)
            },
        )
    }
}

@Composable
private fun HybridGenerativeStudioCard(
    hasCurrentBitmap: Boolean,
    isProcessing: Boolean,
    generativePrompt: String,
    onPromptChange: (String) -> Unit,
    showSettings: Boolean,
    onToggleSettings: () -> Unit,
    hfUrlDraft: String,
    onHfUrlChange: (String) -> Unit,
    pollinationsKeyDraft: String,
    onPollinationsKeyChange: (String) -> Unit,
    hasPollinationsKey: Boolean,
    onSaveSettings: () -> Unit,
    onClearPollinationsKey: () -> Unit,
    onRequestGenerative: (String, Boolean) -> Unit,
    onOpenInGeminiApp: (String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hybrid Generative Studio (optional online)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Uses your own free Hugging Face ZeroGPU Space, Pollinations key, or hands off to the Gemini app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                au.iris.local.ui.theme.IrisThemedSecondaryButton(
                    onClick = onToggleSettings,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(if (showSettings) "Hide setup" else "Setup")
                }
            }

            if (showSettings) {
                OutlinedTextField(
                    value = hfUrlDraft,
                    onValueChange = onHfUrlChange,
                    label = { Text("Hugging Face ZeroGPU Space URL (optional)") },
                    placeholder = { Text("https://your-space.hf.space") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pollinationsKeyDraft,
                    onValueChange = onPollinationsKeyChange,
                    label = {
                        Text(
                            if (hasPollinationsKey) "Pollinations API key (saved — enter to replace)"
                            else "Pollinations API key (optional)",
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isKitLookActive()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onSaveSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Save settings", maxLines = 1, softWrap = false)
                        }
                        if (hasPollinationsKey) {
                            OutlinedButton(
                                onClick = onClearPollinationsKey,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Remove key", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSaveSettings,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Text("Save settings")
                        }
                        if (hasPollinationsKey) {
                            OutlinedButton(
                                onClick = onClearPollinationsKey,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("Remove key")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = generativePrompt,
                onValueChange = onPromptChange,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            label = { Text("Description or edit instruction") },
                placeholder = { Text("e.g. \"A quiet eucalyptus forest at sunrise\" or \"add soft golden light\"") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )

            if (isKitLookActive()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onRequestGenerative(generativePrompt, false) },
                        enabled = generativePrompt.isNotBlank() && !isProcessing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Create from description", maxLines = 1, softWrap = false)
                    }
                    if (hasCurrentBitmap) {
                        FilledTonalButton(
                            onClick = { onRequestGenerative(generativePrompt, true) },
                            enabled = generativePrompt.isNotBlank() && !isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Edit by instruction", maxLines = 1, softWrap = false)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onRequestGenerative(generativePrompt, false) },
                        enabled = generativePrompt.isNotBlank() && !isProcessing,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Create from description", maxLines = 1)
                    }
                    if (hasCurrentBitmap) {
                        FilledTonalButton(
                            onClick = { onRequestGenerative(generativePrompt, true) },
                            enabled = generativePrompt.isNotBlank() && !isProcessing,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Text("Edit by instruction", maxLines = 1)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { onOpenInGeminiApp(generativePrompt) },
                enabled = !isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Open in Gemini app")
            }
        }
    }
}

private fun openInGeminiApp(
    context: Context,
    clipboard: androidx.compose.ui.platform.ClipboardManager,
    promptText: String,
    onShowMessage: (String) -> Unit,
) {
    val trimmed = promptText.trim()
    if (trimmed.isNotEmpty()) {
        clipboard.setText(AnnotatedString(trimmed))
        onShowMessage("Prompt copied to clipboard. Opening Gemini...")
    }
    val launchIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
    if (launchIntent != null) {
        runCatching { context.startActivity(launchIntent) }
            .onSuccess { return }
    }
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(webIntent) }
        .onFailure { onShowMessage("Could not open Gemini app or browser.") }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun AlbumCleanUpReviewCard(
    candidates: List<AlbumCleanCandidate>,
    onArchiveCandidate: (AlbumCleanCandidate) -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Album Clean-Up (${candidates.size} flagged)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text("Dismiss")
                }
            }
            Text(
                text = "Original photos are never deleted. Moving an item logs it safely in Iris Archive.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            candidates.forEach { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.displayLabel, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = item.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onArchiveCandidate(item) },
                            enabled = !item.archived,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Text(if (item.archived) "Archived" else "Move to Iris - Archive log")
                        }
                    }
                }
            }
        }
    }
}
