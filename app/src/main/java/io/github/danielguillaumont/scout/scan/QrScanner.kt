package io.github.danielguillaumont.scout.scan

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Google's code scanner: Play services shows the camera, so Scout needs no camera permission.
 * The scanned value is only checked, never opened.
 */
object QrScanner {
    sealed interface Result {
        data class Found(val value: String) : Result
        data object Cancelled : Result
        data class Failed(val error: Throwable) : Result
    }

    suspend fun scan(context: Context): Result {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        return try {
            val code = GmsBarcodeScanning.getClient(context, options).startScan().await()
            code.rawValue?.takeIf { it.isNotBlank() }?.let { Result.Found(it.trim()) } ?: Result.Cancelled
        } catch (e: TaskCancelledException) {
            Result.Cancelled
        } catch (e: Exception) {
            Result.Failed(e)
        }
    }
}
