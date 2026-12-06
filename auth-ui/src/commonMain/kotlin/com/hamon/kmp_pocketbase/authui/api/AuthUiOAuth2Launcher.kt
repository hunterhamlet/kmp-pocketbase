package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.runtime.Composable
import com.hamon.kmp_pocketbase.api.auth.OAuth2Launcher

interface AuthUiOAuth2Launcher : OAuth2Launcher {
    fun prepare()
}

@Composable
expect fun rememberOAuth2Launcher(): AuthUiOAuth2Launcher
