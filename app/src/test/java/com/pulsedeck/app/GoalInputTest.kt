package com.pulsedeck.app

import com.pulsedeck.app.ui.builder.formatGoal
import com.pulsedeck.app.ui.builder.parseGoal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GoalInputTest {
    @Test
    fun `reads dot and comma decimals`() {
        assertEquals(4.25, parseGoal("4.25"))
        assertEquals(4.25, parseGoal(" 4,25 "))
        assertEquals(13.1, parseGoal("13.1"))
    }

    @Test
    fun `rejects empty, zero and huge values`() {
        assertNull(parseGoal(""))
        assertNull(parseGoal("0"))
        assertNull(parseGoal("501"))
        assertNull(parseGoal("1.2.3"))
    }

    @Test
    fun `formats without trailing zeros`() {
        assertEquals("5", formatGoal(5.0))
        assertEquals("3.5", formatGoal(3.5))
        assertEquals("4.25", formatGoal(4.25))
        assertEquals("3.11", formatGoal(5_000 / 1_609.344))
    }
}
