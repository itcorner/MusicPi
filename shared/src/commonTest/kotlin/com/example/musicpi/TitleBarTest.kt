package com.example.musicpi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The title bar's rules, in dp (one pixel per dp): System off is 48 wide, Arrange and Settings 96 together. */
class TitleBarTest {
    private val spacing = TITLE_BAR_SPACING_DP

    private fun place(width: Int, title: Int = 66, badge: Int? = null, center: Int? = 48, actions: Int = 96) =
        titleBarPlacement(width, title, badge, center, actions, spacing)

    @Test
    fun systemOffSitsInTheMiddleOfTheScreenWhenThereIsRoom() {
        val placement = place(width = 411, badge = 64)
        assertTrue(placement.badgeInline)
        assertEquals((411 - 48) / 2, placement.centerX)
    }

    @Test
    fun tooCloseToTheTitleItMovesToTheMiddleOfTheFreeSpace() {
        // Title and label end at 16 + 66 + 12 + 64 = 158; the middle (156) would touch them.
        val placement = place(width = 360, badge = 64)
        val titleEnd = 158
        val iconsStart = 360 - 4 - 96
        assertTrue(placement.badgeInline)
        assertEquals((titleEnd + iconsStart - 48) / 2, placement.centerX)
        assertTrue(placement.centerX!! >= titleEnd + 16 && placement.centerX!! + 48 <= iconsStart - 16)
    }

    @Test
    fun withoutTheLabelTheSamePhoneHasRoomInTheMiddle() {
        assertEquals((360 - 48) / 2, place(width = 360).centerX)
    }

    @Test
    fun onlyTheLabelMovesBelowWhenEvenThatIsTooTight() {
        // Large text: a wider title and label.
        val placement = place(width = 320, title = 86, badge = 84)
        assertFalse(placement.badgeInline)
        // System off then counts only the title.
        assertEquals((320 - 48) / 2, placement.centerX)
    }

    @Test
    fun theRadioHasNoSystemOff() {
        val placement = place(width = 360, badge = 64, center = null, actions = 48)
        assertTrue(placement.badgeInline)
        assertNull(placement.centerX)
    }
}
