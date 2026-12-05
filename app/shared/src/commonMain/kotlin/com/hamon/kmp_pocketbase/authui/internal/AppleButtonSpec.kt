package com.hamon.kmp_pocketbase.authui.internal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamon.kmp_pocketbase.authui.api.AppleButtonColor

internal data class AppleButtonColors(
    val container: Color,
    val content: Color,
    val border: Color?,
)

internal object AppleButtonSpec {
    val minHeight = 30.dp
    val minWidth = 140.dp
    val borderWidth = 1.dp
    const val TITLE_TO_HEIGHT_RATIO = 0.43f
    const val TITLE_END_MARGIN_RATIO = 0.08f
    const val LEFT_ALIGNED_LOGO_ASPECT_RATIO = 31f / 44f
    const val LOADING_INDICATOR_RATIO = 0.4f
    const val DISABLED_ALPHA = 0.38f
}

internal fun appleButtonColors(color: AppleButtonColor): AppleButtonColors =
    when (color) {
        AppleButtonColor.Black -> AppleButtonColors(Color.Black, Color.White, null)
        AppleButtonColor.White -> AppleButtonColors(Color.White, Color.Black, null)
        AppleButtonColor.WhiteOutline -> AppleButtonColors(Color.White, Color.Black, Color.Black)
    }

internal fun appleButtonHeight(requested: Dp): Dp = maxOf(requested, AppleButtonSpec.minHeight)

internal fun appleTitleFontSize(height: Dp): TextUnit =
    (
        appleButtonHeight(height).value *
            AppleButtonSpec.TITLE_TO_HEIGHT_RATIO
    ).sp

internal fun appleTitleEndMargin(width: Dp): Dp =
    maxOf(width, AppleButtonSpec.minWidth) * AppleButtonSpec.TITLE_END_MARGIN_RATIO
