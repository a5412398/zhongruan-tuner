package com.lobsterai.zhongruan_tuner.model

import org.junit.Assert.assertEquals
import org.junit.Test

class RuanStringTest {

    @Test
    fun standardZhongruanTuningMapsStringsFromHighToLow() {
        assertEquals("D4", RuanString.STRING_1.pitch)
        assertEquals(293.66f, RuanString.STRING_1.frequency, 0.01f)
        assertEquals("G3", RuanString.STRING_2.pitch)
        assertEquals(196.00f, RuanString.STRING_2.frequency, 0.01f)
        assertEquals("D3", RuanString.STRING_3.pitch)
        assertEquals(146.83f, RuanString.STRING_3.frequency, 0.01f)
        assertEquals("G2", RuanString.STRING_4.pitch)
        assertEquals(98.00f, RuanString.STRING_4.frequency, 0.01f)
    }
}
