package com.hamon.kmp_pocketbase.internal.auth

import com.hamon.kmp_pocketbase.api.module.PocketBaseRealtime
import kotlinx.serialization.Serializable

internal data class OAuth2Redirect(
    val clientId: String,
    val state: String,
    val code: String,
    val error: String,
)

internal fun interface OAuth2RedirectListener {
    suspend fun awaitRedirect(onReady: suspend (clientId: String) -> Unit): OAuth2Redirect
}

@Serializable
private data class RedirectMessage(
    val state: String = "",
    val code: String = "",
    val error: String = "",
)

internal class RealtimeOAuth2RedirectListener(
    private val realtime: PocketBaseRealtime,
) : OAuth2RedirectListener {
    override suspend fun awaitRedirect(onReady: suspend (clientId: String) -> Unit): OAuth2Redirect {
        val message = realtime.awaitMessage(OAUTH2_TOPIC, onReady)
        val redirect = authJson.decodeFromString<RedirectMessage>(message.data)
        return OAuth2Redirect(message.clientId, redirect.state, redirect.code, redirect.error)
    }

    private companion object {
        const val OAUTH2_TOPIC = "@oauth2"
    }
}
