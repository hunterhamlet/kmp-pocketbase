package com.hamon.kmp_pocketbase.authui.internal

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonShape
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonText
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GoogleButtonSpecTest {
    @Test
    fun lightThemeMatchesBrandingGuidelines() {
        val colors = googleButtonColors(GoogleButtonTheme.Light)
        assertEquals(Color(0xFFFFFFFF), colors.container)
        assertEquals(Color(0xFF747775), colors.border)
        assertEquals(Color(0xFF1F1F1F), colors.content)
    }

    @Test
    fun darkThemeMatchesBrandingGuidelines() {
        val colors = googleButtonColors(GoogleButtonTheme.Dark)
        assertEquals(Color(0xFF131314), colors.container)
        assertEquals(Color(0xFF8E918F), colors.border)
        assertEquals(Color(0xFFE3E3E3), colors.content)
    }

    @Test
    fun neutralThemeHasNoBorder() {
        val colors = googleButtonColors(GoogleButtonTheme.Neutral)
        assertEquals(Color(0xFFF2F2F2), colors.container)
        assertNull(colors.border)
        assertEquals(Color(0xFF1F1F1F), colors.content)
    }

    @Test
    fun androidWebMetricsMatchSpec() {
        assertEquals(GoogleButtonMetrics(40.dp, 12.dp, 10.dp, 12.dp), androidWebGoogleButtonMetrics)
    }

    @Test
    fun iosMetricsMatchSpec() {
        assertEquals(GoogleButtonMetrics(44.dp, 16.dp, 12.dp, 16.dp), iosGoogleButtonMetrics)
    }

    @Test
    fun typographyAndLogoMatchSpec() {
        assertEquals(20.dp, GoogleButtonSpec.logoSize)
        assertEquals(14.sp, GoogleButtonSpec.fontSize)
        assertEquals(20.sp, GoogleButtonSpec.lineHeight)
    }

    @Test
    fun shapesMatchSpec() {
        assertEquals(RoundedCornerShape(4.dp), googleButtonShape(GoogleButtonShape.Rectangular))
        assertEquals(RoundedCornerShape(percent = 50), googleButtonShape(GoogleButtonShape.Pill))
    }

    @Test
    fun labelsUseApprovedTexts() {
        assertEquals("Sign in with Google", GoogleButtonText.SignIn.label)
        assertEquals("Sign up with Google", GoogleButtonText.SignUp.label)
        assertEquals("Continue with Google", GoogleButtonText.Continue.label)
    }
}
