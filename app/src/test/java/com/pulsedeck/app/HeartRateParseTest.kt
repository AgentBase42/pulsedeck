package com.pulsedeck.app

import com.pulsedeck.app.health.HeartRateMonitor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HeartRateParseTest {
    @Test
    fun `reads 8-bit heart rate`() {
        assertEquals(72, HeartRateMonitor.parseHeartRate(byteArrayOf(0x00, 72)))
    }

    @Test
    fun `reads 16-bit little-endian heart rate`() {
        assertEquals(181, HeartRateMonitor.parseHeartRate(byteArrayOf(0x01, 181.toByte(), 0x00)))
    }

    @Test
    fun `ignores short and implausible packets`() {
        assertNull(HeartRateMonitor.parseHeartRate(byteArrayOf(0x00)))
        assertNull(HeartRateMonitor.parseHeartRate(byteArrayOf(0x00, 0)))
        assertNull(HeartRateMonitor.parseHeartRate(byteArrayOf(0x01, 0x10)))
    }
}
