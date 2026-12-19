package com.example.mediacompressor.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Small, sampled previews only. The encoder itself still receives the full-resolution source.
 * Unsupported decoders (notably JPEG XL on many Android builds) are reported without failing a job.
 */
@Composable
fun MediaComparison(inputUri: Uri, outputUri: Uri?, isVideo: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PreviewPanel(
            title = "Original",
            uri = inputUri,
            isVideo = isVideo,
            modifier = Modifier.weight(1f),
        )
        if (outputUri != null) {
            PreviewPanel(
                title = "Exported",
                uri = outputUri,
                isVideo = isVideo,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PreviewPanel(
    title: String,
    uri: Uri,
    isVideo: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmapState = produceState<Bitmap?>(initialValue = null, uri, isVideo) {
        value = withContext(Dispatchers.IO) {
            runCatching { decodePreview(context, uri, isVideo) }.getOrNull()
        }
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Box(
                modifier = Modifier.fillMaxWidth().height(116.dp),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = bitmapState.value
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "$title preview",
                        modifier = Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Text(
                        if (isVideo) "Video preview unavailable" else "Preview unavailable",
                        modifier = Modifier.padding(8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun decodePreview(context: Context, uri: Uri, isVideo: Boolean): Bitmap? {
    if (isVideo) {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(-1L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
            retriever.release()
        }
    }

    return ImageDecoder.decodeBitmap(
        ImageDecoder.createSource(context.contentResolver, uri),
    ) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val longestSide = maxOf(info.size.width, info.size.height)
        // Keep previews around 640 px on their longest edge, independent of original resolution.
        val sampleSize = (longestSide / 640).coerceAtLeast(1)
        decoder.setTargetSampleSize(sampleSize)
    }
}
