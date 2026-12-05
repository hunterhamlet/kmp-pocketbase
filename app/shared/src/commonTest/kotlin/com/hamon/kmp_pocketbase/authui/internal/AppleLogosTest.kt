package com.hamon.kmp_pocketbase.authui.internal

import com.hamon.kmp_pocketbase.authui.internal.icons.AppleLogoLeftAligned
import com.hamon.kmp_pocketbase.authui.internal.icons.AppleLogoOnly
import kotlin.test.Test
import kotlin.test.assertEquals

class AppleLogosTest {
    @Test
    fun leftAlignedLogoKeepsOfficialArtworkProportions() {
        assertEquals(31f, AppleLogoLeftAligned.viewportWidth)
        assertEquals(44f, AppleLogoLeftAligned.viewportHeight)
        assertEquals(31.0 / 44.0, AppleButtonSpec.LEFT_ALIGNED_LOGO_ASPECT_RATIO.toDouble(), 1e-6)
    }

    @Test
    fun logoOnlyIsSquare() {
        assertEquals(AppleLogoOnly.viewportWidth, AppleLogoOnly.viewportHeight)
    }
}
