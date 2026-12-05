package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.runtime.Composable
import com.hamon.kmp_pocketbase.authui.internal.rememberCustomTabOAuth2Launcher

@Composable
actual fun rememberOAuth2Launcher(): AuthUiOAuth2Launcher = rememberCustomTabOAuth2Launcher()
