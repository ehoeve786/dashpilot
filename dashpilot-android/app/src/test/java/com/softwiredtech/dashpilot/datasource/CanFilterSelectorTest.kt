package com.softwiredtech.dashpilot.datasource

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CanFilterSelectorTest {
    private val full = byteArrayOf(0, 2, 1, 0, 0, 0, 2, 0, 0, 0)
    private val small = byteArrayOf(0, 1, 1, 0, 0, 0)

    @Test fun onScreenWritesTheFullFilterOnce() {
        val s = CanFilterSelector()
        assertArrayEquals(full, s.setFilters(full, small))
        assertNull(s.setBackground(false))
    }

    @Test fun backgroundSwitchesToTheSubsetAndBack() {
        val s = CanFilterSelector()
        s.setFilters(full, small)
        val bg = s.setBackground(true)
        assertArrayEquals(small, bg)
        assertTrue(s.isBackgroundPayload(bg!!))
        assertNull(s.setBackground(true))
        val fg = s.setBackground(false)
        assertArrayEquals(full, fg)
        assertFalse(s.isBackgroundPayload(fg!!))
    }

    @Test fun noBackgroundSubsetKeepsTheFullFilter() {
        val s = CanFilterSelector()
        s.setFilters(full, ByteArray(0))
        assertArrayEquals(full, s.setBackground(true))
    }

    @Test fun nothingToWriteBeforeAFilterOrWithAnEmptyOne() {
        val s = CanFilterSelector()
        assertNull(s.setBackground(true))
        assertNull(s.setFilters(ByteArray(0), small))
        assertTrue(s.background)
    }
}
