package com.hamon.kmp_pocketbase.internal.realtime

import com.hamon.kmp_pocketbase.api.module.InternalPocketBaseApi
import com.hamon.kmp_pocketbase.api.module.PocketBaseRealtime
import com.hamon.kmp_pocketbase.api.module.RealtimeTopicMessage
import com.hamon.kmp_pocketbase.internal.http.throwIfError
import com.hamon.kmp_pocketbase.network.pocketbase.pocketBaseJson
import io.ktor.client.HttpClient
import io.ktor.client.plugins.sse.serverSentEvents
import io.ktor.client.request.header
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

@Serializable
private data class ConnectMessage(
    val clientId: String,
)

@OptIn(InternalPocketBaseApi::class)
internal class SseTopicListener(
    private val client: HttpClient,
    private val baseUrl: String,
    private val tokenProvider: () -> String?,
) : PocketBaseRealtime {
    private val realtimeUrl get() = "$baseUrl/api/realtime"

    override suspend fun awaitMessage(
        topic: String,
        onConnected: suspend (clientId: String) -> Unit,
    ): RealtimeTopicMessage {
        var message: RealtimeTopicMessage? = null
        client.serverSentEvents(realtimeUrl) {
            var clientId: String? = null
            message =
                incoming
                    .mapNotNull { event ->
                        val data = event.data?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val connectedClientId = clientId
                        when {
                            connectedClientId == null && event.event == CONNECT_EVENT -> {
                                val id = pocketBaseJson.decodeFromString<ConnectMessage>(data).clientId
                                clientId = id
                                subscribe(id, topic)
                                onConnected(id)
                                null
                            }
                            connectedClientId != null && event.event == topic ->
                                RealtimeTopicMessage(
                                    connectedClientId,
                                    data,
                                )
                            else -> null
                        }
                    }.first()
        }
        return message ?: error("realtime connection closed before a \"$topic\" message arrived")
    }

    private suspend fun subscribe(
        clientId: String,
        topic: String,
    ) {
        val payload =
            buildJsonObject {
                put("clientId", clientId)
                putJsonArray("subscriptions") { add(topic) }
            }
        client
            .post(realtimeUrl) {
                setBody(TextContent(payload.toString(), ContentType.Application.Json))
                tokenProvider()?.let { header("Authorization", it) }
            }.throwIfError()
    }

    private companion object {
        const val CONNECT_EVENT = "PB_CONNECT"
    }
}
