package com.godam.tm.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationTest {
    @Test fun helpPageRestoresFromSavedStack() {
        assertEquals(Page.Help, Page.decode(Page.Help.encode()))
    }
}
