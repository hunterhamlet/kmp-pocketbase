package com.hamon.kmp_pocketbase.authui.internal

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonShape
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonTheme

internal data class GoogleButtonMetrics(
    val height: Dp,
    val startPadding: Dp,
    val logoTextGap: Dp,
    val endPadding: Dp,
)

internal data class GoogleButtonColors(
    val container: Color,
    val border: Color?,
    val content: Color,
)

internal val androidWebGoogleButtonMetrics =
    GoogleButtonMetrics(height = 40.dp, startPadding = 12.dp, logoTextGap = 10.dp, endPadding = 12.dp)

internal val iosGoogleButtonMetrics =
    GoogleButtonMetrics(height = 44.dp, startPadding = 16.dp, logoTextGap = 12.dp, endPadding = 16.dp)

internal expect val platformGoogleButtonMetrics: GoogleButtonMetrics

internal object GoogleButtonSpec {
    val metrics: GoogleButtonMetrics get() = platformGoogleButtonMetrics
    val logoSize = 20.dp
    val cornerRadius = 4.dp
    val borderWidth = 1.dp
    val fontSize = 14.sp
    val lineHeight = 20.sp
    const val DISABLED_ALPHA = 0.38f
}

internal fun googleButtonColors(theme: GoogleButtonTheme): GoogleButtonColors =
    when (theme) {
        GoogleButtonTheme.Light -> GoogleButtonColors(Color(0xFFFFFFFF), Color(0xFF747775), Color(0xFF1F1F1F))
        GoogleButtonTheme.Dark -> GoogleButtonColors(Color(0xFF131314), Color(0xFF8E918F), Color(0xFFE3E3E3))
        GoogleButtonTheme.Neutral -> GoogleButtonColors(Color(0xFFF2F2F2), null, Color(0xFF1F1F1F))
    }

internal fun googleButtonShape(shape: GoogleButtonShape): Shape =
    when (shape) {
        GoogleButtonShape.Rectangular -> RoundedCornerShape(GoogleButtonSpec.cornerRadius)
        GoogleButtonShape.Pill -> RoundedCornerShape(percent = 50)
    }
