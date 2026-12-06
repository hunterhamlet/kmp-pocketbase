package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppleButtonColor { Black, White, WhiteOutline }

enum class AppleButtonType { Standard, Icon }

enum class AppleButtonText(
    val label: String,
) {
    SignIn("Sign in with Apple"),
    SignUp("Sign up with Apple"),
    Continue("Continue with Apple"),
}

data class AppleButtonStyle(
    val color: AppleButtonColor = AppleButtonColor.Black,
    val type: AppleButtonType = AppleButtonType.Standard,
    val text: AppleButtonText = AppleButtonText.SignIn,
    val height: Dp = 44.dp,
    val cornerRadius: Dp = 6.dp,
)
