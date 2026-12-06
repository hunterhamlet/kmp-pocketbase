package com.hamon.kmp_pocketbase.internal.realtime

import com.hamon.kmp_pocketbase.api.module.InternalPocketBaseApi
import com.hamon.kmp_pocketbase.api.module.RealtimeTopicMessage
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.internal.http.pocketBaseCall
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineCapability
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.callContext
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.sse.DefaultClientSSESession
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.sse.SSECapability
import io.ktor.client.plugins.sse.SSEClientContent
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.isSuccess
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private class SseTestEngine(
    private val handler: suspend (HttpRequestData) -> Pair<HttpStatusCode, Pair<String, Headers>>,
) : HttpClientEngineBase("sse-test") {
    override val config = HttpClientEngineConfig()
    override val supportedCapabilities: Set<HttpClientEngineCapability<*>> = setOf(SSECapability)

    @Suppress("DEPRECATION")
    @OptIn(InternalAPI::class)
    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        val (status, response) = handler(data)
        val (body, headers) = response
        val sseContent = data.body as? SSEClientContent
        val responseBody: Any =
            if (sseContent != null && status.isSuccess()) {
                DefaultClientSSESession(sseContent, ByteReadChannel(body))
            } else {
                ByteReadChannel(body)
            }
        return HttpResponseData(status, GMTDate(), headers, HttpProtocolVersion.HTTP_1_1, responseBody, callContext())
    }
}

@OptIn(InternalPocketBaseApi::class)
class SseTopicListenerTest {
    private val baseUrl = "https://test.pocketbase.io"
    private val sseHeaders = headersOf(HttpHeaders.ContentType, "text/event-stream")

    private fun respond(
        body: String,
        status: HttpStatusCode,
        headers: Headers = Headers.Empty,
    ) = status to (body to headers)

    private fun listener(engine: SseTestEngine) =
        SseTopicListener(HttpClient(engine) { install(SSE) }, baseUrl) { null }

    private fun sseBody(vararg events: Pair<String, String>): String =
        events.joinToString("") { (name, data) -> "event: $name\ndata: $data\n\n" }

    @Test
    fun awaitMessageSubscribesNotifiesConnectedAndReturnsTopicData() =
        runTest {
            var subscribeBody: String? = null
            val engine =
                SseTestEngine { request ->
                    if (request.method == HttpMethod.Post) {
                        subscribeBody = request.body.toByteArray().decodeToString()
                        respond("", HttpStatusCode.NoContent)
                    } else {
                        respond(
                            sseBody(
                                "PB_CONNECT" to """{"clientId":"c1"}""",
                                "posts" to """{"action":"create"}""",
                                "@oauth2" to """{"state":"c1","code":"abc"}""",
                            ),
                            HttpStatusCode.OK,
                            sseHeaders,
                        )
                    }
                }
            var readyClientId: String? = null
            val message =
                listener(engine).awaitMessage("@oauth2") { readyClientId = it }

            assertEquals("c1", readyClientId)
            assertEquals(RealtimeTopicMessage(clientId = "c1", data = """{"state":"c1","code":"abc"}"""), message)
            val body = Json.parseToJsonElement(subscribeBody!!).jsonObject
            assertEquals("c1", body["clientId"]?.jsonPrimitive?.content)
            assertEquals(
                "@oauth2",
                body["subscriptions"]
                    ?.jsonArray
                    ?.single()
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun awaitMessageFailsWhenSubscribeIsRejected() =
        runTest {
            val engine =
                SseTestEngine { request ->
                    if (request.method == HttpMethod.Post) {
                        respond("""{"message":"Forbidden"}""", HttpStatusCode.Forbidden)
                    } else {
                        respond(sseBody("PB_CONNECT" to """{"clientId":"c1"}"""), HttpStatusCode.OK, sseHeaders)
                    }
                }
            val exception =
                assertFailsWith<PocketBaseException> {
                    pocketBaseCall {
                        listener(engine).awaitMessage("@oauth2") {}
                    }
                }
            assertEquals(403, exception.status)
        }

    @Test
    fun awaitMessageFailsWhenStreamEndsWithoutTopicMessage() =
        runTest {
            val engine =
                SseTestEngine { request ->
                    if (request.method == HttpMethod.Post) {
                        respond("", HttpStatusCode.NoContent)
                    } else {
                        respond(sseBody("PB_CONNECT" to """{"clientId":"c1"}"""), HttpStatusCode.OK, sseHeaders)
                    }
                }
            val exception =
                assertFailsWith<PocketBaseException> {
                    pocketBaseCall {
                        listener(engine).awaitMessage("@oauth2") {}
                    }
                }
            assertEquals(0, exception.status)
        }
}
