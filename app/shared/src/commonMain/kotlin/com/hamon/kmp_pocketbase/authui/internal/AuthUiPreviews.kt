package com.hamon.kmp_pocketbase.authui.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hamon.kmp_pocketbase.authui.api.AppleButtonColor
import com.hamon.kmp_pocketbase.authui.api.AppleButtonStyle
import com.hamon.kmp_pocketbase.authui.api.AppleButtonText
import com.hamon.kmp_pocketbase.authui.api.AppleButtonType
import com.hamon.kmp_pocketbase.authui.api.AppleSignInButton
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonShape
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonStyle
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonText
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonTheme
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonType
import com.hamon.kmp_pocketbase.authui.api.GoogleSignInButton
import com.hamon.kmp_pocketbase.authui.api.OtpCodeInput
import com.hamon.kmp_pocketbase.authui.api.OtpLength

@Preview
@Composable
internal fun GoogleSignInButtonsPreview() {
    MaterialTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                GoogleButtonTheme.entries.forEach { theme ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GoogleSignInButton(onClick = {}, style = GoogleButtonStyle(theme = theme))
                        GoogleSignInButton(
                            onClick = {},
                            style = GoogleButtonStyle(type = GoogleButtonType.Icon, theme = theme),
                        )
                        GoogleSignInButton(
                            onClick = {},
                            style =
                                GoogleButtonStyle(
                                    type = GoogleButtonType.Icon,
                                    theme = theme,
                                    shape = GoogleButtonShape.Pill,
                                ),
                        )
                    }
                }
                GoogleSignInButton(
                    onClick = {},
                    style = GoogleButtonStyle(shape = GoogleButtonShape.Pill, text = GoogleButtonText.Continue),
                )
                GoogleSignInButton(onClick = {}, loading = true)
                GoogleSignInButton(onClick = {}, enabled = false)
            }
        }
    }
}

@Preview
@Composable
internal fun AppleSignInButtonsPreview() {
    MaterialTheme {
        Surface(color = Color(0xFFE0E0E0)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                AppleButtonColor.entries.forEach { color ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppleSignInButton(onClick = {}, style = AppleButtonStyle(color = color))
                        AppleSignInButton(
                            onClick = {},
                            style = AppleButtonStyle(color = color, type = AppleButtonType.Icon),
                        )
                    }
                }
                AppleSignInButton(
                    onClick = {},
                    style = AppleButtonStyle(text = AppleButtonText.Continue, height = 56.dp, cornerRadius = 28.dp),
                )
                AppleSignInButton(onClick = {}, loading = true)
                AppleSignInButton(onClick = {}, enabled = false)
            }
        }
    }
}

@Preview
@Composable
internal fun OtpCodeInputPreview() {
    MaterialTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(16.dp)) {
                OtpCodeInput(code = "", onCodeChange = {}, onComplete = {})
                OtpCodeInput(code = "1234", onCodeChange = {}, onComplete = {})
                OtpCodeInput(code = "1234", onCodeChange = {}, onComplete = {}, masked = true)
                OtpCodeInput(code = "123456", onCodeChange = {}, onComplete = {}, length = OtpLength.Six)
                OtpCodeInput(
                    code = "123456",
                    onCodeChange = {},
                    onComplete = {},
                    length = OtpLength.Six,
                    isError = true,
                )
            }
        }
    }
}
