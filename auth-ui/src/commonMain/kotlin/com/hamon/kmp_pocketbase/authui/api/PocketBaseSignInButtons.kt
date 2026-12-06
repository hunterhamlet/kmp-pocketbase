package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.hamon.kmp_pocketbase.api.auth.DEFAULT_OAUTH2_TIMEOUT
import com.hamon.kmp_pocketbase.api.auth.OAuth2AuthResponse
import com.hamon.kmp_pocketbase.api.auth.OAuth2Provider
import com.hamon.kmp_pocketbase.api.auth.oauth2
import com.hamon.kmp_pocketbase.authui.internal.connected.OAuth2SignInController
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBase
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import kotlin.time.Duration

private const val DEFAULT_AUTH_COLLECTION = "users"

@Composable
fun <T> PocketBaseGoogleSignInButton(
    pocketBase: PocketBase,
    serializer: KSerializer<T>,
    onSuccess: (OAuth2AuthResponse<T>) -> Unit,
    onError: (PocketBaseException) -> Unit,
    modifier: Modifier = Modifier,
    style: GoogleButtonStyle = GoogleButtonStyle(),
    collection: String = DEFAULT_AUTH_COLLECTION,
    scopes: List<String> = emptyList(),
    timeout: Duration = DEFAULT_OAUTH2_TIMEOUT,
) {
    val signIn =
        rememberOAuth2SignIn(
            pocketBase,
            OAuth2Provider.GOOGLE,
            serializer,
            collection,
            scopes,
            timeout,
            onSuccess,
            onError,
        )
    GoogleSignInButton(
        onClick = signIn.onClick,
        modifier = modifier,
        style = style,
        loading = signIn.controller.isLoading,
    )
}

@Composable
inline fun <reified T> PocketBaseGoogleSignInButton(
    pocketBase: PocketBase,
    noinline onSuccess: (OAuth2AuthResponse<T>) -> Unit,
    noinline onError: (PocketBaseException) -> Unit,
    modifier: Modifier = Modifier,
    style: GoogleButtonStyle = GoogleButtonStyle(),
    collection: String = "users",
    scopes: List<String> = emptyList(),
    timeout: Duration = DEFAULT_OAUTH2_TIMEOUT,
) = PocketBaseGoogleSignInButton(
    pocketBase,
    serializer<T>(),
    onSuccess,
    onError,
    modifier,
    style,
    collection,
    scopes,
    timeout,
)

@Composable
fun <T> PocketBaseAppleSignInButton(
    pocketBase: PocketBase,
    serializer: KSerializer<T>,
    onSuccess: (OAuth2AuthResponse<T>) -> Unit,
    onError: (PocketBaseException) -> Unit,
    modifier: Modifier = Modifier,
    style: AppleButtonStyle = AppleButtonStyle(),
    collection: String = DEFAULT_AUTH_COLLECTION,
    scopes: List<String> = emptyList(),
    timeout: Duration = DEFAULT_OAUTH2_TIMEOUT,
) {
    val signIn =
        rememberOAuth2SignIn(
            pocketBase,
            OAuth2Provider.APPLE,
            serializer,
            collection,
            scopes,
            timeout,
            onSuccess,
            onError,
        )
    AppleSignInButton(
        onClick = signIn.onClick,
        modifier = modifier,
        style = style,
        loading = signIn.controller.isLoading,
    )
}

@Composable
inline fun <reified T> PocketBaseAppleSignInButton(
    pocketBase: PocketBase,
    noinline onSuccess: (OAuth2AuthResponse<T>) -> Unit,
    noinline onError: (PocketBaseException) -> Unit,
    modifier: Modifier = Modifier,
    style: AppleButtonStyle = AppleButtonStyle(),
    collection: String = "users",
    scopes: List<String> = emptyList(),
    timeout: Duration = DEFAULT_OAUTH2_TIMEOUT,
) = PocketBaseAppleSignInButton(
    pocketBase,
    serializer<T>(),
    onSuccess,
    onError,
    modifier,
    style,
    collection,
    scopes,
    timeout,
)

private class OAuth2SignIn<T>(
    val controller: OAuth2SignInController<T>,
    val onClick: () -> Unit,
)

@Composable
private fun <T> rememberOAuth2SignIn(
    pocketBase: PocketBase,
    provider: OAuth2Provider,
    serializer: KSerializer<T>,
    collection: String,
    scopes: List<String>,
    timeout: Duration,
    onSuccess: (OAuth2AuthResponse<T>) -> Unit,
    onError: (PocketBaseException) -> Unit,
): OAuth2SignIn<T> {
    val launcher = rememberOAuth2Launcher()
    val scope = rememberCoroutineScope()
    val currentOnSuccess by rememberUpdatedState(onSuccess)
    val currentOnError by rememberUpdatedState(onError)
    val currentScopes by rememberUpdatedState(scopes)
    val currentTimeout by rememberUpdatedState(timeout)
    val controller =
        remember(pocketBase, provider, collection, serializer) {
            OAuth2SignInController({ pocketBase.collection(collection).oauth2 }, provider, serializer, scope)
        }
    return remember(controller, launcher) {
        OAuth2SignIn(controller) {
            controller.signIn(launcher, currentScopes, currentTimeout, { currentOnSuccess(it) }, { currentOnError(it) })
        }
    }
}
