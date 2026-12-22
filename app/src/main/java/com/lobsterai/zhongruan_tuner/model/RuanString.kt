package com.lobsterai.zhongruan_tuner.model

/**
 * 中阮琴弦定义
 * 常用标准定弦：G2-D3-G3-D4 (从低到高：4-3-2-1)
 */
enum class RuanString(
    val id: Int,
    val stringName: String,
    val pitch: String,
    val frequency: Float,
    val displayName: String
) {
    STRING_1(1, "D", "D4", 293.66f, "D"),
    STRING_2(2, "G", "G3", 196.00f, "G"),
    STRING_3(3, "D", "D3", 146.83f, "D"),
    STRING_4(4, "G", "G2", 98.00f, "G");

    companion object {
        fun fromFrequency(frequency: Float): RuanString {
            return entries.minBy { kotlin.math.abs(it.frequency - frequency) }
        }
    }
}
