package com.pulsedeck.app

import com.pulsedeck.app.session.VoiceInfo
import com.pulsedeck.app.session.VoiceLabels
import kotlin.test.Test
import kotlin.test.assertEquals

class VoiceLabelsTest {
    @Test
    fun `numbers voices per country with offline ones first`() {
        val labels = VoiceLabels.label(
            listOf(
                VoiceInfo("en-us-x-net", "United States", needsInternet = true, highQuality = true),
                VoiceInfo("en-gb-x-a", "United Kingdom", needsInternet = false, highQuality = false),
                VoiceInfo("en-us-x-local", "United States", needsInternet = false, highQuality = true),
            ),
        )
        assertEquals(
            listOf("United Kingdom · Voice 1", "United States · Voice 1", "United States · Voice 2"),
            labels.map { it.label },
        )
        assertEquals("en-us-x-local", labels[1].name)
        assertEquals("High quality · Needs internet", labels[2].detail)
        assertEquals("Works offline", labels[0].detail)
    }

    @Test
    fun `drops duplicate engine names`() {
        val v = VoiceInfo("x", "", needsInternet = false, highQuality = false)
        assertEquals(listOf("Voice 1"), VoiceLabels.label(listOf(v, v)).map { it.label })
    }
}
