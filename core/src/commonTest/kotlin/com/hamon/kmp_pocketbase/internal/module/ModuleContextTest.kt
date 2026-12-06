package com.hamon.kmp_pocketbase.internal.module

import com.hamon.kmp_pocketbase.api.module.InternalPocketBaseApi
import com.hamon.kmp_pocketbase.api.module.PocketBaseModuleContext
import com.hamon.kmp_pocketbase.api.module.decodeRecord
import com.hamon.kmp_pocketbase.api.module.pocketBaseCall
import com.hamon.kmp_pocketbase.api.module.pocketBaseResultOf
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.AuthStore
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLog
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLogLevel
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLogger
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.RecordService
import com.hamon.kmp_pocketbase.network.pocketbase.dto.RecordModel
import com.hamon.kmp_pocketbase.network.pocketbase.realtime.RealtimeService
import com.hamon.kmp_pocketbase.network.pocketbase.storage.InMemoryTokenStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@Serializable
private data class ModuleTestUser(
    val email: String = "",
)

@OptIn(InternalPocketBaseApi::class)
class ModuleContextTest {
    private val baseUrl = "https://test.pocketbase.io"

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun context(
        engine: MockEngine,
        authStore: AuthStore = AuthStore(InMemoryTokenStorage()),
        logger: PocketBaseLogger = PocketBaseLogger {},
        logLevel: PocketBaseLogLevel = PocketBaseLogLevel.NONE,
    ): PocketBaseModuleContext {
        val client =
            HttpClient(engine) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                install(SSE)
            }
        return RecordService(
            client = client,
            baseUrl = baseUrl,
            collectionName = "users",
            authStore = authStore,
            log = PocketBaseLog(logLevel, logger),
            realtime = RealtimeService(client, baseUrl, authStore),
        ).moduleContext
    }

    @Test
    fun exposesUrls() =
        runTest {
            val context = context(MockEngine { respond("{}") })
            assertEquals(baseUrl, context.baseUrl)
            assertEquals("users", context.collectionName)
            assertEquals("$baseUrl/api/collections/users", context.collectionUrl)
        }

    @Test
    fun getJsonReturnsBody() =
        runTest {
            var method: HttpMethod? = null
            val engine =
                MockEngine { request ->
                    method = request.method
                    respond("""{"ok":true}""", HttpStatusCode.OK, jsonHeaders())
                }
            val json = context(engine).http.getJson("$baseUrl/api/health")
            assertEquals(HttpMethod.Get, method)
            assertEquals("true", json["ok"]?.jsonPrimitive?.content)
        }

    @Test
    fun postJsonSendsPayload() =
        runTest {
            var sent: String? = null
            val engine =
                MockEngine { request ->
                    sent = request.body.toByteArray().decodeToString()
                    respond("{}", HttpStatusCode.OK, jsonHeaders())
                }
            context(engine).http.postJson("$baseUrl/x", buildJsonObject { put("email", "a@b.com") })
            assertEquals(
                "a@b.com",
                Json
                    .parseToJsonElement(sent!!)
                    .jsonObject["email"]
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun httpErrorsBecomePocketBaseExceptionWithApiMessage() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        """{"status":403,"message":"Not allowed.","data":{}}""",
                        HttpStatusCode.Forbidden,
                        jsonHeaders(),
                    )
                }
            val exception = assertFailsWith<PocketBaseException> { context(engine).http.getJson("$baseUrl/x") }
            assertEquals(403, exception.status)
            assertEquals("Not allowed.", exception.message)
        }

    @Test
    fun postJsonLogsLoggedPayloadInsteadOfRealPayload() =
        runTest {
            val logged = mutableListOf<String>()
            val engine = MockEngine { respond("{}", HttpStatusCode.OK, jsonHeaders()) }
            context(engine, logger = { logged += it }, logLevel = PocketBaseLogLevel.BASIC).http.postJson(
                url = "$baseUrl/x",
                payload = buildJsonObject { put("password", "secret-code") },
                loggedPayload = buildJsonObject { put("password", "***") },
            )
            val output = logged.joinToString("\n")
            assertTrue(output.contains("***"))
            assertFalse(output.contains("secret-code"))
        }

    @Test
    fun saveAuthStoresTokenAndRecord() =
        runTest {
            val authStore = AuthStore(InMemoryTokenStorage())
            context(MockEngine { respond("{}") }, authStore)
                .saveAuth("token123", RecordModel(id = "u1", fields = ModuleTestUser("a@b.com")))
            assertEquals("token123", authStore.token)
            assertEquals("u1", authStore.model?.id)
        }

    @Test
    fun pocketBaseCallWrapsUnexpectedErrorsWithStatusZero() =
        runTest {
            val exception = assertFailsWith<PocketBaseException> { pocketBaseCall { error("boom") } }
            assertEquals(0, exception.status)
            assertEquals("boom", exception.message)
        }

    @Test
    fun pocketBaseResultOfWrapsFailures() =
        runTest {
            assertIs<PocketBaseResult.Success<Int>>(pocketBaseResultOf { 1 })
            assertIs<PocketBaseResult.Failure>(pocketBaseResultOf { error("boom") })
        }

    @Test
    fun decodeRecordMapsSystemFieldsAndCustomFields() {
        val record =
            buildJsonObject {
                put("id", "u1")
                put("collectionName", "users")
                put("email", "a@b.com")
            }.decodeRecord(ModuleTestUser.serializer())
        assertEquals("u1", record.id)
        assertEquals("users", record.collectionName)
        assertEquals("a@b.com", record.fields.email)
    }
}
