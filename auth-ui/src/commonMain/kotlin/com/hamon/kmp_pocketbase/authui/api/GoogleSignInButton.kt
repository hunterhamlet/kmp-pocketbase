package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamon.kmp_pocketbase.authui.internal.GoogleButtonSpec
import com.hamon.kmp_pocketbase.authui.internal.googleButtonColors
import com.hamon.kmp_pocketbase.authui.internal.googleButtonShape
import com.hamon.kmp_pocketbase.authui.internal.resources.Res
import com.hamon.kmp_pocketbase.authui.internal.resources.google_g_logo
import org.jetbrains.compose.resources.painterResource

enum class GoogleButtonType { Standard, Icon }

enum class GoogleButtonTheme { Light, Dark, Neutral }

enum class GoogleButtonShape { Rectangular, Pill }

enum class GoogleButtonText(
    val label: String,
) {
    SignIn("Sign in with Google"),
    SignUp("Sign up with Google"),
    Continue("Continue with Google"),
}

data class GoogleButtonStyle(
    val type: GoogleButtonType = GoogleButtonType.Standard,
    val theme: GoogleButtonTheme = GoogleButtonTheme.Light,
    val shape: GoogleButtonShape = GoogleButtonShape.Rectangular,
    val text: GoogleButtonText = GoogleButtonText.SignIn,
)

@Composable
fun GoogleSignInButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: GoogleButtonStyle = GoogleButtonStyle(),
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val metrics = GoogleButtonSpec.metrics
    val colors = googleButtonColors(style.theme)
    val isIcon = style.type == GoogleButtonType.Icon
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = googleButtonShape(style.shape),
        color = colors.container,
        border = colors.border?.let { BorderStroke(GoogleButtonSpec.borderWidth, it) },
        modifier =
            modifier
                .alpha(if (enabled) 1f else GoogleButtonSpec.DISABLED_ALPHA)
                .then(
                    if (isIcon) {
                        Modifier.size(metrics.height)
                    } else {
                        Modifier.height(metrics.height).defaultMinSize(minWidth = metrics.height)
                    },
                ),
    ) {
        if (isIcon) {
            Box(contentAlignment = Alignment.Center) { GoogleLogo(loading, colors.content) }
        } else {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(PaddingValues(start = metrics.startPadding, end = metrics.endPadding)),
            ) {
                GoogleLogo(loading, colors.content)
                Spacer(Modifier.width(metrics.logoTextGap))
                Text(
                    text = style.text.label,
                    color = colors.content,
                    fontSize = GoogleButtonSpec.fontSize,
                    lineHeight = GoogleButtonSpec.lineHeight,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GoogleLogo(
    loading: Boolean,
    indicatorColor: Color,
) {
    if (loading) {
        CircularProgressIndicator(
            color = indicatorColor,
            modifier = Modifier.size(GoogleButtonSpec.logoSize),
            strokeWidth = 2.dp,
        )
    } else {
        Image(
            painter = painterResource(Res.drawable.google_g_logo),
            contentDescription = "Google",
            modifier = Modifier.size(GoogleButtonSpec.logoSize),
        )
    }
}
