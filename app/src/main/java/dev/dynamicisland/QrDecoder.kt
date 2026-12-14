package dev.dynamicisland

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer

/** Finds a QR code in ARGB pixels. Separate from screen capture so it can be tested on a JVM. */
object QrDecoder {
    fun decode(pixels: IntArray, width: Int, height: Int): String? = try {
        val binary = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        MultiFormatReader().apply {
            setHints(
                mapOf<DecodeHintType, Any>(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true,
                ),
            )
        }.decodeWithState(binary)?.text
    } catch (_: NotFoundException) {
        null
    }
}
