package com.example

import com.example.hid.HidKeyCodes
import com.example.hid.HidReportDescriptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HidKeyCodesTest {

    @Test
    fun descriptor_hasBalancedCollectionsAndReportIds() {
        val desc = HidReportDescriptor.DESCRIPTOR
        var depth = 0
        var i = 0
        val reportIds = mutableListOf<Int>()
        while (i < desc.size) {
            val item = desc[i].toInt() and 0xFF
            val sizeCode = item and 0x03
            val dataSize = if (sizeCode == 3) 4 else sizeCode
            val tag = item and 0xFC
            if (tag == 0xA0) depth++ // Collection
            if (tag == 0xC0) depth-- // End Collection
            if (tag == 0x84 && dataSize == 1 && i + 1 < desc.size) { // Report ID
                reportIds.add(desc[i + 1].toInt() and 0xFF)
            }
            i += 1 + dataSize
        }
        assertEquals(0, depth)
        assertEquals(listOf(1, 2, 3), reportIds)
    }

    @Test
    fun charToHidKey_mapsAsciiAndShiftedSymbolsCorrectly() {
        assertEquals(0 to HidKeyCodes.KEY_A, HidKeyCodes.charToHidKey('a'))
        assertEquals(HidKeyCodes.MOD_SHIFT to HidKeyCodes.KEY_A, HidKeyCodes.charToHidKey('A'))
        assertEquals(HidKeyCodes.MOD_SHIFT to HidKeyCodes.KEY_1, HidKeyCodes.charToHidKey('!'))
        assertEquals(0 to HidKeyCodes.KEY_ENTER, HidKeyCodes.charToHidKey('\n'))
        assertEquals(0 to HidKeyCodes.KEY_SPACE, HidKeyCodes.charToHidKey(' '))
        assertNotNull(HidKeyCodes.charToHidKey('@'))
    }

    @Test
    fun formatShortcutLabel_rendersComboAndMediaLabels() {
        val combo = HidKeyCodes.formatShortcutLabel(
            HidKeyCodes.MOD_CTRL or HidKeyCodes.MOD_SHIFT,
            HidKeyCodes.KEY_P
        )
        assertEquals("Ctrl + Shift + P", combo)

        val media = HidKeyCodes.formatShortcutLabel(
            0,
            0,
            HidKeyCodes.CONSUMER_PLAY_PAUSE
        )
        assertTrue(media.contains("播放"))
    }
}
