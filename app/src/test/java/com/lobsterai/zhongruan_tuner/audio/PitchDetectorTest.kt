package com.lobsterai.zhongruan_tuner.audio

import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PitchDetectorTest {

    private val detector = PitchDetector()

    @Test
    fun frequencyToPitchNameUsesScientificPitchOctaves() {
        assertEquals("A4", detector.frequencyToPitchName(440f))
        assertEquals("C4", detector.frequencyToPitchName(261.63f))
        assertEquals("D4", detector.frequencyToPitchName(293.66f))
        assertEquals("G3", detector.frequencyToPitchName(196.00f))
        assertEquals("D3", detector.frequencyToPitchName(146.83f))
        assertEquals("G2", detector.frequencyToPitchName(98.00f))
    }

    @Test
    fun detectsStandardTuningFrequencies() {
        listOf(98.00f, 146.83f, 196.00f, 293.66f).forEach { expected ->
            val detected = detector.detectFrequency(sineWave(expected))
            assertTrue("Expected $expected Hz but got $detected", detected != null)
            assertTrue(
                "Expected $expected Hz but got $detected",
                abs(detected!! - expected) < 1f
            )
        }
    }

    @Test
    fun rejectsSilence() {
        assertNull(detector.detectFrequency(ShortArray(8192)))
    }

    @Test
    fun rejectsWhiteNoise() {
        val random = Random(12345)
        val noise = ShortArray(8192) {
            ((random.nextFloat() * 2f - 1f) * 0.2f * Short.MAX_VALUE).toInt().toShort()
        }

        assertNull(detector.detectFrequency(noise))
    }

    private fun sineWave(frequency: Float, size: Int = 8192): ShortArray {
        return ShortArray(size) { index ->
            val sample = 0.5 * sin(2.0 * PI * frequency * index / SAMPLE_RATE)
            (sample * Short.MAX_VALUE).toInt().toShort()
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
    }
}
