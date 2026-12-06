package com.hamon.kmp_pocketbase.authui.internal

import com.hamon.kmp_pocketbase.authui.internal.launcher.BaseAuthUiLauncher
import com.hamon.kmp_pocketbase.authui.internal.launcher.LaunchSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.net.URI

internal class DesktopBrowserOAuth2Launcher : BaseAuthUiLauncher() {
    override suspend fun show(
        url: String,
        session: LaunchSession,
    ) = withContext(Dispatchers.IO) {
        val desktop = Desktop.getDesktop().takeIf { Desktop.isDesktopSupported() }
        check(desktop?.isSupported(Desktop.Action.BROWSE) == true) { "Opening the system browser is not supported" }
        desktop.browse(URI(url))
    }

    override fun hide() = Unit
}
