package com.hamon.kmp_pocketbase.authui.internal.launcher

import com.hamon.kmp_pocketbase.authui.api.AuthUiOAuth2Launcher
import kotlin.concurrent.Volatile

internal abstract class BaseAuthUiLauncher : AuthUiOAuth2Launcher {
    @Volatile
    private var session = LaunchSession()

    final override suspend fun open(url: String) {
        val newSession = LaunchSession()
        session = newSession
        show(url, newSession)
    }

    final override suspend fun awaitDismissed() {
        session.awaitUserDismissal()
    }

    final override fun close() {
        if (session.markClosedByApp()) hide()
    }

    override fun prepare() = Unit

    protected abstract suspend fun show(
        url: String,
        session: LaunchSession,
    )

    protected abstract fun hide()
}
