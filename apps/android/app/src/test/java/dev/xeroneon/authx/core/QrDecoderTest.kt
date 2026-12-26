package dev.xeroneon.authx.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrDecoderTest {

    private fun renderQr(text: String, size: Int = 400): Pair<ByteArray, Int> {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val luminance = ByteArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                luminance[y * size + x] = if (matrix.get(x, y)) 0 else 255.toByte()
            }
        }
        return luminance to size
    }

    @Test
    fun decodesGeneratedOtpauthQr() {
        val payload = "otpauth://totp/GitHub:octocat?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=GitHub"
        val (luminance, size) = renderQr(payload)
        val decoded = QrDecoder.decode(luminance, size, size)
        assertEquals(payload, decoded)
        // And it feeds straight into the parser.
        val params = OtpAuthParser.parse(decoded!!)
        assertEquals("GitHub", params.issuer)
        assertEquals("octocat", params.label)
    }

    @Test
    fun decodesSmallQr() {
        val payload = "otpauth://totp/ACME%20Co:jane@example.com?secret=HXDMVJECJJWSRB3HWIZR4IFUGFTMXBOZ&digits=8"
        val (luminance, size) = renderQr(payload, size = 220)
        assertEquals(payload, QrDecoder.decode(luminance, size, size))
    }

    @Test
    fun returnsNullForBlankOrInvalidInput() {
        assertNull(QrDecoder.decode(ByteArray(400 * 400) { 255.toByte() }, 400, 400))
        assertNull(QrDecoder.decode(ByteArray(10), 0, 0))
        assertNull(QrDecoder.decode(ByteArray(100), 400, 400))
        assertNull(QrDecoder.decode(ByteArray(10), -5, 3))
    }
}
