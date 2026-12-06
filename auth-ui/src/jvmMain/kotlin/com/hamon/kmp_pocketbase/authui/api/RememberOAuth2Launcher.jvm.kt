package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.hamon.kmp_pocketbase.authui.internal.DesktopBrowserOAuth2Launcher

@Composable
actual fun rememberOAuth2Launcher(): AuthUiOAuth2Launcher = remember { DesktopBrowserOAuth2Launcher() }
