package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.runtime.Composable
import com.hamon.kmp_pocketbase.authui.internal.rememberWebAuthSessionOAuth2Launcher

@Composable
actual fun rememberOAuth2Launcher(): AuthUiOAuth2Launcher = rememberWebAuthSessionOAuth2Launcher()
