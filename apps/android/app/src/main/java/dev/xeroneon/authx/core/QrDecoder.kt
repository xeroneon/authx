package dev.xeroneon.authx.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * QR decoder over a raw luminance plane (no Android dependencies, so the camera path's
 * decoding logic is unit-tested on the JVM against generated QR codes).
 */
object QrDecoder {

    private val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
    )

    /** Returns the QR text or null when nothing decodes / the input is invalid. */
    fun decode(luminance: ByteArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0) return null
        if (luminance.size < width * height) return null
        return try {
            val source = PlanarYUVLuminanceSource(luminance, width, height, 0, 0, width, height, false)
            val reader = MultiFormatReader()
            reader.setHints(hints)
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        } catch (e: Exception) {
            null
        }
    }
}
