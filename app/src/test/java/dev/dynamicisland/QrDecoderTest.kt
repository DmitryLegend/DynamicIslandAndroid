package dev.dynamicisland

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrDecoderTest {
    private fun pixels(side: Int, black: (Int, Int) -> Boolean): IntArray =
        IntArray(side * side) { index ->
            val x = index % side
            val y = index / side
            if (black(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }

    @Test
    fun decodesAGeneratedQrCode() {
        val matrix = QRCodeWriter().encode("https://github.com/DmitryLegend/DynamicIslandAndroid", BarcodeFormat.QR_CODE, 240, 240)
        assertEquals(
            "https://github.com/DmitryLegend/DynamicIslandAndroid",
            QrDecoder.decode(pixels(240) { x, y -> matrix.get(x, y) }, 240, 240),
        )
    }

    @Test
    fun returnsNullWhenThereIsNoCode() {
        assertNull(QrDecoder.decode(IntArray(200 * 200) { 0xFF808080.toInt() }, 200, 200))
    }
}
