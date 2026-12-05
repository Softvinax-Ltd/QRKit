package ltd.softvinax.qrkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Reproduces the shape of frames delivered by the Android camera: the QR code occupies only a
 * fraction of a wide landscape image and the frame is rotated relative to the display.
 */
class CameraFrameDecodeTest {

    private fun embedAndDecode(
        text: String,
        frameWidth: Int,
        frameHeight: Int,
        quarterTurns: Int,
    ) {
        val code = QrCodeGenerator.generate(text)
        val scale = 6
        val quietZone = 4
        val codeSide = (code.size + quietZone * 2) * scale
        val offsetX = (frameWidth - codeSide) / 2
        val offsetY = (frameHeight - codeSide) / 2

        val frame = ByteArray(frameWidth * frameHeight) { 0xFF.toByte() }
        for (y in 0 until code.size) {
            for (x in 0 until code.size) {
                if (!code.isDark(x, y)) continue
                for (py in 0 until scale) {
                    val row = offsetY + (quietZone + y) * scale + py
                    for (px in 0 until scale) {
                        val column = offsetX + (quietZone + x) * scale + px
                        frame[row * frameWidth + column] = 0
                    }
                }
            }
        }

        val turns = ((quarterTurns % 4) + 4) % 4
        if (turns == 0) {
            val result = QrCodeDecoder.decodeLuminance(frame, frameWidth, frameHeight)
            assertNotNull(result, "Failed to decode unrotated camera frame")
            assertEquals(text, result.text)
            return
        }

        var current = frame
        var width = frameWidth
        var height = frameHeight
        repeat(turns) {
            val rotated = ByteArray(current.size)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    rotated[x * height + (height - 1 - y)] = current[y * width + x]
                }
            }
            current = rotated
            val previousWidth = width
            width = height
            height = previousWidth
        }
        val result = QrCodeDecoder.decodeLuminance(current, width, height)
        assertNotNull(result, "Failed to decode camera frame rotated by $turns quarter turns")
        assertEquals(text, result.text)
    }

    @Test
    fun landscapeCameraFrameDecodes() {
        embedAndDecode("https://example.com/android-camera-frame", 1280, 720, quarterTurns = 0)
    }

    @Test
    fun sensorRotatedCameraFramesDecode() {
        val text = "Android sensor rotation 90 degrees"
        embedAndDecode(text, 1280, 720, quarterTurns = 1)
    }

    @Test
    fun portraitCameraFrameDecodes() {
        embedAndDecode("Portrait preview frame", 720, 1280, quarterTurns = 0)
    }
}
