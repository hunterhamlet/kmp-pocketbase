package com.hamon.kmp_pocketbase.internal.realtime

import com.hamon.kmp_pocketbase.internal.http.throwIfError
import com.hamon.kmp_pocketbase.network.pocketbase.pocketBaseJson
import io.ktor.client.HttpClient
import io.ktor.client.plugins.sse.serverSentEvents
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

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
private data class ConnectMessage(
    val clientId: String,
)

@Serializable
private data class RedirectMessage(
    val state: String = "",
    val code: String = "",
    val error: String = "",
)

internal class SseOAuth2RedirectListener(
    private val client: HttpClient,
    private val baseUrl: String,
) : OAuth2RedirectListener {
    private val realtimeUrl get() = "$baseUrl/api/realtime"

    override suspend fun awaitRedirect(onReady: suspend (clientId: String) -> Unit): OAuth2Redirect {
        var redirect: OAuth2Redirect? = null
        client.serverSentEvents(realtimeUrl) {
            var clientId: String? = null
            redirect =
                incoming
                    .mapNotNull { event ->
                        val data = event.data?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val connectedClientId = clientId
                        when {
                            connectedClientId == null && event.event == CONNECT_EVENT -> {
                                val id = pocketBaseJson.decodeFromString<ConnectMessage>(data).clientId
                                clientId = id
                                subscribe(id)
                                onReady(id)
                                null
                            }
                            connectedClientId != null && event.event == OAUTH2_TOPIC -> {
                                val message = pocketBaseJson.decodeFromString<RedirectMessage>(data)
                                OAuth2Redirect(connectedClientId, message.state, message.code, message.error)
                            }
                            else -> null
                        }
                    }.first()
        }
        return redirect ?: error("realtime connection closed before the OAuth2 redirect")
    }

    private suspend fun subscribe(clientId: String) {
        val payload =
            buildJsonObject {
                put("clientId", clientId)
                putJsonArray("subscriptions") { add(OAUTH2_TOPIC) }
            }
        client
            .post(realtimeUrl) {
                setBody(TextContent(payload.toString(), ContentType.Application.Json))
            }.throwIfError()
    }

    private companion object {
        const val CONNECT_EVENT = "PB_CONNECT"
        const val OAUTH2_TOPIC = "@oauth2"
    }
}
