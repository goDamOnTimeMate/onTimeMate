package com.godam.tm.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MateSelectionTest {
    @Test fun `selection index wraps in both directions`() {
        assertEquals(0, mateIndex(0f))
        assertEquals(1, mateIndex(1f))
        assertEquals(2, mateIndex(2f))
        assertEquals(0, mateIndex(3f))
        assertEquals(2, mateIndex(-1f))
        assertEquals(1, mateIndex(-2f))
    }

    @Test fun `selection follows the nearest carousel position`() {
        assertEquals(0, mateIndex(0.49f))
        assertEquals(1, mateIndex(0.51f))
        assertEquals(0, mateIndex(3.2f))
    }
}
