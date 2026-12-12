package com.github.kr328.clash.presentation.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class LatencyLabelTest {
    @Test fun distinguishesFailedAndMissingMeasurements() {
        fun label(delay: Int) = latencyLabel(delay, "失败", "未测试")
        assertEquals("失败", label(-1))
        assertEquals("未测试", label(0))
        assertEquals("未测试", label(65535))
        assertEquals("25 ms", label(25))
    }
}
