package com.hamon.kmp_pocketbase.authui.internal.connected

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hamon.kmp_pocketbase.api.auth.OAuth2Auth
import com.hamon.kmp_pocketbase.api.auth.OAuth2AuthResponse
import com.hamon.kmp_pocketbase.api.auth.OAuth2Provider
import com.hamon.kmp_pocketbase.authui.api.AuthUiOAuth2Launcher
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlin.time.Duration

internal class OAuth2SignInController<T>(
    private val auth: () -> OAuth2Auth,
    private val provider: OAuth2Provider,
    private val serializer: KSerializer<T>,
    private val scope: CoroutineScope,
) {
    var isLoading by mutableStateOf(false)
        private set

    private var job: Job? = null

    fun signIn(
        launcher: AuthUiOAuth2Launcher,
        scopes: List<String>,
        timeout: Duration,
        onSuccess: (OAuth2AuthResponse<T>) -> Unit,
        onError: (PocketBaseException) -> Unit,
    ) {
        if (job?.isActive == true) return
        launcher.prepare()
        isLoading = true
        job =
            scope.launch {
                val result =
                    try {
                        auth().tryAuthWithOAuth2(provider, launcher, scopes, null, timeout, serializer)
                    } finally {
                        isLoading = false
                    }
                when (result) {
                    is PocketBaseResult.Success -> onSuccess(result.data)
                    is PocketBaseResult.Failure -> onError(result.asPocketBaseException())
                }
            }
    }
}
