package io.github.danielguillaumont.scout.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.scan.ImageScan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The screenshot the user shared, with a box around every line that holds a red flag.
 * Decoded at a reduced size: it only needs to fill the phone's width.
 */
@Composable
fun ScreenshotView(scan: ImageScan, spans: List<Pair<Int, Int>>, boxColor: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(scan.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(scan.uri) { bitmap = withContext(Dispatchers.IO) { decode(context, scan.uri, 1080) } }
    val boxes = remember(scan, spans) { scan.boxesFor(spans) }
    val bmp = bitmap ?: return
    val ratio = scan.width.toFloat() / scan.height.coerceAtLeast(1)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .aspectRatio(ratio, matchHeightConstraintsFirst = false)
            .clip(RoundedCornerShape(16.dp)),
    ) {
        Image(bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            // The image is drawn with Fit, so work out its scale and offset inside the box.
            val scale = minOf(size.width / scan.width, size.height / scan.height)
            val dx = (size.width - scan.width * scale) / 2
            val dy = (size.height - scan.height * scale) / 2
            val pad = 4.dp.toPx()
            for (r in boxes) {
                val topLeft = Offset(dx + r.left * scale - pad, dy + r.top * scale - pad)
                val boxSize = Size(r.width() * scale + pad * 2, r.height() * scale + pad * 2)
                drawRoundRect(boxColor.copy(alpha = 0.18f), topLeft, boxSize, CornerRadius(6.dp.toPx()))
                drawRoundRect(boxColor, topLeft, boxSize, CornerRadius(6.dp.toPx()), style = Stroke(2.5.dp.toPx()))
            }
        }
    }
}

private fun decode(context: Context, uri: Uri, maxWidth: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}.getOrNull()
