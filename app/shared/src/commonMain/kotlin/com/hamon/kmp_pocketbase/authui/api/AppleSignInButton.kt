package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamon.kmp_pocketbase.authui.internal.AppleButtonSpec
import com.hamon.kmp_pocketbase.authui.internal.appleButtonColors
import com.hamon.kmp_pocketbase.authui.internal.appleButtonHeight
import com.hamon.kmp_pocketbase.authui.internal.appleTitleEndMargin
import com.hamon.kmp_pocketbase.authui.internal.appleTitleFontSize
import com.hamon.kmp_pocketbase.authui.internal.icons.AppleLogoLeftAligned
import com.hamon.kmp_pocketbase.authui.internal.icons.AppleLogoOnly

@Composable
fun AppleSignInButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: AppleButtonStyle = AppleButtonStyle(),
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val height = appleButtonHeight(style.height)
    val colors = appleButtonColors(style.color)
    val isIcon = style.type == AppleButtonType.Icon
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(style.cornerRadius),
        color = colors.container,
        border = colors.border?.let { BorderStroke(AppleButtonSpec.borderWidth, it) },
        modifier =
            modifier
                .alpha(if (enabled) 1f else AppleButtonSpec.DISABLED_ALPHA)
                .then(
                    if (isIcon) {
                        Modifier.size(height)
                    } else {
                        Modifier.height(height).defaultMinSize(minWidth = AppleButtonSpec.minWidth)
                    },
                ),
    ) {
        if (isIcon) {
            Box(contentAlignment = Alignment.Center) {
                AppleLogo(AppleLogoOnly, colors.content, height, loading, Modifier.size(height))
            }
        } else {
            BoxWithConstraints(contentAlignment = Alignment.Center) {
                val width = if (constraints.hasBoundedWidth) maxWidth else AppleButtonSpec.minWidth
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = appleTitleEndMargin(width)),
                ) {
                    AppleLogo(
                        logo = AppleLogoLeftAligned,
                        tint = colors.content,
                        buttonHeight = height,
                        loading = loading,
                        modifier = Modifier.height(height).aspectRatio(AppleButtonSpec.LEFT_ALIGNED_LOGO_ASPECT_RATIO),
                    )
                    Text(
                        text = style.text.label,
                        color = colors.content,
                        fontSize = appleTitleFontSize(height),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleLogo(
    logo: ImageVector,
    tint: Color,
    buttonHeight: Dp,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        if (loading) {
            CircularProgressIndicator(
                color = tint,
                strokeWidth = 2.dp,
                modifier = Modifier.size(buttonHeight * AppleButtonSpec.LOADING_INDICATOR_RATIO),
            )
        } else {
            Icon(imageVector = logo, contentDescription = "Apple", tint = tint)
        }
    }
}
