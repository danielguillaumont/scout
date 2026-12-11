package io.github.danielguillaumont.scout.scan

import android.content.Context
import android.graphics.Rect
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** One line of text read from a picture, with where it sits in the picture and in [ImageScan.text]. */
data class OcrLine(val start: Int, val end: Int, val box: Rect)

/**
 * What Scout read from a picture. [text] is exactly what the engine checks, so red-flag spans can
 * be mapped back to boxes on the picture through [lines].
 */
data class ImageScan(
    val uri: Uri,
    val text: String,
    val lines: List<OcrLine>,
    val qrValues: List<String>,
    val width: Int,
    val height: Int,
) {
    val isEmpty: Boolean get() = text.isBlank()

    /** Boxes of every line that overlaps one of the given spans. */
    fun boxesFor(spans: List<Pair<Int, Int>>): List<Rect> =
        lines.filter { l -> spans.any { (s, e) -> s < l.end && e > l.start } }.map { it.box }
}

/** Reads text and QR codes from a picture, fully on the phone (bundled ML Kit models). */
object ImageScanner {
    suspend fun scan(context: Context, uri: Uri): ImageScan {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val barcodes = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
        try {
            val result = recognizer.process(image).await()
            val qr = runCatching { barcodes.process(image).await() }.getOrDefault(emptyList())
                .mapNotNull { it.rawValue?.trim() }
                .filter { it.isNotEmpty() }
                .distinct()

            val sb = StringBuilder()
            val lines = mutableListOf<OcrLine>()
            for (block in result.textBlocks) {
                for (line in block.lines) {
                    val box = line.boundingBox ?: continue
                    if (sb.isNotEmpty()) sb.append('\n')
                    val start = sb.length
                    sb.append(line.text)
                    lines += OcrLine(start, sb.length, box)
                }
            }
            for (value in qr) {
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(value)
            }
            return ImageScan(uri, sb.toString(), lines, qr, image.width, image.height)
        } finally {
            recognizer.close()
            barcodes.close()
        }
    }
}

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.resumeWithException(TaskCancelledException()) }
}

/** The user backed out (for example closed the code scanner). Not an error. */
class TaskCancelledException : Exception("Cancelled by the user")
