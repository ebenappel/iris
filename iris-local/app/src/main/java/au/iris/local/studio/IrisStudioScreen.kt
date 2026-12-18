package au.iris.local.studio

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
    onPickPhoto: (Uri) -> Unit,
    onAutoEnhance: () -> Unit,
    onCutoutSubject: () -> Unit,
    onBlurBackground: () -> Unit,
    onApplyPrivacyBlur: (RectF) -> Unit,
    onSelectPreset: (StudioFilterPreset, StyleStrength) -> Unit,
    onSelectStrength: (StyleStrength) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetToOriginal: () -> Unit,
    onKeepEdit: () -> Unit,
    onTryAgain: () -> Unit,
    onRunCommand: (String) -> Unit,
    onToggleStripLocationData: (Boolean) -> Unit,
    onSaveToStudio: () -> Unit,
    onSharePhoto: ((Uri, String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var sliderPosition by remember { mutableFloatStateOf(0.5f) }
    var showFilmLooks by remember { mutableStateOf(true) }
    var privacyBlurMode by remember { mutableStateOf(false) }
    var privacyRect by remember { mutableStateOf(RectF(0.30f, 0.25f, 0.70f, 0.55f)) }
    var commandText by remember { mutableStateOf("") }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickPhoto(uri)
            sliderPosition = 0.5f
            privacyBlurMode = false
        }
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
                        text = "Choose a photo to begin",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Auto-enhance, apply gentle 35mm film looks, blur backgrounds, or hide faces and number plates — all 100% offline on this phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                }
            }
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
                        .pointerInput(privacyBlurMode) {
                            if (privacyBlurMode) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val cx = (change.position.x / w).coerceIn(0.12f, 0.88f)
                                    val cy = (change.position.y / h).coerceIn(0.12f, 0.88f)
                                    privacyRect = RectF(cx - 0.14f, cy - 0.12f, cx + 0.14f, cy + 0.12f)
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

        // Undo / Redo / Back to original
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
                onClick = { privacyBlurMode = !privacyBlurMode },
                label = { Text("Privacy blur") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
            FilterChip(
                selected = showFilmLooks,
                onClick = { showFilmLooks = !showFilmLooks },
                label = { Text("Film looks") },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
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
}
