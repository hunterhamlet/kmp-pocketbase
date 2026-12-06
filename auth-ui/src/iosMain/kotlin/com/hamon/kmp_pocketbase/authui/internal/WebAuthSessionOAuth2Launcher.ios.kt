package com.hamon.kmp_pocketbase.authui.internal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import com.hamon.kmp_pocketbase.authui.api.AuthUiOAuth2Launcher
import com.hamon.kmp_pocketbase.authui.internal.launcher.BaseAuthUiLauncher
import com.hamon.kmp_pocketbase.authui.internal.launcher.LaunchSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.AuthenticationServices.ASPresentationAnchor
import platform.AuthenticationServices.ASWebAuthenticationPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASWebAuthenticationSession
import platform.Foundation.NSURL
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private const val NEVER_MATCHING_CALLBACK_SCHEME = "pocketbase-oauth2-unused"

private class PresentationAnchorProvider(
    private val viewController: UIViewController,
) : NSObject(),
    ASWebAuthenticationPresentationContextProvidingProtocol {
    override fun presentationAnchorForWebAuthenticationSession(
        session: ASWebAuthenticationSession,
    ): ASPresentationAnchor = viewController.view.window
}

internal class WebAuthSessionOAuth2Launcher(
    viewController: UIViewController,
) : BaseAuthUiLauncher() {
    private val anchorProvider = PresentationAnchorProvider(viewController)
    private var authSession: ASWebAuthenticationSession? = null

    override suspend fun show(
        url: String,
        session: LaunchSession,
    ) = withContext(Dispatchers.Main) {
        val authUrl = checkNotNull(NSURL.URLWithString(url)) { "Invalid OAuth2 URL" }
        val webSession =
            ASWebAuthenticationSession(
                uRL = authUrl,
                callbackURLScheme = NEVER_MATCHING_CALLBACK_SCHEME,
                completionHandler = { _, _ -> session.onUserDismissed() },
            )
        webSession.presentationContextProvider = anchorProvider
        webSession.prefersEphemeralWebBrowserSession = false
        authSession = webSession
        check(webSession.start()) { "Could not start ASWebAuthenticationSession" }
    }

    override fun hide() {
        val webSession = authSession ?: return
        authSession = null
        dispatch_async(dispatch_get_main_queue()) { webSession.cancel() }
    }
}

@Composable
internal fun rememberWebAuthSessionOAuth2Launcher(): AuthUiOAuth2Launcher {
    val viewController = LocalUIViewController.current
    return remember(viewController) { WebAuthSessionOAuth2Launcher(viewController) }
}
