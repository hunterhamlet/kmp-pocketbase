package com.hamon.kmp_pocketbase.authui.internal

import com.hamon.kmp_pocketbase.authui.internal.launcher.BaseAuthUiLauncher
import com.hamon.kmp_pocketbase.authui.internal.launcher.LaunchSession
import kotlinx.browser.window
import kotlinx.coroutines.delay
import org.w3c.dom.Window

private const val POPUP_NAME = "pocketbase_oauth2"
private const val POPUP_WIDTH = 500
private const val POPUP_HEIGHT = 600
private const val POPUP_POLL_INTERVAL_MS = 500L

internal class PopupOAuth2Launcher : BaseAuthUiLauncher() {
    private var popup: Window? = null

    override fun prepare() {
        popup = openPopup("about:blank")
    }

    override suspend fun show(
        url: String,
        session: LaunchSession,
    ) {
        val prepared = popup?.takeUnless { it.closed }
        val target =
            if (prepared != null) {
                prepared.also { it.location.href = url }
            } else {
                checkNotNull(openPopup(url)) { "The OAuth2 popup was blocked by the browser" }
            }
        popup = target
        while (!target.closed && !session.isClosed) delay(POPUP_POLL_INTERVAL_MS)
        if (target.closed) session.onUserDismissed()
    }

    override fun hide() {
        popup?.close()
        popup = null
    }

    private fun openPopup(url: String): Window? {
        val left = (window.screen.width - POPUP_WIDTH) / 2
        val top = (window.screen.height - POPUP_HEIGHT) / 2
        return window.open(url, POPUP_NAME, "width=$POPUP_WIDTH,height=$POPUP_HEIGHT,left=$left,top=$top")
    }
}
