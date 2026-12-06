package com.hamon.kmp_pocketbase.authui.internal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamon.kmp_pocketbase.authui.api.AppleButtonColor
import com.hamon.kmp_pocketbase.authui.api.AppleButtonText
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppleButtonSpecTest {
    @Test
    fun blackStyleIsBlackWithWhiteContent() {
        val colors = appleButtonColors(AppleButtonColor.Black)
        assertEquals(Color.Black, colors.container)
        assertEquals(Color.White, colors.content)
        assertNull(colors.border)
    }

    @Test
    fun whiteStyleHasNoOutline() {
        val colors = appleButtonColors(AppleButtonColor.White)
        assertEquals(Color.White, colors.container)
        assertEquals(Color.Black, colors.content)
        assertNull(colors.border)
    }

    @Test
    fun whiteOutlineStyleHasBlackOutline() {
        assertEquals(Color.Black, appleButtonColors(AppleButtonColor.WhiteOutline).border)
    }

    @Test
    fun titleIsFortyThreePercentOfHeight() {
        assertTrue(abs(appleTitleFontSize(56.dp).value - 24.08f) < 0.01f)
        assertTrue(abs(appleTitleFontSize(44.dp).value - 18.92f) < 0.01f)
    }

    @Test
    fun heightIsClampedToMinimum() {
        assertEquals(30.dp, appleButtonHeight(20.dp))
        assertEquals(44.dp, appleButtonHeight(44.dp))
    }

    @Test
    fun titleEndMarginIsEightPercentOfWidth() {
        assertEquals(16.dp, appleTitleEndMargin(200.dp))
        assertEquals(140.dp * 0.08f, appleTitleEndMargin(100.dp))
    }

    @Test
    fun labelsUseApprovedTitles() {
        assertEquals("Sign in with Apple", AppleButtonText.SignIn.label)
        assertEquals("Sign up with Apple", AppleButtonText.SignUp.label)
        assertEquals("Continue with Apple", AppleButtonText.Continue.label)
    }
}
