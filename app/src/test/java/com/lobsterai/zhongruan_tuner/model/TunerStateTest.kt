package com.lobsterai.zhongruan_tuner.model

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Test

class TunerStateTest {

    private val state = TunerState()

    @Test
    fun startsWaitingInsteadOfShowingInTune() {
        assertEquals(TunerStatus.WAITING, state.status)
    }

    @Test
    fun calculatesCentsFromFrequencyRatio() {
        assertEquals(0f, state.calculateCents(440f, 440f), 0.001f)
        assertEquals(100f, state.calculateCents(440f * 2f.pow(1f / 12f), 440f), 0.1f)
        assertEquals(-100f, state.calculateCents(440f / 2f.pow(1f / 12f), 440f), 0.1f)
    }

    @Test
    fun appliesFiveCentTolerance() {
        assertEquals(TunerStatus.IN_TUNE, state.getStatusFromCents(5f))
        assertEquals(TunerStatus.TOO_HIGH, state.getStatusFromCents(5.1f))
        assertEquals(TunerStatus.IN_TUNE, state.getStatusFromCents(-5f))
        assertEquals(TunerStatus.TOO_LOW, state.getStatusFromCents(-5.1f))
    }
}
