package au.iris.local.studio

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import au.iris.local.ui.theme.isKitLookActive
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import au.iris.local.ui.theme.IrisThemedButton as Button
import au.iris.local.ui.theme.IrisThemedCard as Card
import androidx.compose.material3.CardDefaults
import au.iris.local.ui.theme.IrisThemedSecondaryButton as FilledTonalButton
import androidx.compose.material3.MaterialTheme
import au.iris.local.ui.theme.IrisThemedSecondaryButton as OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

data class StudioSlideshowSlide(
    val bitmap: Bitmap,
    val caption: String = "",
)

@Composable
fun IrisStudioSlideshowCard(
    slides: List<StudioSlideshowSlide>,
    onSpeakCaption: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onClose: () -> Unit,
) {
    if (slides.isEmpty()) return

    var currentIndex by remember(slides) { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var zoomedIn by remember { mutableStateOf(false) }

    val safeIndex = currentIndex.coerceIn(0, slides.lastIndex)
    val slide = slides[safeIndex]
    val imageBitmap = remember(slide.bitmap) { slide.bitmap.asImageBitmap() }

    val scale by animateFloatAsState(
        targetValue = if (zoomedIn) 1.09f else 1.0f,
        animationSpec = tween(durationMillis = 5200, easing = LinearEasing),
        label = "slideshow_ken_burns_scale",
    )
    val panX by animateFloatAsState(
        targetValue = if (zoomedIn) -18f else 14f,
        animationSpec = tween(durationMillis = 5200, easing = LinearEasing),
        label = "slideshow_ken_burns_pan",
    )

    LaunchedEffect(safeIndex, isPlaying) {
        zoomedIn = !zoomedIn
        val caption = slide.caption.trim()
        if (isPlaying && caption.isNotEmpty()) {
            onSpeakCaption(caption)
        }
        if (isPlaying && slides.size > 1) {
            delay(5500L)
            currentIndex = (safeIndex + 1) % slides.size
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onStopSpeaking()
        }
    }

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
            Text(
                text = "Memory Slideshow (${safeIndex + 1} of ${slides.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = slide.caption.ifBlank { "Memory slideshow photo ${safeIndex + 1}" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = panX
                        },
                )
            }

            if (slide.caption.isNotBlank()) {
                Text(
                    text = slide.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isKitLookActive()) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            isPlaying = !isPlaying
                            if (!isPlaying) {
                                onStopSpeaking()
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(if (isPlaying) "Pause" else "Play", maxLines = 1, softWrap = false)
                    }
                    FilledTonalButton(
                        onClick = {
                            currentIndex = (safeIndex + 1) % slides.size
                        },
                        enabled = slides.size > 1,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Next", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = {
                            onStopSpeaking()
                            onClose()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Close", maxLines = 1, softWrap = false)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            isPlaying = !isPlaying
                            if (!isPlaying) {
                                onStopSpeaking()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text(if (isPlaying) "Pause" else "Play")
                    }
                    FilledTonalButton(
                        onClick = {
                            currentIndex = (safeIndex + 1) % slides.size
                        },
                        enabled = slides.size > 1,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Next")
                    }
                    OutlinedButton(
                        onClick = {
                            onStopSpeaking()
                            onClose()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
